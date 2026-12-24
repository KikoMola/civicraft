package io.github.kikomola.civicraft.core;

import java.util.Locale;

/** Todo lo que puede producir una ciudad. El coste se paga con la produccion de cada turno. */
public enum Project {
    SETTLER(Kind.UNIT, 9, null),
    /** La unidad propia de cada faccion. */
    SCOUT(Kind.UNIT, 8, null),
    /** Zona militar: ocupa una casilla y abre la puerta a tropas y edificios de guerra. */
    CAMP(Kind.ZONE, 30, null),
    MILITIA(Kind.UNIT, 12, CAMP),
    BARRACKS(Kind.BUILDING, 24, CAMP),
    IRON_GOLEM(Kind.UNIT, 24, BARRACKS),
    WARDEN(Kind.UNIT, 36, BARRACKS),
    GHAST(Kind.UNIT, 40, BARRACKS),
    /** Rodean la casilla de la ciudad. Si caen, hay que levantarlas de nuevo. */
    WALLS(Kind.BUILDING, 30, null),
    GRANARY(Kind.BUILDING, 18, null),
    WORKSHOP(Kind.BUILDING, 24, null);

    public enum Kind {
        /** Se puede repetir. */
        UNIT,
        /** Una por ciudad, en una casilla que elige el jugador. */
        ZONE,
        /** Uno por ciudad. */
        BUILDING
    }

    public final Kind kind;
    public final int cost;
    /** Lo que la ciudad debe tener construido antes, o {@code null}. */
    public final Project requires;

    Project(Kind kind, int cost, Project requires) {
        this.kind = kind;
        this.cost = cost;
        this.requires = requires;
    }

    /** Unidad que resulta, o {@code null} si no es una unidad. */
    public UnitType unit(Faction faction) {
        return switch (this) {
            case SETTLER -> UnitType.SETTLER;
            case SCOUT -> faction.uniqueUnit;
            case MILITIA -> UnitType.MILITIA;
            case IRON_GOLEM -> UnitType.IRON_GOLEM;
            case WARDEN -> UnitType.WARDEN;
            case GHAST -> UnitType.GHAST;
            default -> null;
        };
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
