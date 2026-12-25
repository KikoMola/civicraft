package io.github.kikomola.civicraft.world;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import io.github.kikomola.civicraft.core.Board;
import io.github.kikomola.civicraft.core.City;
import io.github.kikomola.civicraft.core.HexGrid;
import io.github.kikomola.civicraft.core.Road;
import io.github.kikomola.civicraft.core.TerrainShape;
import io.github.kikomola.civicraft.core.World;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;

/** Los caminos: una senda de centro a centro entre casillas vecinas o, si llevan vias, un balasto con sus railes. */
final class RoadPainter {
    /** Media anchura de la senda. */
    private static final double HALF = 1.6;
    /** Hasta donde puede cambiar algo al abrir un tramo: tambien se dibuja la mitad que le toca a cada vecina. */
    private static final int RADIUS = 30;
    /** Lo que se despeja por encima. */
    private static final int CLEARANCE = 3;

    private final Board board;

    RoadPainter(Board board) {
        this.board = board;
    }

    /** Medio tramo: desde el centro de una casilla con camino hasta el de una vecina. @param dx,dz hasta la vecina */
    private record Arm(int dx, int dz, boolean rails) {
    }

    /** Un tramo, en la copia del tablero que toca. */
    private record Stretch(Road road, int cx, int cz, List<Arm> arms) {
        /** Distancia de un bloque a lo que hay que pisar. */
        double distance(int x, int z) {
            double px = x + 0.5 - cx;
            double pz = z + 0.5 - cz;
            double best = Math.hypot(px, pz);
            for (Arm arm : arms) {
                double along = Math.clamp((px * arm.dx + pz * arm.dz) / (arm.dx * arm.dx + arm.dz * arm.dz), 0, 1);
                best = Math.min(best, Math.hypot(px - arm.dx * along, pz - arm.dz * along));
            }
            return best;
        }
    }

    /** Los tramos que caen cerca de un chunk. */
    record Layout(List<Stretch> stretches) {
        static final Layout NONE = new Layout(List.of());

        /** Si un arbol estorbaria. */
        boolean covers(int x, int z) {
            return stretches.stream().anyMatch(stretch -> stretch.distance(x, z) < HALF + 1);
        }
    }

    static boolean touches(HexGrid grid, int tile, ChunkPos pos) {
        return CityPainter.near(grid, tile, pos, RADIUS);
    }

    Layout layout(ChunkPos pos, List<Road> roads, List<City> cities) {
        HexGrid grid = board.grid();
        Map<Integer, Boolean> railed = new HashMap<>();
        cities.forEach(city -> railed.put(city.tile(), true));
        roads.forEach(road -> railed.putIfAbsent(road.tile(), road.rails()));
        List<Stretch> stretches = new ArrayList<>();
        for (Road road : roads) {
            if (!touches(grid, road.tile(), pos) || cities.stream().anyMatch(city -> city.tile() == road.tile())) {
                continue;
            }
            int row = grid.row(road.tile());
            int cx = (int) grid.nearestCopyX(HexGrid.centerX(grid.col(road.tile()), row), pos.getMinBlockX() + 8);
            int cz = (int) HexGrid.centerZ(row);
            List<Arm> arms = new ArrayList<>();
            for (int d = 0; d < HexGrid.DIRECTIONS; d++) {
                int nb = grid.neighbor(road.tile(), d);
                Boolean rails = nb < 0 ? null : railed.get(nb);
                if (rails != null) {
                    int there = grid.row(nb);
                    arms.add(new Arm((int) grid.nearestCopyX(HexGrid.centerX(grid.col(nb), there), cx) - cx, (int) HexGrid.centerZ(there) - cz,
                            rails && road.rails()));
                }
            }
            stretches.add(new Stretch(road, cx, cz, arms));
        }
        return new Layout(stretches);
    }

    void paint(Canvas plain, Layout layout) {
        Canvas canvas = plain.dressed(Scenery.dress(board.setup().world()));
        for (Stretch stretch : layout.stretches) {
            for (int x = Math.max(stretch.cx - 9, canvas.pos.getMinBlockX()); x <= Math.min(stretch.cx + 9, canvas.pos.getMaxBlockX()); x++) {
                for (int z = Math.max(stretch.cz - 10, canvas.pos.getMinBlockZ()); z <= Math.min(stretch.cz + 10, canvas.pos.getMaxBlockZ()); z++) {
                    TerrainShape.Column column = board.shape().column(x, z);
                    if (isIn(stretch, column) && stretch.distance(x, z) < HALF) {
                        canvas.write(x, column.topY(), z, surface(stretch.road, column).defaultBlockState());
                        for (int i = 1; i <= CLEARANCE; i++) {
                            canvas.write(x, column.topY() + i, z, Blocks.AIR.defaultBlockState());
                        }
                    }
                }
            }
            if (stretch.road.rails()) {
                lay(canvas, stretch);
            }
        }
    }

