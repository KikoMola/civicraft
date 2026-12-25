package io.github.kikomola.civicraft.client.screen;

import java.util.List;
import java.util.function.Consumer;

import io.github.kikomola.civicraft.client.ClientGame;
import io.github.kikomola.civicraft.client.Guise;
import io.github.kikomola.civicraft.core.Tip;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** El recuadro de los consejos, al pie del tablero. Cuales salen y cuando lo decide {@link Tip}. */
final class TipPanel {
    private static final int MOST_WIDTH = 230;
    private static final int LEAST_WIDTH = 100;
    private static final ItemStack LIGHT = new ItemStack(Items.LANTERN);

    private int x;
    private int y;
    private int w;
    private int h;

    /** Abre la enciclopedia por donde lo explica mejor. */
    private final Consumer<ClientGame> more;

    TipPanel(Consumer<ClientGame> more) {
        this.more = more;
    }

    /** @param left  desde donde puede ocupar @param right hasta donde @param bottom donde se apoya */
    void render(GuiGraphics g, Font font, ClientGame game, int left, int right, int bottom, int mouseX, int mouseY) {
        Tip tip = game.tip();
        if (tip == null) {
            w = 0;
            return;
        }
        w = Math.clamp(right - left, LEAST_WIDTH, MOST_WIDTH);
        List<FormattedCharSequence> lines = font.split(Guise.text("civicraft.tip." + tip.id()), w - 16);
        h = 18 + lines.size() * 10 + 16;
        x = (left + right - w) / 2;
        y = bottom - h;
        Ui.panel(g, x, y, w, h);
        g.pose().pushPose();
        g.pose().translate(x + 5, y + 4, 0);
        g.pose().scale(0.75F, 0.75F, 1);
        g.renderItem(LIGHT, 0, 0);
        g.pose().popPose();
        Ui.heading(g, Component.translatable("civicraft.tip.title"), x + 18, y + 7, w - 40);
        for (int i = 0; i < lines.size(); i++) {
            g.drawString(font, lines.get(i), x + 8, y + 20 + i * 10, Ui.PARCHMENT, true);
        }
        boolean closing = overClose(mouseX, mouseY);
        g.drawString(font, "✕", x + w - 14, y + 7, closing ? Ui.GOLD : Ui.MUTED, true);
        Component more = Component.translatable("civicraft.tip.more");
        g.drawString(font, more, x + w - 8 - font.width(more), y + h - 13, overMore(mouseX, mouseY) ? Ui.GOLD : Ui.TEAL, true);
        if (closing) {
            g.renderTooltip(font, Component.translatable("civicraft.tip.close"), mouseX, mouseY);
        }
    }

    boolean contains(double mouseX, double mouseY) {
        return w > 0 && mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
    }

    private boolean overClose(double mouseX, double mouseY) {
        return contains(mouseX, mouseY) && mouseX >= x + w - 18 && mouseY < y + 18;
    }

    private boolean overMore(double mouseX, double mouseY) {
        return contains(mouseX, mouseY) && mouseX >= x + w / 2.0 && mouseY >= y + h - 16;
    }

    /** @return si el clic era para el recuadro */
    boolean click(ClientGame game, double mouseX, double mouseY) {
        Tip tip = game.tip();
        if (tip == null || !contains(mouseX, mouseY)) {
            return false;
        }
        if (overClose(mouseX, mouseY)) {
            game.closeTip();
        } else if (overMore(mouseX, mouseY)) {
            more.accept(game);
        }
        return true;
    }
}
