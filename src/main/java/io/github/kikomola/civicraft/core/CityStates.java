package io.github.kikomola.civicraft.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Lo que hacen las {@link CityState ciudades-estado}: se quedan en su casa, saben lo que sabe casi todo el mundo y solo pelean con
 * quien las ataca. Como la {@link Bot maquina}, no guardan nada ni tiran dados: con la misma partida hacen siempre lo mismo.
 */
public final class CityStates {
    /** Distancia minima a la salida de cualquier jugador y a otra ciudad-estado, y a la que se procura que quede de alguien. */
    static final int FROM_PLAYERS = 7;
    static final int APART = 6;
    private static final int NEIGHBOURLY = 8;
    /** La tierra que tiene que haber alrededor para que valga la pena un sitio. */
    private static final int ISLET = 8;
    private static final int CITIZENS = 3;
    /** Hasta cuantas casillas llega su territorio. */
    static final int LAND = 13;
    /** Cada cuantos turnos reclutan a alguien o lo cambian por otro mejor, y cada cuantos en guerra. */
    private static final int DRAFT = 8;
    private static final int LEVY = 5;
    /** Empiezan con un guardia y tienen uno mas cada tantos turnos, hasta un tope. */
    private static final int GUARD_TURNS = 25;
    private static final int MOST_GUARDS = 3;
    /** Lo que se alejan de su ciudad cuando les pagan por ello, los puntos de movimiento que buscan camino y lo cerca que acampan de la que atacan. */
    private static final int FAR = Integer.MAX_VALUE;
    private static final int MARCH = 80;
    private static final int SIEGE = 3;
    /** Hasta donde llegan los mapas que ensenan los cartografos. */
    public static final int CHARTED = 8;
    /** Cada cuantos turnos mandan algo a quien las protege. */
    public static final int TOKEN = 15;
    /** Cada cuantos turnos mejoran una casilla. */
    private static final int WORKS = 10;
    /** Lo que se alejan sus tropas de la ciudad, y a que distancia se quedan si no pasa nada. */
    private static final int LEASH = 2;
    private static final int POST = 1;
    /** Cuanto dano aguantan recibir por cada punto que hacen. */
    private static final double RESOLVE = 1.2;

    /** Las que montan guardia dentro y las que disparan desde fuera, de peor a mejor. */
    private static final List<Project> GUARDS = List.of(Project.MILITIA, Project.IRON_GOLEM);
    private static final List<Project> SHOOTERS = List.of(Project.WITCH, Project.BREEZE, Project.EVOKER);

    private final BoardMap map;
    private final HexGrid grid;
    private final GameSetup setup;
    private final List<Deed> deeds = new ArrayList<>();
    private Match match;

    private CityStates(Match match) {
        this.match = match;
        setup = match.board().setup();
        map = match.board().map();
        grid = map.grid();
    }

    // --- Donde estan ---

    /** Una partida recien empezada, con las que quepan. @param starts las salidas de los jugadores */
    static GameState settle(GameState state, List<Integer> starts, GameSetup setup, BoardMap map) {
        List<City> cities = new ArrayList<>(state.cities());
        List<Unit> units = new ArrayList<>(state.units());
        List<Integer> sites = sites(map, starts, setup.cityStates().count(setup.players().size()));
        List<CityState> names = names(map);
        for (int i = 0; i < sites.size(); i++) {
            CityState name = names.get(i);
            int tile = sites.get(i);
            List<Integer> land = new ArrayList<>(List.of(tile));
            IntStream.range(0, HexGrid.DIRECTIONS).map(d -> map.grid().neighbor(tile, d))
                    .filter(nb -> nb >= 0 && map.tile(nb).terrain() != Terrain.POLAR_ICE).forEach(land::add);
            Map<Project, Integer> built = new HashMap<>(Map.of(Project.WALLS, tile, name.trade.building, tile));
            City city = new City(name.owner(), 0, tile, CITIZENS, 0, land, new Industry(List.of(), built, Map.of()), name.owner(), City.MAX_HEALTH, 0);
            cities.add(city.walled());
            units.add(new Unit(units.size(), UnitType.MILITIA, name.owner(), tile, UnitType.MILITIA.movement));
        }
        return new GameState(state.turn(), units, cities).with(state.diplomacy());
    }

