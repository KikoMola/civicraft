package io.github.kikomola.civicraft.core;

import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * Facciones jugables. Todas comparten el arbol de tecnologias y las ventajas en su terreno de origen; las distinguen una
 * habilidad y tres tropas propias.
 */
public enum Faction {
    /** Aldeanos del desierto. Comercian: cada ciudad produce mas cuantos mas recursos distintos explota. */
    SIROCCO(0xE8A33D, UnitType.CAMEL_SCOUT, UnitType.CAT, UnitType.SNIFFER),
    /** Aldeanos de la nieve. En casa son muy duros: sus ciudades se defienden mejor y se reparan antes. */
    BLIZZARD(0x5FB8E8, UnitType.SNOW_GOLEM, UnitType.GOAT, UnitType.POLAR_BEAR),
    /** Aldeanos de las praderas. Sus ciudades crecen con menos comida. */
    MEADOW(0xA8CF45, UnitType.HORSE_RIDER, UnitType.BEES, UnitType.COWS),
    /** Aldeanos de las llanuras, un pueblo de caminantes: fundar una ciudad no les quita habitantes. */
    SAVANNA(0xD8623C, UnitType.PARROT, UnitType.LLAMA, UnitType.ARMADILLO),
    /** Aldeanos de los bosques, sean del clima que sean. Entre los arboles luchan mejor. */
    TAIGA(0x3F9E6B, UnitType.FOX, UnitType.WOLVES, UnitType.PANDA),
    /** Saqueadores de las colinas. Viven de lo ajeno: arrasar una mejora o tomar una ciudad adelanta su produccion. */
    RAIDERS(0x8E9BA8, UnitType.PATROL, UnitType.VINDICATOR, UnitType.RAVAGER),
    /** Piglins de los bosques carmesies y de las junglas. Sacan oro de sus ciudades y sus minas, y con el pagan a sus tropas. */
    PIGLINS(0xB5324A, UnitType.STRIDER, UnitType.HOGLIN, UnitType.PIGLIN_BRUTE),
    /** Endermen. No son de ningun sitio: el terreno los frena menos que a nadie, y con sus perlas van de una ciudad suya a otra. */
    ENDERMEN(0x9A5FD0, UnitType.ENDERMAN, UnitType.ENDERMITES, UnitType.SHULKER),
    /** Los monstruos de los campamentos. No los lleva nadie; ver {@link Barbarians}. */
    BARBARIANS(0x6F7A68, UnitType.SPIDER, UnitType.ZOMBIE, UnitType.CREEPER),
    /** Las ciudades-estado. Ni ventajas ni tropas propias; ver {@link CityState}. */
    NEUTRAL(0xCFC6AE, UnitType.MILITIA, UnitType.MILITIA, UnitType.IRON_GOLEM);

    /** Las que se pueden elegir. */
    public static final List<Faction> PLAYABLE = Stream.of(values()).filter(faction -> faction.ordinal() < BARBARIANS.ordinal()).toList();
    /** Las que se pueden elegir y los barbaros: todas las que tienen tropas propias. */
    public static final List<Faction> ARMED = Stream.of(values()).filter(faction -> faction != NEUTRAL).toList();

    private static final int HOMELAND_FOOD = 2;
    private static final int STOUT_STRENGTH = 5;
    private static final int LARDER = 2;
    /** Parte de la comida habitual que necesita para crecer quien crece antes. */
    private static final double FERTILITY = 0.75;
    /** Y la que necesita quien anda siempre de campamento en campamento. */
    private static final double ROUGH_LIFE = 1.15;
    private static final int WOODCRAFT = 5;
    private static final int SPOILS = 6;
    private static final int SACK = 20;
    private static final int STALL = 2;

    public final int accentColor;
    /** Explora desde el primer turno. */
    public final UnitType scout;
    /** Tropa temprana. Sale del campamento, como el miliciano. */
    public final UnitType vanguard;
    /** Tropa pesada. */
    public final UnitType heavy;

    Faction(int accentColor, UnitType scout, UnitType vanguard, UnitType heavy) {
        this.accentColor = accentColor;
        this.scout = scout;
        this.vanguard = vanguard;
        this.heavy = heavy;
    }

