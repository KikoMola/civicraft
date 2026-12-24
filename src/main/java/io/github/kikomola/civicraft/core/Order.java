package io.github.kikomola.civicraft.core;

/** Que hace una unidad cuando no se mueve. */
public enum Order {
    /** Espera instrucciones: cuenta como pendiente mientras le queden movimientos. */
    NONE,
    /** Ya ha terminado por este turno. */
    SKIP,
    /** Duerme hasta que el jugador la despierte. */
    SLEEP
}
