package io.github.kikomola.civicraft.world;

import io.github.kikomola.civicraft.core.Board;
import io.github.kikomola.civicraft.core.Feature;
import io.github.kikomola.civicraft.core.HexGrid;
import io.github.kikomola.civicraft.core.Relief;
import io.github.kikomola.civicraft.core.Terrain;
import io.github.kikomola.civicraft.core.TerrainShape;
import io.github.kikomola.civicraft.core.Tile;
import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChorusPlantBlock;
import net.minecraft.world.level.block.EndRodBlock;
import net.minecraft.world.level.block.state.BlockState;

/** El End: islas que flotan sobre la nada, con arboles corales, cristales y portales. */
final class EndScenery extends Scenery {
    /** Un tallo coral recto. */
    static final BlockState STEM = Blocks.CHORUS_PLANT.defaultBlockState().setValue(ChorusPlantBlock.UP, true).setValue(ChorusPlantBlock.DOWN, true);
    /** Bloques de fondo que tienen las islas en el centro. */
    private static final int DEEPEST = 20;
    /** Donde se alzan los pilares de un portal, desde su centro, y lo que ocupa el portal. */
    private static final double PILLARS = 5.2;
    private static final double POOL = 3;

    static final Map<Block, Block> DRESS = Map.ofEntries(
            // Huertos corales con riego de luz
            Map.entry(Blocks.FARMLAND, Blocks.END_STONE_BRICKS), Map.entry(Blocks.WATER, Blocks.PEARLESCENT_FROGLIGHT), Map.entry(Blocks.WHEAT, Blocks.CHORUS_PLANT),
            Map.entry(Blocks.CARROTS, Blocks.CHORUS_FLOWER), Map.entry(Blocks.POTATOES, Blocks.CHORUS_PLANT),
            Map.entry(Blocks.BEETROOTS, Blocks.CHORUS_FLOWER), Map.entry(Blocks.PUMPKIN, Blocks.CHORUS_FLOWER),
            Map.entry(Blocks.HAY_BLOCK, Blocks.PURPUR_BLOCK), Map.entry(Blocks.DIRT_PATH, Blocks.PURPUR_BLOCK),
            Map.entry(Blocks.CARVED_PUMPKIN, Blocks.JACK_O_LANTERN),
            // Suelo
            Map.entry(Blocks.COARSE_DIRT, Blocks.END_STONE), Map.entry(Blocks.ROOTED_DIRT, Blocks.END_STONE), Map.entry(Blocks.MUD, Blocks.MYCELIUM),
            Map.entry(Blocks.GRAVEL, Blocks.END_STONE), Map.entry(Blocks.SHORT_GRASS, Blocks.RED_MUSHROOM), Map.entry(Blocks.OXEYE_DAISY, Blocks.BROWN_MUSHROOM),
            // Madera
            Map.entry(Blocks.OAK_LOG, Blocks.PURPUR_PILLAR), Map.entry(Blocks.OAK_PLANKS, Blocks.PURPUR_BLOCK), Map.entry(Blocks.OAK_FENCE, Blocks.BIRCH_FENCE),
            Map.entry(Blocks.SPRUCE_LOG, Blocks.PURPUR_PILLAR), Map.entry(Blocks.SPRUCE_PLANKS, Blocks.PURPUR_BLOCK),
            Map.entry(Blocks.SPRUCE_FENCE, Blocks.BIRCH_FENCE), Map.entry(Blocks.STRIPPED_ACACIA_LOG, Blocks.PURPUR_PILLAR),
            Map.entry(Blocks.ACACIA_PLANKS, Blocks.PURPUR_BLOCK), Map.entry(Blocks.ACACIA_FENCE, Blocks.BIRCH_FENCE),
            Map.entry(Blocks.DARK_OAK_FENCE, Blocks.NETHER_BRICK_FENCE),
            // Piedra y minerales
            Map.entry(Blocks.STONE, Blocks.OBSIDIAN), Map.entry(Blocks.COBBLESTONE, Blocks.END_STONE_BRICKS), Map.entry(Blocks.ANDESITE, Blocks.OBSIDIAN),
            Map.entry(Blocks.COAL_ORE, Blocks.CRYING_OBSIDIAN), Map.entry(Blocks.COAL_BLOCK, Blocks.AMETHYST_BLOCK),
            Map.entry(Blocks.RAW_IRON_BLOCK, Blocks.CRYING_OBSIDIAN), Map.entry(Blocks.IRON_ORE, Blocks.CRYING_OBSIDIAN),
            Map.entry(Blocks.MOSSY_COBBLESTONE, Blocks.END_STONE_BRICKS), Map.entry(Blocks.CRACKED_STONE_BRICKS, Blocks.PURPUR_BLOCK),
            Map.entry(Blocks.COBWEB, Blocks.END_ROD));

