package io.github.kikomola.civicraft.world;

import io.github.kikomola.civicraft.core.Board;
import io.github.kikomola.civicraft.core.City;
import io.github.kikomola.civicraft.core.Project;
import io.github.kikomola.civicraft.core.TerrainShape;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.FurnaceBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Los barrios. Cada uno ocupa su casilla: al norte, lo que lo distingue desde el principio; al oeste, el segundo nivel de su edificio, y
 * al este, el tercero. El centro queda libre para las unidades.
 */
final class DistrictPainter {
    static final Project[] ALL = {Project.CAMPUS, Project.INDUSTRIAL_QUARTER, Project.COMMERCIAL_QUARTER, Project.ARTS_PLAZA, Project.HOLY_SITE};

    private final Board board;
    private final Canvas canvas;
    private final City city;
    private final Style style;
    /** Lana del color de su dueno. */
    private final Block cloth;

    DistrictPainter(Board board, Canvas canvas, City city, Style style) {
        this.board = board;
        this.canvas = canvas;
        this.city = city;
        this.style = style;
        this.cloth = BoardWorld.wool(city.owner());
    }

    /** @param cx centro de su casilla */
    void paint(Project district, int cx, int cz) {
        boolean finished = city.industry().has(district);
        plot(district, cz, finished);
        if (!finished) {
            stack(cx - 3, cz - 3, style.planks(), style.planks());
            stack(cx - 2, cz - 3, style.planks());
            stack(cx + 3, cz - 3, Blocks.CRAFTING_TABLE);
            return;
        }
        switch (district) {
            case CAMPUS -> {
                lectureHall(cx, cz - 6);
                if (city.industry().has(Project.ENCHANTING_HALL)) {
                    enchantingHall(cx - 5, cz);
                }
                if (city.industry().has(Project.OBSERVATORY)) {
                    observatory(cx + 5, cz);
                }
            }
            case INDUSTRIAL_QUARTER -> {
                smithy(cx, cz - 6);
                if (city.industry().has(Project.BLAST_FURNACE)) {
                    blastFurnace(cx - 5, cz);
                }
                if (city.industry().has(Project.FACTORY)) {
                    factory(cx + 5, cz);
                }
            }
            case ARTS_PLAZA -> {
                bandstand(cx, cz - 6);
                if (city.industry().has(Project.THEATER)) {
                    theater(cx - 5, cz);
                }
                if (city.industry().has(Project.MUSEUM)) {
                    museum(cx + 5, cz);
                }
            }
            case HOLY_SITE -> {
                shrine(cx, cz - 6);
                if (city.industry().has(Project.MONASTERY)) {
                    monastery(cx - 5, cz);
                }
                if (city.industry().has(Project.CATHEDRAL)) {
                    cathedral(cx + 5, cz);
                }
            }
            default -> {
                stalls(cx, cz - 6);
                if (city.industry().has(Project.BANK)) {
                    bank(cx - 5, cz);
                }
                if (city.industry().has(Project.GRAND_BAZAAR)) {
                    bazaar(cx + 5, cz);
                }
            }
        }
        lamp(cx - 3, cz + 6);
        lamp(cx + 2, cz + 6);
    }

