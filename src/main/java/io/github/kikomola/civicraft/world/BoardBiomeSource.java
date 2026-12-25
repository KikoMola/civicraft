package io.github.kikomola.civicraft.world;

import java.util.Optional;
import java.util.stream.Stream;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.github.kikomola.civicraft.core.Board;
import io.github.kikomola.civicraft.core.Feature;
import io.github.kikomola.civicraft.core.GameSetup;
import io.github.kikomola.civicraft.core.HexGrid;
import io.github.kikomola.civicraft.core.Tile;
import io.github.kikomola.civicraft.core.World;
import io.github.kikomola.civicraft.game.GameCodecs;
import io.github.kikomola.civicraft.game.ServerSettings;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.Climate;

/** Da a cada casilla el bioma de vanilla cuyo tono de hierba y agua mejor la distingue desde arriba. */
public final class BoardBiomeSource extends BiomeSource {
    public static final MapCodec<BoardBiomeSource> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            // El tipo de mundo de data/civicraft/worldgen/world_preset no lo dice: es el que pida el servidor.
            GameCodecs.SETUP.optionalFieldOf("setup").xmap(setup -> setup.orElseGet(ServerSettings::newGame), Optional::of)
                    .forGetter(source -> source.board.setup()),
            RegistryOps.retrieveGetter(Registries.BIOME)
    ).apply(i, BoardBiomeSource::new));

    private final Board board;
    private final HolderGetter<Biome> biomes;

    public BoardBiomeSource(GameSetup setup, HolderGetter<Biome> biomes) {
        this.board = Board.of(setup);
        this.biomes = biomes;
    }

    Board board() {
        return board;
    }

    @Override
    protected MapCodec<? extends BiomeSource> codec() {
        return CODEC;
    }

    @Override
    protected Stream<Holder<Biome>> collectPossibleBiomes() {
        return Stream.of(Biomes.FROZEN_OCEAN, Biomes.OCEAN, Biomes.LUKEWARM_OCEAN, Biomes.PLAINS, Biomes.SAVANNA,
                Biomes.JUNGLE, Biomes.SWAMP, Biomes.DESERT, Biomes.TAIGA, Biomes.SNOWY_PLAINS, Biomes.CRIMSON_FOREST, Biomes.WARPED_FOREST,
                Biomes.SOUL_SAND_VALLEY, Biomes.BASALT_DELTAS, Biomes.NETHER_WASTES, Biomes.END_HIGHLANDS).map(biomes::getOrThrow);
    }

    @Override
    public Holder<Biome> getNoiseBiome(int quartX, int quartY, int quartZ, Climate.Sampler sampler) {
        HexGrid.Cell cell = HexGrid.cellAt(quartX * 4 + 2, quartZ * 4 + 2);
        return biomes.getOrThrow(biomeOf(board.setup().world(), board.map().tile(cell.col(), cell.row())));
    }

    /** El bioma que le toca a una casilla. */
    public static ResourceKey<Biome> biomeOf(World world, Tile tile) {
        return switch (world) {
            case OVERWORLD -> overworld(tile);
            case NETHER -> nether(tile);
            case END -> Biomes.END_HIGHLANDS;
        };
    }

    private static ResourceKey<Biome> nether(Tile tile) {
        return switch (tile.feature()) {
            case FOREST -> Biomes.WARPED_FOREST;
            case JUNGLE -> Biomes.CRIMSON_FOREST;
            default -> switch (tile.terrain()) {
                case GRASSLAND -> Biomes.CRIMSON_FOREST;
                case DESERT -> Biomes.SOUL_SAND_VALLEY;
                case TUNDRA, SNOW -> Biomes.BASALT_DELTAS;
                default -> Biomes.NETHER_WASTES;
            };
        };
    }

    private static ResourceKey<Biome> overworld(Tile tile) {
        if (tile.feature() == Feature.JUNGLE) {
            return Biomes.JUNGLE;
        }
        if (tile.feature() == Feature.MARSH) {
            return Biomes.SWAMP;
        }
        return switch (tile.terrain()) {
            case POLAR_ICE -> Biomes.FROZEN_OCEAN;
            case OCEAN -> Biomes.OCEAN;
            case COAST, LAKE -> Biomes.LUKEWARM_OCEAN;
            case GRASSLAND -> Biomes.PLAINS;
            case PLAINS -> Biomes.SAVANNA;
            case DESERT -> Biomes.DESERT;
            case TUNDRA -> Biomes.TAIGA;
            case SNOW -> Biomes.SNOWY_PLAINS;
        };
    }
}
