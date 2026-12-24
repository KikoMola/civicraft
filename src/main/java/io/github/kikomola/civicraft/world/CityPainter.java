package io.github.kikomola.civicraft.world;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import io.github.kikomola.civicraft.core.Board;
import io.github.kikomola.civicraft.core.City;
import io.github.kikomola.civicraft.core.Faction;
import io.github.kikomola.civicraft.core.HexGrid;
import io.github.kikomola.civicraft.core.TerrainShape;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

/**
 * Construye las ciudades con casas de aldea del bioma de su faccion: una plaza, cuatro casas a su
 * alrededor y, al crecer, barrios en las casillas vecinas. Solo depende del mapa y de la ciudad.
 */
final class CityPainter {
    /** Cuanto puede alejarse un bloque de una ciudad del centro de su casilla. */
    static final int RADIUS = 32;
    /** Bloques entre el centro de una casilla y la fachada de sus casas: deja sitio a las unidades. */
    private static final int PLAZA = 3;
    private static final int CLEARANCE = 12;
    private static final Direction[] TOWN = {Direction.NORTH, Direction.EAST, Direction.WEST, Direction.SOUTH};

    private static final List<String> DESERT_TOWN = houses("desert", 1, 3, 4, 5, 8);
    private static final List<String> SNOWY_TOWN = houses("snowy", 2, 3, 6, 7);
    private static final List<String> SNOWY_SUBURBS = houses("snowy", 1, 3, 5, 6, 7, 8);
    /** En el orden de los colores de jugador. */
    private static final Block[] FLAGS = {Blocks.RED_WOOL, Blocks.BLUE_WOOL, Blocks.LIME_WOOL, Blocks.YELLOW_WOOL,
            Blocks.PURPLE_WOOL, Blocks.ORANGE_WOOL, Blocks.CYAN_WOOL, Blocks.PINK_WOOL};

    private final Board board;
    private final StructureTemplateManager templates;
    private final Map<String, Blueprint> blueprints = new HashMap<>();

    CityPainter(Board board, StructureTemplateManager templates) {
        this.board = board;
        this.templates = templates;
    }

    private static List<String> houses(String biome, int... numbers) {
        List<String> ids = new ArrayList<>();
        for (int number : numbers) {
            ids.add("village/" + biome + "/houses/" + biome + "_small_house_" + number);
        }
        return ids;
    }

    /** Edificio colocado. {@code x} y {@code z} son su esquina noroeste y {@code y} la altura del suelo pisable. */
    record Building(Blueprint blueprint, int x, int y, int z) {
        boolean covers(int bx, int bz, int margin) {
            return bx >= x - margin && bx < x + blueprint.width() + margin
                    && bz >= z - margin && bz < z + blueprint.depth() + margin;
        }
    }

    /** Copia de una ciudad en una vuelta concreta del tablero. */
    record Site(City city, int centerX, int centerZ, List<Building> buildings) {
        boolean covers(int x, int z, int margin) {
            return buildings.stream().anyMatch(b -> b.covers(x, z, margin));
        }
    }

    /** La ciudad vista desde un punto del mundo: se elige la copia mas cercana a {@code nearX}. */
    Site site(City city, double nearX) {
        HexGrid grid = board.grid();
        int col = grid.col(city.tile());
        int row = grid.row(city.tile());
        int cx = (int) grid.nearestCopyX(HexGrid.centerX(col, row), nearX);
        int cz = (int) HexGrid.centerZ(row);
        Faction faction = board.setup().players().get(city.owner());
        Random random = new Random(board.map().seed() ^ city.tile() * 7919L);
        List<String> town = shuffled(faction == Faction.SIROCCO ? DESERT_TOWN : SNOWY_TOWN, random);
        List<String> suburbs = shuffled(faction == Faction.SIROCCO ? DESERT_TOWN : SNOWY_SUBURBS, random);

        List<Building> buildings = new ArrayList<>();
        int houses = city.population() + 1;
        for (int i = 0; i < Math.min(houses, TOWN.length); i++) {
            buildings.add(place(town.get(i), cx, cz, TOWN[i]));
        }
        // Barrios: una casa por casilla vecina propia, al norte de su centro para que no tape a las unidades.
        for (int d = 0; d < HexGrid.DIRECTIONS && buildings.size() < houses; d++) {
            int nb = grid.neighbor(city.tile(), d);
            if (nb >= 0 && city.territory().contains(nb) && board.map().tile(nb).isPassable()) {
                int nc = grid.col(nb);
                int nr = grid.row(nb);
                buildings.add(place(suburbs.get(d % suburbs.size()), (int) grid.nearestCopyX(HexGrid.centerX(nc, nr), cx),
                        (int) HexGrid.centerZ(nr), Direction.NORTH));
            }
        }
        return new Site(city, cx, cz, buildings);
    }

