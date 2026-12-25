package io.github.kikomola.civicraft.world;

import java.util.List;
import java.util.Map;
import java.util.Objects;

import io.github.kikomola.civicraft.core.Board;
import io.github.kikomola.civicraft.core.Feature;
import io.github.kikomola.civicraft.core.HexGrid;
import io.github.kikomola.civicraft.core.Improvement;
import io.github.kikomola.civicraft.core.TerrainShape;
import io.github.kikomola.civicraft.core.Tile;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;

/** Pone los bloques de cada casilla. Todo depende solo del mapa y de la posicion dentro de la vuelta. */
final class BoardPainter {
    /** Lo que puede sobresalir una copa de arbol de su casilla. */
    private static final int OVERHANG = 3;

    private final Board board;
    private final int lap;
    private final Scenery scenery;
    private final LandPainter land;
    private final Map<Block, Block> dress;

    BoardPainter(Board board) {
        this.board = board;
        this.lap = board.grid().widthInBlocks();
        this.scenery = Scenery.of(board);
        this.land = new LandPainter(board);
        this.dress = Scenery.dress(board.setup().world());
    }

    /** @param sites ciudades cercanas: su casilla se desbroza y sus casas quitan los arboles que estorban @param roads caminos, que tambien los quitan */
    void paint(Canvas canvas, List<CityPainter.Site> sites, RoadPainter.Layout roads) {
        ChunkPos pos = canvas.pos;
        for (int x = pos.getMinBlockX(); x <= pos.getMaxBlockX(); x++) {
            for (int z = pos.getMinBlockZ(); z <= pos.getMaxBlockZ(); z++) {
                TerrainShape.Column column = board.shape().column(x, z);
                scenery.column(canvas, x, z, column, featureAt(column.col(), column.row(), sites), randomAt(x, z));
            }
        }
        Canvas dressed = canvas.dressed(dress);
        int firstRow = Math.floorDiv(pos.getMinBlockZ() - OVERHANG, HexGrid.ROW_SPACING) - 1;
        int lastRow = Math.floorDiv(pos.getMaxBlockZ() + OVERHANG, HexGrid.ROW_SPACING) + 1;
        for (int row = firstRow; row <= lastRow; row++) {
            for (int col = pos.x - 2; col <= pos.x + 1; col++) {
                plantTrees(canvas, col, row, sites, roads);
                paintLand(dressed, col, row, sites);
            }
        }
    }

    /** El recurso de una casilla, o la mejora que lo explota. Una ciudad o una zona lo tapan. */
    private void paintLand(Canvas canvas, int col, int row, List<CityPainter.Site> sites) {
        if (!board.grid().validRow(row)) {
            return;
        }
        int index = board.grid().index(col, row);
        if (sites.stream().anyMatch(s -> s.clears(index))) {
            return;
        }
        RandomSource random = randomAt(col * HexGrid.TILE_WIDTH + 3, row * 1009 + 29);
        Improvement improvement = sites.stream().map(s -> s.city().improvementAt(index)).filter(Objects::nonNull).findFirst().orElse(null);
        if (improvement != null) {
            land.improvement(canvas, col, row, improvement, random);
        } else {
            land.resource(canvas, col, row, board.map().tile(col, row).resource(), random);
        }
    }

    /** Vegetacion de una casilla. Donde hay una ciudad o una zona no queda ninguna. */
    private Feature featureAt(int col, int row, List<CityPainter.Site> sites) {
        boolean cleared = board.grid().validRow(row)
                && sites.stream().anyMatch(s -> s.clears(board.grid().index(col, row)));
        return cleared ? Feature.NONE : board.map().tile(col, row).feature();
    }

    // --- Arboles ---

    private void plantTrees(Canvas canvas, int col, int row, List<CityPainter.Site> sites, RoadPainter.Layout roads) {
        Tile tile = board.map().tile(col, row);
        int count = scenery.trees(featureAt(col, row, sites));
        if (count == 0) {
            return;
        }
        double cx = HexGrid.centerX(col, row);
        double cz = HexGrid.centerZ(row);
        int index = board.grid().index(col, row);
        boolean logged = sites.stream().anyMatch(s -> s.city().improvementAt(index) != null); // hace falta sitio para la sierra
        RandomSource random = randomAt(col * HexGrid.TILE_WIDTH + 7, row * 1009 + 13);
        double turn = random.nextDouble() * Math.PI * 2;
        for (int i = 0; i < count; i++) {
            // En anillo: el centro queda libre para que se vean las unidades.
            double angle = turn + Math.PI * 2 * i / count + (random.nextDouble() - 0.5) * 0.5;
            double radius = tile.feature() == Feature.OASIS ? 4.6 : 4.6 + random.nextDouble() * 1.3;
            int x = (int) Math.floor(cx + Math.cos(angle) * radius);
            int z = (int) Math.floor(cz + Math.sin(angle) * radius);
            int y = board.shape().column(x, z).topY() + 1;
            int size = random.nextInt(3);
            boolean variant = random.nextInt(4) == 0;
            if (sites.stream().anyMatch(s -> s.covers(x, z, 2)) || roads.covers(x, z) || logged && z < cz) {
                continue;
            }
            scenery.tree(canvas, tile, x, y, z, size, variant);
        }
    }

    /** Azar fijo por posicion, igual en todas las copias del tablero. */
    private RandomSource randomAt(int x, int z) {
        RandomSource random = RandomSource.create(
                board.map().seed() ^ Math.floorMod(x, lap) * 341873128712L + z * 132897987541L);
        random.nextInt();
        return random;
    }
}
