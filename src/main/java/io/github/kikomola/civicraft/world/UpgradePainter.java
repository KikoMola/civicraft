package io.github.kikomola.civicraft.world;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import io.github.kikomola.civicraft.core.Board;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Lo que se ve en una ciudad cuando mejora un edificio: el molino, el invernadero, la armeria y la academia. */
final class UpgradePainter {
    private final Board board;
    private final Canvas canvas;
    private final Style style;
    private final Block cloth;

    /** @param cloth lana del color de su dueno */
    UpgradePainter(Board board, Canvas canvas, Style style, Block cloth) {
        this.board = board;
        this.canvas = canvas;
        this.style = style;
        this.cloth = cloth;
    }

    /** Un invernadero de siete por siete, con la puerta al sur. @param dress lo que se cultiva en ese mundo */
    static Blueprint greenhouse(Style style, Map<Block, Block> dress) {
        int side = 7;
        List<Blueprint.Piece> pieces = new ArrayList<>();
        for (int x = 0; x < side; x++) {
            for (int z = 0; z < side; z++) {
                int rim = Math.min(Math.min(x, side - 1 - x), Math.min(z, side - 1 - z));
                boolean corner = rim == 0 && (x == 0 || x == side - 1) && (z == 0 || z == side - 1);
                boolean door = x == side / 2 && z == side - 1;
                if (rim > 0) {
                    boolean aisle = x == side / 2;
                    add(pieces, x, -1, z, aisle ? Scenery.dress(dress, Blocks.WATER.defaultBlockState())
                            : Scenery.dress(dress, Blocks.FARMLAND.defaultBlockState()));
                    Block crop = x == 1 ? Blocks.PUMPKIN : x == side - 2 ? Blocks.CARROTS : Blocks.WHEAT;
                    BlockState ripe = crop instanceof CropBlock plant ? plant.getStateForAge(plant.getMaxAge()) : crop.defaultBlockState();
                    if (!aisle && (crop != Blocks.PUMPKIN || z % 2 == 0)) {
                        add(pieces, x, 0, z, Scenery.dress(dress, ripe));
                    }
                } else if (!door) {
                    add(pieces, x, 0, z, (corner ? style.stake() : style.planks()).defaultBlockState());
                    add(pieces, x, 1, z, (corner ? style.stake() : Blocks.GLASS).defaultBlockState());
                    add(pieces, x, 2, z, (corner ? style.stake() : Blocks.GLASS).defaultBlockState());
                } else {
                    add(pieces, x, 2, z, style.planks().defaultBlockState());
                }
                // Tejado de cristal en escalera, con la cumbrera de madera.
                int slope = Math.min(x, side - 1 - x);
                add(pieces, x, 3 + slope, z, slope == side / 2 ? style.stake().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z)
                        : Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState());
                for (int y = 3; y < 3 + slope && (z == 0 || z == side - 1); y++) {
                    add(pieces, x, y, z, Blocks.GLASS.defaultBlockState());
                }
            }
        }
        return new Blueprint(side, side, Direction.SOUTH, pieces);
    }

    private static void add(List<Blueprint.Piece> pieces, int x, int y, int z, BlockState state) {
        pieces.add(new Blueprint.Piece(new BlockPos(x, y, z), state));
    }

    /** Un molino de viento de tres por tres con las aspas al sur. @param x su centro */
    void mill(int x, int z) {
        int y = ground(x, z);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                boolean corner = dx != 0 && dz != 0;
                for (int i = board.shape().column(x + dx, z + dz).topY() + 1 - y; i < 8; i++) {
                    put(x + dx, y + i, z + dz, corner ? style.stake() : i < 3 ? style.wall() : style.planks());
                }
                put(x + dx, y + 8, z + dz, dx == 0 && dz == 0 ? style.planks() : style.stake());
            }
        }
        put(x, y + 9, z, style.planks());
        put(x, y + 10, z, style.fence());
        int hub = y + 7;
        int front = z + 2;
        put(x, hub, front, style.stake());
        int[][] arms = {{1, 0}, {0, 1}, {-1, 0}, {0, -1}};
        for (int[] arm : arms) {
            for (int i = 1; i <= 4; i++) {
                put(x + arm[0] * i, hub + arm[1] * i, front, style.fence());
                // La vela, siempre del mismo lado para que parezca que gira.
                put(x + arm[0] * i - arm[1], hub + arm[1] * i + arm[0], front, i == 4 ? cloth : Blocks.WHITE_WOOL);
            }
        }
    }

    /** La forja de la armeria: horno con su chimenea, yunque y piedra de afilar, bajo un cobertizo. @param x su esquina noroeste */
    void armory(int x, int z) {
        int y = ground(x + 1, z + 1);
        for (int dx = 0; dx < 4; dx++) {
            for (int dz = 0; dz < 3; dz++) {
                boolean post = (dx == 0 || dx == 3) && dz == 2;
                put(x + dx, y - 1, z + dz, style.wall());
                put(x + dx, y, z + dz, post ? style.fence() : Blocks.AIR);
                put(x + dx, y + 1, z + dz, post ? style.fence() : Blocks.AIR);
                put(x + dx, y + 2, z + dz, dz == 1 ? cloth : style.planks());
            }
        }
        for (int i = 0; i < 6; i++) {
            put(x, y + i, z, i == 0 ? Blocks.BLAST_FURNACE : style.wall());
        }
        put(x, y + 6, z, Blocks.CAMPFIRE);
        put(x + 1, y, z, Blocks.IRON_BLOCK);
        put(x + 2, y, z, Blocks.SMITHING_TABLE);
        put(x + 3, y, z, Blocks.IRON_BLOCK);
        put(x + 3, y + 1, z, Blocks.IRON_BLOCK);
        put(x + 2, y, z + 2, Blocks.ANVIL);
    }

    /** El patio de la academia: un cuadrilatero de piedra en el centro y dos columnas con la bandera a los lados de la puerta. */
    void academy(int x, int z) {
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -2; dz <= 4; dz++) {
                double far = Math.hypot(dx, dz - 1);
                if (far < 3.6) {
                    put(x + dx, ground(x + dx, z + dz) - 1, z + dz, far > 2.6 ? style.wall() : far < 0.8 ? cloth : Blocks.POLISHED_ANDESITE);
                }
            }
        }
        for (int side : new int[] {-3, 3}) {
            int y = ground(x + side, z + 5);
            for (int i = 0; i < 7; i++) {
                put(x + side, y + i, z + 5, i < 2 || i == 6 ? style.wall() : style.stake());
            }
            canvas.set(x + side, y + 7, z + 5, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
            for (int i = 3; i < 6; i++) {
                put(x + side, y + i, z + 6, cloth);
            }
        }
    }

    private int ground(int x, int z) {
        return board.shape().column(x, z).surfaceY() + 1;
    }

    private void put(int x, int y, int z, Block block) {
        canvas.set(x, y, z, block.defaultBlockState());
    }
}
