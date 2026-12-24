package io.github.kikomola.civicraft.core;

import java.util.Locale;

/**
 * El mundo en el que se juega. Todos tienen los mismos terrenos, recursos y unidades, y rinden lo mismo: lo que cambia es de
 * que estan hechos, como se llaman, como se reparten por el mapa y alguna regla propia.
 */
public enum World {
    OVERWORLD,
    /** En lugar de agua hay lava, que quema a quien duerme a su lado. Sin sol, el clima no depende de la latitud. */
    NETHER,
    /** Islas sobre el vacio: no hay mares ni barcos, y de una a otra se cruza volando o por los portales. */
    END;

    /** Vida que pierde quien acaba el turno junto a la lava, y la que siempre le deja. */
    static final int SCORCH = 10;
    /** Los puntos de movimiento que merece la pena gastar para no pisar una casilla junto a la lava. */
    static final int DETOUR = 1;

    /** Si sus mares, sus costas y sus lagos son de lava. */
    public boolean isMolten() {
        return this == NETHER;
    }

    /** Si los terrenos se reparten en franjas, del frio de los polos al calor del ecuador. */
    boolean hasClimate() {
        return this == OVERWORLD;
    }

    /** Si entre sus tierras hay agua, o lava, por la que navegar. */
    public boolean hasSeas() {
        return this != END;
    }

    /** Si hay portales que llevan de unos a otros. */
    public boolean hasGateways() {
        return this == END;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
