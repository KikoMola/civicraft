package io.github.kikomola.civicraft.world;

import java.util.Random;

import io.github.kikomola.civicraft.core.Board;
import io.github.kikomola.civicraft.core.City;
import io.github.kikomola.civicraft.core.Project;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** El nido del dragon y los withers: un cerco de ramas y huesos entre agujas de obsidiana. En medio cabe quien se pose. */
final class RoostPainter extends PlotPainter {
    /** Hasta donde llega el cerco desde el centro. */
    private static final double OUTER = 5.6;
    private static final double INNER = 4.2;
    private static final Block[] TWIGS = {Blocks.DARK_OAK_WOOD, Blocks.MANGROVE_ROOTS, Blocks.DARK_OAK_WOOD, Blocks.BONE_BLOCK};

    RoostPainter(Board board, Canvas canvas, City city, Style style) {
        super(board, canvas, city, style);
    }

    /** @param cx centro de su casilla */
    void paint(int cx, int cz) {
        boolean finished = city.industry().has(Project.ROOST);
        plot(Project.ROOST, finished, Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.BLACKSTONE, Blocks.BASALT, Blocks.BLACKSTONE);
        if (!finished) {
            stack(cx - 3, cz - 3, Blocks.OBSIDIAN, Blocks.OBSIDIAN);
            stack(cx - 2, cz - 3, Blocks.OBSIDIAN);
            stack(cx + 3, cz - 3, Blocks.CRAFTING_TABLE);
            return;
        }
        for (int dx = -6; dx <= 6; dx++) {
            for (int dz = -6; dz <= 6; dz++) {
                double radius = Math.hypot(dx, dz);
                if (radius > OUTER) {
                    continue;
                }
                int wear = new Random(dx * 31L + dz * 1009L).nextInt(100);
                int y = board.shape().column(cx + dx, cz + dz).topY();
                if (radius <= INNER) {
                    put(cx + dx, y, cz + dz, wear < 55 ? Blocks.SOUL_SOIL : wear < 80 ? Blocks.SOUL_SAND : Blocks.END_STONE);
                } else {
                    // Por delante, mas bajo: que se vea quien hay dentro.
                    for (int i = 0; i < (dz > 1 ? 1 : wear < 40 ? 3 : 2); i++) {
                        put(cx + dx, y + 1 + i, cz + dz, TWIGS[(wear + i) % TWIGS.length]);
                    }
                }
            }
        }
        spire(cx - 4, cz - 5, 7);
        spire(cx + 4, cz - 5, 9);
        lamp(cx - 5, cz + 4);
        lamp(cx + 4, cz + 4);
    }

    /** Una aguja como las de El End, con la lana de su pueblo arriba. */
    private void spire(int x, int z, int height) {
        int y = clear(x, z, 1, 1);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                boolean corner = dx != 0 && dz != 0;
                for (int i = 0; i < height - (corner ? 3 : 0); i++) {
                    put(x + dx, y + i, z + dz, (i + dx + dz) % 5 == 2 ? Blocks.CRYING_OBSIDIAN : Blocks.OBSIDIAN);
                }
            }
        }
        put(x, y + height, z, cloth);
        put(x, y + height + 1, z, Blocks.END_ROD);
    }
}
