package io.github.kikomola.civicraft.core;

import java.util.Locale;

public enum UnitType {
    SETTLER(2),
    CAMEL_SCOUT(4),
    SNOW_GOLEM(3),
    MILITIA(2),
    IRON_GOLEM(2);

    public final int movement;

    UnitType(int movement) {
        this.movement = movement;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
