package io.github.kikomola.civicraft.client.screen;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

import javax.annotation.Nullable;

import org.lwjgl.glfw.GLFW;

import io.github.kikomola.civicraft.client.ClientGame;
import io.github.kikomola.civicraft.client.ClientSettings;
import io.github.kikomola.civicraft.client.Diorama;
import io.github.kikomola.civicraft.client.Guise;
import io.github.kikomola.civicraft.client.Look;
import io.github.kikomola.civicraft.core.Faction;
import io.github.kikomola.civicraft.core.Feature;
import io.github.kikomola.civicraft.core.MapColors;
import io.github.kikomola.civicraft.core.Relief;
import io.github.kikomola.civicraft.core.Terrain;
import io.github.kikomola.civicraft.core.Tile;
import io.github.kikomola.civicraft.core.Topic;
import io.github.kikomola.civicraft.core.Unit;
import io.github.kikomola.civicraft.core.UnitType;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/** La enciclopedia: las secciones arriba, el indice de la elegida a la izquierda y la pagina abierta a la derecha. */
public class GuideScreen extends Screen {
    private static final int MARGIN = 8;
    private static final int TABS_Y = 26;
    private static final int TABS_HEIGHT = 16;
    private static final int TOP = TABS_Y + TABS_HEIGHT + 4;
    private static final int BOTTOM = 18;
    private static final int ROW = 13;
    private static final int CHIP = 14;
    private static final float ICON = 0.625F;
    /** Lado del recuadro con el retrato de una tropa. */
    private static final int PORTRAIT_WIDTH = 60;
    private static final int PORTRAIT_HEIGHT = 68;

    /** Por donde se dejo la ultima vez. */
    private static Page last = new Page(Topic.START);

    /** Una linea del indice: un titulo o una pagina. */
    private record Row(@Nullable Component title, @Nullable Page page) {
    }

    private record Chip(Page page, int x, int y, int w) {
        boolean contains(double mouseX, double mouseY) {
            return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + CHIP;
        }
    }

    /** Adonde se vuelve, o {@code null} si es al tablero. */
    @Nullable
    private final Screen parent;
    private final Deque<Page> trail = new ArrayDeque<>();
    private final List<UiButton> tabs = new ArrayList<>();
    private UiButton back;
    private UiButton tips;
    private Page page;
    private List<Row> rows = List.of();
    private int listWidth;
    /** Lineas del indice que quedan por encima de lo que se ve, y pixeles de la pagina. */
    private int firstRow;
    private int scroll;
    /** Lo que ocupaba la pagina la ultima vez que se dibujo. */
    private int pageHeight;
    /** Enlaces dibujados en este fotograma, para saber en cual se hace clic. */
    private final List<Chip> chips = new ArrayList<>();

    /** @param page por donde abrirla, o {@code null} para seguir por donde se dejo */
    GuideScreen(@Nullable Screen parent, @Nullable Page page) {
        super(Component.translatable("civicraft.guide.title"));
        this.parent = parent;
        this.page = page != null ? page : last;
        if (!this.page.exists()) {
            this.page = new Page(Topic.START); // la ultima partida era en otro mundo
        }
    }

    @Override
    protected void init() {
        tabs.clear();
        Page.Section[] sections = Page.Section.values();
        int space = width - MARGIN * 2 + 3;
        for (Page.Section section : sections) {
            int x = MARGIN + space * section.ordinal() / sections.length;
            int end = MARGIN + space * (section.ordinal() + 1) / sections.length - 3;
            tabs.add(addRenderableWidget(new UiButton(x, TABS_Y, end - x, TABS_HEIGHT, section.title(), UiButton.Style.NORMAL, () -> browse(section))));
        }
        back = addRenderableWidget(new UiButton(width - MARGIN - 54, 3, 54, 14, Component.translatable("civicraft.guide.back"),
                UiButton.Style.NORMAL, this::goBack));
        back.setTooltip(Tooltip.create(Component.translatable("civicraft.guide.back.hint")));
        tips = addRenderableWidget(new UiButton(width - MARGIN - 54 - 4 - 84, 3, 84, 14, Component.empty(), UiButton.Style.NORMAL, () -> {
            ClientSettings.setTips(!ClientSettings.tips());
            showTips();
        }));
        tips.setTooltip(Tooltip.create(Component.translatable("civicraft.guide.tips.hint")));
        showTips();
        listWidth = Math.clamp(width * 3 / 10, 118, 180);
        show(page);
    }

