package io.github.kikomola.civicraft.core;

import java.util.Locale;

public enum UnitType {
    SETTLER(2, 0, 0, 2),
    /** Mejora casillas del territorio propio. */
    BUILDER(2, 0, 0, 2),
    CAMEL_SCOUT(4, 10, 1, 3),
    /** Lanza bolas de nieve: ataca a distancia y no recibe respuesta. */
    SNOW_GOLEM(3, 10, 2, 3),
    MILITIA(2, 20, 1, 2),
    IRON_GOLEM(2, 35, 1, 2),
    /** Rompemurallas: su estampido sonico las derriba. */
    WARDEN(2, 30, 1, 2, 1.5, false),
    /** Bombardero: vuela sobre mares y montanas, pero no puede tomar nada. */
    GHAST(4, 25, 2, 3, 0.8, true);

    public final int movement;
    /** Fuerza de combate. Los civiles tienen 0: no atacan y se les captura. */
    public final int strength;
    /** Alcance del ataque en casillas. Con mas de 1 es a distancia. */
    public final int range;
    /** Hasta cuantas casillas ve. */
    public final int sight;
    /** Cuanto de su dano recibe una muralla. Sin armas de asedio, casi nada. */
    public final double siege;
    /** Si pasa por encima de cualquier terreno. */
    public final boolean flies;

    UnitType(int movement, int strength, int range, int sight) {
        this(movement, strength, range, sight, 0.2, false);
    }

    UnitType(int movement, int strength, int range, int sight, double siege, boolean flies) {
        this.sight = sight;
        this.siege = siege;
        this.flies = flies;
        this.movement = movement;
        this.strength = strength;
        this.range = range;
    }

    public boolean isCivilian() {
        return strength == 0;
    }

    /** Obras que puede hacer antes de gastarse. */
    public int charges() {
        return this == BUILDER ? 3 : 0;
    }

    /** Si sabe explorar sola. */
    public boolean isScout() {
        return this == CAMEL_SCOUT || this == SNOW_GOLEM;
    }

    public boolean isRanged() {
        return range > 1;
    }

    /** Si puede estar en una casilla con ese terreno. */
    public boolean canEnter(Tile tile) {
        return flies ? tile.terrain() != Terrain.POLAR_ICE : tile.isPassable();
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
