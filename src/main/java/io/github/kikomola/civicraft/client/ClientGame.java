package io.github.kikomola.civicraft.client;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.function.IntToLongFunction;

import javax.annotation.Nullable;

import io.github.kikomola.civicraft.core.Affair;
import io.github.kikomola.civicraft.core.Assault;
import io.github.kikomola.civicraft.core.Barbarians;
import io.github.kikomola.civicraft.core.Board;
import io.github.kikomola.civicraft.core.Bond;
import io.github.kikomola.civicraft.core.Camp;
import io.github.kikomola.civicraft.core.Caravan;
import io.github.kikomola.civicraft.core.City;
import io.github.kikomola.civicraft.core.CityState;
import io.github.kikomola.civicraft.core.Deal;
import io.github.kikomola.civicraft.core.Diplomacy;
import io.github.kikomola.civicraft.core.Errand;
import io.github.kikomola.civicraft.core.Eureka;
import io.github.kikomola.civicraft.core.Explorer;
import io.github.kikomola.civicraft.core.Faction;
import io.github.kikomola.civicraft.core.FoundingProblem;
import io.github.kikomola.civicraft.core.Fusion;
import io.github.kikomola.civicraft.core.GameState;
import io.github.kikomola.civicraft.core.HexGrid;
import io.github.kikomola.civicraft.core.Improvement;
import io.github.kikomola.civicraft.core.Journey;
import io.github.kikomola.civicraft.core.Order;
import io.github.kikomola.civicraft.core.Parley;
import io.github.kikomola.civicraft.core.Project;
import io.github.kikomola.civicraft.core.ProjectProblem;
import io.github.kikomola.civicraft.core.Race;
import io.github.kikomola.civicraft.core.Rehearsal;
import io.github.kikomola.civicraft.core.Relation;
import io.github.kikomola.civicraft.core.Nation;
import io.github.kikomola.civicraft.core.Policy;
import io.github.kikomola.civicraft.core.Court;
import io.github.kikomola.civicraft.core.Culture;
import io.github.kikomola.civicraft.core.Government;
import io.github.kikomola.civicraft.core.Idea;
import io.github.kikomola.civicraft.core.Study;
import io.github.kikomola.civicraft.core.Resource;
import io.github.kikomola.civicraft.core.Sight;
import io.github.kikomola.civicraft.core.Strike;
import io.github.kikomola.civicraft.core.Table;
import io.github.kikomola.civicraft.core.Task;
import io.github.kikomola.civicraft.core.Technology;
import io.github.kikomola.civicraft.core.Tip;
import io.github.kikomola.civicraft.core.Trail;
import io.github.kikomola.civicraft.core.Unit;
import io.github.kikomola.civicraft.core.UnitType;
import io.github.kikomola.civicraft.core.Verdict;
import io.github.kikomola.civicraft.core.Victory;
import io.github.kikomola.civicraft.client.screen.EndScreen;
import io.github.kikomola.civicraft.client.screen.FusionScreen;
import io.github.kikomola.civicraft.client.screen.PeoplesScreen;
import io.github.kikomola.civicraft.client.screen.PlayersScreen;
import io.github.kikomola.civicraft.client.screen.DealScreen;
import io.github.kikomola.civicraft.client.screen.GovernmentScreen;
import io.github.kikomola.civicraft.client.screen.IdeaScreen;
import io.github.kikomola.civicraft.client.screen.ResearchScreen;
import io.github.kikomola.civicraft.client.screen.VictoryScreen;
import io.github.kikomola.civicraft.network.Payloads;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.neoforge.network.PacketDistributor;

/** Partida que esta viendo este cliente. */
public final class ClientGame {
    /** Pausa antes de pasar turno solo: deja ver que ha ocurrido y arrepentirse. */
    private static final Component AWAITED = Component.translatable("civicraft.notice.awaited");
    private static final long AUTO_TURN_MILLIS = 1200;
    private static final long NOTICE_MILLIS = 4000;
    /** Lo que la seleccion se queda donde se acaba de construir o saquear, para que se vea el resultado. */
    private static final long WORK_MILLIS = 1500;
    /** Mensajes que se dejan esperar a que acabe un ataque. Con mas, se va directamente al ultimo. */
    private static final int MAX_WAITING = 60;
    /** Lo que parpadea en el minimapa el sitio de un ataque recibido. */
    private static final long ALARM_MILLIS = 5000;
    /** Lo que se deja ver la jugada decisiva antes de anunciar el resultado. */
    private static final long FINALE_MILLIS = 2600;
    /** Nombres de ciudad por faccion en los archivos de idioma. */
    private static final int CITY_NAMES = 12;

    @Nullable
    private static ClientGame current;

    /** Turnos que se queda un consejo, lo que hay que tenerlo delante para darlo por leido y lo que tarda el siguiente si se cierra. */
    private static final int TIP_TURNS = 3;
    private static final long TIP_MILLIS = 4_000;
    private static final long TIP_PAUSE_MILLIS = 12_000;

    /** Unidad en marcha: casillas por las que pasa y momento en que empezo. */
    private record Walk(List<Integer> path, long start) {
        double progress() {
            return (Clock.now() - start) / (double) Battle.MILLIS_PER_TILE;
        }

        boolean finished() {
            return progress() >= path.size() - 1;
        }
    }

    /** Aviso breve para el jugador. {@code time} es cuando debe aparecer. */
    public record Notice(Component text, long time) {
    }

    /** Cifra de dano que sube y se desvanece sobre una casilla. {@code t} va de 0 a 1. */
    public record DamageMark(int tile, int amount, float t) {
    }

    /**
     * Algo que espera una decision: una unidad sin ordenes, una ciudad sin trabajo o, si faltan ambas, el rumbo del pueblo.
     *
     * @param armed   si lo que tiene la ciudad es alguien a tiro
     * @param council la pantalla en la que se decide, o {@code null} si es en el tablero
     */
    public record Pending(@Nullable Unit unit, @Nullable City city, boolean armed, @Nullable Council council) {
        Pending(@Nullable Unit unit, @Nullable City city, boolean armed) {
            this(unit, city, armed, null);
        }

        Pending(Council council) {
            this(null, null, false, council);
        }
    }

    /** Lo que se decide fuera del tablero: que investigar, que idea madurar, con que gobierno y cartas, y que contestar a los demas. */
    public enum Council {
        SCIENCE, CULTURE, GOVERNMENT, DIPLOMACY
    }

    private final Board board;
    private final BoardCamera camera;
    private final SurfaceCache surface;
    private final FogLayer fog;
    /** El mapa entero, para el suelo de las zonas que aun no han cargado; la niebla lo cubre despues. */
    private final MapTexture flatMap;
    private final MapTexture minimap;
    private final Map<Integer, Walk> walks = new HashMap<>();
    /** Cuando aparecio cada warden que aun esta saliendo de la tierra. */
    private final Map<Integer, Long> births = new HashMap<>();
    /** Ataque en escena, o {@code null}. */
    @Nullable
    private Battle battle;
    /** Lo que puede atacar la unidad seleccionada. Se calcula al cambiar de estado o de seleccion. */
    private Map<Integer, Strike> strikes = Map.of();
    @Nullable
    private GameState strikesState;
    private int strikesUnit = -1;
    private int strikesCity = -1;
    private GameState state;
    private int viewer;
    private Race race;
    /** Quien juega y quien ha terminado el turno. */
    private Table table;
    private final CityWorks works;
    /** Lo que ha llegado del servidor mientras se representaba un ataque y aun no se ha mostrado. */
    private final Deque<Payloads.Sync> waiting = new ArrayDeque<>();
    /** Si se esta poniendo al dia sin representar los ataques. */
    private boolean skipping;
    /** Cuando ensenar el final de la partida, o -1 si no hay nada que ensenar. */
    private long finale = -1;
    private int selected = -1;
    /** Casilla de la ciudad seleccionada, o -1. Nunca hay unidad y ciudad seleccionadas a la vez. */
    private int selectedCity = -1;
    private final List<Notice> notices = new ArrayList<>();
    /** Zona cuya casilla esta eligiendo el jugador. */
    @Nullable
    private Project placing;
    /** Si se estan ensenando las casillas que puede comprar la ciudad elegida. */
    private boolean browsingLand;
    /** Cerrar la ciudad en cuanto el servidor confirme que ya tiene trabajo. */
    private boolean closeWhenBusy;
    /** Casilla bajo el raton, o -1. */
    private int hovered = -1;
    /** El camino que se dibuja, y para que estado, unidad y casilla se calculo. */
    @Nullable
    private Route route;
    @Nullable
    private GameState venturesState;
    private int venturesUnit = -1;
    private List<Caravan> ventures = List.of();
    /** El comerciante al que se acaba de decir que lo deje: de ese no hace falta avisar. */
    private int dismissed = -1;
    private GameState routeState;
    private int routeUnit = -1;
    private int routeTile = -1;
    private boolean showGrid = true;
    /** Si se ven los iconos de los recursos sobre el tablero. */
    private boolean showResources = true;
    /** Ultima vez que paso algo o que el jugador toco algo. */
    private long lastActivity = Clock.now();
    /** La seleccion debe saltar a lo siguiente pendiente en cuanto acaben las animaciones. */
    private boolean advance = true;
    /** Los que lleva abierta la partida. */
    private int ticks;
    private long workedAt = -WORK_MILLIS;
    /** Turno cuyo final ya se ha pedido al servidor. */
    private int endedTurn = -1;
    /** Turno al que se ha vuelto despues de terminarlo: ya no pasa solo. */
    private int heldTurn = -1;
    /** Turno en el que ya se ha avisado de que los demas esperan. */
    private int calledTurn = -1;
    /** Ultimo ataque recibido: donde y cuando. */
    private int alarmTile = -1;
    private long alarmTime;

    /** Consejo que viene a cuento, o {@code null}, y desde cuando. */
    @Nullable
    private Tip tip;
    private long tipTime;
    private int tipTurn;
    /** Hasta cuando no dar otro, tras cerrar uno. */
    private long tipPause;

