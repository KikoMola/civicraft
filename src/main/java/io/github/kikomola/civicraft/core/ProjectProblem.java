package io.github.kikomola.civicraft.core;

import java.util.Locale;

/** Motivo por el que una ciudad no puede empezar un proyecto. */
public enum ProjectProblem {
    /** El jugador aun no sabe hacerlo. */
    MISSING_TECHNOLOGY,
    /** Se le ocurrira con una idea que aun no ha descubierto. */
    MISSING_IDEA,
    /** Un barco no tiene por donde salir de la ciudad. */
    NO_WATER,
    /** No tiene en su territorio una casilla de costa en la que quepa. */
    NO_COAST,
    /** Falta el proyecto del que depende. */
    MISSING_REQUIREMENT,
    /** Falta el barrio en el que va. */
    MISSING_DISTRICT,
    /** La ciudad ya tiene todos los barrios que permiten sus habitantes. */
    TOO_FEW_CITIZENS,
    /** No queda en su territorio una casilla en la que quepa. */
    NO_SITE,
    /** El jugador no explota el recurso que pide. */
    MISSING_RESOURCE,
    /** Ya esta construido o en la cola y solo puede haber uno. */
    ALREADY_THERE,
    /** Es una maravilla y ya la ha terminado alguien. */
    TAKEN,
    /** Es una maravilla y ya la esta levantando otra ciudad propia. */
    ELSEWHERE,
    /** El jugador ya tiene, o ha encargado, todas las que puede. */
    ENOUGH,
    /** No hay ninguna expedicion de camino a la que ayudar. */
    NOT_TRAVELLING,
    /** Un colono se lleva un habitante y la ciudad solo tiene uno. */
    TOO_SMALL,
    QUEUE_FULL;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
