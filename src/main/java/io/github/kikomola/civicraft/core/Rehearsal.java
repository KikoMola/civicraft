package io.github.kikomola.civicraft.core;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Un ensayo: lo justo de una partida para ver a una unidad hacer una sola cosa, una y otra vez. El tablero es un decorado, pero los
 * golpes, las uniones y los sermones los decide el mismo reglamento que en una partida.
 */
public record Rehearsal(Cast cast, Board board) {
    private static final HexGrid GRID = new HexGrid(12, 9);
    /** La fila del escenario: llana y despejada, igual que las dos de al lado. */
    private static final int STAGE = 4;
    /** Donde espera quien esta enfrente. */
    private static final int MARK = 7;
    /** La casilla que separa los dos lados: es agua en cuanto lo es alguno de ellos. */
    private static final int SHORE = 6;
    /** Movimiento de sobra: aqui nadie se queda a medio camino. */
    private static final int STAMINA = 9;
    private static final int POPULATION = 3;
    /** Los de una ciudad crecida. */
    private static final int CROWD = 12;
    /** Lo que hay construido al lado de la ciudad va delante de ella, donde mas se ve. */
    private static final int LOT = GRID.index(SHORE, STAGE + 1);
    private static final int LEAD = 0;
    private static final int RIVAL = 1;

    /** Lo que se puede ver. */
    public enum Act {
        ATTACK,
        /** Ataca quien esta enfrente. */
        DEFEND,
        MARCH,
        /** Se junta con otra: en manada o en montura. */
        UNITE,
        /** Sale de la tierra. */
        EMERGE,
        POISON,
        LEVITATE,
        /** Arrasa un campamento. */
        RAZE,
        PREACH,
        /** La ciudad de enfrente manda su expedicion por el portal. */
        DEPART,
        ARRIVE,
        /** La ciudad de enfrente termina lo que tiene al lado. */
        RAISE;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /**
     * Un papel.
     *
     * @param unit   quien lo hace, o {@code null} si es una ciudad
     * @param strong si es una manada o, siendo una ciudad, si tiene murallas
     * @param free   la ciudad-estado que es, o {@code null} si es de un pueblo
     */
    public record Role(Faction faction, UnitType unit, boolean strong, CityState free) {
        public Role {
            strong = strong && (unit == null || unit.isGregarious());
            free = unit != null || faction != Faction.NEUTRAL ? null : free == null ? CityState.YUNQUERA : free;
        }

        public Role(Faction faction, UnitType unit, boolean strong) {
            this(faction, unit, strong, null);
        }

        public boolean isCity() {
            return unit == null;
        }

        private boolean sails() {
            return unit != null && unit.sails;
        }
    }

    /**
     * El reparto.
     *
     * @param mortal   si al que recibe el golpe apenas le queda vida
     * @param armor    la armadura de las tropas, de 0 a {@link Unit#BEST_ARMOR}
     * @param grown    si la ciudad es grande y tiene todos los edificios
     * @param landmark la zona o la maravilla que la ciudad tiene al lado, o {@code null}
     */
    public record Cast(World world, Role lead, Role rival, boolean mortal, int armor, boolean grown, Project landmark) {
        public Cast {
            landmark = rival.free == null && landmarks(world).contains(landmark) ? landmark : null; // las ciudades-estado no levantan zonas
        }

        public Cast(World world, Role lead, Role rival, boolean mortal) {
            this(world, lead, rival, mortal, 0, false, null);
        }

        /** El decorado que le toca: dos repartos con el mismo decorado comparten terreno. */
        public Decor decor() {
            return new Decor(world, lead.faction, lead.sails(), rival.sails(), rival.isCity() ? lot(landmark, lead.faction) : null);
        }
    }

    /**
     * Un decorado.
     *
     * @param leadAtSea  si hay agua a la izquierda
     * @param rivalAtSea si la hay a la derecha
     * @param lot        la casilla en la que se construye, si pide un paisaje distinto, o {@code null}
     */
    public record Decor(World world, Faction homeland, boolean leadAtSea, boolean rivalAtSea, Tile lot) {
    }

    /**
     * Una escena lista para representar.
     *
     * @param before como esta todo al levantar el telon
     * @param after  como queda. Es el mismo estado cuando no hay mas que mirar
     * @param race   la carrera por la victoria cuando acaba
     * @param assault el ataque, o {@code null}
     */
    public record Scene(GameState before, GameState after, Race race, Assault assault, List<Trail> trails) {
        private Scene(GameState before, GameState after) {
            this(before, after, NO_RACE, null, List.of());
        }
    }