    private ClientGame(Board board, Payloads.Sync message) {
        this.board = board;
        this.state = message.state();
        this.race = message.race();
        this.table = message.table();
        this.viewer = message.viewer();
        this.surface = new SurfaceCache(board);
        this.fog = new FogLayer(board.grid(), state.fog());
        this.camera = new BoardCamera(board, surface, fog);
        this.flatMap = new MapTexture(board.map());
        this.minimap = new MapTexture(board.map());
        flatMap.pierce();
        minimap.veil(state.fog());
        this.works = new CityWorks(this);
        works.rebuild(new GameState(0, List.of(), List.of()), state, Clock.now()); // por si algun chunk ha llegado antes
        focusOnOwn();
        if (race.outcome() != null && race.outcome().turn() == state.turn()) {
            finale = Clock.now() + FINALE_MILLIS; // se dejo justo al acabar
        }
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
            current = new ClientGame(Board.of(message.setup()), message);
        } else {
            current.accept(message);
        }
    }

    /** Monta una partida de mentira para el {@link Playground}: no la lleva ningun servidor. */
    static ClientGame rehearse(Board board, GameState state) {
        clear();
        current = new ClientGame(board, sync(board, state, Rehearsal.NO_RACE, Payloads.Events.NONE));
        current.select(null);
        return current;
    }

    private static Payloads.Sync sync(Board board, GameState state, Race race, Payloads.Events events) {
        return new Payloads.Sync(board.setup(), state, race, Table.of(board.setup().players().size()), 0, events);
    }

    /** Vuelve de golpe al principio de una escena. */
    void rewind(GameState start) {
        battle = null;
        walks.clear();
        births.clear();
        notices.clear();
        race = Rehearsal.NO_RACE;
        finale = -1;
        state = start;
        select(null);
    }

    /** Representa una escena que ya esta en su principio. */
    void perform(Rehearsal.Scene scene) {
        update(sync(board, scene.after(), scene.race(), new Payloads.Events(Optional.ofNullable(scene.assault()), scene.trails())));
        select(null);
    }

    /** Si queda alguien por llegar, por caer o por salir de la tierra. */
    boolean isActing() {
        return battle != null || walks.values().stream().anyMatch(walk -> !walk.finished())
                || state.units().stream().anyMatch(unit -> emerging(unit) >= 0);
    }

    /** Un ataque no puede empezar mientras se ve otro, ni el turno siguiente, y lo que venga detras de ellos, tampoco. */
    private void accept(Payloads.Sync message) {
        if (waiting.isEmpty() && (battle == null || message.events().assault().isEmpty() && message.state().turn() == state.turn())) {
            update(message);
            return;
        }
        waiting.add(message);
        if (waiting.size() > MAX_WAITING) {
            skip();
        }
    }

    /** Si se esta viendo lo que han hecho los rivales antes de empezar el turno. */
    public boolean isWatchingRivals() {
        return isReady() && !waiting.isEmpty();
    }

    /** Se salta los ataques que falten por ver. */
    private void skip() {
        if (battle != null) {
            BattleEffects.end(this, battle);
            battle = null;
        }
        skipping = true;
        while (!waiting.isEmpty()) {
            update(waiting.poll());
        }
        skipping = false;
        walks.clear();
    }

    static void clear() {
        if (current != null) {
            current.minimap.close();
            current.flatMap.close();
            current.fog.close();
            current = null;
        }
    }

    private void update(Payloads.Sync message) {
        Payloads.Events events = message.events();
        GameState next = message.state();
        Race nextRace = message.race();
        int newViewer = message.viewer();
        table = message.table();
        if (newViewer == viewer && events.equals(Payloads.Events.NONE) && next.equals(state) && nextRace.equals(race)) {
            callIfAwaited(); // solo ha cambiado quien esta o quien ha terminado
            return;
        }
        minimap.veil(next.fog());
        if (newViewer != viewer) {
            works.rebuild(state, next, Clock.now());
            battle = null;
            walks.clear();
            state = next;
            race = nextRace;
            finale = -1;
            fog.reset(next.fog());
            viewer = newViewer;
            endedTurn = -1;
            heldTurn = -1;
            select(null);
            focusOnOwn();
            return;
        }
        Strike strike = events.assault().map(Assault::strike).orElse(null);
        events.assault().ifPresent(this::stage);
        long now = Clock.now();
        Map<Walk, Unit> scouts = new HashMap<>();
        for (Unit unit : next.units()) {
            Unit passenger = unit.cargo();
            if (passenger != null && state.unit(passenger.id()) != null) {
                // Acaba de embarcar: sube por su pie hasta la barca.
                List<Integer> path = pathOf(state.unit(passenger.id()), passenger, events.trails());
                if (path != null) {
                    walks.put(passenger.id(), new Walk(path, now));
                }
            }
            Unit ferry = state.carrier(unit.id());
            Unit before = ferry != null ? ferry : state.unit(unit.id());
            if ((before == null || before.tile() != unit.tile()) && (strike == null || strike.attacker() != unit.id())) {
                List<Integer> path = ferry != null ? List.of(ferry.tile(), unit.tile()) : pathOf(before, unit, events.trails());
                if (path != null) {
                    Walk walk = new Walk(path, now);
                    walks.put(unit.id(), walk);
                    leaps(path);
                    if (unit.owner() == viewer) {
                        scouts.put(walk, unit);
                    }
                    if (unit.id() == selected && (unit.order() == Order.EXPLORE || unit.order() == Order.TRAVEL)) {
                        camera.lookAt(unit.tile());
                    }
                }
            }
        }
        fog.moveTo(next.fog(), battle != null ? tile -> battle.impact()
                : !scouts.isEmpty() ? unveiling(scouts, next) : tile -> now);
        reportRace(nextRace, next, battle != null ? battle.impact() : now);
        reportFaith(next, newViewer);
        reportDiplomacy(next.diplomacy());
        reportCourts(next.diplomacy());
        reportCaravans(next);
        race = nextRace;
        GameState previous = state;
        Unit active = selected();
        works.rebuild(previous, next, battle != null ? battle.impact() : now);
        state = next;
        viewer = newViewer;
        touch();
        if (selected() == null && next.carrier(selected) != null) {
            selected = next.carrier(selected).id(); // ha embarcado: el turno sigue con la barca
        }
        boolean done = active != null && active.owner() == viewer && active.needsOrders()
                && (selected() == null || !selected().needsOrders());
        advance |= done || previous.turn() != next.turn();
        if (active != null && active.owner() == viewer) {
            Improvement worked = next.improvementAt(active.tile());
            if (worked != null && !worked.equals(previous.improvementAt(active.tile()))) {
                workedAt = now;
                if (next.territoryOf(active.tile()).owner() != viewer) {
                    notify(Component.translatable("civicraft.notice.plundered", improvementName(worked.kind())));
                }
            }
        }
        for (Unit unit : next.units()) {
            Unit before = previous.unit(unit.id());
            // Solo la detiene el jugador, un golpe o, al pasar turno o en plena marcha, no tener ya adonde ir o ver a alguien.
            boolean roamed = events.trails().stream().anyMatch(trail -> trail.unit() == unit.id())
                    || before != null && (before.order() == Order.EXPLORE || before.order() == Order.TRAVEL) && previous.turn() != next.turn();
            if (unit.owner() == viewer && unit.order() == Order.NONE && roamed && before != null && unit.tile() != before.goal()) {
                boolean explored = before.goal() < 0 && unit.type().isScout() && Explorer.route(next, unit, board.map(), faction(viewer)) == null;
                notify(Component.translatable(explored ? "civicraft.notice.explored" : "civicraft.notice.stopped", unitName(unit)));
            }
        }
        for (Technology technology : Technology.values()) {
            if (next.research(viewer).has(technology) && !previous.research(viewer).has(technology)) {
                notify(Component.translatable("civicraft.notice.discovered", technologyName(technology)));
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.ENCHANTMENT_TABLE_USE, 1));
            }
        }
        for (Idea idea : Idea.values()) {
            if (next.culture(viewer).has(idea) && !previous.culture(viewer).has(idea)) {
                notify(Component.translatable("civicraft.notice.idea", ideaName(idea)));
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.AMETHYST_BLOCK_CHIME, 1));
            }
        }
        MutableComponent sparks = Component.empty();
        for (Technology technology : Technology.values()) {
            if (next.research(viewer).isSparked(technology) && !previous.research(viewer).isSparked(technology)) {
                sparks.append(sparks.getSiblings().isEmpty() ? "" : ", ").append(technologyName(technology));
            }
        }
        if (!sparks.getSiblings().isEmpty()) {
            notify(Component.translatable("civicraft.notice.spark", sparks, Eureka.DISCOUNT));
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.FIRECHARGE_USE, 1.4F, 0.4F));
        }
        for (City city : next.cities()) {
            City before = previous.cityAt(city.tile());
            if (city.owner() != viewer) {
                if (before == null && !CityState.is(city.owner())) { // de esas ya se avisa al conocerlas
                    notify(Component.translatable("civicraft.notice.sighted", cityName(city), playerName(city.owner())));
                }
                continue;
            }
            if (before != null && before.owner() != viewer) {
                continue; // conquistada: ya se ha avisado al representar el ataque
            }
            if (before == null) {
                notify(Component.translatable("civicraft.notice.founded", cityName(city)));
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BELL_BLOCK, 1));
                selectCity(city);
                advance = false;
                continue;
            }
            if (before.population() < city.population()) {
                notify(Component.translatable("civicraft.notice.grown", cityName(city), city.population()));
            }
            reportImprovements(before, city);
            for (Project project : city.industry().shelved().keySet()) {
                if (project.resource != Resource.NONE && !before.industry().shelved().containsKey(project)
                        && next.sources(viewer, project.resource, board.map()) == 0) {
                    notify(Component.translatable("civicraft.notice.halted", cityName(city),
                            projectName(project, faction(viewer)), resourceName(project.resource)));
                }
            }
            for (Project project : city.industry().built().keySet()) {
                if (!before.industry().has(project)) {
                    notify(Component.translatable("civicraft.notice.finished", cityName(city),
                            projectName(project, faction(viewer))));
                }
            }
            // Si ya ha disparado a todos y no le falta trabajo, no hay por que seguir en ella.
            if (city.tile() == selectedCity && city.fired().size() > before.fired().size() && !city.industry().queue().isEmpty()
                    && next.volleys(city, board.setup(), board.map()).isEmpty()) {
                select(null);
                advance = true;
            }
            if (closeWhenBusy && city.tile() == selectedCity && !city.industry().queue().isEmpty()) {
                closeWhenBusy = false;
                select(null);
                advance = true;
            }
        }
        reportWonders(previous, next);
        reportCamps(previous, next, battle != null ? battle.impact() : now);
        for (Unit unit : next.units()) {
            // Una unidad que no estaba puede ser nueva o haber salido de la niebla.
            boolean created = unit.id() >= previous.nextUnit();
            if (created && unit.type() == UnitType.WARDEN) {
                births.put(unit.id(), Clock.now());
                BattleEffects.emerge(this, unit.tile());
                if (unit.owner() == viewer) {
                    // Que el jugador no se pierda como sale de la tierra.
                    select(unit);
                    camera.lookAt(unit.tile());
                    advance = false;
                }
            }
            Unit before = previous.unit(unit.id());
            if (before != null && (before.herd() != unit.herd() || before.type() != unit.type())) {
                BattleEffects.union(this, unit.tile());
                if (unit.owner() == viewer) {
                    notify(Component.translatable("civicraft.notice.union", unitName(unit)));
                }
            }
            if (created && unit.owner() == viewer) {
                notify(Component.translatable("civicraft.notice.unit", unitName(unit)));
            }
        }
        callIfAwaited();
    }

    /** Avisa de las maravillas que termina quien sea. Si se le ha adelantado a quien mira, tambien de lo que recupera. */
    private void reportWonders(GameState previous, GameState next) {
        for (Project project : Project.values()) {
            int owner = project.isWonder() && previous.wonderOwner(project) < 0 ? next.wonderOwner(project) : -1;
            if (owner < 0) {
                continue;
            }
            int lost = previous.cities().stream().filter(city -> city.owner() == viewer && owner != viewer).mapToInt(city -> city.industry().progress(project)).max().orElse(0);
            if (owner != viewer) { // de las propias ya se ha avisado, como de cualquier obra
                notify(Component.translatable(lost > 0 ? "civicraft.notice.wonder_lost" : "civicraft.notice.wonder", playerName(owner),
                        projectName(project, faction(owner)), lost / GameState.SALVAGE));
            }
            next.cities().stream().map(city -> city.industry().built().getOrDefault(project, -1)).filter(tile -> tile >= 0 && next.fog().isVisible(tile))
                    .findFirst().ifPresentOrElse(tile -> BattleEffects.unveil(this, tile), () -> BattleEffects.play(SoundEvents.BELL_RESONATE, 1));
        }
    }

    /** Avisa de los campamentos que se descubren y de los que se arrasan. */
    private void reportCamps(GameState previous, GameState next, long when) {
        for (Camp camp : next.camps()) {
            if (previous.campAt(camp.tile()) == null) {
                notify(Component.translatable("civicraft.notice.camp"), when);
            }
        }
        for (Camp camp : previous.camps()) {
            Unit unit = next.unitAt(camp.tile());
            if (next.campAt(camp.tile()) == null && unit != null && unit.owner() == viewer) {
                boolean busy = next.cities().stream().anyMatch(city -> city.owner() == viewer && !city.industry().queue().isEmpty());
                notify(Component.translatable(busy ? "civicraft.notice.razed" : "civicraft.notice.razed_idle", Barbarians.BOUNTY), when);
                BattleEffects.razed(this, camp.tile());
            }
        }
    }

    /** Avisa, una vez por turno, de que ya solo falta quien mira por terminarlo. */
    private void callIfAwaited() {
        if (viewer < 0 || !isShared() || !awaited().equals(List.of(viewer))) {
            notices.removeIf(notice -> notice.text() == AWAITED); // ya no es cierto
        } else if (calledTurn != state.turn()) {
            calledTurn = state.turn();
            notify(AWAITED);
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BELL, 1));
        }
    }

    /** Avisa de quien ha caido y de cada paso hacia la victoria cientifica, y prepara el final si lo hay. */
    private void reportRace(Race next, GameState nextState, long when) {
        for (int i = 0; i < next.standings().size(); i++) {
            int player = i;
            if (race.isAlive(player) && !next.isAlive(player)) {
                notify(Component.translatable("civicraft.notice.eliminated", playerName(player)), when);
            }
            int steps = next.standings().get(player).steps();
            Race.Standing before = race.standings().get(player);
            int journey = next.standings().get(player).journey();
            if (steps > before.steps() && steps < Victory.STEPS && (player != viewer || steps > 1)) {
                notify(player == viewer ? Guise.text("civicraft.notice.race.own." + steps, GameState.EYES_SCIENCE)
                        : Guise.text("civicraft.notice.race." + steps, playerName(player), journey), when);
                City gate = nextState.launchpad(player);
                if (steps == Victory.LAUNCHED && gate != null) {
                    BattleEffects.departure(this, gate.industry().siteOf(Project.END_PORTAL));
                } else if (steps == Victory.LAUNCHED - 1) {
                    nextState.cities().stream().filter(city -> city.owner() == player && city.industry().has(Project.ENDER_EYES)).findFirst()
                            .ifPresent(city -> BattleEffects.opening(this, city.industry().siteOf(Project.END_PORTAL)));
                } else {
                    BattleEffects.play(SoundEvents.END_PORTAL_FRAME_FILL, 0.7F);
                }
            } else if (before.journey() > 0 && journey == 0 && steps < Victory.STEPS) {
                notify(player == viewer ? Component.translatable("civicraft.notice.race.own.lost") : Component.translatable("civicraft.notice.race.lost", playerName(player)), when);
                BattleEffects.play(SoundEvents.BEACON_DEACTIVATE, 1);
            }
        }
        long peoples = next.standings().stream().filter(Race.Standing::alive).count();
        for (int player = 0; player < next.standings().size(); player++) {
            // Con dos pueblos no avisa: a cada uno le falta siempre solo el otro.
            if (player != viewer && peoples > 2 && next.peoplesOf(player) == Victory.flocks((int) peoples) - 1 && race.peoplesOf(player) < next.peoplesOf(player)) {
                notify(Component.translatable("civicraft.notice.faith", religionName(player), playerName(player)), when);
                BattleEffects.play(SoundEvents.BELL_RESONATE, 1);
            }
        }
        boolean decided = race.outcome() == null && next.outcome() != null;
        if (decided || race.isAlive(viewer) && !next.isAlive(viewer)) {
            finale = when + FINALE_MILLIS;
        }
        if (decided && next.outcome().victory() == Victory.SCIENTIFIC) {
            for (City city : nextState.cities()) {
                int portal = city.industry().siteOf(Project.END_PORTAL);
                if (city.industry().hasArrived() && city.owner() == next.outcome().winner() && fog.isUncovered(portal)) {
                    select(null);
                    camera.lookAt(portal);
                    BattleEffects.homecoming(this, portal);
                }
            }
        }
    }

    /** Avisa de las ciudades que cambian de fe y representa los sermones. {@link #state} es todavia el anterior. */
    private void reportFaith(GameState next, int newViewer) {
        for (City city : next.cities()) {
            City before = state.cityAt(city.tile());
            if (before == null || before.faith().equals(city.faith())) {
                continue;
            }
            boolean sermon = state.turn() == next.turn() && before.owner() == city.owner();
            if (sermon) {
                BattleEffects.sermon(this, city.tile());
                workedAt = Clock.now();
            }
            int religion = city.religion();
            int gained = city.faith().of(newViewer) - before.faith().of(newViewer);
            if (religion >= 0 && religion != before.religion() && (city.owner() == newViewer || religion == newViewer)) {
                notify(Component.translatable("civicraft.notice.converted", cityName(city), religionName(religion)));
            } else if (sermon && gained > 0) {
                notify(Component.translatable("civicraft.notice.preached", cityName(city), city.faith().of(newViewer), city.population()));
            }
        }
    }

    /** Avisa de lo que han construido los constructores de una ciudad propia y de lo que le han saqueado. */
    private void reportImprovements(City before, City city) {
        for (Improvement improvement : city.improvements()) {
            Improvement old = before.improvementAt(improvement.tile());
            if (improvement.equals(old)) {
                continue;
            }
            notify(Component.translatable("civicraft.notice." + (improvement.pillaged() ? "pillaged" : old == null ? "improved" : "repaired"),
                    cityName(city), improvementName(improvement.kind())));
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(
                    improvement.pillaged() ? SoundEvents.FIRE_AMBIENT : SoundEvents.VILLAGER_WORK_MASON, 1));
        }
    }

    /**
     * Por donde ha ido una unidad que ha cambiado de casilla, o {@code null} si no se sabe.
     *
     * @param before {@code null} si no se la veia
     */
    @Nullable
    private List<Integer> pathOf(@Nullable Unit before, Unit now, List<Trail> trails) {
        for (Trail trail : trails) {
            if (trail.unit() == now.id()) {
                return trail.path();
            }
        }
        if (before == null) {
            return null;
        }
        var reachable = state.reachable(before, board.map(), faction(now.owner()));
        return reachable.containsKey(now.tile()) ? GameState.path(reachable, now.tile()) : null;
    }

    /** Cuando debe cambiar cada casilla para que la niebla se abra al paso de quienes caminan. */
    private IntToLongFunction unveiling(Map<Walk, Unit> scouts, GameState next) {
        Map<Walk, List<BitSet>> seen = new HashMap<>();
        scouts.forEach((walk, scout) -> seen.put(walk,
                walk.path().stream().map(tile -> Sight.from(tile, scout, next, board.map())).toList()));
        return tile -> {
            boolean lost = !next.fog().isVisible(tile) && state.fog().isExplored(tile);
            long when = lost ? 0 : Long.MAX_VALUE;
            for (var entry : seen.entrySet()) {
                int last = entry.getValue().size() - 1;
                int step = lost ? last : 0; // lo que se deja de ver se apaga al llegar
                while (step <= last && !lost && !entry.getValue().get(step).get(tile)) {
                    step++;
                }
                if (step <= last) {
                    long moment = entry.getKey().start() + (long) (Math.max(0, step - 0.5) * Battle.MILLIS_PER_TILE);
                    when = lost ? Math.max(when, moment) : Math.min(when, moment);
                }
            }
            return when == Long.MAX_VALUE ? 0 : when; // no la descubre nadie que camine: de inmediato
        };
    }

    private void notify(Component text) {
        notify(text, Clock.now());
    }

    private void notify(Component text, long when) {
        notices.add(new Notice(text, when));
    }

    // --- Combate ---

    /** Prepara la representacion de un ataque. {@link #state} es todavia el anterior. */
    private void stage(Assault assault) {
        Strike strike = assault.strike();
        Unit mover = assault.attacker();
        Unit attacker = mover != null && mover.type().isTransport() ? mover.cargo() : mover; // el asalto es cosa del pasajero
        Unit defender = state.unitAt(strike.target());
        City city = state.cityAt(strike.target());
        if (city == null && defender == null) {
            return;
        }
        City battery = attacker == null ? state.territoryOf(strike.from()) : null;
        int owner = attacker != null ? attacker.owner() : battery != null ? battery.owner() : -1;
        boolean suffered = owner != viewer && (city != null ? city.owner() : defender.owner()) == viewer;
        boolean own = suffered || owner == viewer;
        if (attacker != null) {
            walks.remove(mover.id());
        }
        // Si no se ve al wither que le ha salido al paso, al menos se ve lo que le ha hecho.
        Unit guard = attacker == null || strike.taken() == 0 ? null : state.interceptor(attacker, strike.target(), board.map());
        // Lo que hagan otros entre si solo se representa si se esta mirando.
        if (!skipping && (own || camera.shows(strike.target()))) {
            battle = new Battle(strike, mover, owner, defender, strike.behind() < 0 ? null : state.unitAt(strike.behind()), city,
                    guard == defender ? null : guard, board.grid().distance(strike.from(), strike.target()), assault.approach());
            if (suffered && isReady() && !camera.shows(strike.target())) {
                camera.lookAt(strike.target());
            }
        }
        long when = battle != null ? battle.impact() : Clock.now();
        boolean robbery = city == null && defender.type() == UnitType.MERCHANT && (strike.captured() || strike.targetFalls()) && !strike.isVolley();
        if (suffered) {
            alarmTile = strike.target();
            alarmTime = Clock.now();
            if (!strike.captured() && !robbery) {
                notify(Component.translatable(city != null ? "civicraft.notice.attacked" : strike.targetFalls() ? "civicraft.notice.slain"
                                : defender.type() == UnitType.CLERIC ? "civicraft.notice.shooed" : "civicraft.notice.attacked",
                        attacker != null ? unitName(attacker) : battery != null ? cityName(battery) : Component.translatable("civicraft.notice.unseen_city"),
                        city != null ? cityName(city) : unitName(defender)), when);
            }
        }
        if (own && guard != null) {
            notify(Component.translatable(strike.attackerFalls() ? "civicraft.notice.downed" : "civicraft.notice.intercepted", unitName(guard), unitName(attacker)), when);
        }
        if (strike.captured() || robbery) {
            Component prize = city != null ? cityName(city) : unitName(defender);
            boolean gain = owner == viewer;
            if (gain || (city != null ? city.owner() : defender.owner()) == viewer) {
                notify(robbery ? Component.translatable(gain ? "civicraft.notice.robbed" : "civicraft.notice.robbed.own", prize, Caravan.LOOT)
                        : Component.translatable(gain ? "civicraft.notice.captured" : "civicraft.notice.lost", prize), when);
            }
        }
        if (city != null && city.walls() > 0 && strike.dealt() >= city.walls()
                && (owner == viewer || city.owner() == viewer)) {
            notify(Component.translatable("civicraft.notice.breached", cityName(city)), when);
        }
        if (city != null && attacker.type() == UnitType.ELDER_GUARDIAN) {
            notify(Component.translatable("civicraft.notice.cursed", cityName(city), City.FATIGUE_TURNS), when);
        }
    }

    /** Se llama en cada fotograma: niebla, efectos del impacto y final de la escena. */
    void animate(double seconds) {
        fog.update(seconds);
        if (battle == null) {
            return;
        }
        if (battle.justAimed()) {
            BattleEffects.aim(this, battle);
        }
        if (battle.justLanded()) {
            BattleEffects.impact(this, battle);
        }
        if (battle.isOver()) {
            BattleEffects.end(this, battle);
            battle = null;
            touch();
            while (battle == null && !waiting.isEmpty()) {
                update(waiting.poll());
            }
        }
    }

    /** Casilla propia atacada hace un momento que debe parpadear ahora en el minimapa, o -1. */
    public int alarm() {
        long elapsed = Clock.now() - alarmTime;
        return elapsed < ALARM_MILLIS && elapsed % 600 < 380 ? alarmTile : -1;
    }

    @Nullable
    Battle battle() {
        return battle;
    }

    /** Si se esta viendo atacar a otro. */
    public boolean isRaided() {
        return isWatchingRivals() || battle != null && battle.owner != viewer;
    }

    public boolean isFighting() {
        return battle != null;
    }

    /** Altura de la superficie en un punto del mundo. */
    public double heightAt(double x, double z) {
        return surface.at(x, z);
    }

    /** Unidades que hay que dibujar, incluidas las que estan cayendo. */
    List<Battle.Actor> actors() {
        List<Battle.Actor> actors = new ArrayList<>();
        for (Unit unit : state.units()) {
            if (battle == null || !battle.involves(unit)) {
                Battle.Actor passenger = unit.cargo() == null ? null : walking(unit.cargo());
                if (passenger != null && passenger.walking()) {
                    actors.add(passenger); // aun no ha llegado a la barca
                    actors.add(walking(unit.carrying(null)));
                } else {
                    actors.add(walking(unit));
                }
            }
        }
        if (battle != null) {
            if (battle.attacker != null) {
                actors.add(battle.attackerNow());
                if (battle.boatNow() != null) {
                    actors.add(battle.boatNow());
                }
            }
            if (battle.second != null) {
                actors.add(battle.secondNow());
            }
            if (battle.guard != null) {
                actors.add(battle.guardNow());
            }
            if (battle.defender != null) {
                Unit after = state.unit(battle.defender.id());
                if (!battle.hasLanded() || !battle.strike.captured() || battle.city != null) {
                    actors.add(battle.defenderNow());
                } else if (after != null) { // de un clerigo capturado no queda nada
                    actors.add(Battle.Actor.idle(after));
                }
            }
        }
        return actors;
    }

    /** Milisegundos que lleva una unidad saliendo de la tierra, o -1 si ya esta fuera. */
    long emerging(Unit unit) {
        Long birth = births.get(unit.id());
        if (birth == null) {
            return -1;
        }
        long elapsed = Clock.now() - birth;
        if (elapsed >= UnitModels.EMERGE_MILLIS) {
            births.remove(unit.id());
            return -1;
        }
        return elapsed;
    }

    /** La unidad como hay que mostrarla: hasta que llega el golpe, la de antes. */
    public Unit shown(Unit unit) {
        if (battle != null && !battle.hasLanded()) {
            for (Unit before : new Unit[] {battle.attacker, battle.defender, battle.second}) {
                if (before != null && unit.id() == before.id()) {
                    return before;
                }
            }
        }
        return unit;
    }

    /** Ciudades como hay que mostrarlas: la atacada no cambia hasta que llega el golpe. */
    public List<City> shownCities() {
        if (battle == null || battle.hasLanded() || battle.city == null) {
            return state.cities();
        }
        return state.cities().stream().map(c -> c.tile() == battle.city.tile() ? battle.city : c).toList();
    }

    /** Si la unidad esta en pleno combate y por tanto puede no estar aun en su casilla. */
    public boolean isFighting(Unit unit) {
        return battle != null && battle.attacker != null && battle.attacker.id() == unit.id();
    }

    public List<DamageMark> damageMarks() {
        if (battle == null || !battle.hasLanded()) {
            return List.of();
        }
        float t = battle.aftermath();
        List<DamageMark> marks = new ArrayList<>();
        if (battle.strike.dealt() > 0) {
            marks.add(new DamageMark(battle.strike.target(), battle.strike.dealt(), t));
        }
        if (battle.strike.splash() > 0) {
            marks.add(new DamageMark(battle.strike.behind(), battle.strike.splash(), t));
        }
        if (battle.strike.taken() > 0 && battle.attacker.type() != UnitType.CREEPER) {
            int at = battle.strike.from();
            if (battle.isSortie()) {
                // Le dan alli, no en su nido: la cifra sale a un paso de la otra.
                HexGrid grid = board.map().grid();
                at = grid.within(battle.strike.target(), 1).stream().min(Comparator.comparingInt(tile -> grid.distance(tile, battle.strike.from()))).orElseThrow();
            }
            marks.add(new DamageMark(at, battle.strike.taken(), t));
        }
        return marks;
    }

    /** Casillas que puede atacar la unidad seleccionada o a las que puede disparar la ciudad, con lo que pasaria. */
    public Map<Integer, Strike> strikes() {
        if (strikesState != state || strikesUnit != selected || strikesCity != selectedCity) {
            strikesState = state;
            strikesUnit = selected;
            strikesCity = selectedCity;
            strikes = new HashMap<>();
            City city = selectedCity();
            if (city != null && city.owner() == viewer) {
                strikes = state.volleys(city, board.setup(), board.map());
            }
            Unit unit = selected();
            if (unit != null && unit.owner() == viewer) {
                List<Integer> targets = new ArrayList<>();
                state.units().stream().filter(u -> u.owner() != viewer).forEach(u -> targets.add(u.tile()));
                state.cities().stream().filter(c -> c.owner() != viewer).forEach(c -> targets.add(c.tile()));
                for (int target : targets) {
                    Strike strike = state.strike(unit, target, board.setup(), board.map());
                    if (strike != null) {
                        strikes.put(target, strike);
                    }
                }
            }
        }
        return strikes;
    }

    public static Component unitName(Unit unit) {
        ClientGame game = current();
        Component name = Guise.unit(unit.type(), game == null ? Faction.BARBARIANS : game.faction(unit.owner()));
        return unit.herd() ? Component.translatable("civicraft.unit.herd", name) : name;
    }

    // --- Ritmo del turno ---

    /** El jugador ha tocado algo: el paso automatico vuelve a esperar. */
    public void touch() {
        lastActivity = Clock.now();
    }

    /** Lo que aun reclama la atencion del jugador este turno. */
    public List<Pending> pending() {
        List<Pending> pending = new ArrayList<>();
        if (viewer >= 0) {
            // Lo primero, lo que urge.
            state.cities().stream().filter(city -> city.owner() == viewer && isUnderThreat(city)).forEach(city -> pending.add(new Pending(null, city, true)));
            state.idleUnits(viewer).forEach(unit -> pending.add(new Pending(unit, null, false)));
            state.idleCities(viewer).forEach(city -> pending.add(new Pending(null, city, false)));
            if (state.needsResearch(viewer)) {
                pending.add(new Pending(Council.SCIENCE));
            }
            if (state.needsIdea(viewer)) {
                pending.add(new Pending(Council.CULTURE));
            }
            if (state.needsPolicy(viewer)) {
                pending.add(new Pending(Council.GOVERNMENT));
            }
            if (suitor() >= 0) {
                pending.add(new Pending(Council.DIPLOMACY));
            }
        }
        return pending;
    }

    /** Si tiene a tiro a alguien que no solo este mirando. */
    private boolean isUnderThreat(City city) {
        return state.volleys(city, board.setup(), board.map()).keySet().stream().anyMatch(tile -> !state.unitAt(tile).type().isScout());
    }

    public boolean isSelected(Pending pending) {
        return pending.unit() != null ? pending.unit().id() == selected
                : pending.city() != null && pending.city().tile() == selectedCity;
    }

    public void goTo(Pending pending) {
        if (pending.council() != null) {
            open(pending.council());
        } else if (pending.unit() != null) {
            select(pending.unit());
            camera.lookAt(pending.unit().tile());
        } else {
            selectCity(pending.city());
            camera.lookAt(pending.city().tile());
            if (pending.armed()) {
                // A medio camino de aquel a quien mas dano hace: los demas quedan cerca.
                strikes().values().stream().max(Comparator.comparingInt(Strike::dealt)).ifPresent(strike -> camera.lookBetween(pending.city().tile(), strike.target()));
                camera.standBack();
            }
        }
    }

    /** Si el turno va a pasar solo en un momento. */
    public boolean endingAlone() {
        return ClientSettings.autoTurn() && viewer >= 0 && state.isAlive(viewer) && !isReady() && heldTurn != state.turn()
                && pending().isEmpty() && selectedCity() == null;
    }

    // --- Los demas ---

    public Table table() {
        return table;
    }

    /** Si hay alguien mas jugando ahora mismo. */
    public boolean isShared() {
        return playing() > 1;
    }

    /** Cuantas personas juegan ahora mismo. */
    public int playing() {
        return table.playing(race::isAlive);
    }

    /** Jugadores a los que se espera para pasar turno. */
    public List<Integer> awaited() {
        return table.awaited(race::isAlive);
    }

    /** Si quien mira ha terminado su turno y espera a los demas. */
    public boolean isReady() {
        return viewer >= 0 && table.seats().get(viewer).ready();
    }

    /** Como llamar a un jugador: por el nombre de quien lo lleva o, si no hay nadie, por el de su pueblo. */
    public Component playerName(int player) {
        if (player == Barbarians.OWNER) {
            return Component.translatable("civicraft.board.barbarians");
        }
        if (CityState.is(player)) {
            return Component.translatable("civicraft.city_state." + CityState.of(player).id());
        }
        Table.Seat seat = table.seats().get(player);
        return seat.isFree() ? peopleName(player) : Component.literal(seat.name());
    }

    /** De quien es una ciudad: como {@link #playerName}, salvo que las ciudades-estado son suyas y se dice de que viven. */
    public Component ruler(City city) {
        return CityState.is(city.owner()) ? trade(CityState.of(city.owner())) : playerName(city.owner());
    }

    /** "Ciudad-estado de herreros". */
    public static Component trade(CityState city) {
        return Component.translatable("civicraft.trade." + city.trade.id());
    }

    /** El nombre de un pueblo, con su numero si hay otro igual. */
    public Component peopleName(int player) {
        Component name = Component.translatable("civicraft.faction." + faction(player).id() + ".short");
        boolean twins = board.setup().players().stream().filter(faction -> faction == faction(player)).count() > 1;
        return twins ? Component.translatable("civicraft.board.twin", name, player + 1) : name;
    }

    /** Si quien mira puede cambiarse a un sitio. */
    public boolean canTake(int player) {
        return state.turn() == 1 && table.seats().get(player).isFree() && race.isAlive(player);
    }

    public void take(int player) {
        PacketDistributor.sendToServer(new Payloads.TakeSeat(player));
    }

    public void openPlayers() {
        Minecraft.getInstance().setScreen(new PlayersScreen());
    }

    CityWorks works() {
        return works;
    }

    /** Lleva la seleccion a lo siguiente pendiente y, si no queda nada, pasa turno. */
    public void tick() {
        if (finale >= 0) {
            touch();
            if (Clock.now() >= finale) {
                finale = -1;
                select(null);
                Minecraft.getInstance().setScreen(new EndScreen(this));
            }
            return;
        }
        if (++ticks % 12 == 0) {
            ail();
            advise();
        }
        if (battle != null || Clock.now() - workedAt < WORK_MILLIS || walks.values().stream().anyMatch(walk -> !walk.finished())) {
            touch();
            return;
        }
        if (advance) {
            advance = false;
            // Las otras pantallas no se abren solas: taparian el tablero.
            List<Pending> pending = pending().stream().filter(p -> p.council() == null).toList();
            if (!pending.isEmpty() && pending.stream().noneMatch(this::isSelected)) {
                selectNext();
            }
        }
        if (endingAlone() && Clock.now() - lastActivity > AUTO_TURN_MILLIS) {
            endTurn();
        }
    }

    /** Lo que se les nota a quienes estan envenenados o flotando. */
    void ail() {
        state.units().stream().filter(unit -> unit.poison() > 0).forEach(unit -> BattleEffects.sicken(this, unit.tile()));
        state.units().stream().filter(Unit::adrift).forEach(unit -> BattleEffects.lift(this, unit.tile()));
    }

    // --- Consejos ---

    /** El consejo que toca leer, o {@code null}. Mientras pasa algo en el tablero no se dan. */
    @Nullable
    public Tip tip() {
        return isFighting() || isWatchingRivals() || !ClientSettings.tips() ? null : tip;
    }

    /** Retira el que hay y busca otro cuando toca. Lo leido no vuelve; lo que dura un suspiro, si. */
    private void advise() {
        if (viewer < 0 || !ClientSettings.tips() || race.outcome() != null || isFighting()) {
            tip = null;
            return;
        }
        long now = Clock.now();
        if (tip != null && (!tip.applies(state, viewer, board.setup(), board.map()) || state.turn() >= tipTurn + TIP_TURNS)) {
            if (now - tipTime > TIP_MILLIS) {
                ClientSettings.setRead(tip);
            }
            tip = null;
        }
        if (now < tipPause) {
            return;
        }
        Set<Tip> read = ClientSettings.readTips();
        if (!ClientSettings.autoTurn()) {
            read.add(Tip.TURNS); // es para quien se sorprende de que el turno pase solo
        }
        Tip next = Tip.next(state, viewer, read, board.setup(), board.map());
        if (next != null && next != tip && (tip == null || next.isUrgent() && !tip.isUrgent())) {
            tip = next;
            tipTime = now;
            tipTurn = state.turn();
        }
    }

    /** Da por leido el consejo que hay. */
    public void closeTip() {
        if (tip != null) {
            ClientSettings.setRead(tip);
            tip = null;
            tipPause = Clock.now() + TIP_PAUSE_MILLIS;
        }
    }

    // --- Rutas comerciales ---

    /** El comerciante propio seleccionado, o {@code null}. */
    @Nullable
    public Unit merchant() {
        Unit unit = selected();
        return unit != null && unit.owner() == viewer && unit.type() == UnitType.MERCHANT ? unit : null;
    }

    /** Las rutas que puede abrir el comerciante seleccionado. Buscarlas no es gratis: solo se hace cuando cambia algo. */
    public List<Caravan> ventures() {
        if (venturesState != state || venturesUnit != selected) {
            Unit merchant = merchant();
            venturesState = state;
            venturesUnit = selected;
            ventures = merchant == null ? List.of() : state.ventures(merchant, board.map());
        }
        return ventures;
    }

    /** Las casillas de la ruta que recorre el comerciante seleccionado, o ninguna. */
    List<Integer> caravanPath() {
        Unit unit = selected();
        Caravan caravan = unit == null ? null : state.caravan(unit.id());
        return caravan == null || caravan.owner() != viewer ? List.of() : caravan.path();
    }

    public void trade(Unit merchant, Caravan venture) {
        PacketDistributor.sendToServer(new Payloads.Trade(merchant.id(), venture.to()));
    }

    /** Cuenta las rutas propias, o que llegan a ciudades propias, que se abren o se cortan. */
    private void reportCaravans(GameState next) {
        for (Caravan cut : state.caravans()) {
            City to = state.cityAt(cut.to());
            if (cut.owner() == viewer && next.caravan(cut.merchant()) == null && to != null && dismissed != cut.merchant()) {
                notify(Component.translatable("civicraft.notice.caravan.cut", cityName(to)));
            }
        }
        for (Caravan opened : next.caravans()) {
            City from = next.cityAt(opened.from());
            City to = next.cityAt(opened.to());
            if (state.caravan(opened.merchant()) == null && to != null && opened.owner() != viewer && to.owner() == viewer) {
                notify(Component.translatable("civicraft.notice.caravan.arrives", playerName(opened.owner()), cityName(to)));
            } else if (state.caravan(opened.merchant()) == null && from != null && to != null && opened.owner() == viewer) {
                notify(Component.translatable("civicraft.notice.caravan.opened", cityName(from), cityName(to)));
                BattleEffects.play(SoundEvents.LLAMA_AMBIENT, 1);
            }
        }
        dismissed = -1;
    }

    /** El comerciante seleccionado deja su ruta. */
    public void dismiss() {
        dismissed = selected;
        order(Order.NONE);
    }

    public void order(Order order) {
        Unit unit = selected();
        if (unit != null && unit.owner() == viewer) {
            PacketDistributor.sendToServer(new Payloads.OrderUnit(unit.id(), order));
        }
    }

    /** Si la unidad propia seleccionada sabe explorar sola. */
    public boolean canExplore() {
        Unit unit = selected();
        return unit != null && unit.owner() == viewer && unit.type().isScout();
    }

    /** Pone a explorar sola a la unidad seleccionada o, si ya lo hacia, la detiene. */
    public void toggleExploring() {
        if (!canExplore()) {
            return;
        }
        if (selected().order() == Order.EXPLORE) {
            order(Order.NONE);
        } else if (Explorer.route(state, selected(), board.map(), faction(viewer)) == null) {
            notify(Component.translatable("civicraft.notice.explored", unitName(selected())));
        } else {
            order(Order.EXPLORE);
        }
    }

    /** Avisos aun visibles, del mas antiguo al mas nuevo. */
    public List<Notice> notices() {
        long now = Clock.now();
        notices.removeIf(notice -> now - notice.time() > NOTICE_MILLIS);
        return notices.stream().filter(notice -> notice.time() <= now).toList();
    }

    /** El destello de quien va por un portal, con una perla o de un salto. */
    private void leaps(List<Integer> path) {
        for (int step = 1; step < path.size(); step++) {
            if (board.grid().distance(path.get(step - 1), path.get(step)) > 1) {
                BattleEffects.vanish(this, path.get(step - 1), path.get(step));
            }
        }
    }

    public Component projectName(Project project, Faction faction) {
        UnitType unit = project.unit(faction);
        return unit != null ? Guise.unit(unit, faction) : Guise.text("civicraft.project." + project.id());
    }

    /** Lo que hace una unidad: lo mismo que se lee al encargarla. */
    public Component unitDescription(Unit unit) {
        Faction faction = faction(unit.owner());
        MutableComponent text = Component.empty().append(Arrays.stream(Project.values()).filter(project -> project.unit(faction) == unit.type())
                .findFirst().map(project -> projectDescription(project, faction))
                .orElseGet(() -> Guise.text("civicraft.unit." + unit.type().id() + ".desc")));
        if (unit.herd()) {
            text.append("\n").append(Component.translatable("civicraft.unit.herd.desc", Strike.HERD).withStyle(ChatFormatting.GOLD));
        }
        if (unit.armor() > 0) {
            text.append("\n").append(Component.translatable("civicraft.unit.armor." + unit.armor(), unit.protection()).withStyle(ChatFormatting.GOLD));
        }
        if (unit.trained()) {
            text.append("\n").append(Component.translatable("civicraft.unit.trained", Unit.TRAINING).withStyle(ChatFormatting.GOLD));
        }
        if (unit.adrift()) {
            text.append("\n").append(Component.translatable("civicraft.unit.adrift").withStyle(ChatFormatting.LIGHT_PURPLE));
        }
        if (unit.poison() > 0) {
            text.append("\n").append(Component.translatable("civicraft.unit.poisoned", Unit.POISON_DAMAGE, unit.poison())
                    .withStyle(ChatFormatting.GREEN));
        }
        return text;
    }

    /** Las tropas propias de una faccion se describen por lo que son; lo demas, por lo que hace. */
    public static Component projectDescription(Project project, Faction faction) {
        return Guise.text(project.isPeculiar() ? "civicraft.unit." + project.unit(faction).id() + ".desc"
                : "civicraft.project." + project.id() + ".desc");
    }

    // --- Investigacion ---

    /** Lo que sabe quien mira. */
    public Study<Technology> research() {
        return state.research(viewer).study();
    }

    public int science() {
        return viewer < 0 ? 0 : state.science(viewer, faction(viewer), board.map());
    }

    /** @param append dejarla para despues de lo ya planeado */
    public void study(Technology technology, boolean append) {
        PacketDistributor.sendToServer(new Payloads.Study(technology, append));
    }

    // --- Cultura y gobierno ---

    /** Las ideas y el gobierno de quien mira. */
    public Culture culture() {
        return state.culture(viewer);
    }

    public int cultureIncome() {
        return viewer < 0 ? 0 : state.culture(viewer, faction(viewer), board.map());
    }

    public static Component ideaName(Idea idea) {
        return Guise.text("civicraft.idea." + idea.id());
    }

    /** @param append dejarla para despues de lo ya planeado */
    public void ponder(Idea idea, boolean append) {
        PacketDistributor.sendToServer(new Payloads.Ponder(idea, append));
    }

    public void adopt(Government government) {
        PacketDistributor.sendToServer(new Payloads.Adopt(government));
    }

    /** @param enact poner la carta; si no, quitarla */
    public void decree(Policy policy, boolean enact) {
        PacketDistributor.sendToServer(new Payloads.Decree(policy, enact));
    }

    public void open(Council council) {
        if (viewer >= 0) {
            Minecraft.getInstance().setScreen(switch (council) {
                case SCIENCE -> new ResearchScreen();
                case CULTURE -> new IdeaScreen();
                case GOVERNMENT -> new GovernmentScreen();
                case DIPLOMACY -> new PeoplesScreen(suitor(), false);
            });
        }
    }

    // --- Los demas pueblos ---

    /** Quien espera una respuesta de quien mira, sobre la paz o sobre un trato, o -1. */
    public int suitor() {
        return viewer < 0 ? -1 : state.diplomacy().relations().stream().filter(relation -> relation.involves(viewer)).map(relation -> relation.other(viewer))
                .filter(rival -> race.isAlive(rival) && (state.diplomacy().between(viewer, rival).isAsking(rival) || isOffering(rival))).findFirst().orElse(-1);
    }

    /** Si otro pueblo le ha propuesto un trato a quien mira. */
    public boolean isOffering(int rival) {
        Relation relation = state.diplomacy().between(viewer, rival);
        return relation != null && relation.trade().offer() != null && relation.trade().offer().from() == rival;
    }

    /** Los pueblos que conoce quien mira y siguen en la partida; quien solo observa los conoce a todos. */
    public List<Integer> acquaintances() {
        return IntStream.range(0, race.standings().size()).filter(player -> player != viewer && race.isAlive(player)
                && (viewer < 0 || state.diplomacy().haveMet(viewer, player))).boxed().toList();
    }

    /** Las ciudades-estado que conoce quien mira y siguen en pie; quien solo observa las conoce a todas. */
    public List<Integer> neighbours() {
        return state.cities().stream().map(City::owner).filter(CityState::is).filter(owner -> viewer < 0 || state.diplomacy().haveMet(viewer, owner)).distinct().sorted().toList();
    }

    /** Si alguien sigue en la partida, por lo que se sabe. */
    public boolean isAround(int owner) {
        return CityState.is(owner) ? neighbours().contains(owner) : race.isAlive(owner);
    }

    /** Cierra lo que haya abierto y lleva la vista a una ciudad. */
    public void visit(City city) {
        camera.lookAt(city.tile());
        selectCity(city);
    }

    public void openPeoples() {
        Minecraft.getInstance().setScreen(new PeoplesScreen(suitor(), false));
    }

    /** Acuerda algo con una ciudad-estado. */
    public void agree(Affair affair, int city, int target) {
        PacketDistributor.sendToServer(new Payloads.Agree(affair, city, target));
    }

    public void bargain(Deal deal, Verdict.Request request) {
        PacketDistributor.sendToServer(new Payloads.Bargain(deal, request));
    }

    /** Llega lo que contesta el otro. */
    static void answer(Verdict verdict) {
        if (Minecraft.getInstance().screen instanceof DealScreen table) {
            table.hear(verdict);
        }
    }

    public void talk(int rival, Parley word) {
        PacketDistributor.sendToServer(new Payloads.Talk(rival, word));
    }

    /** A quien habria que declararle la guerra para atacar con la unidad seleccionada lo que hay en una casilla, o -1 si no es eso lo que lo impide. */
    public int peacefulTarget(int tile) {
        Unit unit = selected();
        City city = tile < 0 ? null : state.cityAt(tile);
        Unit victim = tile < 0 ? null : state.unitAt(tile);
        int rival = city != null ? city.owner() : victim != null ? victim.owner() : viewer;
        if (unit == null || unit.owner() != viewer || rival == viewer || state.atWar(viewer, rival) || strikes().containsKey(tile)) {
            return -1;
        }
        GameState war = state.with(state.diplomacy().inWar(viewer, rival));
        return war.strike(unit, tile, board.setup(), board.map()) == null ? -1 : rival;
    }

    /** Quien no deja entrar en una casilla a la unidad seleccionada, o -1. */
    public int gatekeeper(int tile) {
        Unit unit = selected();
        City land = tile < 0 ? null : state.territoryOf(tile);
        return unit != null && unit.owner() == viewer && land != null && state.isBarred(unit, unit.tile(), tile) ? land.owner() : -1;
    }

    /** Quien de los dos acaba de denunciar al otro, o -1. */
    private static int denouncer(Relation before, Relation after) {
        return after.first().denounced() > before.first().denounced() ? after.low() : after.second().denounced() > before.second().denounced() ? after.high() : -1;
    }

    /** Alguien entra en una guerra que no ha declarado ninguno de los dos: defiende a un aliado al que acaban de atacar. */
    private Component rally(Diplomacy next, Relation war) {
        for (int ally : new int[] {war.low(), war.high()}) {
            int attacker = war.other(ally);
            Court.Hire hire = CityState.is(ally) ? next.court(ally).hire() : null;
            if (hire != null && hire.foe() == attacker) {
                return hire.by() == viewer ? Component.translatable("civicraft.notice.hired.own", playerName(ally), playerName(attacker))
                        : attacker == viewer ? Component.translatable("civicraft.notice.hired.us", playerName(ally), playerName(hire.by()))
                        : Component.translatable("civicraft.notice.hired", playerName(ally), playerName(attacker), playerName(hire.by()));
            }
            for (int victim : state.diplomacy().allies(ally)) {
                Relation cause = next.between(victim, attacker);
                if (cause != null && cause.war() && cause.aggressor() == attacker && !state.atWar(victim, attacker)) {
                    return ally == viewer ? Component.translatable("civicraft.notice.war.defends.own", playerName(attacker), playerName(victim))
                            : Component.translatable("civicraft.notice.war.defends", playerName(ally), playerName(attacker), playerName(victim));
                }
            }
        }
        return Component.translatable("civicraft.notice.war", playerName(war.low()), playerName(war.high()));
    }

    /** Dos pueblos se hacen amigos o aliados, o dejan de serlo. */
    private void reportBond(Relation before, Relation relation, boolean mine) {
        Bond bond = relation.bond();
        Bond old = before.bond();
        boolean faded = bond == null || !bond.isAlliance() && old != null && old.isAlliance();
        String key = "civicraft.notice.bond." + (faded ? old.isAlliance() ? bond == null ? "broken" : "faded" : "ended" : "made") + (mine ? ".own" : "");
        Bond.Kind kind = faded ? old.kind() : bond.kind();
        notify(mine ? Component.translatable(key, bondName(kind), playerName(relation.other(viewer)))
                : Component.translatable(key, bondName(kind), playerName(relation.low()), playerName(relation.high())));
        if (mine) {
            BattleEffects.play(faded ? SoundEvents.VILLAGER_NO : SoundEvents.VILLAGER_CELEBRATE, 1);
        }
    }

    public static Component bondName(Bond.Kind kind) {
        return Component.translatable("civicraft.bond." + kind.id());
    }

    /** Avisa de a quien se ha encontrado y de lo que cambia entre los pueblos. {@link #state} es todavia el anterior. */
    private void reportDiplomacy(Diplomacy next) {
        for (Relation relation : next.relations()) {
            Relation before = state.diplomacy().between(relation.low(), relation.high());
            if (relation.equals(before) || before != null && !(isAround(relation.low()) && isAround(relation.high()))) {
                continue;
            }
            boolean mine = relation.involves(viewer);
            int rival = mine ? relation.other(viewer) : -1;
            if (before == null) {
                if (mine) {
                    notify(CityState.is(rival) ? Component.translatable("civicraft.notice.met.city_state", playerName(rival), trade(CityState.of(rival)))
                            : Component.translatable("civicraft.notice.met", peopleName(rival)));
                }
            } else if (relation.war() && !before.war()) {
                notify(relation.aggressor() < 0 ? rally(next, relation) : relation.aggressor() == viewer ? Component.translatable("civicraft.notice.war.own", playerName(rival))
                        : mine ? Component.translatable("civicraft.notice.war.us", playerName(rival))
                        : Component.translatable("civicraft.notice.war", playerName(relation.aggressor()), playerName(relation.other(relation.aggressor()))));
                if (mine) {
                    BattleEffects.play(SoundEvents.RAID_HORN.value(), 1);
                }
            } else if (!relation.war() && before.war()) {
                notify(mine ? Component.translatable("civicraft.notice.peace.own", playerName(rival), Relation.TRUCE)
                        : Component.translatable("civicraft.notice.peace", playerName(relation.low()), playerName(relation.high())));
                if (mine) {
                    BattleEffects.play(SoundEvents.BELL_RESONATE, 1);
                }
            } else if (!Objects.equals(before.bond(), relation.bond())) {
                reportBond(before, relation, mine);
            } else if (denouncer(before, relation) >= 0) {
                int denouncer = denouncer(before, relation);
                int accused = relation.other(denouncer);
                notify(denouncer == viewer ? Component.translatable("civicraft.notice.denounced.own", playerName(accused))
                        : accused == viewer ? Component.translatable("civicraft.notice.denounced.us", playerName(denouncer))
                        : Component.translatable("civicraft.notice.denounced", playerName(denouncer), playerName(accused)));
                if (accused == viewer) {
                    BattleEffects.play(SoundEvents.VILLAGER_NO, 0.8F);
                }
            } else if (mine && (relation.trade().signed() > before.trade().signed() || !before.trade().pacts().containsAll(relation.trade().pacts()))) {
                notify(Component.translatable("civicraft.notice.deal.signed", playerName(rival)));
                BattleEffects.play(SoundEvents.VILLAGER_YES, 1);
            } else if (mine && relation.trade().offer() != null && !relation.trade().offer().equals(before.trade().offer()) && relation.trade().offer().from() == rival) {
                notify(Component.translatable("civicraft.notice.deal.offer", playerName(rival)));
                BattleEffects.play(SoundEvents.BELL_BLOCK, 1);
            } else if (mine && before.trade().offer() != null && before.trade().offer().from() == viewer && relation.trade().offer() == null) {
                notify(Component.translatable("civicraft.notice.deal.refused", playerName(rival)));
                BattleEffects.play(SoundEvents.VILLAGER_NO, 1);
            } else if (mine) {
                Relation.Stand stand = relation.stand(rival);
                Relation.Stand old = before.stand(rival);
                if (stand.asked() > 0 && old.asked() == 0) {
                    notify(Component.translatable("civicraft.notice.peace.offer", playerName(rival)));
                    BattleEffects.play(SoundEvents.BELL_BLOCK, 1);
                } else if (stand.refused() > old.refused()) {
                    notify(Component.translatable("civicraft.notice.peace.refused", playerName(rival)));
                    BattleEffects.play(SoundEvents.VILLAGER_NO, 1);
                } else if (relation.isOpen(rival) != before.isOpen(rival)) {
                    notify(Component.translatable(relation.isOpen(rival) ? "civicraft.notice.borders.open" : "civicraft.notice.borders.closed", playerName(rival)));
                }
            }
        }
    }

    /** Avisa de lo que cambia con las ciudades-estado. {@link #state} es todavia el anterior. */
    private void reportCourts(Diplomacy next) {
        for (Court court : next.courts()) {
            Court before = state.diplomacy().court(court.owner());
            if (viewer < 0 || court.equals(before) || !next.haveMet(viewer, court.owner())) {
                continue;
            }
            Component name = playerName(court.owner());
            if (court.taker() != before.taker()) {
                boolean bought = court.taker() >= 0 && before.patron() == court.taker();
                int hero = court.taker() >= 0 ? court.taker() : court.patron();
                notify(Component.translatable("civicraft.notice.city_state." + (court.taker() < 0 ? "freed" : bought ? "joined" : "taken") + (hero == viewer ? ".own" : ""), name, playerName(hero)));
                BattleEffects.play(hero == viewer && (bought || court.taker() < 0) ? SoundEvents.VILLAGER_CELEBRATE : SoundEvents.BELL_BLOCK, 1);
                continue;
            }
            boolean sour = next.atWar(viewer, court.owner()); // en guerra, lo demas se sobreentiende
            if (before.errand() != null && !before.errand().equals(court.errand())) {
                int doer = IntStream.range(0, court.suits().size()).filter(player -> court.favor(player) >= before.favor(player) + Court.GIFT + Court.ROUTE
                        || court.favor(player) == Court.MOST && before.favor(player) < Court.MOST).findFirst().orElse(-1);
                if (doer >= 0) {
                    notify(doer == viewer ? Component.translatable("civicraft.notice.errand.own", name, court.favor(viewer) - before.favor(viewer))
                            : Component.translatable("civicraft.notice.errand.other", playerName(doer), name));
                }
            }
            if (court.errand() != null && !court.errand().equals(before.errand()) && !sour) {
                notify(Component.translatable("civicraft.notice.errand", name, errand(court.errand())));
            }
            if (court.patron() != before.patron() && (court.patron() == viewer || before.patron() == viewer)) {
                boolean mine = court.patron() == viewer;
                notify(mine ? Component.translatable("civicraft.notice.patron.own", name)
                        : court.patron() < 0 ? Component.translatable("civicraft.notice.patron.lost", name)
                        : Component.translatable("civicraft.notice.patron.taken", playerName(court.patron()), name));
                BattleEffects.play(mine ? SoundEvents.VILLAGER_CELEBRATE : SoundEvents.VILLAGER_NO, 1);
            } else if (court.isFriend(viewer) != before.isFriend(viewer) && !sour) {
                notify(Component.translatable(court.isFriend(viewer) ? "civicraft.notice.court.friend" : "civicraft.notice.court.lost", name));
                BattleEffects.play(court.isFriend(viewer) ? SoundEvents.VILLAGER_YES : SoundEvents.VILLAGER_NO, 1);
            }
        }
    }

    /** Lo que pide una ciudad-estado. */
    public Component errand(Errand errand) {
        String key = "civicraft.errand." + errand.kind().id();
        return switch (errand.kind()) {
            case RESOURCE -> Component.translatable(key, resourceName(errand.resource()));
            case PEACE -> Component.translatable(key, playerName(errand.value()));
            case BUILDING -> Component.translatable(key, projectName(errand.project(), Faction.NEUTRAL));
            case CAMP, ROUTE, FAITH -> Component.translatable(key);
        };
    }

    /** El pueblo de una ciudad tal y como es ahora. */
    public Nation nation(City city) {
        return state.nation(city.owner(), faction(city.owner()));
    }

    /** Nombre de la fe de un jugador. */
    public static Component religionName(int player) {
        return Component.translatable("civicraft.religion." + player);
    }

    public Race race() {
        return race;
    }

    public void openVictory() {
        Minecraft.getInstance().setScreen(new VictoryScreen());
    }

    public static Component technologyName(Technology technology) {
        return Guise.text("civicraft.technology." + technology.id());
    }

    // --- Produccion ---

    /**
     * Encarga un proyecto a la ciudad abierta. Las zonas piden antes su casilla.
     *
     * @param keepOpen seguir en la ciudad para encargar mas cosas
     */
    public void choose(Project project, boolean keepOpen) {
        City city = selectedCity();
        if (city == null || problem(city, project) != null) {
            return;
        }
        // Quien abre una ciudad con trabajo es porque quiere mirarla: esa no se cierra sola.
        closeWhenBusy = !keepOpen && city.industry().queue().isEmpty();
        browsingLand = false;
        if (project.kind == Project.Kind.ZONE) {
            placing = placing == project ? null : project;
        } else {
            placing = null;
            PacketDistributor.sendToServer(new Payloads.Enqueue(city.tile(), project, 0));
        }
    }

    /** Que impide a una ciudad encargar un proyecto, o {@code null} si puede. */
    @Nullable
    public ProjectProblem problem(City city, Project project) {
        return state.problem(city, project, board.map());
    }

    public static Component resourceName(Resource resource) {
        return Guise.text("civicraft.resource." + resource.id());
    }

    public static Component improvementName(Improvement.Kind kind) {
        return Guise.text("civicraft.improvement." + kind.id());
    }

    @Nullable
    public Project placing() {
        return placing;
    }

    public void cancelPlacing() {
        placing = null;
        browsingLand = false;
    }

    /** Lo que daria en cada casilla el barrio que se esta colocando, o nada si no es un barrio. */
    public Map<Integer, Integer> placementYields() {
        City city = selectedCity();
        return city == null || placing == null || !placing.isDistrict() ? Map.of() : placementSites().stream()
                .collect(Collectors.toMap(tile -> tile, tile -> city.districtYield(placing, tile, board.map())));
    }

    /** Si se esta eligiendo una casilla que comprar. */
    public boolean isBrowsingLand() {
        return browsingLand && selectedCity() != null;
    }

    public void toggleLand() {
        browsingLand = !browsingLand;
        placing = null;
    }

    /** Lo que cuesta cada casilla que puede comprar la ciudad elegida, si se estan ensenando. */
    public Map<Integer, Integer> plots() {
        City city = selectedCity();
        if (!isBrowsingLand()) {
            return Map.of();
        }
        return state.frontier(city, board.map()).stream().filter(this::isUncovered)
                .collect(Collectors.toMap(tile -> tile, tile -> state.landPrice(city, tile, faction(city.owner()), board.map())));
    }

    /** Si al jugador le llega para pagar algo. */
    public boolean affords(int price) {
        return price <= state.emeraldsOf(viewer);
    }

    public void buyLand(int tile) {
        PacketDistributor.sendToServer(new Payloads.BuyLand(selectedCity, tile));
    }

    /** Casillas donde se puede colocar la zona elegida. */
    public List<Integer> placementSites() {
        City city = selectedCity();
        return placing == null || city == null ? List.of() : city.zoneSites(placing, board.map());
    }

    public void placeAt(int tile) {
        if (placementSites().contains(tile)) {
            PacketDistributor.sendToServer(new Payloads.Enqueue(selectedCity, placing, tile));
            placing = null;
        }
    }

    /** Paga con esmeraldas lo que esta haciendo la ciudad elegida. */
    public void buy() {
        PacketDistributor.sendToServer(new Payloads.Buy(selectedCity));
    }

    /** @param promote adelantar el trabajo un puesto; si no, retirarlo */
    public void editQueue(int index, boolean promote) {
        PacketDistributor.sendToServer(new Payloads.EditQueue(selectedCity, index, promote));
    }

    /** Nombre de la ciudad. Si la faccion agota su lista, vuelve a empezar con un numero detras. */
    public Component cityName(City city) {
        if (CityState.is(city.founder())) {
            return playerName(city.founder());
        }
        int round = city.name() / CITY_NAMES;
        MutableComponent name = Component.translatable(
                "civicraft.city." + faction(city.founder()).id() + "." + city.name() % CITY_NAMES);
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

    FogLayer fog() {
        return fog;
    }

    /** Si ya se ve el terreno de una casilla en pantalla. */
    public boolean isUncovered(int tile) {
        return fog.isUncovered(tile);
    }

    MapTexture flatMap() {
        return flatMap;
    }

    public MapTexture minimap() {
        return minimap;
    }

    public int viewer() {
        return viewer;
    }

    public Faction faction(int player) {
        return board.setup().faction(player);
    }

    /** El pueblo con cuyo aspecto se dibuja a las tropas de alguien: las de las ciudades-estado visten como en su tierra. */
    public Faction look(int owner) {
        return CityState.is(owner) ? state.cities().stream().filter(city -> city.founder() == owner).findFirst()
                .map(city -> CityState.kin(board.map(), city.tile())).orElse(Faction.NEUTRAL) : faction(owner);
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

    public boolean showResources() {
        return showResources;
    }

    public void toggleResources() {
        showResources = !showResources;
    }

    /** Destinos de la unidad seleccionada. */
    public Map<Integer, GameState.Step> reachable() {
        Unit unit = selected();
        return unit == null || unit.owner() != viewer ? Map.of()
                : state.reachable(unit, board.map(), faction(unit.owner()));
    }

    /** Por donde iria la unidad propia seleccionada hasta una casilla, aunque tarde varios turnos, o {@code null}. */
    @Nullable
    private Journey journeyTo(int tile) {
        Unit unit = selected();
        return tile < 0 || unit == null || unit.owner() != viewer || unit.order() == Order.TRADE ? null : Journey.of(state, unit, tile, board.map(), faction(viewer));
    }

    /**
     * El camino que se dibuja en el tablero.
     *
     * @param target casilla que se atacaria al llegar, o -1
     * @param active si es el de la casilla que hay bajo el raton; si no, el que ya esta recorriendo la unidad
     */
    public record Route(Unit unit, List<Journey.Leg> legs, int target, boolean active) {
        /** Turnos que faltan para llegar, siendo 0 que llega en este. */
        public int turns() {
            return legs.isEmpty() ? 0 : legs.getLast().turn();
        }

        /** Movimiento que gasta en el turno en el que llega. */
        public int spent() {
            return Math.min(ClientGame.current().state().movement(unit), legs.stream().filter(leg -> leg.turn() == turns()).mapToInt(Journey.Leg::cost).sum());
        }
    }

    /** Lo que haria la unidad seleccionada con un clic derecho en la casilla que hay bajo el raton o, si nada, el camino que lleva. */
    @Nullable
    public Route route() {
        if (routeState != state || routeUnit != selected || routeTile != hovered) {
            routeState = state;
            routeUnit = selected;
            routeTile = hovered;
            route = findRoute();
        }
        return isFighting() ? null : route;
    }

    @Nullable
    private Route findRoute() {
        Unit unit = selected();
        if (unit == null || unit.owner() != viewer) {
            return null;
        }
        Strike strike = strikes().get(hovered);
        if (strike != null) {
            Journey approach = journeyTo(strike.from());
            return new Route(unit, approach == null ? List.of() : approach.legs(), hovered, true);
        }
        Journey journey = landings().contains(hovered) ? null : journeyTo(hovered);
        if (journey != null) {
            return new Route(unit, journey.legs(), -1, true);
        }
        Journey current = journeyTo(unit.goal());
        return current == null ? null : new Route(unit, current.legs(), -1, false);
    }

    public void select(@Nullable Unit unit) {
        selected = unit == null ? -1 : unit.id();
        selectedCity = -1;
        cancelPlacing();
    }

    @Nullable
    public City selectedCity() {
        return state.cityAt(selectedCity);
    }

    public void selectCity(City city) {
        selected = -1;
        selectedCity = city.tile();
        cancelPlacing();
        closeWhenBusy = false;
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

    /** Lo que la unidad propia seleccionada puede hacer con la casilla que pisa, o {@code null}. */
    @Nullable
    public Task task() {
        Unit unit = selected();
        return unit == null || unit.owner() != viewer ? null : state.task(unit, board.map(), faction(viewer));
    }

    public void work() {
        Task task = task();
        if (task != null && task.problem() == null) {
            PacketDistributor.sendToServer(new Payloads.Work(selected));
        }
    }

    /** Con quien puede unirse la unidad propia seleccionada, aunque aun no sepa como. */
    public List<Fusion> fusions() {
        Unit unit = selected();
        return unit == null || unit.owner() != viewer ? List.of() : state.fusions(unit, board.map());
    }

    /** Ensena en que se convertirian la unidad seleccionada y la que hay en una casilla. @return si pueden unirse */
    public boolean propose(int tile) {
        Fusion fusion = fusions().stream().filter(option -> option.missing() == null && option.partner().tile() == tile).findFirst().orElse(null);
        if (fusion != null) {
            Minecraft.getInstance().setScreen(new FusionScreen(selected, fusion.partner().id()));
        }
        return fusion != null;
    }

    public void merge(int unit, int partner) {
        PacketDistributor.sendToServer(new Payloads.Merge(unit, partner));
    }

    /** Casillas en las que tiene trabajo el constructor o el clerigo seleccionado, o el constructor que vaya en la barca. */
    public List<Integer> worksites() {
        Unit unit = selected();
        boolean aboard = unit != null && unit.cargo() != null;
        if (unit != null && unit.owner() == viewer && unit.type() == UnitType.CLERIC) {
            return state.cities().stream().filter(city -> city.faith().of(viewer) < city.population()).map(City::tile).toList();
        }
        if (unit == null || unit.owner() != viewer || (aboard ? unit.cargo() : unit).type() != UnitType.BUILDER) {
            return List.of();
        }
        return state.worksites(viewer, board.map(), faction(viewer)).stream()
                .filter(tile -> board.map().tile(tile).terrain().water == aboard).toList();
    }

    /** Casillas en las que la barca seleccionada puede dejar a su pasajero. */
    public List<Integer> landings() {
        Unit unit = selected();
        return unit == null || unit.owner() != viewer ? List.of() : state.landings(unit, board.map());
    }

    /** Barca propia de una casilla a la que puede subir la unidad seleccionada, o {@code null}. */
    @Nullable
    public Unit ferryAt(int tile) {
        Unit boat = state.unitAt(tile);
        return boat != null && boat.owner() == viewer && reachable().containsKey(tile) ? boat : null;
    }

    /** Pasa a lo siguiente pendiente o, si no hay nada, a la siguiente unidad propia. */
    public void selectNext() {
        List<Pending> pending = pending();
        if (!pending.isEmpty()) {
            int current = -1;
            for (int i = 0; i < pending.size(); i++) {
                current = isSelected(pending.get(i)) ? i : current;
            }
            goTo(pending.get((current + 1) % pending.size()));
            return;
        }
        List<Unit> own = state.units().stream().filter(u -> u.owner() == viewer).toList();
        if (own.isEmpty()) {
            return;
        }
        Unit next = own.stream().filter(u -> u.id() > selected).findFirst().orElse(own.getFirst());
        select(next);
        camera.lookAt(next.tile());
    }

    /** Mueve la unidad seleccionada a una casilla, desembarca en ella a su pasajero o ataca lo que haya. Si es una ciudad, le dispara. */
    public void orderTo(int tile) {
        if (selectedCity() != null && strikes().containsKey(tile)) {
            PacketDistributor.sendToServer(new Payloads.Fire(selectedCity, tile));
        } else if (strikes().containsKey(tile)) {
            PacketDistributor.sendToServer(new Payloads.Attack(selected, tile));
        } else if (peacefulTarget(tile) >= 0) {
            Minecraft.getInstance().setScreen(new PeoplesScreen(peacefulTarget(tile), true));
        } else if (reachable().containsKey(tile) || landings().contains(tile) || !propose(tile) && journeyTo(tile) != null) {
            PacketDistributor.sendToServer(new Payloads.MoveUnit(selected, tile));
        }
    }

    /** Termina el turno o, si ya se habia terminado y se espera a alguien, vuelve a el. */
    public void endTurn() {
        int turn = state.turn();
        if (viewer < 0) {
            return;
        }
        if (isWatchingRivals()) {
            skip();
        } else if (isReady()) {
            heldTurn = turn;
            PacketDistributor.sendToServer(new Payloads.EndTurn(turn, false));
        } else if (endedTurn != turn || heldTurn == turn) {
            endedTurn = turn;
            heldTurn = -1;
            PacketDistributor.sendToServer(new Payloads.EndTurn(turn, true));
        }
    }

    private Battle.Actor walking(Unit unit) {
        Walk walk = walks.get(unit.id());
        if (walk != null) {
            double progress = walk.progress();
            if (progress < walk.path().size() - 1) {
                return Battle.Actor.travelling(unit, walk.path(), progress);
            }
            walks.remove(unit.id());
        }
        return Battle.Actor.idle(unit);
    }
}
