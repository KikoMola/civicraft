package io.github.kikomola.civicraft.core;

/** Mapa ya generado: inmutable y compartido por generacion de mundo, reglas, camara y minimapas. */
public final class BoardMap {
    private static final Tile BEYOND_POLES = new Tile(Terrain.POLAR_ICE, Relief.FLAT, Feature.NONE);

    private final HexGrid grid;
    private final Tile[] tiles;
    private final long seed;

    BoardMap(HexGrid grid, Tile[] tiles, long seed) {
        this.grid = grid;
        this.tiles = tiles;
        this.seed = seed;
    }

    public HexGrid grid() {
        return grid;
    }

    public long seed() {
        return seed;
    }

    public Tile tile(int index) {
        return tiles[index];
    }

    /** Acepta cualquier columna (da la vuelta) y cualquier fila (mas alla de los polos solo hay hielo). */
    public Tile tile(int col, int row) {
        return grid.validRow(row) ? tiles[grid.index(col, row)] : BEYOND_POLES;
    }
}
