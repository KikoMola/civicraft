package io.github.kikomola.civicraft.world;

import io.github.kikomola.civicraft.core.Board;
import io.github.kikomola.civicraft.core.City;
import io.github.kikomola.civicraft.core.Project;
import io.github.kikomola.civicraft.core.TerrainShape;
import io.github.kikomola.civicraft.core.World;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.CopperBulbBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrialSpawnerBlock;
import net.minecraft.world.level.block.VaultBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Las maravillas: las estructuras del juego, a la escala de una casilla. Lo alto va al norte y a los lados, para que delante quepa una
 * tropa, y nada sale de la casilla. Mientras se construye solo se ve la planta baja, con un andamio.
 */
final class WonderPainter extends PlotPainter {
    /** Hasta donde se ve lo que se levanta. */
    private int ceiling = Integer.MAX_VALUE;
    private int tile;

    WonderPainter(Board board, Canvas canvas, City city, Style style) {
        super(board, canvas, city, style);
    }

    /** @param cx centro de su casilla */
    void paint(Project wonder, int cx, int cz) {
        boolean finished = city.industry().has(wonder);
        tile = city.industry().siteOf(wonder);
        if (!finished) {
            ceiling = (wonder.isNaval() ? TerrainShape.WATER_Y : board.shape().column(cx, cz - 5).topY()) + 2;
        }
        switch (wonder) {
            case DESERT_PYRAMID -> {
                Block sand = by(Blocks.CHISELED_SANDSTONE, Blocks.CHISELED_POLISHED_BLACKSTONE, Blocks.CALCITE);
                plot(wonder, finished, by(Blocks.CUT_SANDSTONE, Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.QUARTZ_BRICKS), by(Blocks.SMOOTH_SANDSTONE, Blocks.SOUL_SOIL, Blocks.CALCITE));
                pyramid(cx, cz, sand);
            }
            case JUNGLE_TEMPLE -> {
                plot(wonder, finished, by(Blocks.MOSSY_COBBLESTONE, Blocks.NETHER_BRICKS, Blocks.PURPUR_BLOCK), by(Blocks.MOSS_BLOCK, Blocks.CRIMSON_NYLIUM, Blocks.END_STONE_BRICKS));
                jungleTemple(cx, cz);
            }
            case OCEAN_MONUMENT -> monument(cx, cz, finished);
            case WOODLAND_MANSION -> {
                plot(wonder, finished, by(Blocks.COBBLESTONE, Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.END_STONE_BRICKS), by(Blocks.PODZOL, Blocks.WARPED_NYLIUM, Blocks.END_STONE));
                mansion(cx, cz);
            }
            case GREAT_LIBRARY -> {
                plot(wonder, finished, Blocks.CHISELED_STONE_BRICKS, Blocks.POLISHED_ANDESITE, Blocks.STONE_BRICKS);
                library(cx, cz);
            }
            case ANCIENT_CITY -> {
                plot(wonder, finished, Blocks.DEEPSLATE_TILES, Blocks.SCULK, Blocks.SCULK, Blocks.SCULK, Blocks.SCULK, Blocks.DEEPSLATE_BRICKS);
                ancientCity(cx, cz);
            }
            case OMINOUS_CHAMBER -> {
                plot(wonder, finished, Blocks.WAXED_OXIDIZED_CUT_COPPER, Blocks.TUFF_BRICKS, Blocks.POLISHED_TUFF);
                chamber(cx, cz);
            }
            default -> {
                plot(wonder, finished, Blocks.GILDED_BLACKSTONE, Blocks.POLISHED_BLACKSTONE, Blocks.POLISHED_BLACKSTONE_BRICKS);
                beacon(cx, cz);
            }
        }
        if (!finished) {
            ceiling = Integer.MAX_VALUE;
            scaffold(cx, cz, wonder.isNaval());
        }
    }

    // --- Una por una ---

