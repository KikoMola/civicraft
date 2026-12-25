package io.github.kikomola.civicraft.world;

import io.github.kikomola.civicraft.core.Board;
import io.github.kikomola.civicraft.core.City;
import io.github.kikomola.civicraft.core.Project;
import io.github.kikomola.civicraft.core.TerrainShape;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * El puerto y el astillero: muelles sobre pilotes al norte y a los lados de su casilla. El centro queda libre para el barco
 * que haya en ella. Mientras se construyen, solo se ven los pilotes y las primeras tablas.
 */
final class HarborPainter {
    private static final int DECK = TerrainShape.WATER_Y + 1;

    private final Board board;
    private final Canvas canvas;
    private final Style style;
    private final City city;

    HarborPainter(Board board, Canvas canvas, City city, Style style) {
        this.board = board;
        this.canvas = canvas;
        this.city = city;
        this.style = style;
    }

    /** @param cx centro de su casilla */
    void paint(Project zone, int cx, int cz) {
        boolean finished = city.industry().has(zone);
        boolean yard = zone == Project.SHIPYARD;
        int tile = city.industry().siteOf(zone);
        for (int dx = -8; dx < 8; dx++) {
            for (int dz = -9; dz <= 5; dz++) {
                if (isDeck(yard, dx, dz) && canvas.contains(cx + dx, cz + dz)) {
                    deck(tile, cx + dx, cz + dz, dx, dz, finished);
                }
            }
        }
        if (!finished) {
            pile(cx - 5, cz - 5, style.planks(), style.planks());
            pile(cx - 4, cz - 5, style.planks());
            pile(cx + 3, cz - 5, Blocks.CRAFTING_TABLE);
        } else if (yard) {
            yard(cx, cz);
        } else {
            harbor(cx, cz);
        }
    }

    /** El muelle del norte y los dos espigones. En el astillero falta la grada, donde se arma el barco. */
    private static boolean isDeck(boolean yard, int dx, int dz) {
        boolean quay = dz <= -4;
        boolean pier = dz <= 4 && (dx <= -6 || dx >= 5);
        return quay || pier && (!yard || dx >= 5);
    }

    private void deck(int tile, int x, int z, int dx, int dz, boolean finished) {
        TerrainShape.Column column = board.shape().column(x, z);
        if (!board.grid().validRow(column.row()) || board.grid().index(column.col(), column.row()) != tile || column.edge() < 0.6) {
            return;
        }
        boolean post = Math.floorMod(dx, 4) == 2 && (dz == -4 || dz == -8) || Math.floorMod(dz, 4) == 0 && (dx == -6 || dx == 5);
        if (post) {
            for (int y = column.topY() + 1; y < DECK; y++) {
                canvas.write(x, y, z, style.stake().defaultBlockState());
            }
        }
        if (post || finished || Math.floorMod(dx * 7 + dz * 3, 5) < 2 && dz <= -4) {
            canvas.write(x, DECK, z, (post ? style.stake() : style.planks()).defaultBlockState());
        }
    }

    /** Lonja con toldo, grua con su carga, barriles y farolas en las puntas. */
    private void harbor(int cx, int cz) {
        Block fence = style.fence();
        Block cloth = BoardWorld.wool(city.owner());
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -7; dz <= -5; dz++) {
                boolean corner = Math.abs(dx) == 2 && dz != -6;
                Block goods = dz != -7 || corner ? null : dx == 0 ? Blocks.BARREL : dx < 0 ? Blocks.CHEST : Blocks.COMPOSTER;
                pile(cx + dx, cz + dz, corner ? fence : goods, corner ? fence : null, Math.floorMod(dx, 2) == 0 ? cloth : Blocks.WHITE_WOOL);
            }
        }
        crane(cx - 5, cz - 4, 1, Blocks.BARREL);
        pile(cx + 4, cz - 5, Blocks.BARREL, Blocks.BARREL);
        pile(cx + 5, cz - 5, Blocks.BARREL);
        pile(cx + 6, cz - 2, Blocks.HAY_BLOCK);
        lamp(cx - 6, cz + 3);
        lamp(cx + 5, cz + 3);
    }

    /** Un barco a medio armar sobre la grada, con la vela del color de su dueno, y la madera que falta por poner. */
    private void yard(int cx, int cz) {
        Block planks = style.planks();
        Block rib = style.fence();
        int keel = DECK + 1;
        for (int dx = -5; dx <= 3; dx++) {
            boolean end = dx == -5 || dx == 3;
            canvas.set(cx + dx, keel, cz - 6, style.stake().defaultBlockState());
            canvas.set(cx + dx, keel + 1, cz - 6, end ? style.stake().defaultBlockState() : Blocks.AIR.defaultBlockState());
            if (end) {
                canvas.set(cx + dx, keel + 2, cz - 6, style.stake().defaultBlockState());
                continue;
            }
            for (int side : new int[] {-1, 1}) {
                canvas.set(cx + dx, keel, cz - 6 + side, planks.defaultBlockState());
                // La proa ya esta forrada; hacia popa aun se ven las cuadernas.
                boolean plated = dx < (side < 0 ? 2 : -1);
                if (plated || Math.floorMod(dx, 2) == 0) {
                    canvas.set(cx + dx, keel + 1, cz - 6 + side, (plated ? planks : rib).defaultBlockState());
                }
                if (Math.floorMod(dx, 2) == 0) {
                    canvas.set(cx + dx, keel + 2, cz - 6 + side, rib.defaultBlockState());
                }
            }
        }
        BlockState cloth = BoardWorld.wool(city.owner()).defaultBlockState();
        for (int y = 1; y <= 7; y++) {
            canvas.set(cx - 2, keel + y, cz - 6, rib.defaultBlockState());
        }
        for (int dx = -4; dx <= 0; dx++) {
            for (int y = 4; y <= 6; y++) {
                canvas.set(cx + dx, keel + y, cz - 5, cloth);
            }
        }
        crane(cx + 6, cz - 4, -1, style.stake());
        pile(cx + 5, cz - 1, planks, planks);
        pile(cx + 6, cz - 1, planks);
        pile(cx + 5, cz, Blocks.STONECUTTER);
        lamp(cx + 5, cz + 3);
    }

    /** @param toward hacia donde cuelga la carga: 1 al este y -1 al oeste */
    private void crane(int x, int z, int toward, Block load) {
        BlockState arm = style.stake().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        for (int i = 1; i <= 5; i++) {
            canvas.set(x, DECK + i, z, style.stake().defaultBlockState());
        }
        for (int i = 1; i <= 3; i++) {
            canvas.set(x + i * toward, DECK + 5, z, arm);
        }
        canvas.set(x + 3 * toward, DECK + 4, z, Blocks.CHAIN.defaultBlockState());
        canvas.set(x + 3 * toward, DECK + 3, z, load.defaultBlockState());
    }

    private void lamp(int x, int z) {
        pile(x, z, style.fence(), style.fence());
        canvas.set(x, DECK + 3, z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
    }

    /** Pila de bloques sobre el muelle; los nulos dejan hueco. */
    private void pile(int x, int z, Block... blocks) {
        for (int i = 0; i < blocks.length; i++) {
            if (blocks[i] != null) {
                canvas.set(x, DECK + 1 + i, z, blocks[i].defaultBlockState());
            }
        }
    }
}
