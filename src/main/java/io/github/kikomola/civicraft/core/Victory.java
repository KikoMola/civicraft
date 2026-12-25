package io.github.kikomola.civicraft.core;

import java.util.Locale;

/** Maneras de ganar la partida. */
public enum Victory {
    /** Dominar las capitales de todos, la propia incluida. */
    MILITARY,
    /** Que la expedicion llegue al End. */
    SCIENTIFIC,
    /** Que todos los pueblos sigan la misma fe. */
    RELIGIOUS;

    /** Lo que hay que construir para la victoria cientifica, por orden. */
    private static final Project[] RACE = {Project.END_PORTAL, Project.ENDER_EYES, Project.EXPEDITION};
    /** Pasos hasta la victoria cientifica: la tecnologia, lo que permite construir y que la expedicion llegue. */
    public static final int STEPS = 1 + RACE.length + 1;
    /** Los que lleva dados quien tiene una expedicion de camino. */
    public static final int LAUNCHED = STEPS - 1;

    /** Como ha acabado la partida. @param turn turno en el que se gano */
    public record Outcome(int winner, Victory victory, int turn) {
    }

    /** Quien ha ganado en un estado real, o {@code null} si nadie todavia. */
    static Outcome reached(GameState state, int players) {
        for (int player = 0; player < players; player++) {
            if (steps(player, state) == STEPS) {
                return new Outcome(player, SCIENTIFIC, state.turn());
            }
        }
        for (int player = 0; player < players; player++) {
            if (dominates(player, state, players)) {
                return new Outcome(player, MILITARY, state.turn());
            }
        }
        for (int player = 0; player < players; player++) {
            if (unites(player, state, players)) {
                return new Outcome(player, RELIGIOUS, state.turn());
            }
        }
        return null;
    }

    /** Por cada cuantos jugadores se perdona a uno: en las partidas grandes no hace falta ir a por el ultimo. */
    private static final int SPARED = 4;

    /** Capitales que hacen falta para la victoria militar. */
    public static int capitals(int players) {
        return players - players / SPARED;
    }

    /** Pueblos que tienen que seguir una fe para la victoria religiosa. @param alive los que quedan */
    public static int flocks(int alive) {
        return alive - alive / SPARED;
    }

    /** Si un jugador tiene las capitales que hacen falta, y entre ellas la suya. Quien nunca fundo una cuenta cuando ya no le queda nada. */
    private static boolean dominates(int player, GameState state, int players) {
        if (players < 2 || !state.isAlive(player) || state.capital(player) != null && state.capital(player).owner() != player) {
            return false;
        }
        int held = 0;
        for (int other = 0; other < players; other++) {
            City capital = state.capital(other);
            held += (capital == null ? other == player || !state.isAlive(other) : capital.owner() == player) ? 1 : 0;
        }
        return held >= capitals(players);
    }

    /** Si la fe de un jugador es la de los pueblos que hacen falta, y entre ellos el suyo. Sin ciudades no se sigue ninguna. */
    private static boolean unites(int player, GameState state, int players) {
        if (players < 2 || !state.isAlive(player) || state.religionOf(player) != player) {
            return false;
        }
        int alive = 0;
        int faithful = 0;
        for (int other = 0; other < players; other++) {
            if (state.isAlive(other)) {
                alive++;
                faithful += state.religionOf(other) == player ? 1 : 0;
            }
        }
        return faithful >= flocks(alive);
    }

    /**
     * Pasos dados hacia la victoria cientifica, de 0 a {@link #STEPS}. Sin la tecnologia no cuenta lo que se haya
     * conquistado hecho, y todo tiene que estar en la misma ciudad.
     */
    static int steps(int player, GameState state) {
        if (!state.research(player).has(Technology.STRONGHOLDS)) {
            return 0;
        }
        int best = 0;
        for (City city : state.cities()) {
            int built = 0;
            while (city.owner() == player && built < RACE.length && city.industry().has(RACE[built])) {
                built++;
            }
            best = Math.max(best, built == RACE.length && city.industry().hasArrived() ? built + 1 : built);
        }
        return 1 + best;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
