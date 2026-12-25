package io.github.kikomola.civicraft.core;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.IntUnaryOperator;
import java.util.stream.IntStream;

/** Reglas de vision. Colinas, bosques y montanas tapan lo que tienen detras, salvo a quien mira desde mas alto. */
public final class Sight {
    private static final int MOUNTAIN_HEIGHT = 3;

    private Sight() {
    }

    /** Casillas que ve un jugador con sus unidades y ciudades. */
    public static BitSet of(int player, GameState state, BoardMap map) {
        BitSet seen = new BitSet(map.grid().tileCount());
        Panorama panorama = map.panorama(state.cleared());
        for (Unit unit : state.units()) {
            if (unit.owner() == player) {
                seen.or(panorama.from(unit.tile(), unit.type().flies || unit.type() == UnitType.FALCONER, reach(unit, state), map));
            }
        }
        for (City city : state.cities()) {
            if (city.owner() == player) {
                // Una ciudad vigila su territorio, lo que lo rodea y todo lo que tenga a tiro.
                city.batteries().forEach(battery -> map.grid().within(battery, City.VOLLEY_RANGE).forEach(seen::set));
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
        seen.or(beyond(player, state, map.grid()));
        return seen;
    }

    /**
     * Lo que se ve sin tener a nadie alli: por un portal propio se asoma uno a las capitales de los demas, y la luz de uno
     * abierto la ve todo el mundo, sea de quien sea.
     */
    private static BitSet beyond(int player, GameState state, HexGrid grid) {
        BitSet seen = new BitSet();
        if (state.holds(player, Project.END_PORTAL)) {
            state.capitals().forEach(capital -> grid.within(capital.tile(), 1).forEach(seen::set));
        }
        for (City city : state.cities()) {
            if (city.industry().has(Project.ENDER_EYES)) {
                seen.set(city.tile());
                seen.set(city.industry().siteOf(Project.END_PORTAL));
            }
        }
        return seen;
    }

    /**
     * Lo que se ve desde cada casilla mientras no se construya nada mas. Se va rellenando: casi todas las unidades siguen
     * donde estaban, y las demas pisan una y otra vez los mismos sitios.
     */
    static final class Panorama {
        private record Lookout(int tile, boolean flies, int reach) {
        }

        private final BitSet cleared;
        private final Map<Lookout, BitSet> seen = new ConcurrentHashMap<>();

        Panorama(BitSet cleared) {
            this.cleared = cleared;
        }

        boolean isOf(BitSet other) {
            return cleared.equals(other);
        }

        /** No hay que tocar lo que devuelve: es compartido. */
        private BitSet from(int tile, boolean flies, int reach, BoardMap map) {
            return seen.computeIfAbsent(new Lookout(tile, flies, reach), spot -> Sight.from(tile, flies, reach, map, heights(cleared, map)));
        }
    }

    /** Si un jugador ve lo mismo en dos estados porque ni sus unidades, ni sus tierras, ni lo que tapa la vista han cambiado. */
    static boolean isUnchanged(int player, GameState before, GameState after) {
        return before.research(player).known().equals(after.research(player).known())
                && before.culture(player).applies(Policy.NIGHT_WATCH) == after.culture(player).applies(Policy.NIGHT_WATCH)
                && (before.units() == after.units() || lookouts(player, before).equals(lookouts(player, after)))
                && (before.cities() == after.cities() || landscape(player, before).equals(landscape(player, after)));
    }

    private record Lookout(UnitType type, int tile) {
    }

    private static Set<Lookout> lookouts(int player, GameState state) {
        Set<Lookout> all = new HashSet<>();
        for (Unit unit : state.units()) {
            if (unit.owner() == player) {
                all.add(new Lookout(unit.type(), unit.tile()));
            }
        }
        return all;
    }

    /** Las tierras del jugador y todo lo que se ha despejado para construir. */
    private static List<Object> landscape(int player, GameState state) {
        List<Object> all = new ArrayList<>();
        for (City city : state.cities()) {
            all.add(city.owner() == player ? city.territory() : city.tile());
            all.add(city.industry().built());
        }
        return all;
    }

    /** A cuantas casillas alcanza a ver una unidad. */
    static int reach(Unit unit, GameState state) {
        return unit.type().sight + state.research(unit.owner()).sight(unit.type()) + state.culture(unit.owner()).sight(unit.type());
    }

    /** Casillas que ve una unidad desde una casilla, que puede no ser la suya. Las vecinas se ven siempre. */
    public static BitSet from(int origin, Unit unit, GameState state, BoardMap map) {
        return from(origin, unit.type().flies, reach(unit, state), map, heights(state, map));
    }

    /** Hasta que altura tapa la vista cada casilla. Sirve para mirar muchas veces el mismo estado sin repasar sus ciudades. */
    static IntUnaryOperator heights(GameState state, BoardMap map) {
        return heights(state.cleared(), map);
    }

    private static IntUnaryOperator heights(BitSet cleared, BoardMap map) {
        return tile -> {
            Tile raw = map.tile(tile);
            return height(cleared.get(tile) ? raw.cleared() : raw);
        };
    }

    /**
     * Casillas sin explorar que un jugador espera descubrir desde una casilla explorada. De lo que no conoce supone
     * que es llano, asi que una vez alli no espera nada mas.
     *
     * @param heights las de {@link #heights}
     */
    static int unveiled(int origin, Unit unit, GameState view, BoardMap map, IntUnaryOperator heights) {
        BitSet seen = from(origin, unit.type().flies, reach(unit, view), map, tile -> view.fog().isExplored(tile) ? heights.applyAsInt(tile) : 0);
        return (int) seen.stream().filter(tile -> !view.fog().isExplored(tile)).count();
    }

    private static BitSet from(int origin, boolean flies, int reach, BoardMap map, IntUnaryOperator height) {
        int eye = flies ? MOUNTAIN_HEIGHT : map.tile(origin).relief() == Relief.HILLS ? 1 : 0;
        BitSet seen = new BitSet(map.grid().tileCount());
        seen.set(origin);
        BitSet ring = (BitSet) seen.clone();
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
        if (map.isGateway(origin)) {
            // Desde un portal se ve lo que hay al otro lado de todos los demas.
            for (int gateway : map.gateways()) {
                seen.set(gateway);
                IntStream.range(0, HexGrid.DIRECTIONS).map(d -> map.grid().neighbor(gateway, d)).filter(nb -> nb >= 0).forEach(seen::set);
            }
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
