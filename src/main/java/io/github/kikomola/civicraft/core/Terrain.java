package io.github.kikomola.civicraft.core;

import java.util.Locale;

public enum Terrain {
    OCEAN(true),
    COAST(true),
    LAKE(true),
    POLAR_ICE(false),
    GRASSLAND(false),
    PLAINS(false),
    DESERT(false),
    TUNDRA(false),
    SNOW(false);

    public final boolean water;

    Terrain(boolean water) {
        this.water = water;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