    /** El suelo, con un bordillo; en obras, solo el replanteo. */
    private void plot(Project district, int cz, boolean finished) {
        int tile = city.industry().siteOf(district);
        Block[] floor = switch (district) {
            case CAMPUS -> new Block[] {Blocks.POLISHED_ANDESITE, Blocks.ANDESITE};
            case INDUSTRIAL_QUARTER -> new Block[] {Blocks.GRAVEL, style.street()};
            case ARTS_PLAZA -> new Block[] {Blocks.POLISHED_DIORITE, Blocks.CALCITE};
            case HOLY_SITE -> new Block[] {Blocks.MOSS_BLOCK, Blocks.MOSS_BLOCK};
            default -> new Block[] {Blocks.POLISHED_GRANITE, Blocks.GRANITE};
        };
        for (int x = canvas.pos.getMinBlockX(); x <= canvas.pos.getMaxBlockX(); x++) {
            for (int z = canvas.pos.getMinBlockZ(); z <= canvas.pos.getMaxBlockZ(); z++) {
                TerrainShape.Column column = board.shape().column(x, z);
                if (!board.grid().validRow(column.row()) || board.grid().index(column.col(), column.row()) != tile || column.edge() < 1) {
                    continue;
                }
                boolean rim = column.edge() < 2.1;
                int y = column.topY();
                canvas.write(x, y + 1, z, Blocks.AIR.defaultBlockState()); // matojos
                if (finished) {
                    canvas.write(x, y, z, (rim ? style.wall() : floor[Math.floorMod(x + z, 2)]).defaultBlockState());
                } else if (rim) {
                    canvas.write(x, y, z, Blocks.COARSE_DIRT.defaultBlockState());
                    if (Math.floorMod(x + z, 3) == 0) {
                        canvas.write(x, y + 1, z, style.marker().defaultBlockState());
                    }
                }
            }
        }
    }

    // --- Campus ---

