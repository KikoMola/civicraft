package io.github.kikomola.civicraft.core;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;

/**
 * Lo que un jugador sabe de la partida: que ve, que ha explorado y como eran las ciudades la ultima vez que
 * las vio. Inmutable, como {@link GameState}.
 */
public record Knowledge(BitSet explored, BitSet visible, List<City> cities) {
    public static final Knowledge NONE = new Knowledge(new BitSet(), new BitSet(), List.of());

    public Knowledge {
        cities = List.copyOf(cities);
    }

    /** Lo que sabe tras mirar el tablero tal y como esta. @param seen lo que ve ahora */
    Knowledge observing(int player, GameState state, BitSet seen) {
        BitSet all = (BitSet) explored.clone();
        all.or(seen);
        List<City> known = new ArrayList<>();
        for (City city : state.cities()) {
            City memory = memoryOf(city.tile());
            boolean watched = city.owner() == player || inSight(city, seen)
                    || memory != null && (memory.owner() == player || inSight(memory, seen));
            if (watched) {
                known.add(city);
            } else if (memory != null) {
                known.add(memory);
            }
        }
        return new Knowledge(all, seen, known);
    }

    /** Lo que sabe tras enterarse de que existe una ciudad que no veia. */
    Knowledge learning(City city) {
        List<City> known = new ArrayList<>(cities);
        known.add(city);
        return new Knowledge(explored, visible, known);
    }

    City memoryOf(int tile) {
        for (City city : cities) {
            if (city.tile() == tile) {
                return city;
            }
        }
        return null;
    }

    private static boolean inSight(City city, BitSet seen) {
        for (int tile : city.territory()) {
            if (seen.get(tile)) {
                return true;
            }
        }
        return false;
    }

    /** Si una unidad pasa desapercibida para un jugador aunque mire hacia ella: no tiene a nadie al lado. */
    private static boolean isHidden(Unit unit, int player, GameState state, HexGrid grid) {
        return unit.type().trait == UnitType.Trait.STEALTH && unit.owner() != player
                && state.units().stream().noneMatch(u -> u.owner() == player && grid.distance(u.tile(), unit.tile()) <= 1)
                && state.cities().stream().noneMatch(c -> c.owner() == player && grid.distance(c.tile(), unit.tile()) <= 1);
    }

    /** El estado tal y como lo conoce el jugador: sin las unidades que no ve ni lo que saben los demas, y con las ciudades que recuerda. */
    GameState view(int player, GameState state, HexGrid grid) {
        List<Research> own = new ArrayList<>();
        for (int i = 0; i <= player; i++) {
            own.add(i == player ? state.research(player) : Research.NONE);
        }
        return new GameState(state.turn(), state.units().stream().filter(u -> visible.get(u.tile()) && !isHidden(u, player, state, grid)).toList(),
                cities, state.nextUnit(), own, new Fog(explored, visible));
    }
}
