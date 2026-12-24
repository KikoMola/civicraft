package io.github.kikomola.civicraft.world;

import java.util.Random;

import io.github.kikomola.civicraft.core.Barbarians;
import io.github.kikomola.civicraft.core.Board;
import io.github.kikomola.civicraft.core.Camp;
import io.github.kikomola.civicraft.core.HexGrid;
import io.github.kikomola.civicraft.core.TerrainShape;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Los campamentos de los barbaros: las ruinas de una mazmorra, dos toldos y una hoguera, con sitio en medio para quien lo guarda. */
final class CampPainter {
    private static final int RADIUS = 9;

    private final Board board;

    CampPainter(Board board) {
        this.board = board;
    }

    /** Si algun bloque del campamento puede caer en ese chunk o en una de sus copias. */
    static boolean touches(HexGrid grid, Camp camp, ChunkPos pos) {
        return CityPainter.near(grid, camp.tile(), pos, RADIUS);
    }

    void paint(Canvas plain, Camp camp) {
        Canvas canvas = plain.dressed(Scenery.dress(board.setup().world()));
        HexGrid grid = board.grid();
        int row = grid.row(camp.tile());
        int cx = (int) grid.nearestCopyX(HexGrid.centerX(grid.col(camp.tile()), row), canvas.pos.getMinBlockX() + 8);
        int cz = (int) HexGrid.centerZ(row);
        Random random = new Random(board.map().seed() ^ camp.tile() * 6007L);
        for (int dx = -7; dx <= 7; dx++) {
            for (int dz = -7; dz <= 6; dz++) {
                boolean trodden = Math.hypot(dx, dz) < 5.5 + random.nextDouble() * 2;
                TerrainShape.Column column = board.shape().column(cx + dx, cz + dz);
                if (trodden && !column.tile().terrain().water) {
                    canvas.set(cx + dx, column.topY(), cz + dz, (random.nextInt(3) == 0 ? Blocks.ROOTED_DIRT : Blocks.COARSE_DIRT).defaultBlockState());
                    canvas.set(cx + dx, column.topY() + 1, cz + dz, Blocks.AIR.defaultBlockState()); // matojos
                }
            }
        }
        int base = board.shape().column(cx, cz - 5).surfaceY() + 1;
        // La mazmorra: tres paredes comidas por el tiempo y, dentro, el generador.
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -7; dz <= -4; dz++) {
                boolean corner = Math.abs(dx) == 3 && dz == -7;
                boolean wall = Math.abs(dx) == 3 || dz == -7;
                int tall = corner ? 4 : wall ? 1 + random.nextInt(3) : 0;
                for (int y = Math.min(base - 1, board.shape().column(cx + dx, cz + dz).topY()); y < base; y++) {
                    canvas.set(cx + dx, y, cz + dz, stone(random));
                }
                for (int y = base; y < base + 4; y++) {
                    canvas.set(cx + dx, y, cz + dz, Blocks.AIR.defaultBlockState());
                }
                for (int i = 0; i < tall; i++) {
                    canvas.set(cx + dx, base + i, cz + dz, stone(random));
                }
            }
        }
        canvas.set(cx, base, cz - 5, Blocks.SPAWNER.defaultBlockState());
        canvas.set(cx - 2, base, cz - 6, Blocks.COBWEB.defaultBlockState());
        canvas.set(cx + 2, base, cz - 6, Blocks.BONE_BLOCK.defaultBlockState());
        canvas.set(cx + 2, base + 1, cz - 6, Blocks.COBWEB.defaultBlockState());
        Block cloth = BoardWorld.wool(Barbarians.OWNER);
        for (int z = cz + 1; z <= cz + 3; z++) {
            stack(canvas, cx - 6, z, cloth);
            stack(canvas, cx - 5, z, Blocks.AIR, Blocks.GRAY_WOOL);
            stack(canvas, cx - 4, z, cloth);
        }
        stack(canvas, cx + 5, cz + 2, Blocks.BONE_BLOCK, Blocks.BONE_BLOCK);
        stack(canvas, cx + 6, cz + 1, Blocks.BONE_BLOCK);
        int fire = board.shape().column(cx + 3, cz + 4).surfaceY() + 1;
        canvas.set(cx + 3, fire, cz + 4, Blocks.SOUL_CAMPFIRE.defaultBlockState().setValue(CampfireBlock.SIGNAL_FIRE, true));
        // Un estandarte en la esquina, para que se vea de lejos.
        for (int i = 4; i < 9; i++) {
            canvas.set(cx + 3, base + i, cz - 7, Blocks.DARK_OAK_FENCE.defaultBlockState());
        }
        for (int i = 0; i < 3; i++) {
            canvas.set(cx + 4 + i, base + 7, cz - 7, cloth.defaultBlockState());
            if (i < 2) {
                canvas.set(cx + 4 + i, base + 6, cz - 7, cloth.defaultBlockState());
            }
        }
    }

    private static BlockState stone(Random random) {
        int wear = random.nextInt(100);
        return (wear < 45 ? Blocks.MOSSY_COBBLESTONE : wear < 90 ? Blocks.COBBLESTONE : Blocks.CRACKED_STONE_BRICKS).defaultBlockState();
    }

    /** Pila de bloques sobre el terreno. */
    private void stack(Canvas canvas, int x, int z, Block... blocks) {
        int y = board.shape().column(x, z).surfaceY() + 1;
        for (Block block : blocks) {
            canvas.set(x, y++, z, block.defaultBlockState());
        }
    }
}
