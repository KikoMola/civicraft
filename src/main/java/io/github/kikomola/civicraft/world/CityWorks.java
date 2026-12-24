package io.github.kikomola.civicraft.world;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import javax.annotation.Nullable;

import io.github.kikomola.civicraft.CiviCraft;
import io.github.kikomola.civicraft.core.Board;
import io.github.kikomola.civicraft.core.City;
import io.github.kikomola.civicraft.core.HexGrid;
import io.github.kikomola.civicraft.game.BoardGame;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Mantiene los bloques del mundo al dia con las ciudades. El tablero se repite en X y sus copias se cargan
 * y descargan a su aire, asi que cada chunk se compara con lo que le toca cuando aparece y cuando cambia
 * una ciudad cercana.
 */
@EventBusSubscriber(modid = CiviCraft.MOD_ID)
public final class CityWorks {
    private static final int CHUNKS_PER_TICK = 4;
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    private static final Set<Long> PENDING = ConcurrentHashMap.newKeySet();
    @Nullable
    private static CityPainter painter;

    private CityWorks() {
    }

    /** Revisa las copias cargadas de los chunks que toca una ciudad. */
    public static void refresh(ServerLevel level, Board board, City city) {
        int lap = board.grid().cols();
        int row = board.grid().row(city.tile());
        double x = HexGrid.centerX(board.grid().col(city.tile()), row);
        double z = HexGrid.centerZ(row);
        for (ServerPlayer player : level.players()) {
            double near = board.grid().nearestCopyX(x, player.getX());
            for (int copy = -1; copy <= 1; copy++) {
                for (int cx = chunk(near - CityPainter.RADIUS); cx <= chunk(near + CityPainter.RADIUS); cx++) {
                    for (int cz = chunk(z - CityPainter.RADIUS); cz <= chunk(z + CityPainter.RADIUS); cz++) {
                        if (level.hasChunk(cx + copy * lap, cz)) {
                            PENDING.add(ChunkPos.asLong(cx + copy * lap, cz));
                        }
                    }
                }
            }
        }
    }

    private static int chunk(double block) {
        return (int) Math.floor(block) >> 4;
    }

    @SubscribeEvent
    static void onChunkLoad(ChunkEvent.Load event) {
        if (isBoard(event)) {
            PENDING.add(event.getChunk().getPos().toLong()); // aqui aun no se puede tocar el nivel
        }
    }

    @SubscribeEvent
    static void onChunkUnload(ChunkEvent.Unload event) {
        if (isBoard(event)) {
            PENDING.remove(event.getChunk().getPos().toLong());
        }
    }

    private static boolean isBoard(ChunkEvent event) {
        return event.getLevel() instanceof ServerLevel level
                && level.getChunkSource().getGenerator() instanceof BoardChunkGenerator;
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        PENDING.clear();
        painter = null;
    }

    @SubscribeEvent
    static void onTick(ServerTickEvent.Post event) {
        if (PENDING.isEmpty()) {
            return;
        }
        ServerLevel level = event.getServer().overworld();
        BoardGame game = BoardGame.get(event.getServer());
        if (game == null) {
            PENDING.clear();
            return;
        }
        if (painter == null) {
            painter = new CityPainter(game.board(), event.getServer().getStructureManager());
        }
        int budget = CHUNKS_PER_TICK;
        for (Iterator<Long> it = PENDING.iterator(); it.hasNext() && budget > 0;) {
            ChunkPos pos = new ChunkPos(it.next());
            List<City> cities = citiesAround(game, pos);
            if (!cities.isEmpty()) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(pos.x, pos.z);
                if (chunk == null) {
                    continue; // aun no ha terminado de cargar
                }
                repaint(level, chunk, cities);
                budget--;
            }
            it.remove();
        }
    }

    private static List<City> citiesAround(BoardGame game, ChunkPos pos) {
        HexGrid grid = game.board().grid();
        double midX = pos.getMinBlockX() + 8;
        double midZ = pos.getMinBlockZ() + 8;
        int reach = CityPainter.RADIUS + 8;
        List<City> found = new ArrayList<>();
        for (City city : game.state().cities()) {
            int row = grid.row(city.tile());
            double x = grid.nearestCopyX(HexGrid.centerX(grid.col(city.tile()), row), midX);
            if (Math.abs(x - midX) <= reach && Math.abs(HexGrid.centerZ(row) - midZ) <= reach) {
                found.add(city);
            }
        }
        return found;
    }

    private static void repaint(ServerLevel level, LevelChunk chunk, List<City> cities) {
        ChunkPos pos = chunk.getPos();
        var generator = (BoardChunkGenerator) level.getChunkSource().getGenerator();
        Canvas target = generator.paint(pos, cities.stream().map(c -> painter.site(c, pos.getMinBlockX() + 8)).toList(), painter);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int y = 0; y < Canvas.HEIGHT; y++) {
            for (int x = pos.getMinBlockX(); x <= pos.getMaxBlockX(); x++) {
                for (int z = pos.getMinBlockZ(); z <= pos.getMaxBlockZ(); z++) {
                    BlockState wanted = target.read(x, y, z);
                    if (chunk.getBlockState(cursor.set(x, y, z)) != wanted) {
                        level.setBlock(cursor.immutable(), wanted, FLAGS);
                    }
                }
            }
        }
    }
}
