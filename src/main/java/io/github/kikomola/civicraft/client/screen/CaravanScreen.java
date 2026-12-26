package io.github.kikomola.civicraft.client.screen;

import java.util.List;

import io.github.kikomola.civicraft.client.ClientGame;
import io.github.kikomola.civicraft.core.Caravan;
import io.github.kikomola.civicraft.core.City;
import io.github.kikomola.civicraft.core.GameSetup;
import io.github.kikomola.civicraft.core.Unit;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** A que ciudad se manda a un comerciante, con lo que daria cada ruta. */
public class CaravanScreen extends Screen {
    private static final int WIDTH = 380;
    private static final int TOP = 30;
    private static final int HEAD = 44;
    private static final int ROW = 24;
    private static final int DISTANCE = 176;
    private static final int GREEN = 0xFF9BD05A;
    private static final int COPPER = 0xFFE39A5B;
    private static final ItemStack EMERALD = new ItemStack(Items.EMERALD);
    private static final ItemStack BREAD = new ItemStack(Items.BREAD);
    private static final ItemStack TOOLS = new ItemStack(Items.IRON_PICKAXE);

    private final int merchant;
    private int scroll;

    public CaravanScreen(int merchant) {
        super(Component.translatable("civicraft.caravan.title"));
        this.merchant = merchant;
    }

    private int left() {
        return (width - WIDTH) / 2;
    }

    private int visibleRows(List<Caravan> ventures) {
        return Math.min(ventures.size(), Math.max(1, (height - TOP - HEAD - 26) / ROW));
    }

    private static int rowY(int row) {
        return TOP + HEAD + row * ROW;
    }

    /** La ruta de la fila que hay bajo el raton, o {@code null}. */
    private Caravan ventureAt(List<Caravan> ventures, double mouseX, double mouseY) {
        int row = (int) Math.floor((mouseY - rowY(0)) / ROW);
        return mouseX < left() + 6 || mouseX >= left() + WIDTH - 6 || row < 0 || row >= visibleRows(ventures) ? null : ventures.get(row + scroll);
    }

    /** Las rutas, o ninguna si mientras tanto el comerciante ya no puede salir. */
    private List<Caravan> ventures(ClientGame game) {
        Unit unit = game.merchant();
        List<Caravan> ventures = unit == null || unit.id() != merchant ? List.of() : game.ventures();
        scroll = Mth.clamp(scroll, 0, ventures.size() - visibleRows(ventures));
        return ventures;
    }

    @Override
    public void tick() {
        ClientGame game = ClientGame.current();
        if (game == null || ventures(game).isEmpty()) {
            onClose();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fillGradient(0, 0, width, height, 0x900A101C, 0xB00A101C);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        ClientGame game = ClientGame.current();
        if (game == null) {
            return;
        }
        List<Caravan> ventures = ventures(game);
        if (ventures.isEmpty()) {
            return;
        }
        int x = left();
        int rows = visibleRows(ventures);
        Ui.panel(g, x, TOP, WIDTH, HEAD + rows * ROW + 6);
        g.drawString(font, title, x + 9, TOP + 8, Ui.GOLD, true);
        Component from = Component.translatable("civicraft.caravan.from", game.cityName(game.state().cityAt(ventures.getFirst().from())));
        g.drawString(font, from, x + WIDTH - 9 - font.width(from), TOP + 8, Ui.PARCHMENT, true);
        Ui.scaled(g, Component.translatable("civicraft.caravan.rule"), x + 9, TOP + 22, Ui.smallTextScale(), Ui.MUTED);
        g.fill(x + 9, TOP + 35, x + WIDTH - 9, TOP + 36, Ui.BRONZE_DARK);
        Caravan hovered = ventureAt(ventures, mouseX, mouseY);
        for (int row = 0; row < rows; row++) {
            renderVenture(g, game, ventures.get(row + scroll), x, rowY(row), ventures.get(row + scroll) == hovered);
        }
        if (rows < ventures.size()) {
            int track = rows * ROW;
            int thumb = Math.max(8, track * rows / ventures.size());
            int y = rowY(0) + (track - thumb) * scroll / (ventures.size() - rows);
            g.fill(x + WIDTH - 5, y, x + WIDTH - 3, y + thumb, Ui.BRONZE);
        }
        Component hint = Component.translatable("civicraft.victory.hint");
        g.drawString(font, hint, (width - font.width(hint)) / 2, height - 13, Ui.MUTED, true);
        if (hovered != null) {
            City to = game.state().cityAt(hovered.to());
            g.renderTooltip(font, font.split(to.owner() == game.viewer()
                    ? Component.translatable("civicraft.caravan.home", game.cityName(to), Caravan.GOODS)
                    : Component.translatable("civicraft.caravan.abroad", game.playerName(to.owner()), Caravan.PROFIT, Caravan.TOLL), 210), mouseX, mouseY);
        }
    }

    private void renderVenture(GuiGraphics g, ClientGame game, Caravan venture, int x, int y, boolean lit) {
        City to = game.state().cityAt(venture.to());
        boolean own = to.owner() == game.viewer();
        g.fill(x + 6, y, x + WIDTH - 6, y + ROW - 2, lit ? 0xFF33466A : Ui.INK_LIGHT);
        if (lit) {
            Ui.frame(g, x + 6, y, WIDTH - 12, ROW - 2, Ui.GOLD);
        }
        g.fill(x + 11, y + 6, x + 21, y + 16, 0xFF000000 | GameSetup.playerColor(to.owner()));
        Ui.frame(g, x + 11, y + 6, 10, 10, 0xFF10131A);
        g.drawString(font, Ui.fit(game.cityName(to), DISTANCE - 32), x + 27, y + 3, lit ? Ui.GOLD : Ui.PARCHMENT, true);
        Ui.scaled(g, own ? Component.translatable("civicraft.caravan.own") : game.playerName(to.owner()), x + 27, y + 13, Ui.smallTextScale(), Ui.MUTED);
        g.drawString(font, Component.translatable("civicraft.caravan.distance", venture.length()), x + DISTANCE, y + 7, Ui.TEAL, true);
        if (own) {
            gain(g, BREAD, Caravan.GOODS, GREEN, x + WIDTH - 98, y + 3);
            gain(g, TOOLS, Caravan.GOODS, COPPER, x + WIDTH - 54, y + 3);
        } else {
            gain(g, EMERALD, Caravan.PROFIT, Ui.EMERALD, x + WIDTH - 54, y + 3);
        }
    }

    private void gain(GuiGraphics g, ItemStack icon, int amount, int color, int x, int y) {
        g.renderItem(icon, x, y);
        g.drawString(font, "+" + amount, x + 18, y + 4, color, true);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        ClientGame game = ClientGame.current();
        Caravan venture = game == null || button != 0 ? null : ventureAt(ventures(game), mouseX, mouseY);
        if (venture == null) {
            return super.mouseClicked(mouseX, mouseY, button);
        }
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1));
        game.trade(game.merchant(), venture);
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
        ClientGame game = ClientGame.current();
        if (game != null) {
            game.touch();
        }
        minecraft.setScreen(new BoardScreen());
    }
}
