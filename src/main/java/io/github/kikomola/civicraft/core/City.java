package io.github.kikomola.civicraft.core;

import java.util.Comparator;
import java.util.List;

/**
 * Ciudad. Se identifica por su casilla.
 *
 * @param name      posicion en la lista de nombres de su faccion
 * @param food      comida guardada para el proximo habitante
 * @param territory casillas propias, incluida la del centro
 */
public record City(int owner, int name, int tile, int population, int food, List<Integer> territory) {
    /** Comida que consume cada habitante por turno. */
    public static final int UPKEEP = 2;
    /** Comida minima de la casilla central, sea cual sea su terreno. */
    private static final int CENTER_FOOD = 2;

    public City {
        territory = List.copyOf(territory);
    }

    /** Casillas en las que trabajan los habitantes: una por cabeza, siempre las que mas comida dan. */
    public List<Integer> worked(BoardMap map, Faction faction) {
        return territory.stream()
                .filter(t -> t != tile && faction.food(map.tile(t)) > 0)
                .sorted(Comparator.<Integer>comparingInt(t -> -faction.food(map.tile(t))).thenComparingInt(t -> t))
                .limit(population)
                .toList();
    }

    /** Comida que sobra cada turno tras alimentar a los habitantes. Sin excedente, la ciudad deja de crecer. */
    public int surplus(BoardMap map, Faction faction) {
        int income = Math.max(CENTER_FOOD, faction.food(map.tile(tile).cleared()));
        for (int t : worked(map, faction)) {
            income += faction.food(map.tile(t));
        }
        return Math.max(0, income - UPKEEP * population);
    }

    /** Comida necesaria para que nazca el siguiente habitante. */
    public int foodToGrow() {
        return 6 + 4 * population;
    }

    /** Turnos que faltan para crecer, o -1 si esta estancada. */
    public int turnsToGrow(BoardMap map, Faction faction) {
        int surplus = surplus(map, faction);
        return surplus == 0 ? -1 : Math.max(1, Math.ceilDiv(foodToGrow() - food, surplus));
    }
}
