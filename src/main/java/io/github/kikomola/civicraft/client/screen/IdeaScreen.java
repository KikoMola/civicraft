package io.github.kikomola.civicraft.client.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import javax.annotation.Nullable;

import io.github.kikomola.civicraft.client.ClientGame;
import io.github.kikomola.civicraft.core.Article;
import io.github.kikomola.civicraft.core.Bond;
import io.github.kikomola.civicraft.core.Faction;
import io.github.kikomola.civicraft.core.Government;
import io.github.kikomola.civicraft.core.Idea;
import io.github.kikomola.civicraft.core.Policy;
import io.github.kikomola.civicraft.core.Study;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** El arbol de ideas, que avanza con la cultura. */
public class IdeaScreen extends TreeScreen<Idea> {
    static final ItemStack CULTURE = new ItemStack(Items.MUSIC_DISC_CAT);

    public IdeaScreen() {
        super(Tabs.CULTURE, "civicraft.culture", Idea.ERAS, Idea.ROWS, Ui.VIOLET, CULTURE);
    }

    @Override
    List<Idea> topics() {
        return List.of(Idea.values());
    }

    @Override
    Study<Idea> study(ClientGame game) {
        return game.culture().study();
    }

    @Override
    int income(ClientGame game) {
        return game.cultureIncome();
    }

    @Override
    void learn(ClientGame game, Idea idea, boolean append) {
        game.ponder(idea, append);
    }

    @Override
    Component nameOf(Idea idea) {
        return ClientGame.ideaName(idea);
    }

    @Override
    Component description(Idea idea) {
        return description(idea.id());
    }

    static Component description(String idea) {
        return Component.translatable("civicraft.idea." + idea + ".desc");
    }

    @Override
    ItemStack iconOf(Idea idea) {
        return icon(idea);
    }

    @Override
    List<ItemStack> unlocks(Idea idea, Faction faction) {
        List<ItemStack> icons = new ArrayList<>();
        ResearchScreen.available(idea.projects).forEach(project -> icons.add(new ItemStack(CityPanel.icon(project, faction))));
        idea.governments().forEach(government -> icons.add(GovernmentScreen.icon(government)));
        idea.policies().forEach(policy -> icons.add(GovernmentScreen.icon(policy)));
        articles(idea).forEach(kind -> icons.add(DealScreen.icon(new Article(kind, 0))));
        if (idea == Bond.Kind.WAR.idea) {
            icons.add(DealScreen.icon(Bond.Kind.WAR));
        }
        return icons;
    }

    @Override
    List<Component> gains(ClientGame game, Idea idea, Faction faction) {
        List<Component> lines = new ArrayList<>(ResearchScreen.projects(game, idea.projects, faction));
        for (Government government : idea.governments()) {
            lines.add(Component.translatable("civicraft.culture.government", GovernmentScreen.name(government)));
        }
        for (Policy policy : idea.policies()) {
            lines.add(Component.translatable("civicraft.culture.policy", GovernmentScreen.name(policy), GovernmentScreen.effect(policy)));
        }
        lines.addAll(deals(idea));
        return lines;
    }

    /** Lo que se puede poner en un trato gracias a una idea. */
    private static Stream<Article.Kind> articles(Idea idea) {
        return Stream.of(Article.Kind.values()).filter(kind -> kind.idea == idea);
    }

    static List<Component> deals(Idea idea) {
        if (idea == Bond.Kind.WAR.idea) {
            return List.of(Component.translatable("civicraft.culture.deal", Component.translatable("civicraft.bond.alliances")));
        }
        return articles(idea).<Component>map(kind -> Component.translatable("civicraft.culture.deal", Component.translatable("civicraft.deal." + kind.id() + ".any"))).toList();
    }

    @Nullable
    @Override
    Component spark(ClientGame game, Study<Idea> study, Idea idea) {
        return null;
    }

    static ItemStack icon(Idea idea) {
        Item item = switch (idea) {
            case VILLAGE_CODE -> Items.OAK_SIGN;
            case BARTER -> Items.SALMON;
            case PATROLS -> Items.TORCH;
            case FIRESIDE_TALES -> Items.CAMPFIRE;
            case FIRST_GOVERNMENTS -> Items.BELL;
            case COLONIZATION -> Items.WHITE_BED;
            case LEVIES -> Items.LEATHER_CHESTPLATE;
            case THEOLOGY -> Items.CANDLE;
            case CENSUS -> Items.WRITABLE_BOOK;
            case GUILDS -> Items.SMITHING_TABLE;
            case MERCENARIES -> Items.CROSSBOW;
            case FESTIVALS -> Items.FIREWORK_ROCKET;
            case NOBILITY -> Items.GOLDEN_CHESTPLATE;
            case URBANISM -> Items.BRICKS;
            case LOGISTICS -> Items.CHEST_MINECART;
            case SECLUSION -> Items.IRON_BARS;
            case KINGDOMS -> Items.GOLDEN_HELMET;
            case FAIRS -> Items.CAKE;
            case SIEGES -> Items.TNT;
            case DRAMA -> Items.PLAYER_HEAD;
            case BUREAUCRACY -> Items.CHISELED_BOOKSHELF;
            case ENLIGHTENMENT -> Items.REDSTONE_LAMP;
            case ROYAL_GUARD -> Items.SHIELD;
            case LITURGY -> Items.ENCHANTED_BOOK;
            case LEGACY -> Items.LODESTONE;
            case END_RACE -> Items.ENDER_PEARL;
            case TOTAL_WAR -> Items.NETHERITE_SWORD;
            case ARCHAEOLOGY -> Items.BRUSH;
        };
        return new ItemStack(item);
    }
}