    /** Piramide escalonada al fondo y, delante, las dos torres. */
    private void pyramid(int cx, int cz, Block carved) {
        Block stone = by(Blocks.SANDSTONE, Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.CALCITE);
        Block paint = by(Blocks.ORANGE_TERRACOTTA, Blocks.SOUL_SOIL, Blocks.PURPUR_BLOCK);
        Block gem = by(Blocks.BLUE_TERRACOTTA, Blocks.CRYING_OBSIDIAN, Blocks.AMETHYST_BLOCK);
        int z = cz - 5;
        int y = clear(cx, z, 5, 3);
        for (int step = 0; step < 4; step++) {
            for (int dx = -5 + step; dx <= 5 - step; dx++) {
                for (int dz = -3 + step; dz <= 3 - step; dz++) {
                    boolean band = step % 2 == 1 && Math.floorMod(dx, 2) == 0;
                    put(cx + dx, y + step * 2, z + dz, stone);
                    put(cx + dx, y + step * 2 + 1, z + dz, band ? paint : stone);
                }
            }
        }
        // La entrada, con el dibujo de la fachada.
        put(cx, y, z + 3, Blocks.AIR);
        put(cx, y + 1, z + 3, Blocks.AIR);
        put(cx - 1, y + 1, z + 3, carved);
        put(cx + 1, y + 1, z + 3, carved);
        put(cx, y + 3, z + 2, gem);
        put(cx, y + 8, z, gem);
        for (int side : new int[] {-1, 1}) {
            int x = cx + side * 5;
            int base = clear(x, cz + 1, 1, 1);
            for (int i = 0; i < 9; i++) {
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        boolean corner = dx != 0 && dz != 0;
                        boolean eye = dx * dz == 0 && (i == 3 || i == 5) || !corner && i == 4 && dx == 0 && dz == 0;
                        if (i < 8 || corner) {
                            put(x + dx, base + i, cz + 1 + dz, !corner && i == 4 ? gem : eye ? paint : i == 7 ? carved : stone);
                        }
                    }
                }
            }
        }
    }

    /** Dos pisos comidos por el musgo, con la escalinata al sur y arboles a los lados. */
    private void jungleTemple(int cx, int cz) {
        Block stone = by(Blocks.COBBLESTONE, Blocks.NETHER_BRICKS, Blocks.PURPUR_BLOCK);
        Block mossy = by(Blocks.MOSSY_COBBLESTONE, Blocks.RED_NETHER_BRICKS, Blocks.MAGENTA_STAINED_GLASS);
        Block carved = by(Blocks.CHISELED_STONE_BRICKS, Blocks.CHISELED_NETHER_BRICKS, Blocks.PURPUR_PILLAR);
        int z = cz - 5;
        int y = clear(cx, z, 5, 3);
        int[][] floors = {{4, 3, 0, 4}, {3, 2, 4, 8}, {1, 1, 8, 10}};
        for (int[] floor : floors) {
            for (int i = floor[2]; i < floor[3]; i++) {
                for (int dx = -floor[0]; dx <= floor[0]; dx++) {
                    for (int dz = -floor[1]; dz <= floor[1]; dz++) {
                        boolean corner = Math.abs(dx) == floor[0] && Math.abs(dz) == floor[1];
                        boolean window = i == floor[2] + 2 && Math.floorMod(dx, 2) == 1 && dz == floor[1] && floor[0] > 1;
                        boolean moss = Math.floorMod(dx * 7 + dz * 5 + i * 3, 5) < 3;
                        put(cx + dx, y + i, z + dz, window ? Blocks.AIR : corner ? carved : moss ? mossy : stone);
                    }
                }
            }
            // Almenas en las esquinas de cada piso.
            for (int sx : new int[] {-1, 1}) {
                for (int sz : new int[] {-1, 1}) {
                    put(cx + sx * floor[0], y + floor[3], z + sz * floor[1], carved);
                }
            }
        }
        put(cx, y + 10, z, by(Blocks.EMERALD_BLOCK, Blocks.SHROOMLIGHT, Blocks.AMETHYST_BLOCK));
        for (int i = 0; i < 2; i++) {
            put(cx, y + i, z + 3, Blocks.AIR);
        }
        for (int i = 4; i < 6; i++) {
            put(cx, y + i, z + 2, Blocks.AIR);
        }
        if (world() == World.OVERWORLD) {
            for (int dx : new int[] {-4, -2, 3}) {
                for (int i = 1; i < 4; i++) {
                    if (i > 1 || dx != -2) {
                        put(cx + dx, y + i, z + 4, Blocks.VINE.defaultBlockState().setValue(VineBlock.NORTH, true));
                    }
                }
            }
        }
        tree(cx - 6, cz + 1, 7, Blocks.JUNGLE_LOG, Blocks.JUNGLE_LEAVES);
        tree(cx + 6, cz, 9, Blocks.JUNGLE_LOG, Blocks.JUNGLE_LEAVES);
        put(cx + 4, board.shape().column(cx + 4, cz + 5).topY() + 1, cz + 5, by(Blocks.MELON, Blocks.CRIMSON_FUNGUS, Blocks.AMETHYST_CLUSTER));
    }

    /** Asoma del agua por el norte, con dos brazos que se abren hacia el sur. */
    private void monument(int cx, int cz, boolean finished) {
        boolean lava = world() == World.NETHER;
        Block brick = lava ? Blocks.NETHER_BRICKS : Blocks.PRISMARINE_BRICKS;
        Block rough = lava ? Blocks.CRACKED_NETHER_BRICKS : Blocks.PRISMARINE;
        Block dark = lava ? Blocks.RED_NETHER_BRICKS : Blocks.DARK_PRISMARINE;
        Block light = lava ? Blocks.SHROOMLIGHT : Blocks.SEA_LANTERN;
        int y = TerrainShape.WATER_Y;
        // Los cimientos bajan hasta el fondo.
        for (int dx = -7; dx <= 7; dx++) {
            for (int dz = -8; dz <= 3; dz++) {
                boolean body = dz <= -3;
                boolean arm = Math.abs(dx) >= 5;
                if (!body && !arm) {
                    continue;
                }
                boolean post = Math.floorMod(dx, 2) == 1 && Math.floorMod(dz, 3) == 0;
                for (int down = board.shape().column(cx + dx, cz + dz).topY() + 1; down < y; down++) {
                    if (post || down == y - 1) {
                        put(cx + dx, down, cz + dz, post ? brick : rough);
                    }
                }
                put(cx + dx, y, cz + dz, Math.floorMod(dx + dz, 4) == 0 ? rough : brick);
                put(cx + dx, y + 1, cz + dz, Math.floorMod(dx * 3 + dz, 5) == 0 ? rough : brick);
            }
        }
        if (!finished) {
            return;
        }
        // El cuerpo, a escalones y con el corazon de oro.
        for (int step = 0; step < 4; step++) {
            for (int dx = -5 + step; dx <= 5 - step; dx++) {
                for (int dz = -8 + step; dz <= -3 - (step + 1) / 2; dz++) {
                    boolean edge = Math.abs(dx) == 5 - step || dz == -3 - (step + 1) / 2;
                    for (int i = 0; i < 2; i++) {
                        boolean window = edge && i == 0 && Math.floorMod(dx, 2) == 0 && dz == -3 - (step + 1) / 2;
                        put(cx + dx, y + 2 + step * 2 + i, cz + dz, window ? light : Math.floorMod(dx * 3 + dz + i, 5) == 0 ? rough : edge && step == 3 ? dark : brick);
                    }
                }
            }
        }
        put(cx, y + 10, cz - 5, light);
        put(cx, y + 11, cz - 5, dark);
        put(cx, y + 2, cz - 3, Blocks.GOLD_BLOCK);
        put(cx, y + 3, cz - 3, Blocks.GOLD_BLOCK);
        for (int side : new int[] {-1, 1}) {
            for (int dz = -2; dz <= 3; dz++) {
                put(cx + side * 6, y + 2, cz + dz, dz == 3 ? light : dark);
                if (Math.floorMod(dz, 2) == 1) {
                    for (int i = 2; i < 5; i++) {
                        put(cx + side * 7, y + i, cz + dz, brick);
                    }
                    put(cx + side * 7, y + 5, cz + dz, light);
                }
            }
        }
    }

    /** La casa grande con el tejado oscuro, un ala al oeste y robles negros al este. */
    private void mansion(int cx, int cz) {
        Block log = by(Blocks.DARK_OAK_LOG, Blocks.WARPED_STEM, Blocks.PURPUR_PILLAR);
        Block planks = by(Blocks.DARK_OAK_PLANKS, Blocks.WARPED_PLANKS, Blocks.PURPUR_BLOCK);
        Block wall = by(Blocks.BIRCH_PLANKS, Blocks.CRIMSON_PLANKS, Blocks.END_STONE_BRICKS);
        Block base = by(Blocks.COBBLESTONE, Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.END_STONE_BRICKS);
        house(cx, cz - 5, 5, 2, 9, log, planks, wall, base);
        house(cx - 5, cz, 2, 3, 5, log, planks, wall, base);
        int y = board.shape().column(cx, cz - 5).topY() + 1;
        // Portico sobre la puerta.
        for (int dx = -2; dx <= 2; dx++) {
            put(cx + dx, y + 3, cz - 2, planks);
            if (Math.abs(dx) == 2) {
                for (int i = 0; i < 3; i++) {
                    put(cx + dx, y + i, cz - 2, log);
                }
            }
        }
        for (int i = 0; i < 2; i++) {
            put(cx, y + i, cz - 3, Blocks.AIR);
        }
        tree(cx + 6, cz, 6, log, by(Blocks.DARK_OAK_LEAVES, Blocks.WARPED_WART_BLOCK, Blocks.CHORUS_PLANT));
        for (int dx = 2; dx <= 5; dx++) { // el jardin, con su seto
            stack(cx + dx, cz + 5, by(Blocks.RED_TULIP, Blocks.WARPED_FUNGUS, Blocks.CHORUS_FLOWER));
        }
    }

    /** Muros claros entre pilares, ventanas encendidas cada cuatro bloques de alto y tejado a cuatro aguas. */
    private void house(int x, int z, int halfWidth, int halfDepth, int height, Block log, Block planks, Block wall, Block base) {
        int y = clear(x, z, halfWidth, halfDepth);
        for (int dx = -halfWidth; dx <= halfWidth; dx++) {
            for (int dz = -halfDepth; dz <= halfDepth; dz++) {
                boolean sideX = Math.abs(dx) == halfWidth;
                boolean sideZ = Math.abs(dz) == halfDepth;
                if (!sideX && !sideZ) {
                    continue;
                }
                boolean pillar = sideX && sideZ || sideZ && !sideX && Math.floorMod(dx + halfWidth, 5) == 0;
                boolean pane = !pillar && Math.floorMod(sideZ ? dx : dz, 2) == 1;
                for (int i = 0; i < height; i++) {
                    boolean floor = i % 4 == 0;
                    boolean lit = pane && i % 4 == 2;
                    put(x + dx, y + i, z + dz, pillar ? log : i == 0 ? base : floor ? planks : lit ? Blocks.OCHRE_FROGLIGHT : wall);
                }
            }
        }
        int slopes = Math.min(halfWidth, halfDepth) + 1;
        for (int step = 0; step < slopes; step++) {
            for (int dx = -halfWidth + step; dx <= halfWidth - step; dx++) {
                for (int dz = -halfDepth + step; dz <= halfDepth - step; dz++) {
                    put(x + dx, y + height + step, z + dz, step == slopes - 1 ? cloth : planks);
                }
            }
        }
    }

    /** Fachada de columnas y, entre ellas, libros hasta el techo; encima, una cupula de cobre. */
    private void library(int cx, int cz) {
        int z = cz - 6;
        int y = clear(cx, z, 5, 3);
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -2; dz <= 3; dz++) {
                boolean front = dz == 3;
                boolean column = front && Math.floorMod(dx, 2) == 1;
                boolean shell = Math.abs(dx) == 5 || dz == -2 || dz == 2;
                for (int i = 0; i < 6; i++) {
                    if (column) {
                        put(cx + dx, y + i, z + dz, i == 0 || i == 5 ? Blocks.CHISELED_QUARTZ_BLOCK : Blocks.QUARTZ_PILLAR);
                    } else if (shell && !front) {
                        boolean books = dz == 2 && Math.abs(dx) < 5;
                        put(cx + dx, y + i, z + dz, !books ? Blocks.STONE_BRICKS : Math.floorMod(dx * 3 + i, 4) == 0 ? Blocks.CHISELED_BOOKSHELF : Blocks.BOOKSHELF);
                    }
                }
                put(cx + dx, y + 6, z + dz, front ? Blocks.QUARTZ_BRICKS : Blocks.STONE_BRICKS);
            }
            // El fronton.
            int peak = 3 - Math.abs(dx) / 2;
            for (int i = 0; i < peak; i++) {
                put(cx + dx, y + 7 + i, z + 3, dx == 0 && i == 1 ? cloth : Blocks.QUARTZ_BRICKS);
            }
        }
        put(cx, y, z + 2, Blocks.AIR);
        put(cx, y + 1, z + 2, Blocks.AIR);
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                for (int i = 0; i < 4; i++) {
                    double radius = Math.sqrt(dx * dx + dz * dz + i * i);
                    if (radius < 3.4 && radius >= 2.3) {
                        put(cx + dx, y + 7 + i, z + dz, dx == 0 || dz == 0 ? Blocks.WAXED_EXPOSED_CUT_COPPER : Blocks.WAXED_OXIDIZED_CUT_COPPER);
                    }
                }
            }
        }
        put(cx, y + 11, z, Blocks.LIGHTNING_ROD);
        for (int side : new int[] {-1, 1}) {
            int x = cx + side * 6;
            for (int dz = -1; dz <= 3; dz++) {
                boolean end = dz == -1 || dz == 3;
                int ground = board.shape().column(x, cz + dz).topY() + 1;
                for (int i = 0; i < 3; i++) {
                    put(x, ground + i, cz + dz, end ? Blocks.CHISELED_STONE_BRICKS : i == 1 && dz == 1 ? Blocks.CHISELED_BOOKSHELF : Blocks.BOOKSHELF);
                }
                put(x, ground + 3, cz + dz, end ? candles(Blocks.CANDLE) : Blocks.STONE_BRICK_SLAB.defaultBlockState());
            }
            stack(cx + side * 4, cz + 4, Blocks.LECTERN);
        }
    }

    /** El marco de pizarra reforzada que nadie sabe que abria, entre ruinas y sculk. */
    private void ancientCity(int cx, int cz) {
        int z = cz - 5;
        int y = clear(cx, z, 5, 1);
        for (int dx = -5; dx <= 5; dx++) {
            put(cx + dx, y, z, Blocks.DEEPSLATE_TILES);
            put(cx + dx, y, z + 1, Blocks.POLISHED_DEEPSLATE);
            for (int i = 1; i <= 9; i++) {
                if (Math.abs(dx) == 5 || i == 1 || i == 9) {
                    put(cx + dx, y + i, z, Blocks.REINFORCED_DEEPSLATE);
                }
            }
        }
        // Lo que se ve dentro del marco: oscuridad con vetas.
        for (int dx = -4; dx <= 4; dx++) {
            for (int i = 2; i < 9; i++) {
                if (Math.floorMod(dx * 5 + i * 3, 7) < 4) {
                    put(cx + dx, y + i, z - 1, Math.floorMod(dx + i * 2, 5) == 0 ? Blocks.CRYING_OBSIDIAN : Blocks.SCULK);
                }
            }
        }
        for (int dx = -4; dx <= 4; dx += 2) {
            put(cx + dx, y + 1, z + 1, dx % 4 == 0 ? candles(Blocks.CYAN_CANDLE) : Blocks.SOUL_LANTERN.defaultBlockState());
        }
        for (int side : new int[] {-1, 1}) {
            // Columnas rotas, cada una a su altura.
            int[] heights = {5, 3, 6};
            for (int i = 0; i < heights.length; i++) {
                int x = cx + side * (i == 1 ? 5 : 6);
                int pz = cz - 2 + i * 3;
                int ground = board.shape().column(x, pz).topY() + 1;
                int tall = side < 0 ? heights[i] : heights[2 - i];
                for (int h = 0; h < tall; h++) {
                    put(x, ground + h, pz, h == 0 ? Blocks.CHISELED_DEEPSLATE : h % 3 == 2 ? Blocks.CRACKED_DEEPSLATE_BRICKS : Blocks.DEEPSLATE_BRICKS);
                }
                put(x, ground + tall, pz, tall == 6 ? Blocks.SOUL_LANTERN : Blocks.DEEPSLATE_BRICK_WALL);
                put(x - side, ground, pz, i == 1 ? Blocks.GRAY_WOOL : Blocks.DEEPSLATE_BRICK_WALL);
            }
            stack(cx + side * 3, cz + 5, Blocks.SCULK_SHRIEKER);
        }
    }

    /** Un patio de toba y cobre con el generador en alto, las camaras acorazadas y bombillas en las torres. */
    private void chamber(int cx, int cz) {
        int z = cz - 5;
        int y = clear(cx, z, 5, 3);
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -3; dz <= 1; dz++) {
                boolean back = dz <= -2;
                int tall = back ? 6 : Math.abs(dx) >= 4 ? 4 : 1;
                for (int i = 0; i < tall; i++) {
                    boolean band = i == 3;
                    Block brick = band ? Blocks.WAXED_OXIDIZED_COPPER : Math.floorMod(dx + dz + i, 4) == 0 ? Blocks.CHISELED_TUFF_BRICKS : Blocks.TUFF_BRICKS;
                    put(cx + dx, y + i, z + dz, tall == 1 ? Blocks.POLISHED_TUFF : brick);
                }
            }
        }
        // Las rejas del fondo dejan ver la luz azul del reto.
        for (int dx : new int[] {-2, -1, 1, 2}) {
            for (int i = 1; i < 5; i++) {
                put(cx + dx, y + i, z - 2, i == 2 || i == 3 ? Blocks.SOUL_LANTERN : Blocks.WAXED_OXIDIZED_COPPER_GRATE);
                put(cx + dx, y + i, z - 1, Blocks.WAXED_OXIDIZED_COPPER_GRATE);
            }
        }
        put(cx, y + 1, z, Blocks.WAXED_CHISELED_COPPER);
        put(cx, y + 2, z, Blocks.TRIAL_SPAWNER.defaultBlockState().setValue(TrialSpawnerBlock.OMINOUS, true));
        for (int side : new int[] {-1, 1}) {
            put(cx + side * 3, y + 1, z + 1, Blocks.VAULT.defaultBlockState().setValue(VaultBlock.OMINOUS, true).setValue(VaultBlock.FACING, Direction.SOUTH));
            tower(cx + side * 5, z - 2, y, 9);
            tower(cx + side * 6, cz + 2, clear(cx + side * 6, cz + 2, 1, 1), 5);
        }
        for (int dx = -3; dx <= 3; dx++) {
            put(cx + dx, y + 6, z - 2, dx % 2 == 0 ? Blocks.TUFF_BRICK_WALL : Blocks.CHISELED_TUFF);
        }
        put(cx, y + 7, z - 2, cloth);
        put(cx, y + 8, z - 2, cloth);
    }

    private void tower(int x, int z, int y, int height) {
        for (int i = 0; i < height; i++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    boolean corner = dx != 0 && dz != 0;
                    put(x + dx, y + i, z + dz, corner ? Blocks.WAXED_WEATHERED_CUT_COPPER : i % 4 == 2 ? Blocks.CHISELED_TUFF_BRICKS : Blocks.TUFF_BRICKS);
                }
            }
        }
        put(x, y + height, z, Blocks.WAXED_COPPER_BULB.defaultBlockState().setValue(CopperBulbBlock.LIT, true));
    }

    /** Una piramide de netherita encendida, con el haz del color de su dueno, y cuatro obeliscos. */
    private void beacon(int cx, int cz) {
        int z = cz - 4;
        int y = clear(cx, z, 4, 4);
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 2; dz++) {
                put(cx + dx, y, z + dz, Math.floorMod(dx + dz, 2) == 0 ? Blocks.GOLD_BLOCK : Blocks.GILDED_BLACKSTONE);
            }
        }
        for (int step = 0; step < 3; step++) {
            for (int dx = -3 + step; dx <= 3 - step; dx++) {
                for (int dz = -4 + step; dz <= 2 - step; dz++) {
                    put(cx + dx, y + 1 + step, z + dz, Blocks.NETHERITE_BLOCK);
                }
            }
        }
        put(cx, y + 4, z - 1, Blocks.BEACON);
        put(cx, y + 5, z - 1, glass());
        for (int side : new int[] {-1, 1}) {
            for (int dz : new int[] {-3, 3}) {
                int x = cx + side * 6;
                int ground = board.shape().column(x, cz + dz).topY() + 1;
                int tall = dz < 0 ? 7 : 5;
                for (int i = 0; i < tall; i++) {
                    put(x, ground + i, cz + dz, i == 0 ? Blocks.CHISELED_POLISHED_BLACKSTONE : i == tall - 2 ? Blocks.GILDED_BLACKSTONE : Blocks.POLISHED_BLACKSTONE_BRICKS);
                }
                put(x, ground + tall, cz + dz, Blocks.GOLD_BLOCK);
                put(x, ground + tall + 1, cz + dz, Blocks.SOUL_LANTERN);
            }
        }
        for (int dx = -1; dx <= 1; dx++) {
            put(cx + dx, y, z + 3, Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH));
        }
    }

    // --- Ayudas ---

    /** El material y dos torres de andamio con su grua, a los lados de lo que se levanta. */
    private void scaffold(int cx, int cz, boolean afloat) {
        Block pole = style.fence();
        for (int side : new int[] {-1, 1}) {
            int x = cx + side * 5;
            int y = afloat ? TerrainShape.WATER_Y + 1 : board.shape().column(x, cz - 3).topY() + 1;
            for (int i = 0; i < 7; i++) {
                for (int dx = 0; dx <= 1; dx++) {
                    for (int dz = 0; dz <= 1; dz++) {
                        put(x + side * dx, y + i, cz - 4 + dz, i % 3 == 2 ? style.planks() : (dx + dz) % 2 == 0 ? pole : Blocks.AIR);
                    }
                }
            }
        }
        int top = (afloat ? TerrainShape.WATER_Y + 1 : board.shape().column(cx - 5, cz - 3).topY() + 1) + 7;
        for (int i = 0; i < 3; i++) {
            put(cx - 5, top + i, cz - 4, style.stake());
        }
        for (int dx = -5; dx <= 0; dx++) {
            put(cx + dx, top + 3, cz - 4, style.stake());
        }
        for (int i = 0; i < 3; i++) {
            put(cx, top + i, cz - 4, i == 0 ? style.wall() : Blocks.CHAIN);
        }
        if (!afloat) {
            stack(cx + 4, cz + 3, style.wall(), style.wall());
            stack(cx + 5, cz + 3, style.wall());
            stack(cx - 4, cz + 3, Blocks.CRAFTING_TABLE);
            stack(cx - 5, cz + 3, style.planks(), style.planks());
        }
    }

    private void tree(int x, int z, int height, Block log, Block leaves) {
        Block trunk = log == Blocks.JUNGLE_LOG ? by(log, Blocks.CRIMSON_STEM, Blocks.PURPUR_PILLAR) : log;
        Block crown = leaves == Blocks.JUNGLE_LEAVES ? by(leaves, Blocks.NETHER_WART_BLOCK, Blocks.PURPLE_STAINED_GLASS) : leaves;
        int y = board.shape().column(x, z).topY() + 1;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                for (int i = -2; i <= 1; i++) {
                    int reach = i == 1 ? 1 : 2;
                    if (Math.abs(dx) <= reach && Math.abs(dz) <= reach && (Math.abs(dx) + Math.abs(dz) < 2 * reach || Math.floorMod(dx + dz * 3 + i, 3) == 0)) {
                        put(x + dx, y + height + i, z + dz, crown);
                    }
                }
            }
        }
        for (int i = 0; i < height; i++) {
            put(x, y + i, z, trunk);
        }
    }

    private World world() {
        return board.setup().world();
    }

    /** El bloque que toca en cada mundo. */
    private Block by(Block overworld, Block nether, Block end) {
        return switch (world()) {
            case NETHER -> nether;
            case END -> end;
            default -> overworld;
        };
    }

    /** Cristal del color de su dueno: tine el haz del faro. */
    private Block glass() {
        ResourceLocation wool = BuiltInRegistries.BLOCK.getKey(cloth);
        return BuiltInRegistries.BLOCK.get(wool.withPath(path -> path.replace("_wool", "_stained_glass")));
    }

    private static BlockState candles(Block candle) {
        return candle.defaultBlockState().setValue(CandleBlock.CANDLES, 3).setValue(CandleBlock.LIT, true);
    }

    @Override
    protected void put(int x, int y, int z, Block block) {
        BlockState state = block.defaultBlockState();
        put(x, y, z, block instanceof LeavesBlock
                ? state.setValue(LeavesBlock.PERSISTENT, true).setValue(LeavesBlock.DISTANCE, 1) : state);
    }

    /** Nada sale de la casilla, ni pasa del techo cuando esta a medias. */
    private void put(int x, int y, int z, BlockState state) {
        if (y > ceiling || !canvas.contains(x, z)) {
            return;
        }
        TerrainShape.Column column = board.shape().column(x, z);
        if (column.edge() >= 0.4 && board.grid().validRow(column.row()) && board.grid().index(column.col(), column.row()) == tile) {
            canvas.write(x, y, z, state);
        }
    }
}
