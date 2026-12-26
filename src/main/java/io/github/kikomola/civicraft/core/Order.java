package io.github.kikomola.civicraft.core;

/** Que hace una unidad cuando no se mueve. */
public enum Order {
    /** Espera instrucciones: cuenta como pendiente mientras le queden movimientos. */
    NONE,
    /** Ya ha terminado por este turno. */
    SKIP,
    /** Duerme hasta que el jugador la despierte. */
    SLEEP,
    /** Explora sola cada turno hasta que no le quede nada que descubrir. */
    EXPLORE,
    /** Va cada turno hacia una casilla hasta llegar. */
    TRAVEL,
    /** Va y viene por una ruta comercial hasta que se corte. */
    TRADE
}