    public static final Race NO_RACE = race(null, 0);

    public static Rehearsal of(Cast cast) {
        // El tamano y la forma no se usan: el mapa no sale del generador.
        GameSetup setup = new GameSetup(cast.world, MapSize.TINY, MapShape.PANGAEA, 0, List.of(cast.lead.faction, cast.rival.faction), Skill.RELAXED, false, true);
        BoardMap map = scenery(cast.decor());
        return new Rehearsal(cast, new Board(setup, map, new TerrainShape(map)));
    }

    /** Las unidades de una faccion que caben en un mundo: las que produce y las monturas que forma con ellas. */
    public static List<UnitType> roster(Faction faction, World world) {
        if (faction == Faction.BARBARIANS) {
            return Barbarians.monsters(world);
        }
        List<UnitType> produced = Stream.of(Project.values()).filter(project -> project.kind == Project.Kind.UNIT)
                .map(project -> project.unit(faction)).distinct().toList();
        Stream<UnitType> mounts = Stream.of(UnitType.values()).filter(UnitType::isMount)
                .filter(mount -> !Fusion.partsOf(mount).isEmpty() && produced.containsAll(Fusion.partsOf(mount)));
        return Stream.concat(produced.stream(), mounts).filter(type -> !type.sails || world.hasSeas()).toList();
    }

    /** Lo que puede tener al lado una ciudad en un mundo: las zonas y las maravillas. */
    public static List<Project> landmarks(World world) {
        return Stream.of(Project.values()).filter(project -> project.kind == Project.Kind.ZONE)
                .filter(project -> world.hasSeas() || !project.isNaval()).toList();
    }

    /** El paisaje que pide algo que se construye, o {@code null} si le vale cualquiera. */
    private static Tile lot(Project landmark, Faction homeland) {
        return landmark == null ? null : switch (landmark) {
            case HARBOR, SHIPYARD, OCEAN_MONUMENT -> new Tile(Terrain.COAST, Relief.FLAT, Feature.NONE);
            case DESERT_PYRAMID -> new Tile(Terrain.DESERT, Relief.FLAT, Feature.NONE);
            case JUNGLE_TEMPLE -> new Tile(Terrain.PLAINS, Relief.FLAT, Feature.JUNGLE);
            case WOODLAND_MANSION -> new Tile(Terrain.GRASSLAND, Relief.FLAT, Feature.FOREST);
            case OMINOUS_CHAMBER -> new Tile(ground(homeland), Relief.HILLS, Feature.NONE);
            default -> null;
        };
    }

    /** Quien hace un papel, para ensenarlo fuera del escenario. @param place 0 si es quien actua, y 1 si esta enfrente */
    public static Unit portrait(Role role, int place) {
        return new Unit(place, role.unit, owner(role, place), 0, STAMINA);
    }

    /** La casilla a la que hay que mirar. */
    public int center() {
        return GRID.index(SHORE, STAGE);
    }

    /** Quienes salen a escena mientras no se representa nada. */
    public GameState idle() {
        return state(both(lead(false), rival(false)), cities(Industry.EMPTY), List.of());
    }

    /** La escena de un acto, o {@code null} si con este reparto no se puede. */
    public Scene play(Act act) {
        return switch (act) {
            case ATTACK -> assault(state(both(lead(false), rival(cast.mortal)), cities(Industry.EMPTY), List.of()), LEAD);
            case DEFEND -> cast.rival.isCity() ? volley() : assault(state(List.of(lead(cast.mortal), rival(false)), List.of(), List.of()), RIVAL);
            case MARCH -> march();
            case UNITE -> unite();
            case EMERGE -> emerge();
            case POISON -> still(alone().poisoned());
            case LEVITATE -> still(alone().lifted());
            case RAZE -> raze();
            case PREACH -> preach();
            case DEPART -> expedition(false);
            case ARRIVE -> expedition(true);
            case RAISE -> raise();
        };
    }

    /** Los actos que se pueden representar con este reparto. */
    public List<Act> acts() {
        return Stream.of(Act.values()).filter(act -> play(act) != null).toList();
    }

    private static Scene still(Unit unit) {
        GameState state = state(List.of(unit), List.of(), List.of());
        return new Scene(state, state);
    }

