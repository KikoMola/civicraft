package io.github.kikomola.civicraft.world;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;

import io.github.kikomola.civicraft.core.Board;
import io.github.kikomola.civicraft.core.Camp;
import io.github.kikomola.civicraft.core.City;
import io.github.kikomola.civicraft.core.Road;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/**
 * Levanta ciudades y campamentos sobre el terreno. El mundo del servidor no los lleva: cada cliente construye en su copia los que
 * conoce su jugador, tal y como los recuerda.
 */
public final class BoardBuilder {
    /** Lo que se aparta un portal del centro de su casilla, hacia el norte. */
    public static final int PORTAL_SETBACK = 4;
    /** Cuanto puede alejarse un bloque de una ciudad del centro de su casilla. */
    public static final int REACH = CityPainter.RADIUS;
    /** Hasta donde llega lo que se construye. */
    public static final int HEIGHT = Canvas.HEIGHT;

    private final Board board;
    private final BoardPainter land;
    private final CityPainter cities;
    private final CampPainter camps;
    private final RoadPainter roads;

    /** @param templates de donde salen las casas de aldea */
    public BoardBuilder(Board board, Function<ResourceLocation, StructureTemplate> templates) {
        this.board = board;
        this.land = new BoardPainter(board);
        this.cities = new CityPainter(board, templates);
        this.camps = new CampPainter(board);
        this.roads = new RoadPainter(board);
    }

    /** Si algun bloque de la ciudad puede caer en ese chunk. */
    public boolean touches(City city, ChunkPos pos) {
        return CityPainter.touches(board.grid(), city, pos);
    }

    public boolean touches(Camp camp, ChunkPos pos) {
        return CampPainter.touches(board.grid(), camp, pos);
    }

    /** Si en ese chunk puede cambiar algo al abrir un camino. */
    public boolean touches(Road road, ChunkPos pos) {
        return RoadPainter.touches(board.grid(), road.tile(), pos);
    }

    /**
     * Compara un chunk con lo que le toca.
     *
     * @param known  ciudades que se conocen y lo tocan
     * @param dens   campamentos que se conocen y lo tocan
     * @param ways   caminos que se conocen y lo tocan
     * @param change recibe cada bloque que no es el que deberia, con el que va en su lugar
     */
    public void build(LevelChunk chunk, List<City> known, List<Camp> dens, List<Road> ways, BiConsumer<BlockPos, BlockState> change) {
        paint(chunk.getPos(), known, dens, ways).compare(chunk, change);
    }

    /** Los bloques de un chunk que no es de ningun mundo. */
    public Picture picture(ChunkPos pos, List<City> known, List<Camp> dens) {
        return paint(pos, known, dens, List.of())::read;
    }

    /** Los bloques de un chunk, en coordenadas del mundo y con {@code y} entre 0 y {@link #HEIGHT}. */
    public interface Picture {
        BlockState at(int x, int y, int z);
    }

    private Canvas.InMemory paint(ChunkPos pos, List<City> known, List<Camp> dens, List<Road> ways) {
        Canvas.InMemory target = new Canvas.InMemory(pos);
        List<CityPainter.Site> sites = known.stream().map(city -> cities.site(city, pos.getMinBlockX() + 8)).toList();
        RoadPainter.Layout layout = roads.layout(pos, ways, known);
        land.paint(target, sites, layout);
        roads.paint(target, layout);
        sites.forEach(site -> cities.paint(target, site));
        dens.forEach(camp -> camps.paint(target, camp));
        return target;
    }
}
