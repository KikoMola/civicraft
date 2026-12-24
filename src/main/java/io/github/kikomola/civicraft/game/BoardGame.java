package io.github.kikomola.civicraft.game;

import java.util.UUID;

import javax.annotation.Nullable;

import io.github.kikomola.civicraft.core.Board;
import io.github.kikomola.civicraft.core.GameState;
import io.github.kikomola.civicraft.core.Order;
import io.github.kikomola.civicraft.core.Project;
import io.github.kikomola.civicraft.core.Strike;
import io.github.kikomola.civicraft.core.Unit;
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

    private final Board board;
    private GameState state;
    @Nullable
    private UUID human;
    /** Jugador al que maneja la persona. */
    private int seat;

    private BoardGame(Board board, GameState state, @Nullable UUID human) {
        this.board = board;
        this.state = state;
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
                () -> new BoardGame(board, GameState.start(board.setup(), board.map()), null),
                (tag, registries) -> load(board, tag)), FILE);
    }

    private static BoardGame load(Board board, CompoundTag tag) {
        GameState state = GameCodecs.STATE.parse(NbtOps.INSTANCE, tag.get("state")).getOrThrow();
        BoardGame game = new BoardGame(board, state, tag.hasUUID("human") ? tag.getUUID("human") : null);
        game.seat = tag.getInt("seat");
        return game;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("state", GameCodecs.STATE.encodeStart(NbtOps.INSTANCE, state).getOrThrow());
        if (human != null) {
            tag.putUUID("human", human);
        }
        tag.putInt("seat", seat);
        return tag;
    }

    public Board board() {
        return board;
    }

    public GameState state() {
        return state;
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
        if (player < 0 || player >= board.setup().players().size()) {
            return false;
        }
        seat = player;
        setDirty();
        return true;
    }

    /** @return si el movimiento era legal */
    public boolean move(int player, int unitId, int destination) {
        return replace(state.move(unitId, destination, player, board.setup(), board.map()));
    }

    /** @return si el colono ha podido fundar */
    public boolean foundCity(int player, int unitId) {
        return replace(state.foundCity(unitId, player, board.setup(), board.map()));
    }

    /** @return el ataque realizado, o {@code null} si no era legal */
    @Nullable
    public Strike attack(int player, int unitId, int target) {
        Unit unit = state.unit(unitId);
        Strike strike = unit == null || unit.owner() != player ? null
                : state.strike(unit, target, board.setup(), board.map());
        if (strike != null) {
            replace(state.apply(strike));
        }
        return strike;
    }

    public boolean order(int player, int unitId, Order order) {
        return replace(state.order(unitId, order, player));
    }

    public boolean enqueue(int player, int city, Project project, int site) {
        return replace(state.enqueue(city, project, site, player, board.map()));
    }

    /** @param promote adelantar el trabajo un puesto; si no, retirarlo */
    public boolean editQueue(int player, int city, int index, boolean promote) {
        return replace(promote ? state.promoteJob(city, index, player) : state.cancelJob(city, index, player));
    }

    /** @param turn turno que el jugador da por terminado: si ya ha pasado, el mensaje llega tarde y se ignora */
    public boolean endTurn(int player, int turn) {
        return player != OBSERVER && turn == state.turn() && replace(state.endTurn(board.setup(), board.map()));
    }

    private boolean replace(GameState next) {
        if (next == state) {
            return false;
        }
        state = next;
        setDirty();
        return true;
    }
}
