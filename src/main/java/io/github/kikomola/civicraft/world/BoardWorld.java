package io.github.kikomola.civicraft.world;

import java.util.Map;

import com.mojang.serialization.MapCodec;

import io.github.kikomola.civicraft.CiviCraft;
import io.github.kikomola.civicraft.core.GameSetup;
import net.minecraft.core.RegistryAccess;
import io.github.kikomola.civicraft.core.Barbarians;
import io.github.kikomola.civicraft.core.CityState;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.WorldDimensions;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Registro y creacion de mundos-tablero. */
public final class BoardWorld {
    private static final DeferredRegister<MapCodec<? extends ChunkGenerator>> GENERATORS =
            DeferredRegister.create(Registries.CHUNK_GENERATOR, CiviCraft.MOD_ID);
    private static final DeferredRegister<MapCodec<? extends BiomeSource>> BIOME_SOURCES =
            DeferredRegister.create(Registries.BIOME_SOURCE, CiviCraft.MOD_ID);

    /** En el orden de los colores de jugador. */
    private static final Block[] WOOL = {Blocks.RED_WOOL, Blocks.BLUE_WOOL, Blocks.LIME_WOOL, Blocks.YELLOW_WOOL,
            Blocks.PURPLE_WOOL, Blocks.ORANGE_WOOL, Blocks.CYAN_WOOL, Blocks.PINK_WOOL};

    static {
        GENERATORS.register("board", () -> BoardChunkGenerator.CODEC);
        BIOME_SOURCES.register("board", () -> BoardBiomeSource.CODEC);
    }

    /** Definida en data/civicraft/dimension_type/board.json: mediodia fijo y sin nubes. */
    public static final ResourceKey<DimensionType> DIMENSION_TYPE =
            ResourceKey.create(Registries.DIMENSION_TYPE, CiviCraft.id("board"));

    /** Tipo de mundo para servidores dedicados. */
    public static final ResourceLocation PRESET = CiviCraft.id("board");

    private BoardWorld() {
    }

    public static void register(IEventBus modEventBus) {
        GENERATORS.register(modEventBus);
        BIOME_SOURCES.register(modEventBus);
    }

    public static WorldDimensions dimensions(RegistryAccess registries, GameSetup setup) {
        var type = registries.lookupOrThrow(Registries.DIMENSION_TYPE).getOrThrow(DIMENSION_TYPE);
        var generator = new BoardChunkGenerator(
                new BoardBiomeSource(setup, registries.lookupOrThrow(Registries.BIOME)));
        return new WorldDimensions(Map.of(LevelStem.OVERWORLD, new LevelStem(type, generator)));
    }

    /** Un tablero es inmovil: nada crece, se derrite, llueve ni aparece por su cuenta. */
    public static GameRules gameRules() {
        GameRules rules = new GameRules();
        rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
        rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
        rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
        rules.getRule(GameRules.RULE_DO_PATROL_SPAWNING).set(false, null);
        rules.getRule(GameRules.RULE_DO_TRADER_SPAWNING).set(false, null);
        rules.getRule(GameRules.RULE_DOINSOMNIA).set(false, null);
        rules.getRule(GameRules.RULE_DOFIRETICK).set(false, null);
        rules.getRule(GameRules.RULE_ANNOUNCE_ADVANCEMENTS).set(false, null);
        rules.getRule(GameRules.RULE_RANDOMTICKING).set(0, null);
        return rules;
    }

    /** Lana del color de un jugador. */
    public static Block wool(int player) {
        return player == Barbarians.OWNER ? Blocks.BLACK_WOOL : CityState.is(player) ? Blocks.WHITE_WOOL : WOOL[player % WOOL.length];
    }
}
