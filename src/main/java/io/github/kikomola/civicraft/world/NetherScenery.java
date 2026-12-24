package io.github.kikomola.civicraft.world;

import java.util.Map;

import io.github.kikomola.civicraft.core.Board;
import io.github.kikomola.civicraft.core.Feature;
import io.github.kikomola.civicraft.core.Relief;
import io.github.kikomola.civicraft.core.Terrain;
import io.github.kikomola.civicraft.core.TerrainShape;
import io.github.kikomola.civicraft.core.Tile;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.state.BlockState;

/** El Nether: mares de lava, bosques de hongos gigantes, valles de almas y deltas de basalto. */
final class NetherScenery extends Scenery {
    static final BlockState RIPE = Blocks.NETHER_WART.defaultBlockState().setValue(NetherWartBlock.AGE, NetherWartBlock.MAX_AGE);

    static final Map<Block, Block> DRESS = Map.ofEntries(
            // Huertos de verrugas regados con lava
            Map.entry(Blocks.FARMLAND, Blocks.SOUL_SAND), Map.entry(Blocks.WATER, Blocks.LAVA), Map.entry(Blocks.WHEAT, Blocks.NETHER_WART),
            Map.entry(Blocks.CARROTS, Blocks.NETHER_WART), Map.entry(Blocks.POTATOES, Blocks.NETHER_WART),
            Map.entry(Blocks.BEETROOTS, Blocks.NETHER_WART), Map.entry(Blocks.PUMPKIN, Blocks.WARPED_FUNGUS),
            Map.entry(Blocks.HAY_BLOCK, Blocks.NETHER_WART_BLOCK), Map.entry(Blocks.DIRT_PATH, Blocks.POLISHED_BLACKSTONE_BRICKS),
            Map.entry(Blocks.CARVED_PUMPKIN, Blocks.JACK_O_LANTERN),
            // Suelo
            Map.entry(Blocks.COARSE_DIRT, Blocks.SOUL_SOIL), Map.entry(Blocks.ROOTED_DIRT, Blocks.GRAVEL), Map.entry(Blocks.MUD, Blocks.SOUL_SAND),
            // Madera
            Map.entry(Blocks.OAK_LOG, Blocks.CRIMSON_STEM), Map.entry(Blocks.OAK_PLANKS, Blocks.CRIMSON_PLANKS), Map.entry(Blocks.OAK_FENCE, Blocks.CRIMSON_FENCE),
            Map.entry(Blocks.SPRUCE_LOG, Blocks.WARPED_STEM), Map.entry(Blocks.SPRUCE_PLANKS, Blocks.WARPED_PLANKS),
            Map.entry(Blocks.SPRUCE_FENCE, Blocks.WARPED_FENCE), Map.entry(Blocks.STRIPPED_ACACIA_LOG, Blocks.STRIPPED_WARPED_STEM),
            Map.entry(Blocks.ACACIA_PLANKS, Blocks.WARPED_PLANKS), Map.entry(Blocks.ACACIA_FENCE, Blocks.WARPED_FENCE),
            Map.entry(Blocks.DARK_OAK_FENCE, Blocks.NETHER_BRICK_FENCE),
            // Piedra y minerales
            Map.entry(Blocks.STONE, Blocks.BLACKSTONE), Map.entry(Blocks.COBBLESTONE, Blocks.BLACKSTONE), Map.entry(Blocks.ANDESITE, Blocks.BASALT),
            Map.entry(Blocks.COAL_ORE, Blocks.GILDED_BLACKSTONE), Map.entry(Blocks.COAL_BLOCK, Blocks.RAW_GOLD_BLOCK),
            Map.entry(Blocks.RAW_IRON_BLOCK, Blocks.ANCIENT_DEBRIS), Map.entry(Blocks.IRON_ORE, Blocks.ANCIENT_DEBRIS),
            Map.entry(Blocks.DEEPSLATE, Blocks.BLACKSTONE), Map.entry(Blocks.NETHERRACK, Blocks.QUARTZ_BLOCK),
            Map.entry(Blocks.MOSSY_COBBLESTONE, Blocks.NETHER_BRICKS), Map.entry(Blocks.CRACKED_STONE_BRICKS, Blocks.CRACKED_NETHER_BRICKS),
            Map.entry(Blocks.COBWEB, Blocks.SOUL_LANTERN),
            // Lo que asoma de la lava
            Map.entry(Blocks.SEAGRASS, Blocks.MAGMA_BLOCK), Map.entry(Blocks.PRISMARINE, Blocks.MAGMA_BLOCK),
            Map.entry(Blocks.PRISMARINE_BRICKS, Blocks.NETHER_BRICKS), Map.entry(Blocks.DARK_PRISMARINE, Blocks.RED_NETHER_BRICKS),
            Map.entry(Blocks.SEA_LANTERN, Blocks.SHROOMLIGHT));

    NetherScenery(Board board) {
        super(board);
    }

