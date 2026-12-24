package io.github.kikomola.civicraft.world;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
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

    /** Obras que esperan a que se vea el golpe que las causa. */
    private static final List<Delayed> DELAYED = new ArrayList<>();

    private record Delayed(int dueTick, Runnable work) {
    }

    /** Chunks por revisar. El valor dice si hay que hacerlo aunque ya no los toque ninguna ciudad. */
    private static final Map<Long, Boolean> PENDING = new ConcurrentHashMap<>();
    @Nullable
    private static CityPainter painter;

    private CityWorks() {
    }

    /** Como {@link #refresh}, pero dentro de unos milisegundos. */
    public static void refreshLater(ServerLevel level, Board board, List<City> versions, long millis) {
        DELAYED.add(new Delayed(level.getServer().getTickCount() + (int) (millis / 50), () -> refresh(level, board, versions)));
    }

    /**
     * Rehace las copias cargadas de los chunks que toca una ciudad.
     *
     * @param versions la ciudad antes y despues del cambio: hay que borrar lo que ya no esta
     */
    private static void refresh(ServerLevel level, Board board, List<City> versions) {
        City city = versions.getLast();
        int lap = board.grid().cols();
        int row = board.grid().row(city.tile());
        double x = HexGrid.centerX(board.grid().col(city.tile()), row);
        double z = HexGrid.centerZ(row);
        for (ServerPlayer player : level.players()) {
            double near = board.grid().nearestCopyX(x, player.getX());
            for (int copy = -1; copy <= 1; copy++) {
                for (int cx = chunk(near - CityPainter.RADIUS); cx <= chunk(near + CityPainter.RADIUS); cx++) {
                    for (int cz = chunk(z - CityPainter.RADIUS); cz <= chunk(z + CityPainter.RADIUS); cz++) {
                        ChunkPos pos = new ChunkPos(cx + copy * lap, cz);
                        if (level.hasChunk(pos.x, pos.z)
                                && versions.stream().anyMatch(c -> CityPainter.touches(board.grid(), c, pos))) {
                            PENDING.put(pos.toLong(), true);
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
            PENDING.putIfAbsent(event.getChunk().getPos().toLong(), false); // aqui aun no se puede tocar el nivel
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
        DELAYED.clear();
        painter = null;
    }

    @SubscribeEvent
    static void onTick(ServerTickEvent.Post event) {
        DELAYED.removeIf(delayed -> {
            boolean due = event.getServer().getTickCount() >= delayed.dueTick;
            if (due) {
                delayed.work.run();
            }
            return due;
        });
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
        for (Iterator<Map.Entry<Long, Boolean>> it = PENDING.entrySet().iterator(); it.hasNext() && budget > 0;) {
            Map.Entry<Long, Boolean> entry = it.next();
            ChunkPos pos = new ChunkPos(entry.getKey());
            List<City> cities = game.view().cities().stream()
                    .filter(c -> CityPainter.touches(game.board().grid(), c, pos)).toList();
            // El chunk pudo guardarse con una ciudad que conocia otro jugador.
            boolean stale = game.state().cities().stream().anyMatch(c -> CityPainter.touches(game.board().grid(), c, pos));
            if (!cities.isEmpty() || stale || game.hasBareLand() || entry.getValue()) {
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
