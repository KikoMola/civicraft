package io.github.kikomola.civicraft.world;

import java.util.Map;

import io.github.kikomola.civicraft.core.Board;
import io.github.kikomola.civicraft.core.Feature;
import io.github.kikomola.civicraft.core.HexGrid;
import io.github.kikomola.civicraft.core.TerrainShape;
import io.github.kikomola.civicraft.core.Tile;
import io.github.kikomola.civicraft.core.World;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** De que estan hechos el suelo y la vegetacion de un mundo. */
abstract class Scenery {
    static final int FLOOR_Y = 44;

    /** Ancho de una vuelta del tablero: los dibujos del suelo se repiten en cada una. */
    final int lap;

    Scenery(Board board) {
        this.lap = board.grid().widthInBlocks();
    }

    static Scenery of(Board board) {
        return switch (board.setup().world()) {
            case OVERWORLD -> new OverworldScenery(board);
            case NETHER -> new NetherScenery(board);
            case END -> new EndScenery(board);
        };
    }

    /** Pinta una columna entera, con lo que crezca en ella. @param feature vegetacion de la casilla, si no la han desbrozado */
    abstract void column(Canvas canvas, int x, int z, TerrainShape.Column column, Feature feature, RandomSource random);

    /** Arboles que hay en una casilla. */
    abstract int trees(Feature feature);

    /** Planta un arbol, o lo que haga las veces. @param size de 0 a 2 @param variant uno de cada cuatro es distinto */
    abstract void tree(Canvas canvas, Tile tile, int x, int y, int z, int size, boolean variant);

    static void trunk(Canvas canvas, int x, int y, int z, int height, Block log) {
        for (int dy = 0; dy < height; dy++) {
            canvas.set(x, y + dy, z, log.defaultBlockState());
        }
    }

    static double distanceToCenter(int x, int z, TerrainShape.Column column) {
        return Math.hypot(x + 0.5 - HexGrid.centerX(column.col(), column.row()), z + 0.5 - HexGrid.centerZ(column.row()));
    }

    /**
     * Los mismos campos, minas y ruinas, con los materiales de cada mundo.
     *
     * @return por que se cambia cada bloque de la superficie
     */
    static Map<Block, Block> dress(World world) {
        return switch (world) {
            case OVERWORLD -> Map.of();
            case NETHER -> NetherScenery.DRESS;
            case END -> EndScenery.DRESS;
        };
    }

    /** Un bloque de la superficie con los materiales de otro mundo. */
    static BlockState dress(Map<Block, Block> dress, BlockState state) {
        Block other = dress.get(state.getBlock());
        if (other == null) {
            return state;
        }
        return other == Blocks.NETHER_WART ? NetherScenery.RIPE : other == Blocks.CHORUS_PLANT ? EndScenery.STEM : other.withPropertiesOf(state);
    }
}
