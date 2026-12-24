package io.github.kikomola.civicraft.core;

import java.util.Locale;

/** Lo que hay de especial en una casilla. */
public enum Resource {
    NONE(0, 0, null, false),
    WHEAT(1, 0, Improvement.Kind.FARM, false),
    PUMPKINS(1, 0, Improvement.Kind.FARM, false),
    PIGS(0, 1, Improvement.Kind.PASTURE, false),
    COWS(1, 0, Improvement.Kind.PASTURE, false),
    SHEEP(0, 1, Improvement.Kind.PASTURE, false),
    CHICKENS(1, 0, Improvement.Kind.PASTURE, false),
    FISH(2, 0, Improvement.Kind.PLATFORM, false),
    IRON(0, 1, Improvement.Kind.MINE, true),
    SCULK(0, 1, Improvement.Kind.MINE, true),
    GHAST_TEARS(0, 1, Improvement.Kind.MINE, true),
    /** En la costa: con ella se atrae a los guardianes ancianos. */
    PRISMARINE(0, 1, Improvement.Kind.PLATFORM, true);

    /** Comida y produccion que suma a su casilla, este mejorada o no. */
    public final int food;
    public final int production;
    /** Mejora que lo explota, o {@code null}. */
    public final Improvement.Kind improvement;
    /** Si hace falta para formar alguna tropa. Solo cuenta mientras se explota. */
    public final boolean strategic;

    Resource(int food, int production, Improvement.Kind improvement, boolean strategic) {
        this.food = food;
        this.production = production;
        this.improvement = improvement;
        this.strategic = strategic;
    }

    /** Si son animales que pastan. */
    public boolean isLivestock() {
        return improvement == Improvement.Kind.PASTURE;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
