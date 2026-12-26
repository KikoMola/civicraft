package io.github.kikomola.civicraft.world;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import io.github.kikomola.civicraft.core.Faction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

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
 * @param paint      bloques que cambia en los edificios prestados de otros pueblos
 */
public record Style(List<String> town, List<String> suburbs, String temple, String barracks, Block plaza, Block street, Block worn,
        Block fence, Block foundation, Block stake, Block marker, Block planks, Block wall, Block wornWall, Block brokenWall, Map<Block, Block> paint) {

    private Style(List<String> town, List<String> suburbs, String temple, String barracks, Block plaza, Block street, Block worn,
            Block fence, Block foundation, Block stake, Block marker, Block planks, Block wall, Block wornWall, Block brokenWall) {
        this(town, suburbs, temple, barracks, plaza, street, worn, fence, foundation, stake, marker, planks, wall, wornWall, brokenWall, Map.of());
    }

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

    private static final Style RAIDERS = new Style(with(houses("plains", "small_house_", 1, 2, 5, 6, 7, 8), "pillager_outpost/feature_tent1"),
            with(houses("plains", "small_house_", 1, 2, 3, 5), "pillager_outpost/feature_tent1", "pillager_outpost/feature_tent2", "pillager_outpost/feature_tent2"),
            "village/plains/houses/plains_temple_3", "village/plains/houses/plains_weaponsmith_1",
            Blocks.COBBLED_DEEPSLATE, Blocks.COARSE_DIRT, Blocks.ROOTED_DIRT, Blocks.DARK_OAK_FENCE, Blocks.COBBLESTONE,
            Blocks.DARK_OAK_LOG, Blocks.DARK_OAK_FENCE, Blocks.DARK_OAK_PLANKS,
            Blocks.DEEPSLATE_BRICKS, Blocks.CRACKED_DEEPSLATE_BRICKS, Blocks.COBBLED_DEEPSLATE, Map.ofEntries(
                    Map.entry(Blocks.OAK_LOG, Blocks.DARK_OAK_LOG), Map.entry(Blocks.STRIPPED_OAK_LOG, Blocks.STRIPPED_DARK_OAK_LOG),
                    Map.entry(Blocks.OAK_WOOD, Blocks.DARK_OAK_WOOD), Map.entry(Blocks.STRIPPED_OAK_WOOD, Blocks.STRIPPED_DARK_OAK_WOOD),
                    Map.entry(Blocks.OAK_PLANKS, Blocks.BIRCH_PLANKS), Map.entry(Blocks.OAK_STAIRS, Blocks.DARK_OAK_STAIRS),
                    Map.entry(Blocks.OAK_SLAB, Blocks.DARK_OAK_SLAB), Map.entry(Blocks.OAK_DOOR, Blocks.DARK_OAK_DOOR),
                    Map.entry(Blocks.OAK_FENCE, Blocks.DARK_OAK_FENCE), Map.entry(Blocks.OAK_TRAPDOOR, Blocks.DARK_OAK_TRAPDOOR),
                    Map.entry(Blocks.OAK_PRESSURE_PLATE, Blocks.DARK_OAK_PRESSURE_PLATE), Map.entry(Blocks.WHITE_TERRACOTTA, Blocks.LIGHT_GRAY_TERRACOTTA),
                    Map.entry(Blocks.YELLOW_WOOL, Blocks.GRAY_WOOL), Map.entry(Blocks.WHITE_WOOL, Blocks.WHITE_WOOL)));

    /** Casas de adobe del desierto, levantadas con piedra negra y remates de oro. */
    private static final Style PIGLINS = new Style(houses("desert", "small_house_", 1, 2, 3, 4, 6, 7), houses("desert", "small_house_", 2, 4, 5, 6, 7, 8),
            "village/desert/houses/desert_temple_2", "village/desert/houses/desert_weaponsmith_1",
            Blocks.GOLD_BLOCK, Blocks.CRIMSON_PLANKS, Blocks.NETHER_WART_BLOCK, Blocks.CRIMSON_FENCE, Blocks.BLACKSTONE,
            Blocks.CRIMSON_STEM, Blocks.CRIMSON_FENCE, Blocks.CRIMSON_PLANKS,
            Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.GILDED_BLACKSTONE, Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS, Map.ofEntries(
                    Map.entry(Blocks.SMOOTH_SANDSTONE, Blocks.POLISHED_BLACKSTONE_BRICKS), Map.entry(Blocks.CUT_SANDSTONE, Blocks.CRIMSON_PLANKS),
                    Map.entry(Blocks.SMOOTH_SANDSTONE_STAIRS, Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS),
                    Map.entry(Blocks.SMOOTH_SANDSTONE_SLAB, Blocks.CRIMSON_SLAB), Map.entry(Blocks.SANDSTONE_SLAB, Blocks.CRIMSON_SLAB),
                    Map.entry(Blocks.SANDSTONE_WALL, Blocks.POLISHED_BLACKSTONE_BRICK_WALL), Map.entry(Blocks.SANDSTONE, Blocks.BLACKSTONE),
                    Map.entry(Blocks.SANDSTONE_STAIRS, Blocks.BLACKSTONE_STAIRS), Map.entry(Blocks.CHISELED_SANDSTONE, Blocks.CHISELED_POLISHED_BLACKSTONE),
                    Map.entry(Blocks.TERRACOTTA, Blocks.GOLD_BLOCK), Map.entry(Blocks.JUNGLE_DOOR, Blocks.CRIMSON_DOOR),
                    Map.entry(Blocks.JUNGLE_BUTTON, Blocks.CRIMSON_BUTTON), Map.entry(Blocks.POTTED_CACTUS, Blocks.POTTED_CRIMSON_FUNGUS),
                    Map.entry(Blocks.POTTED_DEAD_BUSH, Blocks.POTTED_CRIMSON_ROOTS), Map.entry(Blocks.CACTUS, Blocks.GOLD_BLOCK),
                    Map.entry(Blocks.LIME_GLAZED_TERRACOTTA, Blocks.RED_GLAZED_TERRACOTTA), Map.entry(Blocks.COBBLESTONE, Blocks.GILDED_BLACKSTONE),
                    Map.entry(Blocks.WALL_TORCH, Blocks.SOUL_WALL_TORCH), Map.entry(Blocks.TORCH, Blocks.SOUL_TORCH)));

    /** Las mismas casas de adobe, de piedra del End y purpura. */
    private static final Style ENDERMEN = new Style(houses("desert", "small_house_", 1, 3, 4, 5, 6, 8), houses("desert", "small_house_", 1, 2, 3, 4, 6, 8),
            "village/desert/houses/desert_temple_1", "village/desert/houses/desert_armorer_1",
            Blocks.MAGENTA_GLAZED_TERRACOTTA, Blocks.PURPUR_BLOCK, Blocks.END_STONE_BRICKS, Blocks.NETHER_BRICK_FENCE, Blocks.OBSIDIAN,
            Blocks.PURPUR_PILLAR, Blocks.NETHER_BRICK_FENCE, Blocks.PURPUR_BLOCK,
            Blocks.END_STONE_BRICKS, Blocks.END_STONE, Blocks.SANDSTONE, Map.ofEntries(
                    Map.entry(Blocks.SMOOTH_SANDSTONE, Blocks.END_STONE_BRICKS), Map.entry(Blocks.CUT_SANDSTONE, Blocks.PURPUR_BLOCK),
                    Map.entry(Blocks.SMOOTH_SANDSTONE_STAIRS, Blocks.PURPUR_STAIRS),
                    Map.entry(Blocks.SMOOTH_SANDSTONE_SLAB, Blocks.PURPUR_SLAB), Map.entry(Blocks.SANDSTONE_SLAB, Blocks.PURPUR_SLAB),
                    Map.entry(Blocks.SANDSTONE_WALL, Blocks.END_STONE_BRICK_WALL), Map.entry(Blocks.SANDSTONE, Blocks.END_STONE_BRICKS),
                    Map.entry(Blocks.SANDSTONE_STAIRS, Blocks.END_STONE_BRICK_STAIRS), Map.entry(Blocks.CHISELED_SANDSTONE, Blocks.PURPUR_PILLAR),
                    Map.entry(Blocks.TERRACOTTA, Blocks.MAGENTA_STAINED_GLASS), Map.entry(Blocks.JUNGLE_DOOR, Blocks.WARPED_DOOR),
                    Map.entry(Blocks.JUNGLE_BUTTON, Blocks.WARPED_BUTTON), Map.entry(Blocks.POTTED_CACTUS, Blocks.POTTED_ALLIUM),
                    Map.entry(Blocks.POTTED_DEAD_BUSH, Blocks.POTTED_ALLIUM), Map.entry(Blocks.CACTUS, Blocks.PURPUR_PILLAR),
                    Map.entry(Blocks.LIME_GLAZED_TERRACOTTA, Blocks.PURPLE_GLAZED_TERRACOTTA), Map.entry(Blocks.COBBLESTONE, Blocks.OBSIDIAN),
                    Map.entry(Blocks.WALL_TORCH, Blocks.SOUL_WALL_TORCH), Map.entry(Blocks.TORCH, Blocks.END_ROD)));

    public static Style of(Faction faction) {
        return switch (faction) {
            case SIROCCO -> SIROCCO;
            case BLIZZARD -> BLIZZARD;
            case MEADOW -> MEADOW;
            case SAVANNA -> SAVANNA;
            case TAIGA -> TAIGA;
            case PIGLINS -> PIGLINS;
            case ENDERMEN -> ENDERMEN;
            case NEUTRAL -> MEADOW; // cada una es del estilo de su tierra: ver CityState.kin
            case RAIDERS, BARBARIANS -> RAIDERS; // los barbaros no tienen ni lideres ni ciudades
        };
    }

    /** Un bloque de un edificio prestado, con los materiales propios. */
    BlockState paint(BlockState state) {
        Block own = paint.get(state.getBlock());
        return own == null ? state : own.withPropertiesOf(state);
    }

    private static List<String> with(List<String> houses, String... others) {
        houses.addAll(List.of(others));
        return houses;
    }

    private static List<String> houses(String biome, String kind, int... numbers) {
        List<String> ids = new ArrayList<>();
        Arrays.stream(numbers).forEach(number -> ids.add("village/" + biome + "/houses/" + biome + "_" + kind + number));
        return ids;
    }
}
