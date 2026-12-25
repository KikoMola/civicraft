package io.github.kikomola.civicraft.world;

import javax.annotation.Nullable;

import io.github.kikomola.civicraft.core.Board;
import io.github.kikomola.civicraft.core.HexGrid;
import io.github.kikomola.civicraft.core.Improvement;
import io.github.kikomola.civicraft.core.Resource;
import io.github.kikomola.civicraft.core.Terrain;
import io.github.kikomola.civicraft.core.TerrainShape;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.StonecutterBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;

/**
 * Recursos y mejoras de una casilla. El centro queda siempre despejado para las unidades; los animales no son
 * bloques y los dibuja el cliente.
 */
final class LandPainter {
    /** Radio del centro despejado. */
    private static final double CLEAR = 2.9;
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();

    private final Board board;

    LandPainter(Board board) {
        this.board = board;
    }

    private interface Brush {
        /** @param dx,dz posicion respecto al centro de la casilla */
        void paint(int x, int z, int dx, int dz, TerrainShape.Column column);
    }

    /** Recorre los bloques de una casilla que caen en el lienzo y distan de su borde al menos {@code margin}. */
    private void each(Canvas canvas, int col, int row, double margin, Brush brush) {
        int cx = (int) HexGrid.centerX(col, row);
        int cz = (int) HexGrid.centerZ(row);
        for (int x = Math.max(cx - 8, canvas.pos.getMinBlockX()); x <= Math.min(cx + 8, canvas.pos.getMaxBlockX()); x++) {
            for (int z = Math.max(cz - 10, canvas.pos.getMinBlockZ()); z <= Math.min(cz + 10, canvas.pos.getMaxBlockZ()); z++) {
                TerrainShape.Column column = board.shape().column(x, z);
                if (column.col() == col && column.row() == row && column.edge() >= margin) {
                    brush.paint(x, z, x - cx, z - cz, column);
                }
            }
        }
    }

    // --- Recursos sin explotar ---

