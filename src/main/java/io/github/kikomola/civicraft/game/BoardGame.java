package io.github.kikomola.civicraft.game;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import javax.annotation.Nullable;

import io.github.kikomola.civicraft.core.Board;
import io.github.kikomola.civicraft.core.GameState;
import io.github.kikomola.civicraft.core.Knowledge;
import io.github.kikomola.civicraft.core.Match;
import io.github.kikomola.civicraft.core.Order;
import io.github.kikomola.civicraft.core.Project;
import io.github.kikomola.civicraft.core.Race;
import io.github.kikomola.civicraft.core.Strike;
import io.github.kikomola.civicraft.core.Technology;
import io.github.kikomola.civicraft.core.Trail;
import io.github.kikomola.civicraft.core.Victory;
import io.github.kikomola.civicraft.world.BoardChunkGenerator;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Partida en curso en el servidor. Se guarda junto al mundo. */
public final class BoardGame extends SavedData {
    private static final String FILE = "civicraft_game";
    /** Espectador: ve el tablero pero no controla a nadie. */
    public static final int OBSERVER = -1;

    private Match match;
    @Nullable
    private UUID human;
    /** Jugador al que maneja la persona. */
    private int seat;
    /** Si la partida es anterior a algun recurso: los chunks que tenga guardados no lo llevan. */
    private boolean bareLand;
    /** Lo que se ha movido solo en la ultima accion. */
    private List<Trail> trails = List.of();

    private BoardGame(Match match, @Nullable UUID human) {
        this.match = match;
        this.human = human;
    }

    /** La partida de este servidor, o {@code null} si su mundo no es un tablero. */
    @Nullable
    public static BoardGame get(MinecraftServer server) {
        ServerLevel level = server.overworld();
        if (!(level.getChunkSource().getGenerator() instanceof BoardChunkGenerator generator)) {
            return null;
        }
        Board board = generator.board();
        return level.getDataStorage().computeIfAbsent(new Factory<>(
                () -> new BoardGame(Match.start(board), null),
                (tag, registries) -> load(board, tag)), FILE);
    }

    private static BoardGame load(Board board, CompoundTag tag) {
        GameState state = GameCodecs.STATE.parse(NbtOps.INSTANCE, tag.get("state")).getOrThrow();
        if (!tag.getCompound("state").contains("research")) {
            state = state.inheritingResearch(board.setup());
        }
        // Las partidas anteriores a la niebla no guardan nada: se empieza sabiendo lo que se ve ahora.
        List<Knowledge> knowledge = tag.contains("knowledge")
                ? GameCodecs.KNOWLEDGE.listOf().parse(NbtOps.INSTANCE, tag.get("knowledge")).getOrThrow() : List.of();
        Victory.Outcome outcome = tag.contains("outcome")
                ? GameCodecs.OUTCOME.parse(NbtOps.INSTANCE, tag.get("outcome")).getOrThrow() : null;
        BoardGame game = new BoardGame(Match.resume(board, state, knowledge, outcome),
                tag.hasUUID("human") ? tag.getUUID("human") : null);
        game.seat = tag.getInt("seat");
        game.bareLand = !tag.getBoolean("resources") || !tag.getBoolean("sea_resources");
        return game;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("state", GameCodecs.STATE.encodeStart(NbtOps.INSTANCE, match.state()).getOrThrow());
        tag.put("knowledge", GameCodecs.KNOWLEDGE.listOf().encodeStart(NbtOps.INSTANCE, match.knowledge()).getOrThrow());
        if (match.outcome() != null) {
            tag.put("outcome", GameCodecs.OUTCOME.encodeStart(NbtOps.INSTANCE, match.outcome()).getOrThrow());
        }
        if (human != null) {
            tag.putUUID("human", human);
        }
        tag.putInt("seat", seat);
        tag.putBoolean("resources", !bareLand);
        tag.putBoolean("sea_resources", !bareLand);
        return tag;
    }

    public boolean hasBareLand() {
        return bareLand;
    }

    public Board board() {
        return match.board();
    }

    /** El estado real, con lo que nadie ve incluido. */
    public GameState state() {
        return match.state();
    }

    /** Lo que sabe la persona. Es lo que se le envia, y tambien lo que ven los observadores. */
    public GameState view() {
        return match.view(seat);
    }

    /** Lo que sabe la persona de como va la partida. */
    public Race race() {
        return match.race(seat);
    }

    /** El primero que entra juega; el resto observa hasta que haya multijugador. */
    public int join(UUID player) {
        if (human == null) {
            human = player;
            setDirty();
        }
        return playerOf(player);
    }

    public int playerOf(UUID player) {
        return player.equals(human) ? seat : OBSERVER;
    }

    /** Pone a la persona a manejar a otro jugador. */
    boolean sit(int player) {
        if (player < 0 || player >= board().setup().players().size()) {
            return false;
        }
        seat = player;
        setDirty();
        return true;
    }

    /** @return si el movimiento era legal */
    public boolean move(int player, int unitId, int destination) {
        return player != OBSERVER && replace(match.move(unitId, destination, player));
    }

    /** @return si ha cambiado algo: la ciudad se ha fundado o se ha descubierto por que no se puede */
    public boolean foundCity(int player, int unitId) {
        return player != OBSERVER && replace(match.foundCity(unitId, player));
    }

    /**
     * @param onStrike recibe el ataque antes de realizarlo, si lo hay: puede quedarse en un movimiento
     * @return si la orden era legal
     */
    public boolean attack(int player, int unitId, int target, Consumer<Strike> onStrike) {
        if (player == OBSERVER) {
            return false;
        }
        Strike strike = match.strike(unitId, target, player);
        if (strike != null) {
            onStrike.accept(strike);
        }
        return replace(match.attack(unitId, target, player));
    }

    public boolean order(int player, int unitId, Order order) {
        return order == Order.EXPLORE ? replace(match.explore(unitId, player)) : replace(state().order(unitId, order, player));
    }

    /** La unidad trabaja en la casilla que pisa: construye, repara o saquea. */
    public boolean work(int player, int unitId) {
        return player != OBSERVER && replace(state().work(unitId, player, board().setup(), board().map()));
    }

    public boolean enqueue(int player, int city, Project project, int site) {
        return replace(state().enqueue(city, project, site, player, board().map()));
    }

    /** @param promote adelantar el trabajo un puesto; si no, retirarlo */
    public boolean editQueue(int player, int city, int index, boolean promote) {
        return replace(promote ? state().promoteJob(city, index, player) : state().cancelJob(city, index, player));
    }

    /** @param append dejar la tecnologia para despues de lo ya planeado */
    public boolean study(int player, Technology technology, boolean append) {
        return replace(state().study(technology, append, player));
    }

    /** @param turn turno que el jugador da por terminado: si ya ha pasado, el mensaje llega tarde y se ignora */
    public boolean endTurn(int player, int turn) {
        return player != OBSERVER && turn == state().turn() && replace(match.endTurn());
    }

    /** Recorridos de las unidades de la persona que se han movido solas en la ultima accion. */
    public List<Trail> trails() {
        return trails.stream().filter(trail -> state().unit(trail.unit()).owner() == seat).toList();
    }

    private boolean replace(Match.Roaming next) {
        boolean changed = replace(next.match());
        trails = next.trails();
        return changed;
    }

    private boolean replace(GameState next) {
        return replace(match.with(next));
    }

    private boolean replace(Match next) {
        trails = List.of();
        if (next == match) {
            return false;
        }
        match = next;
        setDirty();
        return true;
    }
}
