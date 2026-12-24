package io.github.kikomola.civicraft.client;

import io.github.kikomola.civicraft.core.Board;
import io.github.kikomola.civicraft.core.TerrainShape;
import net.minecraft.util.Mth;

/**
 * Altura de la superficie bloque a bloque, calculada una sola vez. La rejilla consulta miles de
 * puntos por fotograma y el relieve no cambia.
 */
final class SurfaceCache {
    private static final int WATER = 0x80;

    private final Board board;
    private final int width;
    private final int depth;
    /** 0 = sin calcular; si no, Y del bloque superior y un bit que indica agua. */
    private final byte[] cells;

    SurfaceCache(Board board) {
        this.board = board;
        this.width = board.grid().widthInBlocks();
        this.depth = board.grid().depthInBlocks();
        this.cells = new byte[width * depth];
    }

    private static int encode(TerrainShape.Column column) {
        return column.surfaceY() | (column.tile().terrain().water ? WATER : 0);
    }

    /** Altura a la que apoya algo en ese punto. */
    double at(double x, double z) {
        int bx = Mth.floor(x);
        int bz = Mth.floor(z);
        int value;
        if (bz < 0 || bz >= depth) {
            value = encode(board.shape().column(bx, bz));
        } else {
            int index = bz * width + Math.floorMod(bx, width);
            if (cells[index] == 0) {
                cells[index] = (byte) encode(board.shape().column(bx, bz));
            }
            value = cells[index] & 0xFF;
        }
        return (value & 0x7F) + ((value & WATER) != 0 ? 0.9 : 1);
    }
}
