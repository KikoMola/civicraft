package io.github.kikomola.civicraft.client.screen;

import com.mojang.math.Axis;

import io.github.kikomola.civicraft.client.ClientGame;
import io.github.kikomola.civicraft.client.Guise;
import io.github.kikomola.civicraft.client.Diorama;
import io.github.kikomola.civicraft.client.Look;
import io.github.kikomola.civicraft.core.City;
import io.github.kikomola.civicraft.core.Faction;
import io.github.kikomola.civicraft.core.GameState;
import io.github.kikomola.civicraft.core.Idea;
import io.github.kikomola.civicraft.core.Technology;
import io.github.kikomola.civicraft.core.UnitType;
import io.github.kikomola.civicraft.core.Victory;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/** Final de la partida para quien mira: ha ganado alguien o se ha quedado sin nada. */
public class EndScreen extends Screen {
    private static final int MARGIN = 14;
    private static final int RED = 0xFFE08A7A;
    /** Lo que tarda en aparecer. */
    private static final float FADE_MILLIS = 900;

    private final ClientGame game;
    /** {@code null} si la partida sigue sin este jugador. */
    private final Victory.Outcome outcome;
    private final boolean won;
    /** Cuyo lider sale en escena. */
    private final int star;
    private final long opened = Util.getMillis();
    private boolean announced;

    public EndScreen(ClientGame game) {
        super(title(game));
        this.game = game;
        this.outcome = game.race().outcome();
        this.won = outcome != null && outcome.winner() == game.viewer();
        this.star = outcome != null ? outcome.winner() : Math.max(0, game.viewer());
    }

    private static Component title(ClientGame game) {
        Victory.Outcome outcome = game.race().outcome();
        return outcome != null && (outcome.winner() == game.viewer() || game.viewer() < 0)
                ? Component.translatable("civicraft.end." + outcome.victory().id())
                : Component.translatable("civicraft.end.defeat");
    }

