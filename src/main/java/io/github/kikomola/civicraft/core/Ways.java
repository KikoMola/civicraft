package io.github.kikomola.civicraft.core;

import java.util.BitSet;
import java.util.function.IntUnaryOperator;
import java.util.stream.IntStream;

/**
 * Por donde va una unidad de una casilla a otra: a las vecinas y, ademas, a las que tenga un portal o una perla en medio, por
 * lejos que esten, y entre ciudades unidas por una via. De un camino a otro no importa el terreno. Quien se teletransporta va
 * directamente a cualquiera que le quede cerca. Respeta las fronteras cerradas, pero no mira si puede entrar por lo demas.
 */
final class Ways {
    interface Visitor {
        /** @param cost lo que gasta en llegar */
        void reach(int tile, int cost);
    }

    private static final int[] NONE = {};

    private final GameState view;
    private final int player;
    private final HexGrid grid;
    private final BoardMap map;
    private final IntUnaryOperator costs;
    /** Hasta donde salta de una vez, o 0 si va andando. */
    private final int leap;
    /** Ciudades unidas entre si por perlas. */
    private final int[] pearls;
    /** Las casillas con camino o con calles, si le sirven. */
    private final BitSet paved;
    /** Las casillas de quien no le deja pasar. */
    private final BitSet barred;

    Ways(GameState view, Unit unit, BoardMap map, Faction faction) {
        this.view = view;
        player = unit.owner();
        this.map = map;
        grid = map.grid();
        costs = view.movementCosts(unit, map, faction);
        leap = unit.type().trait == UnitType.Trait.TELEPORT ? unit.type().movement : 0;
        pearls = faction.throwsPearls() && isLight(unit.type()) ? view.cities().stream().filter(city -> city.owner() == unit.owner())
                .mapToInt(City::tile).toArray() : NONE;
        barred = view.barred(unit);
        paved = unit.type().medium == UnitType.Medium.LAND && leap == 0 ? Road.tiles(view.roads(), false) : new BitSet();
        if (!paved.isEmpty()) {
            view.cities().forEach(city -> paved.set(city.tile()));
        }
    }

    void from(int tile, Visitor anyone) {
        // Quien ya esta dentro puede moverse para salir.
        Visitor visitor = barred.isEmpty() || barred.get(tile) ? anyone : (nb, cost) -> {
            if (!barred.get(nb)) {
                anyone.reach(nb, cost);
            }
        };
        if (leap > 0) {
            for (int near : grid.within(tile, leap)) {
                if (near != tile) {
                    visitor.reach(near, grid.distance(tile, near));
                }
            }
        } else {
            for (int d = 0; d < HexGrid.DIRECTIONS; d++) {
                int nb = grid.neighbor(tile, d);
                if (nb >= 0) {
                    visitor.reach(nb, paved.get(tile) && paved.get(nb) ? 1 : costs.applyAsInt(nb));
                }
            }
        }
        for (int far : links(tile)) {
            visitor.reach(far, costs.applyAsInt(far));
        }
    }

    /** Una perla no puede con una tropa: solo con civiles y exploradores de tierra. */
    private static boolean isLight(UnitType type) {
        return !type.sails && (type.isCivilian() || type.isScout());
    }

    /** Las casillas unidas a otra aunque no sean sus vecinas. */
    private int[] links(int tile) {
        int[] gateways = gateways(tile, map);
        City city = paved.get(tile) || pearls.length > 0 ? view.cityAt(tile) : null;
        if (city == null || city.owner() != player) {
            return gateways;
        }
        IntStream stations = paved.isEmpty() ? IntStream.empty() : IntStream.of(Road.stations(view, tile, player, grid));
        return IntStream.concat(IntStream.of(gateways), IntStream.concat(others(pearls, tile), stations)).distinct().toArray();
    }

    /** Los portales a los que lleva el de una casilla. */
    static int[] gateways(int tile, BoardMap map) {
        return map.isGateway(tile) ? others(map.gateways(), tile).toArray() : NONE;
    }

    private static IntStream others(int[] ends, int tile) {
        return IntStream.of(ends).filter(end -> end != tile);
    }
}