    private static List<String> shuffled(List<String> ids, Random random) {
        List<String> copy = new ArrayList<>(ids);
        Collections.shuffle(copy, random);
        return copy;
    }

    /** Coloca una casa al lado {@code side} de un centro, con la puerta hacia el. */
    private Building place(String id, int cx, int cz, Direction side) {
        Blueprint blueprint = blueprints.computeIfAbsent(id,
                key -> Blueprint.read(templates.getOrCreate(ResourceLocation.withDefaultNamespace(key))))
                .facing(side.getOpposite());
        int w = blueprint.width();
        int d = blueprint.depth();
        int x = switch (side) {
            case WEST -> cx - PLAZA - w;
            case EAST -> cx + PLAZA;
            default -> cx - w / 2;
        };
        int z = switch (side) {
            case NORTH -> cz - PLAZA - d;
            case SOUTH -> cz + PLAZA;
            default -> cz - d / 2;
        };
        // La altura mediana reparte entre desmonte y terraplen cuando el terreno no es llano.
        int[] heights = new int[w * d];
        for (int i = 0; i < heights.length; i++) {
            heights[i] = board.shape().column(x + i % w, z + i / w).surfaceY();
        }
        java.util.Arrays.sort(heights);
        return new Building(blueprint, x, heights[heights.length / 2] + 1, z);
    }

    // --- Pintado ---

    void paint(Canvas canvas, Site site) {
        boolean desert = board.setup().players().get(site.city.owner()) == Faction.SIROCCO;
        pave(canvas, site, desert);
        for (Building building : site.buildings) {
            for (int x = building.x; x < building.x + building.blueprint.width(); x++) {
                for (int z = building.z; z < building.z + building.blueprint.depth(); z++) {
                    level(canvas, x, building.y, z, desert);
                }
            }
        }
        int plazaY = board.shape().column(site.centerX, site.centerZ).topY() + 1;
        for (int dx = -PLAZA; dx < PLAZA; dx++) {
            for (int dz = -PLAZA; dz < PLAZA; dz++) {
                double radius = Math.hypot(dx + 0.5, dz + 0.5);
                if (radius < 3.3) {
                    level(canvas, site.centerX + dx, plazaY, site.centerZ + dz, desert);
                    if (radius < 1.6) {
                        canvas.set(site.centerX + dx, plazaY - 1, site.centerZ + dz,
                                (desert ? Blocks.ORANGE_TERRACOTTA : Blocks.STRIPPED_SPRUCE_WOOD).defaultBlockState());
                    }
                }
            }
        }
        // Los edificios al final: los aleros de unos pueden asomar sobre el solar de otros.
        for (Building building : site.buildings) {
            for (Blueprint.Piece piece : building.blueprint.pieces()) {
                boolean soil = piece.pos().getY() < 0 && isSoil(piece.state());
                if (!soil) {
                    canvas.set(building.x + piece.pos().getX(), building.y + piece.pos().getY(),
                            building.z + piece.pos().getZ(), piece.state());
                }
            }
        }
        BlockState fence = (desert ? Blocks.JUNGLE_FENCE : Blocks.SPRUCE_FENCE).defaultBlockState();
        flag(canvas, site.centerX + 4, site.centerZ - 5, fence, FLAGS[site.city.owner() % FLAGS.length].defaultBlockState());
        lamp(canvas, site.centerX - 5, site.centerZ + 4, fence);
        lamp(canvas, site.centerX + 4, site.centerZ + 4, fence);
    }

