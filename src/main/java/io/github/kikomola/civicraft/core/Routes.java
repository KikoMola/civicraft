package io.github.kikomola.civicraft.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.LinkedList;
import java.util.List;
import java.util.function.IntUnaryOperator;

/** Caminos de una unidad a varios turnos vista, por el terreno que conoce su jugador. */
final class Routes {
    /** Lo que retrasa una unidad ajena en mitad del camino, en puntos de movimiento. */
    private static final int RESISTANCE = 6;
    private static final int UNREACHED = Integer.MAX_VALUE;

    /** A cuantas casillas de los barbaros se acerca un civil. */
    private static final int LAIR = 2;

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
        BitSet blocked = new BitSet(grid.tileCount());
        BitSet rivals = new BitSet(grid.tileCount());
        // Una tropa cuenta con abrirse paso, y un clerigo, con colarse; los demas dan el rodeo que haga falta.
        view.units().stream().filter(other -> other.owner() != unit.owner()).map(Unit::tile)
                .forEach(unit.type().isCivilian() && unit.type() != UnitType.CLERIC || unit.type().isScout() ? blocked::set : rivals::set);
        if (unit.type().isCivilian()) {
            // Los barbaros no perdonan a quien pase cerca.
            view.units().stream().filter(other -> other.owner() == Barbarians.OWNER).forEach(other -> grid.within(other.tile(), LAIR).forEach(blocked::set));
            blocked.clear(unit.tile());
        }
        view.cities().stream().filter(c -> c.owner() != unit.owner()).map(City::tile).forEach(blocked::set);
        Routes routes = new Routes(unit.tile(), grid.tileCount());
        IntUnaryOperator costs = view.movementCosts(unit, map, faction);
        BitSet[] waiting = new BitSet[limit + 1]; // las casillas a las que se llega con cada gasto
        waiting[0] = new BitSet();
        waiting[0].set(unit.tile());
        for (int spent = 0; spent <= limit; spent++) {
            for (int tile = waiting[spent] == null ? -1 : waiting[spent].nextSetBit(0); tile >= 0; tile = waiting[spent].nextSetBit(tile + 1)) {
                if (spent > routes.cost[tile]) {
                    continue;
                }
                for (int d = 0; d < HexGrid.DIRECTIONS; d++) {
                    int nb = grid.neighbor(tile, d);
                    if (nb < 0 || routes.cost[nb] <= spent || !view.fog().isExplored(nb) || blocked.get(nb) || !view.canEnter(unit, nb, map)) {
                        continue;
                    }
                    int total = spent + costs.applyAsInt(nb) + (rivals.get(nb) ? RESISTANCE : 0) + (view.isScorched(unit, nb, map) ? World.DETOUR : 0);
                    if (total < routes.cost[nb] && total <= limit) {
                        routes.cost[nb] = total;
                        routes.from[nb] = tile;
                        if (waiting[total] == null) {
                            waiting[total] = new BitSet();
                        }
                        waiting[total].set(nb);
                    }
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
