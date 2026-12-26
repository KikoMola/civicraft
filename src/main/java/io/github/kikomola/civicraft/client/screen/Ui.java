package io.github.kikomola.civicraft.client.screen;

import java.util.List;

import io.github.kikomola.civicraft.client.MapTexture;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

/** Paleta y piezas de dibujo comunes a todas las pantallas. */
final class Ui {
    private static final ResourceLocation STARS = ResourceLocation.withDefaultNamespace("textures/entity/end_portal.png");
    static final int INK = 0xF0111A2B;
    static final int INK_LIGHT = 0xFF22304A;
    static final int BRONZE = 0xFFB08A4E;
    static final int BRONZE_DARK = 0xFF5E4A2C;
    static final int GOLD = 0xFFF2CF7A;
    static final int PARCHMENT = 0xFFEDE0C0;
    static final int MUTED = 0xFFA9A28E;
    static final int TEAL = 0xFF5CE0C8;
    static final int EMERALD = 0xFF41E07A;
    static final int VIOLET = 0xFFD89BF0;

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

    static final int CROWN_WIDTH = 9;
    private static final String[] CROWN = {"#   #   #", "#   #   #", "## ### ##", "#########", "#########", "         ", "#########"};

    /** Corona de las capitales, de 9 por 7. */
    static void crown(GuiGraphics g, int x, int y, int color) {
        for (int row = 0; row < CROWN.length; row++) {
            for (int col = 0; col < CROWN_WIDTH; col++) {
                if (CROWN[row].charAt(col) == '#') {
                    g.fill(x + col + 1, y + row + 1, x + col + 2, y + row + 2, 0xFF10131A);
                }
            }
        }
        for (int row = 0; row < CROWN.length; row++) {
            for (int col = 0; col < CROWN_WIDTH; col++) {
                if (CROWN[row].charAt(col) == '#') {
                    g.fill(x + col, y + row, x + col + 1, y + row + 1, color);
                }
            }
        }
    }

    /** Dos cabezas y sus hombros, de 12 por 9. */
    static void people(GuiGraphics g, int x, int y, int color) {
        for (int pass = 0; pass < 2; pass++) {
            int c = pass == 0 ? 0xFF10131A : color;
            int at = 1 - pass;
            g.fill(x + 1 + at, y + at, x + 5 + at, y + 4 + at, c);
            g.fill(x + at, y + 5 + at, x + 6 + at, y + 9 + at, c);
            g.fill(x + 8 + at, y + 1 + at, x + 11 + at, y + 4 + at, c);
            g.fill(x + 7 + at, y + 5 + at, x + 12 + at, y + 9 + at, c);
        }
    }

    /** El texto, recortado con puntos suspensivos si no cabe. */
    static Component fit(Component text, int w) {
        if (font().width(text) <= w) {
            return text;
        }
        return Component.literal(font().plainSubstrByWidth(text.getString(), w - font().width("…")) + "…");
    }

    /** El vacio estrellado de los portales del End, que se mueve despacio. */
    static void stars(GuiGraphics g, int x, int y, int w, int h, float light) {
        int drift = (int) (Util.getMillis() / 90 % 256);
        g.setColor(light * 0.55F, light * 0.75F, light, 1);
        g.enableScissor(x, y, x + w, y + h);
        for (int tx = x - drift; tx < x + w; tx += 256) {
            for (int ty = y; ty < y + h; ty += 256) {
                g.blit(STARS, tx, ty, 0, 0, 256, 256, 256, 256);
            }
        }
        g.disableScissor();
        g.setColor(1, 1, 1, 1);
    }

    /** Un objeto a otro tamano. */
    static void item(GuiGraphics g, ItemStack stack, float x, float y, float size) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(size / 16, size / 16, 1);
        g.renderItem(stack, 0, 0);
        g.pose().popPose();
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
