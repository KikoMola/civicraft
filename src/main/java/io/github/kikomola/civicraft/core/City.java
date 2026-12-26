package io.github.kikomola.civicraft.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;

/**
 * Ciudad. Se identifica por su casilla.
 *
 * @param name      posicion en la lista de nombres de su faccion
 * @param food      comida guardada para el proximo habitante
 * @param territory casillas propias, incluida la del centro
 * @param founder   jugador que la fundo: de su faccion salen el nombre y las casas, la gobierne quien la gobierne
 * @param health    defensas que le quedan; sin ellas, una unidad enemiga puede entrar
 * @param walls     lo que aguanta su muralla, que la protege por completo mientras siga en pie; 0 si no tiene
 * @param improvements obras de los constructores en su territorio
 * @param fatigue   turnos de fatiga minera que le quedan: mientras dure, produce la mitad
 * @param faith     en que creen sus habitantes
 * @param expansion turnos que lleva sin ganar una casilla
 * @param fired     casillas desde las que ya ha disparado este turno: la suya y la de su campamento
 */
public record City(int owner, int name, int tile, int population, int food, List<Integer> territory, Industry industry,
        int founder, int health, int walls, List<Improvement> improvements, int fatigue, Faith faith, int expansion, List<Integer> fired) {
    public static final int MAX_HEALTH = 200;
    /** Lo que aguanta una muralla sin mejorar. */
    static final int BASE_WALLS = 100;
    /** Lo que aguanta una muralla segun su nivel. */
    private static final int[] WALLS = {0, BASE_WALLS, 150, 220};
    /** Defensas que se reparan cada turno. */
    static final int REPAIR = 20;
    static final int WALL_REPAIR = 10;
    static final int WALL_STRENGTH = 8;
    /** Aspectos de una muralla segun su estado: entera, danada y en ruinas. */
    public static final int WALL_STAGES = 3;
    private static final int BASE_STRENGTH = 10;
    /** Comida que consume cada habitante por turno. */
    public static final int UPKEEP = 2;
    /** Comida y produccion que da la casilla central, sea cual sea su terreno. */
    private static final int CENTER_FOOD = 2;
    private static final int CENTER_PRODUCTION = 3;
    /** Lo que da en total un edificio segun el nivel que tenga: 0 si no esta. */
    private static final int[] GRANARY_FOOD = {0, 2, 4, 7};
    private static final int[] WORKSHOP_PRODUCTION = {0, 2, 5, 9};
    private static final int[] HARBOR_FOOD = {0, 2, 4};
    private static final int[] SHIPYARD_PRODUCTION = {0, 2, 4};
    /** Esmeraldas que da cualquier ciudad por turno, a las que se suma 1 por cada tantos habitantes y 1 por recurso. */
    private static final int BASE_EMERALDS = 1;
    private static final int TAXPAYERS = 4;
    private static final int[] MARKET_EMERALDS = {0, 3, 6, 10};
    private static final int[] HARBOR_EMERALDS = {0, 1, 3};
    /** Cada cuantos turnos gana sola una casilla. */
    public static final int EXPANSION_TURNS = 10;
    /** Ciencia que da cualquier ciudad por turno, a la que cada habitante suma 1. */
    private static final int BASE_SCIENCE = 2;
    private static final int[] LIBRARY_SCIENCE = {0, 3, 6, 10};
    /** Cultura que da cualquier ciudad por turno, a la que se suma 1 por cada tantos habitantes. */
    private static final int BASE_CULTURE = 1;
    private static final int PATRONS = 2;
    /** La que da cada maravilla en su ciudad, y la que da a la plaza de las artes que tenga al lado. */
    private static final int WONDER_CULTURE = 2;
    private static final int[] JUKEBOX_CULTURE = {0, 2, 5, 9};
    private static final int MONASTERY_SERMONS = 1;
    /** Cuantos habitantes hacen falta por cada barrio. */
    public static final int CITIZENS_PER_DISTRICT = 3;
    /** Lo que da un barrio aunque no tenga nada al lado. */
    private static final int DISTRICT_YIELD = 1;
    /** Fuerza con la que disparan una muralla y un cuartel, por cada nivel que tengan y ademas de lo de todos. */
    private static final int BASE_VOLLEY = 10;
    private static final int VOLLEY = 5;
    /** A cuantas casillas alcanzan. */
    public static final int VOLLEY_RANGE = 2;
    /** Turnos que dura la fatiga minera que deja un guardian anciano. */
    public static final int FATIGUE_TURNS = 3;

    public City {
        territory = List.copyOf(territory);
        improvements = List.copyOf(improvements);
        fired = List.copyOf(fired);
        founder = founder < 0 ? owner : founder;
        faith = faith.within(population);
    }

    public City(int owner, int name, int tile, int population, int food, List<Integer> territory) {
        this(owner, name, tile, population, food, territory, Industry.EMPTY, owner, MAX_HEALTH, 0);
    }

    City(int owner, int name, int tile, int population, int food, List<Integer> territory, Industry industry,
            int founder, int health, int walls) {
        this(owner, name, tile, population, food, territory, industry, founder, health, walls, List.of(), 0, Faith.NONE, 0, List.of());
    }

    City(int owner, int name, int tile, int population, int food, List<Integer> territory, Industry industry,
            int founder, int health, int walls, List<Improvement> improvements, int fatigue, Faith faith) {
        this(owner, name, tile, population, food, territory, industry, founder, health, walls, improvements, fatigue, faith, 0, List.of());
    }

    City with(Industry newIndustry) {
        return new City(owner, name, tile, population, food, territory, newIndustry, founder, health, walls, improvements, fatigue, faith, expansion, fired);
    }

    /** Quien nace sigue la fe de su ciudad. */
    City grown(int newPopulation, int newFood) {
        Faith next = religion() < 0 ? faith
                : faith.converting(religion(), newPopulation - population, Math.max(newPopulation, population));
        return new City(owner, name, tile, newPopulation, newFood, territory, industry, founder, health, walls,
                improvements, fatigue, next, expansion, fired);
    }

    // --- Fronteras ---

    /** Un turno mas de espera para ganar una casilla. Si ya no tiene hacia donde crecer, ahi se queda. */
    City expanding() {
        return new City(owner, name, tile, population, food, territory, industry, founder, health, walls, improvements, fatigue, faith,
                Math.min(expansion + 1, EXPANSION_TURNS), fired);
    }

    /** Con una casilla mas. @param newExpansion turnos que cuenta ya para la siguiente */
    City with(int claim, int newExpansion) {
        List<Integer> wider = new ArrayList<>(territory);
        wider.add(claim);
        return new City(owner, name, tile, population, food, wider, industry, founder, health, walls, improvements, fatigue, faith,
                newExpansion, fired);
    }

    /** Turnos que faltan para que gane sola una casilla, si la hay. */
    public int turnsToExpand() {
        return Math.max(1, EXPANSION_TURNS - expansion);
    }

    // --- Fe ---

    City with(Faith newFaith) {
        return new City(owner, name, tile, population, food, territory, industry, founder, health, walls, improvements, fatigue, newFaith, expansion, fired);
    }

    /** La fe que sigue la ciudad, la de mas de la mitad de sus habitantes, o -1 si no hay ninguna. */
    public int religion() {
        return faith.main(population);
    }

    /** Tras oir a un clerigo. Un templo de otra fe la hace mas dificil de convencer. */
    City preached(int player, boolean guarded) {
        return with(faith.converting(player, sermon(player, guarded), population));
    }

    /** Sermones de mas con los que salen de aqui los clerigos. */
    int sermons(UnitType type) {
        return type == UnitType.CLERIC && industry.has(Project.MONASTERY) ? MONASTERY_SERMONS : 0;
    }

    /**
     * Habitantes a los que convence un sermon: nunca mas de un tercio, y uno menos si hay un templo de otra fe.
     *
     * @param guarded si su pueblo no le ha abierto las fronteras al de quien predica: entonces tambien es uno menos
     */
    int sermon(int player, boolean guarded) {
        return Math.max(1, Math.min(Faith.SERMON, Math.ceilDiv(population, 3)) - (isWaryOf(player) ? 1 : 0) - (guarded ? 1 : 0));
    }

    /** Si tiene un templo de otra fe, y cuesta mas convencerla. */
    boolean isWaryOf(int player) {
        return industry.has(Project.TEMPLE) && religion() >= 0 && religion() != player;
    }

    // --- Defensa ---

    /**
     * Fuerza con la que se defiende.
     *
     * @param garrison unidad que hay dentro, o {@code null}. Un dragon posado en la plaza no la defiende
     * @param nation   el pueblo que la gobierna
     */
    public int strength(Unit garrison, Nation nation) {
        return BASE_STRENGTH + nation.faction().cityStrength() + nation.culture().cityStrength() + Math.min(population / 2, 10) + (walls > 0 ? WALL_STRENGTH : 0)
                + (garrison == null || garrison.type().isAircraft() ? 0 : garrison.type().strength / 2);
    }

    City hurt(int damage) {
        return new City(owner, name, tile, population, food, territory, industry, founder,
                Math.max(0, health - damage), walls, improvements, fatigue, faith, expansion, fired);
    }

    City repaired(Nation nation) {
        int pace = nation.faction().repair();
        return new City(owner, name, tile, population, food, territory, industry, founder, Math.min(MAX_HEALTH, health + REPAIR * pace),
                walls == 0 ? 0 : Math.min(maxWalls(), walls + WALL_REPAIR * pace * nation.culture().wallRepair()), improvements, fatigue, faith, expansion, fired);
    }

    /** Cambia de manos: huye un habitante y se pierde lo que estaba en marcha, y con ello la expedicion, pero no lo construido. */
    City capturedBy(int player) {
        int left = Math.max(1, population - 1);
        return new City(player, name, tile, left, Math.min(food, foodToGrow(left) - 1), territory,
                industry.seized(), founder, MAX_HEALTH / 2, walls, improvements, 0, faith, 0, List.of());
    }

    /** Cedida a otro pueblo en un trato: sigue como estaba, pero deja lo que estuviera haciendo. */
    City ceded(int player) {
        return new City(player, name, tile, population, food, territory, industry.seized(), founder, health, walls, improvements, fatigue, faith, expansion, fired);
    }

    /** Lo que aguanta su muralla entera, o la que tendria si aun no la tiene. */
    public int maxWalls() {
        return WALLS[Math.max(1, industry.level(Project.WALLS))];
    }

    /** Con la muralla recien terminada o reforzada: queda como nueva. */
    City walled() {
        return new City(owner, name, tile, population, food, territory, industry, founder, health, maxWalls(), improvements, fatigue, faith, expansion, fired);
    }

    /** Dano en la muralla. Al caer desaparece del todo, por muchos niveles que tuviera, y para volver a tenerla hay que construirla otra vez. */
    City battered(int damage) {
        int left = Math.max(0, walls - damage);
        return new City(owner, name, tile, population, food, territory,
                left == 0 ? industry.demolish(Project.WALLS) : industry, founder, health, left, improvements, fatigue, faith, expansion, fired);
    }

    /** Nota otra vez todo el peso de la fatiga minera. */
    City cursed() {
        return withFatigue(FATIGUE_TURNS);
    }

    /** Se le va pasando la fatiga. */
    City recovering() {
        return fatigue == 0 ? this : withFatigue(fatigue - 1);
    }

    private City withFatigue(int turns) {
        return new City(owner, name, tile, population, food, territory, industry, founder, health, walls, improvements, turns, faith, expansion, fired);
    }

    /** Aspecto de la muralla, de {@link #WALL_STAGES} (entera) a 1; 0 si no hay. */
    public int wallStage() {
        return Math.ceilDiv(walls * WALL_STAGES, maxWalls());
    }

    // --- Disparos ---

    /** Casillas desde las que puede disparar si su pueblo sabe: la suya si esta amurallada y la del campamento si tiene cuartel. */
    public List<Integer> batteries() {
        List<Integer> all = new ArrayList<>();
        if (walls > 0) {
            all.add(tile);
        }
        if (industry.has(Project.BARRACKS)) {
            all.add(industry.siteOf(Project.CAMP));
        }
        return all;
    }

    /** Fuerza con la que dispara desde una de ellas, sin contar la armadura de su pueblo. */
    int volley(int battery) {
        return BASE_VOLLEY + VOLLEY * industry.level(battery == tile ? Project.WALLS : Project.BARRACKS);
    }

    /** Tras disparar desde una casilla. */
    City firing(int battery) {
        List<Integer> next = new ArrayList<>(fired);
        next.add(battery);
        return withFired(next);
    }

    /** Lista para volver a disparar. */
    City reloaded() {
        return fired.isEmpty() ? this : withFired(List.of());
    }

    private City withFired(List<Integer> newFired) {
        return new City(owner, name, tile, population, food, territory, industry, founder, health, walls, improvements, fatigue, faith, expansion, newFired);
    }

    // --- Casillas ---

    /** Mejora de una casilla, aunque este saqueada, o {@code null}. */
    public Improvement improvementAt(int index) {
        for (Improvement improvement : improvements) {
            if (improvement.tile() == index) {
                return improvement;
            }
        }
        return null;
    }

    /** Pone una mejora en una casilla, en lugar de la que hubiera. */
    City with(Improvement improvement) {
        List<Improvement> next = new ArrayList<>(improvements);
        next.removeIf(i -> i.tile() == improvement.tile());
        next.add(improvement);
        return new City(owner, name, tile, population, food, territory, industry, founder, health, walls, next, fatigue, faith, expansion, fired);
    }

    /** Comida que saca quien trabaje una casilla del territorio, con su mejora. */
    int food(int index, BoardMap map, Nation nation) {
        Improvement improvement = improvementAt(index);
        return nation.faction().food(map.tile(index)) + nation.culture().food(map.tile(index)) + (improvement == null ? 0 : improvement.food())
                + nation.research().food(map.tile(index), improvement);
    }

    int production(int index, BoardMap map, Research research) {
        Improvement improvement = improvementAt(index);
        return map.tile(index).production() + (improvement == null ? 0 : improvement.production()) + research.production(map.tile(index), improvement);
    }

    /** Si explota el recurso de una de sus casillas: con su mejora o por tener la ciudad encima. */
    boolean exploits(int index) {
        Improvement improvement = improvementAt(index);
        return index == tile || improvement != null && !improvement.pillaged();
    }

    /**
     * Casillas en las que trabajan los habitantes: una por cabeza, las que mas comida dan y, a igualdad, las
     * que mas producen. En una zona no trabaja nadie.
     */
    public List<Integer> worked(BoardMap map, Nation nation) {
        Research research = nation.research();
        return territory.stream()
                .filter(t -> t != tile && !industry.built().containsValue(t))
                .filter(t -> food(t, map, nation) + production(t, map, research) > 0)
                .sorted(Comparator.<Integer>comparingInt(t -> -food(t, map, nation))
                        .thenComparingInt(t -> -production(t, map, research)).thenComparingInt(t -> t))
                .limit(population)
                .toList();
    }

    /**
     * Comida que sobra cada turno tras alimentar a los habitantes. Sin excedente, la ciudad deja de crecer.
     *
     * @param extra comida que llega sin salir de sus casillas
     */
    int surplus(BoardMap map, Nation nation, int extra) {
        Faction faction = nation.faction();
        int income = extra + nation.bonus(this) + nation.goods(this) + nation.larder(this) + faction.larder() + Math.max(CENTER_FOOD, faction.food(map.tile(tile).cleared()));
        for (int t : worked(map, nation)) {
            income += food(t, map, nation);
        }
        income += GRANARY_FOOD[industry.level(Project.GRANARY)] + HARBOR_FOOD[industry.level(Project.HARBOR)];
        return Math.max(0, income - UPKEEP * population);
    }

    /** Lo que avanza cada turno el primer trabajo de la cola. */
    public int production(BoardMap map, Nation nation) {
        int points = fullProduction(map, nation);
        return fatigue > 0 ? Math.ceilDiv(points, 2) : points;
    }

    private int fullProduction(BoardMap map, Nation nation) {
        int points = nation.bonus(this) + nation.goods(this) + CENTER_PRODUCTION + map.tile(tile).cleared().production();
        for (int t : worked(map, nation)) {
            points += production(t, map, nation.research());
        }
        return points + WORKSHOP_PRODUCTION[industry.level(Project.WORKSHOP)] + districtYield(Project.INDUSTRIAL_QUARTER, map) + SHIPYARD_PRODUCTION[industry.level(Project.SHIPYARD)]
                + nation.faction().trade(goods(map));
    }

    /** Cuantos recursos distintos explota. */
    public int goods(BoardMap map) {
        return (int) territory.stream().filter(this::exploits).map(t -> map.tile(t).resource())
                .filter(resource -> resource != Resource.NONE).distinct().count();
    }

    /** Esmeraldas que da cada turno, sin descontar lo que cobren las tropas. */
    public int emeralds(BoardMap map, Nation nation) {
        int taxes = population / TAXPAYERS;
        int goods = goods(map);
        return BASE_EMERALDS + taxes + goods + nation.culture().emeralds(taxes, goods, industry.has(Project.MARKET)) + heritage(nation) + nation.bonus(this) + MARKET_EMERALDS[industry.level(Project.MARKET)]
                + districtYield(Project.COMMERCIAL_QUARTER, map) + HARBOR_EMERALDS[industry.level(Project.HARBOR)] + nation.faction().mint((int) improvements.stream()
                        .filter(improvement -> improvement.kind() == Improvement.Kind.MINE && !improvement.pillaged()).count());
    }

    /** Lo que aporta cada turno a la investigacion de su dueno. */
    public int science(BoardMap map, Nation nation) {
        return BASE_SCIENCE + population + heritage(nation) + nation.bonus(this) + nation.lore(this) + LIBRARY_SCIENCE[industry.level(Project.LIBRARY)]
                + (industry.has(Project.LIBRARY) ? nation.research().libraryScience() : 0)
                + districtYield(Project.CAMPUS, map) + (industry.has(Project.CAMPUS) ? nation.culture().campusScience() : 0);
    }

    /** Lo que aporta cada turno a la cultura de su dueno. */
    public int culture(BoardMap map, Nation nation) {
        return BASE_CULTURE + population / PATRONS + WONDER_CULTURE * industry.wonders() + heritage(nation) + nation.bonus(this) + JUKEBOX_CULTURE[industry.level(Project.JUKEBOX)]
                + districtYield(Project.ARTS_PLAZA, map) + districtYield(Project.HOLY_SITE, map);
    }

    /** Lo que dan de mas sus maravillas a un pueblo que sepa lucirlas. */
    private int heritage(Nation nation) {
        int each = nation.culture().heritage();
        return each == 0 ? 0 : each * industry.wonders();
    }

    // --- Barrios ---

    /** Barrios que tiene o esta construyendo. */
    public int districts() {
        return (int) Arrays.stream(Project.values()).filter(project -> project.isDistrict() && industry.siteOf(project) >= 0).count();
    }

    /** Habitantes que le hacen falta para otro barrio. */
    public int citizensForDistrict() {
        return CITIZENS_PER_DISTRICT * (districts() + 1);
    }

    /** Lo que da cada turno un barrio: ciencia el campus, produccion el industrial, esmeraldas el comercial y cultura los otros dos. 0 si no esta. */
    private int districtYield(Project district, BoardMap map) {
        return industry.has(district) ? districtYield(district, industry.siteOf(district), map) : 0;
    }

    /**
     * Lo que daria un barrio en una casilla: 1 y otro tanto por cada cosa buena que tenga al lado. Al campus le vienen
     * bien las montanas; al industrial y a la plaza de las artes, las minas y las granjas de la ciudad; al comercial, sus
     * otras zonas, y al lugar sagrado, los bosques. Una maravilla de la ciudad le da a la plaza el doble que una granja.
     */
    public int districtYield(Project district, int site, BoardMap map) {
        return DISTRICT_YIELD + IntStream.range(0, HexGrid.DIRECTIONS).map(d -> map.grid().neighbor(site, d))
                .map(nb -> nb < 0 ? 0 : district == Project.ARTS_PLAZA && isWonder(nb) ? WONDER_CULTURE : suits(district, nb, map) ? 1 : 0).sum();
    }

    private boolean isWonder(int index) {
        return industry.built().entrySet().stream().anyMatch(entry -> entry.getValue() == index && entry.getKey().isWonder());
    }

    private boolean suits(Project district, int neighbor, BoardMap map) {
        Improvement works = improvementAt(neighbor);
        return switch (district) {
            case CAMPUS -> map.tile(neighbor).isLand() && map.tile(neighbor).relief() == Relief.MOUNTAIN;
            case INDUSTRIAL_QUARTER -> works != null && works.kind() == Improvement.Kind.MINE && !works.pillaged();
            case ARTS_PLAZA -> works != null && works.kind() == Improvement.Kind.FARM && !works.pillaged();
            case HOLY_SITE -> map.tile(neighbor).feature() == Feature.FOREST && neighbor != tile && !industry.built().containsValue(neighbor);
            case COMMERCIAL_QUARTER -> neighbor != tile && industry.built().containsValue(neighbor);
            default -> false;
        };
    }

    /** Turnos que faltan para terminar algo a lo que le quedan {@code points}. Nunca menos de uno. */
    public int turnsFor(int points, BoardMap map, Nation nation) {
        int full = fullProduction(map, nation);
        int tired = fatigue * Math.ceilDiv(full, 2);
        return Math.max(1, points <= tired ? Math.ceilDiv(points, Math.ceilDiv(full, 2)) : fatigue + Math.ceilDiv(points - tired, full));
    }

    /** Que impide encargar este proyecto, sin contar recursos ni tecnologias, o {@code null} si nada. */
    ProjectProblem problem(Project project) {
        if (project.isUnique() && (industry.has(project) || industry.isQueued(project))) {
            return ProjectProblem.ALREADY_THERE;
        }
        if (project.requires != null && !industry.has(project.requires)) {
            return ProjectProblem.MISSING_REQUIREMENT;
        }
        if (project.district() != null && !industry.has(project.district())) {
            return ProjectProblem.MISSING_DISTRICT;
        }
        if (project.isDistrict() && population < citizensForDistrict()) {
            return ProjectProblem.TOO_FEW_CITIZENS;
        }
        if (project == Project.SETTLER && population < 2) {
            return ProjectProblem.TOO_SMALL;
        }
        return industry.queue().size() >= Industry.QUEUE_LIMIT ? ProjectProblem.QUEUE_FULL : null;
    }

    /** Casillas del territorio en las que cabe una zona: las que no tienen ni recursos ni obras. */
    public List<Integer> zoneSites(Project zone, BoardMap map) {
        return territory.stream()
                .filter(t -> t != tile && !map.isGateway(t) && !industry.isZone(t) && map.tile(t).resource() == Resource.NONE
                        && improvementAt(t) == null && accepts(t, zone, map))
                .toList();
    }

    /** Si una casilla es de las que pide una zona. Las de mar van pegadas a tierra, y cada maravilla quiere un paisaje. */
    private boolean accepts(int index, Project zone, BoardMap map) {
        Tile land = map.tile(index);
        if (zone.isMarine()) {
            return isShore(index, map);
        }
        if (zone == Project.OCEAN_MONUMENT) {
            return land.isNavigable() && land.terrain() != Terrain.LAKE;
        }
        return land.isPassable() && switch (zone) {
            case DESERT_PYRAMID -> land.terrain() == Terrain.DESERT && land.relief() == Relief.FLAT && land.feature() == Feature.NONE;
            case JUNGLE_TEMPLE -> land.feature() == Feature.JUNGLE;
            case WOODLAND_MANSION -> land.feature() == Feature.FOREST;
            case GREAT_LIBRARY -> industry.has(Project.CAMPUS) && map.grid().distance(index, industry.siteOf(Project.CAMPUS)) == 1;
            case ANCIENT_CITY -> IntStream.range(0, HexGrid.DIRECTIONS).map(d -> map.grid().neighbor(index, d))
                    .anyMatch(nb -> nb >= 0 && map.tile(nb).isLand() && map.tile(nb).relief() == Relief.MOUNTAIN);
            case OMINOUS_CHAMBER -> land.relief() == Relief.HILLS;
            case NETHERITE_BEACON -> land.relief() == Relief.FLAT && land.feature() == Feature.NONE;
            default -> true;
        };
    }

    private static boolean isShore(int index, BoardMap map) {
        return map.tile(index).terrain() == Terrain.COAST && map.tile(index).isNavigable() && IntStream.range(0, HexGrid.DIRECTIONS)
                .map(d -> map.grid().neighbor(index, d)).anyMatch(nb -> nb >= 0 && map.tile(nb).isPassable());
    }

    /** Si se ve igual que otra: misma bandera, muralla, casas, zonas, edificios y mejoras. */
    public boolean looksLike(City other) {
        return owner == other.owner && wallStage() == other.wallStage() && population == other.population && territory.equals(other.territory)
                && industry.built().equals(other.industry.built()) && industry.isTravelling() == other.industry.isTravelling() && Arrays.stream(Project.values())
                .allMatch(project -> project.kind != Project.Kind.ZONE || industry.siteOf(project) == other.industry.siteOf(project))
                && improvements.equals(other.improvements);
    }

    /** Comida necesaria para que nazca el siguiente habitante. */
    public int foodToGrow(Faction faction) {
        return faction.foodToGrow(foodToGrow(population));
    }

    /** La que necesita la mayoria. */
    static int foodToGrow(int population) {
        return 6 + 4 * population;
    }

    /** Turnos que faltan para crecer con ese excedente de comida, o -1 si esta estancada. */
    public int turnsToGrow(int surplus, Faction faction) {
        return surplus == 0 ? -1 : Math.max(1, Math.ceilDiv(foodToGrow(faction) - food, surplus));
    }
}
