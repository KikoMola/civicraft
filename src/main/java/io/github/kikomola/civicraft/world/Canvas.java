package io.github.kikomola.civicraft.world;

import java.util.Arrays;
import java.util.Map;
import java.util.function.BiConsumer;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

/** Superficie de un chunk sobre la que se pinta. Ignora lo que caiga fuera de el. */
abstract class Canvas {
    static final int HEIGHT = 128;

    final ChunkPos pos;

    Canvas(ChunkPos pos) {
        this.pos = pos;
    }

    final boolean contains(int x, int z) {
        return x >> 4 == pos.x && z >> 4 == pos.z;
    }

    final void set(int x, int y, int z, BlockState state) {
        if (contains(x, z)) {
            write(x, y, z, state);
        }
    }

    final void leaf(int x, int y, int z, Block leaves) {
        if (contains(x, z) && read(x, y, z).isAir()) {
            write(x, y, z, leaves.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true)
                    .setValue(LeavesBlock.DISTANCE, 1));
        }
    }

    /** Pone un bloque solo si no tapa nada. */
    final void fill(int x, int y, int z, Block block) {
        if (contains(x, z) && read(x, y, z).isAir()) {
            write(x, y, z, block.defaultBlockState());
        }
    }

    /** Este mismo lienzo, cambiando unos bloques por otros al pintar. */
    final Canvas dressed(Map<Block, Block> dress) {
        return dress.isEmpty() ? this : new Dressed(this, dress);
    }

    abstract BlockState read(int x, int y, int z);

    abstract void write(int x, int y, int z, BlockState state);

    private static final class Dressed extends Canvas {
        private final Canvas under;
        private final Map<Block, Block> dress;

        Dressed(Canvas under, Map<Block, Block> dress) {
            super(under.pos);
            this.under = under;
            this.dress = dress;
        }

        @Override
        BlockState read(int x, int y, int z) {
            return under.read(x, y, z);
        }

        @Override
        void write(int x, int y, int z, BlockState state) {
            under.write(x, y, z, Scenery.dress(dress, state));
        }
    }

    /** Chunk que se esta generando. */
    static final class OfChunk extends Canvas {
        private final ChunkAccess chunk;
        private final Heightmap floor;
        private final Heightmap surface;
        private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

        OfChunk(ChunkAccess chunk) {
            super(chunk.getPos());
            this.chunk = chunk;
            this.floor = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
            this.surface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
        }

        @Override
        BlockState read(int x, int y, int z) {
            return chunk.getBlockState(cursor.set(x, y, z));
        }

        @Override
        void write(int x, int y, int z, BlockState state) {
            chunk.setBlockState(cursor.set(x, y, z), state, false);
            floor.update(x & 15, y, z & 15, state);
            surface.update(x & 15, y, z & 15, state);
        }
    }

    /** Chunk en memoria, para calcular como deberia estar uno que ya existe. */
    static final class InMemory extends Canvas {
        private final BlockState[] blocks = new BlockState[HEIGHT * 256];

        InMemory(ChunkPos pos) {
            super(pos);
            Arrays.fill(blocks, Blocks.AIR.defaultBlockState());
        }

        private static int index(int x, int y, int z) {
            return y << 8 | (z & 15) << 4 | x & 15;
        }

        @Override
        BlockState read(int x, int y, int z) {
            return blocks[index(x, y, z)];
        }

        @Override
        void write(int x, int y, int z, BlockState state) {
            blocks[index(x, y, z)] = state;
        }

        /** Recorre los bloques de un chunk que no son como en este. */
        void compare(LevelChunk chunk, BiConsumer<BlockPos, BlockState> change) {
            BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
            for (int y = 0; y < HEIGHT; y++) {
                for (int x = pos.getMinBlockX(); x <= pos.getMaxBlockX(); x++) {
                    for (int z = pos.getMinBlockZ(); z <= pos.getMaxBlockZ(); z++) {
                        BlockState wanted = read(x, y, z);
                        if (chunk.getBlockState(cursor.set(x, y, z)) != wanted) {
                            change.accept(cursor.immutable(), wanted);
                        }
                    }
                }
            }
        }
    }
}
