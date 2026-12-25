package io.github.kikomola.civicraft.core;

import java.util.Locale;

/** Todo lo que puede producir una ciudad. El coste se paga con la produccion de cada turno. */
public enum Project {
    SETTLER(Kind.UNIT, 9, null),
    /** Mejora casillas y se gasta al hacerlo. */
    BUILDER(Kind.UNIT, 10, null),
    /** El explorador de cada faccion. */
    SCOUT(Kind.UNIT, 8, null),
    /** Zona militar: ocupa una casilla y abre la puerta a tropas y edificios de guerra. */
    CAMP(Kind.ZONE, 30, null),
    MILITIA(Kind.UNIT, 12, CAMP),
    /** La tropa temprana de cada faccion. */
    VANGUARD(Kind.UNIT, 13, CAMP),
    BARRACKS(Kind.BUILDING, 24, CAMP),
    /** La tropa pesada de cada faccion. El hierro es para su armadura. */
    HEAVY(Kind.UNIT, 24, BARRACKS, Resource.IRON),
    IRON_GOLEM(Kind.UNIT, 36, BARRACKS, Resource.IRON),
    WARDEN(Kind.UNIT, 36, BARRACKS, Resource.SCULK),
    GHAST(Kind.UNIT, 40, BARRACKS, Resource.GHAST_TEARS),
    /** Zona de mar: saca barcos de una ciudad de interior y le trae comida. */
    HARBOR(Kind.ZONE, 26, null),
    /** Zona de mar en la que se arman los barcos de guerra. Tambien sirve de salida. */
    SHIPYARD(Kind.ZONE, 34, null),
    /** Los barcos solo salen de ciudades con agua al lado, o con puerto o astillero. */
    BOAT(Kind.UNIT, 14, null),
    DOLPHIN(Kind.UNIT, 9, null),
    GUARDIAN(Kind.UNIT, 28, SHIPYARD),
    ELDER_GUARDIAN(Kind.UNIT, 60, SHIPYARD, Resource.PRISMARINE),
    /** Rodean la casilla de la ciudad. Si caen, hay que levantarlas de nuevo. */
    WALLS(Kind.BUILDING, 30, null),
    GRANARY(Kind.BUILDING, 18, null),
    LIBRARY(Kind.BUILDING, 20, null),
    WORKSHOP(Kind.BUILDING, 24, null),
    MARKET(Kind.BUILDING, 28, null),
    /** Convierte a su ciudad a la fe de quien lo levanta y extiende mas lejos la que siga. */
    TEMPLE(Kind.BUILDING, 22, null),
    /** Convierte habitantes de cualquier ciudad y se gasta al hacerlo. */
    CLERIC(Kind.UNIT, 16, TEMPLE),
    ALLAY(Kind.UNIT, 18, null),
    /** El camino a la victoria cientifica. Es una zona a la vista de todos, y quien tome la ciudad se la queda. */
    END_PORTAL(Kind.ZONE, 300, null),
    ENDER_EYES(Kind.BUILDING, 500, END_PORTAL),
    /** Terminarla gana la partida. */
    EXPEDITION(Kind.BUILDING, 800, ENDER_EYES);

    public enum Kind {
        /** Se puede repetir. */
        UNIT,
        /** Una por ciudad, en una casilla que elige el jugador. */
        ZONE,
        /** Uno por ciudad. */
        BUILDING
    }

    /** Como se agrupan en la lista de una ciudad. */
    public enum Theme {
        UNITS, BUILDINGS, ZONES, FEATS;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public final Kind kind;
    public final int cost;
    /** Lo que la ciudad debe tener construido antes, o {@code null}. */
    public final Project requires;
    /** Recurso que el jugador debe estar explotando, o {@link Resource#NONE}. */
    public final Resource resource;

    Project(Kind kind, int cost, Project requires) {
        this(kind, cost, requires, Resource.NONE);
    }

    Project(Kind kind, int cost, Project requires, Resource resource) {
        this.resource = resource;
        this.kind = kind;
        this.cost = cost;
        this.requires = requires;
    }

    /** Unidad que resulta, o {@code null} si no es una unidad. */
    public UnitType unit(Faction faction) {
        return switch (this) {
            case SETTLER -> UnitType.SETTLER;
            case BUILDER -> UnitType.BUILDER;
            case CLERIC -> UnitType.CLERIC;
            case SCOUT -> faction.scout;
            case VANGUARD -> faction.vanguard;
            case HEAVY -> faction.heavy;
            case MILITIA -> UnitType.MILITIA;
            case IRON_GOLEM -> UnitType.IRON_GOLEM;
            case WARDEN -> UnitType.WARDEN;
            case GHAST -> UnitType.GHAST;
            case BOAT -> UnitType.BOAT;
            case DOLPHIN -> UnitType.DOLPHIN;
            case ALLAY -> UnitType.ALLAY;
            case GUARDIAN -> UnitType.GUARDIAN;
            case ELDER_GUARDIAN -> UnitType.ELDER_GUARDIAN;
            default -> null;
        };
    }

    /** Zona dentro de la que se levanta, o {@code null} si va en la propia ciudad. */
    Project zone() {
        return kind == Kind.ZONE ? this : requires == null ? null : requires.zone();
    }

    public Theme theme() {
        return this == END_PORTAL || this == ENDER_EYES || this == EXPEDITION ? Theme.FEATS : switch (kind) {
            case UNIT -> Theme.UNITS;
            case ZONE -> Theme.ZONES;
            case BUILDING -> Theme.BUILDINGS;
        };
    }

    /** Si se puede terminar pagando: ni las zonas ni lo que lleva a la victoria estan en venta. */
    boolean isForSale() {
        return theme() == Theme.UNITS || theme() == Theme.BUILDINGS;
    }

    /** Si es cosa del mar: un barco o donde se hacen. */
    public boolean isNaval() {
        return this == BOAT || isSeagoing() || isMarine();
    }

    /** Si es una zona que va en el agua. */
    public boolean isMarine() {
        return this == HARBOR || this == SHIPYARD;
    }

    /** Si necesita el mar: a esos no les vale un lago. */
    public boolean isSeagoing() {
        return this == DOLPHIN || this == GUARDIAN || this == ELDER_GUARDIAN;
    }

    /** Si es una unidad distinta en cada faccion. */
    public boolean isPeculiar() {
        return this == SCOUT || this == VANGUARD || this == HEAVY;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
