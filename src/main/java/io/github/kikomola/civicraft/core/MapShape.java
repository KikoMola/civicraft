package io.github.kikomola.civicraft.core;

import java.util.Locale;

public enum MapShape {
    CONTINENTS(0.40),
    PANGAEA(0.40),
    ARCHIPELAGO(0.32),
    INLAND_SEA(0.58);

    /** Fraccion de casillas (sin contar los polos) que son tierra. */
    public final double landFraction;

    MapShape(double landFraction) {
        this.landFraction = landFraction;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
