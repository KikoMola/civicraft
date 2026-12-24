package io.github.kikomola.civicraft.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Set;

/** Caminos de una unidad a varios turnos vista, por el terreno que conoce su jugador. */
final class Routes {
    /** Lo que retrasa una unidad ajena en mitad del camino, en puntos de movimiento. */
    private static final int RESISTANCE = 6;
    private static final int UNREACHED = Integer.MAX_VALUE;

    private final int origin;
    private final int[] cost;
    private final int[] from;

    private Routes(int origin, int tiles) {
        this.origin = origin;
        cost = new int[tiles];
        from = new int[tiles];
        Arrays.fill(cost, UNREACHED);
        cost[origin] = 0;
    }

    /**
     * @param view  el estado tal y como lo conoce el jugador de la unidad
     * @param limit puntos de movimiento a partir de los que deja de buscar
     */
    static Routes of(GameState view, Unit unit, BoardMap map, Faction faction, int limit) {
        HexGrid grid = map.grid();
        Set<Integer> blocked = new HashSet<>();
        Set<Integer> rivals = new HashSet<>();
        // Una tropa cuenta con abrirse paso, y un clerigo, con colarse; los demas dan el rodeo que haga falta.
        view.units().stream().filter(other -> other.owner() != unit.owner()).map(Unit::tile)
                .forEach(unit.type().isCivilian() && unit.type() != UnitType.CLERIC || unit.type().isScout() ? blocked::add : rivals::add);
        view.cities().stream().filter(c -> c.owner() != unit.owner()).map(City::tile).forEach(blocked::add);
        Routes routes = new Routes(unit.tile(), grid.tileCount());
        PriorityQueue<int[]> queue = new PriorityQueue<>((a, b) -> a[1] != b[1] ? a[1] - b[1] : a[0] - b[0]);
        queue.add(new int[] {unit.tile(), 0});
        while (!queue.isEmpty()) {
            int[] entry = queue.poll();
            int tile = entry[0];
            if (entry[1] > routes.cost[tile]) {
                continue;
            }
            for (int d = 0; d < HexGrid.DIRECTIONS; d++) {
                int nb = grid.neighbor(tile, d);
                if (nb < 0 || !view.fog().isExplored(nb) || blocked.contains(nb) || !view.canEnter(unit, nb, map)) {
                    continue;
                }
                int total = entry[1] + view.movementCost(unit, nb, map, faction) + (rivals.contains(nb) ? RESISTANCE : 0);
                if (total < routes.cost[nb] && total <= limit) {
                    routes.cost[nb] = total;
                    routes.from[nb] = tile;
                    queue.add(new int[] {nb, total});
                }
            }
        }
        return routes;
    }

    boolean reaches(int tile) {
        return cost[tile] != UNREACHED;
    }

    /** Puntos de movimiento hasta una casilla que se alcanza. */
    int cost(int tile) {
        return cost[tile];
    }

    /** Camino hasta una casilla que se alcanza, con la salida y la llegada. */
    List<Integer> to(int destination) {
        LinkedList<Integer> path = new LinkedList<>();
        for (int tile = destination; tile != origin; tile = from[tile]) {
            path.addFirst(tile);
        }
        path.addFirst(origin);
        return new ArrayList<>(path);
    }
}