    /** Un aula abierta: estanterias al fondo, un atril y un techo a dos aguas sobre cuatro postes. @param x el centro, como en todos los demas */
    private void lectureHall(int x, int z) {
        int y = clear(x, z, 3, 2);
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                boolean post = Math.abs(dx) == 3 && Math.abs(dz) == 2;
                for (int i = 0; i < 3; i++) {
                    if (post) {
                        put(x + dx, y + i, z + dz, style.stake());
                    } else if (dz == -2) {
                        put(x + dx, y + i, z + dz, Math.floorMod(dx + i, 3) == 0 ? Blocks.CHISELED_BOOKSHELF : Blocks.BOOKSHELF);
                    }
                }
                int slope = 2 - Math.abs(dz);
                put(x + dx, y + 3 + slope, z + dz, dz == 0 ? cloth : style.planks());
                if (slope > 0 && Math.abs(dx) == 3) {
                    for (int i = 0; i < slope; i++) {
                        put(x + dx, y + 3 + i, z + dz, style.planks());
                    }
                }
            }
        }
        canvas.set(x, y, z, Blocks.LECTERN.defaultBlockState());
    }

    /** La mesa de encantamientos en alto, rodeada de estanterias, y sin techo para que se vea desde arriba. */
    private void enchantingHall(int x, int z) {
        int y = clear(x, z, 2, 2);
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                boolean corner = Math.abs(dx) == 2 && Math.abs(dz) == 2;
                boolean ring = Math.abs(dx) == 2 || Math.abs(dz) == 2;
                boolean door = dz == 2 && Math.abs(dx) < 2;
                put(x + dx, y - 1, z + dz, ring ? style.wall() : Blocks.CRYING_OBSIDIAN);
                if (corner) {
                    for (int i = 0; i < 4; i++) {
                        put(x + dx, y + i, z + dz, Blocks.PURPUR_PILLAR);
                    }
                    put(x + dx, y + 4, z + dz, Blocks.END_ROD);
                } else if (ring && !door) {
                    for (int i = 0; i < 2; i++) {
                        put(x + dx, y + i, z + dz, Blocks.BOOKSHELF);
                    }
                    put(x + dx, y + 2, z + dz, Blocks.PURPUR_SLAB);
                }
            }
        }
        put(x, y, z, Blocks.OBSIDIAN);
        put(x, y + 1, z, Blocks.ENCHANTING_TABLE);
    }

    /** Una torre redonda con cupula de cobre, y el telescopio asomado por ella. */
    private void observatory(int x, int z) {
        int y = clear(x, z, 2, 2);
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (Math.abs(dx) + Math.abs(dz) == 4) {
                    continue;
                }
                for (int i = 0; i < 6; i++) {
                    boolean window = i == 3 && (dx == 0 || dz == 0);
                    put(x + dx, y + i, z + dz, window ? Blocks.AMETHYST_BLOCK : i == 5 ? Blocks.WAXED_CUT_COPPER : style.wall());
                }
                put(x + dx, y + 6, z + dz, Blocks.WAXED_OXIDIZED_CUT_COPPER);
                put(x + dx, y + 7, z + dz, Blocks.WAXED_OXIDIZED_CUT_COPPER);
                if (Math.abs(dx) < 2 && Math.abs(dz) < 2) {
                    put(x + dx, y + 8, z + dz, Blocks.WAXED_OXIDIZED_CUT_COPPER);
                }
            }
        }
        put(x, y + 1, z + 2, Blocks.AIR);
        put(x, y, z + 2, Blocks.AIR);
        // El telescopio sale hacia el sur y hacia arriba.
        for (int i = 0; i < 5; i++) {
            put(x, y + 8 + i, z + i, i == 4 ? Blocks.AMETHYST_BLOCK : Blocks.WAXED_COPPER_BLOCK);
            if (i < 4) {
                put(x, y + 9 + i, z + i, Blocks.WAXED_COPPER_BLOCK);
            }
        }
    }

    // --- Industrial ---

    /** Un cobertizo con tres hornos encendidos y su chimenea. */
    private void smithy(int x, int z) {
        int y = clear(x, z, 3, 2);
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                boolean post = Math.abs(dx) == 3 && dz == 2;
                for (int i = 0; i < 3; i++) {
                    if (post) {
                        put(x + dx, y + i, z + dz, style.stake());
                    } else if (dz == -2 || Math.abs(dx) == 3 && dz < 1) {
                        put(x + dx, y + i, z + dz, Blocks.BRICKS);
                    }
                }
                if (dz < 2) {
                    put(x + dx, y + 3 + (dz < 0 ? 1 : 0), z + dz, dx == 0 ? cloth : style.planks());
                }
                if (dz == -2) {
                    put(x + dx, y + 3, z + dz, Blocks.BRICKS);
                }
            }
        }
        for (int dx = -1; dx <= 1; dx++) {
            canvas.set(x + dx, y, z - 1, Blocks.BLAST_FURNACE.defaultBlockState().setValue(FurnaceBlock.FACING, Direction.SOUTH).setValue(FurnaceBlock.LIT, true));
        }
        canvas.set(x + 2, y, z + 2, Blocks.ANVIL.defaultBlockState());
        put(x - 2, y, z + 2, Blocks.COAL_BLOCK);
        chimney(x + 2, y + 3, z - 2, 4);
    }

    /** Un horno de ladrillo mas alto que las casas, que se estrecha hacia arriba y ensena la lumbre por abajo. */
    private void blastFurnace(int x, int z) {
        int y = clear(x, z, 2, 2);
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                int far = Math.max(Math.abs(dx), Math.abs(dz));
                for (int i = 0; i < 9; i++) {
                    if (far > (i < 3 ? 2 : 1)) {
                        continue;
                    }
                    boolean mouth = dz == 2 && dx == 0 && i < 2 || dx == 2 && dz == 0 && i < 2;
                    put(x + dx, y + i, z + dz, mouth ? Blocks.MAGMA_BLOCK : i == 2 || i == 8 ? Blocks.POLISHED_BLACKSTONE_BRICKS : i == 5 ? cloth : Blocks.BRICKS);
                }
            }
        }
        put(x, y + 8, z, Blocks.MAGMA_BLOCK);
        put(x, y + 9, z, Blocks.CAMPFIRE);
        put(x - 1, y, z + 3, Blocks.IRON_BLOCK);
        put(x - 2, y, z + 3, Blocks.RAW_IRON_BLOCK);
    }

    /** Una nave con el tejado en sierra, lamparas de redstone y pistones en la fachada. */
    private void factory(int x, int z) {
        int y = clear(x, z, 2, 3);
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                boolean shell = Math.abs(dx) == 2 || Math.abs(dz) == 3;
                boolean corner = Math.abs(dx) == 2 && Math.abs(dz) == 3;
                for (int i = 0; shell && i < 4; i++) {
                    put(x + dx, y + i, z + dz, corner ? Blocks.POLISHED_BLACKSTONE_BRICKS : Blocks.BRICKS);
                    if (i == 2 && !corner && Math.floorMod(dx + dz, 2) == 1) {
                        canvas.set(x + dx, y + i, z + dz, Blocks.REDSTONE_LAMP.defaultBlockState().setValue(RedstoneLampBlock.LIT, true));
                    }
                }
                // Tres dientes de dos bloques, con el cristal mirando al sur.
                int tooth = Math.floorMod(dz + 3, 3);
                put(x + dx, y + 4, z + dz, Blocks.WAXED_COPPER_BLOCK);
                if (tooth < 2 && dz < 3) {
                    put(x + dx, y + 5, z + dz, tooth == 0 ? Blocks.WAXED_COPPER_BLOCK : Blocks.TINTED_GLASS);
                }
            }
        }
        for (int dx = -1; dx <= 1; dx++) {
            canvas.set(x + dx, y, z + 3, dx == 0 ? Blocks.REDSTONE_BLOCK.defaultBlockState()
                    : Blocks.PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, Direction.SOUTH));
        }
        chimney(x + 2, y + 4, z - 3, 5);
        chimney(x + 2, y + 4, z - 1, 4);
    }

    /** @param y donde empieza @param height sin contar el humo */
    private void chimney(int x, int y, int z, int height) {
        for (int i = 0; i < height; i++) {
            put(x, y + i, z, i == height - 1 ? Blocks.POLISHED_BLACKSTONE_BRICKS : Blocks.BRICKS);
        }
        put(x, y + height, z, Blocks.CAMPFIRE);
    }

    // --- Comercial ---

    /** Dos puestos con el toldo a rayas. */
    private void stalls(int x, int z) {
        int y = clear(x, z, 4, 1);
        for (int side : new int[] {-1, 1}) {
            for (int dx = 0; dx < 4; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    int px = side < 0 ? x - 4 + dx : x + 1 + dx;
                    if ((dx == 0 || dx == 3) && dz != 0) {
                        put(px, y, z + dz, style.fence());
                        put(px, y + 1, z + dz, style.fence());
                    }
                    Block canopy = side < 0 ? cloth : Blocks.YELLOW_WOOL;
                    put(px, y + (dz == 1 ? 2 : 3), z + dz, dx % 2 == 0 ? canopy : Blocks.WHITE_WOOL);
                }
            }
        }
        BlockState barrel = Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP);
        canvas.set(x - 3, y, z + 1, barrel);
        put(x - 2, y, z + 1, Blocks.MELON);
        put(x + 2, y, z + 1, Blocks.PUMPKIN);
        canvas.set(x + 3, y, z + 1, barrel);
        put(x, y, z, Blocks.EMERALD_BLOCK);
    }

    /** Fachada de columnas, escalinata y tejado con remate de oro. */
    private void bank(int x, int z) {
        int y = clear(x, z, 2, 3);
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -3; dz <= 2; dz++) {
                put(x + dx, y, z + dz, Blocks.SMOOTH_QUARTZ);
                boolean column = dz == 2 && dx % 2 == 0;
                boolean room = dz < 1 && (Math.abs(dx) == 2 || dz == -3 || dz == 0);
                for (int i = 1; i < 5; i++) {
                    if (column) {
                        put(x + dx, y + i, z + dz, Blocks.QUARTZ_PILLAR);
                    } else if (room) {
                        put(x + dx, y + i, z + dz, dz == 0 && dx == 0 && i < 4 ? Blocks.GOLD_BLOCK : Blocks.QUARTZ_BRICKS);
                    }
                }
                put(x + dx, y + 5, z + dz, Blocks.SMOOTH_QUARTZ);
                if (Math.abs(dx) < 2) {
                    put(x + dx, y + 6, z + dz, cloth);
                }
                if (dx == 0) {
                    put(x, y + 7, z + dz, Blocks.GOLD_BLOCK);
                }
            }
            put(x + dx, y, z + 3, Blocks.SMOOTH_QUARTZ_SLAB);
        }
    }

    /** Una carpa enorme de colores, con el genero debajo. */
    private void bazaar(int x, int z) {
        int y = clear(x, z, 2, 4);
        Block[] stripes = {cloth, Blocks.YELLOW_WOOL, cloth, Blocks.WHITE_WOOL};
        for (int dz = -4; dz <= 4; dz++) {
            Block stripe = stripes[Math.floorMod(dz, stripes.length)];
            for (int dx = -2; dx <= 2; dx++) {
                put(x + dx, y + 6 - Math.abs(dx), z + dz, stripe);
                if (Math.abs(dx) == 2) {
                    put(x + dx, y + 3, z + dz, dz % 4 == 0 ? style.fence() : Math.floorMod(dz, 2) == 1 ? stripe : Blocks.AIR);
                    for (int i = 0; dz % 4 == 0 && i < 3; i++) {
                        put(x + dx, y + i, z + dz, style.fence());
                    }
                }
            }
        }
        put(x, y + 7, z + 4, Blocks.GOLD_BLOCK);
        put(x, y + 7, z - 4, Blocks.GOLD_BLOCK);
        canvas.set(x, y + 5, z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        Block[] goods = {Blocks.EMERALD_BLOCK, Blocks.CHEST, Blocks.LAPIS_BLOCK, Blocks.BARREL, Blocks.HAY_BLOCK, Blocks.DECORATED_POT, Blocks.HONEYCOMB_BLOCK};
        for (int dz = -3; dz <= 3; dz++) {
            put(x + (Math.floorMod(dz, 2) == 0 ? -1 : 1), y, z + dz, goods[dz + 3]);
        }
        put(x - 1, y, z + 4, Blocks.EMERALD_BLOCK);
        put(x + 1, y, z + 4, Blocks.GOLD_BLOCK);
    }

    // --- Artes ---

    /** Un templete redondo, con la gramola dentro y el tejado a gajos. */
    private void bandstand(int x, int z) {
        int y = clear(x, z, 3, 3);
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                int far = dx * dx + dz * dz;
                if (far > 10) {
                    continue;
                }
                put(x + dx, y, z + dz, Blocks.SMOOTH_QUARTZ_SLAB);
                if (far >= 9) {
                    for (int i = 0; i < 3; i++) {
                        put(x + dx, y + i, z + dz, Math.abs(dx) == 1 || Math.abs(dz) == 1 ? Blocks.QUARTZ_PILLAR : Blocks.AIR);
                    }
                }
                Block slice = dx == 0 || dz == 0 || Math.abs(dx) == Math.abs(dz) ? cloth : Blocks.WHITE_WOOL;
                put(x + dx, y + (far >= 5 ? 3 : 4), z + dz, slice);
                if (far < 2) {
                    put(x + dx, y + 5, z + dz, slice);
                }
            }
        }
        put(x, y + 6, z, Blocks.GOLD_BLOCK);
        put(x, y, z, Blocks.JUKEBOX);
    }

    /** Un escenario con el telon abierto y tres filas de gradas al aire libre. */
    private void theater(int x, int z) {
        int y = clear(x, z, 2, 4);
        for (int dx = -2; dx <= 2; dx++) {
            boolean side = Math.abs(dx) == 2;
            for (int i = 0; i < 6; i++) {
                put(x + dx, y + i, z - 4, i == 5 ? Blocks.GOLD_BLOCK : side ? Blocks.DARK_OAK_PLANKS : Blocks.BLACKSTONE);
                if (i > 0 && i < 5 && (side || i == 4)) {
                    put(x + dx, y + i, z - 3, i == 4 && dx == 0 ? cloth : Blocks.RED_WOOL);
                }
            }
            for (int dz = -3; dz <= -1; dz++) {
                put(x + dx, y, z + dz, Blocks.DARK_OAK_PLANKS);
            }
            for (int row = 1; row <= 3; row++) {
                for (int i = 0; i < row; i++) {
                    put(x + dx, y + i, z + 1 + row, i == row - 1 && Math.floorMod(dx + row, 2) == 0 ? Blocks.RED_WOOL : Blocks.SMOOTH_QUARTZ);
                }
            }
        }
        put(x - 1, y + 1, z - 2, Blocks.CARVED_PUMPKIN);
        put(x + 1, y + 1, z - 3, Blocks.SEA_LANTERN);
    }

    /** Una piramide de cristal con un esqueleto antiguo dentro y vasijas en la puerta. */
    private void museum(int x, int z) {
        int y = clear(x, z, 2, 3);
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                int rim = Math.min(2 - Math.abs(dx), 3 - Math.abs(dz));
                boolean corner = rim == 0 && Math.abs(dx) == 2 && Math.abs(dz) == 3;
                if (rim == 0) {
                    put(x + dx, y, z + dz, Blocks.QUARTZ_BRICKS);
                }
                for (int i = 1 + rim; i <= 2 + rim * 2; i++) {
                    if (i > 2 * rim) {
                        put(x + dx, y + i, z + dz, corner ? Blocks.QUARTZ_PILLAR : Blocks.LIGHT_BLUE_STAINED_GLASS);
                    }
                }
            }
        }
        put(x, y + 7, z, Blocks.GOLD_BLOCK);
        for (int dz = -2; dz <= 2; dz++) {
            put(x, y + 1, z + dz, Blocks.BONE_BLOCK);
            if (dz % 2 == 0) {
                put(x - 1, y, z + dz, Blocks.BONE_BLOCK);
                put(x + 1, y, z + dz, Blocks.BONE_BLOCK);
            }
        }
        put(x, y, z + 3, Blocks.AIR);
        put(x, y + 1, z + 3, Blocks.AIR);
        put(x - 1, y, z + 4, Blocks.DECORATED_POT);
        put(x + 1, y, z + 4, Blocks.DECORATED_POT);
    }

    // --- Lugar sagrado ---

    /** Un arco viejo con velas y, detras, un arbol en flor. */
    private void shrine(int x, int z) {
        int y = clear(x, z, 3, 2);
        for (int i = 0; i < 4; i++) {
            put(x, y + i, z - 1, Blocks.OAK_LOG);
        }
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                for (int i = 3; i < 7; i++) {
                    if (dx * dx + dz * dz + (i - 4) * (i - 4) * 2 < 9 + Math.floorMod(dx * 5 + dz * 3 + i, 3)) {
                        canvas.leaf(x + dx, y + i, z - 1 + dz, Math.floorMod(dx * 2 + dz * 5 + i * 3, 4) == 0 ? Blocks.AZALEA_LEAVES : Blocks.FLOWERING_AZALEA_LEAVES);
                    }
                }
            }
        }
        for (int side : new int[] {-2, 2}) {
            for (int i = 0; i < 3; i++) {
                put(x + side, y + i, z + 2, i == 1 ? Blocks.MOSSY_STONE_BRICKS : Blocks.CHISELED_STONE_BRICKS);
            }
        }
        for (int dx = -3; dx <= 3; dx++) {
            put(x + dx, y + 3, z + 2, dx == 0 ? cloth : Blocks.MOSSY_STONE_BRICKS);
        }
        canvas.set(x, y, z + 1, Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
        canvas.set(x, y + 1, z + 1, Blocks.WHITE_CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 4).setValue(CandleBlock.LIT, true));
        put(x - 1, y, z + 2, Blocks.AZURE_BLUET);
        put(x + 1, y, z + 2, Blocks.PINK_TULIP);
    }

    /** Un claustro con el jardin a cielo abierto y una torre con su campana. */
    private void monastery(int x, int z) {
        int y = clear(x, z, 2, 3);
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                boolean shell = Math.abs(dx) == 2 || Math.abs(dz) == 3;
                if (!shell) {
                    put(x + dx, y - 1, z + dz, Blocks.GRASS_BLOCK);
                    continue;
                }
                boolean arch = Math.floorMod(dx + dz, 2) == 0;
                for (int i = 0; i < 3; i++) {
                    put(x + dx, y + i, z + dz, i == 1 && arch ? Blocks.AIR : style.wall());
                }
                put(x + dx, y + 3, z + dz, style.planks());
            }
        }
        put(x, y, z, Blocks.FLOWERING_AZALEA);
        put(x, y, z + 2, Blocks.ALLIUM);
        put(x, y, z - 2, Blocks.CORNFLOWER);
        for (int i = 3; i < 9; i++) {
            for (int dx = -2; dx <= 0; dx++) {
                for (int dz = -3; dz <= -1; dz++) {
                    boolean middle = dx == -1 && dz == -2;
                    boolean open = i == 6 || i == 7;
                    if (!middle && !(open && (dx == -1 || dz == -2))) {
                        put(x + dx, y + i, z + dz, i == 8 ? cloth : style.wall());
                    }
                }
            }
        }
        put(x - 1, y + 5, z - 2, style.wall());
        put(x - 1, y + 6, z - 2, Blocks.BELL);
        put(x - 1, y + 8, z - 2, cloth);
        put(x - 1, y + 9, z - 2, cloth);
        put(x - 1, y + 10, z - 2, Blocks.LIGHTNING_ROD);
    }

    /** Una nave con vidrieras, un roseton y dos agujas en la fachada. */
    private void cathedral(int x, int z) {
        int y = clear(x, z, 2, 4);
        Block[] glass = {Blocks.MAGENTA_STAINED_GLASS, Blocks.YELLOW_STAINED_GLASS, Blocks.CYAN_STAINED_GLASS};
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -4; dz <= 3; dz++) {
                boolean shell = Math.abs(dx) == 2 || dz == -4 || dz == 3;
                for (int i = 0; shell && i < 6; i++) {
                    boolean window = Math.abs(dx) == 2 && Math.floorMod(dz, 2) == 1 && dz > -4 && dz < 3 && i > 0 && i < 5;
                    put(x + dx, y + i, z + dz, window ? glass[Math.floorMod(dz, glass.length)] : style.wall());
                }
                // El tejado sube hasta el centro.
                int slope = 2 - Math.abs(dx);
                for (int i = 0; i <= slope; i++) {
                    put(x + dx, y + 6 + i, z + dz, i == slope ? dx == 0 ? cloth : Blocks.DEEPSLATE_TILES : style.wall());
                }
            }
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int i = 4; i < 7; i++) {
                put(x + dx, y + i, z + 3, dx == 0 && i == 5 ? Blocks.SEA_LANTERN : dx == 0 || i == 5 ? Blocks.YELLOW_STAINED_GLASS : Blocks.MAGENTA_STAINED_GLASS);
            }
        }
        for (int side : new int[] {-2, 2}) {
            for (int i = 0; i < 12; i++) {
                put(x + side, y + i, z + 4, i > 9 ? Blocks.DEEPSLATE_TILES : i == 8 ? Blocks.GOLD_BLOCK : style.wall());
                if (i > 5 && i < 10) {
                    put(x + side, y + i, z + 3, style.wall());
                }
            }
            put(x + side, y + 12, z + 4, Blocks.END_ROD);
        }
        put(x, y, z + 3, Blocks.DARK_OAK_PLANKS);
        put(x, y + 1, z + 3, Blocks.DARK_OAK_PLANKS);
    }

    // --- Ayudas ---

    /** Allana un solar. @return la altura a la que se construye */
    private int clear(int x, int z, int halfWidth, int halfDepth) {
        int y = board.shape().column(x, z).topY() + 1;
        for (int dx = -halfWidth; dx <= halfWidth; dx++) {
            for (int dz = -halfDepth; dz <= halfDepth; dz++) {
                CityPainter.level(board, canvas, x + dx, y, z + dz, style);
            }
        }
        return y;
    }

    private void lamp(int x, int z) {
        stack(x, z, style.fence(), style.fence(), Blocks.LANTERN);
    }

    private void stack(int x, int z, Block... blocks) {
        int y = board.shape().column(x, z).surfaceY() + 1;
        for (Block block : blocks) {
            put(x, y++, z, block);
        }
    }

    private void put(int x, int y, int z, Block block) {
        canvas.set(x, y, z, block.defaultBlockState());
    }
}
