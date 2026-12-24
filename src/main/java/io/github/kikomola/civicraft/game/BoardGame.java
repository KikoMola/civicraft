package io.github.kikomola.civicraft.game;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import javax.annotation.Nullable;

import io.github.kikomola.civicraft.core.Assault;
import io.github.kikomola.civicraft.core.Board;
import io.github.kikomola.civicraft.core.GameState;
import io.github.kikomola.civicraft.core.Knowledge;
import io.github.kikomola.civicraft.core.Match;
import io.github.kikomola.civicraft.core.Order;
import io.github.kikomola.civicraft.core.Project;
import io.github.kikomola.civicraft.core.Strike;
import io.github.kikomola.civicraft.core.Table;
import io.github.kikomola.civicraft.core.Technology;
import io.github.kikomola.civicraft.core.Trail;
import io.github.kikomola.civicraft.core.Unit;
import io.github.kikomola.civicraft.core.Victory;
import io.github.kikomola.civicraft.world.BoardChunkGenerator;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Partida en curso en el servidor, con quienes la juegan. Se guarda junto al mundo. Cada accion dice si era legal; lo
 * que se ha visto de la ultima se le pide despues para cada jugador.
 */
public final class BoardGame extends SavedData {
    private static final String FILE = "civicraft_game";

    private Match match;
    private Table table;
    /** Si se acaba de crear el mundo. */
    private boolean fresh;
    /** Recorridos de la ultima accion: de quienes exploran solos y de quien ha recibido la orden de moverse. */
    private final List<Trail> roams = new ArrayList<>();
    private final List<Trail> marches = new ArrayList<>();
    /** El ultimo ataque, con la partida como estaba antes, o {@code null}. */
    @Nullable
    private Blow blow;

    private record Blow(Match before, Strike strike) {
    }

    private BoardGame(Match match, Table table) {
        this.match = match;
        this.table = table;
    }

    /** La partida de este servidor, o {@code null} si su mundo no es un tablero. */
    @Nullable
    public static BoardGame get(MinecraftServer server) {
        ServerLevel level = server.overworld();
        if (!(level.getChunkSource().getGenerator() instanceof BoardChunkGenerator generator)) {
            return null;
        }
        Board board = generator.board();
        return level.getDataStorage().computeIfAbsent(new Factory<>(() -> start(board), (tag, registries) -> load(board, tag)), FILE);
    }

    private static BoardGame start(Board board) {
        BoardGame game = new BoardGame(Match.start(board), Table.of(board.setup().players().size()));
        game.fresh = true;
        game.setDirty();
        return game;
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
        return new BoardGame(Match.resume(board, state, knowledge, outcome), loadTable(board, tag).empty());
    }

    private static Table loadTable(Board board, CompoundTag tag) {
        if (tag.contains("table")) {
            return GameCodecs.TABLE.parse(NbtOps.INSTANCE, tag.get("table")).getOrThrow();
        }
        // Antes solo jugaba una persona, y no se guardaba su nombre. Se pone al dia en cuanto entra.
        Table table = Table.of(board.setup().players().size());
        return tag.hasUUID("human") ? table.sit(tag.getUUID("human"), "?", tag.getInt("seat")) : table;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("state", GameCodecs.STATE.encodeStart(NbtOps.INSTANCE, match.state()).getOrThrow());
        tag.put("knowledge", GameCodecs.KNOWLEDGE.listOf().encodeStart(NbtOps.INSTANCE, match.knowledge()).getOrThrow());
        if (match.outcome() != null) {
            tag.put("outcome", GameCodecs.OUTCOME.encodeStart(NbtOps.INSTANCE, match.outcome()).getOrThrow());
        }
        tag.put("table", GameCodecs.TABLE.encodeStart(NbtOps.INSTANCE, table.empty()).getOrThrow());
        return tag;
    }

    boolean isFresh() {
        return fresh;
    }

    public Board board() {
        return match.board();
    }

    /** El estado real, con lo que nadie ve incluido. */
    public GameState state() {
        return match.state();
    }

    Match match() {
        return match;
    }

    Table table() {
        return table;
    }

    // --- Personas ---

    /**
     * Entra una persona.
     *
     * @param owner si el mundo es suyo, por jugar en su propio ordenador
     * @return si tiene sitio en la partida
     */
    boolean join(UUID person, String name, boolean owner) {
        begin();
        seat(owner ? table.joinAsOwner(person, name, state()::isAlive) : table.join(person, name, state()::isAlive));
        return playerOf(person) != Table.OBSERVER;
    }

    /** Se va una persona. Si era la ultima por terminar, el turno pasa. */
    void leave(UUID person) {
        begin();
        seat(table.leave(person));
        settle();
    }

    int playerOf(UUID person) {
        return table.seatOf(person);
    }

    /** Pone a una persona a manejar a otro jugador, sea de quien sea. */
    boolean sit(UUID person, String name, int player) {
        begin();
        return seat(table.sit(person, name, player));
    }

