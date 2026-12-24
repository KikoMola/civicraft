package io.github.kikomola.civicraft.client;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.annotation.Nullable;

import io.github.kikomola.civicraft.core.Board;
import io.github.kikomola.civicraft.core.Faction;
import io.github.kikomola.civicraft.core.GameState;
import io.github.kikomola.civicraft.core.Unit;
import io.github.kikomola.civicraft.network.Payloads;
import net.minecraft.Util;
import net.neoforged.neoforge.network.PacketDistributor;

/** Partida que esta viendo este cliente. */
public final class ClientGame {
    private static final double SECONDS_PER_TILE = 0.35;

    @Nullable
    private static ClientGame current;

    /** Unidad en marcha: casillas por las que pasa y momento en que empezo. */
    private record Walk(List<Integer> path, long start) {
        double progress() {
            return (Util.getMillis() - start) / 1000.0 / SECONDS_PER_TILE;
        }
    }

    private final Board board;
    private final BoardCamera camera;
    private final SurfaceCache surface;
    private final MapTexture minimap;
    private final Map<Integer, Walk> walks = new HashMap<>();
    private GameState state;
    private int viewer;
    private int selected = -1;
    /** Casilla bajo el raton, o -1. */
    private int hovered = -1;
    private boolean showGrid = true;

    private ClientGame(Board board, GameState state, int viewer) {
        this.board = board;
        this.state = state;
        this.viewer = viewer;
        this.surface = new SurfaceCache(board);
        this.camera = new BoardCamera(board, surface);
        this.minimap = new MapTexture(board.map());
        Unit first = state.units().getFirst();
        camera.jumpTo(first.tile());
        if (first.owner() == viewer) {
            selected = first.id();
        }
    }

    @Nullable
    public static ClientGame current() {
        return current;
    }

    static void receive(Payloads.Sync message) {
        if (current == null || !current.board.setup().equals(message.setup())) {
            clear();
            current = new ClientGame(Board.of(message.setup()), message.state(), message.viewer());
        } else {
            current.update(message.state(), message.viewer());
        }
    }

    static void clear() {
        if (current != null) {
            current.minimap.close();
            current = null;
        }
    }

    private void update(GameState next, int newViewer) {
        for (Unit unit : next.units()) {
            Unit before = state.unit(unit.id());
            if (before != null && before.tile() != unit.tile()) {
                var reachable = state.reachable(before, board.map(), faction(unit.owner()));
                if (reachable.containsKey(unit.tile())) {
                    walks.put(unit.id(), new Walk(GameState.path(reachable, before.tile(), unit.tile()), Util.getMillis()));
                }
            }
        }
        state = next;
        viewer = newViewer;
    }

    public Board board() {
        return board;
    }

    public GameState state() {
        return state;
    }

    public BoardCamera camera() {
        return camera;
    }

    SurfaceCache surface() {
        return surface;
    }

    public MapTexture minimap() {
        return minimap;
    }

    public int viewer() {
        return viewer;
    }

    public Faction faction(int player) {
        return board.setup().players().get(player);
    }

    @Nullable
    public Unit selected() {
        return state.unit(selected);
    }

    public int hovered() {
        return hovered;
    }

    public void setHovered(int tile) {
        hovered = tile;
    }

    public boolean showGrid() {
        return showGrid;
    }

    public void toggleGrid() {
        showGrid = !showGrid;
    }

    /** Destinos de la unidad seleccionada. */
    public Map<Integer, GameState.Step> reachable() {
        Unit unit = selected();
        return unit == null || unit.owner() != viewer ? Map.of()
                : state.reachable(unit, board.map(), faction(unit.owner()));
    }

    public void select(@Nullable Unit unit) {
        selected = unit == null ? -1 : unit.id();
    }

    /** Pasa a la siguiente unidad propia, mejor si aun puede moverse. */
    public void selectNext() {
        List<Unit> own = state.units().stream().filter(u -> u.owner() == viewer).toList();
        if (own.isEmpty()) {
            return;
        }
        List<Unit> ready = own.stream().filter(u -> u.movesLeft() > 0).toList();
        List<Unit> candidates = ready.isEmpty() ? own : ready;
        Unit next = candidates.stream().filter(u -> u.id() > selected).findFirst().orElse(candidates.getFirst());
        select(next);
        camera.lookAt(next.tile());
    }

    public void orderMove(int tile) {
        if (reachable().containsKey(tile)) {
            PacketDistributor.sendToServer(new Payloads.MoveUnit(selected, tile));
        }
    }

    public void endTurn() {
        if (viewer >= 0) {
            PacketDistributor.sendToServer(new Payloads.EndTurn());
        }
    }

    /** Tramo que esta recorriendo una unidad: de una casilla a otra, con avance de 0 a 1. */
    record Segment(int from, int to, double t) {
    }

    Segment segment(Unit unit) {
        Walk walk = walks.get(unit.id());
        if (walk != null) {
            double progress = walk.progress();
            int leg = (int) progress;
            if (leg < walk.path().size() - 1) {
                return new Segment(walk.path().get(leg), walk.path().get(leg + 1), progress - leg);
            }
            walks.remove(unit.id());
        }
        return new Segment(unit.tile(), unit.tile(), 0);
    }
}