    // --- Suelo ---

    @Override
    void column(Canvas canvas, int x, int z, TerrainShape.Column column, Feature feature, RandomSource random) {
        Tile tile = column.tile();
        Terrain terrain = tile.terrain();
        int top = column.topY();
        BlockState under = (switch (terrain) {
            case DESERT -> Blocks.SOUL_SOIL;
            case TUNDRA -> Blocks.BLACKSTONE;
            case SNOW -> Blocks.SMOOTH_BASALT;
            case POLAR_ICE -> Blocks.BEDROCK;
            default -> Blocks.NETHERRACK;
        }).defaultBlockState();
        for (int y = FLOOR_Y; y < top; y++) {
            canvas.set(x, y, z, y < top - 3 ? Blocks.NETHERRACK.defaultBlockState() : under);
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
        if (terrain.water) {
            lava(canvas, x, z, column, random);
            return;
        }
        if (terrain == Terrain.POLAR_ICE) {
            canvas.set(x, top, z, Blocks.BEDROCK.defaultBlockState());
            return;
        }
        boolean beach = column.shore() < 1.6 && tile.relief() == Relief.FLAT;
        // La orilla esta a medio fundir.
        Block surface = !beach ? ground(tile, feature, x % lap, z) : column.shore() < 0.8 && random.nextInt(3) > 0 ? Blocks.MAGMA_BLOCK : Blocks.BLACKSTONE;
        canvas.set(x, top, z, surface.defaultBlockState());
        double fromCenter = distanceToCenter(x, z, column);
        if (feature == Feature.OASIS) {
            glow(canvas, x, z, fromCenter + random.nextDouble() * 0.8, random);
        } else if (feature == Feature.MARSH && column.edge() > 1.3) {
            magma(canvas, x, z, top, Math.sin(x % lap * 0.9) + Math.cos(z * 0.8));
        } else if (!beach) {
            grow(canvas, x, top + 1, z, tile, feature, random, fromCenter);
        }
    }

    private static void lava(Canvas canvas, int x, int z, TerrainShape.Column column, RandomSource random) {
        int top = column.topY();
        canvas.set(x, top, z, (random.nextInt(3) == 0 ? Blocks.MAGMA_BLOCK : Blocks.NETHERRACK).defaultBlockState());
        for (int y = top + 1; y <= TerrainShape.WATER_Y; y++) {
            canvas.set(x, y, z, Blocks.LAVA.defaultBlockState());
        }
        // Costra de basalto, con grietas en los bordes de la casilla.
        if (column.tile().feature() == Feature.SEA_ICE && column.edge() > 0.8 + random.nextDouble()) {
            canvas.set(x, TerrainShape.WATER_Y, z, (random.nextInt(5) == 0 ? Blocks.MAGMA_BLOCK : Blocks.SMOOTH_BASALT).defaultBlockState());
            if (column.edge() > 2.5) {
                canvas.set(x, TerrainShape.WATER_Y + 1, z, Blocks.BASALT.defaultBlockState());
            }
        }
    }

    /** Un claro iluminado por la piedra luminosa. */
    private static void glow(Canvas canvas, int x, int z, double fromCenter, RandomSource random) {
        if (fromCenter < 3.2) {
            canvas.set(x, TerrainShape.LAND_Y, z, (random.nextInt(4) == 0 ? Blocks.SHROOMLIGHT : Blocks.GLOWSTONE).defaultBlockState());
        } else if (fromCenter < 6) {
            canvas.set(x, TerrainShape.LAND_Y, z, Blocks.WARPED_NYLIUM.defaultBlockState());
            if (random.nextInt(4) == 0) {
                canvas.set(x, TerrainShape.LAND_Y + 1, z, Blocks.WARPED_ROOTS.defaultBlockState());
            }
        }
    }

    /** Charcos de lava rodeados de magma. */
    private static void magma(Canvas canvas, int x, int z, int top, double wave) {
        if (wave > 0.75) {
            canvas.set(x, top - 1, z, Blocks.MAGMA_BLOCK.defaultBlockState());
            canvas.set(x, top, z, Blocks.LAVA.defaultBlockState());
        } else if (wave > 0.1) {
            canvas.set(x, top, z, Blocks.MAGMA_BLOCK.defaultBlockState());
        }
    }

    private static Block ground(Tile tile, Feature feature, int x, int z) {
        double patch = Math.sin(x * 0.55 + Math.sin(z * 0.31) * 2) + Math.cos(z * 0.6 + Math.sin(x * 0.27) * 2);
        if (feature == Feature.FOREST) {
            return patch > 1.5 ? Blocks.NETHERRACK : Blocks.WARPED_NYLIUM;
        }
        return switch (tile.terrain()) {
            case GRASSLAND -> patch > 1.6 ? Blocks.NETHER_WART_BLOCK : Blocks.CRIMSON_NYLIUM;
            case DESERT -> patch > 0.5 ? Blocks.SOUL_SOIL : Blocks.SOUL_SAND;
            case TUNDRA -> patch > 1.2 ? Blocks.BASALT : Blocks.BLACKSTONE;
            case SNOW -> patch > 1.1 ? Blocks.BLACKSTONE : Blocks.BASALT;
            default -> feature == Feature.JUNGLE ? Blocks.CRIMSON_NYLIUM : patch > 1.5 ? Blocks.NETHER_QUARTZ_ORE : patch < -1.6 ? Blocks.SOUL_SOIL : Blocks.NETHERRACK;
        };
    }

    private static BlockState rock(Terrain terrain, int y, RandomSource random) {
        if (terrain == Terrain.SNOW || terrain == Terrain.TUNDRA) {
            return (random.nextInt(5) == 0 ? Blocks.BLACKSTONE : Blocks.BASALT).defaultBlockState();
        }
        if (terrain == Terrain.DESERT && Math.floorMod(y, 5) < 2) {
            return Blocks.SOUL_SOIL.defaultBlockState();
        }
        return (switch (random.nextInt(12)) {
            case 0, 1, 2 -> Blocks.BLACKSTONE;
            case 3 -> Blocks.NETHER_GOLD_ORE;
            case 4 -> Blocks.MAGMA_BLOCK;
            default -> Blocks.NETHERRACK;
        }).defaultBlockState();
    }

    private static void grow(Canvas canvas, int x, int y, int z, Tile tile, Feature feature, RandomSource random, double fromCenter) {
        int roll = random.nextInt(200);
        if (feature == Feature.FOREST) {
            place(canvas, x, y, z, roll < 26 ? Blocks.WARPED_ROOTS : roll < 44 ? Blocks.NETHER_SPROUTS : roll < 48 ? Blocks.WARPED_FUNGUS : null);
            return;
        }
        switch (tile.terrain()) {
            case GRASSLAND -> place(canvas, x, y, z, roll < 22 ? Blocks.CRIMSON_ROOTS : roll < 25 ? Blocks.CRIMSON_FUNGUS : null);
            case PLAINS -> place(canvas, x, y, z, roll < 2 ? Blocks.FIRE : roll < 4 ? Blocks.BROWN_MUSHROOM : roll < 6 ? Blocks.RED_MUSHROOM : null);
            // Restos de algo enorme.
            case DESERT -> pillar(canvas, x, y, z, Blocks.BONE_BLOCK, fromCenter > 4 && roll < 3 ? 1 + random.nextInt(3) : 0);
            case SNOW -> pillar(canvas, x, y, z, Blocks.BASALT, fromCenter > 4 && roll < 8 ? 1 + random.nextInt(4) : 0);
            default -> {
            }
        }
    }

    private static void place(Canvas canvas, int x, int y, int z, Block plant) {
        if (plant != null) {
            canvas.set(x, y, z, plant.defaultBlockState());
        }
    }

    private static void pillar(Canvas canvas, int x, int y, int z, Block block, int height) {
        trunk(canvas, x, y, z, height, block);
    }

    // --- Hongos ---

    @Override
    int trees(Feature feature) {
        return switch (feature) {
            case FOREST -> 5;
            case JUNGLE -> 6;
            case OASIS -> 3;
            case MARSH -> 1;
            default -> 0;
        };
    }

    @Override
    void tree(Canvas canvas, Tile tile, int x, int y, int z, int size, boolean variant) {
        if (tile.feature() == Feature.OASIS || tile.feature() == Feature.MARSH) {
            fungus(canvas, x, y, z, 3 + size / 2, false, tile.feature() == Feature.OASIS);
        } else {
            fungus(canvas, x, y, z, 3 + size, !variant, tile.feature() != Feature.JUNGLE);
        }
    }

    /** Un hongo gigante, con luces bajo el sombrero. */
    private static void fungus(Canvas canvas, int x, int y, int z, int height, boolean wide, boolean warped) {
        Block cap = warped ? Blocks.WARPED_WART_BLOCK : Blocks.NETHER_WART_BLOCK;
        int brim = wide ? 2 : 1;
        for (int dy = -1; dy <= 1; dy++) {
            int r = dy == 1 ? brim - 1 : brim;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    boolean corner = Math.abs(dx) == r && Math.abs(dz) == r;
                    boolean rim = Math.abs(dx) == r || Math.abs(dz) == r;
                    if (r > 0 && corner && dy != 0 || dy == -1 && !rim) {
                        continue; // hueco por debajo
                    }
                    boolean light = dy == 0 && Math.floorMod(dx * 3 + dz * 5 + x, 17) == 0;
                    canvas.fill(x + dx, y + height + dy, z + dz, light ? Blocks.SHROOMLIGHT : cap);
                }
            }
        }
        trunk(canvas, x, y, z, height, warped ? Blocks.WARPED_STEM : Blocks.CRIMSON_STEM);
    }
}
