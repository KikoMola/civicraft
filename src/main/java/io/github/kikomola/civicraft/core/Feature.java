package io.github.kikomola.civicraft.core;

import java.util.Locale;

public enum Feature {
    NONE(false),
    FOREST(true),
    JUNGLE(true),
    MARSH(true),
    OASIS(false),
    SEA_ICE(false),
    /** Lo que hay en el End en lugar de agua. */
    VOID(false),
    /** Un portal que lleva a todos los demas. Solo los hay en el End. */
    GATEWAY(false);

    /** Si entrar en la casilla cuesta un punto de movimiento extra. */
    public final boolean rough;

    Feature(boolean rough) {
        this.rough = rough;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
