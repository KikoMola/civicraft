package io.github.kikomola.civicraft.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedList;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.function.IntUnaryOperator;
import java.util.stream.Collectors;

/** Decide hacia donde va una unidad que explora sola. Solo usa lo que sabe su jugador: no espia el mapa. */
public final class Explorer {
    private Explorer() {
    }

    /**
     * Camino, casilla a casilla y empezando por la suya, hasta el sitio desde el que mas se descubriria por punto de
     * movimiento gastado, aunque haga falta mas de un turno. {@code null} si no queda nada a su alcance.
     *
     * @param view el estado tal y como lo conoce el jugador de la unidad
     */
    public static List<Integer> route(GameState view, Unit unit, BoardMap map, Faction faction) {
        HexGrid grid = map.grid();
        Set<Integer> occupied = view.units().stream().map(Unit::tile).collect(Collectors.toSet());
        view.cities().stream().filter(c -> c.owner() != unit.owner()).map(City::tile).forEach(occupied::add);
        int[] cost = new int[grid.tileCount()];
        int[] from = new int[grid.tileCount()];
        Arrays.fill(cost, Integer.MAX_VALUE);
        cost[unit.tile()] = 0;
        PriorityQueue<int[]> queue = new PriorityQueue<>((a, b) -> a[1] != b[1] ? a[1] - b[1] : a[0] - b[0]);
        queue.add(new int[] {unit.tile(), 0});
        int reach = Sight.reach(unit, view);
        int most = 3 * reach * (reach + 1); // todas las casillas que alcanza la vista
        IntUnaryOperator heights = Sight.heights(view, map);
        int best = -1;
        double bestScore = 0;
        while (!queue.isEmpty()) {
            int[] entry = queue.poll();
            int tile = entry[0];
            if (entry[1] > cost[tile]) {
                continue;
            }
            if (tile != unit.tile()) {
                if ((double) most / cost[tile] <= bestScore) {
                    break; // mas lejos ya no puede haber nada mejor
                }
                double score = (double) Sight.unveiled(tile, unit, view, map, heights) / cost[tile];
                if (score > bestScore) {
                    bestScore = score;
                    best = tile;
                }
            }
            for (int d = 0; d < HexGrid.DIRECTIONS; d++) {
                int nb = grid.neighbor(tile, d);
                if (nb < 0 || !view.fog().isExplored(nb) || !view.canEnter(unit, nb, map) || occupied.contains(nb)) {
                    continue;
                }
                int total = cost[tile] + view.movementCost(unit, nb, map, faction);
                if (total < cost[nb]) {
                    cost[nb] = total;
                    from[nb] = tile;
                    queue.add(new int[] {nb, total});
                }
            }
        }
        if (best < 0) {
            return null;
        }
        LinkedList<Integer> path = new LinkedList<>();
        for (int tile = best; tile != unit.tile(); tile = from[tile]) {
            path.addFirst(tile);
        }
        path.addFirst(unit.tile());
        return new ArrayList<>(path);
    }
}
