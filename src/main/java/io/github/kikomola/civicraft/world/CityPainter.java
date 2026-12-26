package io.github.kikomola.civicraft.world;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Function;

import javax.annotation.Nullable;

import io.github.kikomola.civicraft.core.Board;
import io.github.kikomola.civicraft.core.City;
import io.github.kikomola.civicraft.core.CityState;
import io.github.kikomola.civicraft.core.GameState;
import io.github.kikomola.civicraft.core.HexGrid;
import io.github.kikomola.civicraft.core.Project;
import io.github.kikomola.civicraft.core.Resource;
import io.github.kikomola.civicraft.core.TerrainShape;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EndPortalFrameBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/**
 * Construye las ciudades con casas de aldea del bioma de su faccion: una plaza, cuatro casas a su
 * alrededor y, al crecer, barrios en las casillas vecinas. Solo depende del mapa y de la ciudad.
 */
final class CityPainter {
    /** Cuanto puede alejarse un bloque de una ciudad, zonas incluidas, del centro de su casilla. */
    static final int RADIUS = (GameState.CITY_REACH + 1) * HexGrid.TILE_WIDTH;
    private static final int TOWN_RADIUS = 32;
    private static final int ZONE_RADIUS = 14;
    /** Bloques entre el centro de una casilla y la fachada de sus casas: deja sitio a las unidades. */
    private static final int PLAZA = 3;
    private static final int CLEARANCE = 12;
    private static final Direction[] TOWN = {Direction.NORTH, Direction.EAST, Direction.WEST, Direction.SOUTH};

    private final Board board;
    private final Function<ResourceLocation, StructureTemplate> templates;
    private final Map<String, Blueprint> blueprints = new HashMap<>();

    CityPainter(Board board, Function<ResourceLocation, StructureTemplate> templates) {
        this.board = board;
        this.templates = templates;
    }

    /** Edificio colocado. {@code x} y {@code z} son su esquina noroeste y {@code y} la altura del suelo pisable. */
    record Building(Blueprint blueprint, int x, int y, int z) {
        boolean covers(int bx, int bz, int margin) {
            return bx >= x - margin && bx < x + blueprint.width() + margin
                    && bz >= z - margin && bz < z + blueprint.depth() + margin;
        }
    }

    /**
     * Copia de una ciudad en una vuelta concreta del tablero.
     *
     * @param campX   centro del campamento, si lo hay
     * @param portalX centro de la zona del portal, si la hay
     */
    record Site(City city, int centerX, int centerZ, int campX, int campZ, int portalX, int portalZ,
            List<Building> buildings) {
        boolean clears(int tile) {
            return tile == city.tile() || city.industry().isZone(tile);
        }

        boolean covers(int x, int z, int margin) {
            return buildings.stream().anyMatch(b -> b.covers(x, z, margin));
        }
    }

    /** Si algun bloque de la ciudad puede caer en ese chunk o en una de sus copias. */
    static boolean touches(HexGrid grid, City city, ChunkPos pos) {
        return near(grid, city.tile(), pos, TOWN_RADIUS)
                || city.territory().stream().anyMatch(t -> city.industry().isZone(t) && near(grid, t, pos, ZONE_RADIUS))
                || city.improvements().stream().anyMatch(i -> near(grid, i.tile(), pos, ZONE_RADIUS));
    }

    static boolean near(HexGrid grid, int tile, ChunkPos pos, int radius) {
        double midX = pos.getMinBlockX() + 8;
        double x = grid.nearestCopyX(HexGrid.centerX(grid.col(tile), grid.row(tile)), midX);
        return Math.abs(x - midX) <= radius + 8
                && Math.abs(HexGrid.centerZ(grid.row(tile)) - pos.getMinBlockZ() - 8) <= radius + 8;
    }

