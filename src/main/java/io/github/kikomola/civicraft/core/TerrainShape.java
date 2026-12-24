package io.github.kikomola.civicraft.core;

/**
 * Relieve en bloques de cada casilla. Lo usan el generador del mundo y la camara del cliente (para
 * saber que casilla hay bajo el raton), por eso es una funcion pura del mapa.
 */
public final class TerrainShape {
    /** Bloque superior de una casilla llana de tierra. */
    public static final int LAND_Y = 64;
    /** Bloque superior del agua. */
    public static final int WATER_Y = 63;

    private final BoardMap map;
    private final Noise noise;

    public TerrainShape(BoardMap map) {
        this.map = map;
        this.noise = new Noise(Noise.mix(map.seed() + 99));
    }

    /**
     * Columna de bloques.
     *
     * @param col       columna de la casilla, sin envolver
     * @param topY      bloque solido mas alto
     * @param shore     distancia en bloques a la casilla de agua (o de tierra, si esta es de agua) mas cercana
     * @param edge      distancia en bloques al borde de la casilla
     */
    public record Column(int col, int row, Tile tile, int topY, double shore, double edge) {
        /** Altura de la superficie visible, contando el agua. */
        public int surfaceY() {
            return tile.terrain().water ? WATER_Y : topY;
        }
    }

    public Column column(int blockX, int blockZ) {
        double x = blockX + 0.5;
        double z = blockZ + 0.5;
        HexGrid.Cell cell = HexGrid.cellAt(x, z);
        Tile tile = map.tile(cell.col(), cell.row());
        double cx = HexGrid.centerX(cell.col(), cell.row());
        double cz = HexGrid.centerZ(cell.row());
        double own = sq(x - cx) + sq(z - cz);

        double edge = Double.MAX_VALUE;
        double shore = Double.MAX_VALUE;
        double lower = Double.MAX_VALUE; // borde con la casilla mas cercana de menor relieve
        for (int d = 0; d < HexGrid.DIRECTIONS; d++) {
            int nc = HexGrid.neighborCol(cell.col(), cell.row(), d);
            int nr = HexGrid.neighborRow(cell.row(), d);
            double nx = HexGrid.centerX(nc, nr);
            double nz = HexGrid.centerZ(nr);
            double toBorder = (sq(x - nx) + sq(z - nz) - own) / (2 * Math.sqrt(sq(nx - cx) + sq(nz - cz)));
            edge = Math.min(edge, toBorder);
            Tile nb = map.tile(nc, nr);
            if (nb.terrain().water != tile.terrain().water) {
                shore = Math.min(shore, toBorder);
            }
            if (nb.relief().ordinal() < tile.relief().ordinal() || nb.terrain().water) {
                lower = Math.min(lower, toBorder);
            }
        }
        return new Column(cell.col(), cell.row(), tile, topY(tile, blockX, blockZ, shore, lower), shore, edge);
    }

    private int topY(Tile tile, int blockX, int blockZ, double shore, double lower) {
        // El ruido se evalua en la vuelta canonica para que todas las copias del tablero sean iguales.
        int wx = Math.floorMod(blockX, map.grid().widthInBlocks());
        double rough = noise.sample(wx * 0.23 + 0.5, 0.5, blockZ * 0.23 + 0.5);
        double gentle = noise.sample(wx * 0.11 + 0.5, 7.5, blockZ * 0.11 + 0.5);
        return switch (tile.terrain()) {
            case OCEAN -> WATER_Y - 3 - (int) Math.round(6 * smooth(shore / 6) + rough * 2);
            case COAST -> WATER_Y - 1 - (int) Math.round(3 * smooth(shore / 7) + Math.max(0, rough));
            case LAKE -> WATER_Y - 1 - (int) Math.round(2 * smooth(shore / 5));
            case POLAR_ICE -> LAND_Y + 1 + (int) Math.round(Math.max(0, gentle + 0.2) * 6);
            default -> LAND_Y + switch (tile.relief()) {
                case FLAT -> 0;
                case HILLS -> (int) Math.round(smooth(lower / 5) * (3.4 + gentle * 2.5));
                case MOUNTAIN -> (int) Math.round(smooth(lower / 8.5) * (17 + rough * 9));
            };
        };
    }

    private static double smooth(double t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }

    private static double sq(double v) {
        return v * v;
    }
}