    EndScenery(Board board) {
        super(board);
    }

    // --- Suelo ---

    @Override
    void column(Canvas canvas, int x, int z, TerrainShape.Column column, Feature feature, RandomSource random) {
        Tile tile = column.tile();
        Terrain terrain = tile.terrain();
        if (!tile.isLand()) {
            return; // nada
        }
        int top = column.topY();
        // Por debajo las islas se afilan hacia el borde, con colgajos de roca.
        double ragged = Math.sin(x % lap * 0.7 + Math.sin(z * 0.45) * 2) + Math.cos(z * 0.8 + Math.sin(x % lap * 0.35) * 2);
        int depth = (int) Math.min(DEEPEST, 2 + Math.max(0, Math.min(column.shore(), DEEPEST) * 1.15 + ragged * 1.6));
        for (int y = Math.max(FLOOR_Y, TerrainShape.LAND_Y - depth); y < top; y++) {
            canvas.set(x, y, z, Blocks.END_STONE.defaultBlockState());
        }
        if (tile.relief() == Relief.MOUNTAIN) {
            for (int y = TerrainShape.LAND_Y + 1; y <= top; y++) {
                canvas.set(x, y, z, rock(terrain, y, random));
            }
            if (top <= TerrainShape.LAND_Y + 1) {
                canvas.set(x, top, z, ground(tile, feature, x % lap, z).defaultBlockState());
            }
            return;
        }
        double fromCenter = distanceToCenter(x, z, column);
        if (feature == Feature.GATEWAY) {
            gateway(canvas, x, z, fromCenter, x + 0.5 - centerX(column), z + 0.5 - centerZ(column));
            return;
        }
        boolean rim = column.shore() < 1.2 && tile.relief() == Relief.FLAT;
        canvas.set(x, top, z, (rim ? Blocks.END_STONE : ground(tile, feature, x % lap, z)).defaultBlockState());
        if (feature == Feature.OASIS) {
            garden(canvas, x, z, fromCenter + random.nextDouble() * 0.8, random);
        } else if (feature == Feature.MARSH && column.edge() > 1.3) {
            crack(canvas, x, z, top, Math.sin(x % lap * 0.9) + Math.cos(z * 0.8), random);
        } else if (!rim) {
            grow(canvas, x, top + 1, z, tile, feature, random, fromCenter);
        }
    }

    private static double centerX(TerrainShape.Column column) {
        return HexGrid.centerX(column.col(), column.row());
    }

    private static double centerZ(TerrainShape.Column column) {
        return HexGrid.centerZ(column.row());
    }