    private void showTips() {
        tips.setSelected(ClientSettings.tips());
        tips.setMessage(Component.translatable(ClientSettings.tips() ? "civicraft.guide.tips.on" : "civicraft.guide.tips.off"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // --- Pasar paginas ---

    private void show(Page next) {
        page = last = next;
        scroll = 0;
        chips.clear();
        back.active = !trail.isEmpty();
        List<Row> all = new ArrayList<>();
        for (Page.Group group : Page.index(page.section())) {
            if (group.title() != null) {
                all.add(new Row(group.title(), null));
            }
            group.pages().forEach(entry -> all.add(new Row(null, entry)));
        }
        rows = all;
        for (UiButton tab : tabs) {
            tab.setSelected(tabs.indexOf(tab) == page.section().ordinal());
        }
        int at = rows.indexOf(new Row(null, page));
        // Que se vea la elegida, con lo que tenga justo encima, que puede ser el titulo de su grupo.
        int lowest = Math.max(0, rows.size() - visibleRows());
        firstRow = Math.min(lowest, Math.clamp(firstRow, Math.max(0, at - visibleRows() + 2), Math.max(0, at - 1)));
    }

    /** Abre una pagina dejando apuntado de donde se viene. */
    private void open(Page next) {
        if (!next.equals(page)) {
            trail.push(page);
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1));
            show(next);
        }
    }

    private void browse(Page.Section section) {
        if (section != page.section()) {
            firstRow = 0;
            open(Page.index(section).getFirst().pages().getFirst());
        }
    }

    private void goBack() {
        if (!trail.isEmpty()) {
            show(trail.pop());
        }
    }

    /** La siguiente o la anterior del indice. */
    private void turn(int step) {
        List<Page> pages = rows.stream().map(Row::page).filter(entry -> entry != null).toList();
        open(pages.get(Math.clamp(pages.indexOf(page) + step, 0, pages.size() - 1)));
    }

    private int bodyHeight() {
        return height - TOP - BOTTOM;
    }

    private int visibleRows() {
        return (bodyHeight() - 10) / ROW;
    }

    // --- Dibujo ---

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fillGradient(0, 0, width, height, 0xE00A101C, 0xF40A101C);
        g.fill(0, 0, width, 20, 0xE00C1322);
        g.fill(0, 20, width, 21, Ui.BRONZE);
        g.drawString(font, title, 10, 6, Ui.GOLD, true);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        renderIndex(g, mouseX, mouseY);
        renderPage(g, mouseX, mouseY);
        Component hint = Component.translatable("civicraft.guide.hint");
        g.drawString(font, hint, (width - font.width(hint)) / 2, height - 12, Ui.MUTED, true);
    }

    private void renderIndex(GuiGraphics g, int mouseX, int mouseY) {
        Ui.panel(g, MARGIN, TOP, listWidth, bodyHeight());
        Page lit = pageAt(mouseX, mouseY);
        for (int i = 0; i < Math.min(visibleRows(), rows.size() - firstRow); i++) {
            Row row = rows.get(firstRow + i);
            int y = TOP + 6 + i * ROW;
            if (row.page() == null) {
                Ui.heading(g, row.title(), MARGIN + 8, y + 3, listWidth - 18);
                continue;
            }
            boolean chosen = row.page().equals(page);
            if (chosen || row.page().equals(lit)) {
                g.fill(MARGIN + 4, y, MARGIN + listWidth - 6, y + ROW - 1, chosen ? 0xFF33466A : Ui.INK_LIGHT);
            }
            icon(g, row.page(), MARGIN + 7, y + 1);
            g.drawString(font, Ui.fit(row.page().label(), listWidth - 30), MARGIN + 21, y + 2, chosen ? Ui.GOLD : Ui.PARCHMENT, true);
        }
        bar(g, MARGIN + listWidth - 4, TOP + 6, visibleRows() * ROW, firstRow, visibleRows(), rows.size());
    }

    /** Barra de desplazamiento, si hace falta. */
    private static void bar(GuiGraphics g, int x, int y, int track, int first, int shown, int all) {
        if (all > shown) {
            int thumb = Math.max(8, track * shown / all);
            int from = y + (track - thumb) * first / (all - shown);
            g.fill(x, y, x + 2, y + track, Ui.INK_LIGHT);
            g.fill(x, from, x + 2, from + thumb, Ui.BRONZE);
        }
    }

