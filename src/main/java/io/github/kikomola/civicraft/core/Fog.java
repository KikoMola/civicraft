package io.github.kikomola.civicraft.core;

import java.util.BitSet;
import java.util.Map;

/**
 * Lo que un jugador alcanza a ver del tablero. Los conjuntos llevan los indices de las casillas y no deben
 * modificarse una vez creada la niebla.
 *
 * @param explored casillas cuyo terreno conoce, o {@code null} si las conoce todas
 * @param visible  casillas que ve ahora mismo, o {@code null} si las ve todas
 * @param wonders  las maravillas terminadas, con su dueno: de esas se entera todo el mundo, esten donde esten
 */
public record Fog(BitSet explored, BitSet visible, Map<Project, Integer> wonders) {
    /** Sin niebla: el estado completo que maneja el servidor. */
    public static final Fog CLEAR = new Fog(null, null, Map.of());

    public Fog {
        wonders = Map.copyOf(wonders);
    }

    public boolean isExplored(int tile) {
        return explored == null || explored.get(tile);
    }

    public boolean isVisible(int tile) {
        return visible == null || visible.get(tile);
    }
}
