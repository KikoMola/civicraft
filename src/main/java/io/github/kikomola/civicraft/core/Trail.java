package io.github.kikomola.civicraft.core;

import java.util.List;
import java.util.function.IntPredicate;

/** Casillas por las que ha pasado una unidad, incluidas la de salida y la de llegada. */
public record Trail(int unit, List<Integer> path) {
    public Trail {
        path = List.copyOf(path);
    }

    /**
     * Lo que ve de este recorrido quien no maneja la unidad: el tramo final a la vista y el paso anterior, para que
     * salga de la niebla andando.
     *
     * @return {@code null} si no se la ve llegar
     */
    public Trail seenBy(IntPredicate visible) {
        int first = path.size();
        while (first > 0 && visible.test(path.get(first - 1))) {
            first--;
        }
        if (first == path.size()) {
            return null;
        }
        List<Integer> seen = path.subList(Math.max(0, first - 1), path.size());
        return seen.size() < 2 ? null : new Trail(unit, seen);
    }
}
