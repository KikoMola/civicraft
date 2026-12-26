package io.github.kikomola.civicraft.core;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.function.IntUnaryOperator;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Estado de la partida en un instante. Inmutable: cada accion devuelve un estado nuevo.
 *
 * @param research lo que sabe cada jugador. A quien no aparezca se le supone sin tecnologias
 * @param cultures las ideas y el gobierno de cada jugador. A quien no aparezca se le supone sin ideas
 * @param emeralds las que ha reunido cada jugador. A quien no aparezca se le supone sin nada
 * @param camps campamentos de los barbaros
 * @param roads los caminos abiertos, de quien sean
 * @param caravans las rutas comerciales abiertas, de quien sean
 * @param fog lo que alcanza a ver quien mira este estado. El estado real no tiene niebla; las reglas solo se
 *            aplican sobre el, y los que la tienen sirven para saber que se le permite ordenar a un jugador
 */
public record GameState(int turn, List<Unit> units, List<City> cities, int nextUnit, List<Research> research,
        List<Culture> cultures, List<Integer> emeralds, List<Camp> camps, List<Road> roads, List<Caravan> caravans, Diplomacy diplomacy, Fog fog) {
    /** Distancia minima entre dos ciudades. */
    public static final int CITY_SPACING = 4;
    /** Lo mas lejos de su centro que puede llegar el territorio de una ciudad. */
    public static final int CITY_REACH = 3;
    /** Vida que recupera una unidad al saquear. */
    private static final int PILLAGE_HEALING = 25;
    /** Los agravios que guarda un pueblo por lo que le hacen. */
    public static final int CAPITAL_TAKEN = 50;
    public static final int CITY_TAKEN = 25;
    public static final int CITY_STATE_TAKEN = 40;
    public static final int CITY_CONVERTED = 10;
    public static final int PILLAGED = 3;
    public static final int DEAL_BROKEN = 30;
    /** Fuerza que gana en casa quien defiende su territorio. */
    private static final int TERRITORIAL_STRENGTH = 8;
    /** Fuerza que gana quien coge carrerilla por cada casilla que recorre hasta su objetivo, y hasta cuanta. */
    private static final int CHARGE_STRENGTH = 4;
    private static final int MOST_CHARGE = 8;
    /** Lo que andan de mas los barcos de quien tiene un faro. */
    private static final int LIGHTHOUSE_MOVEMENT = 1;
    /** Fuerza que pierde quien asalta la costa desde una barca. */
    public static final int SURF = 8;
    /** Fuerza que gana quien ataca por cada otra tropa propia pegada a su objetivo, y hasta cuanta. */
    static final int SIEGE_STRENGTH = 3;
    static final int MOST_SIEGE = 6;
    /** Fuerza que gana quien sigue un rastro de sangre por cada diez de vida que le falten a su presa, y hasta cuanta. */
    private static final int FRENZY_STRENGTH = 4;
    private static final int HUNT_STRENGTH = 2;
    private static final int MOST_HUNT = 10;
    /** Movimiento que le queda tras atacar a quien no se detiene a luchar. */
    private static final int SKIRMISH_MOVES = 2;
    /** Movimiento que le queda a quien se ensana tras acabar con su presa. Con eso puede volver a atacar. */
    private static final int RAMPAGE_MOVES = 1;
    /** Parte del dano que recibe al defenderse quien se hace una bola. */
    private static final double ARMOR = 0.5;
    /** Fuerza que pierden el dragon y los withers si los pillan posados. */
    public static final int GROUNDED = 15;
    /** De cada cuantos puntos de dano se queda con uno quien chupa la sangre. */
    public static final int LEECHED = 2;
    /** Produccion que saca de un saqueo quien sabe aprovecharlo. */
    private static final int STOLEN = 8;
    /** Vida que recupera por turno, haga lo que haga, quien tiene al lado a quien lo cure. */
    private static final int NURSING = 10;
    /** Comida que desentierra una unidad cada turno. */
    private static final int FORAGED = 3;
    /** Lo que cuesta una casilla de la segunda corona, que en la tercera es el doble, y lo que sube por cada una de mas que haya. */
    private static final int LAND_PRICE = 15;
    private static final int SPRAWL_PRICE = 3;
    /** A que distancia de una ruta es de temer un enemigo. */
    private static final int AMBUSH = 3;
    /** Tropas que mantiene cada ciudad sin que cobren. */
    public static final int FREE_TROOPS = 2;
    /** De cada cuanta produccion se recupera una esmeralda cuando otro termina antes una maravilla. */
    public static final int SALVAGE = 2;
    /** Vida que recupera por turno un barco en la costa de unos cartografos protegidos. */
    private static final int PILOTS_HEALING = 20;
    /** Chispas que da la gran biblioteca. */
    private static final int LIBRARY_SPARKS = 2;
    /** Ciencia que gana quien ha abierto el portal, en porcentaje de la de todas sus ciudades. */
    public static final int EYES_SCIENCE = 10;

    public GameState {
        units = List.copyOf(units);
        cities = List.copyOf(cities);
        research = List.copyOf(research);
        cultures = List.copyOf(cultures);
        emeralds = List.copyOf(emeralds);
        camps = List.copyOf(camps);
        roads = List.copyOf(roads);
        caravans = List.copyOf(caravans);
        // Los identificadores no se reutilizan: asi nadie confunde una unidad nueva con una desaparecida.
        nextUnit = Math.max(nextUnit, 1 + units.stream().mapToInt(Unit::id).max().orElse(-1));
    }

    /** Un estado en el que nadie se habla. */
    public GameState(int turn, List<Unit> units, List<City> cities, int nextUnit, List<Research> research,
            List<Culture> cultures, List<Integer> emeralds, List<Camp> camps, List<Road> roads, Fog fog) {
        this(turn, units, cities, nextUnit, research, cultures, emeralds, camps, roads, List.of(), Diplomacy.TOTAL_WAR, fog);
    }

    public GameState(int turn, List<Unit> units, List<City> cities, int nextUnit, List<Research> research) {
        this(turn, units, cities, nextUnit, research, List.of(), List.of(), List.of(), List.of(), Fog.CLEAR);
    }

    public GameState(int turn, List<Unit> units, List<City> cities) {
        this(turn, units, cities, 0, List.of());
    }

    /** Este estado visto a traves de una niebla. */
    public GameState under(Fog fog) {
        return new GameState(turn, units, cities, nextUnit, research, cultures, emeralds, camps, roads, caravans, diplomacy, fog);
    }

    GameState with(List<Camp> newCamps, List<Unit> newUnits, int newNextUnit) {
        return new GameState(turn, newUnits, cities, newNextUnit, research, cultures, emeralds, newCamps, roads, caravans, diplomacy, fog);
    }

    public GameState with(Diplomacy newDiplomacy) {
        return newDiplomacy == diplomacy ? this
                : new GameState(turn, units, cities, nextUnit, research, cultures, emeralds, camps, roads, caravans, newDiplomacy, fog);
    }

    private GameState withUnits(List<Unit> newUnits) {
        return new GameState(turn, newUnits, cities, nextUnit, research, cultures, emeralds, camps, roads, caravans, diplomacy, fog);
    }

    private GameState withRoads(List<Road> newRoads) {
        return new GameState(turn, units, cities, nextUnit, research, cultures, emeralds, camps, newRoads, caravans, diplomacy, fog);
    }

    private GameState with(List<Caravan> newCaravans, List<Unit> newUnits) {
        return new GameState(turn, newUnits, cities, nextUnit, research, cultures, emeralds, camps, roads, newCaravans, diplomacy, fog);
    }

    /** Este estado con una ciudad cambiada por su nueva version. */
    GameState withCity(City city) {
        return new GameState(turn, units, cities.stream().map(c -> c.tile() == city.tile() ? city : c).toList(), nextUnit,
                research, cultures, emeralds, camps, roads, caravans, diplomacy, fog);
    }

    public static GameState start(GameSetup setup, BoardMap map) {
        List<Integer> starts = StartPositions.choose(map, setup.players());
        List<Unit> units = new ArrayList<>();
        for (int player = 0; player < starts.size(); player++) {
            int home = starts.get(player);
            Faction faction = setup.faction(player);
            units.add(new Unit(units.size(), UnitType.SETTLER, player, home, UnitType.SETTLER.movement));
            for (int d = 0; d < HexGrid.DIRECTIONS; d++) {
                int nb = map.grid().neighbor(home, d);
                if (nb >= 0 && map.tile(nb).isPassable() && units.stream().noneMatch(u -> u.tile() == nb)) {
                    units.add(new Unit(units.size(), faction.scout, player, nb, faction.scout.movement));
                    break;
                }
            }
        }
        return CityStates.settle(new GameState(1, units, List.of()).with(setup.totalWar() ? Diplomacy.TOTAL_WAR : Diplomacy.PEACE), starts, setup, map);
    }

    public Unit unit(int id) {
        for (Unit unit : units) {
            if (unit.id() == id) {
                return unit;
            }
        }
        return null;
    }

    /** El campamento de una casilla, o {@code null}. */
    public Camp campAt(int tile) {
        return camps.stream().filter(camp -> camp.tile() == tile).findFirst().orElse(null);
    }

    /** El camino de una casilla, o {@code null}. */
    public Road roadAt(int tile) {
        return roads.stream().filter(road -> road.tile() == tile).findFirst().orElse(null);
    }

    public Unit unitAt(int tile) {
        for (Unit unit : units) {
            if (unit.tile() == tile) {
                return unit;
            }
        }
        return null;
    }

    public City cityAt(int tile) {
        for (City city : cities) {
            if (city.tile() == tile) {
                return city;
            }
        }
        return null;
    }

    /** Capital de un jugador, la gobierne quien la gobierne: la primera ciudad que fundo. {@code null} si no tiene. */
    City capital(int player) {
        return cities.stream().filter(city -> city.founder() == player).findFirst().orElse(null);
    }

    /** Las capitales de todos los jugadores que han fundado alguna ciudad. */
    List<City> capitals() {
        return cities.stream().filter(city -> !CityState.is(city.founder()) && capital(city.founder()) == city).toList();
    }

    /** Un pueblo tal y como es ahora. Si ha perdido la ciudad que fundo primero, su capital es la mas antigua que le quede. */
    public Nation nation(int player, Faction faction) {
        City seat = cities.stream().filter(city -> city.owner() == player)
                .min(Comparator.comparing(city -> city.founder() != player)).orElse(null);
        return new Nation(faction, research(player), culture(player), seat == null ? -1 : seat.tile(),
                caravans.stream().filter(caravan -> caravan.owner() == player && ownerOf(caravan.to()) == player).map(Caravan::to).collect(Collectors.toSet()));
    }

    /** Casilla tal y como esta ahora: donde hay una ciudad o una zona ya no queda vegetacion. */
    public Tile tile(int index, BoardMap map) {
        Tile tile = map.tile(index);
        if (tile.feature() == Feature.NONE) {
            return tile;
        }
        for (City city : cities) {
            if (city.tile() == index || city.industry().built().containsValue(index)) {
                return tile.cleared();
            }
        }
        return tile;
    }

    /** Ciudad a la que pertenece una casilla, o {@code null} si es tierra de nadie. */
    public City territoryOf(int tile) {
        for (City city : cities) {
            if (city.territory().contains(tile)) {
                return city;
            }
        }
        return null;
    }

    /** Mejora que hay en una casilla, o {@code null}. */
    public Improvement improvementAt(int tile) {
        City city = territoryOf(tile);
        return city == null ? null : city.improvementAt(tile);
    }

    /** Comida que daria una casilla tal y como esta ahora a una ciudad de esa faccion. */
    public int food(int index, BoardMap map, Faction faction) {
        Improvement improvement = improvementAt(index);
        Tile tile = tile(index, map);
        return faction.food(tile) + (improvement == null ? 0 : improvement.food()) + research(landlord(index)).food(tile, improvement)
                + culture(landlord(index)).food(tile);
    }

    public int production(int index, BoardMap map) {
        Improvement improvement = improvementAt(index);
        return tile(index, map).production() + (improvement == null ? 0 : improvement.production())
                + research(landlord(index)).production(tile(index, map), improvement);
    }

    /** El dueno de una casilla, que es quien le saca partido, o -1. */
    private int landlord(int tile) {
        City city = territoryOf(tile);
        return city == null ? -1 : city.owner();
    }

    /** Si una unidad de ese jugador no puede entrar en la casilla por quien la ocupa. */
    boolean isTaken(int tile, int player) {
        City city = cityAt(tile);
        return unitAt(tile) != null || city != null && city.owner() != player;
    }

    /** Si por el terreno de una casilla puede pasar una unidad, este ocupada o no. Los barcos tambien entran en sus ciudades. */
    boolean canEnter(Unit unit, int index, BoardMap map) {
        Tile tile = map.tile(index);
        return switch (unit.type().medium) {
            case LAND -> tile.isPassable() || unit.type().trait == UnitType.Trait.CLIMBER && tile.relief() == Relief.MOUNTAIN && !tile.terrain().water;
            case AMPHIBIOUS -> tile.isPassable() || tile.isNavigable() && tile.terrain() != Terrain.OCEAN;
            case AIR -> tile.terrain() != Terrain.POLAR_ICE;
            case SEA -> {
                City port = cityAt(index);
                yield port != null && port.owner() == unit.owner()
                        || tile.isNavigable() && (tile.terrain() != Terrain.OCEAN || research(unit.owner()).crossesOceans());
            }
        };
    }

    /** Si a una unidad le da igual el terreno: las que navegan, las que vuelan y las que trepan. */
    private static boolean isSurefooted(Unit unit) {
        return unit.type().medium != UnitType.Medium.LAND || unit.type().trait == UnitType.Trait.CLIMBER || unit.type().trait == UnitType.Trait.TELEPORT;
    }

    /** Lo que gasta una unidad en entrar en cada casilla campo a traves. Navegar y volar cuestan siempre 1. */
    IntUnaryOperator movementCosts(Unit unit, BoardMap map, Faction faction) {
        if (isSurefooted(unit)) {
            return tile -> 1;
        }
        BitSet cleared = cleared();
        BitSet home = new BitSet();
        if (culture(unit.owner()).applies(Policy.SUPPLY_LINES)) {
            cities.stream().filter(city -> city.owner() == unit.owner()).forEach(city -> city.territory().forEach(home::set));
        }
        return tile -> home.get(tile) ? 1 : faction.movementCost(cleared.get(tile) ? map.tile(tile).cleared() : map.tile(tile));
    }

    /** Las casillas que se han despejado para construir. */
    BitSet cleared() {
        BitSet cleared = new BitSet();
        for (City city : cities) {
            cleared.set(city.tile());
            city.industry().built().values().forEach(cleared::set);
        }
        return cleared;
    }

    /**
     * Llegada a una casilla.
     *
     * @param movesLeft puntos que quedarian
     * @param previous  paso anterior, o {@code null} si es la casilla de salida
     */
    public record Step(int tile, int movesLeft, Step previous) {
        /** Los pasos desde la salida, incluida. */
        public List<Step> walk() {
            LinkedList<Step> walk = new LinkedList<>();
            for (Step step = this; step != null; step = step.previous) {
                walk.addFirst(step);
            }
            return walk;
        }
    }

    /**
     * Casillas a las que puede llegar la unidad este turno y como. Una unidad
     * que no se ha movido siempre puede avanzar una casilla, por mucho que cueste. Solo se
     * puede ir por terreno explorado. Entre las unidades propias se pasa, pero sin quedarse en su casilla. Subir a una
     * barca propia vacia gasta lo que quede de turno. Quien vive en un nido pasa por encima de todos, solo se posa en otro
     * y gasta en ello el turno.
     */
    public Map<Integer, Step> reachable(Unit unit, BoardMap map, Faction faction) {
        Set<Integer> friends = new HashSet<>();
        Set<Integer> occupied = new HashSet<>();
        units.forEach(other -> (other.owner() == unit.owner() ? friends : occupied).add(other.tile()));
        cities.stream().filter(c -> c.owner() != unit.owner()).map(City::tile).forEach(occupied::add);
        Set<Integer> boats = units.stream().filter(boat -> canBoard(unit, boat)).map(Unit::tile).collect(Collectors.toSet());
        Ways ways = new Ways(this, unit, map, faction);
        Map<Integer, Step> aboard = new HashMap<>();
        Map<Integer, Step> best = new HashMap<>();
        PriorityQueue<int[]> queue = new PriorityQueue<>((a, b) -> b[1] - a[1]);
        best.put(unit.tile(), new Step(unit.tile(), unit.movesLeft(), null));
        queue.add(new int[] {unit.tile(), unit.movesLeft()});
        while (!queue.isEmpty()) {
            int[] entry = queue.poll();
            int tile = entry[0];
            int left = entry[1];
            Step here = best.get(tile);
            if (left <= 0 || here.movesLeft() > left) {
                continue;
            }
            boolean fresh = tile == unit.tile() && left == movement(unit);
            ways.from(tile, (nb, cost) -> {
                if (boats.contains(nb)) {
                    aboard.putIfAbsent(nb, new Step(nb, 0, here));
                }
                if (cost > left && !fresh || !fog.isExplored(nb) || occupied.contains(nb) && !unit.type().isAircraft() || !canEnter(unit, nb, map)) {
                    return;
                }
                int remaining = Math.max(0, left - cost);
                Step known = best.get(nb);
                if (known == null || remaining > known.movesLeft()) {
                    best.put(nb, new Step(nb, remaining, here));
                    queue.add(new int[] {nb, remaining});
                }
            });
        }
        best.keySet().removeAll(friends); // la suya, tambien
        if (unit.type().isAircraft()) {
            best.keySet().removeAll(occupied);
            best.keySet().retainAll(perches(unit.owner(), map));
            best.replaceAll((tile, step) -> new Step(tile, 0, step.previous()));
        }
        best.putAll(aboard);
        return best;
    }

    /** Donde pueden posarse los dragones y los withers de un jugador: en sus ciudades y en sus nidos y alrededor de ellos. */
    public Set<Integer> perches(int player, BoardMap map) {
        Set<Integer> perches = new HashSet<>();
        for (City city : cities) {
            if (city.owner() == player) {
                perches.add(city.tile());
                perches.addAll(nest(city, map));
            }
        }
        return perches;
    }

    /** Las casillas del nido de una ciudad, empezando por la suya. */
    private static List<Integer> nest(City city, BoardMap map) {
        int nest = city.industry().built().getOrDefault(Project.ROOST, -1);
        return nest < 0 ? List.of() : map.grid().within(nest, 1).stream().sorted(Comparator.comparingInt(tile -> tile == nest ? -1 : tile)).toList();
    }

    /** Casillas que se recorren hasta {@code destination}, incluidas la de salida y la de llegada. */
    public static List<Integer> path(Map<Integer, Step> reachable, int destination) {
        return reachable.get(destination).walk().stream().map(Step::tile).toList();
    }

    /** Mueve la unidad, o devuelve este mismo estado si el movimiento no es legal. */
    public GameState move(int unitId, int destination, int player, GameSetup setup, BoardMap map) {
        Unit unit = unit(unitId);
        if (unit == null || unit.owner() != player) {
            return this;
        }
        if (landings(unit, map).contains(destination)) {
            return landing(unitId, destination);
        }
        Step step = reachable(unit, map, setup.faction(player)).get(destination);
        if (step == null) {
            return this;
        }
        return unitAt(destination) != null ? boarding(unitId, destination) : placing(unitId, destination, step.movesLeft());
    }

    /** Este estado con una unidad en otra casilla. */
    GameState placing(int unitId, int tile, int movesLeft) {
        return withUnits(units.stream().map(u -> u.id() == unitId ? u.movedTo(tile, movesLeft) : u).toList());
    }

    /** Lo que tiene un pueblo, a grandes rasgos. */
    Race.Might might(int player) {
        return new Race.Might((int) cities.stream().filter(city -> city.owner() == player).count(),
                units.stream().filter(unit -> unit.owner() == player).flatMap(unit -> unit.cargo() == null ? Stream.of(unit) : Stream.of(unit, unit.cargo()))
                        .filter(unit -> unit.type().isTroop()).mapToInt(Strike::strength).sum(), research(player).known().size(), emeraldsOf(player));
    }

    // --- Fronteras ---

    /** Si una unidad pasa aunque la frontera este cerrada: los exploradores, los clerigos, los comerciantes y las barcas que los llevan. */
    private static boolean isEnvoy(Unit unit) {
        return unit.type().isScout() || unit.type() == UnitType.CLERIC || unit.type() == UnitType.MERCHANT || unit.cargo() != null && isEnvoy(unit.cargo());
    }

    /** Las casillas en las que no puede entrar una unidad porque su dueno no la deja pasar. */
    BitSet barred(Unit unit) {
        BitSet barred = new BitSet();
        if (diplomacy.footing() == Diplomacy.Footing.TOTAL_WAR || isEnvoy(unit)) {
            return barred;
        }
        for (City city : cities) {
            if (diplomacy.closes(city.owner(), unit.owner())) {
                city.territory().forEach(barred::set);
            }
        }
        return barred;
    }

    /** Si a una unidad le cierran el paso de una casilla a otra. A quien ya estaba dentro no se le impide moverse para salir. */
    public boolean isBarred(Unit unit, int from, int to) {
        BitSet barred = barred(unit);
        return barred.get(to) && !barred.get(from);
    }

    /** Este estado sin nadie donde no lo quieren: quien este en tierra ajena con la frontera cerrada sale por donde le quede mas cerca. */
    GameState evicted(BoardMap map) {
        GameState next = this;
        for (Unit unit : units) {
            BitSet barred = unit.owner() == Barbarians.OWNER || unit.type().isAircraft() ? new BitSet() : barred(unit);
            int exit = barred.get(unit.tile()) ? next.exit(unit, barred, map) : -1;
            if (exit >= 0) {
                next = next.placing(unit.id(), exit, unit.movesLeft());
            }
        }
        return next;
    }

    /** La casilla libre mas cercana a la que puede salir una unidad, o -1 si no hay ninguna. */
    private int exit(Unit unit, BitSet barred, BoardMap map) {
        BitSet seen = new BitSet();
        ArrayDeque<Integer> queue = new ArrayDeque<>(List.of(unit.tile()));
        seen.set(unit.tile());
        while (!queue.isEmpty()) {
            int tile = queue.poll();
            if (!barred.get(tile) && !isTaken(tile, unit.owner())) {
                return tile;
            }
            for (int d = 0; d < HexGrid.DIRECTIONS; d++) {
                int nb = map.grid().neighbor(tile, d);
                if (nb >= 0 && !seen.get(nb) && canEnter(unit, nb, map)) {
                    seen.set(nb);
                    queue.add(nb);
                }
            }
        }
        return -1;
    }

    // --- Diplomacia ---

    /** Si dos pueblos pueden atacarse. */
    public boolean atWar(int one, int other) {
        return diplomacy.atWar(one, other);
    }

    /** Un pueblo le dice algo a otro. Si no viene a cuento, no pasa nada. */
    public GameState parley(Parley word, int player, int rival, BoardMap map) {
        return switch (word) {
            case DECLARE_WAR -> declareWar(player, rival, map);
            case OFFER_PEACE -> offerPeace(player, rival, map);
            case REFUSE_PEACE -> with(diplomacy.refusing(player, rival, turn));
            case ACCEPT_DEAL -> accepted(player, rival, map);
            case REFUSE_DEAL -> with(diplomacy.declining(player, rival, turn));
            case DENOUNCE -> with(diplomacy.denouncing(player, rival, turn));
            case PART -> parted(player, rival, map);
            case GIFT -> given(player, rival);
            case OPEN_BORDERS, CLOSE_BORDERS -> openBorders(player, rival, word == Parley.OPEN_BORDERS, map);
        };
    }

    /** Si un pueblo le puede hacer ahora un regalo a una ciudad-estado. */
    public boolean canGift(int player, int owner) {
        return diplomacy.isWelcome(player, owner) && diplomacy.court(owner).favor(player) < Court.MOST && emeraldsOf(player) >= Court.price(turn);
    }

    private GameState given(int player, int owner) {
        return !canGift(player, owner) ? this : with(diplomacy.with(diplomacy.court(owner).thanking(player, turn))).withEmeralds(player, emeraldsOf(player) - Court.price(turn));
    }

    // --- Acuerdos con las ciudades-estado ---

    /** Lo que le costaria a un jugador que se le uniese una ciudad-estado mas. */
    public int annexPrice(int player) {
        return Court.annexPrice((int) cities.stream().filter(city -> city.owner() == player && CityState.is(city.founder())).count(), turn);
    }

    /**
     * Por que un pueblo no puede acordar algo con una ciudad-estado, o {@code null} si puede.
     *
     * @param target la ciudad enemiga a la que se la quiere mandar, si es para eso
     */
    public Affair.Problem problem(Affair affair, int player, int owner, int target, BoardMap map) {
        if (!CityState.is(owner) || !diplomacy.hasTalks()) {
            return Affair.Problem.ESTRANGED;
        }
        Court court = diplomacy.court(owner);
        City home = CityStates.home(this, owner);
        if (affair == Affair.FREE) {
            City lost = home != null ? null : lost(owner);
            return lost == null || lost.owner() != player || court.taker() == player || cities.stream().filter(city -> city.owner() == player).count() < 2 ? Affair.Problem.FREE : null;
        }
        if (home == null || !diplomacy.isWelcome(player, owner)) {
            return Affair.Problem.ESTRANGED;
        }
        if (affair == Affair.ANNEX) {
            return court.patron() != player ? Affair.Problem.UNPROTECTED : turn - court.since() < Court.TRUST ? Affair.Problem.TOO_SOON
                    : emeraldsOf(player) < annexPrice(player) ? Affair.Problem.POOR : null;
        }
        if (!court.isFriend(player)) {
            return Affair.Problem.COLD;
        }
        City goal = cityAt(target);
        int foe = goal == null ? -1 : goal.owner();
        if (foe < 0 || foe == player || foe >= Barbarians.OWNER || !diplomacy.haveMet(player, foe) || !atWar(player, foe)) {
            return Affair.Problem.PEACE;
        }
        boolean hired = court.hire() != null && court.hire().by() == player && court.hire().foe() == foe;
        return !hired && (court.hire() != null || !diplomacy.enemies(owner).isEmpty()) ? Affair.Problem.BUSY
                : court.patron() == foe || court.favor(foe) > court.favor(player) ? Affair.Problem.LOYAL
                : !isMarch(home.tile(), target, map) ? Affair.Problem.FAR
                : !hired && emeraldsOf(player) < court.hirePrice(player, turn) ? Affair.Problem.POOR : null;
    }

    /** La ciudad que fue de una ciudad-estado, la gobierne quien la gobierne, o {@code null} si no queda nada de ella. */
    public City lost(int owner) {
        return cities.stream().filter(city -> city.founder() == owner).findFirst().orElse(null);
    }

    /** Si unas tropas podrian ir a pie de una casilla a otra sin alejarse demasiado. */
    static boolean isMarch(int from, int to, BoardMap map) {
        BitSet seen = new BitSet();
        List<Integer> edge = List.of(from);
        seen.set(from);
        for (int step = 0; step < Court.REACH && !edge.isEmpty(); step++) {
            List<Integer> next = new ArrayList<>();
            for (int tile : edge) {
                for (int d = 0; d < HexGrid.DIRECTIONS; d++) {
                    int nb = map.grid().neighbor(tile, d);
                    if (nb == to) {
                        return true;
                    }
                    if (nb >= 0 && !seen.get(nb) && map.tile(nb).isPassable()) {
                        seen.set(nb);
                        next.add(nb);
                    }
                }
            }
            edge = next;
        }
        return false;
    }

    /** Un pueblo acuerda algo con una ciudad-estado, o nada si no puede. */
    public GameState agreed(Affair affair, int player, int owner, int target, BoardMap map) {
        if (problem(affair, player, owner, target, map) != null) {
            return this;
        }
        Court court = diplomacy.court(owner);
        return switch (affair) {
            case HIRE -> {
                Court.Hire hire = court.hire();
                if (hire != null) {
                    yield with(diplomacy.with(court.with(new Court.Hire(player, hire.foe(), target, hire.until()))));
                }
                int foe = cityAt(target).owner();
                GameState next = withEmeralds(player, emeraldsOf(player) - court.hirePrice(player, turn)).with(diplomacy.barring(owner, foe)).evicted(map);
                yield CityStates.raising(next.with(next.diplomacy.enlisting(owner, new Court.Hire(player, foe, target, turn + Court.CAMPAIGN), turn)), owner,
                        Court.BAND + (court.patron() == player ? Court.GUARD_BAND : 0), map);
            }
            case ANNEX -> withEmeralds(player, emeraldsOf(player) - annexPrice(player)).withCity(CityStates.home(this, owner).ceded(player))
                    .withUnits(units.stream().map(unit -> unit.owner() == owner ? unit.capturedBy(player) : unit).toList())
                    .with(diplomacy.taking(player, owner, turn, true)).evicted(map);
            case FREE -> freed(player, owner, map);
        };
    }

    private GameState freed(int player, int owner, BoardMap map) {
        City city = lost(owner);
        GameState next = withCity(city.ceded(owner)).with(diplomacy.freeing(player, owner, turn)).evicted(map);
        Unit inside = next.unitAt(city.tile());
        if (inside != null) {
            BitSet gates = new BitSet();
            gates.set(city.tile());
            int exit = next.exit(inside, gates, map);
            next = exit < 0 ? next : next.placing(inside.id(), exit, inside.movesLeft());
        }
        return CityStates.raising(next, owner, 1, map);
    }

    /** Un pueblo le declara la guerra a otro. Las tropas de cada uno que estuvieran de paso por la tierra del otro salen antes de empezar. */
    GameState declareWar(int player, int rival, BoardMap map) {
        Diplomacy next = diplomacy.declaring(player, rival, turn);
        if (next == diplomacy) {
            return this;
        }
        next = next.wronging(player, rival, cause(player, rival).grievances + (diplomacy.between(player, rival).trade().pacts().isEmpty() ? 0 : DEAL_BROKEN));
        Diplomacy closed = diplomacy.barring(player, rival);
        for (int ally : diplomacy.defenders(rival, player)) {
            if (isAlive(ally)) {
                next = next.defending(ally, player, turn);
                closed = closed.barring(ally, player);
            }
        }
        next = CityState.is(rival) ? next.slighting(player, rival, turn) : next;
        return with(closed).evicted(map).with(next);
    }

    // --- Amistades y alianzas ---

    /** Un pueblo deja de ser amigo o aliado de otro. Si el otro esta a punto de ganar, nadie se lo tiene en cuenta. */
    private GameState parted(int player, int rival, BoardMap map) {
        Diplomacy next = diplomacy.parting(player, rival, turn, launchpad(rival) != null);
        return next == diplomacy ? this : with(next).evicted(map);
    }

    /** Fuerza que gana quien lucha contra un enemigo comun: con una alianza de armas o, si va camino de El End, con todos los que lo persiguen. */
    int comradeship(int player, int foe) {
        if (foe == Barbarians.OWNER || player == Barbarians.OWNER || !diplomacy.hasTalks() || !atWar(player, foe)) {
            return 0;
        }
        int ally = diplomacy.ally(player, Bond.Kind.WAR);
        return ally >= 0 && atWar(ally, foe) || launchpad(foe) != null ? Bond.WAR_BONUS : 0;
    }

    // --- Tratos ---

    /** Si un pueblo le puede dar algo a otro. */
    public boolean canGive(int giver, int taker, Article article, BoardMap map) {
        Relation relation = diplomacy.between(giver, taker);
        if (relation == null) {
            return false;
        }
        int value = article.value();
        return switch (article.kind()) {
            case EMERALDS -> value > 0 && value <= emeraldsOf(giver);
            case TRIBUTE -> value > 0 && value <= Deal.MAX_TRIBUTE;
            case RESOURCE -> article.resource().strategic // lo que le mandan otros no lo puede revender
                    && mines(giver, article.resource(), map) > diplomacy.pacts(giver, false).filter(article::equals).count();
            case MAPS -> true;
            case BORDERS -> !relation.isBound(giver);
            case CITY -> {
                City city = cityAt(value);
                yield city != null && city.owner() == giver && !city.equals(capital(giver)) && cities.stream().filter(other -> other.owner() == giver).count() > 1;
            }
            case WAR -> value != giver && value != taker && !CityState.is(value) && isAlive(value) && diplomacy.hasTalks() && diplomacy.atWar(taker, value) && !diplomacy.atWar(giver, value)
                    && diplomacy.warProblem(giver, value, turn) == null;
            case BOND -> article.bond() != null && diplomacy.canBond(giver, taker, article.bond(), turn);
        };
    }

    /** Si un trato se puede cerrar tal y como estan las cosas. */
    public boolean isFeasible(Deal deal, BoardMap map) {
        Relation relation = diplomacy.between(deal.from(), deal.to());
        if (relation == null || !diplomacy.hasTalks() || !relation.war() && deal.isEmpty() || relation.war() && turn - relation.since() < Relation.FIRST_TALKS) {
            return false;
        }
        for (int giver : new int[] {deal.from(), deal.to()}) {
            List<Article> given = deal.givenBy(giver);
            // De esmeraldas, de mapas y de fronteras solo cabe una linea; de lo demas, las que hagan falta mientras no se repitan.
            long lines = given.stream().map(article -> switch (article.kind()) {
                case EMERALDS, TRIBUTE, MAPS, BORDERS, BOND -> new Article(article.kind(), 0);
                case RESOURCE, CITY, WAR -> article;
            }).distinct().count();
            if (lines != given.size() || !given.stream().allMatch(article -> canGive(giver, giver == deal.from() ? deal.to() : deal.from(), article, map))) {
                return false;
            }
        }
        return true;
    }

    /** Un pueblo le propone un trato a otro. Tiene que saber como se pacta todo lo que lleva. */
    GameState offered(Deal deal, BoardMap map) {
        return !knowsHow(deal) || !isFeasible(deal, map) ? this : with(diplomacy.offering(new Deal(deal.from(), deal.to(), turn, deal.gives(), deal.asks())));
    }

    private boolean knowsHow(Deal deal) {
        return Stream.concat(deal.gives().stream(), deal.asks().stream()).allMatch(article -> culture(deal.from()).has(article.idea()));
    }

    private GameState accepted(int player, int rival, BoardMap map) {
        Relation relation = diplomacy.between(player, rival);
        Deal deal = relation == null ? null : relation.trade().offer();
        return deal == null || deal.from() != rival || !isFeasible(deal, map) ? this : signed(deal, map);
    }

    /** Este estado con un trato cerrado. Los mapas los reparte la partida, que es la que sabe que ha visto cada uno. */
    private GameState signed(Deal deal, BoardMap map) {
        GameState next = with(diplomacy.signing(deal, turn));
        for (int giver : new int[] {deal.from(), deal.to()}) {
            int taker = giver == deal.from() ? deal.to() : deal.from();
            for (Article article : deal.givenBy(giver)) {
                next = switch (article.kind()) {
                    case EMERALDS -> next.withEmeralds(giver, next.emeraldsOf(giver) - article.value()).withEmeralds(taker, next.emeraldsOf(taker) + article.value());
                    case CITY -> next.withCity(next.cityAt(article.value()).ceded(taker));
                    case WAR -> next.declareWar(giver, article.value(), map);
                    case TRIBUTE, RESOURCE, MAPS, BORDERS, BOND -> next;
                };
            }
        }
        return next.evicted(map);
    }

    /** Este estado con lo que se pagan unos a otros cada turno. Quien no tiene bastante da lo que tenga. */
    private GameState settled(BoardMap map) {
        GameState next = this;
        for (Relation relation : diplomacy.relations()) {
            for (Deal.Pact pact : relation.trade().pacts()) {
                if (pact.article().kind() == Article.Kind.TRIBUTE) {
                    int paid = Math.min(pact.article().value(), next.emeraldsOf(pact.giver()));
                    int taker = relation.other(pact.giver());
                    next = next.withEmeralds(pact.giver(), next.emeraldsOf(pact.giver()) - paid).withEmeralds(taker, next.emeraldsOf(taker) + paid);
                }
            }
        }
        // Quien ha perdido el yacimiento ya no puede mandar lo que saca de el.
        return next.with(diplomacy.without(pact -> pact.article().kind() == Article.Kind.RESOURCE && mines(pact.giver(), pact.article().resource(), map) == 0));
    }

    /** Lo justificada que estaria una guerra. Mientras una expedicion esta de camino, a su dueno lo puede atacar cualquiera. */
    Relation.Cause cause(int player, int rival) {
        return diplomacy.cause(player, rival, turn, launchpad(rival) != null);
    }

    /** Este estado con los agravios de haberle quitado una ciudad a otro. Recuperar una propia no es ninguno. */
    GameState resented(int player, City taken) {
        if (CityState.is(taken.owner()) && player < Barbarians.OWNER) {
            Diplomacy next = diplomacy.wronging(player, taken.owner(), CITY_STATE_TAKEN);
            return with(next.taking(player, taken.owner(), turn, false));
        }
        return taken.founder() == player ? this
                : with(diplomacy.wronging(player, taken.owner(), !CityState.is(taken.founder()) && taken.tile() == capital(taken.founder()).tile() ? CAPITAL_TAKEN : CITY_TAKEN));
    }

    /** Un pueblo le ofrece la paz a otro o, si ya se la habian ofrecido, la firma y cada uno vuelve a su tierra. */
    private GameState offerPeace(int player, int rival, BoardMap map) {
        Diplomacy next = diplomacy.asking(player, rival, turn);
        return next == diplomacy ? this : next.atWar(player, rival) ? with(next) : with(next).evicted(map);
    }

    /** Un pueblo deja pasar por su territorio a las tropas de otro, o deja de hacerlo. */
    private GameState openBorders(int player, int guest, boolean open, BoardMap map) {
        Diplomacy next = diplomacy.opening(player, guest, open);
        return next == diplomacy ? this : open ? with(next) : with(next).evicted(map);
    }

    // --- Barcas ---

    static boolean canBoard(Unit unit, Unit boat) {
        return boat.type().isTransport() && boat.owner() == unit.owner() && boat.cargo() == null
                && unit.type().medium == UnitType.Medium.LAND;
    }

    /** Barca que lleva a bordo a una unidad, o {@code null}. */
    public Unit carrier(int unitId) {
        return units.stream().filter(boat -> boat.cargo() != null && boat.cargo().id() == unitId).findFirst().orElse(null);
    }

    /** Este estado con una unidad a bordo de la barca que hay en una casilla. */
    GameState boarding(int unitId, int tile) {
        Unit passenger = unit(unitId);
        return withUnits(units.stream().filter(u -> u != passenger).map(u -> u.tile() == tile ? u.carrying(passenger) : u).toList());
    }

    /**
     * Casillas vecinas en las que una barca puede dejar a su pasajero. Quien acaba de subir no baja hasta el turno
     * siguiente, y en una ciudad con puerto entra la barca entera.
     */
    public List<Integer> landings(Unit boat, BoardMap map) {
        Unit passenger = boat.cargo();
        if (passenger == null || passenger.movesLeft() <= 0 || boat.movesLeft() <= 0) {
            return List.of();
        }
        List<Integer> tiles = new ArrayList<>();
        for (int d = 0; d < HexGrid.DIRECTIONS; d++) {
            int nb = map.grid().neighbor(boat.tile(), d);
            if (nb >= 0 && canEnter(passenger, nb, map) && !canEnter(boat, nb, map) && !isTaken(nb, boat.owner())
                    && !isBarred(passenger, boat.tile(), nb)) {
                tiles.add(nb);
            }
        }
        return tiles;
    }

    /** Este estado con el pasajero de una barca en tierra. Desembarcar gasta su turno y un punto de movimiento de la barca. */
    GameState landing(int boatId, int tile) {
        Unit boat = unit(boatId);
        List<Unit> next = new ArrayList<>(units);
        next.set(units.indexOf(boat), boat.movedTo(boat.tile(), boat.movesLeft() - 1).carrying(null));
        next.add(boat.cargo().movedTo(tile, 0));
        return withUnits(next);
    }

    /** Da una orden a la unidad, o devuelve este mismo estado si es ajena. */
    public GameState order(int unitId, Order order, int player) {
        Unit unit = unit(unitId);
        if (unit == null || unit.owner() != player || unit.order() == order || order == Order.TRADE) {
            return this;
        }
        return withUnits(units.stream().map(u -> u.id() == unitId ? u.with(order) : u).toList());
    }

    /** Pone a una unidad en camino a una casilla. */
    GameState heading(int unitId, int destination) {
        return withUnits(units.stream().map(u -> u.id() == unitId ? u.heading(destination) : u).toList());
    }

    /** Unidades de un jugador que esperan ordenes. */
    public List<Unit> idleUnits(int player) {
        return units.stream().filter(u -> u.owner() == player && u.needsOrders()).toList();
    }

    // --- Ciudades ---

    /** Que impide a este colono fundar en su casilla, o {@code null} si puede. */
    public FoundingProblem foundingProblem(Unit settler, BoardMap map) {
        if (cities.stream().anyMatch(c -> map.grid().distance(c.tile(), settler.tile()) < CITY_SPACING)) {
            return FoundingProblem.TOO_CLOSE;
        }
        City landlord = territoryOf(settler.tile());
        if (landlord != null && landlord.owner() != settler.owner()) {
            return FoundingProblem.FOREIGN_LAND;
        }
        if (map.isGateway(settler.tile())) {
            return FoundingProblem.GATEWAY;
        }
        return settler.movesLeft() <= 0 ? FoundingProblem.NO_MOVES : null;
    }

    /** Convierte al colono en una ciudad, o devuelve este mismo estado si no es legal. */
    public GameState foundCity(int unitId, int player, GameSetup setup, BoardMap map) {
        Unit settler = unit(unitId);
        if (settler == null || settler.owner() != player || settler.type() != UnitType.SETTLER
                || foundingProblem(settler, map) != null) {
            return this;
        }
        List<Integer> territory = new ArrayList<>();
        territory.add(settler.tile());
        for (int d = 0; d < HexGrid.DIRECTIONS; d++) {
            int nb = map.grid().neighbor(settler.tile(), d);
            if (canClaim(nb, map)) {
                territory.add(nb);
            }
        }
        Faction faction = setup.faction(player);
        int name = (int) cities.stream().filter(c -> setup.faction(c.founder()) == faction).count();
        // CITY_REACH es menor que CITY_SPACING, asi que la casilla nunca es ya de otra ciudad propia.
        List<City> grown = new ArrayList<>(cities);
        grown.add(new City(player, name, settler.tile(), 1, 0, territory));
        return new GameState(turn, units.stream().filter(u -> u.id() != unitId).toList(), grown, nextUnit, research, cultures, emeralds, camps, roads, caravans, diplomacy, fog);
    }

    private boolean canClaim(int tile, BoardMap map) {
        return tile >= 0 && map.tile(tile).terrain() != Terrain.POLAR_ICE && territoryOf(tile) == null;
    }

    public GameState endTurn(GameSetup setup, BoardMap map) {
        GameState next = new GameState(turn + 1, units.stream().map(u -> u.refreshed(healing(u, map), movement(u))).toList(), cities, nextUnit, research, cultures, emeralds, camps, roads, caravans, diplomacy, fog);
        for (City city : cities) {
            // De una en una: dos ciudades no pueden ocupar la misma casilla en el mismo turno.
            City now = next.cityAt(city.tile()); // puede que le hayan quitado una maravilla de las manos
            next = next.withCity(next.expanded(next.fed(now, setup, map), setup, map).repaired(next.nation(city.owner(), setup.faction(city.owner()))));
            next = next.produce(next.cityAt(city.tile()), setup.faction(city.owner()), map);
            next = next.withCity(next.cityAt(city.tile()).recovering().reloaded());
        }
        // La que sale este turno no anda todavia.
        for (City city : cities) {
            City now = next.cityAt(city.tile());
            next = city.industry().isTravelling() ? next.withCity(now.with(now.industry().nearing())) : next;
        }
        if (next.turn % Faith.SPREAD_TURNS == 0) {
            next = next.spreadingFaith(map);
        }
        // Al final: lo que se aprende este turno se nota a partir del siguiente.
        List<Research> learned = new ArrayList<>();
        List<Culture> matured = new ArrayList<>();
        for (int player = 0; player < setup.players().size(); player++) {
            learned.add(next.research(player).advanced(science(player, setup.faction(player), map)));
            matured.add(culture(player).advanced(culture(player, setup.faction(player), map)));
        }
        return CityStates.muster(Barbarians.muster(next.withRoads(Road.extended(next, setup, map)).withResearch(CityStates.schooled(learned, next)).withCultures(matured).collected(setup, map).settled(map).courted(setup, map).armored().refreshed().evicted(map), setup, map), setup, map);
    }

    private GameState refreshed() {
        return with(diplomacy.refreshed(turn));
    }

    /** Este estado con cada tropa vestida como sabe su pueblo. Los monstruos se arman cuando ya lo han hecho todos los demas. */
    private GameState armored() {
        int common = IntStream.range(0, Math.min(research.size(), Barbarians.OWNER)).filter(this::isAlive).map(player -> research(player).armor()).min().orElse(0);
        return withUnits(units.stream().map(unit -> unit.wearing(unit.owner() == Barbarians.OWNER ? common : research(unit.owner()).armor())).toList());
    }

    /** Puntos de movimiento con los que empieza cada turno una unidad. */
    public int movement(Unit unit) {
        return research(unit.owner()).movement(unit.type()) + culture(unit.owner()).movement(unit.type()) + (unit.type().sails && cities.stream()
                .anyMatch(city -> city.owner() == unit.owner() && city.industry().has(Project.LIGHTHOUSE)) ? LIGHTHOUSE_MOVEMENT : 0);
    }

    /**
     * Vida que recupera al pasar turno. Con un allay propio al lado, siempre algo; lo demas, solo si ha descansado, y mas
     * cuanto mejor este a cubierto. Junto a la lava, en cambio, la pierde.
     */
    private int healing(Unit unit, BoardMap map) {
        int nursing = units.stream().anyMatch(other -> other.type() == UnitType.ALLAY && other.owner() == unit.owner()
                && map.grid().distance(other.tile(), unit.tile()) == 1) ? NURSING : 0;
        if (isScorched(unit, unit.tile(), map)) {
            return nursing - Math.clamp(unit.health() - World.SCORCH, 0, World.SCORCH);
        }
        if (unit.movesLeft() < movement(unit)) {
            return nursing;
        }
        if (unit.type().sails && culture(unit.owner()).patronage().wards(CityState.Trade.MAPMAKERS) > 0 && isMoored(unit, map)) {
            return nursing + PILOTS_HEALING;
        }
        City land = territoryOf(unit.tile());
        boolean home = land != null && land.owner() == unit.owner();
        return nursing + (!home ? 10 : land.tile() == unit.tile() ? 20 : 15) + research(unit.owner()).healing();
    }

    /** Si un barco esta en la costa de unos cartografos protegidos. */
    private boolean isMoored(Unit boat, BoardMap map) {
        return cities.stream().anyMatch(city -> CityState.is(city.owner()) && CityState.of(city.owner()).trade == CityState.Trade.MAPMAKERS
                && diplomacy.court(city.owner()).patron() == boat.owner() && map.grid().distance(city.tile(), boat.tile()) <= CITY_REACH);
    }

    /**
     * Si la lava de al lado de una casilla quemaria a una unidad que acabase en ella el turno. En su territorio esta a salvo,
     * y a los barbaros, que viven alli, no les hace nada.
     */
    public boolean isScorched(Unit unit, int tile, BoardMap map) {
        return unit.type().medium == UnitType.Medium.LAND && unit.owner() != Barbarians.OWNER && map.isScorching(tile)
                && !isHome(unit.owner(), tile);
    }

    // --- Investigacion ---

    /** Lo que sabe un jugador. */
    public Research research(int player) {
        return player >= 0 && player < research.size() ? research.get(player) : Research.NONE;
    }

    private GameState withResearch(List<Research> newResearch) {
        return new GameState(turn, units, cities, nextUnit, newResearch, cultures, emeralds, camps, roads, caravans, diplomacy, fog);
    }

    /** Ciencia que reune un jugador por turno. */
    public int science(int player, Faction faction, BoardMap map) {
        Nation nation = nation(player, faction);
        int total = cities.stream().filter(c -> c.owner() == player).mapToInt(city -> city.science(map, nation)).sum();
        int extra = (holds(player, Project.ENDER_EYES) ? EYES_SCIENCE : 0) + (diplomacy.ally(player, Bond.Kind.SCIENCE) >= 0 ? Bond.SCIENCE_BONUS : 0);
        return total + total * extra / 100;
    }

    /** Si alguna ciudad de un jugador tiene algo construido. */
    boolean holds(int player, Project project) {
        return cities.stream().anyMatch(city -> city.owner() == player && city.industry().has(project));
    }

    /** La ciudad de un jugador de la que salio la expedicion a la que menos le falta por llegar, o {@code null}. */
    public City launchpad(int player) {
        return cities.stream().filter(city -> city.owner() == player && city.industry().isTravelling())
                .min(Comparator.<City>comparingInt(city -> city.industry().journey()).thenComparingInt(City::tile)).orElse(null);
    }

    /** Si un jugador reune ciencia y no ha decidido en que emplearla. */
    public boolean needsResearch(int player) {
        return cities.stream().anyMatch(city -> city.owner() == player) && research(player).isIdle();
    }

    /**
     * Planea investigar una tecnologia y lo que haga falta para llegar a ella, o devuelve este mismo estado si no
     * cambia nada.
     *
     * @param append dejarla para despues de lo ya planeado
     */
    public GameState study(Technology technology, boolean append, int player) {
        Research before = research(player);
        Research after = before.planning(technology, append);
        if (player < 0 || after == before) {
            return this;
        }
        return withResearch(player, after);
    }

    private GameState withResearch(int player, Research after) {
        List<Research> all = new ArrayList<>();
        for (int i = 0; i < Math.max(research.size(), player + 1); i++) {
            all.add(i == player ? after : research(i));
        }
        return withResearch(all);
    }

    /** Este estado con una chispa mas para un jugador, o el mismo si no le sirve de nada. */
    GameState sparked(Technology technology, int player) {
        if (player >= Barbarians.OWNER) {
            return this;
        }
        Research after = research(player).sparked(technology);
        return after == research(player) ? this : withResearch(player, after);
    }

    /** Para partidas anteriores a las tecnologias: cada jugador conoce las que hacen falta para tener lo que ya tiene. */
    public GameState inheritingResearch(GameSetup setup) {
        List<Research> inherited = new ArrayList<>();
        for (int player = 0; player < setup.players().size(); player++) {
            Set<Project> projects = new HashSet<>();
            Set<Improvement.Kind> kinds = new HashSet<>();
            for (City city : cities) {
                if (city.owner() == player) {
                    projects.addAll(city.industry().built().keySet());
                    projects.addAll(city.industry().shelved().keySet());
                    city.industry().queue().forEach(job -> projects.add(job.project()));
                    city.improvements().forEach(improvement -> kinds.add(improvement.kind()));
                }
            }
            for (Unit unit : units) {
                for (Project project : Project.values()) {
                    if (unit.owner() == player && project.unit(setup.faction(player)) == unit.type()) {
                        projects.add(project);
                    }
                }
            }
            inherited.add(Research.knowing(Research.behind(projects, kinds)));
        }
        return withResearch(inherited);
    }

    // --- Cultura ---

    /** Las ideas y el gobierno de un jugador. */
    public Culture culture(int player) {
        return player >= 0 && player < cultures.size() ? cultures.get(player) : Culture.NONE;
    }

    /** Cultura que reune un jugador por turno. */
    public int culture(int player, Faction faction, BoardMap map) {
        Nation nation = nation(player, faction);
        return cities.stream().filter(c -> c.owner() == player).mapToInt(city -> city.culture(map, nation)).sum();
    }

    /** Si un jugador reune cultura y no ha decidido en que emplearla. */
    public boolean needsIdea(int player) {
        return cities.stream().anyMatch(city -> city.owner() == player) && culture(player).isIdle();
    }

    /** Si un jugador tiene un hueco del gobierno vacio y una carta que poner en el. */
    public boolean needsPolicy(int player) {
        return cities.stream().anyMatch(city -> city.owner() == player) && culture(player).hasRoom();
    }

    /**
     * Planea descubrir una idea y las que hagan falta para llegar a ella, o devuelve este mismo estado si no cambia nada.
     *
     * @param append dejarla para despues de lo ya planeado
     */
    public GameState ponder(Idea idea, boolean append, int player) {
        return withCulture(player, culture(player).planning(idea, append));
    }

    /** Cambia de gobierno, o devuelve este mismo estado si no es legal. */
    public GameState adopt(Government government, int player) {
        return withCulture(player, culture(player).adopting(government));
    }

    /** Pone o quita una carta, o devuelve este mismo estado si no es legal. */
    public GameState decree(Policy policy, boolean enact, int player) {
        return withCulture(player, enact ? culture(player).enacting(policy) : culture(player).repealing(policy));
    }

    private GameState withCulture(int player, Culture after) {
        if (player < 0 || after == culture(player)) {
            return this;
        }
        List<Culture> all = new ArrayList<>();
        for (int i = 0; i < Math.max(cultures.size(), player + 1); i++) {
            all.add(i == player ? after : culture(i));
        }
        return withCultures(all);
    }

    private GameState withCultures(List<Culture> newCultures) {
        return new GameState(turn, units, cities, nextUnit, research, newCultures, emeralds, camps, roads, caravans, diplomacy, fog);
    }

    // --- Maravillas ---

    /** Quien tiene una maravilla, o -1 si nadie la ha terminado. Lo sabe todo el mundo. */
    public int wonderOwner(Project wonder) {
        return fog.wonders().getOrDefault(wonder, cities.stream().filter(city -> city.industry().has(wonder)).mapToInt(City::owner).findFirst().orElse(-1));
    }

    private GameState courted(GameSetup setup, BoardMap map) {
        return with(CityStates.courted(this, setup, map));
    }

    /** Las ciudades-estado que ayudan a un jugador. */
    private Patronage patronage(int player) {
        List<CityState.Trade> friends = new ArrayList<>();
        List<CityState.Trade> wards = new ArrayList<>();
        for (Court court : diplomacy.courts()) {
            if (court.isFriend(player)) {
                friends.add(CityState.of(court.owner()).trade);
            }
            if (court.patron() == player) {
                wards.add(CityState.of(court.owner()).trade);
            }
        }
        return new Patronage(friends, wards);
    }

    /** Este estado con las maravillas a nombre de quien gobierna ahora sus ciudades, y cada pueblo con las ciudades-estado que lo ayudan. */
    GameState curated() {
        Map<Integer, Map<Project, Integer>> holdings = new HashMap<>();
        for (City city : cities) {
            city.industry().built().forEach((project, tile) -> {
                if (project.isWonder()) {
                    holdings.computeIfAbsent(city.owner(), owner -> new EnumMap<>(Project.class)).put(project, tile);
                }
            });
        }
        GameState next = this;
        for (int player = 0; player < Math.max(Math.max(cultures.size(), diplomacy.courts().stream().mapToInt(court -> court.suits().size()).max().orElse(0)), 1 + holdings.keySet().stream().mapToInt(Integer::intValue).max().orElse(-1)); player++) {
            next = next.withCulture(player, culture(player).holding(holdings.getOrDefault(player, Map.of())).helped(patronage(player)));
        }
        return next;
    }

    /** Alguien termina una maravilla: los demas dejan la suya a medias y recuperan en esmeraldas parte de lo hecho. */
    private GameState forestalled(Project wonder) {
        GameState next = this;
        for (City city : cities) {
            int progress = city.industry().progress(wonder);
            if (city.industry().isQueued(wonder) || progress > 0) {
                next = next.withCity(city.with(city.industry().without(wonder)))
                        .withEmeralds(city.owner(), next.emeraldsOf(city.owner()) + progress / SALVAGE);
            }
        }
        return next;
    }

    /** Las tecnologias a las que da chispa la gran biblioteca: de las que ya se podrian investigar, las mas caras. */
    private GameState enlightened(int player, World world) {
        Research research = research(player);
        GameState next = this;
        for (Technology technology : Technology.of(world).stream()
                .filter(technology -> !research.has(technology) && !research.isSparked(technology) && technology.requires().stream().allMatch(research::has))
                .sorted(Comparator.comparingInt(technology -> -technology.cost())).limit(LIBRARY_SPARKS).toList()) {
            next = next.sparked(technology, player);
        }
        return next;
    }

    // --- Rutas comerciales ---

    /** Quien gobierna la ciudad de una casilla, o {@link Barbarians#OWNER} si no hay ninguna. */
    private int ownerOf(int tile) {
        City city = cityAt(tile);
        return city == null ? Barbarians.OWNER : city.owner();
    }

    /** La ruta que recorre una unidad, o {@code null}. */
    public Caravan caravan(int unitId) {
        return caravans.stream().filter(caravan -> caravan.merchant() == unitId).findFirst().orElse(null);
    }

    /** Si hay alguna ruta entre dos pueblos, la abriera quien la abriera. */
    boolean trades(int one, int other) {
        return caravans.stream().anyMatch(caravan -> caravan.owner() == one && ownerOf(caravan.to()) == other || caravan.owner() == other && ownerOf(caravan.to()) == one);
    }

    /** La ciudad propia desde la que podria salir un comerciante: en la que este o la que tenga al lado. {@code null} si no hay ninguna. */
    public City depot(Unit merchant, BoardMap map) {
        return merchant.type() != UnitType.MERCHANT ? null : cities.stream().filter(city -> city.owner() == merchant.owner() && map.grid().distance(city.tile(), merchant.tile()) <= 1)
                .findFirst().orElse(null);
    }

    /** Las rutas que puede abrir un comerciante, las mas cortas primero: con quien no este en guerra y sin repetir ciudad. */
    public List<Caravan> ventures(Unit merchant, BoardMap map) {
        City depot = depot(merchant, map);
        return depot == null || merchant.order() == Order.TRADE ? List.of() : ventures(merchant.id(), depot, map);
    }

    List<Caravan> ventures(int merchant, City depot, BoardMap map) {
        return cities.stream().filter(city -> city != depot && (city.owner() == depot.owner() || !atWar(city.owner(), depot.owner()))
                        && caravans.stream().noneMatch(caravan -> caravan.owner() == depot.owner() && caravan.to() == city.tile()))
                .map(city -> Caravan.way(this, depot, city, map)).filter(way -> !way.isEmpty())
                .map(way -> new Caravan(merchant, depot.owner(), way, false))
                .sorted(Comparator.comparingInt(Caravan::length).thenComparingInt(Caravan::to)).toList();
    }

    /** Si por una ruta no se ve a nadie que pueda asaltarla: ni tropas ni campamentos cerca, ni tierras de un enemigo por medio. */
    boolean isQuiet(Caravan venture, BoardMap map) {
        int player = venture.owner();
        List<Integer> dangers = Stream.concat(camps.stream().map(Camp::tile),
                units.stream().filter(unit -> unit.type().isTroop() && unit.owner() != player && atWar(unit.owner(), player)).map(Unit::tile)).toList();
        return venture.path().stream().noneMatch(tile -> {
            City land = territoryOf(tile);
            return land != null && land.owner() != player && atWar(land.owner(), player)
                    || dangers.stream().anyMatch(danger -> map.grid().distance(danger, tile) <= AMBUSH);
        });
    }

    /** Pone en marcha a un comerciante por una ruta. */
    GameState trading(Caravan caravan) {
        List<Caravan> all = new ArrayList<>(caravans);
        all.add(caravan);
        return with(all, units.stream().map(unit -> unit.id() == caravan.merchant() ? unit.trading() : unit).toList());
    }

    /** Un comerciante tras andar por su ruta. Por donde pasa queda abierto el camino. */
    GameState trudged(Caravan caravan, List<Integer> walk, BoardMap map) {
        List<Road> opened = new ArrayList<>(roads);
        walk.stream().distinct().filter(tile -> map.tile(tile).isPassable() && roadAt(tile) == null && cityAt(tile) == null)
                .forEach(tile -> opened.add(new Road(tile, caravan.owner(), false)));
        GameState next = opened.size() == roads.size() ? this : withRoads(opened.stream().sorted(Comparator.comparingInt(Road::tile)).toList());
        return next.with(caravans.stream().map(other -> other == caravan ? caravan.walked(walk) : other).toList(),
                units.stream().map(unit -> unit.id() == caravan.merchant() ? unit.movedTo(walk.getLast(), 0).trading() : unit).toList());
    }

    /** Si una ruta sigue en pie: con su comerciante en ella, sus dos ciudades y sin guerra entre ellas. */
    private boolean isOpen(Caravan caravan) {
        Unit merchant = unit(caravan.merchant());
        int host = ownerOf(caravan.to());
        return merchant != null && merchant.owner() == caravan.owner() && merchant.order() == Order.TRADE && ownerOf(caravan.from()) == caravan.owner()
                && host != Barbarians.OWNER && (host == caravan.owner() || !atWar(host, caravan.owner()));
    }

    /** Este estado sin las rutas que se hayan cortado. Sus comerciantes, si siguen vivos, vuelven a casa; si no les queda, se pierden. */
    GameState bereft(BoardMap map) {
        List<Caravan> open = caravans.stream().filter(this::isOpen).toList();
        if (open.size() == caravans.size()) {
            return this;
        }
        GameState next = with(open, units);
        for (Caravan cut : caravans) {
            Unit merchant = open.contains(cut) ? null : unit(cut.merchant());
            if (merchant != null && merchant.owner() == cut.owner()) {
                next = next.homebound(merchant, cut, map);
            }
        }
        return next;
    }

    private GameState homebound(Unit merchant, Caravan cut, BoardMap map) {
        GameState away = withUnits(units.stream().filter(unit -> unit != merchant).toList());
        int home = cities.stream().filter(city -> city.owner() == merchant.owner())
                .sorted(Comparator.comparingInt((City city) -> map.grid().distance(city.tile(), cut.from())).thenComparingInt(City::tile))
                .mapToInt(city -> away.exitFor(merchant.movedTo(city.tile(), 0), city, map)).filter(tile -> tile >= 0).findFirst().orElse(-1);
        return home < 0 ? away : placing(merchant.id(), home, 0);
    }

    /** Este estado con lo que se lleva quien ha asaltado a un comerciante. */
    GameState robbed(int player) {
        return withEmeralds(player, emeraldsOf(player) + Caravan.LOOT);
    }

    // --- Combate ---

    /** Si al jugador le queda alguna unidad o ciudad. */
    public boolean isAlive(int player) {
        return units.stream().anyMatch(u -> u.owner() == player) || cities.stream().anyMatch(c -> c.owner() == player);
    }

    /**
     * Que pasaria si la unidad atacase una casilla, o {@code null} si no puede. Si el objetivo no esta a su
     * alcance pero puede acercarse y aun le queda movimiento, se acerca. Hay que ver el objetivo.
     */
    public Strike strike(Unit unit, int target, GameSetup setup, BoardMap map) {
        if (unit.type().isTransport()) {
            return raid(unit, target, setup, map);
        }
        City city = cityAt(target);
        Unit victim = unitAt(target);
        int rival = city != null ? city.owner() : victim != null ? victim.owner() : unit.owner();
        boolean peace = !atWar(rival, unit.owner());
        // En paz solo se puede echar a un clerigo que predique en tierra propia.
        if (rival == unit.owner() || peace && !(city == null && victim.type() == UnitType.CLERIC && isHome(unit.owner(), target))
                || unit.type().isCivilian() || unit.movesLeft() <= 0 || unit.struck() || !fog.isVisible(target)) {
            return null;
        }
        // A un civil solo lo captura quien puede llegar hasta el: desde el mar o el aire, se le dispara.
        boolean civilian = city == null && victim.type().isCivilian() && !unit.type().flies && !(unit.type().trait == UnitType.Trait.EXPLOSIVE) && canEnter(unit, target, map);
        boolean ranged = unit.type().isRanged() && !civilian;
        boolean walled = city != null && city.walls() > 0;
        boolean seizes = unit.type().canSeize() && unit.owner() != Barbarians.OWNER;
        boolean explosive = unit.type().trait == UnitType.Trait.EXPLOSIVE;
        if (explosive && units.stream().anyMatch(cat -> cat.type() == UnitType.CAT && cat.owner() != unit.owner()
                && map.grid().distance(cat.tile(), target) <= 1)) {
            return null; // les tiene panico
        }
        if (!seizes && city != null && !walled && city.health() == 0) {
            return null; // ya no quedan defensas que derribar: hay que entrar
        }
        // A un clerigo nadie le levanta la mano, salvo los monstruos: solo se le aparta.
        boolean pilgrim = city == null && victim.type() == UnitType.CLERIC && unit.owner() != Barbarians.OWNER;
        int from = approach(unit, target, ranged && !pilgrim ? unit.type().range : 1, map, setup.faction(unit.owner()));
        if (from < 0) {
            return null;
        }
        if (pilgrim) {
            int away = shove(from, victim, map);
            return away >= 0 ? new Strike(unit.id(), from, target, 0, 0, false, false, false, false, away)
                    : civilian && !peace ? new Strike(unit.id(), from, target, 0, 0, false, false, true, false, -1) : null;
        }
        if (civilian) {
            return new Strike(unit.id(), from, target, 0, 0, false, false, true, false, -1);
        }
        Culture culture = culture(unit.owner());
        int attack = strength(unit, from, setup, map) + siege(unit, target, map) + momentum(unit, from, city == null ? victim : null, map) + culture.zeal(rival) + comradeship(unit.owner(), rival);
        int defense = city != null ? city.strength(victim, nation(rival, setup.faction(rival))) : defense(victim, unit.owner(), setup, map);
        int health = walled ? city.walls() : city != null ? city.health() : victim.health();
        double weight = walled ? unit.type().siege * culture.wallDamage() : city == null && victim.type().trait == UnitType.Trait.ARMOR ? ARMOR : 1;
        int dealt = Math.min(health, Math.max(1, (int) Math.round(Strike.damage(attack, defense) * weight)));
        boolean falls = dealt >= health && !walled; // tras la muralla quedan las defensas de la ciudad
        int taken = ranged ? 0 : Math.min(unit.health(), Strike.damage(defense, attack));
        if (falls && taken >= unit.health()) {
            taken = unit.health() - 1; // quien gana el combate sale vivo de el
        }
        if (explosive) {
            taken = unit.health();
        }
        boolean captured = falls && city != null && seizes;
        // Los colmillos siguen su camino hasta quien este detras.
        int beyond = unit.type().trait == UnitType.Trait.FANGS && city == null ? onward(from, target, map) : -1;
        Unit second = beyond < 0 || cityAt(beyond) != null || !fog.isVisible(beyond) ? null : unitAt(beyond);
        int splash = second == null || !atWar(second.owner(), unit.owner()) || second.type().isCivilian() ? 0
                : Math.min(second.health(), Strike.damage(attack, defense(second, unit.owner(), setup, map)));
        return intercepted(new Strike(unit.id(), from, target, dealt, taken, falls, taken >= unit.health(), captured,
                falls && !ranged && !explosive && (city == null || seizes) && canEnter(unit, target, map),
                unit.type().trait == UnitType.Trait.RAM && city == null && !falls && taken < unit.health() ? shove(from, victim, map) : -1,
                splash > 0 ? beyond : -1, splash), setup, map);
    }

    /**
     * Lo que pasaria si quien va en una barca asaltase la costa: lucha con menos fuerza y sin sus artes, pero si gana salta a
     * tierra. Quien dispara necesita suelo firme, asi que a bordo solo sirve para apresar civiles. El ataque lo hace la barca,
     * que se acerca; los golpes se los lleva el pasajero.
     */
    private Strike raid(Unit boat, int target, GameSetup setup, BoardMap map) {
        Unit raider = boat.cargo();
        City city = cityAt(target);
        Unit victim = unitAt(target);
        int rival = city != null ? city.owner() : victim != null ? victim.owner() : boat.owner();
        if (raider == null || !raider.type().isTroop() || raider.movesLeft() <= 0 || boat.movesLeft() <= 0 || raider.type().trait == UnitType.Trait.EXPLOSIVE
                || rival == boat.owner() || !atWar(rival, boat.owner()) || !fog.isVisible(target) || !canEnter(raider, target, map)) {
            return null;
        }
        boolean civilian = city == null && victim.type().isCivilian();
        boolean walled = city != null && city.walls() > 0;
        boolean seizes = raider.type().canSeize();
        if (!civilian && raider.type().isRanged() || !seizes && city != null && !walled && city.health() == 0) {
            return null;
        }
        int from = approach(boat, target, 1, map, setup.faction(boat.owner()));
        if (from < 0) {
            return null;
        }
        if (civilian) {
            return new Strike(boat.id(), from, target, 0, 0, false, false, true, true, -1);
        }
        Culture culture = culture(boat.owner());
        int attack = Math.max(1, strength(raider, from, setup, map) + siege(raider, target, map) + culture.zeal(rival) + comradeship(boat.owner(), rival) - SURF);
        int defense = city != null ? city.strength(victim, nation(rival, setup.faction(rival))) : defense(victim, boat.owner(), setup, map);
        int health = walled ? city.walls() : city != null ? city.health() : victim.health();
        double weight = walled ? raider.type().siege * culture.wallDamage() : city == null && victim.type().trait == UnitType.Trait.ARMOR ? ARMOR : 1;
        int dealt = Math.min(health, Math.max(1, (int) Math.round(Strike.damage(attack, defense) * weight)));
        boolean falls = dealt >= health && !walled;
        int taken = Math.min(raider.health() - (falls ? 1 : 0), Strike.damage(defense, attack));
        return new Strike(boat.id(), from, target, dealt, taken, falls, taken >= raider.health(), falls && city != null && seizes,
                falls && (city == null || seizes), -1);
    }

    /** Este estado tras un asalto desde una barca. Si apresa a un civil, le cede su sitio a bordo. */
    private List<Unit> raided(Unit boat, Strike strike) {
        Unit victim = unitAt(strike.target());
        boolean city = cityAt(strike.target()) != null;
        Unit raider = strike.attackerFalls() ? null : boat.cargo().hurt(strike.taken()).movedTo(strike.advances() ? strike.target() : strike.from(), 0).striking(0);
        boolean spared = !city && strike.captured() && !victim.type().isTransport() && victim.type() != UnitType.CLERIC && victim.type() != UnitType.MERCHANT;
        List<Unit> after = new ArrayList<>();
        for (Unit unit : units) {
            if (unit == boat) {
                after.add(boat.movedTo(strike.from(), 0).carrying(!strike.advances() ? raider : spared ? victim.capturedBy(boat.owner()) : null));
            } else if (unit != victim || city && !strike.captured()) {
                after.add(unit);
            } else if (!city && !strike.captured() && !strike.targetFalls()) {
                after.add(unit.hurt(strike.dealt()));
            }
        }
        if (strike.advances()) {
            after.add(raider);
        }
        return after;
    }

    /** El wither que sale al paso de quien ataca volando desde lejos, o {@code null}: el mas fuerte de los del atacado que tengan el objetivo a su alcance. */
    public Unit interceptor(Unit raider, int target, BoardMap map) {
        City city = cityAt(target);
        Unit victim = unitAt(target);
        int rival = city != null ? city.owner() : victim != null ? victim.owner() : raider.owner();
        if (rival == raider.owner() || !raider.type().flies || !raider.type().isRanged()) {
            return null;
        }
        return units.stream().filter(unit -> unit.type() == UnitType.WITHER && unit.owner() == rival
                && map.grid().distance(unit.tile(), target) <= unit.type().range)
                .max(Comparator.<Unit>comparingInt(Strike::strength).thenComparingInt(unit -> -unit.id())).orElse(null);
    }

    /** El mismo ataque, contando con lo que le hace al atacante el wither que le sale al paso. Llega a soltar lo que lleva, pero puede no volver. */
    Strike intercepted(Strike strike, GameSetup setup, BoardMap map) {
        Unit raider = unit(strike.attacker());
        Unit guard = raider == null ? null : interceptor(raider, strike.target(), map);
        if (guard == null || strike.dealt() == 0) {
            return strike;
        }
        int taken = Math.min(raider.health(), Strike.damage(strength(guard, guard.tile(), setup, map), strength(raider, strike.from(), setup, map)));
        return new Strike(strike.attacker(), strike.from(), strike.target(), strike.dealt(), taken, strike.targetFalls(), taken >= raider.health(),
                strike.captured(), strike.advances(), strike.pushedTo(), strike.behind(), strike.splash());
    }

    /**
     * Que pasaria si una ciudad disparase a la unidad que hay en una casilla, desde donde mas dano le haga, o {@code null} si no puede.
     * Hace falta saber tiro con arco. A los civiles no se les dispara, salvo que vayan en barca, ni a quien se resguarda en una ciudad.
     */
    public Strike volley(City city, int target, GameSetup setup, BoardMap map) {
        Unit victim = unitAt(target);
        if (victim == null || !atWar(victim.owner(), city.owner()) || victim.type().isCivilian() && !victim.type().isTransport() || cityAt(target) != null
                || !fog.isVisible(target) || !research(city.owner()).has(Technology.ARCHERY)) {
            return null;
        }
        int from = city.batteries().stream().filter(battery -> !city.fired().contains(battery) && map.grid().distance(battery, target) <= City.VOLLEY_RANGE)
                .max(Comparator.comparingInt(city::volley)).orElse(-1);
        if (from < 0) {
            return null;
        }
        int damage = Strike.damage(city.volley(from) + research(city.owner()).armorStrength(), defense(victim, city.owner(), setup, map));
        int dealt = Math.min(victim.health(), victim.type().trait == UnitType.Trait.ARMOR ? Math.max(1, (int) Math.round(damage * ARMOR)) : damage);
        return new Strike(-1, from, target, dealt, 0, dealt >= victim.health(), false, false, false, -1);
    }

    /** Las unidades a las que puede disparar ahora una ciudad, por su casilla. */
    public Map<Integer, Strike> volleys(City city, GameSetup setup, BoardMap map) {
        Map<Integer, Strike> all = new HashMap<>();
        for (int battery : research(city.owner()).has(Technology.ARCHERY) ? city.batteries() : List.<Integer>of()) {
            for (int tile : map.grid().within(battery, City.VOLLEY_RANGE)) {
                Strike strike = all.containsKey(tile) ? null : volley(city, tile, setup, map);
                if (strike != null) {
                    all.put(tile, strike);
                }
            }
        }
        return all;
    }

    /** Fuerza de una unidad que lucha desde una casilla. */
    public int strength(Unit unit, int tile, GameSetup setup, BoardMap map) {
        return Strike.strength(unit) + setup.faction(unit.owner()).strength(tile(tile, map)) + culture(unit.owner()).strength(unit.type())
                + culture(unit.owner()).beacon(unit.type(), tile, map.grid())
                + (unit.type().trait == UnitType.Trait.TERRITORIAL && isHome(unit.owner(), tile) ? TERRITORIAL_STRENGTH : 0);
    }

    /** Fuerza con la que se defiende una unidad en campo abierto. */
    private int defense(Unit unit, int attacker, GameSetup setup, BoardMap map) {
        Culture culture = culture(unit.owner());
        return strength(unit, unit.tile(), setup, map) + Strike.cover(tile(unit.tile(), map)) + culture.discipline() + culture.zeal(attacker) + comradeship(unit.owner(), attacker)
                - (unit.type().isAircraft() ? GROUNDED : 0);
    }

    /** Fuerza que gana una unidad por la manera en la que ataca. @param prey la unidad a la que ataca, o {@code null} si es una ciudad */
    private int momentum(Unit unit, int from, Unit prey, BoardMap map) {
        return switch (unit.type().trait) {
            case CHARGE -> Math.min(MOST_CHARGE, CHARGE_STRENGTH * map.grid().distance(unit.tile(), from));
            case FRENZY -> FRENZY_STRENGTH;
            case HUNTER -> prey == null ? 0 : Math.min(MOST_HUNT, HUNT_STRENGTH * ((Unit.MAX_HEALTH - prey.health()) / 10));
            default -> 0;
        };
    }

    /**
     * Fuerza que gana una unidad por cercar su objetivo: cuantas mas tropas de su dueno esten pegadas a el, mas. Quien
     * caza en manada vale por dos.
     */
    public int siege(Unit unit, int target, BoardMap map) {
        int companions = units.stream().filter(other -> other.owner() == unit.owner() && other.id() != unit.id()
                && !other.type().isCivilian() && map.grid().distance(other.tile(), target) == 1)
                .mapToInt(other -> other.type().trait == UnitType.Trait.PACK ? 2 : 1).sum();
        return Math.min(MOST_SIEGE, SIEGE_STRENGTH * companions * (unit.type().trait == UnitType.Trait.PACK ? 2 : 1));
    }

    private boolean isHome(int player, int tile) {
        City land = territoryOf(tile);
        return land != null && land.owner() == player;
    }

    /** La casilla que sigue a otra en linea recta. @param from de donde viene la linea */
    private static int onward(int from, int tile, BoardMap map) {
        HexGrid grid = map.grid();
        double x = grid.centerX(from);
        return IntStream.range(0, HexGrid.DIRECTIONS).map(d -> grid.neighbor(tile, d)).filter(nb -> nb >= 0).boxed()
                .max(Comparator.comparingDouble(nb -> Math.hypot(grid.nearestCopyX(grid.centerX(nb), x) - x,
                        HexGrid.centerZ(grid.row(nb)) - HexGrid.centerZ(grid.row(from))))).orElse(-1);
    }

    /** Casilla a la que va a parar una unidad a la que empujan, o -1 si algo se lo impide. */
    private int shove(int from, Unit victim, BoardMap map) {
        int straight = onward(from, victim.tile(), map);
        for (int d = 0; d < HexGrid.DIRECTIONS; d++) {
            if (map.grid().neighbor(victim.tile(), d) == straight) {
                // Quien va a pie y sin armas se aparta tambien a un lado.
                for (int turn : victim.type() == UnitType.CLERIC ? new int[]{0, 1, 5} : new int[]{0}) {
                    int beyond = map.grid().neighbor(victim.tile(), (d + turn) % HexGrid.DIRECTIONS);
                    if (beyond >= 0 && canEnter(victim, beyond, map) && !isTaken(beyond, victim.owner())) {
                        return beyond;
                    }
                }
            }
        }
        return -1;
    }

    /** Casilla desde la que atacar: la propia o, si no llega, la que deja mas movimiento de las que alcanza. */
    private int approach(Unit unit, int target, int range, BoardMap map, Faction faction) {
        if (map.grid().distance(unit.tile(), target) <= range) {
            return unit.tile();
        }
        if (unit.type().isAircraft()) {
            return -1; // ataca desde donde esta posado
        }
        int best = -1;
        int bestLeft = 0;
        for (Map.Entry<Integer, Step> entry : reachable(unit, map, faction).entrySet()) {
            int tile = entry.getKey();
            int left = entry.getValue().movesLeft();
            if (map.grid().distance(tile, target) <= range && (left > bestLeft || left == bestLeft && left > 0 && tile < best)) {
                best = tile;
                bestLeft = left;
            }
        }
        return best;
    }

    /** Ejecuta un ataque ya calculado por {@link #strike}. Atacar gasta casi siempre todo el movimiento. */
    public GameState apply(Strike strike) {
        if (strike.isVolley()) {
            City city = cities.stream().filter(c -> c.batteries().contains(strike.from())).findFirst().orElseThrow();
            return withCity(city.firing(strike.from())).withUnits(hit(units, strike.target(), strike.dealt()));
        }
        Unit attacker = unit(strike.attacker());
        City city = cityAt(strike.target());
        Unit victim = unitAt(strike.target());
        List<Unit> after = new ArrayList<>();
        boolean raid = attacker.type().isTransport();
        for (Unit unit : raid ? List.<Unit>of() : units) {
            if (unit == attacker) {
                if (!strike.attackerFalls()) {
                    int drained = unit.type().trait == UnitType.Trait.LEECH && city == null ? strike.dealt() / LEECHED : 0;
                    Unit spent = unit.hurt(strike.taken()).healed(drained).movedTo(strike.advances() ? strike.target() : strike.from(), 0);
                    after.add(unit.type().trait == UnitType.Trait.RAMPAGE && strike.targetFalls() && city == null
                            ? spent.movedTo(spent.tile(), RAMPAGE_MOVES)
                            : spent.striking(unit.type().trait == UnitType.Trait.SKIRMISH ? SKIRMISH_MOVES : 0));
                }
            } else if (unit != victim) {
                after.add(unit);
            } else if (city != null) {
                if (!strike.captured()) {
                    after.add(unit); // la guarnicion resiste mientras resista la ciudad
                }
            } else if (strike.captured() && (unit.type() == UnitType.CLERIC || unit.type() == UnitType.MERCHANT || attacker.owner() == Barbarians.OWNER)) {
                // Los clerigos no predican la fe de quien los captura: se acaban ahi. A los comerciantes se les roba. Y los monstruos no hacen prisioneros.
                if (attacker.owner() == Barbarians.OWNER && !unit.type().isTransport()) {
                    after.add(new Unit(unit.id(), UnitType.ZOMBIE, attacker.owner(), unit.tile(), 0));
                }
            } else if (strike.captured()) {
                after.add(unit.capturedBy(attacker.owner()));
            } else if (!strike.targetFalls()) {
                // Quien ataca puede no haber visto que detras habia alguien.
                boolean pushed = strike.pushedTo() >= 0 && !isTaken(strike.pushedTo(), unit.owner());
                Unit hurt = pushed ? unit.hurt(strike.dealt()).movedTo(strike.pushedTo(), unit.movesLeft()) : unit.hurt(strike.dealt());
                after.add(switch (attacker.type().trait) {
                    case VENOM -> hurt.poisoned();
                    case LEVITATION -> hurt.lifted();
                    default -> hurt;
                });
            }
        }
        GameState next = withUnits(raid ? raided(attacker, strike) : strike.behind() < 0 ? after : hit(after, strike.behind(), strike.splash()));
        if (city == null) {
            return next;
        }
        if (strike.captured()) {
            return next.withCity(city.capturedBy(attacker.owner()));
        }
        City struck = city.walls() > 0 ? city.battered(strike.dealt()) : city.hurt(strike.dealt());
        return next.withCity(attacker.type() == UnitType.ELDER_GUARDIAN ? struck.cursed() : struck);
    }

    /** Las unidades despues de que la que hay en una casilla pierda vida, o caiga. */
    private static List<Unit> hit(List<Unit> units, int tile, int damage) {
        return units.stream().filter(unit -> unit.tile() != tile || unit.health() > damage)
                .map(unit -> unit.tile() == tile ? unit.hurt(damage) : unit).toList();
    }

    // --- Uniones ---

    /** Con que unidades vecinas puede unirse una, aunque aun no sepa como. */
    public List<Fusion> fusions(Unit unit, BoardMap map) {
        List<Fusion> all = new ArrayList<>();
        for (Unit other : unit.movesLeft() <= 0 || unit.struck() ? List.<Unit>of() : units) {
            Fusion fusion = map.grid().distance(unit.tile(), other.tile()) != 1 ? null : Fusion.of(unit, other, research(unit.owner()));
            if (fusion != null && canEnter(unit, other.tile(), map) && canEnter(fusion.result(), other.tile(), map)) {
                all.add(fusion);
            }
        }
        return all;
    }

    /** Une una unidad a otra para siempre, o devuelve este mismo estado si no es legal. */
    public GameState merge(int unitId, int partnerId, int player, BoardMap map) {
        Unit unit = unit(unitId);
        Fusion fusion = unit == null || unit.owner() != player ? null : fusions(unit, map).stream()
                .filter(option -> option.partner().id() == partnerId && option.missing() == null).findFirst().orElse(null);
        return fusion == null ? this
                : withUnits(units.stream().filter(u -> u.id() != partnerId).map(u -> u == unit ? fusion.result() : u).toList());
    }

    // --- Mejoras y recursos ---

    /**
     * Lo que puede hacer una unidad con la casilla que pisa: los constructores, mejorarla o repararla; las tropas de
     * tierra y los barcos de guerra, saquear la mejora de un rival; los clerigos, predicar. En el mar los constructores trabajan desde su
     * barca, y la orden se le da a ella. {@code null} si no hay nada que plantearse.
     */
    public Task task(Unit unit, BoardMap map, Faction faction) {
        if (unit.type() == UnitType.CLERIC) {
            City audience = audience(unit, map);
            return new Task(Task.Action.PREACH, null, audience == null ? Task.Problem.NO_CITY
                    : audience.faith().of(unit.owner()) == audience.population() ? Task.Problem.CONVERTED
                    : unit.movesLeft() <= 0 ? Task.Problem.NO_MOVES : null);
        }
        City land = territoryOf(unit.tile());
        Improvement there = land == null ? null : land.improvementAt(unit.tile());
        Unit builder = unit.type().isTransport() ? unit.cargo() : unit;
        Improvement.Kind kind = Improvement.fitting(map.tile(unit.tile()), faction);
        if (unit.type().isTransport() && (kind != Improvement.Kind.PLATFORM || builder == null || builder.type() != UnitType.BUILDER)) {
            return null;
        }
        Task.Problem tired = unit.movesLeft() <= 0 || builder.movesLeft() <= 0 ? Task.Problem.NO_MOVES : null;
        if (builder.type() != UnitType.BUILDER) {
            boolean loot = there != null && !there.pillaged() && atWar(land.owner(), unit.owner());
            return loot && !unit.type().isCivilian() && !unit.type().flies
                    ? new Task(Task.Action.PILLAGE, there.kind(), tired) : null;
        }
        if (land == null || land.owner() != unit.owner()) {
            return new Task(Task.Action.BUILD, kind, Task.Problem.NOT_OUR_LAND);
        }
        if (there != null) {
            return there.pillaged() ? new Task(Task.Action.REPAIR, there.kind(), tired)
                    : new Task(Task.Action.BUILD, there.kind(), Task.Problem.ALREADY_THERE);
        }
        return new Task(Task.Action.BUILD, kind, !isImprovable(unit.tile(), land, map, faction) ? Task.Problem.UNSUITABLE
                : !research(unit.owner()).allows(kind) ? Task.Problem.MISSING_TECHNOLOGY : tired);
    }

    /** La ciudad en la que predicaria un clerigo: de la suya y las que tiene pegadas, la que mas le queda por convertir. */
    public City audience(Unit cleric, BoardMap map) {
        int brethren = diplomacy.ally(cleric.owner(), Bond.Kind.FAITH);
        return cities.stream().filter(city -> city.owner() != brethren || brethren < 0).filter(city -> map.grid().distance(city.tile(), cleric.tile()) <= Faith.EARSHOT)
                .max(Comparator.comparingInt(city -> city.population() - city.faith().of(cleric.owner()))).orElse(null);
    }

    /** Si a una ciudad le cuesta mas escuchar los sermones de un jugador: los suyos no le han abierto las fronteras, o tienen una alianza de fe. */
    boolean isGuarded(City city, int player) {
        Relation relation = diplomacy.between(city.owner(), player);
        return diplomacy.hasTalks() && city.owner() != player && !diplomacy.isFriend(player, city.owner()) && (relation == null || !relation.isOpen(city.owner()) || diplomacy.ally(city.owner(), Bond.Kind.FAITH) >= 0);
    }

    /** El turno de un clerigo que predica. Con el ultimo sermon se retira. */
    private GameState preaching(Unit cleric, BoardMap map) {
        List<Unit> next = new ArrayList<>(units);
        next.remove(cleric);
        if (cleric.charges() > 1) {
            next.add(cleric.worked(cleric.charges() - 1));
        }
        City audience = audience(cleric, map);
        City sermon = audience.preached(cleric.owner(), isGuarded(audience, cleric.owner()));
        boolean won = sermon.religion() == cleric.owner() && audience.religion() != cleric.owner();
        return withCity(sermon).withUnits(next).with(won ? diplomacy.wronging(cleric.owner(), audience.owner(), CITY_CONVERTED) : diplomacy);
    }

    /** La fe de mas de la mitad de las ciudades de un jugador, o -1 si no hay ninguna. */
    int religionOf(int player) {
        List<City> own = cities.stream().filter(city -> city.owner() == player).toList();
        for (City city : own) {
            int religion = city.religion();
            if (religion >= 0 && 2 * own.stream().filter(c -> c.religion() == religion).count() > own.size()) {
                return religion;
            }
        }
        return -1;
    }

    /** La fe que se predica desde una ciudad: la que sigue o, en la de unos clerigos protegidos, la de quien los protege. */
    private int creed(City city) {
        CityState free = CityState.of(city.owner());
        int patron = free == null || free.trade != CityState.Trade.PRIESTS ? -1 : diplomacy.court(city.owner()).patron();
        return patron >= 0 && religionOf(patron) == patron ? patron : city.religion();
    }

    /** Un habitante de cada ciudad se pasa a la fe que mas influye en ella. */
    private GameState spreadingFaith(BoardMap map) {
        List<City> after = new ArrayList<>();
        for (City city : cities) {
            int strongest = Faith.strongestAround(city, cities, this::creed, map.grid());
            after.add(strongest < 0 ? city : city.with(city.faith().converting(strongest, 1, city.population())));
        }
        return new GameState(turn, units, after, nextUnit, research, cultures, emeralds, camps, roads, caravans, diplomacy, fog);
    }

    private static boolean isImprovable(int tile, City land, BoardMap map, Faction faction) {
        return tile != land.tile() && !land.industry().isZone(tile) && Improvement.fitting(map.tile(tile), faction) != null;
    }

    /** Casillas de un jugador, de tierra y de agua, en las que un constructor tiene algo que hacer. */
    public List<Integer> worksites(int player, BoardMap map, Faction faction) {
        List<Integer> sites = new ArrayList<>();
        for (City city : cities) {
            for (int tile : city.owner() == player ? city.territory() : List.<Integer>of()) {
                Improvement there = city.improvementAt(tile);
                if (there == null ? isImprovable(tile, city, map, faction)
                        && research(player).allows(Improvement.fitting(map.tile(tile), faction)) : there.pillaged()) {
                    sites.add(tile);
                }
            }
        }
        return sites;
    }

    /** Hace lo que diga {@link #task}, que ocupa todo el turno, o devuelve este mismo estado si no es legal. */
    public GameState work(int unitId, int player, GameSetup setup, BoardMap map) {
        Unit unit = unit(unitId);
        if (unit == null || unit.owner() != player) {
            return this;
        }
        Task task = task(unit, map, setup.faction(player));
        if (task == null || task.problem() != null) {
            return this;
        }
        if (task.action() == Task.Action.PREACH) {
            return preaching(unit, map);
        }
        List<Unit> next = new ArrayList<>(units);
        next.remove(unit);
        if (task.action() == Task.Action.PILLAGE) {
            next.add(unit.fed(PILLAGE_HEALING));
        } else {
            boolean aboard = unit.type().isTransport();
            Unit builder = aboard ? unit.cargo() : unit;
            // Reparar no gasta al constructor.
            int charges = builder.charges() - (task.action() == Task.Action.BUILD ? 1 : 0);
            boolean spent = task.action() == Task.Action.BUILD && charges <= 0;
            Unit after = spent ? null : builder.worked(charges);
            if (aboard) {
                next.add(unit.worked(unit.charges()).carrying(after));
            } else if (after != null) {
                next.add(after);
            }
        }
        GameState after = withCity(territoryOf(unit.tile())
                .with(new Improvement(unit.tile(), task.kind(), task.action() == Task.Action.PILLAGE))).withUnits(next);
        int loot = task.action() == Task.Action.PILLAGE ? Math.max(setup.faction(player).spoils(),
                unit.type().trait == UnitType.Trait.THIEF ? STOLEN : 0) : 0;
        if (task.action() == Task.Action.PILLAGE) {
            after = after.with(diplomacy.wronging(player, territoryOf(unit.tile()).owner(), PILLAGED));
        }
        return loot > 0 ? after.enriched(player, unit.tile(), loot, map) : after;
    }

    /** Este estado sin los campamentos que ha pisado la tropa de algun jugador, que se queda con lo que hubiera dentro. */
    GameState razed(BoardMap map) {
        GameState next = this;
        for (Camp camp : camps) {
            Unit unit = unitAt(camp.tile());
            if (unit != null && unit.owner() != Barbarians.OWNER && !unit.type().isCivilian() && !unit.type().flies) {
                next = next.with(next.camps.stream().filter(other -> other != camp).toList(), units, nextUnit)
                        .enriched(unit.owner(), camp.tile(), Barbarians.BOUNTY, map).with(next.diplomacy.clearing(unit.owner(), turn));
            }
        }
        return next;
    }

    /** Este estado con lo que se lleva un jugador por haber tomado una ciudad, si vive de eso. */
    GameState sacked(int player, int tile, GameSetup setup, BoardMap map) {
        int loot = setup.faction(player).sack();
        int plunder = culture(player).plunder();
        GameState next = loot > 0 ? enriched(player, tile, loot, map) : this;
        return plunder > 0 ? next.withEmeralds(player, emeraldsOf(player) + plunder) : next;
    }

    /** Este estado con un botin para la ciudad de un jugador mas cercana a una casilla: adelanta lo que este produciendo. */
    private GameState enriched(int player, int tile, int points, BoardMap map) {
        City nearest = cities.stream().filter(city -> city.owner() == player && !city.industry().queue().isEmpty())
                .min(Comparator.comparingInt(city -> map.grid().distance(city.tile(), tile))).orElse(null);
        if (nearest == null) {
            return this;
        }
        List<Industry.Job> queue = new ArrayList<>(nearest.industry().queue());
        queue.set(0, queue.getFirst().advanced(points));
        return withCity(nearest.with(nearest.industry().with(queue)));
    }

    /** Con cuantos yacimientos de un recurso cuenta un jugador: los que explota, los de las ciudades-estado que protege y los que le ceden, sin los que cede el. */
    public int sources(int player, Resource resource, BoardMap map) {
        Article article = Article.resource(resource);
        return Math.max(0, mines(player, resource, map) + (resource.strategic ? diplomacy.wards(player).stream().mapToInt(ward -> mines(ward, resource, map)).sum() : 0) + (int) diplomacy.pacts(player, true).filter(article::equals).count()
                - (int) diplomacy.pacts(player, false).filter(article::equals).count());
    }

    /** Cuantos yacimientos de un recurso explota un jugador. */
    int mines(int player, Resource resource, BoardMap map) {
        int count = 0;
        for (City city : cities) {
            for (int tile : city.owner() == player ? city.territory() : List.<Integer>of()) {
                count += map.tile(tile).resource() == resource && city.exploits(tile) ? 1 : 0;
            }
        }
        return count;
    }

    /** Si son suministros y no hay a quien mandarselos. */
    private boolean isPointless(Project project, int player) {
        return project == Project.SUPPLIES && launchpad(player) == null;
    }

    private boolean lacksResource(Project project, int player, BoardMap map) {
        return project.resource != Resource.NONE && sources(player, project.resource, map) == 0;
    }

    // --- Produccion ---

    /** Que impide a una ciudad encargar un proyecto, o {@code null} si puede. */
    public ProjectProblem problem(City city, Project project, BoardMap map) {
        if (!research(city.owner()).allows(project)) {
            return ProjectProblem.MISSING_TECHNOLOGY;
        }
        if (!culture(city.owner()).allows(project)) {
            return ProjectProblem.MISSING_IDEA;
        }
        ProjectProblem problem = city.problem(project);
        if (project.isWonder() && !city.industry().has(project)) {
            if (wonderOwner(project) >= 0) {
                return ProjectProblem.TAKEN;
            }
            if (cities.stream().anyMatch(other -> other.owner() == city.owner() && other.tile() != city.tile() && other.industry().isQueued(project))) {
                return ProjectProblem.ELSEWHERE;
            }
        }
        if (isEnough(project, city.owner())) {
            return ProjectProblem.ENOUGH;
        }
        if (isPointless(project, city.owner())) {
            return ProjectProblem.NOT_TRAVELLING;
        }
        if (project.isMarine()) {
            return problem == null && city.zoneSites(project, map).isEmpty() ? ProjectProblem.NO_COAST : problem;
        }
        if (project.kind == Project.Kind.ZONE && problem == null && city.zoneSites(project, map).isEmpty()) {
            return ProjectProblem.NO_SITE;
        }
        if (project.isNaval() && !hasWater(city, project.isSeagoing(), map)) {
            return ProjectProblem.NO_WATER;
        }
        boolean lacking = lacksResource(project, city.owner(), map);
        return (problem == null || problem == ProjectProblem.QUEUE_FULL) && lacking ? ProjectProblem.MISSING_RESOURCE : problem;
    }

    /** Si un jugador ya tiene, entre las hechas y las encargadas, todas las unidades que puede de un tipo limitado. */
    private boolean isEnough(Project project, int player) {
        if (project == Project.MERCHANT) {
            return merchants(player) >= markets(player);
        }
        UnitType type = project.isPeculiar() ? null : project.unit(null);
        if (type == null || type.limit() == Integer.MAX_VALUE) {
            return false;
        }
        long made = units.stream().filter(unit -> unit.owner() == player && unit.type() == type).count();
        long ordered = cities.stream().filter(city -> city.owner() == player).flatMap(city -> city.industry().queue().stream())
                .filter(job -> job.project() == project).count();
        return made + ordered >= type.limit();
    }

    /** Comerciantes que tiene un jugador, con los que haya encargado. */
    public int merchants(int player) {
        return (int) (units.stream().filter(unit -> unit.owner() == player && (unit.type() == UnitType.MERCHANT || unit.cargo() != null && unit.cargo().type() == UnitType.MERCHANT)).count()
                + cities.stream().filter(city -> city.owner() == player).flatMap(city -> city.industry().queue().stream()).filter(job -> job.project() == Project.MERCHANT).count());
    }

    /** Ciudades con mercado que tiene un jugador. Cada una le permite un comerciante. */
    public int markets(int player) {
        return (int) cities.stream().filter(city -> city.owner() == player && city.industry().has(Project.MARKET)).count();
    }

    /** Si una ciudad tiene agua navegable al lado, o un puerto o un astillero en su costa. @param salt que no sea un lago */
    static boolean hasWater(City city, boolean salt, BoardMap map) {
        if (city.industry().has(Project.HARBOR) || city.industry().has(Project.SHIPYARD)) {
            return true;
        }
        for (int d = 0; d < HexGrid.DIRECTIONS; d++) {
            int nb = map.grid().neighbor(city.tile(), d);
            if (nb >= 0 && map.tile(nb).isNavigable() && !(salt && map.tile(nb).terrain() == Terrain.LAKE)) {
                return true;
            }
        }
        return false;
    }

    /** Ciudades de un jugador sin nada que hacer. */
    public List<City> idleCities(int player) {
        return cities.stream().filter(c -> c.owner() == player && c.industry().queue().isEmpty()).toList();
    }

    /**
     * Pone un proyecto al final de la cola, o devuelve este mismo estado si no es legal.
     *
     * @param site casilla para una zona; en los demas proyectos se ignora
     */
    public GameState enqueue(int cityTile, Project project, int site, int player, BoardMap map) {
        City city = cityAt(cityTile);
        if (city == null || city.owner() != player || problem(city, project, map) != null) {
            return this;
        }
        boolean zone = project.kind == Project.Kind.ZONE;
        if (zone && !city.zoneSites(project, map).contains(site)) {
            return this;
        }
        return withCity(city.with(city.industry().add(project, zone ? site : -1)));
    }

    /** Retira un trabajo. Lo avanzado se recupera si se vuelve a encargar. */
    public GameState cancelJob(int cityTile, int index, int player) {
        City city = cityAt(cityTile);
        if (city == null || city.owner() != player || index < 0 || index >= city.industry().queue().size()) {
            return this;
        }
        return withCity(city.with(city.industry().remove(index)));
    }

    public GameState promoteJob(int cityTile, int index, int player) {
        City city = cityAt(cityTile);
        if (city == null || city.owner() != player || index < 1 || index >= city.industry().queue().size()) {
            return this;
        }
        return withCity(city.with(city.industry().promote(index)));
    }

    // --- Esmeraldas ---

    /**
     * Las cuentas de un jugador cada turno.
     *
     * @param cities lo que dan sus ciudades
     * @param troops tropas que mantiene
     * @param free   las que no cobran
     * @param wages  lo que se llevan las demas: 1 cada una, y nunca mas de la mitad de lo que entra
     * @param bonds  lo que le da una alianza de comercio
     * @param pacts  lo que recibe de otros pueblos por lo pactado, menos lo que les da
     */
    public record Budget(int cities, int troops, int free, int wages, int bonds, int pacts, int trade) {
        public int income() {
            return cities - wages + bonds + pacts + trade;
        }
    }

    /** Esmeraldas que ha reunido un jugador. */
    public int emeraldsOf(int player) {
        return player >= 0 && player < emeralds.size() ? emeralds.get(player) : 0;
    }

    public Budget budget(int player, Faction faction, BoardMap map) {
        List<City> own = cities.stream().filter(city -> city.owner() == player).toList();
        Nation nation = nation(player, faction);
        int income = own.stream().mapToInt(city -> city.emeralds(map, nation)).sum();
        int troops = (int) units.stream().filter(unit -> unit.owner() == player && unit.type().isTroop()).count();
        int free = FREE_TROOPS * own.size() + culture(player).freeTroops(own.size());
        return new Budget(income, troops, free, Math.clamp(troops - free, 0, income / 2),
                own.isEmpty() || diplomacy.ally(player, Bond.Kind.TRADE) < 0 ? 0 : Bond.TRADE_BONUS, tributes(player, true) - tributes(player, false), trade(player));
    }

    /** Esmeraldas que le dejan cada turno las rutas que tiene con otros pueblos, las abriera quien las abriera. */
    private int trade(int player) {
        return caravans.stream().filter(caravan -> ownerOf(caravan.to()) != caravan.owner())
                .mapToInt(caravan -> caravan.owner() == player ? Caravan.PROFIT + (diplomacy.isFriend(player, ownerOf(caravan.to())) ? Caravan.FRIENDLY_PROFIT : 0) : ownerOf(caravan.to()) == player ? Caravan.TOLL : 0).sum();
    }

    private int tributes(int player, boolean incoming) {
        return diplomacy.pacts(player, incoming).filter(article -> article.kind() == Article.Kind.TRIBUTE).mapToInt(Article::value).sum();
    }

    GameState withEmeralds(int player, int amount) {
        List<Integer> hoards = new ArrayList<>(emeralds);
        while (hoards.size() <= player) {
            hoards.add(0);
        }
        hoards.set(player, amount);
        return new GameState(turn, units, cities, nextUnit, research, cultures, hoards, camps, roads, caravans, diplomacy, fog);
    }

    /** Este estado con lo que cada jugador ha ganado este turno. */
    private GameState collected(GameSetup setup, BoardMap map) {
        GameState next = this;
        for (int player = 0; player < setup.players().size(); player++) {
            Budget budget = budget(player, setup.faction(player), map);
            next = next.withEmeralds(player, emeraldsOf(player) + budget.income() - budget.pacts());
        }
        return next;
    }

    /** Lo que cuesta terminar ya lo que esta haciendo una ciudad, o -1 si no hay nada que se pueda comprar. */
    public int price(City city, Faction faction) {
        if (city.industry().queue().isEmpty()) {
            return -1;
        }
        Industry.Job job = city.industry().queue().getFirst();
        Culture culture = culture(city.owner());
        int left = city.industry().remaining(job, culture);
        return !job.project().isForSale() || left == 0 ? -1 : culture.haggle(faction.haggle(research(city.owner()).jobPrice() * left));
    }

    /** Paga lo que esta haciendo una ciudad, que estara al pasar turno, o devuelve este mismo estado si no es legal. */
    public GameState buy(int cityTile, int player, GameSetup setup) {
        City city = cityAt(cityTile);
        int price = city == null || city.owner() != player ? -1 : price(city, setup.faction(player));
        if (price < 0 || price > emeraldsOf(player)) {
            return this;
        }
        return withCity(city.with(city.industry().advanced(Integer.MAX_VALUE, culture(player)))).withEmeralds(player, emeraldsOf(player) - price);
    }

    /** Casillas sin dueno pegadas a una ciudad, a las que puede llegar. */
    public List<Integer> frontier(City city, BoardMap map) {
        return city.territory().stream().flatMap(owned -> IntStream.range(0, HexGrid.DIRECTIONS).mapToObj(d -> map.grid().neighbor(owned, d)))
                .filter(tile -> canClaim(tile, map) && map.grid().distance(city.tile(), tile) <= CITY_REACH).distinct().sorted().toList();
    }

    /** Lo que cuesta una casilla: mas cuanto mas lejos y cuantas mas tenga ya la ciudad. */
    public int landPrice(City city, int tile, Faction faction, BoardMap map) {
        return culture(city.owner()).haggle(faction.haggle(LAND_PRICE * Math.max(1, map.grid().distance(city.tile(), tile) - 1)
                + SPRAWL_PRICE * Math.max(0, city.territory().size() - 1 - HexGrid.DIRECTIONS)));
    }

    /** Compra una casilla para una ciudad, o devuelve este mismo estado si no es legal. */
    public GameState buyLand(int cityTile, int tile, int player, GameSetup setup, BoardMap map) {
        City city = cityAt(cityTile);
        if (city == null || city.owner() != player || !frontier(city, map).contains(tile)) {
            return this;
        }
        int price = landPrice(city, tile, setup.faction(player), map);
        return price > emeraldsOf(player) ? this
                : withCity(city.with(tile, city.expansion())).withEmeralds(player, emeraldsOf(player) - price);
    }

    /** Un turno de trabajo en el primer puesto de la cola. Lo que se queda sin su recurso, o ya no sirve, se aparta con lo avanzado. */
    private GameState produce(City city, Faction faction, BoardMap map) {
        Project first = city.industry().queue().isEmpty() ? null : city.industry().queue().getFirst().project();
        if (first != null && (lacksResource(first, city.owner(), map) || isPointless(first, city.owner()))) {
            City shelved = city.with(city.industry().remove(0));
            return withCity(shelved).produce(shelved, faction, map);
        }
        if (first == null) {
            return this;
        }
        Culture culture = culture(city.owner());
        int points = city.production(map, nation(city.owner(), faction));
        Industry.Job job = city.industry().queue().getFirst();
        int leftover = points - city.industry().remaining(job, culture);
        GameState waiting = withCity(city.with(city.industry().advanced(points, culture)));
        if (leftover < 0) {
            return waiting;
        }
        Industry rest = city.industry().finishFirst(leftover, culture);
        Project project = job.project();
        if (project == Project.SUPPLIES) {
            GameState sent = withCity(city.with(rest));
            City gate = sent.launchpad(city.owner());
            return sent.withCity(gate.with(gate.industry().nearing()));
        }
        if (project.kind != Project.Kind.UNIT) {
            int place = project.kind == Project.Kind.ZONE ? job.tile()
                    : project.zone() == null ? city.tile() : city.industry().built().get(project.zone());
            City built = city.with(rest.build(project, place));
            if (project.isWonder()) {
                GameState finished = withCity(built).forestalled(project);
                return project == Project.GREAT_LIBRARY ? finished.enlightened(city.owner(), map.world()) : finished;
            }
            return withCity(built.industry().level(Project.WALLS) > city.industry().level(Project.WALLS) ? built.walled()
                    : project == Project.TEMPLE ? built.with(Faith.united(city.owner(), city.population())) : built);
        }
        UnitType type = project.unit(faction);
        Unit recruit = new Unit(nextUnit, type, city.owner(), city.tile(), 0, Order.NONE, Unit.MAX_HEALTH, research(city.owner()).charges(type) + culture.works(type) + city.sermons(type), null)
                .wearing(research(city.owner()).armor());
        if (project.zone() == Project.CAMP && city.industry().has(Project.ACADEMY)) {
            recruit = recruit.graduated();
        }
        int exit = exitFor(recruit, city, map);
        boolean settler = project == Project.SETTLER;
        if (exit < 0 || settler && city.population() < 2) {
            return waiting; // terminado, pero espera sitio o un habitante que se marche
        }
        City after = city.with(rest);
        if (settler && !faction.isNomadic()) {
            // Con menos bocas hace falta menos comida para crecer: que no se recupere en el acto.
            int left = city.population() - 1;
            after = after.grown(left, Math.min(city.food(), faction.foodToGrow(City.foodToGrow(left)) - 1));
        }
        List<Unit> more = new ArrayList<>(units);
        more.add(recruit.movedTo(exit, movement(recruit)));
        return withCity(after).withUnits(more);
    }

    /** Casilla libre en la que aparece una unidad nueva: la ciudad o una pegada a ella, y los barcos antes en el agua o en sus muelles; -1 si no hay. Los dragones y los withers, en su nido. */
    private int exitFor(Unit recruit, City city, BoardMap map) {
        int center = recruit.tile();
        boolean free = unitAt(center) == null;
        if (recruit.type().isAircraft()) {
            return nest(city, map).stream().filter(tile -> canEnter(recruit, tile, map) && !isTaken(tile, recruit.owner())).findFirst().orElse(free ? center : -1);
        }
        if (free && !recruit.type().sails) {
            return center;
        }
        for (int d = 0; d < HexGrid.DIRECTIONS; d++) {
            int nb = map.grid().neighbor(center, d);
            if (nb >= 0 && canEnter(recruit, nb, map) && unitAt(nb) == null && cityAt(nb) == null) {
                return nb;
            }
        }
        for (Project zone : recruit.type().sails ? List.of(Project.SHIPYARD, Project.HARBOR) : List.<Project>of()) {
            int dock = city.industry().built().getOrDefault(zone, -1);
            for (int tile : dock < 0 ? List.<Integer>of() : map.grid().within(dock, 1)) {
                if (canEnter(recruit, tile, map) && unitAt(tile) == null && cityAt(tile) == null) {
                    return tile;
                }
            }
        }
        return free ? center : -1;
    }

    /** La ciudad tras comer un turno. */
    private City fed(City city, GameSetup setup, BoardMap map) {
        Faction faction = setup.faction(city.owner());
        int food = city.food() + surplus(city, map, faction);
        if (food < city.foodToGrow(faction)) {
            return city.grown(city.population(), food);
        }
        return city.grown(city.population() + 1, food - city.foodToGrow(faction));
    }

    /** La ciudad tras un turno de espera, con una casilla mas si ya le toca. */
    private City expanded(City city, GameSetup setup, BoardMap map) {
        City waiting = city.expanding();
        if (CityState.is(city.owner()) && city.territory().size() >= CityStates.LAND) {
            return waiting;
        }
        int claim = waiting.expansion() < City.EXPANSION_TURNS ? -1 : nextClaim(city, setup.faction(city.owner()), map);
        return claim < 0 ? waiting : city.with(claim, 0);
    }

    /** Comida que le sobra a una ciudad cada turno, con la que desentierre una unidad en su territorio. Dos no encuentran mas que una. */
    public int surplus(City city, BoardMap map, Faction faction) {
        boolean foraged = units.stream().anyMatch(unit -> unit.type().trait == UnitType.Trait.FORAGER && unit.owner() == city.owner()
                && city.territory().contains(unit.tile()));
        return city.surplus(map, nation(city.owner(), faction), foraged ? FORAGED : 0);
    }

    /** Mejor casilla libre pegada al territorio, o -1: antes las cercanas y, entre ellas, las que tienen recursos o mas comida. */
    public int nextClaim(City city, Faction faction, BoardMap map) {
        return frontier(city, map).stream().max(Comparator.<Integer>comparingInt(tile -> faction.food(map.tile(tile))
                + (map.tile(tile).resource() == Resource.NONE ? 0 : 3) - 100 * map.grid().distance(city.tile(), tile))
                .thenComparingInt(tile -> -tile)).orElse(-1);
    }
}
