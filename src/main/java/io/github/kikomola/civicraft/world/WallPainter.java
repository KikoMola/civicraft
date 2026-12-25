package io.github.kikomola.civicraft.world;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import io.github.kikomola.civicraft.core.Board;
import io.github.kikomola.civicraft.core.City;
import io.github.kikomola.civicraft.core.HexGrid;
import io.github.kikomola.civicraft.core.Project;
import io.github.kikomola.civicraft.core.TerrainShape;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Muralla que rodea la plaza y las casas del centro de una ciudad, con torres, dos puertas y los destrozos que lleve. */
final class WallPainter {
    /** Hasta donde puede llegar desde el centro: la casa mas larga y el grosor. */
    private static final int REACH = 22;
    private static final double PLAZA_RADIUS = 8;
    /** Espacio entre las fachadas y la muralla. */
    private static final double GAP = 2;
    private static final double THICKNESS = 1.5;
    /** Alto de los lienzos y de las torres segun el nivel. */
    private static final int[] HEIGHT = {4, 5, 6};
    private static final int[] TOWER_HEIGHT = {6, 8, 10};
    private static final int GATE_HEIGHT = 3;
    private static final int TOWERS = 8;

    private final Board board;
    private final Canvas canvas;
    private final CityPainter.Site site;
    private final Style style;
    /** Casas que quedan dentro. Los barrios se apoyan en la muralla por fuera. */
    private final List<CityPainter.Building> inner;

    private final int level;

    WallPainter(Board board, Canvas canvas, CityPainter.Site site, Style style, int innerHouses) {
        this.board = board;
        this.canvas = canvas;
        this.site = site;
        this.style = style;
        this.level = Math.max(1, site.city().industry().level(Project.WALLS));
        this.inner = site.buildings().subList(0, Math.min(innerHouses, site.buildings().size()));
    }

    /** Distancia al casco de la ciudad: cero o menos, dentro. */
    private double distance(int x, int z) {
        double best = Math.hypot(x + 0.5 - site.centerX(), z + 0.5 - site.centerZ()) - PLAZA_RADIUS;
        for (CityPainter.Building house : inner) {
            int dx = Math.max(0, Math.max(house.x() - x, x - (house.x() + house.blueprint().width() - 1)));
            int dz = Math.max(0, Math.max(house.z() - z, z - (house.z() + house.blueprint().depth() - 1)));
            best = Math.min(best, Math.hypot(dx, dz));
        }
        return best;
    }

    /** Si la columna esta dentro de la muralla o bajo ella. */
    boolean encloses(int x, int z) {
        return distance(x, z) < GAP + THICKNESS;
    }

    void paint(Block flag) {
        // Una torre en lo mas saliente de cada octavo de vuelta: caen en las esquinas de las casas.
        Map<Integer, int[]> towers = new HashMap<>();
        for (int x = site.centerX() - REACH; x <= site.centerX() + REACH; x++) {
            for (int z = site.centerZ() - REACH; z <= site.centerZ() + REACH; z++) {
                double distance = distance(x, z);
                if (distance < GAP || distance >= GAP + THICKNESS) {
                    continue;
                }
                if (canvas.contains(x, z)) {
                    column(x, z, isGate(x, z) ? GATE_HEIGHT : 0, HEIGHT[level - 1], Math.floorMod(x + z, 2) == 0);
                }
                double dx = x + 0.5 - site.centerX();
                double dz = z + 0.5 - site.centerZ();
                int sector = (int) ((Math.atan2(dz, dx) / (2 * Math.PI) + 1) * TOWERS) % TOWERS;
                int[] known = towers.get(sector);
                double far = Math.hypot(dx, dz);
                if (known == null || far > Math.hypot(known[0] + 0.5 - site.centerX(), known[1] + 0.5 - site.centerZ()) + 1e-6) {
                    towers.put(sector, new int[] {x, z});
                }
            }
        }
        towers(towers.values(), flag);
    }

    /** Las dos puertas miran a las diagonales del sur, las que ve la camara. */
    private boolean isGate(int x, int z) {
        return z > site.centerZ() && Math.abs(Math.abs(x + 0.5 - site.centerX()) - (z + 0.5 - site.centerZ())) <= 1.5;
    }

    private void towers(Collection<int[]> towers, Block flag) {
        for (int[] tower : towers) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    int x = tower[0] + dx;
                    int z = tower[1] + dz;
                    if (!canvas.contains(x, z)) {
                        continue;
                    }
                    boolean corner = dx != 0 && dz != 0;
                    int top = column(x, z, 0, TOWER_HEIGHT[level - 1], corner);
                    if (dx == 0 && dz == 0 && top > 0 && site.city().wallStage() == City.WALL_STAGES) {
                        canvas.set(x, top, z, flag.defaultBlockState());
                    }
                }
            }
        }
    }

    /**
     * Un pilar de muralla.
     *
     * @param opening alto del hueco que se deja abajo
     * @param merlon  si lleva almena
     * @return la altura justo encima, o 0 si aqui no hay muralla
     */
    private int column(int x, int z, int opening, int height, boolean merlon) {
        TerrainShape.Column ground = board.shape().column(x, z);
        HexGrid grid = board.grid();
        boolean camp = grid.validRow(ground.row()) && ground.edge() >= 1
                && grid.index(ground.col(), ground.row()) == site.city().industry().siteOf(Project.CAMP);
        if (camp || !ground.tile().terrain().water && !ground.tile().isPassable()) {
            return 0; // ahi ya cierran la empalizada o la montana
        }
        int base = ground.surfaceY() + 1;
        // Los destrozos van a trozos de tres bloques, iguales en todas las vueltas del tablero.
        int lap = Math.floorMod(x, grid.widthInBlocks());
        Random chunk = new Random(lap / 3 * 7349L + Math.floorDiv(z, 3) * 1013L + site.city().tile());
        chunk.nextInt();
        Random grain = new Random(lap * 31L + z * 1009L);
        int damage = City.WALL_STAGES - site.city().wallStage();
        int lost = damage > 0 && chunk.nextInt(100) < 35 * damage ? 1 + grain.nextInt(2 * damage) : 0;
        int top = base + height + (merlon && lost == 0 ? 1 : 0) - lost;
        for (int y = ground.topY() + 1; y < top; y++) {
            if (y < base || y >= base + opening) {
                canvas.write(x, y, z, stone(grain, damage, y - base, height));
            } else {
                canvas.write(x, y, z, Blocks.AIR.defaultBlockState());
            }
        }
        return top;
    }

    /** Reforzada, lleva el pie y la coronacion de otra piedra; la de obsidiana solo conserva la coronacion de la de siempre. */
    private BlockState stone(Random grain, int damage, int row, int height) {
        boolean worn = grain.nextInt(100) < 15 + 30 * damage;
        if (level == 3 && row < height - 1) {
            return (worn ? Blocks.CRYING_OBSIDIAN : Blocks.OBSIDIAN).defaultBlockState();
        }
        if (level == 2 && (row < 2 || row == height - 2)) {
            return (worn && damage > 0 ? Blocks.CRACKED_DEEPSLATE_BRICKS : Blocks.DEEPSLATE_BRICKS).defaultBlockState();
        }
        return (!worn ? style.wall() : damage > 0 ? style.brokenWall() : style.wornWall()).defaultBlockState();
    }
}
