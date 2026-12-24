package io.github.kikomola.civicraft.world;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import io.github.kikomola.civicraft.core.Faction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * Con que construye una faccion: las casas de aldea de Minecraft que usa y los bloques de todo lo demas.
 *
 * @param town       casas del centro
 * @param suburbs    casas de los barrios
 * @param plaza      centro de la plaza
 * @param street     suelo de las calles
 * @param worn       el mismo, gastado
 * @param fence      postes de la bandera y las farolas
 * @param foundation cimientos cuando se construye sobre agua
 * @param stake      empalizada del campamento
 * @param marker     estacas del campamento en obras
 * @param planks     material de obra
 * @param wall       muralla
 * @param wornWall   la misma, gastada
 * @param brokenWall la misma, danada
 */
public record Style(List<String> town, List<String> suburbs, String temple, String barracks, Block plaza, Block street, Block worn,
        Block fence, Block foundation, Block stake, Block marker, Block planks, Block wall, Block wornWall, Block brokenWall) {

    private static final Style SIROCCO = new Style(houses("desert", "small_house_", 1, 3, 4, 5, 8), houses("desert", "small_house_", 1, 3, 4, 5, 8),
            "village/desert/houses/desert_temple_1", "village/desert/houses/desert_armorer_1",
            Blocks.ORANGE_TERRACOTTA, Blocks.SMOOTH_RED_SANDSTONE, Blocks.RED_SAND, Blocks.JUNGLE_FENCE, Blocks.SANDSTONE,
            Blocks.STRIPPED_ACACIA_LOG, Blocks.ACACIA_FENCE, Blocks.ACACIA_PLANKS,
            Blocks.CUT_RED_SANDSTONE, Blocks.RED_SANDSTONE, Blocks.RED_SANDSTONE);

    private static final Style BLIZZARD = new Style(houses("snowy", "small_house_", 2, 3, 6, 7), houses("snowy", "small_house_", 1, 3, 5, 6, 7, 8),
            "village/snowy/houses/snowy_temple_1", "village/snowy/houses/snowy_armorer_house_1",
            Blocks.STRIPPED_SPRUCE_WOOD, Blocks.DIRT_PATH, Blocks.COARSE_DIRT, Blocks.SPRUCE_FENCE, Blocks.COBBLESTONE,
            Blocks.SPRUCE_LOG, Blocks.SPRUCE_FENCE, Blocks.SPRUCE_PLANKS,
            Blocks.STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS);

    private static final Style MEADOW = new Style(houses("plains", "small_house_", 1, 2, 3, 4, 5, 6, 7, 8), houses("plains", "small_house_", 1, 2, 3, 4, 5, 6, 7, 8),
            "village/plains/houses/plains_temple_4", "village/plains/houses/plains_armorer_house_1",
            Blocks.HAY_BLOCK, Blocks.DIRT_PATH, Blocks.COARSE_DIRT, Blocks.OAK_FENCE, Blocks.COBBLESTONE,
            Blocks.STRIPPED_OAK_LOG, Blocks.OAK_FENCE, Blocks.OAK_PLANKS,
            Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE, Blocks.CRACKED_STONE_BRICKS);

    private static final Style SAVANNA = new Style(houses("savanna", "small_house_", 1, 2, 3, 4, 5, 6, 7, 8), houses("savanna", "small_house_", 1, 2, 3, 4, 5, 6, 7, 8),
            "village/savanna/houses/savanna_temple_1", "village/savanna/houses/savanna_armorer_1",
            Blocks.YELLOW_TERRACOTTA, Blocks.TERRACOTTA, Blocks.COARSE_DIRT, Blocks.ACACIA_FENCE, Blocks.COBBLESTONE,
            Blocks.ACACIA_LOG, Blocks.ACACIA_FENCE, Blocks.ACACIA_PLANKS,
            Blocks.ORANGE_TERRACOTTA, Blocks.RED_TERRACOTTA, Blocks.BROWN_TERRACOTTA);

    private static final Style TAIGA = new Style(houses("taiga", "small_house_", 1, 2, 3, 4, 5), houses("taiga", "small_house_", 1, 2, 3, 4, 5),
            "village/taiga/houses/taiga_temple_1", "village/taiga/houses/taiga_armorer_house_1",
            Blocks.MOSS_BLOCK, Blocks.GRAVEL, Blocks.PODZOL, Blocks.SPRUCE_FENCE, Blocks.COBBLESTONE,
            Blocks.STRIPPED_SPRUCE_LOG, Blocks.SPRUCE_FENCE, Blocks.SPRUCE_PLANKS,
            Blocks.MOSSY_COBBLESTONE, Blocks.COBBLESTONE, Blocks.MOSSY_STONE_BRICKS);

    public static Style of(Faction faction) {
        return switch (faction) {
            case SIROCCO -> SIROCCO;
            case BLIZZARD -> BLIZZARD;
            case MEADOW -> MEADOW;
            case SAVANNA -> SAVANNA;
            case TAIGA -> TAIGA;
        };
    }

    private static List<String> houses(String biome, String kind, int... numbers) {
        List<String> ids = new ArrayList<>();
        Arrays.stream(numbers).forEach(number -> ids.add("village/" + biome + "/houses/" + biome + "_" + kind + number));
        return ids;
    }
}