    private Scene assault(GameState before, int attacker) {
        Unit unit = before.unit(attacker);
        int target = attacker == LEAD ? GRID.index(MARK, STAGE) : before.unit(LEAD).tile();
        Strike strike = unit == null ? null : before.strike(unit, target, board.setup(), board.map());
        if (strike == null) {
            return null;
        }
        List<Integer> approach = strike.from() == unit.tile() ? List.of(unit.tile()) : GameState.path(before.reachable(unit, board.map(), board.setup().faction(unit.owner())), strike.from());
        return new Scene(before, before.apply(strike), NO_RACE, new Assault(strike, unit, approach), List.of());
    }

    /** La ciudad de enfrente, si tiene murallas, dispara a quien se acerca. */
    private Scene volley() {
        if (!cast.rival.strong) {
            return null;
        }
        Unit unit = lead(cast.mortal).movedTo(GRID.index(MARK - 2, STAGE), 0);
        GameState calm = state(List.of(unit), cities(Industry.EMPTY), List.of());
        City town = calm.cities().getFirst();
        List<Research> known = IntStream.rangeClosed(0, town.owner()).mapToObj(i -> i == town.owner() ? Research.knowing(List.of(Technology.ARCHERY)) : Research.NONE).toList();
        GameState before = new GameState(1, calm.units(), calm.cities(), 0, known, List.of(), List.of(0, 0), List.of(), List.of(), Fog.CLEAR);
        Strike strike = before.volley(before.cityAt(GRID.index(MARK, STAGE)), unit.tile(), board.setup(), board.map());
        return strike == null ? null : new Scene(before, before.apply(strike), NO_RACE, new Assault(strike, null, List.of(strike.from())), List.of());
    }

    /** Cruza el escenario ella sola. */
    private Scene march() {
        // Con agua a un lado y tierra al otro solo tiene la mitad.
        boolean half = cast.decor().leadAtSea != cast.decor().rivalAtSea;
        Unit unit = lead(false).movedTo(GRID.index(half ? 1 : 3, STAGE), STAMINA);
        GameState before = state(List.of(unit), List.of(), List.of());
        if (cast.lead.unit.isAircraft()) {
            // Aqui no hay nidos de los que salir ni a los que ir: basta con verlo volar.
            List<Integer> flight = IntStream.rangeClosed(3, MARK + 1).mapToObj(col -> GRID.index(col, STAGE)).toList();
            return new Scene(before, state(List.of(unit.movedTo(flight.getLast(), 0)), List.of(), List.of()), NO_RACE, null, List.of(new Trail(LEAD, flight)));
        }
        Map<Integer, GameState.Step> reachable = before.reachable(unit, board.map(), cast.lead.faction);
        int goal = GRID.index(half ? SHORE - 1 : MARK + 1, STAGE);
        return !reachable.containsKey(goal) ? null : new Scene(before, state(List.of(unit.movedTo(goal, 0)), List.of(), List.of()), NO_RACE, null,
                List.of(new Trail(LEAD, GameState.path(reachable, goal))));
    }

    private Scene unite() {
        UnitType type = cast.lead.unit;
        UnitType first = type;
        UnitType second = type;
        if (type.isMount()) {
            List<UnitType> parts = Fusion.partsOf(type).stream().sorted().toList();
            if (parts.isEmpty()) {
                return null;
            }
            first = parts.getFirst();
            second = parts.getLast();
        } else if (!type.isGregarious()) {
            second = cast.lead.faction == Faction.BARBARIANS ? null : Fusion.rider(type);
        }
        if (second == null) {
            return null;
        }
        int here = GRID.index(SHORE - 2, STAGE);
        Unit joining = new Unit(LEAD, first, owner(cast.lead, LEAD), here, STAMINA);
        Unit waiting = new Unit(2, second, owner(cast.lead, LEAD), GRID.neighbor(here, 0), STAMINA);
        joining = dressed(joining, cast.lead);
        waiting = dressed(waiting, cast.lead);
        Fusion fusion = Fusion.of(joining, waiting, Research.knowing(List.of(Technology.values())));
        return fusion == null ? null : new Scene(state(List.of(joining, waiting), List.of(), List.of()), state(List.of(fusion.result()), List.of(), List.of()));
    }

