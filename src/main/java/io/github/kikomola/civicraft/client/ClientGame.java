package io.github.kikomola.civicraft.client;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.annotation.Nullable;

import io.github.kikomola.civicraft.core.Board;
import io.github.kikomola.civicraft.core.City;
import io.github.kikomola.civicraft.core.Faction;
import io.github.kikomola.civicraft.core.FoundingProblem;
import io.github.kikomola.civicraft.core.GameState;
import io.github.kikomola.civicraft.core.Order;
import io.github.kikomola.civicraft.core.Unit;
import io.github.kikomola.civicraft.core.UnitType;
import io.github.kikomola.civicraft.network.Payloads;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.neoforge.network.PacketDistributor;

/** Partida que esta viendo este cliente. */
public final class ClientGame {
    private static final double SECONDS_PER_TILE = 0.35;
    /** Pausa antes de pasar turno solo: deja ver que ha ocurrido y arrepentirse. */
    private static final long AUTO_TURN_MILLIS = 1200;
    /** Nombres de ciudad por faccion en los archivos de idioma. */
    private static final int CITY_NAMES = 12;

    @Nullable
    private static ClientGame current;

    /** Unidad en marcha: casillas por las que pasa y momento en que empezo. */
    private record Walk(List<Integer> path, long start) {
        double progress() {
            return (Util.getMillis() - start) / 1000.0 / SECONDS_PER_TILE;
        }

        boolean finished() {
            return progress() >= path.size() - 1;
        }
    }

    /** Aviso breve para el jugador. */
    public record Notice(Component text, long time) {
    }

    private final Board board;
    private final BoardCamera camera;
    private final SurfaceCache surface;
    private final MapTexture minimap;
    private final Map<Integer, Walk> walks = new HashMap<>();
    private GameState state;
    private int viewer;
    private int selected = -1;
    /** Casilla de la ciudad seleccionada, o -1. Nunca hay unidad y ciudad seleccionadas a la vez. */
    private int selectedCity = -1;
    @Nullable
    private Notice notice;
    /** Casilla bajo el raton, o -1. */
    private int hovered = -1;
    private boolean showGrid = true;
    /** Ultima vez que paso algo o que el jugador toco algo. */
    private long lastActivity = Util.getMillis();
    /** La seleccion debe saltar a lo siguiente pendiente en cuanto acaben las animaciones. */
    private boolean advance;
    /** Turno cuyo final ya se ha pedido al servidor. */
    private int endedTurn = -1;

    private ClientGame(Board board, GameState state, int viewer) {
        this.board = board;
        this.state = state;
        this.viewer = viewer;
        this.surface = new SurfaceCache(board);
        this.camera = new BoardCamera(board, surface);
        this.minimap = new MapTexture(board.map());
        focusOnOwn();
    }

    /** Al entrar: una unidad propia, si no una ciudad propia y, para un observador, lo primero que haya. */
    private void focusOnOwn() {
        for (Unit unit : state.units()) {
            if (unit.owner() == viewer) {
                select(unit);
                camera.jumpTo(unit.tile());
                return;
            }
        }
        for (City city : state.cities()) {
            if (city.owner() == viewer) {
                selectCity(city);
                camera.jumpTo(city.tile());
                return;
            }
        }
        camera.jumpTo(!state.units().isEmpty() ? state.units().getFirst().tile()
                : !state.cities().isEmpty() ? state.cities().getFirst().tile()
                : board.grid().index(0, board.grid().rows() / 2));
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
        GameState previous = state;
        Unit active = selected();
        state = next;
        viewer = newViewer;
        touch();
        boolean done = active != null && active.owner() == viewer && active.needsOrders()
                && (selected() == null || !selected().needsOrders());
        advance |= done || previous.turn() != next.turn();
        for (City city : next.cities()) {
            City before = previous.cityAt(city.tile());
            if (city.owner() != viewer) {
                continue;
            }
            if (before == null) {
                notice = new Notice(Component.translatable("civicraft.notice.founded", cityName(city)), Util.getMillis());
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BELL_BLOCK, 1));
                selectCity(city);
                advance = false;
            } else if (before.population() < city.population()) {
                notice = new Notice(Component.translatable("civicraft.notice.grown", cityName(city), city.population()),
                        Util.getMillis());
            }
        }
    }

    // --- Ritmo del turno ---

    /** El jugador ha tocado algo: el paso automatico vuelve a esperar. */
    public void touch() {
        lastActivity = Util.getMillis();
    }

    /** Lo que aun reclama la atencion del jugador este turno. */
    public List<Unit> pending() {
        return viewer < 0 ? List.of() : state.idleUnits(viewer);
    }

    /** Si el turno va a pasar solo en un momento. */
    public boolean endingAlone() {
        return ClientSettings.autoTurn() && viewer >= 0 && pending().isEmpty() && selectedCity() == null;
    }

    /** Lleva la seleccion a lo siguiente pendiente y, si no queda nada, pasa turno. */
    public void tick() {
        if (walks.values().stream().anyMatch(walk -> !walk.finished())) {
            touch();
            return;
        }
        if (advance) {
            advance = false;
            if (!pending().isEmpty()) {
                selectNext();
            }
        }
        if (endingAlone() && Util.getMillis() - lastActivity > AUTO_TURN_MILLIS) {
            endTurn();
        }
    }

    public void order(Order order) {
        Unit unit = selected();
        if (unit != null && unit.owner() == viewer) {
            PacketDistributor.sendToServer(new Payloads.OrderUnit(unit.id(), order));
        }
    }

    @Nullable
    public Notice notice() {
        return notice;
    }

    /** Nombre de la ciudad. Si la faccion agota su lista, vuelve a empezar con un numero detras. */
    public Component cityName(City city) {
        int round = city.name() / CITY_NAMES;
        MutableComponent name = Component.translatable(
                "civicraft.city." + faction(city.owner()).id() + "." + city.name() % CITY_NAMES);
        return round == 0 ? name : name.append(" " + (round + 1));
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
        selectedCity = -1;
    }

    @Nullable
    public City selectedCity() {
        return state.cityAt(selectedCity);
    }

    public void selectCity(City city) {
        selected = -1;
        selectedCity = city.tile();
    }

    /** Clic en una casilla: si hay unidad y ciudad, los clics sucesivos alternan entre ambas. */
    public void selectAt(int tile) {
        Unit unit = state.unitAt(tile);
        City city = state.cityAt(tile);
        if (city != null && (unit == null || unit.id() == selected)) {
            selectCity(city);
        } else {
            select(unit);
        }
    }

    /** Si la unidad seleccionada es un colono de este jugador. */
    public boolean canTryFounding() {
        Unit unit = selected();
        return unit != null && unit.type() == UnitType.SETTLER && unit.owner() == viewer;
    }

    @Nullable
    public FoundingProblem foundingProblem() {
        return state.foundingProblem(selected(), board.map());
    }

    public void foundCity() {
        if (canTryFounding() && foundingProblem() == null) {
            PacketDistributor.sendToServer(new Payloads.FoundCity(selected));
        }
    }

    /** Pasa a la siguiente unidad que espera ordenes o, si no hay, a la siguiente propia. */
    public void selectNext() {
        List<Unit> own = state.units().stream().filter(u -> u.owner() == viewer).toList();
        if (own.isEmpty()) {
            return;
        }
        List<Unit> ready = pending();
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
        if (viewer >= 0 && endedTurn != state.turn()) {
            endedTurn = state.turn();
            PacketDistributor.sendToServer(new Payloads.EndTurn(endedTurn));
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