    /** Las que tocan en un mapa, por orden: primero una de cada oficio. */
    private static List<CityState> names(BoardMap map) {
        List<CityState> names = new ArrayList<>(List.of(CityState.values()));
        int trades = CityState.Trade.values().length;
        names.sort(Comparator.<CityState>comparingInt(name -> name.ordinal() / trades).thenComparingLong(name -> Noise.hash(map.seed(), name.ordinal(), 0, 1414)));
        return names;
    }

    /** Un sitio para cada una, cerca de un jugador distinto cada vez para que nadie se quede sin vecina. Puede haber menos de las pedidas. */
    static List<Integer> sites(BoardMap map, List<Integer> starts, int wanted) {
        HexGrid grid = map.grid();
        int[] region = StartPositions.passableRegionSizes(map);
        List<Integer> free = new ArrayList<>(IntStream.range(0, grid.tileCount())
                .filter(tile -> region[tile] >= ISLET && !map.isGateway(tile) && map.tile(tile).resource() == Resource.NONE
                        && starts.stream().allMatch(start -> grid.distance(start, tile) >= FROM_PLAYERS)).boxed().toList());
        List<Integer> sites = new ArrayList<>();
        for (int i = 0; i < wanted; i++) {
            int neighbour = starts.get(i % starts.size());
            int best = free.stream().max(Comparator.<Integer>comparingDouble(tile -> worth(map, tile) - 2 * Math.abs(grid.distance(tile, neighbour) - NEIGHBOURLY))
                    .thenComparingInt(tile -> -tile)).orElse(-1);
            if (best < 0) {
                break;
            }
            sites.add(best);
            free.removeIf(tile -> grid.distance(tile, best) < APART);
        }
        return sites;
    }

    private static double worth(BoardMap map, int site) {
        double worth = map.tile(site).relief() == Relief.FLAT ? 1 : 0;
        for (int d = 0; d < HexGrid.DIRECTIONS; d++) {
            int nb = map.grid().neighbor(site, d);
            if (nb >= 0) {
                worth += map.tile(nb).isPassable() ? 1 : map.tile(nb).terrain() == Terrain.COAST ? 0.8 : 0;
                worth += map.tile(nb).resource() == Resource.NONE ? 0 : 0.5;
            }
        }
        return worth;
    }

    // --- Al pasar turno ---

    /** Lo que sabe cada jugador y, detras, cada ciudad-estado: a disparar desde la muralla y lo que sepan al menos la mitad de los pueblos que quedan. */
    static List<Research> schooled(List<Research> players, GameState state) {
        List<CityState> alive = alive(state);
        if (alive.isEmpty()) {
            return players;
        }
        List<Research> pupils = IntStream.range(0, players.size()).filter(state::isAlive).mapToObj(players::get).toList();
        Set<Technology> common = EnumSet.of(Technology.ARCHERY); // de algo tiene que servirles la muralla
        for (Technology technology : Technology.values()) {
            if (!pupils.isEmpty() && 2 * pupils.stream().filter(research -> research.has(technology)).count() >= pupils.size()) {
                common.add(technology);
            }
        }
        List<Research> all = new ArrayList<>(players);
        for (int owner = players.size(); owner <= alive.getLast().owner(); owner++) {
            all.add(CityState.is(owner) ? Research.knowing(common) : Research.NONE);
        }
        return all;
    }