    /** Un estanque de estrellas, que anade el cliente, con su brocal y cuatro pilares alrededor. */
    private static void gateway(Canvas canvas, int x, int z, double fromCenter, double dx, double dz) {
        int y = TerrainShape.LAND_Y;
        boolean pillar = Math.abs(Math.abs(dx) - PILLARS * 0.7) < 0.75 && Math.abs(Math.abs(dz) - PILLARS * 0.7) < 0.75;
        canvas.set(x, y, z, (fromCenter < POOL ? Blocks.BLACK_CONCRETE : fromCenter < PILLARS + 1 ? Blocks.OBSIDIAN : Blocks.END_STONE).defaultBlockState());
        if (pillar) {
            for (int dy = 1; dy <= 4; dy++) {
                canvas.set(x, y + dy, z, (dy == 4 ? Blocks.CRYING_OBSIDIAN : Blocks.OBSIDIAN).defaultBlockState());
            }
            canvas.set(x, y + 5, z, Blocks.END_ROD.defaultBlockState().setValue(EndRodBlock.FACING, Direction.UP));
        } else if (fromCenter >= POOL && fromCenter < POOL + 1.1) {
            canvas.set(x, y + 1, z, Blocks.PURPUR_SLAB.defaultBlockState());
        }
    }

    /** Un claro de luz. */
    private static void garden(Canvas canvas, int x, int z, double fromCenter, RandomSource random) {
        if (fromCenter < 3.2) {
            canvas.set(x, TerrainShape.LAND_Y, z, (random.nextInt(4) == 0 ? Blocks.SEA_LANTERN : Blocks.PEARLESCENT_FROGLIGHT).defaultBlockState());
        } else if (fromCenter < 6) {
            canvas.set(x, TerrainShape.LAND_Y, z, Blocks.PURPUR_BLOCK.defaultBlockState());
        }
    }

    /** Grietas por las que se cuela el brillo del ender. */
    private static void crack(Canvas canvas, int x, int z, int top, double wave, RandomSource random) {
        if (wave > 0.75) {
            canvas.set(x, top, z, (random.nextInt(3) == 0 ? Blocks.VERDANT_FROGLIGHT : Blocks.WARPED_WART_BLOCK).defaultBlockState());
        } else if (wave > 0.1) {
            canvas.set(x, top, z, Blocks.PRISMARINE.defaultBlockState());
        }
    }

    private static Block ground(Tile tile, Feature feature, int x, int z) {
        double patch = Math.sin(x * 0.55 + Math.sin(z * 0.31) * 2) + Math.cos(z * 0.6 + Math.sin(x * 0.27) * 2);
        return switch (tile.terrain()) {
            case GRASSLAND -> patch > 1.6 ? Blocks.END_STONE : Blocks.MYCELIUM;
            case DESERT -> patch > 1.3 ? Blocks.DIORITE : Blocks.CALCITE;
            case TUNDRA -> patch > 1.3 ? Blocks.CRYING_OBSIDIAN : Blocks.PURPLE_TERRACOTTA;
            case SNOW -> patch > 1.4 ? Blocks.PURPUR_BLOCK : Blocks.AMETHYST_BLOCK;
            default -> patch > 1.6 ? Blocks.SANDSTONE : Blocks.END_STONE;
        };
    }

    private static BlockState rock(Terrain terrain, int y, RandomSource random) {
        int height = y - TerrainShape.LAND_Y;
        if (terrain == Terrain.SNOW || terrain == Terrain.TUNDRA) {
            return (random.nextInt(5) == 0 ? Blocks.CRYING_OBSIDIAN : height > 9 ? Blocks.AMETHYST_BLOCK : Blocks.PURPLE_TERRACOTTA).defaultBlockState();
        }
        if (height < 3 + random.nextInt(3)) {
            return Blocks.END_STONE.defaultBlockState();
        }
        return (random.nextInt(14) == 0 ? Blocks.CRYING_OBSIDIAN : Blocks.OBSIDIAN).defaultBlockState();
    }