    void resource(Canvas canvas, int col, int row, Resource resource, RandomSource random) {
        int cx = (int) HexGrid.centerX(col, row);
        int cz = (int) HexGrid.centerZ(row);
        double turn = random.nextDouble() * Math.PI * 2;
        // Tres corros alrededor del centro.
        double[][] spots = new double[3][];
        for (int i = 0; i < spots.length; i++) {
            double angle = turn + Math.PI * 2 * i / spots.length;
            spots[i] = new double[] {Math.cos(angle) * 5, Math.sin(angle) * 5};
        }
        long salt = random.nextLong();
        switch (resource) {
            case WHEAT -> each(canvas, col, row, 1, (x, z, dx, dz, column) -> {
                if (nearest(spots, dx, dz) < 2.3) {
                    canvas.write(x, column.topY(), z, farmland());
                    canvas.write(x, column.topY() + 1, z, crop(Blocks.WHEAT));
                }
            });
            case PUMPKINS -> each(canvas, col, row, 1, (x, z, dx, dz, column) -> {
                if (nearest(spots, dx, dz) < 2.6 && roll(salt, dx, dz) < 32) {
                    canvas.write(x, column.topY() + 1, z, Blocks.PUMPKIN.defaultBlockState());
                }
            });
            case PIGS -> each(canvas, col, row, 1, (x, z, dx, dz, column) -> {
                if (nearest(spots, dx, dz) < 1.8) {
                    canvas.write(x, column.topY(), z, (roll(salt, dx, dz) < 65 ? Blocks.MUD : Blocks.COARSE_DIRT).defaultBlockState());
                    canvas.write(x, column.topY() + 1, z, AIR);
                }
            });
            // Los demas dejan el prado comido, con lo que cada uno se deja atras.
            case COWS, SHEEP, CHICKENS -> each(canvas, col, row, 1, (x, z, dx, dz, column) -> {
                if (nearest(spots, dx, dz) < 1.9) {
                    int chance = roll(salt, dx, dz);
                    Block ground = switch (resource) {
                        case COWS -> chance < 45 ? Blocks.COARSE_DIRT : null;
                        case SHEEP -> chance < 40 ? Blocks.MOSS_BLOCK : null;
                        default -> chance < 60 ? Blocks.DIRT_PATH : null;
                    };
                    if (ground != null) {
                        canvas.write(x, column.topY(), z, ground.defaultBlockState());
                    }
                    canvas.write(x, column.topY() + 1, z, ground != null || chance < 80 ? AIR
                            : resource == Resource.SHEEP ? Blocks.OXEYE_DAISY.defaultBlockState() : Blocks.SHORT_GRASS.defaultBlockState());
                }
            });
            case FISH -> each(canvas, col, row, 2, (x, z, dx, dz, column) -> {
                if (roll(salt, dx, dz) < 25) {
                    canvas.write(x, column.topY() + 1, z, Blocks.SEAGRASS.defaultBlockState());
                }
            });
            case IRON -> each(canvas, col, row, 1, (x, z, dx, dz, column) -> {
                double distance = nearest(spots, dx, dz);
                if (distance < 1.9) {
                    int height = distance < 0.9 ? 2 : roll(salt, dx, dz) < 60 ? 1 : 0;
                    for (int i = 0; i <= height; i++) {
                        canvas.write(x, column.topY() + i, z, ore(Resource.IRON, roll(salt, dx + 31 * i, dz)));
                    }
                }
            });
            case SCULK -> each(canvas, col, row, 0.8, (x, z, dx, dz, column) -> {
                if (nearest(spots, dx, dz) + roll(salt, dx, dz) / 70.0 < 3.6) {
                    canvas.write(x, column.topY(), z, Blocks.SCULK.defaultBlockState());
                    canvas.write(x, column.topY() + 1, z, roll(salt, dz, dx) < 6 ? Blocks.SCULK_SENSOR.defaultBlockState() : AIR);
                }
            });
            case GHAST_TEARS -> {
                each(canvas, col, row, 0.8, (x, z, dx, dz, column) -> {
                    if (nearest(spots, dx, dz) + roll(salt, dx, dz) / 60.0 < 3.4) {
                        canvas.write(x, column.topY(), z, ore(Resource.GHAST_TEARS, roll(salt, dz, dx)));
                        canvas.write(x, column.topY() + 1, z, AIR);
                    }
                });
                // Restos de un portal: por ahi se cuelan los ghasts.
                portal(canvas, cx, cz - 5);
            }
            // Ruinas de un monumento que asoman entre las olas.
            case PRISMARINE -> each(canvas, col, row, 1, (x, z, dx, dz, column) -> {
                double distance = nearest(spots, dx, dz);
                if (distance + roll(salt, dx, dz) / 80.0 < 3) {
                    canvas.write(x, column.topY(), z, prismarine(roll(salt, dz, dx)));
                }
                if (distance < 1.3) {
                    int top = TerrainShape.WATER_Y + (distance < 0.8 ? 2 : 0) + roll(salt, dx, dz) % 2;
                    for (int y = column.topY() + 1; y <= top; y++) {
                        canvas.write(x, y, z, prismarine(roll(salt, dx + 31 * y, dz)));
                    }
                }
            });
            case NONE -> {
            }
        }
    }

    private static BlockState prismarine(int roll) {
        return (roll < 45 ? Blocks.PRISMARINE : roll < 72 ? Blocks.PRISMARINE_BRICKS : roll < 88 ? Blocks.DARK_PRISMARINE : Blocks.SEA_LANTERN)
                .defaultBlockState();
    }

    private void portal(Canvas canvas, int x, int z) {
        int y = ground(x, z);
        for (int dx = -2; dx <= 1; dx++) {
            boolean post = dx == -2 || dx == 1;
            int height = dx == -2 ? 5 : dx == 1 ? 3 : 1;
            for (int i = 0; i < height; i++) {
                canvas.set(x + dx, y + i, z, (post && i % 2 == 1 ? Blocks.CRYING_OBSIDIAN : Blocks.OBSIDIAN).defaultBlockState());
            }
        }
        canvas.set(x - 1, y + 4, z, Blocks.OBSIDIAN.defaultBlockState());
        canvas.set(x - 1, y + 1, z, Blocks.SOUL_CAMPFIRE.defaultBlockState());
    }

    private static double nearest(double[][] spots, int dx, int dz) {
        double best = Double.MAX_VALUE;
        for (double[] spot : spots) {
            best = Math.min(best, Math.hypot(dx + 0.5 - spot[0], dz + 0.5 - spot[1]));
        }
        return best;
    }

    /** De 0 a 99, fijo para cada bloque de la casilla. */
    private static int roll(long salt, int dx, int dz) {
        long h = (salt ^ dx * 341873128712L ^ dz * 132897987541L) * 0x9E3779B97F4A7C15L;
        return (int) ((h >>> 33) % 100);
    }

