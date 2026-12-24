package io.github.kikomola.civicraft.world;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

import com.mojang.serialization.MapCodec;

import io.github.kikomola.civicraft.core.Board;
import io.github.kikomola.civicraft.core.TerrainShape;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

/**
 * Construye el tablero con bloques. El mundo se repite cada vuelta en el eje X, asi que quien
 * viaja hacia el este acaba viendo de nuevo el oeste sin teletransportes ni cargas.
 */
public final class BoardChunkGenerator extends ChunkGenerator {
    public static final MapCodec<BoardChunkGenerator> CODEC = BoardBiomeSource.CODEC
            .xmap(BoardChunkGenerator::new, generator -> generator.source);

    private final BoardBiomeSource source;
    private final BoardPainter painter;

    public BoardChunkGenerator(BoardBiomeSource source) {
        super(source);
        this.source = source;
        this.painter = new BoardPainter(source.board());
    }

    public Board board() {
        return source.board();
    }

    /** Como deberia estar un chunk con las ciudades indicadas. */
    Canvas paint(ChunkPos pos, List<CityPainter.Site> sites, CityPainter cities) {
        Canvas canvas = new Canvas.InMemory(pos);
        painter.paint(canvas, sites);
        sites.forEach(site -> cities.paint(canvas, site));
        return canvas;
    }

    @Override
    protected MapCodec<? extends ChunkGenerator> codec() {
        return CODEC;
    }

    @Override
    public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState random,
            StructureManager structures, ChunkAccess chunk) {
        return CompletableFuture.supplyAsync(() -> {
            painter.paint(new Canvas.OfChunk(chunk), List.of()); // de las ciudades se ocupa CityWorks
            return chunk;
        }, Util.backgroundExecutor());
    }

    @Override
    public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState random) {
        TerrainShape.Column column = board().shape().column(x, z);
        return 1 + (type.isOpaque().test(Blocks.WATER.defaultBlockState()) ? column.surfaceY() : column.topY());
    }

    @Override
    public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState random) {
        int top = board().shape().column(x, z).topY();
        BlockState[] states = new BlockState[top - level.getMinBuildHeight() + 1];
        java.util.Arrays.fill(states, Blocks.STONE.defaultBlockState());
        return new NoiseColumn(level.getMinBuildHeight(), states);
    }

    @Override
    public int getSeaLevel() {
        return TerrainShape.WATER_Y;
    }

    @Override
    public int getMinY() {
        return 0;
    }

    @Override
    public int getGenDepth() {
        return 128;
    }

    @Override
    public void addDebugScreenInfo(List<String> info, RandomState random, BlockPos pos) {
        TerrainShape.Column column = board().shape().column(pos.getX(), pos.getZ());
        info.add("CiviCraft: " + board().grid().wrapCol(column.col()) + ", " + column.row() + " " + column.tile());
    }

    // El tablero no tiene cuevas, estructuras, decoracion de bioma ni mobs de vanilla.

    @Override
    public ChunkGeneratorStructureState createState(HolderLookup<StructureSet> sets, RandomState random, long seed) {
        return ChunkGeneratorStructureState.createForFlat(random, seed, biomeSource, Stream.empty());
    }

    @Override
    public void createStructures(RegistryAccess registries, ChunkGeneratorStructureState state,
            StructureManager structures, ChunkAccess chunk, StructureTemplateManager templates) {
    }

    @Override
    public void createReferences(WorldGenLevel level, StructureManager structures, ChunkAccess chunk) {
    }

    @Override
    public void applyCarvers(WorldGenRegion level, long seed, RandomState random, BiomeManager biomes,
            StructureManager structures, ChunkAccess chunk, GenerationStep.Carving step) {
    }

    @Override
    public void buildSurface(WorldGenRegion level, StructureManager structures, RandomState random, ChunkAccess chunk) {
    }

    @Override
    public void applyBiomeDecoration(WorldGenLevel level, ChunkAccess chunk, StructureManager structures) {
    }

    @Override
    public void spawnOriginalMobs(WorldGenRegion level) {
    }
}
