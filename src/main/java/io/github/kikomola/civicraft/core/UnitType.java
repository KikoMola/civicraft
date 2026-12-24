package io.github.kikomola.civicraft.core;

import java.util.Locale;

public enum UnitType {
    SETTLER(2, 0, 0, 2),
    /** Mejora casillas del territorio propio. */
    BUILDER(2, 0, 0, 2),
    /** Predica en las ciudades, propias o ajenas. */
    CLERIC(3, 0, 0, 2),
    CAMEL_SCOUT(4, 10, 1, 3),
    /** Lanza bolas de nieve: ataca a distancia y no recibe respuesta. */
    SNOW_GOLEM(3, 10, 2, 3),
    MILITIA(2, 20, 1, 2),
    IRON_GOLEM(2, 35, 1, 2, 0.4, Medium.LAND),
    /** Rompemurallas: su estampido sonico las derriba. */
    WARDEN(2, 30, 1, 2, 1.5, Medium.LAND),
    /** Bombardero: vuela sobre mares y montanas, pero no puede tomar nada. */
    GHAST(4, 25, 2, 3, 0.8, Medium.AIR),
    /** Barca con cofre: lleva a una unidad de tierra. Tan indefensa como un civil. */
    BOAT(4, 0, 0, 2, 0, Medium.SEA),
    /** Barco ligero: escolta y caza barcas con su rayo. */
    GUARDIAN(5, 22, 2, 2, 0.3, Medium.SEA),
    /** Barco pesado: asedia desde el mar y deja a la ciudad con fatiga minera. */
    ELDER_GUARDIAN(3, 35, 3, 2, 0.8, Medium.SEA);

    /** Por donde se mueve. */
    public enum Medium {
        LAND, SEA, AIR
    }

    public final int movement;
    /** Fuerza de combate. Los civiles tienen 0: no atacan y se les captura. */
    public final int strength;
    /** Alcance del ataque en casillas. Con mas de 1 es a distancia. */
    public final int range;
    /** Hasta cuantas casillas ve. */
    public final int sight;
    /** Cuanto de su dano recibe una muralla. Sin armas de asedio, casi nada. */
    public final double siege;
    public final Medium medium;
    /** Si pasa por encima de cualquier terreno. */
    public final boolean flies;
    /** Si es un barco. */
    public final boolean sails;

    UnitType(int movement, int strength, int range, int sight) {
        this(movement, strength, range, sight, 0.2, Medium.LAND);
    }

    UnitType(int movement, int strength, int range, int sight, double siege, Medium medium) {
        this.sight = sight;
        this.siege = siege;
        this.medium = medium;
        this.flies = medium == Medium.AIR;
        this.sails = medium == Medium.SEA;
        this.movement = movement;
        this.strength = strength;
        this.range = range;
    }

    public boolean isCivilian() {
        return strength == 0;
    }

    /** Obras o sermones que puede hacer antes de gastarse. */
    public int charges() {
        return this == BUILDER || this == CLERIC ? 3 : 0;
    }

    /** Si sabe explorar sola. */
    public boolean isScout() {
        return this == CAMEL_SCOUT || this == SNOW_GOLEM || this == BOAT;
    }

    public boolean isRanged() {
        return range > 1;
    }

    /** Si puede llevar a otra unidad a bordo. */
    public boolean isTransport() {
        return this == BOAT;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