    /** La ciudad vista desde un punto del mundo: se elige la copia mas cercana a {@code nearX}. */
    Site site(City city, double nearX) {
        HexGrid grid = board.grid();
        int col = grid.col(city.tile());
        int row = grid.row(city.tile());
        int cx = (int) grid.nearestCopyX(HexGrid.centerX(col, row), nearX);
        int cz = (int) HexGrid.centerZ(row);
        Style style = style(city);
        Random random = new Random(board.map().seed() ^ city.tile() * 7919L);
        List<String> town = shuffled(style.town(), random);
        List<String> suburbs = shuffled(style.suburbs(), random);

        List<Building> buildings = new ArrayList<>();
        int camp = city.industry().siteOf(Project.CAMP);
        int portal = city.industry().siteOf(Project.END_PORTAL);
        int houses = city.population() + 1;
        boolean greenhouse = city.industry().has(Project.GREENHOUSE);
        for (int i = 0; i < townHouses(city); i++) {
            if (greenhouse && TOWN[i] == Direction.WEST) { // junto al molino
                buildings.add(place(UpgradePainter.greenhouse(style, Scenery.dress(board.setup().world())), cx, cz, TOWN[i]));
                continue;
            }
            // El templo ocupa el mejor sitio: al norte de la plaza, donde se le ve la fachada.
            boolean temple = TOWN[i] == Direction.NORTH && city.industry().has(Project.TEMPLE);
            buildings.add(place(style, temple ? style.temple() : town.get(i % town.size()), cx, cz, TOWN[i]));
        }
        // Barrios: una casa por casilla vecina propia sin otro uso, al norte de su centro para que no tape a las unidades.
        for (int d = 0; d < HexGrid.DIRECTIONS && buildings.size() < houses; d++) {
            int nb = grid.neighbor(city.tile(), d);
            if (nb >= 0 && !city.industry().isZone(nb) && city.territory().contains(nb) && board.map().tile(nb).isPassable()
                    && board.map().tile(nb).resource() == Resource.NONE && city.improvementAt(nb) == null) {
                int nc = grid.col(nb);
                int nr = grid.row(nb);
                buildings.add(place(style, suburbs.get(d % suburbs.size()), (int) grid.nearestCopyX(HexGrid.centerX(nc, nr), cx),
                        (int) HexGrid.centerZ(nr), Direction.NORTH));
            }
        }
        int campX = zoneX(camp, cx);
        int campZ = zoneZ(camp);
        if (city.industry().has(Project.BARRACKS)) {
            buildings.add(place(style, style.barracks(), campX, campZ, Direction.NORTH));
        }
        return new Site(city, cx, cz, campX, campZ, zoneX(portal, cx), zoneZ(portal), buildings);
    }

    /** Cuantas de las casas del centro tiene ya, contando con el invernadero. */
    private static int townHouses(City city) {
        return Math.clamp(city.population() + 1, city.industry().has(Project.GREENHOUSE) ? 3 : 0, TOWN.length);
    }

    /** El de quien fundo la ciudad, la gobierne quien la gobierne. */
    private Style style(City city) {
        return Style.of(CityState.is(city.founder()) ? CityState.kin(board.map(), city.tile()) : board.setup().faction(city.founder()));
    }

    /** Centro de la casilla de una zona, en la copia mas cercana a {@code nearX}. */
    private int zoneX(int tile, int nearX) {
        return tile < 0 ? 0
                : (int) board.grid().nearestCopyX(HexGrid.centerX(board.grid().col(tile), board.grid().row(tile)), nearX);
    }

    private int zoneZ(int tile) {
        return tile < 0 ? 0 : (int) HexGrid.centerZ(board.grid().row(tile));
    }

    private static List<String> shuffled(List<String> ids, Random random) {
        List<String> copy = new ArrayList<>(ids);
        Collections.shuffle(copy, random);
        return copy;
    }

    /** Coloca una casa al lado {@code side} de un centro, con la puerta hacia el. */
    private Building place(Style style, String id, int cx, int cz, Direction side) {
        return place(blueprints.computeIfAbsent(style.hashCode() + id,
                key -> Blueprint.read(templates.apply(ResourceLocation.withDefaultNamespace(id)), style::paint)), cx, cz, side);
    }

