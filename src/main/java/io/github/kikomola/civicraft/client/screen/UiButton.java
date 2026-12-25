package io.github.kikomola.civicraft.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

/** Boton con el estilo del juego. */
public class UiButton extends AbstractButton {
    public enum Style {
        PRIMARY, NORMAL
    }

    private final Style style;
    private final Runnable action;
    /** Para botones que se quedan pulsados: opcion elegida o activada. */
    private boolean selected;

    public UiButton(int x, int y, int width, int height, Component label, Style style, Runnable action) {
        super(x, y, width, height, label);
        this.style = style;
        this.action = action;
    }

    public void setSelected(boolean selected) {
        this.selected = selected;
    }

    @Override
    public void onPress() {
        action.run();
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        int x = getX();
        int y = getY();
        boolean lit = active && isHoveredOrFocused();
        if (style == Style.PRIMARY) {
            g.fillGradient(x, y, x + width, y + height, lit ? 0xFFF8DC90 : 0xFFD9AE58, lit ? 0xFFD9A849 : 0xFFA67A34);
            Ui.frame(g, x, y, width, height, lit ? 0xFFFFFFFF : 0xFF4A3516);
        } else {
            g.fill(x, y, x + width, y + height, lit ? 0xFF33466A : Ui.INK_LIGHT);
            Ui.frame(g, x, y, width, height, !active ? Ui.BRONZE_DARK : lit || selected ? Ui.GOLD : Ui.BRONZE);
        }
        int color = !active ? 0xFF6E6A60 : style == Style.PRIMARY ? 0xFF20160A : selected ? Ui.GOLD : Ui.PARCHMENT;
        var font = Minecraft.getInstance().font;
        int room = width - 6;
        int length = font.width(getMessage());
        if (length > room) {
            float scale = (float) room / length;
            g.pose().pushPose();
            g.pose().translate(x + 3, y + (height - 8 * scale) / 2, 0);
            g.pose().scale(scale, scale, 1);
            g.drawString(font, getMessage(), 0, 0, color, style != Style.PRIMARY);
            g.pose().popPose();
            return;
        }
        g.drawString(font, getMessage(), x + (width - length) / 2 + (width % 2 == 0 ? 0 : 1), y + (height - 8) / 2, color, style != Style.PRIMARY);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
