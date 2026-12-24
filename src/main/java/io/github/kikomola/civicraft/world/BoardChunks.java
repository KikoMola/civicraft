package io.github.kikomola.civicraft.world;

import java.util.EnumSet;
import java.util.List;

import io.github.kikomola.civicraft.CiviCraft;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkDataEvent;

/**
 * Pone al dia los chunks guardados por versiones anteriores: les pueden faltar recursos, y llevan ciudades que ahora
 * construye cada cliente. Los bloques del tablero salen solo del mapa, asi que basta con volver a pintarlos.
 */
@EventBusSubscriber(modid = CiviCraft.MOD_ID)
final class BoardChunks {
    private static final String KEY = "civicraft_terrain";
    /** Hay que subirla cada vez que cambie el terreno. */
    private static final int VERSION = 1;

    private BoardChunks() {
    }

    @SubscribeEvent
    static void onSave(ChunkDataEvent.Save event) {
        if (event.getLevel() instanceof ServerLevel level && level.getChunkSource().getGenerator() instanceof BoardChunkGenerator) {
            event.getData().putInt(KEY, VERSION);
        }
    }

    @SubscribeEvent
    static void onLoad(ChunkDataEvent.Load event) {
        // Los que se quedaron a medio generar no llevaban ciudades, y se terminan con el pintor de ahora.
        if (event.getChunk() instanceof LevelChunk chunk && chunk.getLevel() instanceof ServerLevel level
                && level.getChunkSource().getGenerator() instanceof BoardChunkGenerator generator
                && event.getData().getInt(KEY) != VERSION) {
            boolean[] changed = new boolean[1];
            // El nivel aun no conoce el chunk: se escribe en el directamente.
            generator.terrain(chunk.getPos()).compare(chunk, (pos, state) -> {
                chunk.getSection(chunk.getSectionIndex(pos.getY())).setBlockState(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15,
                        state, false);
                changed[0] = true;
            });
            if (changed[0]) {
                event.getData().getList("block_entities", Tag.TAG_COMPOUND).clear();
                Heightmap.primeHeightmaps(chunk, EnumSet.of(Heightmap.Types.MOTION_BLOCKING, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                        Heightmap.Types.OCEAN_FLOOR, Heightmap.Types.WORLD_SURFACE));
                chunk.setLightCorrect(false);
            }
            chunk.setUnsaved(true);
        }
    }
}
