package io.github.kikomola.civicraft.core;

import java.util.Locale;

/**
 * Las ciudades-estado: una sola ciudad cada una, que no crece ni gana partidas. No las lleva nadie; ver {@link CityStates}. Cada
 * una vive de un oficio, y hay dos de cada.
 */
public enum CityState {
    YUNQUERA(Trade.SMITHS),
    TINTAL(Trade.SCHOLARS),
    VISPERAS(Trade.PRIESTS),
    ESPIGAL(Trade.FARMERS),
    PORTULANO(Trade.MAPMAKERS),
    SILLARES(Trade.MASONS),
    FRAGUAL(Trade.SMITHS),
    LEGAJO(Trade.SCHOLARS),
    MAITINES(Trade.PRIESTS),
    TROJES(Trade.FARMERS),
    ASTROLABIO(Trade.MAPMAKERS),
    CANTERAL(Trade.MASONS);

    /** De lo que vive una de ellas, y el edificio que tiene por eso desde el primer turno. */
    public enum Trade {
        SMITHS(Project.WORKSHOP),
        SCHOLARS(Project.LIBRARY),
        PRIESTS(Project.TEMPLE),
        FARMERS(Project.GRANARY),
        MAPMAKERS(Project.MARKET),
        MASONS(Project.REINFORCED_WALLS);

        public final Project building;

        Trade(Project building) {
            this.building = building;
        }

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** Cuantas hay en una partida. */
    public enum Share {
        NONE(0),
        /** Una por jugador. */
        ONE(1),
        /** El doble, si caben. */
        TWO(2);

        private final int each;

        Share(int each) {
            this.each = each;
        }

        /** Las que se procura poner con tantos jugadores. */
        int count(int players) {
            return Math.min(players * each, CityState.values().length);
        }

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** El dueno de la primera: detras de los barbaros. */
    private static final int FIRST = Barbarians.OWNER + 1;

    public final Trade trade;

    CityState(Trade trade) {
        this.trade = trade;
    }

    /** El numero con el que figura como duena de su ciudad y de sus tropas. */
    public int owner() {
        return FIRST + ordinal();
    }

    /** Si ese dueno es una ciudad-estado. */
    public static boolean is(int owner) {
        return owner >= FIRST && owner < FIRST + values().length;
    }

    /** La que figura con ese numero, o {@code null} si es de otro. */
    public static CityState of(int owner) {
        return is(owner) ? values()[owner - FIRST] : null;
    }

    /** El pueblo al que se parece la gente que vive en una casilla: de el salen sus casas y sus trajes. */
    public static Faction kin(BoardMap map, int tile) {
        return switch (map.world()) {
            case NETHER -> Faction.PIGLINS;
            case END -> Faction.ENDERMEN;
            case OVERWORLD -> switch (map.tile(tile).terrain()) {
                case DESERT -> Faction.SIROCCO;
                case TUNDRA, SNOW -> Faction.BLIZZARD;
                case PLAINS -> Faction.SAVANNA;
                default -> map.tile(tile).feature() == Feature.FOREST ? Faction.TAIGA : Faction.MEADOW;
            };
        };
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