    private static BlockState ore(Resource resource, int roll) {
        return (switch (resource) {
            case IRON -> roll < 35 ? Blocks.RAW_IRON_BLOCK : roll < 65 ? Blocks.IRON_ORE : roll < 85 ? Blocks.STONE : Blocks.ANDESITE;
            case SCULK -> roll < 60 ? Blocks.SCULK : Blocks.DEEPSLATE;
            case GHAST_TEARS -> roll < 45 ? Blocks.NETHERRACK : roll < 70 ? Blocks.SOUL_SAND : roll < 85 ? Blocks.MAGMA_BLOCK : Blocks.CRYING_OBSIDIAN;
            default -> roll < 45 ? Blocks.COBBLESTONE : roll < 75 ? Blocks.STONE : roll < 90 ? Blocks.COAL_ORE : Blocks.ANDESITE;
        }).defaultBlockState();
    }

    private static BlockState farmland() {
        return Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, 7);
    }

    private static BlockState crop(Block block) {
        CropBlock crop = (CropBlock) block;
        return crop.getStateForAge(crop.getMaxAge());
    }

    /** Primera altura libre sobre el terreno. */
    private int ground(int x, int z) {
        return board.shape().column(x, z).topY() + 1;
    }

    // --- Mejoras ---

    /** Madera de la zona. */
    private record Timber(Block log, Block planks, Block fence) {
        static Timber of(Terrain terrain) {
            return switch (terrain) {
                case DESERT -> new Timber(Blocks.STRIPPED_ACACIA_LOG, Blocks.ACACIA_PLANKS, Blocks.ACACIA_FENCE);
                case TUNDRA, SNOW -> new Timber(Blocks.SPRUCE_LOG, Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_FENCE);
                default -> new Timber(Blocks.OAK_LOG, Blocks.OAK_PLANKS, Blocks.OAK_FENCE);
            };
        }
    }

    void improvement(Canvas canvas, int col, int row, Improvement improvement, RandomSource random) {
        Resource resource = board.map().tile(col, row).resource();
        Timber timber = Timber.of(board.map().tile(col, row).terrain());
        long salt = random.nextLong();
        switch (improvement.kind()) {
            case FARM -> farm(canvas, col, row, improvement.pillaged(), resource, timber, salt);
            case MINE -> mine(canvas, col, row, improvement.pillaged(), resource, timber, salt);
            case PASTURE -> pasture(canvas, col, row, improvement.pillaged(), timber, salt);
            case SAWMILL -> sawmill(canvas, col, row, improvement.pillaged(), timber, salt);
            case PLATFORM -> {
                resource(canvas, col, row, resource, random);
                platform(canvas, col, row, improvement.pillaged(), resource, timber, salt);
                return;
            }
        }
        if (improvement.pillaged()) {
            int cx = (int) HexGrid.centerX(col, row);
            int cz = (int) HexGrid.centerZ(row);
            for (int[] at : new int[][] {{-4, -3}, {3, -4}, {4, 2}}) {
                canvas.set(cx + at[0], ground(cx + at[0], cz + at[1]) - 1, cz + at[1], Blocks.HAY_BLOCK.defaultBlockState()); // mas humo
                canvas.set(cx + at[0], ground(cx + at[0], cz + at[1]), cz + at[1], Blocks.CAMPFIRE.defaultBlockState());
            }
        }
    }

    /** Bancales con acequias y un marco de troncos, como los de las aldeas. */
    private void farm(Canvas canvas, int col, int row, boolean pillaged, Resource resource, Timber timber, long salt) {
        Block[] rotation = {Blocks.WHEAT, Blocks.CARROTS, Blocks.POTATOES, Blocks.BEETROOTS};
        Block plain = rotation[(int) Math.floorMod(salt >>> 8, rotation.length)];
        each(canvas, col, row, 1, (x, z, dx, dz, column) -> {
            int y = column.topY();
            canvas.write(x, y + 1, z, AIR);
            if (column.edge() < 2) {
                if (!pillaged || roll(salt, dx, dz) < 60) {
                    canvas.write(x, y, z, timber.log.defaultBlockState());
                }
            } else if (Math.hypot(dx + 0.5, dz + 0.5) < CLEAR || dz == 0 || dz == -1) {
                canvas.write(x, y, z, Blocks.DIRT_PATH.defaultBlockState());
            } else if (Math.floorMod(dz, 5) == 3 || dz == -5) {
                canvas.write(x, y, z, (pillaged ? Blocks.COARSE_DIRT : Blocks.WATER).defaultBlockState());
            } else if (pillaged) {
                canvas.write(x, y, z, (roll(salt, dx, dz) < 60 ? Blocks.COARSE_DIRT : Blocks.FARMLAND).defaultBlockState());
            } else {
                canvas.write(x, y, z, farmland());
                if (resource == Resource.PUMPKINS) {
                    canvas.write(x, y + 1, z, (Math.floorMod(dx, 2) == 0 && roll(salt, dx, dz) < 75 ? Blocks.PUMPKIN : Blocks.AIR).defaultBlockState());
                } else {
                    canvas.write(x, y + 1, z, crop(resource == Resource.WHEAT ? Blocks.WHEAT : plain));
                }
            }
        });
        if (pillaged) {
            return;
        }
        // Espantapajaros
        int x = (int) HexGrid.centerX(col, row) + 4;
        int z = (int) HexGrid.centerZ(row) - 4;
        stack(canvas, x, z, timber.fence, Blocks.HAY_BLOCK, Blocks.CARVED_PUMPKIN);
        if (resource == Resource.WHEAT) {
            stack(canvas, x - 9, z + 1, Blocks.HAY_BLOCK, Blocks.HAY_BLOCK);
            stack(canvas, x - 9, z + 2, Blocks.HAY_BLOCK);
        }
    }

    /** Bocamina entibada en un monton de roca, con sus railes y lo que se va sacando. */
    private void mine(Canvas canvas, int col, int row, boolean pillaged, Resource resource, Timber timber, long salt) {
        int cx = (int) HexGrid.centerX(col, row);
        int cz = (int) HexGrid.centerZ(row);
        each(canvas, col, row, 1, (x, z, dx, dz, column) -> {
            double fromCenter = Math.hypot(dx + 0.5, dz + 0.5);
            if (fromCenter < 6 + roll(salt, dx, dz) / 60.0) {
                canvas.write(x, column.topY() + 1, z, AIR);
                int roll = roll(salt, dz, dx);
                canvas.write(x, column.topY(), z, roll < 45 ? Blocks.GRAVEL.defaultBlockState()
                        : roll < 70 ? Blocks.COARSE_DIRT.defaultBlockState() : ore(Resource.NONE, roll(salt, dx, dz)));
            }
        });
        int floor = ground(cx, cz - 4);
        for (int dx = -3; dx <= 2; dx++) {
            for (int dz = -8; dz <= -4; dz++) {
                int x = cx + dx;
                int z = cz + dz;
                int top = pillaged ? roll(salt, dx, dz) % 3 : 4 - (dx == -3 || dx == 2 ? 2 : 0) - (dz == -8 ? 1 : 0) - roll(salt, dx, dz) % 2;
                boolean tunnel = !pillaged && dz >= -6 && (dx == -1 || dx == 0);
                for (int y = ground(x, z); y < floor + top; y++) {
                    canvas.set(x, y, z, tunnel && y < floor + 2 ? AIR : ore(resource.strategic ? resource : Resource.NONE, roll(salt, dx + 7 * y, dz)));
                }
                if (tunnel) {
                    canvas.set(x, floor - 1, z, Blocks.GRAVEL.defaultBlockState());
                }
            }
        }
        if (!pillaged) {
            for (int y = 0; y < 2; y++) {
                canvas.set(cx - 2, floor + y, cz - 3, timber.log.defaultBlockState());
                canvas.set(cx + 1, floor + y, cz - 3, timber.log.defaultBlockState());
            }
            for (int dx = -2; dx <= 1; dx++) {
                canvas.set(cx + dx, floor + 2, cz - 3, timber.planks.defaultBlockState());
            }
            canvas.set(cx - 2, floor + 3, cz - 3, Blocks.LANTERN.defaultBlockState());
            BlockState rail = Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.NORTH_SOUTH);
            for (int dz = -5; dz <= -1; dz++) {
                canvas.set(cx - 1, dz < -3 ? floor : ground(cx - 1, cz + dz), cz + dz, rail);
            }
            stack(canvas, cx + 5, cz - 1, Blocks.BARREL, Blocks.BARREL);
            stack(canvas, cx + 5, cz, Blocks.CRAFTING_TABLE);
        }
        // El monton de mineral, que dice de lejos lo que se saca.
        Block pile = pile(resource);
        stack(canvas, cx - 5, cz + 2, pile, pillaged ? null : pile);
        stack(canvas, cx - 4, cz + 3, pile);
        stack(canvas, cx - 5, cz + 3, pillaged ? null : pile);
        stack(canvas, cx - 6, cz + 2, pile);
    }

    private static Block pile(Resource resource) {
        return switch (resource) {
            case IRON -> Blocks.RAW_IRON_BLOCK;
            case SCULK -> Blocks.SCULK_CATALYST;
            case GHAST_TEARS -> Blocks.CRYING_OBSIDIAN;
            default -> Blocks.COAL_BLOCK;
        };
    }

    /** Un cobertizo con la sierra en el claro del norte, y los troncos apilados a los lados. */
    private void sawmill(Canvas canvas, int col, int row, boolean pillaged, Timber timber, long salt) {
        int cx = (int) HexGrid.centerX(col, row);
        int cz = (int) HexGrid.centerZ(row);
        each(canvas, col, row, 1, (x, z, dx, dz, column) -> {
            if (dz < 0 && Math.hypot(dx + 0.5, dz + 0.5) > CLEAR - 1) {
                canvas.write(x, column.topY() + 1, z, dz > -7 && roll(salt, dx, dz) < 5 ? timber.log.defaultBlockState() : AIR); // tocones
                if (roll(salt, dz, dx) < 55) {
                    canvas.write(x, column.topY(), z, Blocks.COARSE_DIRT.defaultBlockState());
                }
            }
        });
        BlockState log = timber.log.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        for (int[] pile : new int[][] {{2, -4, 2}, {2, -5, pillaged ? 0 : 2}, {-6, 1, 1}, {-6, 2, pillaged ? 0 : 2}}) {
            int y = ground(cx + pile[0] + 1, cz + pile[1]);
            for (int i = 0; i < 3 * pile[2]; i++) {
                canvas.set(cx + pile[0] + i % 3, y + i / 3, cz + pile[1], log);
            }
        }
        if (pillaged) {
            return;
        }
        int floor = ground(cx - 3, cz - 5);
        for (int dx = -5; dx <= -1; dx++) {
            for (int dz = -7; dz <= -4; dz++) {
                boolean corner = (dx == -5 || dx == -1) && (dz == -7 || dz == -4);
                canvas.set(cx + dx, floor - 1, cz + dz, timber.planks.defaultBlockState());
                for (int i = 0; i < 3; i++) {
                    canvas.set(cx + dx, floor + i, cz + dz, corner ? timber.fence.defaultBlockState() : AIR);
                }
                canvas.set(cx + dx, floor + 3, cz + dz, timber.planks.defaultBlockState());
            }
        }
        canvas.set(cx - 3, floor, cz - 5, Blocks.STONECUTTER.defaultBlockState().setValue(StonecutterBlock.FACING, Direction.EAST));
        canvas.set(cx - 2, floor, cz - 5, log);
        canvas.set(cx - 4, floor, cz - 5, timber.planks.defaultBlockState());
    }

    private void pasture(Canvas canvas, int col, int row, boolean pillaged, Timber timber, long salt) {
        int cx = (int) HexGrid.centerX(col, row);
        int cz = (int) HexGrid.centerZ(row);
        each(canvas, col, row, 1.2, (x, z, dx, dz, column) -> {
            int y = column.topY();
            canvas.write(x, y + 1, z, AIR);
            if (isFence(col, row, x, z)) {
                if (!pillaged || roll(salt, dx, dz) < 45) {
                    canvas.write(x, y + 1, z, fence(timber, col, row, x, z, y));
                }
            } else if (roll(salt, dx / 2, dz / 2) < 40) {
                canvas.write(x, y, z, (roll(salt, dx, dz) < 60 ? Blocks.MUD : Blocks.COARSE_DIRT).defaultBlockState());
            }
        });
        if (pillaged) {
            return;
        }
        // Cobertizo al fondo
        for (int dx = -5; dx <= -2; dx++) {
            for (int dz = -5; dz <= -4; dz++) {
                boolean post = dx == -5 || dx == -2;
                stack(canvas, cx + dx, cz + dz, post ? timber.fence : dx == -4 ? Blocks.HAY_BLOCK : Blocks.AIR,
                        post ? timber.fence : Blocks.AIR, timber.planks);
            }
        }
        stack(canvas, cx + 4, cz - 4, Blocks.HAY_BLOCK, Blocks.HAY_BLOCK);
        stack(canvas, cx + 3, cz - 4, Blocks.HAY_BLOCK);
        stack(canvas, cx + 5, cz + 1, Blocks.COMPOSTER);
    }

    /** Muelle sobre pilotes con su caseta, en el agua. Saqueado, solo quedan tablones sueltos y ascuas. */
    private void platform(Canvas canvas, int col, int row, boolean pillaged, Resource resource, Timber timber, long salt) {
        int deck = TerrainShape.WATER_Y + 1;
        each(canvas, col, row, 0.8, (x, z, dx, dz, column) -> {
            boolean north = dz >= -7 && dz <= -4 && dx >= -6 && dx <= 5;
            boolean west = dx >= -6 && dx <= -5 && dz > -4 && dz <= 2;
            if (!north && !west) {
                return;
            }
            boolean post = Math.floorMod(dx, 4) == 2 && (dz == -7 || dz == -4) || dx == -6 && (dz == -1 || dz == 2);
            if (post) {
                for (int y = column.topY() + 1; y < deck; y++) {
                    canvas.write(x, y, z, timber.log.defaultBlockState());
                }
            }
            if (!pillaged || roll(salt, dx, dz) < 50) {
                canvas.write(x, deck, z, (post ? timber.log : timber.planks).defaultBlockState());
            }
            canvas.write(x, deck + 1, z, AIR);
        });
        int cx = (int) HexGrid.centerX(col, row);
        int cz = (int) HexGrid.centerZ(row);
        if (pillaged) {
            for (int dx : new int[] {-5, 1}) {
                pile(canvas, cx + dx, deck, cz - 5, Blocks.HAY_BLOCK, Blocks.CAMPFIRE);
            }
            return;
        }
        // Caseta abierta al sur
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -7; dz <= -5; dz++) {
                boolean corner = Math.abs(dx) == 2 && dz != -6;
                Block wall = corner ? timber.fence : dz == -7 && dx == 0 ? Blocks.BARREL : Blocks.AIR;
                pile(canvas, cx + dx, deck + 1, cz + dz, wall, corner ? timber.fence : Blocks.AIR, timber.planks);
            }
        }
        boolean fishing = resource != Resource.PRISMARINE;
        pile(canvas, cx + 4, deck + 1, cz - 5, fishing ? Blocks.BARREL : Blocks.PRISMARINE_BRICKS, fishing ? Blocks.BARREL : Blocks.SEA_LANTERN);
        pile(canvas, cx + 3, deck + 1, cz - 5, fishing ? Blocks.SMOKER : Blocks.PRISMARINE);
        pile(canvas, cx - 5, deck + 1, cz - 5, fishing ? Blocks.BARREL : Blocks.DARK_PRISMARINE);
        pile(canvas, cx - 6, deck + 1, cz + 2, timber.fence, Blocks.LANTERN);
    }

    /** Pila de bloques a partir de una altura. */
    private static void pile(Canvas canvas, int x, int y, int z, Block... blocks) {
        for (Block block : blocks) {
            canvas.set(x, y++, z, block.defaultBlockState());
        }
    }

    /** Cerca de un bloque de ancho, con un hueco al sur. */
    private boolean isFence(int col, int row, int x, int z) {
        TerrainShape.Column column = board.shape().column(x, z);
        boolean gate = z > HexGrid.centerZ(row) && Math.abs(x + 0.5 - HexGrid.centerX(col, row)) < 2;
        return column.col() == col && column.row() == row && column.edge() >= 1.2 && column.edge() < 2.3 && !gate;
    }

    private BlockState fence(Timber timber, int col, int row, int x, int z, int y) {
        BlockState state = timber.fence.defaultBlockState();
        for (Direction side : Direction.Plane.HORIZONTAL) {
            int nx = x + side.getStepX();
            int nz = z + side.getStepZ();
            state = state.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(side),
                    isFence(col, row, nx, nz) && board.shape().column(nx, nz).topY() == y);
        }
        return state;
    }

    /** Pila de bloques sobre el terreno; los nulos no se ponen. */
    private void stack(Canvas canvas, int x, int z, @Nullable Block... blocks) {
        int y = ground(x, z);
        for (Block block : blocks) {
            if (block != null) {
                canvas.set(x, y, z, block.defaultBlockState());
            }
            y++;
        }
    }
}
