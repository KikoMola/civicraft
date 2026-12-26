package io.github.kikomola.civicraft.client.screen;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import io.github.kikomola.civicraft.client.ClientGame;
import io.github.kikomola.civicraft.core.Affair;
import io.github.kikomola.civicraft.core.City;
import io.github.kikomola.civicraft.core.Court;
import io.github.kikomola.civicraft.core.GameSetup;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;

/** A por que ciudad enemiga se manda a una ciudad-estado. */
public class HireScreen extends Screen {
    private static final int WIDTH = 380;
    private static final int TOP = 30;
    private static final int HEAD = 54;
    private static final int ROW = 24;
    private static final int REASON = 190;
    private static final int RED = 0xFFE08A7A;

    private final int owner;
    private int scroll;

    /** @param owner la ciudad-estado */
    public HireScreen(int owner) {
        super(Component.translatable("civicraft.hire.title"));
        this.owner = owner;
    }

    /** Las ciudades que se conocen de los enemigos, primero las que quedan mas cerca. */
    static List<City> targets(ClientGame game, int owner) {
        City home = game.state().cities().stream().filter(city -> city.owner() == owner).findFirst().orElse(null);
        return home == null || game.viewer() < 0 ? List.of() : game.state().cities().stream()
                .filter(city -> problem(game, owner, city) != Affair.Problem.PEACE)
                .sorted(Comparator.<City>comparingInt(city -> game.board().map().grid().distance(home.tile(), city.tile())).thenComparingInt(City::tile)).toList();
    }

    private static Affair.Problem problem(ClientGame game, int owner, City target) {
        return game.state().problem(Affair.HIRE, game.viewer(), owner, target.tile(), game.board().map());
    }

    private int left() {
        return (width - WIDTH) / 2;
    }

    private int visibleRows(List<City> targets) {
        return Math.min(targets.size(), Math.max(1, (height - TOP - HEAD - 26) / ROW));
    }

    private static int rowY(int row) {
        return TOP + HEAD + row * ROW;
    }

    private List<City> targets(ClientGame game) {
        List<City> targets = targets(game, owner);
        scroll = Mth.clamp(scroll, 0, Math.max(0, targets.size() - visibleRows(targets)));
        return targets;
    }

    /** La ciudad de la fila que hay bajo el raton, o {@code null}. */
    private City targetAt(List<City> targets, double mouseX, double mouseY) {
        int row = (int) Math.floor((mouseY - rowY(0)) / ROW);
        return mouseX < left() + 6 || mouseX >= left() + WIDTH - 6 || row < 0 || row >= visibleRows(targets) ? null : targets.get(row + scroll);
    }

    @Override
    public void tick() {
        ClientGame game = ClientGame.current();
        if (game == null || targets(game).isEmpty()) {
            onClose();
        }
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
        List<City> targets = game == null ? List.of() : targets(game);
        if (targets.isEmpty()) {
            return;
        }
        int x = left();
        int rows = visibleRows(targets);
        Ui.panel(g, x, TOP, WIDTH, HEAD + rows * ROW + 6);
        g.drawString(font, title, x + 9, TOP + 8, Ui.GOLD, true);
        Component name = game.playerName(owner);
        g.drawString(font, name, x + WIDTH - 9 - font.width(name), TOP + 8, Ui.PARCHMENT, true);
        Court court = game.state().diplomacy().court(owner);
        boolean hired = court.hire() != null && court.hire().by() == game.viewer();
        Ui.paragraph(g, hired ? Component.translatable("civicraft.hire.again", court.hire().until())
                : Component.translatable("civicraft.hire.rule", court.hirePrice(game.viewer(), game.state().turn()), Court.CAMPAIGN), x + 9, TOP + 22, WIDTH - 18, Ui.MUTED);
        g.fill(x + 9, TOP + HEAD - 6, x + WIDTH - 9, TOP + HEAD - 5, Ui.BRONZE_DARK);
        City hovered = targetAt(targets, mouseX, mouseY);
        for (int row = 0; row < rows; row++) {
            City target = targets.get(row + scroll);
            renderTarget(g, game, target, x, rowY(row), target == hovered, hired && court.hire().target() == target.tile());
        }
        if (rows < targets.size()) {
            int track = rows * ROW;
            int thumb = Math.max(8, track * rows / targets.size());
            int y = rowY(0) + (track - thumb) * scroll / (targets.size() - rows);
            g.fill(x + WIDTH - 5, y, x + WIDTH - 3, y + thumb, Ui.BRONZE);
        }
        Component hint = Component.translatable("civicraft.victory.hint");
        g.drawString(font, hint, (width - font.width(hint)) / 2, height - 13, Ui.MUTED, true);
    }

    private void renderTarget(GuiGraphics g, ClientGame game, City target, int x, int y, boolean lit, boolean current) {
        Affair.Problem problem = problem(game, owner, target);
        boolean on = lit && problem == null;
        g.fill(x + 6, y, x + WIDTH - 6, y + ROW - 2, on ? 0xFF33466A : Ui.INK_LIGHT);
        if (on || current) {
            Ui.frame(g, x + 6, y, WIDTH - 12, ROW - 2, on ? Ui.GOLD : Ui.TEAL);
        }
        g.fill(x + 11, y + 6, x + 21, y + 16, 0xFF000000 | GameSetup.playerColor(target.owner()));
        Ui.frame(g, x + 11, y + 6, 10, 10, 0xFF10131A);
        g.drawString(font, Ui.fit(game.cityName(target), WIDTH - REASON - 50), x + 27, y + 3, problem != null ? Ui.MUTED : on ? Ui.GOLD : Ui.PARCHMENT, true);
        Ui.scaled(g, game.ruler(target), x + 27, y + 13, Ui.smallTextScale(), Ui.MUTED);
        City home = game.state().cities().stream().filter(city -> city.owner() == owner).findFirst().orElseThrow();
        Component side = problem != null ? Component.translatable("civicraft.hire.problem." + problem.name().toLowerCase(Locale.ROOT))
                : current ? Component.translatable("civicraft.hire.current")
                : Component.translatable("civicraft.caravan.distance", game.board().map().grid().distance(home.tile(), target.tile()));
        Component fitted = Ui.fit(side, REASON);
        g.drawString(font, fitted, x + WIDTH - 14 - font.width(fitted), y + 7, problem != null ? RED : Ui.TEAL, true);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        ClientGame game = ClientGame.current();
        City target = game == null || button != 0 ? null : targetAt(targets(game), mouseX, mouseY);
        if (target == null || problem(game, owner, target) != null) {
            return super.mouseClicked(mouseX, mouseY, button);
        }
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1));
        game.agree(Affair.HIRE, owner, target.tile());
        onClose();
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scroll -= (int) Math.signum(scrollY);
        return true;
    }

    @Override
    public void onClose() {
        minecraft.setScreen(new PeoplesScreen(owner, false));
    }
}
