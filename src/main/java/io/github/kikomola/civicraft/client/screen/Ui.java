package io.github.kikomola.civicraft.client.screen;

import java.util.List;

import io.github.kikomola.civicraft.client.MapTexture;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Paleta y piezas de dibujo comunes a todas las pantallas. */
final class Ui {
    static final int INK = 0xF0111A2B;
    static final int INK_LIGHT = 0xFF22304A;
    static final int BRONZE = 0xFFB08A4E;
    static final int BRONZE_DARK = 0xFF5E4A2C;
    static final int GOLD = 0xFFF2CF7A;
    static final int PARCHMENT = 0xFFEDE0C0;
    static final int MUTED = 0xFFA9A28E;
    static final int TEAL = 0xFF5CE0C8;

    private Ui() {
    }

    static Font font() {
        return Minecraft.getInstance().font;
    }

    static void frame(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(x, y, x + w, y + 1, color);
        g.fill(x, y + h - 1, x + w, y + h, color);
        g.fill(x, y + 1, x + 1, y + h - 1, color);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
    }

    /** Panel de tinta con doble filete de bronce y remaches en las esquinas. */
    static void panel(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, INK);
        frame(g, x, y, w, h, BRONZE);
        frame(g, x + 2, y + 2, w - 4, h - 4, BRONZE_DARK);
        for (int cx : new int[] {x, x + w - 3}) {
            for (int cy : new int[] {y, y + h - 3}) {
                g.fill(cx, cy, cx + 3, cy + 3, GOLD);
            }
        }
    }

    /** Escala de texto un paso menor que la de la interfaz, para que siga cayendo en pixeles enteros. */
    static float smallTextScale() {
        double gui = Minecraft.getInstance().getWindow().getGuiScale();
        return gui <= 1 ? 1 : (float) ((gui - 1) / gui);
    }

    static void scaled(GuiGraphics g, Component text, float x, float y, float scale, int color) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(font(), text, 0, 0, color, true);
        g.pose().popPose();
    }

    static void heading(GuiGraphics g, Component text, int x, int y, int w) {
        g.drawString(font(), text, x, y, GOLD, true);
        int from = x + font().width(text) + 5;
        if (from < x + w) {
            g.fill(from, y + 4, x + w, y + 5, BRONZE_DARK);
        }
    }

    /** Parrafo ajustado al ancho. @return la Y siguiente */
    static int paragraph(GuiGraphics g, Component text, int x, int y, int w, int color) {
        List<FormattedCharSequence> lines = font().split(text, w);
        for (FormattedCharSequence line : lines) {
            g.drawString(font(), line, x, y, color, false);
            y += 10;
        }
        return y;
    }

    /** Un mapa como los de la partida, enorme y oscurecido, girando despacio como fondo. */
    static void worldBackdrop(GuiGraphics g, MapTexture map, int width, int height) {
        int w = Math.max(width, map.widthFor(height));
        int h = map.heightFor(w);
        double pan = Util.getMillis() % 240_000L / 240_000.0;
        map.draw(g, (width - w) / 2, (height - h) / 2, w, h, pan);
        g.fillGradient(0, 0, width, height, 0xC80A101C, 0xE60A101C);
    }

    /** Cabecera con el titulo y los dos pasos de la creacion. */
    static void header(GuiGraphics g, int width, Component title, int step) {
        g.fill(0, 0, width, 27, 0xE00C1322);
        g.fill(0, 27, width, 28, BRONZE);
        scaled(g, title, 12, 7, 1.6F, PARCHMENT);
        Component first = Component.translatable("civicraft.setup.step.world");
        Component second = Component.translatable("civicraft.setup.step.faction");
        int x = width - 12 - font().width(first) - font().width(second) - 46;
        x = stepMark(g, x, 1, first, step == 1);
        g.fill(x + 3, 13, x + 13, 14, BRONZE_DARK);
        stepMark(g, x + 17, 2, second, step == 2);
    }

    private static int stepMark(GuiGraphics g, int x, int number, Component label, boolean active) {
        g.fill(x, 8, x + 11, 19, active ? GOLD : BRONZE_DARK);
        g.drawString(font(), String.valueOf(number), x + 3, 10, active ? 0xFF1A1206 : MUTED, false);
        g.drawString(font(), label, x + 14, 10, active ? PARCHMENT : MUTED, false);
        return x + 14 + font().width(label);
    }
}
