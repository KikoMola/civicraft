package io.github.kikomola.civicraft.core;

import java.util.Locale;

/**
 * Lo que una unidad puede hacer con la casilla que pisa.
 *
 * @param kind    mejora de que se trata, o {@code null} si en la casilla no cabe ninguna
 * @param problem por que no puede hacerlo ahora, o {@code null} si puede
 */
public record Task(Action action, Improvement.Kind kind, Problem problem) {
    public enum Action {
        BUILD, REPAIR, PILLAGE;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public enum Problem {
        /** Ya ha gastado el turno. */
        NO_MOVES,
        /** Solo se construye en el territorio de las ciudades propias. */
        NOT_OUR_LAND,
        /** Ni el terreno ni sus recursos admiten una mejora, o ahi hay una ciudad o una zona. */
        UNSUITABLE,
        /** Cabe una mejora, pero el jugador no sabe hacerla. */
        MISSING_TECHNOLOGY,
        ALREADY_THERE;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }
}