    /** Un turno mas: reclutan, se arman mejor y trabajan su tierra. Las tropas de la que ha caido se dispersan. */
    static GameState muster(GameState state, GameSetup setup, BoardMap map) {
        GameState next = patronized(demobbed(state, map), setup, map);
        if (state.units().stream().anyMatch(unit -> CityState.is(unit.owner()) && home(state, unit.owner()) == null)) {
            next = next.with(next.camps(), next.units().stream().filter(unit -> !CityState.is(unit.owner()) || home(state, unit.owner()) != null).toList(), next.nextUnit());
        }
        for (CityState name : alive(next)) {
            int owner = name.owner();
            boolean war = !next.diplomacy().enemies(owner).isEmpty();
            if (Math.floorMod(next.turn() + owner, war ? LEVY : DRAFT) == 0) {
                next = drafting(next, home(next, owner), map);
            }
            if (Math.floorMod(next.turn() + owner, WORKS) == 0) {
                next = working(next, home(next, owner), map);
            }
        }
        return next;
    }

    /** Mas tropas para una de ellas, las que quepan junto a la ciudad. */
    static GameState raising(GameState state, int owner, int troops, BoardMap map) {
        GameState next = state;
        for (int i = 0; i < troops; i++) {
            UnitType shooter = best(SHOOTERS, state.research(owner));
            int exit = exit(next, home(next, owner), map);
            next = exit < 0 ? next : with(next, next.units(), recruit(next, i % 2 == 1 && shooter != null ? shooter : best(GUARDS, next.research(owner)), owner, exit));
        }
        return next;
    }

    /** Licencia a quienes ya han terminado la guerra por la que les pagaban, o han perdido el motivo. Se quedan los que hagan falta para vigilar. */
    private static GameState demobbed(GameState state, BoardMap map) {
        GameState next = state;
        for (Court court : state.diplomacy().courts()) {
            Court.Hire hire = court.hire();
            City home = home(state, court.owner());
            if (hire == null || home == null || state.turn() < hire.until() && state.isAlive(hire.foe()) && state.isAlive(hire.by()) && state.atWar(hire.by(), hire.foe()) && !state.atWar(hire.by(), court.owner())
                    && state.atWar(court.owner(), hire.foe())) {
                continue;
            }
            List<Unit> spare = state.units().stream().filter(unit -> unit.owner() == court.owner())
                    .sorted(Comparator.comparingInt((Unit unit) -> map.grid().distance(unit.tile(), home.tile())).thenComparingInt(Unit::id)).skip(garrison(state.turn())).toList();
            next = next.with(next.diplomacy().dismissing(court.owner(), state.turn()));
            next = next.with(next.camps(), next.units().stream().filter(unit -> !spare.contains(unit)).toList(), next.nextUnit()).evicted(map);
        }
        return next;
    }

    /** Cuantas tropas tiene cada una en un turno, si no la han contratado. */
    private static int garrison(int turn) {
        return Math.min(MOST_GUARDS, 1 + turn / GUARD_TURNS);
    }

    /** Alguien mas para la guarnicion o, si esta completa, alguien mejor en lugar del peor. */
    private static GameState drafting(GameState state, City city, BoardMap map) {
        int owner = city.owner();
        List<Unit> guards = state.units().stream().filter(unit -> unit.owner() == owner).toList();
        boolean shooter = guards.stream().filter(unit -> unit.type().isRanged()).count() * 2 < guards.size();
        UnitType type = best(shooter ? SHOOTERS : GUARDS, state.research(owner));
        type = type == null ? best(GUARDS, state.research(owner)) : type;
        if (guards.size() < garrison(state.turn())) {
            int exit = exit(state, city, map);
            return exit < 0 ? state : with(state, state.units(), recruit(state, type, owner, exit));
        }
        for (Unit unit : guards) {
            UnitType better = best(unit.type().isRanged() ? SHOOTERS : GUARDS, state.research(owner));
            if (better != null && better.strength > unit.type().strength && map.grid().distance(unit.tile(), city.tile()) <= POST) {
                return with(state, state.units().stream().filter(other -> other != unit).toList(), recruit(state, better, owner, unit.tile()));
            }
        }
        return state;
    }

    /** Sitio para alguien nuevo: la ciudad o una casilla de al lado, o -1. */
    private static int exit(GameState state, City city, BoardMap map) {
        return Stream.concat(Stream.of(city.tile()), IntStream.range(0, HexGrid.DIRECTIONS).mapToObj(d -> map.grid().neighbor(city.tile(), d)))
                .filter(tile -> tile >= 0 && map.tile(tile).isPassable() && state.unitAt(tile) == null && (tile == city.tile() || state.cityAt(tile) == null)).findFirst().orElse(-1);
    }

