package io.github.kikomola.civicraft.core;

import java.util.Locale;

public enum Terrain {
    OCEAN(0x2B4C9B, true),
    COAST(0x4C8FD0, true),
    LAKE(0x5AA3DC, true),
    POLAR_ICE(0xE4F1FA, false),
    GRASSLAND(0x6FA63C, false),
    PLAINS(0xB9B04C, false),
    DESERT(0xE3D29A, false),
    TUNDRA(0x8A8468, false),
    SNOW(0xF4F8FA, false);

    /** Color en los minimapas. */
    public final int color;
    public final boolean water;

    Terrain(int color, boolean water) {
        this.color = color;
        this.water = water;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
