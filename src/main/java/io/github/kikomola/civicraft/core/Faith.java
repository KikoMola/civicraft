package io.github.kikomola.civicraft.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.ToIntFunction;

/**
 * En que creen los habitantes de una ciudad. Cada jugador tiene su fe, que se identifica por el. Inmutable.
 *
 * @param followers habitantes que siguen la fe de cada jugador, por orden; los que falten no siguen ninguna
 */
public record Faith(List<Integer> followers) {
    public static final Faith NONE = new Faith(List.of());
    /** A cuantos convierte un clerigo cada vez, como mucho. */
    static final int SERMON = 3;
    /** A que distancia se le oye. */
    static final int EARSHOT = 2;
    /** Cada cuantos turnos se contagia la fe entre ciudades. */
    public static final int SPREAD_TURNS = 5;
    /** Hasta donde llega la influencia de una ciudad, en casillas. */
    static final int REACH = 8;
    /** La de una con catedral. */
    static final int CATHEDRAL_REACH = 16;
    private static final int TEMPLE_INFLUENCE = 3;

    public Faith {
        followers = List.copyOf(followers);
    }

    /** Todos los habitantes en una sola fe. */
    static Faith united(int player, int population) {
        return NONE.with(player, population);
    }

    public int of(int player) {
        return player >= 0 && player < followers.size() ? followers.get(player) : 0;
    }

    int total() {
        return followers.stream().mapToInt(Integer::intValue).sum();
    }

    /** La fe de mas de la mitad de los habitantes, o -1 si no hay ninguna. */
    int main(int population) {
        for (int player = 0; player < followers.size(); player++) {
            if (2 * of(player) > population) {
                return player;
            }
        }
        return -1;
    }

    private Faith with(int player, int count) {
        List<Integer> next = new ArrayList<>(followers);
        while (next.size() <= player) {
            next.add(0);
        }
        next.set(player, count);
        return new Faith(next);
    }

    /** La fe de quienes quedan si se marchan habitantes: antes, los de las creencias con menos seguidores. */
    Faith within(int population) {
        Faith left = this;
        while (left.total() > population) {
            int fewest = -1;
            for (int player = 0; player < followers.size(); player++) {
                if (left.of(player) > 0 && (fewest < 0 || left.of(player) < left.of(fewest))) {
                    fewest = player;
                }
            }
            left = left.with(fewest, left.of(fewest) - 1);
        }
        return left;
    }

    /** Tras convertir a unos cuantos habitantes: antes a los que no creen en nada y luego a los de la fe mas extendida. */
    Faith converting(int player, int count, int population) {
        Faith next = this;
        for (int i = 0; i < count && next.of(player) < population; i++) {
            if (next.total() == population) {
                int largest = -1;
                for (int other = 0; other < next.followers.size(); other++) {
                    if (other != player && next.of(other) > 0 && (largest < 0 || next.of(other) > next.of(largest))) {
                        largest = other;
                    }
                }
                next = next.with(largest, next.of(largest) - 1);
            }
            next = next.with(player, next.of(player) + 1);
        }
        return next;
    }

    /** La fe que mas influye en una ciudad, contando la suya, o -1 si no hay o hay empate. @param creed la que se predica desde cada una */
    static int strongestAround(City city, List<City> cities, ToIntFunction<City> creed, HexGrid grid) {
        int[] creeds = cities.stream().mapToInt(creed).toArray();
        int[] influence = new int[1 + Arrays.stream(creeds).max().orElse(-1)];
        for (int i = 0; i < creeds.length; i++) {
            City other = cities.get(i);
            if (creeds[i] >= 0 && grid.distance(city.tile(), other.tile()) <= (other.industry().has(Project.CATHEDRAL) ? CATHEDRAL_REACH : REACH)) {
                influence[creeds[i]] += other.industry().has(Project.TEMPLE) ? TEMPLE_INFLUENCE : 1;
            }
        }
        int best = -1;
        boolean tied = false;
        for (int player = 0; player < influence.length; player++) {
            if (influence[player] > 0 && (best < 0 || influence[player] >= influence[best])) {
                tied = best >= 0 && influence[player] == influence[best];
                best = player;
            }
        }
        return tied ? -1 : best;
    }
}
