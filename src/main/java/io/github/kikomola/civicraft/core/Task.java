package io.github.kikomola.civicraft.core;

import java.util.Locale;

/**
 * Lo que una unidad puede hacer donde esta.
 *
 * @param kind    mejora de que se trata, o {@code null} si en la casilla no cabe ninguna o no se trata de eso
 * @param problem por que no puede hacerlo ahora, o {@code null} si puede
 */
public record Task(Action action, Improvement.Kind kind, Problem problem) {
    public enum Action {
        BUILD, REPAIR, PILLAGE, PREACH;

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
        ALREADY_THERE,
        /** No hay ninguna ciudad al lado en la que predicar. */
        NO_CITY,
        /** Todos los habitantes de la ciudad siguen ya la fe del jugador. */
        CONVERTED;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }
}