    /** El icono de una pagina, de 10 de lado. */
    private static void icon(GuiGraphics g, Page page, int x, int y) {
        int color = switch (page.subject()) {
            case Faction faction -> faction.accentColor;
            case Terrain terrain -> color(terrain, Relief.FLAT, Feature.NONE);
            case Relief relief -> color(Terrain.GRASSLAND, relief, Feature.NONE);
            case Feature feature -> feature == Feature.SEA_ICE ? color(Terrain.OCEAN, Relief.FLAT, feature)
                    : color(feature == Feature.OASIS ? Terrain.DESERT : Terrain.GRASSLAND, Relief.FLAT, feature);
            default -> -1;
        };
        if (color < 0) {
            g.pose().pushPose();
            g.pose().translate(x, y, 0);
            g.pose().scale(ICON, ICON, ICON);
            g.renderItem(page.icon(), 0, 0);
            g.pose().popPose();
            return;
        }
        // Un hexagono para los terrenos y un cuadrado para las facciones.
        boolean hexagon = !(page.subject() instanceof Faction);
        if (hexagon) {
            hexagon(g, x, y, 10, Ui.BRONZE_DARK); // el borde: los hay casi tan oscuros como el fondo
            hexagon(g, x + 1, y + 1, 8, 0xFF000000 | color);
        } else {
            g.fill(x + 1, y + 1, x + 9, y + 9, 0xFF000000 | color);
        }
    }

    private static void hexagon(GuiGraphics g, int x, int y, int size, int color) {
        for (int inset = 0; inset < 3; inset++) {
            g.fill(x + inset, y + 2 - inset, x + size - inset, y + size - 2 + inset, color);
        }
    }

    private static int color(Terrain terrain, Relief relief, Feature feature) {
        return MapColors.of(Guise.world(), new Tile(terrain, relief, feature)) & 0xFFFFFF;
    }

    private void renderPage(GuiGraphics g, int mouseX, int mouseY) {
        int left = MARGIN + listWidth + 5;
        int w = width - MARGIN - left;
        Ui.panel(g, left, TOP, w, bodyHeight());
        int x = left + 10;
        int inner = w - 22;
        int from = TOP + 4;
        int to = TOP + bodyHeight() - 4;
        chips.clear();
        g.enableScissor(left + 2, from, left + w - 2, to);
        int y = TOP + 10 - scroll;
        int body = y;
        int side = 0;
        switch (page.subject()) {
            case UnitType type -> {
                side = PORTRAIT_WIDTH + 10;
                Faction faction = Page.faction(type);
                Faction dressed = faction != null ? faction : own();
                g.fill(x, y, x + PORTRAIT_WIDTH, y + PORTRAIT_HEIGHT, Ui.INK_LIGHT);
                Ui.frame(g, x, y, PORTRAIT_WIDTH, PORTRAIT_HEIGHT, Ui.BRONZE_DARK);
                int player = Math.max(0, ClientGame.current() == null ? 0 : ClientGame.current().viewer());
                g.enableScissor(x + 1, Math.max(from, y + 1), x + PORTRAIT_WIDTH - 1, Math.min(to, y + PORTRAIT_HEIGHT - 1));
                Diorama.portrait(g, new Unit(0, type, player, 0, 0), dressed, x, y, 2, seconds());
                g.disableScissor();
                body = y + PORTRAIT_HEIGHT;
            }
            case Faction faction -> {
                side = inner * 2 / 5;
                int h = Math.min(bodyHeight() - 20, side * 6 / 5);
                Look.of(faction).sky(g, x, y, side, h);
                g.enableScissor(x, Math.max(from, y), x + side, Math.min(to, y + h));
                Diorama.leader(g, faction, x + side * 0.52F, y + h * 0.76F, Math.min(side / 4.6F, h / 5.6F), seconds());
                g.disableScissor();
                Ui.frame(g, x, y, side, h, 0xFF000000 | faction.accentColor);
                body = y + h;
                side += 10;
            }
            default -> {
            }
        }
        int tx = x + side;
        int tw = inner - side;
        if (side == 0) {
            icon(g, page, tx, y - 1);
            Ui.heading(g, page.title(), tx + 15, y, tw - 15);
        } else {
            Ui.heading(g, page.title(), tx, y, tw);
        }
        y += 15;
        y = figures(g, tx, y, tw);
        for (Component paragraph : page.text()) {
            y = Ui.paragraph(g, paragraph, tx, y, tw, Ui.PARCHMENT) + 5;
        }
        y = Math.max(y, body + 6);
        for (Page.Links links : page.links()) {
            y = links(g, links, x, y + 4, inner, mouseX, mouseY, from, to);
        }
        g.disableScissor();
        pageHeight = y + scroll - TOP;
        scroll = Math.min(scroll, hidden());
        bar(g, left + w - 5, TOP + 6, bodyHeight() - 12, scroll, bodyHeight(), pageHeight + 6);
    }

