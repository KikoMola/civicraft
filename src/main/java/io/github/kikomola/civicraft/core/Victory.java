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
    /** Pasos hasta la victoria cientifica: la tecnologia y lo que permite construir. */
    public static final int STEPS = 1 + RACE.length;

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

    /** Si un jugador tiene todas las capitales. A quien nunca fundo una hay que haberlo eliminado. */
    private static boolean dominates(int player, GameState state, int players) {
        if (players < 2 || !state.isAlive(player)) {
            return false;
        }
        for (int other = 0; other < players; other++) {
            City capital = state.capital(other);
            if (capital == null ? other != player && state.isAlive(other) : capital.owner() != player) {
                return false;
            }
        }
        return true;
    }

    /** Si la fe de un jugador es la de todos los pueblos que quedan. Quien no tiene ciudades no sigue ninguna. */
    private static boolean unites(int player, GameState state, int players) {
        if (players < 2 || !state.isAlive(player)) {
            return false;
        }
        for (int other = 0; other < players; other++) {
            if (state.isAlive(other) && state.religionOf(other) != player) {
                return false;
            }
        }
        return true;
    }

    /**
     * Pasos dados hacia la victoria cientifica, de 0 a {@link #STEPS}. Sin la tecnologia no cuenta lo que se haya
     * conquistado hecho, y todo tiene que estar en la misma ciudad.
     */
    static int steps(int player, GameState state) {
        if (!state.research(player).has(Technology.THE_END)) {
            return 0;
        }
        int best = 0;
        for (City city : state.cities()) {
            int built = 0;
            while (city.owner() == player && built < RACE.length && city.industry().has(RACE[built])) {
                built++;
            }
            best = Math.max(best, built);
        }
        return 1 + best;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
