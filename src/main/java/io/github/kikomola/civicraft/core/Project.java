package io.github.kikomola.civicraft.core;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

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
    WITCH(Kind.UNIT, 24, CAMP),
    BREEZE(Kind.UNIT, 40, BARRACKS),
    EVOKER(Kind.UNIT, 54, BARRACKS),
    /** Zona de mar: saca barcos de una ciudad de interior y le trae comida. */
    HARBOR(Kind.ZONE, 26, null),
    /** Zona de mar en la que se arman los barcos de guerra. Tambien sirve de salida. */
    SHIPYARD(Kind.ZONE, 34, null),
    /** Donde se posan el dragon y los withers: en su casilla y en las que tiene pegadas. */
    ROOST(Kind.ZONE, 120, null),
    DRAGON(Kind.UNIT, 320, ROOST),
    WITHER(Kind.UNIT, 160, ROOST),
    /** Barrios: una ciudad tiene uno por cada tantos habitantes. Rinden mas segun lo que tengan al lado y abren los mejores edificios. */
    CAMPUS(Kind.ZONE, 40, null),
    INDUSTRIAL_QUARTER(Kind.ZONE, 50, null),
    COMMERCIAL_QUARTER(Kind.ZONE, 45, null),
    ARTS_PLAZA(Kind.ZONE, 45, null),
    HOLY_SITE(Kind.ZONE, 40, null),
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
    JUKEBOX(Kind.BUILDING, 20, null),
    // Lo que sube de nivel un edificio o una zona. Va donde el, y no quita lo que habia: lo mejora.
    MILL(Kind.BUILDING, 50, GRANARY),
    GREENHOUSE(Kind.BUILDING, 120, MILL),
    REINFORCED_WALLS(Kind.BUILDING, 70, WALLS),
    OBSIDIAN_WALLS(Kind.BUILDING, 140, REINFORCED_WALLS),
    // Estos van en su barrio.
    ENCHANTING_HALL(Kind.BUILDING, 60, LIBRARY),
    OBSERVATORY(Kind.BUILDING, 140, ENCHANTING_HALL),
    BLAST_FURNACE(Kind.BUILDING, 70, WORKSHOP),
    FACTORY(Kind.BUILDING, 160, BLAST_FURNACE),
    BANK(Kind.BUILDING, 70, MARKET),
    GRAND_BAZAAR(Kind.BUILDING, 150, BANK),
    THEATER(Kind.BUILDING, 65, JUKEBOX),
    MUSEUM(Kind.BUILDING, 140, THEATER),
    /** Las tropas de su ciudad cuestan menos. */
    ARMORY(Kind.BUILDING, 65, BARRACKS),
    /** Las tropas de su ciudad salen mas fuertes. */
    ACADEMY(Kind.BUILDING, 140, ARMORY),
    /** Con uno basta para que todos los barcos de su dueno naveguen mas. */
    LIGHTHOUSE(Kind.BUILDING, 60, HARBOR),
    /** Los barcos de guerra de su ciudad cuestan menos. */
    DRY_DOCK(Kind.BUILDING, 90, SHIPYARD),
    /** Convierte a su ciudad a la fe de quien lo levanta y extiende mas lejos la que siga. */
    TEMPLE(Kind.BUILDING, 22, null),
    /** Los clerigos de su ciudad dan un sermon mas. */
    MONASTERY(Kind.BUILDING, 60, TEMPLE),
    /** La fe de su ciudad llega mas lejos. */
    CATHEDRAL(Kind.BUILDING, 140, MONASTERY),
    /** Convierte habitantes de cualquier ciudad y se gasta al hacerlo. */
    CLERIC(Kind.UNIT, 16, TEMPLE),
    /** Abre una ruta comercial. Cada mercado permite uno. */
    MERCHANT(Kind.UNIT, 20, MARKET),
    ALLAY(Kind.UNIT, 18, null),
    // Las maravillas: solo hay una de cada en toda la partida, y cada una va en su clase de casilla.
    /** Sus constructores hacen una obra mas. */
    DESERT_PYRAMID(Kind.ZONE, 90, null),
    /** Las selvas de sus ciudades dan mas comida. */
    JUNGLE_TEMPLE(Kind.ZONE, 90, null),
    /** Sus barcos navegan mas. */
    OCEAN_MONUMENT(Kind.ZONE, 200, null),
    /** Un hueco mas en su gobierno. */
    WOODLAND_MANSION(Kind.ZONE, 160, null),
    /** Dos chispas, nada mas terminarla. */
    GREAT_LIBRARY(Kind.ZONE, 200, null),
    /** Sus warden cuestan la mitad. */
    ANCIENT_CITY(Kind.ZONE, 220, null),
    /** Sus tropas son mas fuertes. */
    OMINOUS_CHAMBER(Kind.ZONE, 260, null),
    /** Las que luchan cerca de el, mas todavia. */
    NETHERITE_BEACON(Kind.ZONE, 350, null),
    /** El camino a la victoria cientifica. Es una zona a la vista de todos, y quien tome la ciudad se la queda. */
    END_PORTAL(Kind.ZONE, 350, null),
    ENDER_EYES(Kind.BUILDING, 550, END_PORTAL),
    /** Al terminarla sale de viaje, y gana la partida cuando llega. */
    EXPEDITION(Kind.BUILDING, 500, ENDER_EYES),
    /** Le ahorran un turno de viaje. Los prepara cualquier ciudad mientras haya una expedicion en camino. */
    SUPPLIES(Kind.ERRAND, 300, null);

    public enum Kind {
        /** Se puede repetir. */
        UNIT,
        /** Una por ciudad, en una casilla que elige el jugador. */
        ZONE,
        /** Uno por ciudad. */
        BUILDING,
        /** Se puede repetir y no deja nada en la ciudad. */
        ERRAND
    }

    /** Como se agrupan en la lista de una ciudad. */
    public enum Theme {
        UNITS, BUILDINGS, ZONES, WONDERS, FEATS;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private static final Map<Project, Project> NEXT = new EnumMap<>(Project.class);

    static {
        for (Project project : values()) {
            if (project.previous() != null) {
                NEXT.put(project.previous(), project);
            }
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
            case MERCHANT -> UnitType.MERCHANT;
            case SCOUT -> faction.scout;
            case VANGUARD -> faction.vanguard;
            case HEAVY -> faction.heavy;
            case MILITIA -> UnitType.MILITIA;
            case IRON_GOLEM -> UnitType.IRON_GOLEM;
            case WARDEN -> UnitType.WARDEN;
            case GHAST -> UnitType.GHAST;
            case WITCH -> UnitType.WITCH;
            case BREEZE -> UnitType.BREEZE;
            case EVOKER -> UnitType.EVOKER;
            case DRAGON -> UnitType.DRAGON;
            case WITHER -> UnitType.WITHER;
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
        return kind == Kind.ZONE ? this : district() != null ? district() : requires == null ? null : requires.zone();
    }

    /** Barrio que hace falta para levantarlo, y en el que va, o {@code null}. */
    public Project district() {
        return switch (this) {
            case ENCHANTING_HALL, OBSERVATORY -> CAMPUS;
            case BLAST_FURNACE, FACTORY -> INDUSTRIAL_QUARTER;
            case BANK, GRAND_BAZAAR -> COMMERCIAL_QUARTER;
            case THEATER, MUSEUM -> ARTS_PLAZA;
            case MONASTERY, CATHEDRAL -> HOLY_SITE;
            default -> null;
        };
    }

    /** Si es un barrio, de los que cada ciudad tiene un numero limitado. */
    public boolean isDistrict() {
        return switch (this) {
            case CAMPUS, INDUSTRIAL_QUARTER, COMMERCIAL_QUARTER, ARTS_PLAZA, HOLY_SITE -> true;
            default -> false;
        };
    }

    /** Si es de las que solo puede haber una en toda la partida. */
    public boolean isWonder() {
        return switch (this) {
            case DESERT_PYRAMID, JUNGLE_TEMPLE, OCEAN_MONUMENT, WOODLAND_MANSION, GREAT_LIBRARY, ANCIENT_CITY, OMINOUS_CHAMBER, NETHERITE_BEACON -> true;
            default -> false;
        };
    }

    /** Si solo puede haber uno en cada ciudad. */
    boolean isUnique() {
        return kind == Kind.ZONE || kind == Kind.BUILDING;
    }

    /** Si es una tropa, de tierra, de mar o de aire. */
    boolean isTroop() {
        return kind == Kind.UNIT && (zone() == CAMP || zone() == SHIPYARD || zone() == ROOST);
    }

    /** Lo que mejora, que es su nivel anterior, o {@code null} si es el primero. */
    public Project previous() {
        return kind == Kind.BUILDING && requires != CAMP && theme() != Theme.FEATS ? requires : null;
    }

    /** Su nivel siguiente, o {@code null} si es el ultimo. */
    public Project next() {
        return NEXT.get(this);
    }

    /** De 1 en adelante. */
    public int level() {
        return previous() == null ? 1 : 1 + previous().level();
    }

    public Theme theme() {
        return this == END_PORTAL || this == ENDER_EYES || this == EXPEDITION ? Theme.FEATS : isWonder() ? Theme.WONDERS : switch (kind) {
            case UNIT -> Theme.UNITS;
            case ZONE -> Theme.ZONES;
            case BUILDING -> Theme.BUILDINGS;
            case ERRAND -> Theme.FEATS;
        };
    }

    /** Si se puede terminar pagando: ni las zonas, ni las maravillas ni lo que lleva a la victoria estan en venta. */
    boolean isForSale() {
        return theme() == Theme.UNITS || theme() == Theme.BUILDINGS;
    }

    /** Si es cosa del mar: un barco o donde se hacen. */
    public boolean isNaval() {
        return this == BOAT || this == OCEAN_MONUMENT || isSeagoing() || isMarine() || previous() != null && previous().isMarine();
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