    /** Lo que no cabe de la pagina. */
    private int hidden() {
        return Math.max(0, pageHeight + 6 - bodyHeight());
    }

    /** Los datos, seguidos, saltando de linea cuando no caben. @return la Y siguiente */
    private int figures(GuiGraphics g, int x, int y, int w) {
        int at = x;
        for (Component figure : page.figures()) {
            int fw = font.width(figure);
            if (at > x && at + fw > x + w) {
                at = x;
                y += 11;
            }
            g.drawString(font, figure, at, y, Ui.TEAL, true);
            at += fw + 12;
        }
        return at == x ? y : y + 15;
    }

    private int links(GuiGraphics g, Page.Links links, int x, int y, int w, int mouseX, int mouseY, int from, int to) {
        g.drawString(font, Component.translatable("civicraft.guide.link." + links.why()), x, y, Ui.MUTED, true);
        y += 11;
        int at = x;
        for (Page target : links.pages()) {
            Component name = target.label();
            int cw = font.width(name) + 21;
            if (at > x && at + cw > x + w) {
                at = x;
                y += CHIP + 3;
            }
            Chip chip = new Chip(target, at, y, cw);
            boolean lit = mouseY >= from && mouseY < to && chip.contains(mouseX, mouseY);
            chips.add(chip);
            g.fill(at, y, at + cw, y + CHIP, lit ? 0xFF33466A : Ui.INK_LIGHT);
            Ui.frame(g, at, y, cw, CHIP, lit ? Ui.GOLD : Ui.BRONZE_DARK);
            icon(g, target, at + 3, y + 2);
            g.drawString(font, name, at + 16, y + 3, lit ? Ui.GOLD : Ui.PARCHMENT, true);
            at += cw + 4;
        }
        return y + CHIP + 4;
    }

    /** La faccion de quien mira, para vestir a las tropas comunes. */
    private static Faction own() {
        ClientGame game = ClientGame.current();
        return game == null || game.viewer() < 0 ? Faction.MEADOW : game.faction(game.viewer());
    }

    private static float seconds() {
        return Util.getMillis() % 3_600_000L / 1000F;
    }

    // --- Entrada ---

    @Nullable
    private Page pageAt(double x, double y) {
        int row = (int) Math.floor((y - TOP - 6) / ROW);
        boolean inside = x >= MARGIN + 4 && x < MARGIN + listWidth - 6 && row >= 0 && row < visibleRows() && firstRow + row < rows.size();
        return inside ? rows.get(firstRow + row).page() : null;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) {
            setFocused(null);
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_4) {
            goBack();
            return true;
        }
        Page target = pageAt(mouseX, mouseY);
        if (target == null && mouseY >= TOP + 4 && mouseY < TOP + bodyHeight() - 4) {
            target = chips.stream().filter(chip -> chip.contains(mouseX, mouseY)).map(Chip::page).findFirst().orElse(null);
        }
        if (target == null || button != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            return false;
        }
        open(target);
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (mouseX < MARGIN + listWidth) {
            firstRow = Math.clamp(firstRow - (int) Math.signum(scrollY) * 3, 0, Math.max(0, rows.size() - visibleRows()));
        } else {
            scroll = Math.clamp(scroll - (int) (scrollY * 20), 0, hidden());
        }
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        switch (key) {
            case GLFW.GLFW_KEY_H -> onClose();
            case GLFW.GLFW_KEY_BACKSPACE -> goBack();
            case GLFW.GLFW_KEY_UP -> turn(-1);
            case GLFW.GLFW_KEY_DOWN -> turn(1);
            case GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_RIGHT -> {
                int count = Page.Section.values().length;
                browse(Page.Section.values()[(page.section().ordinal() + (key == GLFW.GLFW_KEY_LEFT ? count - 1 : 1)) % count]);
            }
            default -> {
                return super.keyPressed(key, scanCode, modifiers);
            }
        }
        return true;
    }

    @Override
    public void onClose() {
        ClientGame game = ClientGame.current();
        if (game != null) {
            game.touch();
        }
        minecraft.setScreen(parent != null ? parent : new BoardScreen());
    }
}