    private static GameState with(GameState state, List<Unit> units, Unit recruit) {
        List<Unit> all = new ArrayList<>(units);
        all.add(recruit);
        return state.with(state.camps(), all, state.nextUnit() + 1);
    }

    private static Unit recruit(GameState state, UnitType type, int owner, int tile) {
        return new Unit(state.nextUnit(), type, owner, tile, type.movement).wearing(state.research(owner).armor());
    }

    private static UnitType best(List<Project> kinds, Research research) {
        return kinds.stream().filter(research::allows).reduce((worse, better) -> better).map(project -> project.unit(Faction.NEUTRAL)).orElse(kinds == GUARDS ? UnitType.MILITIA : null);
    }

    private static GameState working(GameState state, City city, BoardMap map) {
        int site = state.worksites(city.owner(), map, Faction.NEUTRAL).stream().max(Comparator.<Integer>comparingInt(tile -> city.improvementAt(tile) != null ? 20
                : (map.tile(tile).resource() == Resource.NONE ? 0 : 10) + map.tile(tile).food() + map.tile(tile).production()).thenComparingInt(tile -> -tile)).orElse(-1);
        return site < 0 ? state : state.withCity(city.with(new Improvement(site, city.improvementAt(site) != null ? city.improvementAt(site).kind()
                : Improvement.fitting(map.tile(site), Faction.NEUTRAL), false)));
    }

    // --- El favor ---

    /** Como quedan todos con ellas al pasar turno: se les olvida lo antiguo, agradecen las rutas y lo que han pedido, y piden otra cosa. */
    static Diplomacy courted(GameState state, GameSetup setup, BoardMap map) {
        int turn = state.turn();
        int players = setup.players().size();
        Diplomacy next = state.diplomacy().keeping(court -> state.lost(court.owner()) != null);
        for (CityState name : next.hasTalks() ? alive(state) : List.<CityState>of()) {
            City home = home(state, name.owner());
            Court court = next.court(home.owner());
            for (int i = 0; i < players; i++) {
                int player = (i + turn) % players; // si dos cumplen a la vez, no siempre el mismo
                if (!state.isAlive(player) || !next.isWelcome(player, home.owner())) {
                    court = court.forsaking(player, turn);
                    continue;
                }
                boolean route = state.caravans().stream().anyMatch(caravan -> caravan.owner() == player && caravan.to() == home.tile());
                court = court.fading(player, route ? Court.ROUTE : 0, turn);
                if (court.errand() != null && court.errand().isDone(state, player, home, map)) {
                    court = court.earning(player, Court.REWARD, turn).with((Errand) null);
                }
            }
            if (turn >= Errand.FIRST && isTime(name, turn, Errand.TERM)) {
                court = court.with(Errand.ask(state, home, players, map));
            }
            next = next.with(court);
        }
        return next;
    }

    /** Si a una le toca hacer algo que hace cada tantos turnos. No todas a la vez. */
    private static boolean isTime(CityState name, int turn, int every) {
        return Math.floorMod(turn + name.ordinal() * 7, every) == 0;
    }

    /** Lo que mandan de vez en cuando a quien las protege: los herreros, una tropa, y los bibliotecarios, una chispa. */
    private static GameState patronized(GameState state, GameSetup setup, BoardMap map) {
        GameState next = state;
        for (CityState name : alive(state)) {
            int patron = state.diplomacy().court(name.owner()).patron();
            City seat = patron < 0 ? null : state.cityAt(state.nation(patron, setup.faction(patron)).capital());
            if (seat == null || !isTime(name, state.turn(), TOKEN)) {
                continue;
            }
            if (name.trade == CityState.Trade.SMITHS) {
                int exit = exit(next, seat, map);
                next = exit < 0 ? next : with(next, next.units(), recruit(next, best(GUARDS, next.research(patron)), patron, exit));
            } else if (name.trade == CityState.Trade.SCHOLARS) {
                Research research = next.research(patron);
                List<Technology> open = Technology.of(map.world()).stream().filter(technology -> !research.has(technology) && !research.isSparked(technology)
                        && technology.requires().stream().allMatch(research::has)).toList();
                next = open.isEmpty() ? next : next.sparked(open.get((int) Math.floorMod(Noise.hash(map.seed(), name.ordinal(), state.turn(), 77), (long) open.size())), patron);
            }
        }
        return next;
    }