    /** Si es su tierra de origen: ahi empieza la faccion y ahi se mueve y cultiva mejor. */
    public boolean isHomeland(Tile tile) {
        return switch (this) {
            case SIROCCO -> tile.terrain() == Terrain.DESERT;
            case BLIZZARD -> tile.terrain() == Terrain.TUNDRA || tile.terrain() == Terrain.SNOW;
            case MEADOW -> tile.terrain() == Terrain.GRASSLAND;
            case SAVANNA -> tile.terrain() == Terrain.PLAINS;
            case TAIGA -> tile.feature() == Feature.FOREST;
            case RAIDERS -> tile.relief() == Relief.HILLS;
            case PIGLINS -> tile.feature() == Feature.JUNGLE;
            case ENDERMEN, BARBARIANS, NEUTRAL -> false;
        };
    }

    public boolean hasHomeland() {
        return this != ENDERMEN && this != BARBARIANS && this != NEUTRAL;
    }

    /** Comida que saca la faccion de una casilla: sabe cultivar su terreno de origen aunque sea esteril. */
    public int food(Tile tile) {
        return tile.isPassable() && isHomeland(tile) ? Math.max(HOMELAND_FOOD, tile.soil()) + tile.resource().food : tile.food();
    }

    /** Todas las facciones: en su terreno de origen, entrar en una casilla cuesta siempre 1. A los endermen, 1 menos en cualquiera. */
    public int movementCost(Tile tile) {
        if (this == ENDERMEN) {
            return Math.max(1, tile.movementCost() - 1);
        }
        return isHomeland(tile) ? 1 : tile.movementCost();
    }

    // --- Habilidades ---

    /** Produccion que gana una ciudad por comerciar con lo que explota. @param goods recursos distintos */
    int trade(int goods) {
        return this == SIROCCO ? goods : 0;
    }

    /** Fuerza que ganan las ciudades al defenderse. */
    int cityStrength() {
        return this == BLIZZARD ? STOUT_STRENGTH : 0;
    }

    /** Por cuanto se multiplica lo que reparan cada turno las ciudades y sus murallas. */
    int repair() {
        return this == BLIZZARD ? 2 : 1;
    }

    /** Comida que tiene cada ciudad sin salir de ella: quien vive entre la nieve sabe llenar la despensa. */
    int larder() {
        return this == BLIZZARD ? LARDER : 0;
    }

    /** Comida que le hace falta a una ciudad para crecer. @param usual la que necesitan los demas */
    int foodToGrow(int usual) {
        return switch (this) {
            case MEADOW -> (int) Math.ceil(usual * FERTILITY);
            case RAIDERS -> (int) Math.ceil(usual * ROUGH_LIFE);
            default -> usual;
        };
    }

    /** Si los colonos salen de una ciudad sin que pierda un habitante. */
    boolean isNomadic() {
        return this == SAVANNA;
    }

    /** Fuerza que ganan sus unidades segun la casilla desde la que luchan, ataquen o se defiendan. */
    int strength(Tile tile) {
        return this == TAIGA && tile.feature() == Feature.FOREST ? WOODCRAFT : 0;
    }

    /** Produccion que adelantan sus tropas al saquear una mejora. */
    int spoils() {
        return this == RAIDERS ? SPOILS : 0;
    }

    /** Produccion que adelantan al tomar una ciudad. */
    int sack() {
        return this == RAIDERS ? SACK : 0;
    }

    /** Si sus civiles y exploradores pasan de cualquiera de sus ciudades a cualquier otra como si estuvieran pegadas. */
    boolean throwsPearls() {
        return this == ENDERMEN;
    }

    /** Lo que le cuesta algo que a las demas les costaria tantas esmeraldas. */
    int haggle(int price) {
        return this == PIGLINS ? Math.ceilDiv(price, 2) : price;
    }

    /** Esmeraldas que sacan de cada ciudad y de sus minas quienes saben a quien venderlo todo. @param mines las que tiene en marcha */
    int mint(int mines) {
        return this == PIGLINS ? STALL + mines : 0;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
