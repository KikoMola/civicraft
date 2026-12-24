package io.github.kikomola.civicraft.world;

import io.github.kikomola.civicraft.core.Board;
import io.github.kikomola.civicraft.core.Feature;
import io.github.kikomola.civicraft.core.Relief;
import io.github.kikomola.civicraft.core.Terrain;
import io.github.kikomola.civicraft.core.TerrainShape;
import io.github.kikomola.civicraft.core.Tile;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** La superficie: la de siempre. */
final class OverworldScenery extends Scenery {
    OverworldScenery(Board board) {
        super(board);
    }

    // --- Suelo ---

    @Override
    void column(Canvas canvas, int x, int z, TerrainShape.Column column, Feature feature, RandomSource random) {
        Tile tile = column.tile();
        int top = column.topY();
        BlockState under = switch (tile.terrain()) {
            case DESERT -> Blocks.SANDSTONE.defaultBlockState();
            case POLAR_ICE -> Blocks.PACKED_ICE.defaultBlockState();
            case SNOW -> Blocks.SNOW_BLOCK.defaultBlockState();
            case GRASSLAND, PLAINS, TUNDRA -> Blocks.DIRT.defaultBlockState();
            default -> Blocks.SAND.defaultBlockState();
        };
        for (int y = FLOOR_Y; y < top; y++) {
            canvas.set(x, y, z, y < top - 3 ? Blocks.STONE.defaultBlockState() : under);
        }
        if (tile.relief() == Relief.MOUNTAIN) {
            for (int y = TerrainShape.LAND_Y + 1; y <= top; y++) {
                canvas.set(x, y, z, rock(tile.terrain(), y, random));
            }
            if (top <= TerrainShape.LAND_Y + 1) {
                canvas.set(x, top, z, ground(tile.terrain(), x % lap, z).defaultBlockState());
            }
            return;
        }
        if (tile.terrain().water) {
            paintWater(canvas, x, z, column, random);
            return;
        }
        if (tile.terrain() == Terrain.POLAR_ICE) {
            canvas.set(x, top, z, (top > TerrainShape.LAND_Y + 1 ? Blocks.SNOW_BLOCK : Blocks.PACKED_ICE)
                    .defaultBlockState());
            return;
        }

        boolean beach = column.shore() < 1.6 && tile.relief() == Relief.FLAT;
        Block surface = !beach ? ground(tile.terrain(), x % lap, z)
                : tile.terrain() == Terrain.TUNDRA || tile.terrain() == Terrain.SNOW ? Blocks.GRAVEL : Blocks.SAND;
        canvas.set(x, top, z, surface.defaultBlockState());
        double fromCenter = distanceToCenter(x, z, column);
        if (feature == Feature.OASIS) {
            paintOasis(canvas, x, z, fromCenter + random.nextDouble() * 0.8);
        } else if (feature == Feature.MARSH && column.edge() > 1.3 && Math.sin(x % lap * 0.9) + Math.cos(z * 0.8) > 0.35) {
            canvas.set(x, top - 1, z, Blocks.MUD.defaultBlockState());
            canvas.set(x, top, z, Blocks.WATER.defaultBlockState());
            if (random.nextInt(6) == 0) {
                canvas.set(x, top + 1, z, Blocks.LILY_PAD.defaultBlockState());
            }
        } else if (!beach) {
            BlockState plant = plant(tile.terrain(), random, fromCenter);
            if (plant != null) {
                canvas.set(x, top + 1, z, plant);
            }
        }
    }

    private static void paintWater(Canvas canvas, int x, int z, TerrainShape.Column column, RandomSource random) {
        int top = column.topY();
        canvas.set(x, top, z, (column.tile().terrain() == Terrain.OCEAN && random.nextInt(3) == 0
                ? Blocks.GRAVEL : Blocks.SAND).defaultBlockState());
        for (int y = top + 1; y <= TerrainShape.WATER_Y; y++) {
            canvas.set(x, y, z, Blocks.WATER.defaultBlockState());
        }
        // Banquisa: placa de hielo que deja canales en los bordes de la casilla.
        if (column.tile().feature() == Feature.SEA_ICE && column.edge() > 0.8 + random.nextDouble()) {
            canvas.set(x, TerrainShape.WATER_Y, z, Blocks.PACKED_ICE.defaultBlockState());
            if (column.edge() > 2.5) {
                canvas.set(x, TerrainShape.WATER_Y + 1, z, Blocks.SNOW_BLOCK.defaultBlockState());
            }
        }
    }

    private static void paintOasis(Canvas canvas, int x, int z, double fromCenter) {
        if (fromCenter < 3.2) {
            canvas.set(x, TerrainShape.LAND_Y - 1, z, Blocks.CLAY.defaultBlockState());
            canvas.set(x, TerrainShape.LAND_Y, z, Blocks.WATER.defaultBlockState());
        } else if (fromCenter < 6) {
            canvas.set(x, TerrainShape.LAND_Y, z, Blocks.MOSS_BLOCK.defaultBlockState());
        }
    }