    // --- Quien queda ---

    /** Las que siguen gobernando su ciudad, por orden. */
    static List<CityState> alive(GameState state) {
        return Stream.of(CityState.values()).filter(name -> home(state, name.owner()) != null).toList();
    }

    /** La ciudad de una de ellas, o {@code null} si se la han quitado. */
    static City home(GameState state, int owner) {
        return state.cities().stream().filter(city -> city.owner() == owner).findFirst().orElse(null);
    }

    // --- Su turno ---

    /** Todo lo que hacen en su turno, por orden. */
    public static List<Deed> play(Match match) {
        CityStates council = new CityStates(match);
        alive(match.state()).forEach(name -> council.act(name.owner()));
        return List.copyOf(council.deeds);
    }

    /** Lo que contesta una de ellas en cuanto le dicen algo. */
    public static List<Deed> answer(Match match, int owner) {
        CityStates council = new CityStates(match);
        council.reply(owner);
        return List.copyOf(council.deeds);
    }

    private void act(int owner) {
        reply(owner);
        Court.Hire hire = match.state().diplomacy().court(owner).hire();
        if (hire == null && match.state().units().stream().noneMatch(unit -> match.state().atWar(owner, unit.owner()))) {
            return;
        }
        City home = home(match.state(), owner);
        volley(home.tile(), owner);
        List<Integer> guards = match.state().units().stream().filter(unit -> unit.owner() == owner)
                .sorted(Comparator.comparingInt((Unit unit) -> unit.type().isRanged() ? 0 : 1).thenComparingInt(Unit::id)).map(Unit::id).toList();
        for (int guard : guards) {
            Unit unit = match.state().unit(guard);
            if (unit != null && hire != null && unit.tile() != home.tile() && match.state().unitAt(home.tile()) != null) {
                campaign(unit, hire, home.tile());
            } else if (unit != null && !pounce(unit, home.tile(), LEASH)) {
                keepWatch(unit, home.tile());
            }
        }
    }

    /** Va a por la ciudad que le han senalado y ataca lo que encuentre. No la toma: eso es cosa de quien paga. */
    private void campaign(Unit unit, Court.Hire hire, int home) {
        if (pounce(unit, home, FAR)) {
            return;
        }
        GameState state = match.state();
        City target = state.cityAt(hire.target()) != null && state.cityAt(hire.target()).owner() == hire.foe() ? state.cityAt(hire.target())
                : state.cities().stream().filter(city -> city.owner() == hire.foe() && GameState.isMarch(home, city.tile(), map))
                        .min(Comparator.<City>comparingInt(city -> grid.distance(city.tile(), home)).thenComparingInt(City::tile)).orElse(null);
        if (target == null) {
            keepWatch(unit, home);
            return;
        }
        Routes routes = Routes.of(state, unit, map, Faction.NEUTRAL, MARCH);
        int goal = grid.within(target.tile(), SIEGE).stream().filter(tile -> routes.reaches(tile) && (state.unitAt(tile) == null || tile == unit.tile()) && state.cityAt(tile) == null)
                .min(Comparator.<Integer>comparingInt(tile -> Math.abs(grid.distance(tile, target.tile()) - unit.type().range)).thenComparingInt(routes::cost).thenComparingInt(tile -> tile)).orElse(-1);
        if (goal < 0) {
            return;
        }
        List<Integer> path = routes.to(goal);
        var reachable = state.reachable(unit, map, Faction.NEUTRAL);
        for (int i = path.size() - 1; i > 0; i--) {
            if (reachable.containsKey(path.get(i)) && state.unitAt(path.get(i)) == null) {
                record(new Deed(match, match.march(unit.id(), path.get(i), unit.owner()), Table.OBSERVER));
                break;
            }
        }
        Unit now = match.state().unit(unit.id());
        if (now != null) {
            pounce(now, home, FAR);
        }
    }