    /** Calles: toda la casilla de la ciudad y un reborde alrededor de las casas de los barrios. */
    private void pave(Canvas canvas, Site site, boolean desert) {
        int home = site.city.tile();
        for (int x = canvas.pos.getMinBlockX(); x <= canvas.pos.getMaxBlockX(); x++) {
            for (int z = canvas.pos.getMinBlockZ(); z <= canvas.pos.getMaxBlockZ(); z++) {
                TerrainShape.Column column = board.shape().column(x, z);
                boolean land = !column.tile().terrain().water && board.grid().validRow(column.row());
                boolean town = land && column.edge() > 0.7 && board.grid().index(column.col(), column.row()) == home;
                if (town || land && column.tile().isPassable() && site.covers(x, z, 1)) {
                    canvas.write(x, column.topY(), z, street(desert, x, z));
                    BlockState plant = canvas.read(x, column.topY() + 1, z);
                    if (plant.canBeReplaced() || plant.is(Blocks.CACTUS) || plant.is(BlockTags.FLOWERS)) {
                        canvas.write(x, column.topY() + 1, z, Blocks.AIR.defaultBlockState());
                    }
                }
            }
        }
    }

    /** Dos tonos mezclados, con el mismo dibujo en todas las vueltas del tablero. */
    private BlockState street(boolean desert, int x, int z) {
        boolean worn = new Random(Math.floorMod(x, board.grid().widthInBlocks()) * 31L + z * 1009L).nextInt(100) < 30;
        if (desert) {
            return (worn ? Blocks.RED_SAND : Blocks.SMOOTH_RED_SANDSTONE).defaultBlockState();
        }
        return (worn ? Blocks.COARSE_DIRT : Blocks.DIRT_PATH).defaultBlockState();
    }

    /** El suelo de las plantillas se sustituye por el del tablero. */
    private static boolean isSoil(BlockState state) {
        return state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT) || state.is(Blocks.SAND);
    }

    /** Deja una columna libre a partir de {@code y} y maciza por debajo, conservando el tipo de suelo. */
    private void level(Canvas canvas, int x, int y, int z, boolean desert) {
        if (!canvas.contains(x, z)) {
            return;
        }
        TerrainShape.Column column = board.shape().column(x, z);
        BlockState soil = column.tile().terrain().water
                ? (desert ? Blocks.SANDSTONE : Blocks.COBBLESTONE).defaultBlockState()
                : canvas.read(x, column.topY(), z);
        for (int by = Math.min(column.topY(), y - 1); by < y; by++) {
            canvas.write(x, by, z, soil);
        }
        for (int by = y; by < Math.max(y, column.topY() + 1) + CLEARANCE; by++) {
            canvas.write(x, by, z, Blocks.AIR.defaultBlockState());
        }
    }

    private void flag(Canvas canvas, int x, int z, BlockState pole, BlockState cloth) {
        int y = post(canvas, x, z, 9, pole);
        for (int dx = 1; dx <= 3; dx++) {
            canvas.set(x + dx, y - 1, z, cloth);
            canvas.set(x + dx, y - 2, z, cloth);
        }
    }

    private void lamp(Canvas canvas, int x, int z, BlockState pole) {
        canvas.set(x, post(canvas, x, z, 2, pole), z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
    }

    /** @return la altura justo encima del poste */
    private int post(Canvas canvas, int x, int z, int height, BlockState pole) {
        int y = board.shape().column(x, z).surfaceY() + 1;
        for (int i = 0; i < height; i++) {
            canvas.set(x, y + i, z, pole);
        }
        return y + height;
    }
}