    /** Solo el warden sale asi; los demas aparecen sin mas. */
    private Scene emerge() {
        if (cast.lead.unit != UnitType.WARDEN) {
            return null;
        }
        GameState before = state(List.of(), List.of(), List.of());
        return new Scene(before, state(List.of(alone()), List.of(), List.of()));
    }

    private Scene raze() {
        Unit unit = lead(false).movedTo(GRID.index(SHORE - 2, STAGE), STAMINA);
        int den = GRID.index(SHORE - 1, STAGE);
        if (cast.lead.faction == Faction.BARBARIANS || !board.map().tile(den).isPassable()) {
            return null;
        }
        GameState before = state(List.of(unit), List.of(), List.of(new Camp(den, 0)));
        GameState after = state(List.of(unit.movedTo(den, 0)), List.of(), before.camps()).razed(board.map());
        return after.camps().isEmpty() ? new Scene(before, after, NO_RACE, null, List.of(new Trail(LEAD, List.of(unit.tile(), den)))) : null;
    }

    private Scene preach() {
        if (cast.lead.unit != UnitType.CLERIC || !cast.rival.isCity()) {
            return null;
        }
        Unit cleric = lead(false).movedTo(GRID.index(MARK - 1, STAGE), STAMINA);
        GameState before = state(List.of(cleric), cities(Industry.EMPTY), List.of());
        return new Scene(before, before.work(LEAD, LEAD, board.setup(), board.map()));
    }

    private Scene raise() {
        if (!cast.rival.isCity() || cast.landmark == null) {
            return null;
        }
        GameState before = state(both(lead(false), null), List.of(city(Industry.EMPTY.add(cast.landmark, LOT))), List.of());
        return new Scene(before, idle());
    }

    /** @param arriving si es el final del viaje en vez del principio */
    private Scene expedition(boolean arriving) {
        if (!cast.rival.isCity() || cast.rival.free != null) {
            return null;
        }
        int gate = cast.landmark == null || cast.landmark == Project.END_PORTAL ? LOT : GRID.index(MARK + 1, STAGE);
        Industry ready = Industry.EMPTY.build(Project.END_PORTAL, gate).build(Project.ENDER_EYES, gate);
        Industry gone = ready.build(Project.EXPEDITION, gate);
        Industry back = new Industry(gone.queue(), gone.built(), gone.shelved());
        return new Scene(state(List.of(), cities(arriving ? gone : ready), List.of()), state(List.of(), cities(arriving ? back : gone), List.of()),
                arriving ? race(new Victory.Outcome(RIVAL, Victory.SCIENTIFIC, 1), 0) : race(null, gone.journey()), null, List.of());
    }

    /** @param journey turnos que le faltan por llegar a la expedicion de la ciudad, si la ha enviado */
    private static Race race(Victory.Outcome outcome, int journey) {
        return new Race(List.of(new Race.Standing(true, -1, 0, -1, 0, Race.HIDDEN), new Race.Standing(true, -1, journey > 0 ? Victory.LAUNCHED : 0, -1, journey, Race.HIDDEN)), outcome);
    }

    // --- Reparto ---

    private Unit lead(boolean dying) {
        return unit(LEAD, cast.lead, GRID.index(MARK - 3, STAGE), dying);
    }

    /** Quien actua, en medio porque no necesita a nadie mas. */
    private Unit alone() {
        return lead(false).movedTo(GRID.index(SHORE - 1, STAGE), STAMINA);
    }

    /** {@code null} si enfrente hay una ciudad. */
    private Unit rival(boolean dying) {
        return cast.rival.isCity() ? null : unit(RIVAL, cast.rival, GRID.index(MARK, STAGE), dying);
    }

    private static List<Unit> both(Unit lead, Unit rival) {
        return rival == null ? List.of(lead) : List.of(lead, rival);
    }

    private Unit unit(int id, Role role, int tile, boolean dying) {
        Unit unit = new Unit(id, role.unit, owner(role, id), tile, STAMINA, Order.NONE, dying ? 1 : Unit.MAX_HEALTH);
        return dressed(role.strong ? unit.doubled() : unit, role);
    }

    /** Los monstruos no tienen quien les haga una armadura. */
    private Unit dressed(Unit unit, Role role) {
        return role.faction == Faction.BARBARIANS ? unit : unit.wearing(cast.armor);
    }

    /** Los monstruos solo se portan como tales si no los lleva nadie. Enfrente si los lleva alguien, para que puedan pegarse entre ellos. */
    private static int owner(Role role, int place) {
        return place == LEAD && role.faction == Faction.BARBARIANS ? Barbarians.OWNER : place;
    }

