package io.github.kikomola.civicraft.core;

import java.util.BitSet;

/**
 * Lo que un jugador alcanza a ver del tablero. Los conjuntos llevan los indices de las casillas y no deben
 * modificarse una vez creada la niebla.
 *
 * @param explored casillas cuyo terreno conoce, o {@code null} si las conoce todas
 * @param visible  casillas que ve ahora mismo, o {@code null} si las ve todas
 */
public record Fog(BitSet explored, BitSet visible) {
    /** Sin niebla: el estado completo que maneja el servidor. */
    public static final Fog CLEAR = new Fog(null, null);

    public boolean isExplored(int tile) {
        return explored == null || explored.get(tile);
    }

    public boolean isVisible(int tile) {
        return visible == null || visible.get(tile);
    }
}
