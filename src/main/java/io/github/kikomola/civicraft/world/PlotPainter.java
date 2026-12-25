package io.github.kikomola.civicraft.world;

import io.github.kikomola.civicraft.core.Board;
import io.github.kikomola.civicraft.core.City;
import io.github.kikomola.civicraft.core.Project;
import io.github.kikomola.civicraft.core.TerrainShape;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** Lo que comparten las zonas que ocupan una casilla de tierra entera: los barrios y las maravillas. */
abstract class PlotPainter {
    protected final Board board;
    protected final Canvas canvas;
    protected final City city;
    protected final Style style;
    /** Lana del color de su dueno. */
    protected final Block cloth;

    PlotPainter(Board board, Canvas canvas, City city, Style style) {
        this.board = board;
        this.canvas = canvas;
        this.city = city;
        this.style = style;
        this.cloth = BoardWorld.wool(city.owner());
    }

    /** El suelo, con sus tonos repartidos y un bordillo; en obras, solo el replanteo. */
    protected final void plot(Project zone, boolean finished, Block rim, Block... floor) {
        int tile = city.industry().siteOf(zone);
        for (int x = canvas.pos.getMinBlockX(); x <= canvas.pos.getMaxBlockX(); x++) {
            for (int z = canvas.pos.getMinBlockZ(); z <= canvas.pos.getMaxBlockZ(); z++) {
                TerrainShape.Column column = board.shape().column(x, z);
                if (!board.grid().validRow(column.row()) || board.grid().index(column.col(), column.row()) != tile || column.edge() < 1) {
                    continue;
                }
                boolean border = column.edge() < 2.1;
                int y = column.topY();
                canvas.write(x, y + 1, z, Blocks.AIR.defaultBlockState()); // matojos
                if (finished) {
                    canvas.write(x, y, z, (border ? rim : floor[Math.floorMod(x * 7 + z * 3, floor.length)]).defaultBlockState());
                } else if (border) {
                    canvas.write(x, y, z, Blocks.COARSE_DIRT.defaultBlockState());
                    if (Math.floorMod(x + z, 3) == 0) {
                        canvas.write(x, y + 1, z, style.marker().defaultBlockState());
                    }
                }
            }
        }
    }

    /** Allana un solar. @return la altura a la que se construye */
    protected final int clear(int x, int z, int halfWidth, int halfDepth) {
        int y = board.shape().column(x, z).topY() + 1;
        for (int dx = -halfWidth; dx <= halfWidth; dx++) {
            for (int dz = -halfDepth; dz <= halfDepth; dz++) {
                CityPainter.level(board, canvas, x + dx, y, z + dz, style);
            }
        }
        return y;
    }

    protected final void lamp(int x, int z) {
        stack(x, z, style.fence(), style.fence(), Blocks.LANTERN);
    }

    protected final void stack(int x, int z, Block... blocks) {
        int y = board.shape().column(x, z).surfaceY() + 1;
        for (Block block : blocks) {
            put(x, y++, z, block);
        }
    }

    protected void put(int x, int y, int z, Block block) {
        canvas.set(x, y, z, block.defaultBlockState());
    }
}
