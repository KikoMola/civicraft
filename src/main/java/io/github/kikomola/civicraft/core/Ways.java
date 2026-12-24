package io.github.kikomola.civicraft.core;

import java.util.List;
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
        pearls = unit.type().sails ? null : pearls(view, unit.owner(), faction);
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
        if (pearls != null) {
            for (int far : links(tile, map, pearls)) {
                visitor.reach(far, costs.applyAsInt(far));
            }
        }
    }

    /** Las ciudades entre las que se puede pasar lanzando una perla. */
    static int[] pearls(GameState view, int player, Faction faction) {
        List<City> own = faction.throwsPearls() ? view.cities().stream().filter(city -> city.owner() == player).toList() : List.of();
        return own.stream().mapToInt(City::tile).toArray();
    }

    /** Las casillas unidas a otra aunque no sean sus vecinas. @param pearls las de {@link #pearls} */
    static int[] links(int tile, BoardMap map, int[] pearls) {
        int[] ends = map.isGateway(tile) ? map.gateways() : IntStream.of(pearls).anyMatch(city -> city == tile) ? pearls : NONE;
        return ends.length < 2 ? NONE : IntStream.of(ends).filter(end -> end != tile).toArray();
    }
}
