package io.github.kikomola.civicraft.core;

import java.util.Locale;

/**
 * Facciones jugables. Todas comparten el arbol de tecnologias y las ventajas en su terreno de origen; las distinguen una
 * habilidad y tres tropas propias.
 */
public enum Faction {
    /** Aldeanos del desierto. Comercian: cada ciudad produce mas cuantos mas recursos distintos explota. */
    SIROCCO(0xE8A33D, UnitType.CAMEL_SCOUT, UnitType.CAT, UnitType.SNIFFER),
    /** Aldeanos de la nieve. En casa son muy duros: sus ciudades se defienden mejor y se reparan antes. */
    BLIZZARD(0x5FB8E8, UnitType.SNOW_GOLEM, UnitType.GOAT, UnitType.POLAR_BEAR);

    private static final int HOMELAND_FOOD = 2;
    private static final int STOUT_STRENGTH = 5;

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

    /** Terrenos de origen: ahi empieza la faccion y ahi se mueve y cultiva mejor. */
    public boolean isHomeland(Terrain terrain) {
        return switch (this) {
            case SIROCCO -> terrain == Terrain.DESERT;
            case BLIZZARD -> terrain == Terrain.TUNDRA || terrain == Terrain.SNOW;
        };
    }

    /** Comida que saca la faccion de una casilla: sabe cultivar su terreno de origen aunque sea esteril. */
    public int food(Tile tile) {
        return tile.isPassable() && isHomeland(tile.terrain()) ? Math.max(HOMELAND_FOOD, tile.soil()) + tile.resource().food : tile.food();
    }

    /** Todas las facciones: en su terreno de origen, entrar en una casilla cuesta siempre 1. */
    public int movementCost(Tile tile) {
        return isHomeland(tile.terrain()) ? 1 : tile.movementCost();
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

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
