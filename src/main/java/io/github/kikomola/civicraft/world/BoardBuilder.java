package io.github.kikomola.civicraft.world;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;

import io.github.kikomola.civicraft.core.Board;
import io.github.kikomola.civicraft.core.City;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/**
 * Levanta ciudades sobre el terreno. El mundo del servidor no las lleva: cada cliente construye en su copia las que
 * conoce su jugador, tal y como las recuerda.
 */
public final class BoardBuilder {
    /** Cuanto puede alejarse un bloque de una ciudad del centro de su casilla. */
    public static final int REACH = CityPainter.RADIUS;

    private final Board board;
    private final BoardPainter land;
    private final CityPainter cities;

    /** @param templates de donde salen las casas de aldea */
    public BoardBuilder(Board board, Function<ResourceLocation, StructureTemplate> templates) {
        this.board = board;
        this.land = new BoardPainter(board);
        this.cities = new CityPainter(board, templates);
    }

    /** Si algun bloque de la ciudad puede caer en ese chunk. */
    public boolean touches(City city, ChunkPos pos) {
        return CityPainter.touches(board.grid(), city, pos);
    }

    /**
     * Compara un chunk con lo que le toca.
     *
     * @param known  ciudades que se conocen y lo tocan
     * @param change recibe cada bloque que no es el que deberia, con el que va en su lugar
     */
    public void build(LevelChunk chunk, List<City> known, BiConsumer<BlockPos, BlockState> change) {
        Canvas.InMemory target = new Canvas.InMemory(chunk.getPos());
        List<CityPainter.Site> sites = known.stream().map(city -> cities.site(city, chunk.getPos().getMinBlockX() + 8)).toList();
        land.paint(target, sites);
        sites.forEach(site -> cities.paint(target, site));
        target.compare(chunk, change);
    }
}
