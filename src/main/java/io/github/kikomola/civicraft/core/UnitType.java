package io.github.kikomola.civicraft.core;

import java.util.Locale;

public enum UnitType {
    SETTLER(2, 0, 0),
    CAMEL_SCOUT(4, 10, 1),
    /** Lanza bolas de nieve: ataca a distancia y no recibe respuesta. */
    SNOW_GOLEM(3, 10, 2),
    MILITIA(2, 20, 1),
    IRON_GOLEM(2, 35, 1);

    public final int movement;
    /** Fuerza de combate. Los civiles tienen 0: no atacan y se les captura. */
    public final int strength;
    /** Alcance del ataque en casillas. Con mas de 1 es a distancia. */
    public final int range;

    UnitType(int movement, int strength, int range) {
        this.movement = movement;
        this.strength = strength;
        this.range = range;
    }

    public boolean isCivilian() {
        return strength == 0;
    }

    public boolean isRanged() {
        return range > 1;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
