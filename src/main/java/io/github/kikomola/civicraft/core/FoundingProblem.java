package io.github.kikomola.civicraft.core;

import java.util.Locale;

/** Motivo por el que un colono no puede fundar donde esta. */
public enum FoundingProblem {
    /** Ya ha gastado el turno. */
    NO_MOVES,
    /** Hay otra ciudad a menos de {@link GameState#CITY_SPACING} casillas. */
    TOO_CLOSE,
    /** La casilla es de otro jugador. */
    FOREIGN_LAND,
    /** Hay un portal: tiene que quedar libre para que lo crucen todos. */
    GATEWAY;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
