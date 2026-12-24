package io.github.kikomola.civicraft.core;

import java.util.List;

/** Casillas por las que ha pasado una unidad que se mueve sola, incluidas la de salida y la de llegada. */
public record Trail(int unit, List<Integer> path) {
    public Trail {
        path = List.copyOf(path);
    }
}
