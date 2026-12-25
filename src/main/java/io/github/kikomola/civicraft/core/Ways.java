package io.github.kikomola.civicraft.core;

import java.util.function.IntUnaryOperator;
import java.util.stream.IntStream;

/**
 * Por donde va una unidad de una casilla a otra: a las vecinas y, ademas, a las que tenga un portal o una perla en medio, por
 * lejos que esten. Quien se teletransporta va directamente a cualquiera que le quede cerca. No mira si puede entrar en ellas.
 */
final class Ways {
    interface Visitor {
        /** @param cost lo que gasta en llegar */
        void reach(int tile, int cost);
    }

    private static final int[] NONE = {};

    private final HexGrid grid;
    private final BoardMap map;
    private final IntUnaryOperator costs;
    /** Hasta donde salta de una vez, o 0 si va andando. */
    private final int leap;
    /** Ciudades unidas entre si por perlas. */
    private final int[] pearls;

    Ways(GameState view, Unit unit, BoardMap map, Faction faction) {
        this.map = map;
        grid = map.grid();
        costs = view.movementCosts(unit, map, faction);
        leap = unit.type().trait == UnitType.Trait.TELEPORT ? unit.type().movement : 0;
        pearls = faction.throwsPearls() && isLight(unit.type()) ? view.cities().stream().filter(city -> city.owner() == unit.owner())
                .mapToInt(City::tile).toArray() : NONE;
    }

    void from(int tile, Visitor visitor) {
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
                    visitor.reach(nb, costs.applyAsInt(nb));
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
        return IntStream.of(pearls).anyMatch(city -> city == tile) ? IntStream.concat(others(pearls, tile), others(gateways(tile, map), tile)).toArray()
                : gateways(tile, map);
    }

    /** Los portales a los que lleva el de una casilla. */
    static int[] gateways(int tile, BoardMap map) {
        return map.isGateway(tile) ? others(map.gateways(), tile).toArray() : NONE;
    }

    private static IntStream others(int[] ends, int tile) {
        return IntStream.of(ends).filter(end -> end != tile);
    }
}
