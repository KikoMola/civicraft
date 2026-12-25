package io.github.kikomola.civicraft.client.screen;

import java.util.ArrayList;
import java.util.List;

import org.lwjgl.glfw.GLFW;

import io.github.kikomola.civicraft.client.ClientGame;
import io.github.kikomola.civicraft.core.GameSetup;
import io.github.kikomola.civicraft.core.Table;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.HttpUtil;
import net.minecraft.world.level.GameType;

/** Quien lleva a cada jugador y a quien se espera. Desde aqui se cambia de sitio y se abre la partida a la red local. */
public class PlayersScreen extends Screen {
    private static final int WIDTH = 360;
    private static final int TOP = 30;
    private static final int ROW = 19;
    private static final int GREEN = 0xFF9BD05A;
    private static final int NAME = 26;
    private static final int FACTION = 146;
    private static final int BUTTON = 84;

    private final List<UiButton> choices = new ArrayList<>();
    private UiButton open;
    private boolean failed;

    public PlayersScreen() {
        super(Component.translatable("civicraft.players.title"));
    }

    @Override
    protected void init() {
        ClientGame game = ClientGame.current();
        if (game == null) {
            return;
        }
        choices.clear();
        for (int player = 0; player < seats(game).size(); player++) {
            int chosen = player;
            UiButton choice = addRenderableWidget(new UiButton(left() + WIDTH - 9 - BUTTON, rowY(player) - 4, BUTTON, 16,
                    Component.translatable("civicraft.players.choose"), UiButton.Style.NORMAL, () -> game.take(chosen)));
            choice.setTooltip(Tooltip.create(Component.translatable("civicraft.players.choose.hint")));
            choices.add(choice);
        }
        open = addRenderableWidget(new UiButton(left(), bottom(game) + 8, 130, 20,
                Component.translatable("civicraft.players.open"), UiButton.Style.PRIMARY, this::openToLan));
        refresh(game);
    }

    private static List<Table.Seat> seats(ClientGame game) {
        return game.table().seats();
    }

    private int left() {
        return (width - WIDTH) / 2;
    }

    private static int rowY(int player) {
        return TOP + 40 + player * ROW;
    }

    private static int bottom(ClientGame game) {
        return rowY(seats(game).size()) + 2;
    }

    /** El propio servidor, si la partida es de este ordenador. */
    private IntegratedServer server() {
        return minecraft.getSingleplayerServer();
    }

    private void refresh(ClientGame game) {
        for (int player = 0; player < choices.size(); player++) {
            choices.get(player).visible = game.canTake(player);
        }
        open.visible = server() != null && !server().isPublished();
    }

    private void openToLan() {
        // Los trucos siguen siendo cosa de quien abre la partida.
        failed = !server().publishServer(GameType.SPECTATOR, false, HttpUtil.getAvailablePort());
        minecraft.updateTitle();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fillGradient(0, 0, width, height, 0xD80A101C, 0xEC0A101C);
        ClientGame game = ClientGame.current();
        if (game != null) {
            renderSeats(g, game);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        ClientGame game = ClientGame.current();
        if (game == null) {
            return;
        }
        refresh(game);
        super.render(g, mouseX, mouseY, partialTick);
        g.fill(0, 0, width, 20, 0xE00C1322);
        g.fill(0, 20, width, 21, Ui.BRONZE);
        g.drawString(font, title, 10, 6, Ui.GOLD, true);
        Component turn = Component.translatable("civicraft.board.turn", game.state().turn());
        g.drawString(font, turn, width - 10 - font.width(turn), 6, Ui.PARCHMENT, true);
        Component hint = Component.translatable("civicraft.victory.hint");
        g.drawString(font, hint, (width - font.width(hint)) / 2, height - 13, Ui.MUTED, true);
        renderInvitation(g, game);
    }

    private void renderSeats(GuiGraphics g, ClientGame game) {
        int x = left();
        Ui.panel(g, x, TOP, WIDTH, bottom(game) - TOP);
        Ui.scaled(g, Component.translatable("civicraft.players.rule"), x + 9, TOP + 9, 1, Ui.PARCHMENT);
        g.fill(x + 9, TOP + 23, x + WIDTH - 9, TOP + 24, Ui.BRONZE_DARK);
        for (int player = 0; player < seats(game).size(); player++) {
            Table.Seat seat = seats(game).get(player);
            int y = rowY(player);
            boolean own = player == game.viewer();
            boolean alive = game.race().isAlive(player);
            if (own) {
                g.fill(x + 5, y - 5, x + WIDTH - 5, y + 13, Ui.INK_LIGHT);
            }
            g.fill(x + 9, y - 1, x + 19, y + 9, 0xFF000000 | GameSetup.playerColor(player));
            Ui.frame(g, x + 9, y - 1, 10, 10, own ? Ui.GOLD : 0xFF10131A);
            g.drawString(font, Ui.fit(seat.isFree() ? Component.translatable("civicraft.board.rival", player + 1) : game.playerName(player), FACTION - NAME - 6), x + NAME, y,
                    own ? Ui.GOLD : seat.isFree() || !seat.present() ? Ui.MUTED : Ui.PARCHMENT, true);
            g.drawString(font, Component.translatable("civicraft.faction." + game.faction(player).id() + ".short"), x + FACTION, y,
                    0xFF000000 | game.faction(player).accentColor, true);
            if (!game.canTake(player)) {
                String status = !alive ? "fallen" : seat.isFree() ? "free" : !seat.present() ? "away" : seat.ready() ? "ready" : "playing";
                Component text = status.equals("free")
                        ? Component.translatable("civicraft.players.free", Component.translatable("civicraft.skill." + game.board().setup().rivals().id()))
                        : Component.translatable("civicraft.players." + status);
                g.drawString(font, text, x + WIDTH - 10 - font.width(text), y,
                        status.equals("ready") ? GREEN : status.equals("playing") ? Ui.PARCHMENT : Ui.MUTED, true);
            }
        }
    }

    /** Como puede entrar alguien mas. */
    private void renderInvitation(GuiGraphics g, ClientGame game) {
        int y = bottom(game) + 8;
        if (server() == null) {
            return;
        }
        if (server().isPublished()) {
            Ui.paragraph(g, Component.translatable("civicraft.players.opened", String.valueOf(server().getPort())), left() + 2, y, WIDTH - 4, Ui.TEAL);
        } else {
            Ui.paragraph(g, Component.translatable(failed ? "civicraft.players.open.failed" : "civicraft.players.open.hint"),
                    left() + 138, y + 1, WIDTH - 138, failed ? 0xFFE08A7A : Ui.MUTED);
        }
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (key == GLFW.GLFW_KEY_P) {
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
