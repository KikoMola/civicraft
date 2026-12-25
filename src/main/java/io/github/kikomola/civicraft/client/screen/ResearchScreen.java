package io.github.kikomola.civicraft.client.screen;

import java.util.ArrayList;
import java.util.List;

import io.github.kikomola.civicraft.client.ClientGame;
import io.github.kikomola.civicraft.client.Guise;
import io.github.kikomola.civicraft.core.Eureka;
import io.github.kikomola.civicraft.core.Faction;
import io.github.kikomola.civicraft.core.Improvement;
import io.github.kikomola.civicraft.core.Project;
import io.github.kikomola.civicraft.core.Study;
import io.github.kikomola.civicraft.core.Technology;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** El arbol de tecnologias. */
public class ResearchScreen extends TreeScreen<Technology> {
    static final ItemStack SCIENCE = new ItemStack(Items.BOOK);
    private static final int FLAME = 0xF2A33A;

    public ResearchScreen() {
        super(Tabs.SCIENCE, "civicraft.research", Technology.ERAS, Technology.ROWS, Ui.TEAL, SCIENCE);
    }

    @Override
    List<Technology> topics() {
        return Technology.of(Guise.world());
    }

    @Override
    Study<Technology> study(ClientGame game) {
        return game.research();
    }

    @Override
    int income(ClientGame game) {
        return game.science();
    }

    @Override
    void learn(ClientGame game, Technology technology, boolean append) {
        game.study(technology, append);
    }

    @Override
    Component nameOf(Technology technology) {
        return name(technology);
    }

    @Override
    Component description(Technology technology) {
        return Guise.text("civicraft.technology." + technology.id() + ".desc");
    }

    @Override
    ItemStack iconOf(Technology technology) {
        return icon(technology);
    }

    @Override
    List<ItemStack> unlocks(Technology technology, Faction faction) {
        List<ItemStack> icons = new ArrayList<>();
        available(technology.projects).forEach(project -> icons.add(new ItemStack(CityPanel.icon(project, faction))));
        technology.improvements.forEach(kind -> icons.add(new ItemStack(icon(kind))));
        return icons;
    }

    @Override
    List<Component> gains(ClientGame game, Technology technology, Faction faction) {
        List<Component> lines = new ArrayList<>(projects(game, technology.projects, faction));
        technology.improvements.forEach(kind -> lines.add(Component.translatable("civicraft.research.improvement", ClientGame.improvementName(kind))));
        return lines;
    }

    static List<Component> projects(ClientGame game, List<Project> projects, Faction faction) {
        return available(projects).stream().<Component>map(project -> Component.translatable("civicraft.research.project", game.projectName(project, faction))).toList();
    }

    /** Los proyectos que sirven de algo en el mundo de la partida. */
    static List<Project> available(List<Project> projects) {
        return projects.stream().filter(project -> !project.isNaval() || Guise.world().hasSeas()).toList();
    }

    /** Lo que la abarata y cuanto lleva hecho quien mira. */
    @Override
    Component spark(ClientGame game, Study<Technology> study, Technology technology) {
        MutableComponent text = spark(technology).copy();
        if (study.isSparked(technology)) {
            return Component.literal("✔ ").append(text).withColor(GREEN & 0xFFFFFF);
        }
        Eureka eureka = Eureka.of(technology, game.state(), game.viewer(), game.board().map());
        if (eureka.need() > 1) {
            text.append(" ").append(Component.translatable("civicraft.research.spark.progress", Math.min(eureka.have(), eureka.need()), eureka.need()));
        }
        return text.withColor(FLAME);
    }

    static Component spark(Technology technology) {
        return Component.translatable("civicraft.research.spark", Eureka.DISCOUNT, Guise.text("civicraft.technology." + technology.id() + ".spark"));
    }

    static Component name(Technology technology) {
        return ClientGame.technologyName(technology);
    }

    static ItemStack icon(Technology technology) {
        Item item = switch (technology) {
            case FISHING -> Items.FISHING_ROD;
            case POTTERY -> Items.DECORATED_POT;
            case HUSBANDRY -> Items.LEAD;
            case MINING -> Items.STONE_PICKAXE;
            case DRILL -> Items.SHIELD;
            case ARCHERY -> Items.BOW;
            case HERBALISM -> Items.POPPY;
            case TRIAL_CHAMBERS -> Items.TRIAL_KEY;
            case INVOCATION -> Items.TOTEM_OF_UNDYING;
            case CARTOGRAPHY -> Items.SPYGLASS;
            case CARPENTRY -> Items.IRON_AXE;
            case WRITING -> Items.WRITABLE_BOOK;
            case TRADE -> Items.EMERALD;
            case IRRIGATION -> Items.WATER_BUCKET;
            case MASONRY -> Items.STONECUTTER;
            case SMELTING -> Items.BLAST_FURNACE;
            case MONUMENTS -> Items.SEA_LANTERN;
            case BREWING -> Items.BREWING_STAND;
            case TAMING -> Items.SADDLE;
            case REDSTONE -> Items.REDSTONE;
            case RESONANCE -> Items.ECHO_SHARD;
            case CAMPFIRES -> Items.CAMPFIRE;
            case TEACHING -> Items.KNOWLEDGE_BOOK;
            case ENCHANTING -> Items.LAPIS_LAZULI;
            case ASTRONOMY -> Items.AMETHYST_SHARD;
            case COINAGE -> Items.GOLD_NUGGET;
            case BANKING -> Items.GOLD_INGOT;
            case BAZAARS -> Items.CHEST_MINECART;
            case BLAST_FURNACES -> Items.LAVA_BUCKET;
            case AUTOMATION -> Items.CRAFTER;
            case TRAILS -> Items.LEATHER_BOOTS;
            case MILLING -> Items.WHEAT;
            case LIGHTHOUSES -> Items.LANTERN;
            case FORTIFICATION -> Items.CHISELED_STONE_BRICKS;
            case DRY_DOCKS -> Items.CHAIN;
            case GREENHOUSES -> Items.LIGHT_BLUE_STAINED_GLASS;
            case FORESTRY -> Items.IRON_AXE;
            case RAILWAYS -> Items.RAIL;
            case RITES -> Items.CANDLE;
            case ARMOR -> Items.CHAINMAIL_CHESTPLATE;
            case FORGING -> Items.ANVIL;
            case BREEDING -> Items.GOLDEN_CARROT;
            case PRINTING -> Items.BOOKSHELF;
            case DIAMOND -> Items.DIAMOND_CHESTPLATE;
            case CONDUITS -> Items.CONDUIT;
            case BONE_MEAL -> Items.BONE_MEAL;
            case STAR_CHARTS -> Items.FILLED_MAP;
            case ENDER_CHESTS -> Items.ENDER_CHEST;
            case NETHERITE -> Items.NETHERITE_CHESTPLATE;
            case SOUL_RITES -> Items.SOUL_LANTERN;
            case END_CRYSTALS -> Items.END_CRYSTAL;
            case STRONGHOLDS -> Items.MOSSY_STONE_BRICKS;
            case ENDER_EYES -> Items.ENDER_EYE;
            case THE_END -> Items.DRAGON_HEAD;
        };
        return new ItemStack(item);
    }

    static Item icon(Improvement.Kind kind) {
        return switch (kind) {
            case FARM -> Items.WHEAT;
            case MINE -> Items.RAW_IRON;
            case PASTURE -> Items.PORKCHOP;
            case PLATFORM -> Items.COD;
            case SAWMILL -> Items.STONECUTTER;
        };
    }
}