    private static void grow(Canvas canvas, int x, int y, int z, Tile tile, Feature feature, RandomSource random, double fromCenter) {
        int roll = random.nextInt(200);
        if (fromCenter < 3) {
            return;
        }
        switch (tile.terrain()) {
            case GRASSLAND -> {
                if (roll < 5) {
                    canvas.set(x, y, z, (roll < 3 ? Blocks.BROWN_MUSHROOM : Blocks.RED_MUSHROOM).defaultBlockState());
                }
            }
            case PLAINS -> {
                if (roll < 2) {
                    trunk(canvas, x, y, z, 1 + roll, Blocks.END_STONE);
                }
            }
            case SNOW -> {
                if (roll < 9) {
                    canvas.set(x, y, z, (roll < 4 ? Blocks.AMETHYST_CLUSTER : Blocks.LARGE_AMETHYST_BUD).defaultBlockState());
                }
            }
            case TUNDRA -> {
                if (roll < 3) {
                    trunk(canvas, x, y, z, 1 + random.nextInt(3), Blocks.OBSIDIAN);
                }
            }
            default -> {
            }
        }
    }

    // --- Arboles ---

    @Override
    int trees(Feature feature) {
        return switch (feature) {
            case FOREST -> 7;
            case JUNGLE -> 6;
            case OASIS -> 5;
            case MARSH -> 1;
            default -> 0;
        };
    }

    @Override
    void tree(Canvas canvas, Tile tile, int x, int y, int z, int size, boolean variant) {
        switch (tile.feature()) {
            case JUNGLE -> crystal(canvas, x, y, z, 3 + size, variant);
            case OASIS -> {
                trunk(canvas, x, y, z, 1 + size, Blocks.PURPUR_PILLAR);
                canvas.set(x, y + 1 + size, z, Blocks.END_ROD.defaultBlockState());
            }
            default -> chorus(canvas, x, y, z, 3 + size, variant);
        }
    }

    /** Un arbol coral: un tallo con uno o dos brazos acabados en flor. */
    private static void chorus(Canvas canvas, int x, int y, int z, int height, boolean wide) {
        for (int dy = 0; dy < height; dy++) {
            canvas.set(x, y + dy, z, STEM);
        }
        canvas.set(x, y + height, z, Blocks.CHORUS_FLOWER.defaultBlockState());
        Direction side = Direction.from2DDataValue(Math.floorMod(x * 7 + z * 3, 4));
        branch(canvas, x, y + height - 2, z, side, wide ? 2 : 1);
        if (height > 3) {
            branch(canvas, x, y + height - 1, z, side.getOpposite(), 1);
        }
    }

    private static void branch(Canvas canvas, int x, int y, int z, Direction side, int rise) {
        int bx = x + side.getStepX();
        int bz = z + side.getStepZ();
        BlockState joint = Blocks.CHORUS_PLANT.defaultBlockState();
        canvas.set(x, y, z, STEM.setValue(ChorusPlantBlock.PROPERTY_BY_DIRECTION.get(side), true));
        canvas.set(bx, y, bz, joint.setValue(ChorusPlantBlock.PROPERTY_BY_DIRECTION.get(side.getOpposite()), true).setValue(ChorusPlantBlock.UP, true));
        for (int dy = 1; dy < rise; dy++) {
            canvas.set(bx, y + dy, bz, STEM);
        }
        canvas.set(bx, y + rise, bz, Blocks.CHORUS_FLOWER.defaultBlockState());
    }

    /** Un arbol de purpura con la copa de cristal. */
    private static void crystal(Canvas canvas, int x, int y, int z, int height, boolean variant) {
        Block glass = variant ? Blocks.PURPLE_STAINED_GLASS : Blocks.MAGENTA_STAINED_GLASS;
        for (int dy = -1; dy <= 2; dy++) {
            int r = dy == -1 || dy == 2 ? 1 : 2;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.abs(dx) + Math.abs(dz) <= r + (r == 2 ? 1 : 0)) {
                        canvas.fill(x + dx, y + height + dy, z + dz, dx == 0 && dz == 0 && dy == 0 ? Blocks.PEARLESCENT_FROGLIGHT : glass);
                    }
                }
            }
        }
        trunk(canvas, x, y, z, height, Blocks.PURPUR_PILLAR);
    }
}
