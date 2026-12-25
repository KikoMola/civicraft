package io.github.kikomola.civicraft.client.screen;

import java.util.function.Supplier;

import org.lwjgl.glfw.GLFW;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/** Las tres pantallas en las que un pueblo decide su rumbo, con sus pestanas en la cabecera. */
enum Tabs {
    SCIENCE("civicraft.research.title", GLFW.GLFW_KEY_I, ResearchScreen::new),
    CULTURE("civicraft.culture.title", GLFW.GLFW_KEY_O, IdeaScreen::new),
    GOVERNMENT("civicraft.government.title", GLFW.GLFW_KEY_L, GovernmentScreen::new);

    static final int HEIGHT = 20;
    private static final int LEFT = 6;
    private static final int PADDING = 8;

    private final String title;
    /** La tecla que la abre, y que la cierra si ya esta abierta. */
    final int key;
    private final Supplier<Screen> screen;

    Tabs(String title, int key, Supplier<Screen> screen) {
        this.title = title;
        this.key = key;
        this.screen = screen;
    }

    Component title() {
        return Component.translatable(title);
    }

    private int left(Font font) {
        int x = LEFT;
        for (Tabs tab : values()) {
            if (tab == this) {
                break;
            }
            x += font.width(tab.title()) + 2 * PADDING;
        }
        return x;
    }

    /** Donde acaba la ultima. */
    static int width(Font font) {
        return GOVERNMENT.left(font) + font.width(GOVERNMENT.title()) + 2 * PADDING;
    }

    private boolean contains(Font font, double x, double y) {
        return y >= 0 && y < HEIGHT && x >= left(font) && x < left(font) + font.width(title()) + 2 * PADDING;
    }

    /** El fondo de la pantalla y su cabecera. */
    static void background(GuiGraphics g, int width, int height) {
        g.fillGradient(0, 0, width, height, 0xD80A101C, 0xEC0A101C);
        g.fill(0, 0, width, HEIGHT, 0xE00C1322);
        g.fill(0, HEIGHT, width, HEIGHT + 1, Ui.BRONZE);
    }

    static void render(GuiGraphics g, Font font, Tabs open, int mouseX, int mouseY) {
        for (Tabs tab : values()) {
            int x = tab.left(font);
            int w = font.width(tab.title()) + 2 * PADDING;
            boolean lit = tab.contains(font, mouseX, mouseY);
            if (tab == open) {
                g.fill(x, 0, x + w, HEIGHT, 0xFF22304A);
                g.fill(x, HEIGHT - 1, x + w, HEIGHT + 1, Ui.GOLD);
            }
            g.drawString(font, tab.title(), x + PADDING, 6, tab == open ? Ui.GOLD : lit ? Ui.PARCHMENT : Ui.MUTED, true);
        }
    }

    /** @return si el clic era para otra pestana */
    static boolean click(Font font, Tabs open, double x, double y) {
        for (Tabs tab : values()) {
            if (tab != open && tab.contains(font, x, y)) {
                tab.open();
                return true;
            }
        }
        return false;
    }

    /** @return si la tecla era para otra pestana */
    static boolean press(Tabs open, int key) {
        for (Tabs tab : values()) {
            if (tab != open && tab.key == key) {
                tab.open();
                return true;
            }
        }
        return false;
    }

    private void open() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1));
        Minecraft.getInstance().setScreen(screen.get());
    }
}
