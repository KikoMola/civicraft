package io.github.kikomola.civicraft.core;

import java.util.Locale;

/** Motivo por el que una ciudad no puede empezar un proyecto. */
public enum ProjectProblem {
    /** El jugador aun no sabe hacerlo. */
    MISSING_TECHNOLOGY,
    /** Un barco no tiene por donde salir de la ciudad. */
    NO_WATER,
    /** No tiene en su territorio una casilla de costa en la que quepa. */
    NO_COAST,
    /** Falta el proyecto del que depende. */
    MISSING_REQUIREMENT,
    /** El jugador no explota el recurso que pide. */
    MISSING_RESOURCE,
    /** Ya esta construido o en la cola y solo puede haber uno. */
    ALREADY_THERE,
    /** Un colono se lleva un habitante y la ciudad solo tiene uno. */
    TOO_SMALL,
    QUEUE_FULL;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