    private static Block ground(Terrain terrain, int x, int z) {
        return switch (terrain) {
            case DESERT -> Blocks.SAND;
            case SNOW -> Blocks.SNOW_BLOCK;
            case TUNDRA -> {
                // Manchas suaves de tierra y podsol
                double patch = Math.sin(x * 0.55 + Math.sin(z * 0.31) * 2) + Math.cos(z * 0.6 + Math.sin(x * 0.27) * 2);
                yield patch > 1.15 ? Blocks.COARSE_DIRT : patch < -1.1 ? Blocks.PODZOL : Blocks.GRASS_BLOCK;
            }
            default -> Blocks.GRASS_BLOCK;
        };
    }

    private static BlockState rock(Terrain terrain, int y, RandomSource random) {
        int height = y - TerrainShape.LAND_Y;
        if (terrain == Terrain.DESERT) {
            return (switch (Math.floorMod(y, 6)) {
                case 0, 1 -> Blocks.TERRACOTTA;
                case 2 -> Blocks.ORANGE_TERRACOTTA;
                case 3 -> Blocks.WHITE_TERRACOTTA;
                default -> Blocks.RED_SANDSTONE;
            }).defaultBlockState();
        }
        int snowLine = terrain == Terrain.SNOW ? 4 : terrain == Terrain.TUNDRA ? 7 : 11;
        if (height + random.nextInt(3) > snowLine) {
            return Blocks.SNOW_BLOCK.defaultBlockState();
        }
        return (switch (random.nextInt(6)) {
            case 0 -> Blocks.ANDESITE;
            case 1 -> Blocks.TUFF;
            case 2 -> Blocks.COBBLESTONE;
            default -> Blocks.STONE;
        }).defaultBlockState();
    }

    private static BlockState plant(Terrain terrain, RandomSource random, double fromCenter) {
        int roll = random.nextInt(200);
        Block block = switch (terrain) {
            case GRASSLAND -> roll < 22 ? Blocks.SHORT_GRASS : roll < 24 ? Blocks.POPPY
                    : roll < 26 ? Blocks.OXEYE_DAISY : roll < 27 ? Blocks.CORNFLOWER : null;
            case PLAINS -> roll < 30 ? Blocks.SHORT_GRASS : roll < 32 ? Blocks.DANDELION : null;
            case TUNDRA -> roll < 10 ? Blocks.FERN : null;
            case DESERT -> fromCenter < 4 ? null : roll < 2 ? Blocks.DEAD_BUSH : roll < 4 ? Blocks.CACTUS : null;
            default -> null;
        };
        return block == null ? null : block.defaultBlockState();
    }

    // --- Arboles ---

    @Override
    int trees(Feature feature) {
        return switch (feature) {
            case FOREST -> 7;
            case JUNGLE -> 9;
            case OASIS -> 3;
            case MARSH -> 2;
            default -> 0;
        };
    }

    @Override
    void tree(Canvas canvas, Tile tile, int x, int y, int z, int size, boolean variant) {
        if (tile.terrain() == Terrain.TUNDRA) {
            spruce(canvas, x, y, z, 5 + size);
        } else if (tile.feature() == Feature.JUNGLE) {
            broadleaf(canvas, x, y, z, 5 + size, Blocks.JUNGLE_LOG, Blocks.JUNGLE_LEAVES);
        } else if (tile.feature() == Feature.OASIS) {
            palm(canvas, x, y, z, 4 + size / 2);
        } else if (variant && tile.terrain() == Terrain.GRASSLAND) {
            broadleaf(canvas, x, y, z, 4 + size, Blocks.BIRCH_LOG, Blocks.BIRCH_LEAVES);
        } else {
            broadleaf(canvas, x, y, z, 3 + size, Blocks.OAK_LOG, Blocks.OAK_LEAVES);
        }
    }

    private static void broadleaf(Canvas canvas, int x, int y, int z, int height, Block log, Block leaves) {
        for (int dy = -1; dy <= 2; dy++) {
            int r = dy < 1 ? 2 : 1;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.abs(dx) != r || Math.abs(dz) != r || dy == 1) {
                        canvas.leaf(x + dx, y + height - 1 + dy, z + dz, leaves);
                    }
                }
            }
        }
        trunk(canvas, x, y, z, height, log);
    }

    private static void spruce(Canvas canvas, int x, int y, int z, int height) {
        for (int dy = 0; dy <= height - 1; dy++) {
            int fromTop = height - dy;
            int r = fromTop <= 1 ? 0 : fromTop % 2 == 0 ? 1 : fromTop > 4 ? 2 : 1;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (dy > 0 && Math.abs(dx) + Math.abs(dz) <= r + (r == 2 ? 1 : 0)) {
                        canvas.leaf(x + dx, y + dy, z + dz, Blocks.SPRUCE_LEAVES);
                    }
                }
            }
        }
        canvas.leaf(x, y + height, z, Blocks.SPRUCE_LEAVES);
        trunk(canvas, x, y, z, height - 1, Blocks.SPRUCE_LOG);
    }

    private static void palm(Canvas canvas, int x, int y, int z, int height) {
        for (int i = -2; i <= 2; i++) {
            int drop = Math.abs(i) == 2 ? 1 : 0;
            canvas.leaf(x + i, y + height - drop, z, Blocks.JUNGLE_LEAVES);
            canvas.leaf(x, y + height - drop, z + i, Blocks.JUNGLE_LEAVES);
        }
        trunk(canvas, x, y, z, height, Blocks.STRIPPED_JUNGLE_LOG);
    }
}