    private List<City> cities(Industry industry) {
        return !cast.rival.isCity() ? List.of() : List.of(city(cast.landmark == null ? industry : industry.build(cast.landmark, LOT)));
    }

    /** La ciudad de enfrente, con lo que tenga ya y con lo que le toque por ser grande. */
    private City city(Industry industry) {
        int tile = GRID.index(MARK, STAGE);
        for (Project project : List.of(Project.LIBRARY, Project.GRANARY)) {
            industry = industry.build(project, tile);
        }
        for (Project project : cast.grown ? Project.values() : new Project[0]) {
            boolean fits = switch (project) {
                case WALLS, REINFORCED_WALLS, OBSIDIAN_WALLS -> cast.rival.strong;
                case EXPEDITION -> false;
                default -> project.zone() == null || industry.has(project.zone());
            };
            if (project.kind == Project.Kind.BUILDING && fits) {
                industry = industry.build(project, tile);
            }
        }
        int owner = cast.rival.free == null ? RIVAL : cast.rival.free.owner();
        if (cast.rival.free != null && (cast.rival.strong || cast.rival.free.trade != CityState.Trade.MASONS)) {
            industry = industry.build(cast.rival.free.trade.building, tile);
        }
        City city = new City(owner, 0, tile, cast.grown ? CROWD : POPULATION, 0, GRID.within(tile, 1), industry, owner, City.MAX_HEALTH, 0);
        int walls = !cast.rival.strong ? 0 : cast.mortal ? 1 : city.maxWalls();
        return new City(owner, 0, tile, city.population(), 0, city.territory(), industry, owner, cast.mortal && walls == 0 ? 1 : City.MAX_HEALTH, walls);
    }

    private static GameState state(List<Unit> units, List<City> cities, List<Camp> camps) {
        return new GameState(1, units, cities, 0, List.of(Research.NONE, Research.NONE), List.of(), List.of(0, 0), camps, List.of(), Fog.CLEAR);
    }

    // --- Decorado ---

    private static BoardMap scenery(Decor decor) {
        Tile[] tiles = new Tile[GRID.tileCount()];
        for (int tile = 0; tile < tiles.length; tile++) {
            int col = GRID.col(tile);
            int row = GRID.row(tile);
            boolean sea = decor.world.hasSeas() && (decor.leadAtSea && col <= SHORE || decor.rivalAtSea && col >= SHORE || decor.lot != null && decor.lot.isNavigable() && row > STAGE);
            tiles[tile] = sea ? new Tile(Math.abs(row - STAGE) > 2 ? Terrain.OCEAN : Terrain.COAST, Relief.FLAT, Feature.NONE) : land(decor.homeland, col, row);
        }
        if (decor.lot != null) {
            tiles[LOT] = decor.lot;
        }
        return new BoardMap(GRID, tiles, 7, decor.world);
    }

    private static Terrain ground(Faction faction) {
        return switch (faction) {
            case SIROCCO -> Terrain.DESERT;
            case BLIZZARD -> Terrain.SNOW;
            case SAVANNA, ENDERMEN -> Terrain.PLAINS;
            case TAIGA -> Terrain.TUNDRA;
            case MEADOW, RAIDERS, PIGLINS, BARBARIANS, NEUTRAL -> Terrain.GRASSLAND;
        };
    }

    /** La tierra de quien actua: lisa en el escenario y con lo suyo alrededor. */
    private static Tile land(Faction faction, int col, int row) {
        Terrain terrain = ground(faction);
        int chance = Math.floorMod(col * 7 + row * 5 + col * row * 3, 10);
        if (Math.abs(row - STAGE) <= 1 || chance >= 6) {
            return new Tile(terrain, Relief.FLAT, Feature.NONE);
        }
        if (row <= 1 && chance < 2) {
            return new Tile(terrain, Relief.MOUNTAIN, Feature.NONE);
        }
        Feature growth = switch (faction) {
            case SIROCCO -> Feature.OASIS;
            case PIGLINS -> Feature.JUNGLE;
            case BARBARIANS -> Feature.MARSH;
            default -> Feature.FOREST;
        };
        return chance % 2 == 0 ? new Tile(terrain, Relief.HILLS, Feature.NONE) : new Tile(terrain, Relief.FLAT, growth);
    }
}