    /** No le guarda rencor a nadie: si le piden la paz, la firma. Mientras le paguen por la guerra, no. */
    private void reply(int owner) {
        for (Relation relation : match.state().diplomacy().relations()) {
            if (relation.involves(owner) && relation.war() && relation.isAsking(relation.other(owner))) {
                Court.Hire hire = match.state().diplomacy().court(owner).hire();
                boolean paid = hire != null && hire.foe() == relation.other(owner);
                record(new Deed(match, match.parley(paid ? Parley.REFUSE_PEACE : Parley.OFFER_PEACE, owner, relation.other(owner))));
            }
        }
    }

    private void volley(int home, int owner) {
        Strike best;
        do {
            best = match.state().volleys(match.state().cityAt(home), setup, map).values().stream()
                    .max(Comparator.<Strike>comparingInt(strike -> strike.targetFalls() ? 1000 : strike.dealt()).thenComparingInt(strike -> -strike.target())).orElse(null);
        } while (best != null && record(new Deed(match, match.fire(home, best.target(), owner), best, List.of(), Table.OBSERVER)));
    }

    /** Da el mejor golpe que tenga a mano sin alejarse de su ciudad. Quien monta guardia dentro no sale de ella. @param leash cuanto se puede alejar */
    private boolean pounce(Unit unit, int home, int leash) {
        int owner = unit.owner();
        int reach = unit.type().movement + unit.type().range;
        Strike best = null;
        double most = 0;
        for (Unit foe : match.state().units()) {
            if (!match.state().atWar(owner, foe.owner()) || foe.type().isCivilian() || grid.distance(foe.tile(), unit.tile()) > reach) {
                continue;
            }
            Strike strike = match.strike(unit.id(), foe.tile(), owner);
            int stand = strike == null ? -1 : strike.advances() ? strike.target() : strike.from();
            if (stand < 0 || strike.attackerFalls() || grid.distance(stand, home) > (unit.tile() == home ? 0 : leash)) {
                continue;
            }
            double worth = (strike.targetFalls() ? 60 : 0) + RESOLVE * strike.dealt() - strike.taken();
            if (worth > most) {
                best = strike;
                most = worth;
            }
        }
        for (City city : leash < FAR ? List.<City>of() : match.state().cities()) {
            Strike strike = !match.state().atWar(owner, city.owner()) || grid.distance(city.tile(), unit.tile()) > reach ? null : match.strike(unit.id(), city.tile(), owner);
            double worth = strike == null || strike.captured() || strike.attackerFalls() ? 0 : RESOLVE * strike.dealt() - strike.taken();
            if (worth > most) {
                best = strike;
                most = worth;
            }
        }
        return best != null && record(new Deed(match, match.attack(unit.id(), best.target(), owner), best, List.of(), Table.OBSERVER));
    }

    /** Vuelve a su puesto: dentro, si no hay nadie, o pegado a la muralla. */
    private void keepWatch(Unit unit, int home) {
        GameState state = match.state();
        boolean empty = state.unitAt(home) == null;
        if (unit.tile() == home || !empty && grid.distance(unit.tile(), home) <= POST) {
            return;
        }
        state.reachable(unit, map, Faction.NEUTRAL).keySet().stream().filter(tile -> state.unitAt(tile) == null && (empty || tile != home))
                .min(Comparator.<Integer>comparingInt(tile -> grid.distance(tile, home)).thenComparingInt(tile -> tile))
                .filter(tile -> grid.distance(tile, home) < grid.distance(unit.tile(), home))
                .ifPresent(tile -> record(new Deed(match, match.march(unit.id(), tile, unit.owner()), Table.OBSERVER)));
    }

    private boolean record(Deed deed) {
        if (deed.after() == match) {
            return false;
        }
        deeds.add(deed);
        match = deed.after();
        return true;
    }
}