    /** Lo mismo cuando lo pide cualquiera: solo a un sitio libre y antes de que pase el primer turno. */
    boolean take(UUID person, String name, int player) {
        return player >= 0 && player < table.seats().size() && canChoose() && table.seats().get(player).isFree()
                && state().isAlive(player) && sit(person, name, player);
    }

    private boolean canChoose() {
        return state().turn() == 1;
    }

    /** Echa de su sitio a quien lo ocupe. */
    boolean free(int player) {
        begin();
        boolean freed = seat(table.free(player));
        settle();
        return freed;
    }

    private boolean seat(Table next) {
        if (next.equals(table)) {
            return false;
        }
        table = next;
        setDirty();
        return true;
    }

    /** @param turn turno al que se refiere: si ya ha pasado, el mensaje llega tarde y se ignora */
    public boolean endTurn(int player, int turn, boolean ready) {
        begin();
        if (player == Table.OBSERVER || turn != state().turn() || !state().isAlive(player) || !seat(table.ready(player, ready))) {
            return false;
        }
        settle();
        return true;
    }

    /** Pasa turno si todos han terminado. */
    private void settle() {
        if (table.isDone(state()::isAlive)) {
            seat(table.newTurn());
            replace(match.endTurn(), roams);
        }
    }

    // --- Acciones ---

    /** @return si el movimiento era legal */
    public boolean move(int player, int unitId, int destination) {
        begin();
        return player != Table.OBSERVER && replace(match.march(unitId, destination, player), marches);
    }

    /** @return si ha cambiado algo: la ciudad se ha fundado o se ha descubierto por que no se puede */
    public boolean foundCity(int player, int unitId) {
        begin();
        return player != Table.OBSERVER && replace(match.foundCity(unitId, player));
    }

    /** @return si la orden era legal, aunque algo oculto la haya dejado en un movimiento */
    public boolean attack(int player, int unitId, int target) {
        begin();
        if (player == Table.OBSERVER) {
            return false;
        }
        Strike strike = match.strike(unitId, target, player);
        Blow next = strike == null ? null : new Blow(match, strike);
        if (!replace(match.attack(unitId, target, player))) {
            return false;
        }
        blow = next;
        settle(); // puede haber eliminado al unico que faltaba por terminar
        return true;
    }

    public boolean order(int player, int unitId, Order order) {
        begin();
        return order == Order.EXPLORE ? replace(match.explore(unitId, player), roams) : replace(state().order(unitId, order, player));
    }

    /** La unidad trabaja en la casilla que pisa: construye, repara o saquea. */
    public boolean work(int player, int unitId) {
        begin();
        return player != Table.OBSERVER && replace(state().work(unitId, player, board().setup(), board().map()));
    }

    public boolean enqueue(int player, int city, Project project, int site) {
        begin();
        return replace(state().enqueue(city, project, site, player, board().map()));
    }

    /** @param promote adelantar el trabajo un puesto; si no, retirarlo */
    public boolean editQueue(int player, int city, int index, boolean promote) {
        begin();
        return replace(promote ? state().promoteJob(city, index, player) : state().cancelJob(city, index, player));
    }

    /** @param append dejar la tecnologia para despues de lo ya planeado */
    public boolean study(int player, Technology technology, boolean append) {
        begin();
        return replace(state().study(technology, append, player));
    }

    // --- Lo que se ve de la ultima accion ---

    /**
     * Recorridos que debe representar un jugador: enteros los de sus unidades que se han movido solas, y de las
     * ajenas lo que alcanza a ver. Los que ha ordenado el mismo ya los conoce.
     */
    List<Trail> trailsFor(int player) {
        List<Trail> trails = new ArrayList<>();
        for (Trail trail : roams) {
            trails.add(ownerOf(trail) == player ? trail : trail.seenBy(tile -> match.sees(player, tile)));
        }
        for (Trail trail : marches) {
            if (ownerOf(trail) != player) {
                trails.add(trail.seenBy(tile -> match.sees(player, tile)));
            }
        }
        return trails.stream().filter(Objects::nonNull).toList();
    }

    private int ownerOf(Trail trail) {
        Unit unit = state().unit(trail.unit());
        Unit ferry = state().carrier(trail.unit()); // puede haber subido a una barca
        return unit != null ? unit.owner() : ferry != null ? ferry.owner() : Table.OBSERVER;
    }

    /** El ataque como lo ve un jugador, o {@code null} si no lo ha habido o no se entera. */
    @Nullable
    Assault assaultFor(int player) {
        return blow == null ? null : blow.before.assault(blow.strike, player);
    }

    /** Empieza otra accion: la anterior ya se ha contado. */
    private void begin() {
        roams.clear();
        marches.clear();
        blow = null;
    }

    private boolean replace(Match.Roaming next, List<Trail> trails) {
        trails.addAll(next.trails());
        return replace(next.match());
    }

    private boolean replace(GameState next) {
        return replace(match.with(next));
    }

    private boolean replace(Match next) {
        if (next == match) {
            return false;
        }
        match = next;
        setDirty();
        return true;
    }
}
