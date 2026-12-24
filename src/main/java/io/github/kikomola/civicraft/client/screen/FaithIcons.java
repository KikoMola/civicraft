package io.github.kikomola.civicraft.client.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Simbolo de la fe de cada jugador, que es un objeto del juego. */
final class FaithIcons {
    private static final Item[] ICONS = {Items.BEACON, Items.TOTEM_OF_UNDYING, Items.AMETHYST_SHARD, Items.HEART_OF_THE_SEA,
            Items.SUNFLOWER, Items.BLAZE_POWDER, Items.FLOWERING_AZALEA, Items.BELL};
    static final int SMALL = 10;

    private FaithIcons() {
    }

    static ItemStack of(int player) {
        return new ItemStack(ICONS[player % ICONS.length]);
    }

    /** El simbolo en pequeno, de {@link #SMALL} por {@link #SMALL}. */
    static void small(GuiGraphics g, int player, int x, int y) {
        g.pose().pushPose();
        g.pose().translate(x, y, -148); // los objetos se dibujan 150 por delante y atravesarian los carteles
        g.pose().scale(SMALL / 16F, SMALL / 16F, 1);
        g.renderItem(of(player), 0, 0);
        g.pose().popPose();
    }
}