    private Building place(Blueprint plan, int cx, int cz, Direction side) {
        Blueprint blueprint = plan.facing(side.getOpposite());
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
        Style style = style(site.city);
        WallPainter wall = site.city.walls() == 0 ? null
                : new WallPainter(board, canvas, site, style, townHouses(site.city));
        pave(canvas, site, style, wall);
        if (site.city.industry().siteOf(Project.CAMP) >= 0) {
            camp(canvas, site, style);
        }
        if (site.city.industry().siteOf(Project.END_PORTAL) >= 0) {
            portal(canvas, site, style);
        }
        for (Project zone : new Project[] {Project.HARBOR, Project.SHIPYARD}) {
            int tile = site.city.industry().siteOf(zone);
            if (tile >= 0) {
                new HarborPainter(board, canvas, site.city, style).paint(zone, zoneX(tile, site.centerX), zoneZ(tile));
            }
        }
        int roost = site.city.industry().siteOf(Project.ROOST);
        if (roost >= 0) {
            new RoostPainter(board, canvas, site.city, style).paint(zoneX(roost, site.centerX), zoneZ(roost));
        }
        for (Project district : DistrictPainter.ALL) {
            int tile = site.city.industry().siteOf(district);
            if (tile >= 0) {
                new DistrictPainter(board, canvas, site.city, style).paint(district, zoneX(tile, site.centerX), zoneZ(tile));
            }
        }
        for (Project wonder : Project.values()) {
            int tile = wonder.isWonder() ? site.city.industry().siteOf(wonder) : -1;
            if (tile >= 0) {
                new WonderPainter(board, canvas, site.city, style).paint(wonder, zoneX(tile, site.centerX), zoneZ(tile));
            }
        }
        if (wall != null) {
            wall.paint(BoardWorld.wool(site.city.owner()));
        }
        for (Building building : site.buildings) {
            for (int x = building.x; x < building.x + building.blueprint.width(); x++) {
                for (int z = building.z; z < building.z + building.blueprint.depth(); z++) {
                    level(board, canvas, x, building.y, z, style);
                }
            }
        }
        int plazaY = board.shape().column(site.centerX, site.centerZ).topY() + 1;
        for (int dx = -PLAZA; dx < PLAZA; dx++) {
            for (int dz = -PLAZA; dz < PLAZA; dz++) {
                double radius = Math.hypot(dx + 0.5, dz + 0.5);
                if (radius < 3.3) {
                    level(board, canvas, site.centerX + dx, plazaY, site.centerZ + dz, style);
                    if (radius < 1.6) {
                        canvas.set(site.centerX + dx, plazaY - 1, site.centerZ + dz,
                                style.plaza().defaultBlockState());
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
        BlockState fence = style.fence().defaultBlockState();
        int aside = site.city.industry().has(Project.TEMPLE) ? 3 : 0; // el templo es mas ancho que las casas
        flag(canvas, site.centerX + 4 + aside, site.centerZ - 5, fence, BoardWorld.wool(site.city.owner()).defaultBlockState());
        if (site.city.industry().has(Project.MARKET)) {
            stall(canvas, site.centerX - 7, site.centerZ + 4, fence, BoardWorld.wool(site.city.owner()));
        } else {
            lamp(canvas, site.centerX - 5, site.centerZ + 4, fence);
        }
        if (site.city.industry().has(Project.LIBRARY)) {
            // Junto a la bandera: es el rincon que menos tapan las casas.
            stack(canvas, site.centerX + 5 + aside, site.centerZ - 6, Blocks.BOOKSHELF, Blocks.BOOKSHELF, Blocks.LANTERN);
            stack(canvas, site.centerX + 6 + aside, site.centerZ - 6, Blocks.BOOKSHELF, Blocks.CHISELED_BOOKSHELF);
            stack(canvas, site.centerX + 6 + aside, site.centerZ - 5, Blocks.LECTERN);
        }
        if (site.city.industry().has(Project.JUKEBOX)) {
            stack(canvas, site.centerX - 4, site.centerZ - 4, Blocks.NOTE_BLOCK, Blocks.JUKEBOX);
            stack(canvas, site.centerX - 3, site.centerZ - 4, Blocks.NOTE_BLOCK);
        }
        if (site.city.industry().has(Project.WORKSHOP)) {
            stack(canvas, site.centerX + 4, site.centerZ + 4, Blocks.SMITHING_TABLE, Blocks.ANVIL);
            stack(canvas, site.centerX + 5, site.centerZ + 4, Blocks.BLAST_FURNACE, Blocks.STONE_BRICK_WALL);
            stack(canvas, site.centerX + 4, site.centerZ + 5, Blocks.BARREL);
        } else {
            lamp(canvas, site.centerX + 4, site.centerZ + 4, fence);
        }
        if (site.city.industry().has(Project.MILL)) {
            new UpgradePainter(board, canvas, style, BoardWorld.wool(site.city.owner())).mill(site.centerX - 7 - aside, site.centerZ - 7);
        } else if (site.city.industry().has(Project.GRANARY)) {
            stack(canvas, site.centerX - 5 - aside, site.centerZ - 5, Blocks.HAY_BLOCK, Blocks.HAY_BLOCK, Blocks.HAY_BLOCK);
            stack(canvas, site.centerX - 6 - aside, site.centerZ - 5, Blocks.HAY_BLOCK);
            stack(canvas, site.centerX - 5 - aside, site.centerZ - 6, Blocks.HAY_BLOCK, Blocks.HAY_BLOCK);
        }
    }

    /** Puesto de mercado: un toldo de rayas sobre cuatro postes, con el genero delante. */
    private void stall(Canvas canvas, int x, int z, BlockState post, Block cloth) {
        int y = board.shape().column(x + 1, z + 1).topY() + 1;
        for (int dx = 0; dx < 4; dx++) {
            for (int dz = 0; dz < 3; dz++) {
                boolean corner = (dx == 0 || dx == 3) && dz != 1;
                for (int i = 0; i < 2; i++) {
                    canvas.set(x + dx, y + i, z + dz, corner ? post : Blocks.AIR.defaultBlockState());
                }
                canvas.set(x + dx, y + 2, z + dz, (dx % 2 == 0 ? cloth : Blocks.WHITE_WOOL).defaultBlockState());
            }
        }
        canvas.set(x + 1, y, z + 2, Blocks.BARREL.defaultBlockState());
        canvas.set(x + 2, y, z + 2, Blocks.EMERALD_BLOCK.defaultBlockState());
        canvas.set(x + 1, y, z, Blocks.CHEST.defaultBlockState());
    }

    /** Calles: toda la casilla de la ciudad, un reborde alrededor de las casas de los barrios y todo lo amurallado. */
    private void pave(Canvas canvas, Site site, Style style, @Nullable WallPainter wall) {
        int home = site.city.tile();
        for (int x = canvas.pos.getMinBlockX(); x <= canvas.pos.getMaxBlockX(); x++) {
            for (int z = canvas.pos.getMinBlockZ(); z <= canvas.pos.getMaxBlockZ(); z++) {
                TerrainShape.Column column = board.shape().column(x, z);
                boolean land = !column.tile().terrain().water && board.grid().validRow(column.row());
                boolean town = land && column.edge() > 0.7 && board.grid().index(column.col(), column.row()) == home;
                if (town || land && column.tile().isPassable() && (site.covers(x, z, 1) || wall != null && wall.encloses(x, z))) {
                    canvas.write(x, column.topY(), z, street(style, x, z));
                    BlockState plant = canvas.read(x, column.topY() + 1, z);
                    if (plant.canBeReplaced() || plant.is(Blocks.CACTUS) || plant.is(BlockTags.FLOWERS) || plant.is(Blocks.CRIMSON_FUNGUS)
                            || plant.is(Blocks.WARPED_FUNGUS)) {
                        canvas.write(x, column.topY() + 1, z, Blocks.AIR.defaultBlockState());
                    }
                }
            }
        }
    }

    /** Dos tonos mezclados, con el mismo dibujo en todas las vueltas del tablero. */
    private BlockState street(Style style, int x, int z) {
        boolean worn = new Random(Math.floorMod(x, board.grid().widthInBlocks()) * 31L + z * 1009L).nextInt(100) < 30;
        return (worn ? style.worn() : style.street()).defaultBlockState();
    }

    /** Campamento militar: empalizada con la puerta al sur. Mientras se construye, solo el replanteo. */
    private void camp(Canvas canvas, Site site, Style style) {
        int cx = site.campX;
        int cz = site.campZ;
        int tile = site.city.industry().siteOf(Project.CAMP);
        boolean finished = site.city.industry().has(Project.CAMP);
        for (int x = canvas.pos.getMinBlockX(); x <= canvas.pos.getMaxBlockX(); x++) {
            for (int z = canvas.pos.getMinBlockZ(); z <= canvas.pos.getMaxBlockZ(); z++) {
                TerrainShape.Column column = board.shape().column(x, z);
                if (!board.grid().validRow(column.row()) || board.grid().index(column.col(), column.row()) != tile
                        || column.edge() < 1) {
                    continue;
                }
                int y = column.topY() + 1;
                boolean gate = z > cz && Math.abs(x - cx) <= 1;
                boolean wall = column.edge() < 2.1 && !gate;
                canvas.write(x, y, z, Blocks.AIR.defaultBlockState()); // matojos
                if (finished) {
                    canvas.write(x, y - 1, z, street(style, x, z));
                    if (wall) {
                        BlockState stake = style.stake().defaultBlockState();
                        for (int i = 0; i < 2 + Math.floorMod(x + z, 2); i++) {
                            canvas.write(x, y + i, z, stake);
                        }
                    }
                } else if (wall) {
                    canvas.write(x, y - 1, z, Blocks.COARSE_DIRT.defaultBlockState());
                    if (Math.floorMod(x + z, 3) == 0) {
                        canvas.write(x, y, z, style.marker().defaultBlockState());
                    }
                }
            }
        }
        if (!finished) {
            Block planks = style.planks();
            stack(canvas, cx - 3, cz - 3, planks, planks);
            stack(canvas, cx - 2, cz - 3, planks);
            stack(canvas, cx + 3, cz - 3, Blocks.CRAFTING_TABLE);
            return;
        }
        Block cloth = BoardWorld.wool(site.city.owner());
        for (int side : new int[] {-1, 1}) {
            for (int z = cz + 1; z <= cz + 3; z++) {
                int middle = side < 0 ? cx - 5 : cx + 4;
                stack(canvas, middle - 1, z, cloth);
                stack(canvas, middle + 1, z, cloth);
                stack(canvas, middle, z, Blocks.AIR, cloth);
            }
        }
        UpgradePainter upgrades = new UpgradePainter(board, canvas, style, cloth);
        if (site.city.industry().has(Project.ACADEMY)) {
            upgrades.academy(cx, cz);
        } else {
            stack(canvas, cx - 1, cz + 5, Blocks.CAMPFIRE);
        }
        if (site.city.industry().has(Project.ARMORY)) {
            upgrades.armory(cx + 3, cz - 4);
        } else {
            stack(canvas, cx + 4, cz - 3, Blocks.HAY_BLOCK, Blocks.TARGET);
        }
        stack(canvas, cx - 5, cz - 3, Blocks.HAY_BLOCK, Blocks.TARGET);
    }

    /**
     * Portal del End al norte de su casilla, para que las unidades quepan delante. Mientras se construye faltan
     * marcos; con los ojos puestos se abre. Mientras la expedicion esta fuera la espera su
     * campamento, y al volver queda el huevo del dragon.
     */
    private void portal(Canvas canvas, Site site, Style style) {
        int cx = site.portalX;
        int cz = site.portalZ;
        int pz = cz - BoardBuilder.PORTAL_SETBACK;
        int tile = site.city.industry().siteOf(Project.END_PORTAL);
        boolean finished = site.city.industry().has(Project.END_PORTAL);
        boolean open = site.city.industry().has(Project.ENDER_EYES);
        for (int x = canvas.pos.getMinBlockX(); x <= canvas.pos.getMaxBlockX(); x++) {
            for (int z = canvas.pos.getMinBlockZ(); z <= canvas.pos.getMaxBlockZ(); z++) {
                TerrainShape.Column column = board.shape().column(x, z);
                if (board.grid().validRow(column.row()) && board.grid().index(column.col(), column.row()) == tile
                        && column.edge() >= 1) {
                    boolean rim = column.edge() < 2.1;
                    canvas.write(x, column.topY() + 1, z, Blocks.AIR.defaultBlockState()); // matojos
                    if (finished || rim) {
                        canvas.write(x, column.topY(), z, finished ? masonry(x, z, rim) : Blocks.COARSE_DIRT.defaultBlockState());
                    }
                }
            }
        }
        int y = board.shape().column(cx, pz).topY() + 1;
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                int side = Math.max(Math.abs(dx), Math.abs(dz));
                boolean corner = Math.abs(dx) == Math.abs(dz);
                level(board, canvas, cx + dx, y, pz + dz, style);
                canvas.set(cx + dx, y - 1, pz + dz, side < 2 ? Blocks.OBSIDIAN.defaultBlockState() : masonry(cx + dx, pz + dz, false));
                if (side < 2 && open) {
                    canvas.set(cx + dx, y, pz + dz, Blocks.END_PORTAL.defaultBlockState());
                } else if (side == 2 && !corner && (finished || dz < 0)) {
                    Direction inward = dx == -2 ? Direction.EAST : dx == 2 ? Direction.WEST : dz < 0 ? Direction.SOUTH : Direction.NORTH;
                    canvas.set(cx + dx, y, pz + dz, Blocks.END_PORTAL_FRAME.defaultBlockState()
                            .setValue(EndPortalFrameBlock.FACING, inward).setValue(EndPortalFrameBlock.HAS_EYE, open));
                } else if (side == 3 && corner && finished) {
                    for (int i = 0; i < 4; i++) {
                        canvas.set(cx + dx, y + i, pz + dz, Blocks.OBSIDIAN.defaultBlockState());
                    }
                    if (open) {
                        canvas.set(cx + dx, y + 4, pz + dz, Blocks.END_ROD.defaultBlockState());
                    }
                }
            }
        }
        if (!finished) {
            stack(canvas, cx - 5, cz + 1, Blocks.STONE_BRICKS, Blocks.STONE_BRICKS);
            stack(canvas, cx - 4, cz + 1, Blocks.STONE_BRICKS);
            stack(canvas, cx + 4, cz + 1, Blocks.OBSIDIAN);
        }
        if (site.city.industry().isTravelling()) {
            stack(canvas, cx + 5, cz + 1, Blocks.CAMPFIRE);
            stack(canvas, cx + 4, cz + 2, Blocks.BARREL, Blocks.BARREL);
            stack(canvas, cx - 5, cz + 1, Blocks.BARREL, Blocks.LANTERN);
        }
        if (site.city.industry().hasArrived()) {
            stack(canvas, cx + 5, cz + 1, Blocks.BEDROCK, Blocks.BEDROCK, Blocks.DRAGON_EGG);
            stack(canvas, cx - 5, cz + 1, Blocks.END_STONE, Blocks.CHORUS_FLOWER);
        }
    }

    /** Ladrillo de fortaleza, gastado siempre igual. */
    private BlockState masonry(int x, int z, boolean rim) {
        int wear = new Random(Math.floorMod(x, board.grid().widthInBlocks()) * 37L + z * 1013L).nextInt(100);
        return (rim ? Blocks.DEEPSLATE_BRICKS : wear < 20 ? Blocks.CRACKED_STONE_BRICKS : wear < 40 ? Blocks.MOSSY_STONE_BRICKS
                : Blocks.STONE_BRICKS).defaultBlockState();
    }

    /** Pila de bloques sobre el terreno. */
    private void stack(Canvas canvas, int x, int z, Block... blocks) {
        int y = board.shape().column(x, z).surfaceY() + 1;
        for (Block block : blocks) {
            canvas.set(x, y++, z, block.defaultBlockState());
        }
    }

    /** El suelo de las plantillas se sustituye por el del tablero. */
    private static boolean isSoil(BlockState state) {
        return state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT) || state.is(Blocks.SAND);
    }

    /** Deja una columna libre a partir de {@code y} y maciza por debajo, conservando el tipo de suelo. */
    static void level(Board board, Canvas canvas, int x, int y, int z, Style style) {
        if (!canvas.contains(x, z)) {
            return;
        }
        TerrainShape.Column column = board.shape().column(x, z);
        BlockState soil = column.tile().terrain().water
                ? style.foundation().defaultBlockState()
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
