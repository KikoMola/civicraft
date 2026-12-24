package io.github.kikomola.civicraft.client.screen;

import org.lwjgl.glfw.GLFW;

import io.github.kikomola.civicraft.client.ClientGame;
import io.github.kikomola.civicraft.client.Diorama;
import io.github.kikomola.civicraft.core.Fusion;
import io.github.kikomola.civicraft.core.GameSetup;
import io.github.kikomola.civicraft.core.Unit;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Que saldria de unir dos unidades, antes de hacerlo: no tiene vuelta atras. */
public class FusionScreen extends Screen {
    private static final int WIDTH = 286;
    private static final int HEIGHT = 158;
    /** Los recuadros de las dos que se unen y el de la que resulta. */
    private static final int SMALL_WIDTH = 46;
    private static final int LARGE = 2;
    private static final int GREEN = 0xFF9BD05A;

    private final int unit;
    private final int partner;

    public FusionScreen(int unit, int partner) {
        super(Component.translatable("civicraft.fusion.title"));
        this.unit = unit;
        this.partner = partner;
    }

    /** Las dos unidades y lo que saldria, o {@code null} si ya no pueden. */
    private Fusion fusion(ClientGame game) {
        return game == null || game.selected() == null || game.selected().id() != unit ? null : game.fusions().stream()
                .filter(option -> option.missing() == null && option.partner().id() == partner).findFirst().orElse(null);
    }

    @Override
    protected void init() {
        int x = (width - WIDTH) / 2;
        int y = (height - HEIGHT) / 2 + HEIGHT - 28;
        addRenderableWidget(new UiButton(x + 10, y, 90, 18, Component.translatable("civicraft.fusion.cancel"),
                UiButton.Style.NORMAL, this::onClose));
        addRenderableWidget(new UiButton(x + WIDTH - 160, y, 150, 18, Component.translatable("civicraft.fusion.confirm"),
                UiButton.Style.PRIMARY, this::confirm));
    }

    private void confirm() {
        ClientGame game = ClientGame.current();
        if (fusion(game) != null) {
            game.merge(unit, partner);
        }
        onClose();
    }

    @Override
    public void tick() {
        ClientGame game = ClientGame.current();
        if (fusion(game) == null) {
            onClose(); // ha cambiado algo mientras se decidia
        } else {
            game.touch();
            game.tick();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            confirm();
            return true;
        }
        return super.keyPressed(key, scanCode, modifiers);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, width, height, 0x900A101C);
        ClientGame game = ClientGame.current();
        Fusion fusion = fusion(game);
        if (fusion == null) {
            return;
        }
        int x = (width - WIDTH) / 2;
        int y = (height - HEIGHT) / 2;
        Unit result = fusion.result();
        Ui.panel(g, x, y, WIDTH, HEIGHT);
        Ui.heading(g, title, x + 10, y + 10, WIDTH - 20);
        portrait(g, game, game.selected(), x + 10, y + 24, 1);
        g.drawString(font, "+", x + 10 + SMALL_WIDTH / 2 - 2, y + 65, Ui.MUTED, true);
        portrait(g, game, fusion.partner(), x + 10, y + 76, 1);
        g.drawString(font, "→", x + 61, y + 65, Ui.GOLD, true);
        portrait(g, game, result, x + 74, y + 28, LARGE);

        int left = x + 74 + 32 * LARGE + 12;
        int room = x + WIDTH - 10 - left;
        Component name = ClientGame.unitName(result);
        Ui.scaled(g, name, left, y + 28, Math.min(1, (float) room / font.width(name)), Ui.GOLD);
        g.drawString(font, Component.translatable(result.type().isRanged() ? "civicraft.unit.stats_ranged" : "civicraft.unit.stats",
                result.health(), game.state().strength(result, result.tile(), game.board().setup(), game.board().map())), left, y + 40, GREEN, true);
        g.drawString(font, Component.translatable("civicraft.fusion.moves", result.type().movement), left, y + 51, Ui.PARCHMENT, true);
        g.pose().pushPose();
        g.pose().translate(left, y + 65, 0);
        float scale = Ui.smallTextScale();
        g.pose().scale(scale, scale, 1);
        Ui.paragraph(g, game.unitDescription(result), 0, 0, (int) (room / scale), Ui.PARCHMENT);
        g.pose().popPose();
        Component warning = Component.translatable("civicraft.fusion.forever");
        Ui.scaled(g, warning, x + (WIDTH - font.width(warning) * scale) / 2, y + HEIGHT - 39, scale, Ui.MUTED);
    }

    private void portrait(GuiGraphics g, ClientGame game, Unit shown, int x, int y, int size) {
        int w = 32 * size;
        int h = 36 * size;
        int left = size == 1 ? x + (SMALL_WIDTH - w) / 2 : x;
        g.fill(left, y, left + w, y + h, Ui.INK_LIGHT);
        Ui.frame(g, left, y, w, h, 0xFF000000 | GameSetup.playerColor(shown.owner()));
        g.enableScissor(left + 1, y + 1, left + w - 1, y + h - 1);
        Diorama.portrait(g, shown, game.faction(shown.owner()), left + 1, y + 1, size, Util.getMillis() % 3_600_000L / 1000F);
        g.disableScissor();
    }

    @Override
    public void onClose() {
        minecraft.setScreen(new BoardScreen());
    }
}