    @Override
    protected void init() {
        if (!announced) {
            announced = true;
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(
                    won ? SoundEvents.UI_TOAST_CHALLENGE_COMPLETE : SoundEvents.WITHER_DEATH, won ? 1 : 0.7F, won ? 1 : 0.4F));
        }
        int x = textX();
        int half = (width - MARGIN - 8 - x - 6) / 2;
        int y = height - MARGIN - 28;
        addRenderableWidget(new UiButton(x, y, half, 20, Component.translatable("civicraft.end.quit"), UiButton.Style.NORMAL, this::quit));
        addRenderableWidget(new UiButton(x + half + 6, y, half, 20,
                Component.translatable(outcome == null ? "civicraft.end.watch" : "civicraft.end.continue"),
                UiButton.Style.PRIMARY, this::onClose));
    }

    private int sceneWidth() {
        return (int) (width * 0.42);
    }

    private int textX() {
        return MARGIN + sceneWidth() + 14;
    }

    private static float seconds() {
        return Util.getMillis() % 3_600_000L / 1000F;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        Ui.worldBackdrop(g, game.minimap(), width, height);
        g.fillGradient(0, 0, width, height, won ? 0x30F2CF7A : 0x50501010, 0x00000000);
        Ui.panel(g, MARGIN, MARGIN, width - 2 * MARGIN, height - 2 * MARGIN);
        renderScene(g, MARGIN + 6, MARGIN + 6, sceneWidth(), height - 2 * MARGIN - 12);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        int x = textX();
        int w = width - MARGIN - 8 - x;
        int y = MARGIN + 12;
        Component kicker = Component.translatable("civicraft.end.turn", outcome == null ? game.state().turn() : outcome.turn());
        g.drawString(font, kicker, x, y, Ui.MUTED, true);
        y += 13;
        int color = won || game.viewer() < 0 ? Ui.GOLD : RED;
        float scale = Math.min(2.5F, (float) w / font.width(title));
        Ui.scaled(g, title, x, y, scale, color);
        y += (int) (9 * scale) + 5;
        g.fill(x, y, x + w, y + 1, Ui.BRONZE);
        y = Ui.paragraph(g, story(), x, y + 8, w, Ui.PARCHMENT) + 8;
        renderNumbers(g, x, y, w);
        // Se abre desde negro.
        float dark = 1 - Math.clamp((Util.getMillis() - opened) / FADE_MILLIS, 0, 1);
        if (dark > 0) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 900);
            g.fill(0, 0, width, height, (int) (dark * 255) << 24);
            g.pose().popPose();
        }
    }

    private Component story() {
        Component winner = Component.translatable("civicraft.faction." + game.faction(star).id());
        if (outcome != null && outcome.victory() == Victory.RELIGIOUS) {
            Component faith = ClientGame.religionName(outcome.winner());
            return won ? Component.translatable("civicraft.end.religious.won", faith)
                    : Component.translatable("civicraft.end.religious.lost", faith, game.playerName(outcome.winner()));
        }
        return outcome == null ? Component.translatable("civicraft.end.eliminated")
                : won ? Guise.text("civicraft.end." + outcome.victory().id() + ".won", winner)
                : Guise.text("civicraft.end." + outcome.victory().id() + ".lost", game.playerName(outcome.winner()), winner);
    }

    /** Lo que deja el imperio de quien mira. */
    private void renderNumbers(GuiGraphics g, int x, int y, int w) {
        int player = game.viewer();
        if (player < 0) {
            return;
        }
        GameState state = game.state();
        long cities = state.cities().stream().filter(city -> city.owner() == player).count();
        int people = state.cities().stream().filter(city -> city.owner() == player).mapToInt(City::population).sum();
        long units = state.units().stream().filter(unit -> unit.owner() == player).count();
        Ui.heading(g, Component.translatable("civicraft.end.empire"), x, y, w);
        y += 14;
        y = number(g, "cities", String.valueOf(cities), x, y, w);
        y = number(g, "population", String.valueOf(people), x, y, w);
        y = number(g, "units", String.valueOf(units), x, y, w);
        y = number(g, "technologies", game.research().known().size() + " / " + Technology.of(game.board().setup().world()).size(), x, y, w);
        number(g, "ideas", game.culture().study().known().size() + " / " + Idea.values().length, x, y, w);
    }

    private int number(GuiGraphics g, String key, String value, int x, int y, int w) {
        g.drawString(font, Component.translatable("civicraft.end." + key), x, y, Ui.MUTED, true);
        g.drawString(font, value, x + w - font.width(value), y, Ui.PARCHMENT, true);
        return y + 12;
    }

    /** El lider del ganador en su tierra. Si ha ganado quien mira, con el sol detras; si llego al End, bajo su cielo. */
    private void renderScene(GuiGraphics g, int x, int y, int w, int h) {
        Faction faction = game.faction(star);
        boolean end = outcome != null && outcome.victory() == Victory.SCIENTIFIC;
        boolean dawn = end && Guise.isEnd(); // quien ya vivia en el End ha salido a ver el sol
        if (dawn) {
            g.fillGradient(x, y, x + w, y + h, 0xFF4F93D8, 0xFFFFD79A);
        } else if (end) {
            Ui.stars(g, x, y, w, h, 1);
        } else {
            Look.of(faction).sky(g, x, y, w, h);
        }
        g.enableScissor(x, y, x + w, y + h);
        float footX = x + w * 0.5F;
        float footY = y + h * 0.7F;
        float scale = Math.min(w / 6.2F, h / 7.5F);
        if (won) {
            rays(g, footX, footY - scale * 1.8F, w + h, end && !dawn ? 0x70B48CFF : 0x70FFF0B0);
        } else if (outcome == null) {
            g.fill(x, y, x + w, y + h, 0xA0200808);
        }
        Diorama.leader(g, faction, footX, footY, scale, seconds());
        if (outcome != null && !end) {
            // Quienes lo han conseguido, delante: la tropa que ha tomado las capitales o los clerigos.
            boolean holy = outcome.victory() == Victory.RELIGIOUS;
            float ground = y + h * 0.94F;
            g.pose().pushPose();
            g.pose().translate(0, 0, 300); // por delante de todo el decorado
            Diorama.unit(g, holy ? UnitType.CLERIC : faction.heavy, null, faction, star, x + w * 0.2F, ground, scale * (holy ? 0.7F : 0.62F), seconds());
            Diorama.unit(g, holy ? UnitType.CLERIC : UnitType.WARDEN, null, faction, star, x + w * 0.8F, ground, scale * (holy ? 0.7F : 0.62F), seconds() + 3);
            Diorama.unit(g, holy ? UnitType.CLERIC : faction.vanguard, null, faction, star, x + w * 0.5F, ground, scale * 0.7F, seconds() + 5);
            g.pose().popPose();
        }
        g.disableScissor();
        Ui.frame(g, x, y, w, h, won ? Ui.GOLD : Ui.BRONZE);
    }

    /** Haces de luz que giran despacio alrededor de un punto. */
    private static void rays(GuiGraphics g, float x, float y, int length, int color) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().mulPose(Axis.ZP.rotationDegrees(seconds() * 4 % 360));
        for (int i = 0; i < 12; i++) {
            g.pose().mulPose(Axis.ZP.rotationDegrees(30));
            g.fillGradient(-9, 0, 9, length, color, color & 0xFFFFFF);
        }
        g.pose().popPose();
    }

    private void quit() {
        boolean local = minecraft.isLocalServer();
        if (minecraft.level != null) {
            minecraft.level.disconnect();
        }
        if (local) {
            minecraft.disconnect(new GenericMessageScreen(Component.translatable("menu.savingLevel")));
        } else {
            minecraft.disconnect();
        }
        minecraft.setScreen(new TitleScreen());
    }

    @Override
    public void onClose() {
        game.touch();
        minecraft.setScreen(new BoardScreen());
    }
}