    private boolean isIn(Stretch stretch, TerrainShape.Column column) {
        return board.grid().validRow(column.row()) && board.grid().index(column.col(), column.row()) == stretch.road.tile();
    }

    private Block surface(Road road, TerrainShape.Column column) {
        if (road.rails()) {
            return Blocks.GRAVEL;
        }
        if (board.setup().world() != World.OVERWORLD) {
            return Blocks.DIRT_PATH; // cada mundo lo cambia por lo suyo
        }
        return switch (column.tile().terrain()) {
            case DESERT -> Blocks.PACKED_MUD;
            case SNOW, TUNDRA -> Blocks.COARSE_DIRT;
            default -> Blocks.DIRT_PATH;
        };
    }

    /** Los railes van en escalera: solo doblan en angulo recto. */
    private void lay(Canvas canvas, Stretch stretch) {
        List<Direction> starts = new ArrayList<>();
        for (Arm arm : stretch.arms) {
            if (!arm.rails) {
                continue;
            }
            List<Direction> steps = steps(arm);
            starts.add(steps.getFirst());
            int x = stretch.cx;
            int z = stretch.cz;
            for (int i = 0; i + 1 < steps.size(); i++) {
                x += steps.get(i).getStepX();
                z += steps.get(i).getStepZ();
                rail(canvas, stretch, x, z, steps.get(i).getOpposite(), steps.get(i + 1));
            }
        }
        // En el centro se juntan todos, pero una via solo tiene dos extremos.
        Direction one = starts.isEmpty() ? Direction.EAST : starts.getFirst();
        rail(canvas, stretch, stretch.cx, stretch.cz, one, starts.stream().filter(other -> other != one).findFirst().orElse(one.getOpposite()));
    }

    /** Los pasos hasta la vecina, los mismos en los dos sentidos. */
    private static List<Direction> steps(Arm arm) {
        boolean back = arm.dz < 0 || arm.dz == 0 && arm.dx < 0;
        int dx = back ? -arm.dx : arm.dx;
        int dz = back ? -arm.dz : arm.dz;
        List<Direction> steps = new ArrayList<>();
        int total = Math.abs(dx) + dz;
        for (int i = 0, across = 0; i < total; i++) {
            // Los de lado, repartidos por igual y nunca en los extremos.
            boolean side = dz == 0 || across < Math.abs(dx) && (across + 0.5) * total / Math.abs(dx) < i + 0.5;
            if (side) {
                across++;
            }
            steps.add(!side ? Direction.SOUTH : dx > 0 ? Direction.EAST : Direction.WEST);
        }
        return back ? steps.reversed().stream().map(Direction::getOpposite).toList() : steps;
    }

    private void rail(Canvas canvas, Stretch stretch, int x, int z, Direction a, Direction b) {
        TerrainShape.Column column = board.shape().column(x, z);
        if (!isIn(stretch, column)) {
            return;
        }
        canvas.set(x, column.topY(), z, Blocks.GRAVEL.defaultBlockState());
        canvas.set(x, column.topY() + 1, z, rail(shape(column.topY(), x, z, a, b)));
    }

    private static BlockState rail(RailShape shape) {
        return Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, shape);
    }

    private RailShape shape(int y, int x, int z, Direction a, Direction b) {
        if (a == b.getOpposite()) {
            for (Direction up : new Direction[] {a, b}) {
                if (board.shape().column(x + up.getStepX(), z + up.getStepZ()).topY() == y + 1) {
                    return switch (up) {
                        case NORTH -> RailShape.ASCENDING_NORTH;
                        case SOUTH -> RailShape.ASCENDING_SOUTH;
                        case EAST -> RailShape.ASCENDING_EAST;
                        default -> RailShape.ASCENDING_WEST;
                    };
                }
            }
            return a.getAxis() == Direction.Axis.Z ? RailShape.NORTH_SOUTH : RailShape.EAST_WEST;
        }
        boolean south = a == Direction.SOUTH || b == Direction.SOUTH;
        boolean east = a == Direction.EAST || b == Direction.EAST;
        return south ? east ? RailShape.SOUTH_EAST : RailShape.SOUTH_WEST : east ? RailShape.NORTH_EAST : RailShape.NORTH_WEST;
    }
}
