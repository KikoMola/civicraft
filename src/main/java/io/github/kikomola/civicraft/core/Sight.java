package io.github.kikomola.civicraft.core;

import java.util.BitSet;
import java.util.function.IntUnaryOperator;

/** Reglas de vision. Colinas, bosques y montanas tapan lo que tienen detras, salvo a quien mira desde mas alto. */
public final class Sight {
    private static final int MOUNTAIN_HEIGHT = 3;

    private Sight() {
    }

    /** Casillas que ve un jugador con sus unidades y ciudades. */
    public static BitSet of(int player, GameState state, BoardMap map) {
        BitSet seen = new BitSet(map.grid().tileCount());
        for (Unit unit : state.units()) {
            if (unit.owner() == player) {
                seen.or(from(unit.tile(), unit, state, map));
            }
        }
        for (City city : state.cities()) {
            if (city.owner() == player) {
                // Una ciudad vigila su territorio y lo que lo rodea.
                for (int tile : city.territory()) {
                    seen.set(tile);
                    for (int d = 0; d < HexGrid.DIRECTIONS; d++) {
                        int nb = map.grid().neighbor(tile, d);
                        if (nb >= 0) {
                            seen.set(nb);
                        }
                    }
                }
            }
        }
        return seen;
    }

    /** A cuantas casillas alcanza a ver una unidad. */
    static int reach(Unit unit, GameState state) {
        return unit.type().sight + state.research(unit.owner()).sight();
    }

    /** Casillas que ve una unidad desde una casilla, que puede no ser la suya. Las vecinas se ven siempre. */
    public static BitSet from(int origin, Unit unit, GameState state, BoardMap map) {
        return from(origin, unit, state, map, tile -> height(state.tile(tile, map)));
    }

    /**
     * Casillas sin explorar que un jugador espera descubrir desde una casilla explorada. De lo que no conoce supone
     * que es llano, asi que una vez alli no espera nada mas.
     */
    static int unveiled(int origin, Unit unit, GameState view, BoardMap map) {
        BitSet seen = from(origin, unit, view, map, tile -> view.fog().isExplored(tile) ? height(view.tile(tile, map)) : 0);
        return (int) seen.stream().filter(tile -> !view.fog().isExplored(tile)).count();
    }

    private static BitSet from(int origin, Unit unit, GameState state, BoardMap map, IntUnaryOperator height) {
        int eye = unit.type().flies ? MOUNTAIN_HEIGHT : state.tile(origin, map).relief() == Relief.HILLS ? 1 : 0;
        BitSet seen = new BitSet(map.grid().tileCount());
        seen.set(origin);
        BitSet ring = (BitSet) seen.clone();
        int reach = reach(unit, state);
        for (int distance = 1; distance <= reach; distance++) {
            BitSet next = new BitSet();
            for (int near = ring.nextSetBit(0); near >= 0; near = ring.nextSetBit(near + 1)) {
                int obstacle = near == origin ? 0 : height.applyAsInt(near);
                for (int d = 0; d < HexGrid.DIRECTIONS; d++) {
                    int far = map.grid().neighbor(near, d);
                    // Por encima de un obstaculo solo asoma lo que sea mas alto que el.
                    if (far >= 0 && map.grid().distance(origin, far) == distance
                            && (obstacle <= eye || height.applyAsInt(far) > obstacle)) {
                        next.set(far);
                    }
                }
            }
            seen.or(next);
            ring = next;
        }
        return seen;
    }

    private static int height(Tile tile) {
        int ground = switch (tile.relief()) {
            case FLAT -> 0;
            case HILLS -> 1;
            case MOUNTAIN -> MOUNTAIN_HEIGHT;
        };
        boolean trees = tile.feature() == Feature.FOREST || tile.feature() == Feature.JUNGLE;
        return trees && ground < MOUNTAIN_HEIGHT ? ground + 1 : ground;
    }
}
