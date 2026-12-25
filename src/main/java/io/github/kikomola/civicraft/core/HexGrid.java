package io.github.kikomola.civicraft.core;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Rejilla hexagonal (punta arriba, filas impares desplazadas) enrollada en un cilindro:
 * las columnas dan la vuelta, las filas no (norte y sur son los polos).
 *
 * <p>Tambien define cuanto ocupa cada casilla en bloques. El ancho es un numero entero de
 * chunks, asi que el tablero se repite exactamente cada {@code cols} chunks en el eje X.
 */
public record HexGrid(int cols, int rows) {
    /** Bloques entre centros de casillas vecinas de una misma fila. */
    public static final int TILE_WIDTH = 16;
    /** Bloques entre filas. Un hexagono regular pediria 13,86; 14 permite trabajar con enteros. */
    public static final int ROW_SPACING = 14;
    /**
     * Vertices de la casilla respecto a su centro (x, z). El borde {@code i} va del vertice {@code i} al
     * {@code i + 1} y da a la direccion {@code i}.
     */
    public static final double[][] CORNERS = {
            {8, -33 / 7.0}, {8, 33 / 7.0}, {0, 65 / 7.0}, {-8, 33 / 7.0}, {-8, -33 / 7.0}, {0, -65 / 7.0}};

    private static final int[][] EVEN_ROW = {{1, 0}, {0, 1}, {-1, 1}, {-1, 0}, {-1, -1}, {0, -1}};
    private static final int[][] ODD_ROW = {{1, 0}, {1, 1}, {0, 1}, {-1, 0}, {0, -1}, {1, -1}};
    public static final int DIRECTIONS = 6;

    public int tileCount() {
        return cols * rows;
    }

    public int wrapCol(int col) {
        return Math.floorMod(col, cols);
    }

    public boolean validRow(int row) {
        return row >= 0 && row < rows;
    }

    public int index(int col, int row) {
        return row * cols + wrapCol(col);
    }

    public int col(int index) {
        return index % cols;
    }

    public int row(int index) {
        return index / cols;
    }

    /** Columna (sin envolver) del vecino en la direccion dada. */
    public static int neighborCol(int col, int row, int dir) {
        return col + ((row & 1) == 0 ? EVEN_ROW : ODD_ROW)[dir][0];
    }

    public static int neighborRow(int row, int dir) {
        return row + EVEN_ROW[dir][1];
    }

    /** Indice del vecino, o -1 si cae mas alla de un polo. */
    public int neighbor(int index, int dir) {
        int row = row(index);
        int nRow = neighborRow(row, dir);
        return validRow(nRow) ? index(neighborCol(col(index), row, dir), nRow) : -1;
    }

    /** Casillas a no mas de {@code radius} de otra, ella incluida, de la mas cercana a la mas lejana. */
    public List<Integer> within(int center, int radius) {
        Set<Integer> found = new LinkedHashSet<>(List.of(center));
        List<Integer> ring = List.of(center);
        for (int i = 0; i < radius; i++) {
            List<Integer> next = new ArrayList<>();
            for (int tile : ring) {
                for (int d = 0; d < DIRECTIONS; d++) {
                    int nb = neighbor(tile, d);
                    if (nb >= 0 && found.add(nb)) {
                        next.add(nb);
                    }
                }
            }
            ring = next;
        }
        return new ArrayList<>(found);
    }

    /** Distancia en casillas por el camino mas corto, cruzando el borde este-oeste si conviene. */
    public int distance(int a, int b) {
        int best = Integer.MAX_VALUE;
        for (int shift = -cols; shift <= cols; shift += cols) {
            best = Math.min(best, flatDistance(col(a), row(a), col(b) + shift, row(b)));
        }
        return best;
    }

    private static int flatDistance(int c1, int r1, int c2, int r2) {
        int q1 = c1 - (r1 - (r1 & 1)) / 2;
        int q2 = c2 - (r2 - (r2 & 1)) / 2;
        int dq = q1 - q2;
        int dr = r1 - r2;
        return (Math.abs(dq) + Math.abs(dr) + Math.abs(dq + dr)) / 2;
    }

    // --- Conversion a bloques ---

    public int widthInBlocks() {
        return cols * TILE_WIDTH;
    }

    public int depthInBlocks() {
        return rows * ROW_SPACING;
    }

    public static double centerX(int col, int row) {
        return col * TILE_WIDTH + TILE_WIDTH / 2.0 + ((row & 1) == 0 ? 0 : TILE_WIDTH / 2.0);
    }

    /** El centro de una casilla de este a oeste. */
    double centerX(int index) {
        return centerX(col(index), row(index));
    }

    public static double centerZ(int row) {
        return row * ROW_SPACING + ROW_SPACING / 2.0;
    }

    /** Copia de {@code x} mas cercana a {@code reference} en un tablero que se repite cada vuelta. */
    public double nearestCopyX(double x, double reference) {
        double width = widthInBlocks();
        return x + Math.rint((reference - x) / width) * width;
    }

    /** Casilla bajo un punto. La columna no se envuelve y la fila puede estar fuera del tablero. */
    public static Cell cellAt(double x, double z) {
        int guess = (int) Math.floor(z / ROW_SPACING);
        int bestCol = 0;
        int bestRow = 0;
        double best = Double.MAX_VALUE;
        for (int row = guess - 1; row <= guess + 1; row++) {
            int col = (int) Math.floor((x - ((row & 1) == 0 ? 0 : TILE_WIDTH / 2.0)) / TILE_WIDTH);
            double dx = x - centerX(col, row);
            double dz = z - centerZ(row);
            double d = dx * dx + dz * dz;
            if (d < best) {
                best = d;
                bestCol = col;
                bestRow = row;
            }
        }
        return new Cell(bestCol, bestRow);
    }

    public record Cell(int col, int row) {
    }
}
