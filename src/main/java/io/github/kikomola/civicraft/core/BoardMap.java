package io.github.kikomola.civicraft.core;

import java.util.BitSet;
import java.util.stream.IntStream;

/** Mapa ya generado: inmutable y compartido por generacion de mundo, reglas, camara y minimapas. */
public final class BoardMap {
    private static final Tile BEYOND_POLES = new Tile(Terrain.POLAR_ICE, Relief.FLAT, Feature.NONE);

    private final HexGrid grid;
    private final Tile[] tiles;
    private final long seed;
    private final World world;
    /** Las casillas con portal. */
    private final int[] gateways;
    /** Lo ultimo que se ha calculado de lo que se ve desde cada casilla. */
    private volatile Sight.Panorama panorama = new Sight.Panorama(new BitSet());

    BoardMap(HexGrid grid, Tile[] tiles, long seed) {
        this(grid, tiles, seed, World.OVERWORLD);
    }

    BoardMap(HexGrid grid, Tile[] tiles, long seed, World world) {
        this.world = world;
        this.grid = grid;
        this.tiles = tiles;
        this.seed = seed;
        gateways = IntStream.range(0, tiles.length).filter(this::isGateway).toArray();
    }

    public HexGrid grid() {
        return grid;
    }

    public World world() {
        return world;
    }

    public long seed() {
        return seed;
    }

    /** @param cleared las casillas en las que se ha construido */
    Sight.Panorama panorama(BitSet cleared) {
        Sight.Panorama last = panorama;
        if (!last.isOf(cleared)) {
            last = new Sight.Panorama(cleared);
            panorama = last;
        }
        return last;
    }

    public Tile tile(int index) {
        return tiles[index];
    }

    public boolean isGateway(int index) {
        return tiles[index].feature() == Feature.GATEWAY;
    }

    /** Todas las casillas con portal: de cada una se pasa a cualquier otra. No hay que tocar lo que devuelve. */
    int[] gateways() {
        return gateways;
    }

    /** Si es tierra pegada a un mar, una costa o un lago de lava. */
    public boolean isScorching(int index) {
        if (!world.isMolten() || tiles[index].terrain().water) {
            return false;
        }
        for (int d = 0; d < HexGrid.DIRECTIONS; d++) {
            int nb = grid.neighbor(index, d);
            if (nb >= 0 && tiles[nb].isNavigable()) {
                return true;
            }
        }
        return false;
    }

    /** Acepta cualquier columna (da la vuelta) y cualquier fila (mas alla de los polos solo hay hielo). */
    public Tile tile(int col, int row) {
        return grid.validRow(row) ? tiles[grid.index(col, row)] : BEYOND_POLES;
    }
}
