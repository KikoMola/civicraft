package io.github.kikomola.civicraft.core;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

/**
 * Tramo de camino en una casilla. Los abren solas las ciudades de quien sabe hacerlos, para unirse unas con otras, y los
 * puede usar cualquiera. Las casillas de las ciudades no los llevan: ya tienen calles.
 *
 * @param owner quien lo abrio o lo mejoro el ultimo
 * @param rails si lleva vias
 */
public record Road(int tile, int owner, boolean rails) {
    /** Los tramos que se atreve a abrir una ciudad para llegar a otra. */
    private static final int REACH = 12;
    /** Lo que cuenta un tramo por hacer, ademas de su terreno, y uno que solo hay que mejorar. Los hechos no cuentan. */
    private static final int NEW = 4;
    private static final int UPGRADE = 2;

    /** Llegada a una casilla buscando por donde ir. @param missing los tramos que faltan hasta ella */
    private record Node(int tile, int cost, int missing, Node previous) {
    }

    /** Los caminos tras un turno: cada ciudad anade un tramo al que la une con la mas cercana de las que se fundaron antes. */
    static List<Road> extended(GameState state, GameSetup setup, BoardMap map) {
        Map<Integer, Road> roads = new HashMap<>();
        state.roads().forEach(road -> roads.put(road.tile, road));
        boolean changed = false;
        for (int player = 0; player < setup.players().size(); player++) {
            Research research = state.research(player);
            if (!research.opensRoads()) {
                continue;
            }
            Set<Integer> earlier = new HashSet<>();
            for (City city : state.cities()) {
                if (city.owner() == player) {
                    int next = earlier.isEmpty() ? -1 : next(state, city, earlier, roads, research.laysRails(), setup.faction(player), map);
                    if (next >= 0) {
                        roads.put(next, new Road(next, player, research.laysRails()));
                        changed = true;
                    }
                    earlier.add(city.tile());
                }
            }
        }
        return changed ? roads.values().stream().sorted((a, b) -> a.tile - b.tile).toList() : state.roads();
    }

    /** El primer tramo que falta saliendo de una ciudad, o -1 si ya esta unida a otra o no hay por donde. */
    private static int next(GameState state, City from, Set<Integer> goals, Map<Integer, Road> roads, boolean rails, Faction faction, BoardMap map) {
        BitSet cleared = state.cleared();
        Map<Integer, Integer> best = new HashMap<>();
        PriorityQueue<Node> queue = new PriorityQueue<>((a, b) -> a.cost != b.cost ? a.cost - b.cost : a.missing != b.missing ? a.missing - b.missing : a.tile - b.tile);
        queue.add(new Node(from.tile(), 0, 0, null));
        best.put(from.tile(), 0);
        while (!queue.isEmpty()) {
            Node here = queue.poll();
            if (goals.contains(here.tile)) {
                int missing = -1;
                for (Node node = here; node != null; node = node.previous) {
                    if (state.cityAt(node.tile) == null && !isDone(roads.get(node.tile), rails)) {
                        missing = node.tile; // el ultimo que se encuentra es el mas cercano a la salida
                    }
                }
                return missing;
            }
            if (here.cost > best.get(here.tile)) {
                continue;
            }
            for (int d = 0; d < HexGrid.DIRECTIONS; d++) {
                int nb = map.grid().neighbor(here.tile, d);
                if (nb < 0 || !map.tile(nb).isPassable() || state.campAt(nb) != null) {
                    continue;
                }
                City land = state.territoryOf(nb);
                if (land != null && land.owner() != from.owner()) {
                    continue;
                }
                Road road = roads.get(nb);
                Tile tile = cleared.get(nb) ? map.tile(nb).cleared() : map.tile(nb);
                boolean done = goals.contains(nb) || isDone(road, rails);
                int cost = here.cost + (done ? 0 : road != null ? UPGRADE : NEW + faction.movementCost(tile));
                int missing = here.missing + (done ? 0 : 1);
                if (missing <= REACH && cost < best.getOrDefault(nb, Integer.MAX_VALUE)) {
                    best.put(nb, cost);
                    queue.add(new Node(nb, cost, missing, here));
                }
            }
        }
        return -1;
    }

    private static boolean isDone(Road road, boolean rails) {
        return road != null && (road.rails || !rails);
    }

    /** Las casillas de una lista de tramos. @param rails solo las que lleven vias */
    static BitSet tiles(List<Road> roads, boolean rails) {
        BitSet tiles = new BitSet();
        roads.stream().filter(road -> road.rails || !rails).forEach(road -> tiles.set(road.tile));
        return tiles;
    }

    /** Las ciudades propias a las que se llega por la via desde una. La corta cualquier unidad ajena a la vista. */
    static int[] stations(GameState view, int from, int player, HexGrid grid) {
        BitSet open = tiles(view.roads(), true);
        view.units().stream().filter(unit -> unit.owner() != player).forEach(unit -> open.clear(unit.tile()));
        Set<Integer> cities = new HashSet<>();
        view.cities().stream().filter(city -> city.owner() == player).forEach(city -> cities.add(city.tile()));
        List<Integer> reached = new ArrayList<>();
        BitSet seen = new BitSet();
        LinkedList<Integer> queue = new LinkedList<>(List.of(from));
        seen.set(from);
        while (!queue.isEmpty()) {
            int tile = queue.poll();
            if (tile != from && cities.contains(tile)) {
                reached.add(tile);
            }
            for (int d = 0; d < HexGrid.DIRECTIONS; d++) {
                int nb = grid.neighbor(tile, d);
                if (nb >= 0 && !seen.get(nb) && (open.get(nb) || cities.contains(nb))) {
                    seen.set(nb);
                    queue.add(nb);
                }
            }
        }
        return reached.stream().mapToInt(Integer::intValue).toArray();
    }
}
