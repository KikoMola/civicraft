package io.github.kikomola.civicraft.core;

import java.util.List;
import java.util.Locale;
import java.util.Map;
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
        DEPART;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /**
     * Un papel.
     *
     * @param unit   quien lo hace, o {@code null} si es una ciudad
     * @param strong si es una manada o, siendo una ciudad, si tiene murallas
     */
    public record Role(Faction faction, UnitType unit, boolean strong) {
        public Role {
            strong = strong && (unit == null || unit.isGregarious());
        }

        public boolean isCity() {
            return unit == null;
        }

        private boolean sails() {
            return unit != null && unit.sails;
        }
    }

    /** El reparto. @param mortal si al que recibe el golpe apenas le queda vida */
    public record Cast(World world, Role lead, Role rival, boolean mortal) {
        /** El decorado que le toca: dos repartos con el mismo decorado comparten terreno. */
        public Decor decor() {
            return new Decor(world, lead.faction, lead.sails(), rival.sails());
        }
    }

    /** Un decorado. @param leadAtSea si hay agua a la izquierda @param rivalAtSea si la hay a la derecha */
    public record Decor(World world, Faction homeland, boolean leadAtSea, boolean rivalAtSea) {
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

    public static final Race NO_RACE = race(null);

    public static Rehearsal of(Cast cast) {
        // El tamano y la forma no se usan: el mapa no sale del generador.
        GameSetup setup = new GameSetup(cast.world, MapSize.TINY, MapShape.PANGAEA, 0, List.of(cast.lead.faction, cast.rival.faction), Skill.RELAXED, false);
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

    /** Quien hace un papel, para ensenarlo fuera del escenario. @param place 0 si es quien actua, y 1 si esta enfrente */
    public static Unit portrait(Role role, int place) {
        return unit(place, role, 0, false);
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
            case DEPART -> depart();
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
        GameState before = new GameState(1, calm.units(), calm.cities(), 0, List.of(Research.NONE, Research.knowing(List.of(Technology.ARCHERY))), List.of(), List.of(0, 0), List.of(), List.of(), Fog.CLEAR);
        Strike strike = before.volley(before.cityAt(GRID.index(MARK, STAGE)), unit.tile(), board.setup(), board.map());
        return strike == null ? null : new Scene(before, before.apply(strike), NO_RACE, new Assault(strike, null, List.of(strike.from())), List.of());
    }

    /** Cruza el escenario ella sola. */
    private Scene march() {
        // Con agua a un lado y tierra al otro solo tiene la mitad.
        boolean half = cast.decor().leadAtSea != cast.decor().rivalAtSea;
        Unit unit = lead(false).movedTo(GRID.index(half ? 1 : 3, STAGE), STAMINA);
        GameState before = state(List.of(unit), List.of(), List.of());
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

    private Scene depart() {
        if (!cast.rival.isCity()) {
            return null;
        }
        int gate = GRID.index(MARK, STAGE + 1);
        Industry ready = Industry.EMPTY.build(Project.END_PORTAL, gate).build(Project.ENDER_EYES, gate);
        return new Scene(state(List.of(), cities(ready), List.of()), state(List.of(), cities(ready.build(Project.EXPEDITION, gate)), List.of()),
                race(new Victory.Outcome(RIVAL, Victory.SCIENTIFIC, 1)), null, List.of());
    }

    private static Race race(Victory.Outcome outcome) {
        Race.Standing standing = new Race.Standing(true, -1, 0, -1);
        return new Race(List.of(standing, standing), outcome);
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

    private static Unit unit(int id, Role role, int tile, boolean dying) {
        Unit unit = new Unit(id, role.unit, owner(role, id), tile, STAMINA, Order.NONE, dying ? 1 : Unit.MAX_HEALTH);
        return role.strong ? unit.doubled() : unit;
    }

    /** Los monstruos solo se portan como tales si no los lleva nadie. Enfrente si los lleva alguien, para que puedan pegarse entre ellos. */
    private static int owner(Role role, int place) {
        return place == LEAD && role.faction == Faction.BARBARIANS ? Barbarians.OWNER : place;
    }

    private List<City> cities(Industry industry) {
        if (!cast.rival.isCity()) {
            return List.of();
        }
        int tile = GRID.index(MARK, STAGE);
        int walls = !cast.rival.strong ? 0 : cast.mortal ? 1 : City.BASE_WALLS;
        return List.of(new City(RIVAL, 0, tile, POPULATION, 0, GRID.within(tile, 1), industry.build(Project.LIBRARY, tile).build(Project.GRANARY, tile),
                RIVAL, cast.mortal && walls == 0 ? 1 : City.MAX_HEALTH, walls));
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
            boolean sea = decor.world.hasSeas() && (decor.leadAtSea && col <= SHORE || decor.rivalAtSea && col >= SHORE);
            tiles[tile] = sea ? new Tile(Math.abs(row - STAGE) > 2 ? Terrain.OCEAN : Terrain.COAST, Relief.FLAT, Feature.NONE) : land(decor.homeland, col, row);
        }
        return new BoardMap(GRID, tiles, 7, decor.world);
    }

    /** La tierra de quien actua: lisa en el escenario y con lo suyo alrededor. */
    private static Tile land(Faction faction, int col, int row) {
        Terrain terrain = switch (faction) {
            case SIROCCO -> Terrain.DESERT;
            case BLIZZARD -> Terrain.SNOW;
            case SAVANNA, ENDERMEN -> Terrain.PLAINS;
            case TAIGA -> Terrain.TUNDRA;
            case MEADOW, RAIDERS, PIGLINS, BARBARIANS -> Terrain.GRASSLAND;
        };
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
