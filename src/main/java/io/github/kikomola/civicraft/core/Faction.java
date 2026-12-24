package io.github.kikomola.civicraft.core;

import java.util.Locale;

/** Facciones jugables. Cada una nace de los aldeanos de un bioma. */
public enum Faction {
    /** Aldeanos del desierto. */
    SIROCCO(0xE8A33D, UnitType.CAMEL_SCOUT),
    /** Aldeanos de la nieve. */
    BLIZZARD(0x5FB8E8, UnitType.SNOW_GOLEM);

    private static final int HOMELAND_FOOD = 2;

    public final int accentColor;
    public final UnitType uniqueUnit;

    Faction(int accentColor, UnitType uniqueUnit) {
        this.accentColor = accentColor;
        this.uniqueUnit = uniqueUnit;
    }

    /** Terrenos de origen: ahi empieza la faccion y ahi se aplica su habilidad. */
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

    /** Habilidad de ambas facciones: en su terreno de origen, entrar en una casilla cuesta siempre 1. */
    public int movementCost(Tile tile) {
        return isHomeland(tile.terrain()) ? 1 : tile.movementCost();
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
