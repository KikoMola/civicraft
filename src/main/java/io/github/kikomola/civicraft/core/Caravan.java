package io.github.kikomola.civicraft.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/**
 * Una ruta comercial: un comerciante que va y viene entre dos ciudades mientras nadie la corte. Da lo mismo cada turno, este
 * donde este.
 *
 * @param merchant  el comerciante que la recorre
 * @param owner     quien la abrio
 * @param path      por donde va, de la ciudad de la que sale a la otra, las dos incluidas
 * @param returning si va de vuelta
 */
public record Caravan(int merchant, int owner, List<Integer> path, boolean returning) {
    /** Las casillas que puede haber, como mucho, de una ciudad a la otra. */
    public static final int REACH = 15;
    /** Esmeraldas que da cada turno a quien la abre, si va a la ciudad de otro, y las que se lleva el otro. */
    public static final int PROFIT = 3;
    public static final int TOLL = 1;
    /** Lo que da de mas a quien la abre si llega a una ciudad-estado amiga. */
    public static final int FRIENDLY_PROFIT = 1;
    /** Comida y produccion que recibe cada turno una ciudad si se las mandan desde otra del mismo pueblo. */
    public static final int GOODS = 2;
    /** Esmeraldas que se lleva quien asalta a un comerciante. */
    public static final int LOOT = 40;

    /** Llegada a una casilla buscando por donde ir. */
    private record Node(int tile, int cost, int steps, Node previous) {
    }

    public Caravan {
        path = List.copyOf(path);
    }

    public int from() {
        return path.getFirst();
    }

    public int to() {
        return path.getLast();
    }

    /** Las casillas que hay de una ciudad a la otra. */
    public int length() {
        return path.size() - 1;
    }

    /**
     * Por donde iria de una ciudad a otra, prefiriendo los caminos, o una lista vacia si no llega. Cruza el agua si las dos
     * ciudades tienen salida a ella. No pasa por las ciudades de otros ni por los campamentos.
     */
    static List<Integer> way(GameState view, City from, City to, BoardMap map) {
        if (map.grid().distance(from.tile(), to.tile()) > REACH) {
            return List.of();
        }
        boolean sails = GameState.hasWater(from, false, map) && GameState.hasWater(to, false, map);
        boolean ocean = view.research(from.owner()).crossesOceans();
        Map<Integer, Integer> best = new HashMap<>();
        PriorityQueue<Node> queue = new PriorityQueue<>((a, b) -> a.cost != b.cost ? a.cost - b.cost : a.steps != b.steps ? a.steps - b.steps : a.tile - b.tile);
        queue.add(new Node(from.tile(), 0, 0, null));
        while (!queue.isEmpty()) {
            Node here = queue.poll();
            if (here.tile == to.tile()) {
                List<Integer> way = new ArrayList<>();
                for (Node node = here; node != null; node = node.previous) {
                    way.add(node.tile);
                }
                Collections.reverse(way);
                return way;
            }
            for (int d = 0; d < HexGrid.DIRECTIONS; d++) {
                int nb = map.grid().neighbor(here.tile, d);
                if (nb < 0 || here.steps + 1 + map.grid().distance(nb, to.tile()) > REACH || !view.fog().isExplored(nb) || view.campAt(nb) != null) {
                    continue;
                }
                City city = view.cityAt(nb);
                Tile tile = map.tile(nb);
                boolean afloat = sails && tile.isNavigable() && (ocean || tile.terrain() != Terrain.OCEAN);
                if (!tile.isPassable() && !afloat || city != null && nb != to.tile() && city.owner() != from.owner()) {
                    continue;
                }
                int cost = here.cost + (city != null || view.roadAt(nb) != null ? 2 : 3);
                if (cost < best.getOrDefault(nb, Integer.MAX_VALUE)) {
                    best.put(nb, cost);
                    queue.add(new Node(nb, cost, here.steps + 1, here));
                }
            }
        }
        return List.of();
    }

    /**
     * Las casillas que recorre este turno su comerciante, desde donde esta, dando la vuelta al llegar a las ciudades. No entra
     * en ellas ni se para donde haya alguien.
     *
     * @return solo la de salida si no puede moverse
     */
    List<Integer> walk(GameState state, int steps) {
        Unit unit = state.unit(merchant);
        int last = path.size() - 2;
        List<Integer> walked = new ArrayList<>(List.of(unit.tile()));
        if (last < 1) {
            return walked;
        }
        int at = path.indexOf(unit.tile());
        if (at < 0) {
            at = 0; // acaba de salir y estaba al lado de la ciudad
            walked.add(from());
        }
        boolean back = returning;
        int stop = 1;
        for (int i = 0; i < steps; i++) {
            back = at >= last || at > 1 && back;
            at += back ? -1 : 1;
            if (at < 1) {
                break; // no hay mas que una casilla entre las dos
            }
            walked.add(path.get(at));
            Unit other = state.unitAt(path.get(at));
            City city = state.cityAt(path.get(at));
            if ((other == null || other == unit) && (city == null || city.owner() == owner)) {
                stop = walked.size();
            }
        }
        return walked.subList(0, stop);
    }

    /** Hacia donde va tras recorrer esas casillas. */
    Caravan walked(List<Integer> walk) {
        if (walk.size() < 2) {
            return this;
        }
        int before = path.indexOf(walk.get(walk.size() - 2));
        int now = path.indexOf(walk.getLast());
        return new Caravan(merchant, owner, path, now < before);
    }
}
