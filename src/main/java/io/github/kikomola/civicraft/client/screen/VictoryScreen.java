package io.github.kikomola.civicraft.client.screen;

import java.util.List;

import org.lwjgl.glfw.GLFW;

import io.github.kikomola.civicraft.client.ClientGame;
import io.github.kikomola.civicraft.core.City;
import io.github.kikomola.civicraft.core.GameSetup;
import io.github.kikomola.civicraft.core.Race;
import io.github.kikomola.civicraft.core.Victory;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Que hace falta para ganar y como va cada jugador: una columna por tipo de victoria. */
public class VictoryScreen extends Screen {
    private static final int MARGIN = 10;
    private static final int TOP = 30;
    private static final int BOTTOM = 20;
    private static final int ROW = 13;
    private static final int GREEN = 0xFF9BD05A;
    private static final int RED = 0xFFE08A7A;
    private static final Item[] STEPS = {Items.ENCHANTED_BOOK, Items.END_PORTAL_FRAME, Items.ENDER_EYE, Items.DRAGON_HEAD};

    public VictoryScreen() {
        super(Component.translatable("civicraft.victory.title"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fillGradient(0, 0, width, height, 0xD80A101C, 0xEC0A101C);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        ClientGame game = ClientGame.current();
        if (game == null) {
            return;
        }
        g.fill(0, 0, width, 20, 0xE00C1322);
        g.fill(0, 20, width, 21, Ui.BRONZE);
        g.drawString(font, title, 10, 6, Ui.GOLD, true);
        Component turn = Component.translatable("civicraft.board.turn", game.state().turn());
        g.drawString(font, turn, width - 10 - font.width(turn), 6, Ui.PARCHMENT, true);
        Victory[] all = Victory.values();
        int w = Math.min(260, (width - MARGIN * (all.length + 1)) / all.length);
        int x = (width - w * all.length - MARGIN * (all.length - 1)) / 2;
        for (Victory victory : all) {
            int h = height - TOP - BOTTOM;
            Ui.panel(g, x, TOP, w, h);
            g.renderItem(new ItemStack(icon(victory)), x + 8, TOP + 7);
            Ui.heading(g, name(victory), x + 29, TOP + 11, w - 38);
            int y = Ui.paragraph(g, Component.translatable("civicraft.victory." + victory.id() + ".desc"), x + 9, TOP + 29, w - 18, Ui.PARCHMENT) + 6;
            switch (victory) {
                case MILITARY -> renderCapitals(g, game, x + 9, y, w - 18);
                case SCIENTIFIC -> renderExpedition(g, game, x + 9, y, w - 18);
            }
            x += w + MARGIN;
        }
        Component hint = Component.translatable("civicraft.victory.hint");
        g.drawString(font, hint, (width - font.width(hint)) / 2, height - 13, Ui.MUTED, true);
    }

    /** De quien es cada capital, por lo que sabe quien mira. */
    private void renderCapitals(GuiGraphics g, ClientGame game, int x, int y, int w) {
        List<Race.Standing> standings = game.race().standings();
        for (int player = 0; player < standings.size(); player++) {
            Race.Standing standing = standings.get(player);
            City capital = game.state().cityAt(standing.capital());
            playerName(g, game, player, x, y, standing.alive());
            Component status;
            int color = Ui.MUTED;
            if (capital == null) {
                status = Component.translatable(!standing.alive() ? "civicraft.victory.fallen"
                        : player == game.viewer() ? "civicraft.victory.unfounded" : "civicraft.victory.unknown");
                color = standing.alive() ? Ui.MUTED : GREEN;
            } else {
                status = game.cityName(capital);
                color = capital.owner() == game.viewer() ? GREEN : player == game.viewer() ? RED : Ui.PARCHMENT;
                int right = x + w;
                // A quien pertenece ahora, si no es de quien la fundo.
                if (capital.owner() != player) {
                    g.fill(right - 8, y, right, y + 8, 0xFF000000 | GameSetup.playerColor(capital.owner()));
                    right -= 12;
                }
                Ui.crown(g, right - font.width(status) - Ui.CROWN_WIDTH - 4, y, color);
                g.drawString(font, status, right - font.width(status), y, color, true);
                y += ROW;
                continue;
            }
            g.drawString(font, status, x + w - font.width(status), y, color, true);
            y += ROW;
        }
    }

    /** Pasos de la expedicion: los propios con su nombre y, debajo, los de todos. */
    private void renderExpedition(GuiGraphics g, ClientGame game, int x, int y, int w) {
        List<Race.Standing> standings = game.race().standings();
        int own = game.viewer() < 0 ? 0 : standings.get(game.viewer()).steps();
        for (int step = 0; step < Victory.STEPS; step++) {
            boolean done = step < own;
            g.pose().pushPose();
            g.pose().translate(x, y - 2, 0);
            g.pose().scale(0.75F, 0.75F, 1);
            g.renderItem(new ItemStack(STEPS[step]), 0, 0);
            g.pose().popPose();
            g.drawString(font, Component.translatable("civicraft.victory.step." + (step + 1)), x + 17, y,
                    done ? GREEN : step == own ? Ui.PARCHMENT : Ui.MUTED, true);
            if (done) {
                g.drawString(font, "✔", x + w - 8, y, GREEN, true);
            }
            y += ROW;
        }
        g.fill(x, y + 1, x + w, y + 2, Ui.BRONZE_DARK);
        y += 8;
        for (int player = 0; player < standings.size(); player++) {
            Race.Standing standing = standings.get(player);
            playerName(g, game, player, x, y, standing.alive());
            for (int step = 0; step < Victory.STEPS; step++) {
                int px = x + w - (Victory.STEPS - step) * 12 + 2;
                g.fill(px, y, px + 10, y + 8, step < standing.steps() ? Ui.TEAL : 0xFF0A101C);
                Ui.frame(g, px, y, 10, 8, step < standing.steps() ? Ui.TEAL : Ui.BRONZE_DARK);
            }
            y += ROW;
        }
    }

    private void playerName(GuiGraphics g, ClientGame game, int player, int x, int y, boolean alive) {
        g.fill(x, y, x + 8, y + 8, 0xFF000000 | GameSetup.playerColor(player));
        Component name = player == game.viewer() ? Component.translatable("civicraft.victory.you")
                : Component.translatable("civicraft.faction.rival", player + 1,
                        Component.translatable("civicraft.faction." + game.faction(player).id() + ".short"));
        g.drawString(font, alive ? name : name.copy().withStyle(style -> style.withStrikethrough(true)), x + 12, y,
                !alive ? Ui.MUTED : player == game.viewer() ? Ui.GOLD : Ui.PARCHMENT, true);
    }

    static Component name(Victory victory) {
        return Component.translatable("civicraft.victory." + victory.id());
    }

    static Item icon(Victory victory) {
        return switch (victory) {
            case MILITARY -> Items.IRON_SWORD;
            case SCIENTIFIC -> Items.ENDER_EYE;
        };
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (key == GLFW.GLFW_KEY_V) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scanCode, modifiers);
    }

    @Override
    public void onClose() {
        ClientGame game = ClientGame.current();
        if (game != null) {
            game.touch();
        }
        minecraft.setScreen(new BoardScreen());
    }
}
