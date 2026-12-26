package io.github.kikomola.civicraft.client.screen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import javax.annotation.Nullable;

import org.lwjgl.glfw.GLFW;

import com.mojang.blaze3d.platform.InputConstants;

import io.github.kikomola.civicraft.client.BoardCamera;
import io.github.kikomola.civicraft.client.ClientGame;
import io.github.kikomola.civicraft.client.Guise;
import io.github.kikomola.civicraft.client.ClientSettings;
import io.github.kikomola.civicraft.client.Diorama;
import io.github.kikomola.civicraft.core.Camp;
import io.github.kikomola.civicraft.core.Caravan;
import io.github.kikomola.civicraft.core.City;
import io.github.kikomola.civicraft.core.CityState;
import io.github.kikomola.civicraft.core.Feature;
import io.github.kikomola.civicraft.core.FoundingProblem;
import io.github.kikomola.civicraft.core.Fusion;
import io.github.kikomola.civicraft.core.GameSetup;
import io.github.kikomola.civicraft.core.GameState;
import io.github.kikomola.civicraft.core.HexGrid;
import io.github.kikomola.civicraft.core.Improvement;
import io.github.kikomola.civicraft.core.Journey;
import io.github.kikomola.civicraft.core.Order;
import io.github.kikomola.civicraft.core.Project;
import io.github.kikomola.civicraft.core.Relief;
import io.github.kikomola.civicraft.core.Lore;
import io.github.kikomola.civicraft.core.Idea;
import io.github.kikomola.civicraft.core.Study;
import io.github.kikomola.civicraft.core.Resource;
import io.github.kikomola.civicraft.core.Road;
import io.github.kikomola.civicraft.core.Strike;
import io.github.kikomola.civicraft.core.Table;
import io.github.kikomola.civicraft.core.Task;
import io.github.kikomola.civicraft.core.Technology;
import io.github.kikomola.civicraft.core.TerrainShape;
import io.github.kikomola.civicraft.core.Tile;
import io.github.kikomola.civicraft.core.Tip;
import io.github.kikomola.civicraft.core.Topic;
import io.github.kikomola.civicraft.core.Unit;
import io.github.kikomola.civicraft.core.UnitType;
import net.minecraft.Util;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

/** Manejo de la partida: transparente, con el tablero detras. */
public class BoardScreen extends Screen {
    private static final int MARGIN = 6;
    private static final int STOCKS_WIDTH = 4 * 30 + 6;
    /** Lo que suele ocupar el panel de la casilla senalada. */
    private static final int TILE_WIDTH = 180;
    private static final int PANEL_WIDTH = 150;
    private static final int PLATE_HEIGHT = 15;
    private static final int RESEARCH_Y = MARGIN + 23;
    private static final int RESEARCH_HEIGHT = 18;
    private static final int CULTURE_Y = RESEARCH_Y + RESEARCH_HEIGHT + 3;
    private static final int GUIDE_WIDTH = 20;
    private static final int PENDING_Y = CULTURE_Y + RESEARCH_HEIGHT + 4;
    private static final int PENDING_ROW = 14;
    private static final int PENDING_MAX = 5;
    /** Donde empiezan los carteles del centro. */
    private static final int HINT_Y = 50;
    /** Donde empiezan los colores en el boton de los jugadores, y lo que ocupa cada uno si caben. */
    private static final int PIPS = 22;
    private static final int PIP = 12;
    private static final int GREEN = 0xFF9BD05A;
    /** El verde enfermo de los corazones envenenados. */
    private static final int POISON = 0xFFB5B83C;
    /** Barra de la muralla. */
    private static final int STONE = 0xFFC9CDD6;
    private static final int RED = 0xFFE08A7A;

    private long lastFrame = Util.getMillis();
    private boolean draggingMinimap;
    /** Si el boton del raton se apreto con esta pantalla abierta: al cerrar otra con un clic, se suelta aqui. */
    private boolean aimed;
    private boolean panned;
    private int mapX;
    private int mapY;
    private int mapWidth;
    private int mapHeight;
    private UiButton endTurn;
    private CityPanel cityPanel;
    private UiButton action;
    private UiButton skip;
    private UiButton sleep;
    private UiButton explore;
    private UiButton auto;
    private UiButton merge;
    private UiButton guide;
    /** El consejo que se esta leyendo, si hay alguno. */
    private final TipPanel tips = new TipPanel(this::openGuide);
    /** Carteles de ciudad dibujados en este fotograma, para saber en cual se hace clic. */
    private final List<Plate> plates = new ArrayList<>();
    /** Lo que ocupa el contador de esmeraldas, si se ha dibujado. */
    private int emeraldsWidth;

    private record Plate(City city, int x, int y, int w) {
        boolean contains(double mouseX, double mouseY) {
            return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + PLATE_HEIGHT;
        }
    }

    public BoardScreen() {
        super(Component.translatable("civicraft.board.title"));
    }

    @Override
    protected void init() {
        ClientGame game = ClientGame.current();
        if (game == null) {
            return;
        }
        cityPanel = new CityPanel(MARGIN, width, height);
        mapWidth = Math.min(150, width / 3);
        mapHeight = game.minimap().heightFor(mapWidth);
        mapX = MARGIN + 4;
        mapY = height - MARGIN - 4 - mapHeight;
        endTurn = addRenderableWidget(new UiButton(width - MARGIN - 110, height - MARGIN - 22, 110, 22,
                Component.translatable("civicraft.board.end_turn"), UiButton.Style.PRIMARY, this::endTurn));
        auto = addRenderableWidget(new UiButton(width - MARGIN - PANEL_WIDTH, height - MARGIN - 22, 37, 22,
                Component.translatable("civicraft.board.auto"), UiButton.Style.NORMAL, this::toggleAuto));
        auto.setTooltip(Tooltip.create(Component.translatable("civicraft.board.auto.hint")));
        auto.active = game.viewer() >= 0;
        int half = (PANEL_WIDTH - 4) / 2;
        skip = addRenderableWidget(new UiButton(width - MARGIN - PANEL_WIDTH, panelY(46) - 22, half, 18,
                Component.translatable("civicraft.order.skip"), UiButton.Style.NORMAL, () -> game.order(Order.SKIP)));
        skip.setTooltip(Tooltip.create(Component.translatable("civicraft.order.skip.hint")));
        sleep = addRenderableWidget(new UiButton(width - MARGIN - half, panelY(46) - 22, half, 18,
                Component.empty(), UiButton.Style.NORMAL, this::toggleSleep));
        sleep.setTooltip(Tooltip.create(Component.translatable("civicraft.order.sleep.hint")));
        skip.visible = sleep.visible = false;
        action = addRenderableWidget(new UiButton(width - MARGIN - PANEL_WIDTH, panelY(46) - 46, PANEL_WIDTH, 20,
                Component.empty(), UiButton.Style.NORMAL, () -> act(game)));
        action.visible = false;
        explore = addRenderableWidget(new UiButton(width - MARGIN - PANEL_WIDTH, panelY(46) - 46, PANEL_WIDTH, 20,
                Component.empty(), UiButton.Style.NORMAL, game::toggleExploring));
        explore.setTooltip(Tooltip.create(Component.translatable("civicraft.order.explore.hint")));
        explore.visible = false;
        merge = addRenderableWidget(new UiButton(width - MARGIN - PANEL_WIDTH, panelY(46) - 46, PANEL_WIDTH, 20,
                Component.empty(), UiButton.Style.NORMAL, () -> propose(game)));
        merge.setTooltip(Tooltip.create(Component.translatable("civicraft.fusion.hint")));
        merge.visible = false;
        guide = addRenderableWidget(new UiButton(0, MARGIN, GUIDE_WIDTH, 20, Component.literal("?"), UiButton.Style.NORMAL, () -> openGuide(game)));
        guide.setTooltip(Tooltip.create(Component.translatable("civicraft.guide.open")));
    }

    /** Por el consejo que se este leyendo o, si no hay, por donde se dejo. */
    private void openGuide(ClientGame game) {
        Tip tip = game.tip();
        game.closeTip();
        minecraft.setScreen(new GuideScreen(null, tip == null ? null : new Page(tip.topic)));
    }

    @Override
    public void tick() {
        ClientGame game = ClientGame.current();
        if (game != null) {
            game.tick();
        }
    }

    /** Fundar, construir, reparar, saquear o comerciar: cada unidad tiene como mucho una accion en su casilla. */
    private static void act(ClientGame game) {
        Unit merchant = game.merchant();
        if (merchant != null && merchant.order() == Order.TRADE) {
            game.dismiss();
        } else if (merchant != null) {
            Minecraft.getInstance().setScreen(new CaravanScreen(merchant.id()));
        } else if (game.canTryFounding()) {
            game.foundCity();
        } else {
            game.work();
        }
    }

    private static boolean canAct(ClientGame game) {
        return game.canTryFounding() || game.task() != null || game.merchant() != null;
    }

    /** Con quien puede unirse la unidad seleccionada. Primero, aquello para lo que ya no falta nada. */
    @Nullable
    private static Fusion fusion(ClientGame game) {
        return game.fusions().stream().min(Comparator.comparing(fusion -> fusion.missing() != null)).orElse(null);
    }

    private static void propose(ClientGame game) {
        Fusion fusion = fusion(game);
        if (fusion != null) {
            game.propose(fusion.partner().tile());
        }
    }

    private void toggleAuto() {
        ClientSettings.setAutoTurn(!ClientSettings.autoTurn());
    }

    private void toggleSleep() {
        ClientGame game = ClientGame.current();
        if (game != null && game.selected() != null) {
            game.order(game.selected().order() == Order.SLEEP ? Order.NONE : Order.SLEEP);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // El tablero es el fondo.
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        ClientGame game = ClientGame.current();
        if (game == null) {
            return;
        }
        panWithKeys(game);
        HexGrid.Cell cell = overHud(mouseX, mouseY) ? null
                : game.camera().cellAt((double) mouseX / width, (double) mouseY / height, aspect());
        game.setHovered(cell == null ? -1 : game.board().grid().index(cell.col(), cell.row()));

        g.pose().pushPose();
        g.pose().translate(0, 0, -50); // detras de los paneles: si no, su texto los atraviesa
        renderResources(g, game);
        renderHealth(g, game, width, height);
        renderTolls(g, game);
        renderPrices(g, game);
        renderYields(g, game);
        renderPlates(g, game);
        g.pose().popPose();
        boolean governing = CityPanel.own(game) != null;
        renderChat(g, governing);
        renderTurn(g, game);
        if (!governing) {
            renderStudies(g, game, mouseX, mouseY);
            renderGovernment(g, game, mouseX, mouseY);
            renderVictory(g, game, mouseX, mouseY);
            renderPeoples(g, game, mouseX, mouseY);
            renderPlayers(g, game, mouseX, mouseY);
            renderPending(g, game);
        }
        renderEmeralds(g, game, mouseX, mouseY);
        renderEndTurn(game);
        auto.setSelected(ClientSettings.autoTurn());
        renderTileInfo(g, game);
        renderForecast(g, game);
        if (!governing) {
            renderMinimap(g, game); // la ciudad abierta ocupa su lado
        }
        renderUnit(g, game, mouseX, mouseY);
        renderNotices(g, game);
        tips.render(g, font, game, mapX + mapWidth + 10, width - MARGIN - PANEL_WIDTH - 6, height - MARGIN, mouseX, mouseY);
        cityPanel.render(g, font, game, mouseX, mouseY);
        super.render(g, mouseX, mouseY, partialTick);
    }

    /** El boton dice a cuantos se espera; el que falta sale al pasar el raton. */
    private void renderEndTurn(ClientGame game) {
        List<Integer> awaited = game.awaited();
        endTurn.active = game.isReady() || awaited.contains(game.viewer());
        if (game.isWatchingRivals()) {
            endTurn.setMessage(Component.translatable("civicraft.board.rivals"));
            endTurn.setTooltip(Tooltip.create(Component.translatable("civicraft.board.rivals.hint")));
            return;
        }
        endTurn.setMessage(game.isReady()
                ? Component.translatable("civicraft.board.waiting", game.playing() - awaited.size(), game.playing())
                : Component.translatable(game.endingAlone() ? "civicraft.board.ending" : "civicraft.board.end_turn"));
        endTurn.setTooltip(!game.isReady() ? null : Tooltip.create(Component.translatable("civicraft.board.waiting.hint",
                ComponentUtils.formatList(awaited.stream().map(game::playerName).toList(), Component.literal(", ")))));
    }

    /** Lo ultimo del chat, encima del minimapa. Quien juega solo no tiene con quien hablar. */
    private void renderChat(GuiGraphics g, boolean governing) {
        if (minecraft.isSingleplayer()) {
            return;
        }
        g.pose().pushPose();
        // La vanilla lo apoya 40 por encima del borde inferior.
        g.pose().translate(governing ? CityPanel.WIDTH + 8 : MARGIN - 4, mapY - 8 - (height - 40), -52); // y su texto, 50 por delante: detras de los paneles
        minecraft.gui.getChat().render(g, minecraft.gui.getGuiTicks(), mapX, 0, false);
        g.pose().popPose();
    }

    private static double aspect() {
        var window = Minecraft.getInstance().getWindow();
        return (double) window.getWidth() / window.getHeight();
    }

    // --- HUD ---

    private void renderTurn(GuiGraphics g, ClientGame game) {
        Component turn = Component.translatable("civicraft.board.turn", game.state().turn());
        Component who = game.viewer() < 0 ? Component.translatable("civicraft.board.observer")
                : Component.translatable("civicraft.faction." + game.faction(game.viewer()).id());
        int swatch = game.viewer() < 0 ? 0 : 12;
        int w = font.width(turn) + font.width(who) + 22 + swatch;
        if (game.viewer() >= 0 && MARGIN + w + 4 + STOCKS_WIDTH + 4 + GUIDE_WIDTH > width - MARGIN - TILE_WIDTH) {
            // No cabria al lado de los datos de la casilla.
            who = Component.translatable("civicraft.faction." + game.faction(game.viewer()).id() + ".short");
            w = font.width(turn) + font.width(who) + 34;
        }
        Ui.panel(g, MARGIN, MARGIN, w, 20);
        if (game.viewer() >= 0) {
            g.fill(MARGIN + 7, MARGIN + 6, MARGIN + 15, MARGIN + 14, 0xFF000000 | GameSetup.playerColor(game.viewer()));
        }
        g.drawString(font, who, MARGIN + 7 + swatch, MARGIN + 6, Ui.PARCHMENT, true);
        g.drawString(font, turn, MARGIN + w - 7 - font.width(turn), MARGIN + 6, Ui.GOLD, true);
        if (game.viewer() >= 0) {
            renderStocks(g, game, MARGIN + w + 4);
        }
        guide.setX(MARGIN + w + 4 + (game.viewer() < 0 ? 0 : STOCKS_WIDTH + 4));
    }

    /** Yacimientos que explota el jugador de cada recurso estrategico. */
    private void renderStocks(GuiGraphics g, ClientGame game, int x) {
        List<Resource> resources = Arrays.stream(Resource.values()).filter(r -> r.strategic).toList();
        Ui.panel(g, x, MARGIN, STOCKS_WIDTH, 20);
        for (Resource resource : resources) {
            int count = game.state().sources(game.viewer(), resource, game.board().map());
            g.renderItem(ResourceIcons.of(resource), x + 5, MARGIN + 2);
            g.drawString(font, String.valueOf(count), x + 23, MARGIN + 6, count > 0 ? Ui.PARCHMENT : Ui.MUTED, true);
            x += 30;
        }
    }

    /** Icono de cada recurso descubierto, al pie de su casilla. Los estrategicos llevan marco dorado. */
    private void renderResources(GuiGraphics g, ClientGame game) {
        if (!game.showResources()) {
            return;
        }
        g.pose().pushPose();
        g.pose().translate(0, 0, -30); // detras de los carteles
        for (int tile = 0; tile < game.board().grid().tileCount(); tile++) {
            Resource resource = game.board().map().tile(tile).resource();
            if (resource == Resource.NONE || !game.isUncovered(tile) || game.state().cityAt(tile) != null) {
                continue;
            }
            Vec2 at = onScreen(game, tile, 0.5, 6.2, width, height);
            int x = (int) at.x - 5;
            int y = (int) at.y - 5;
            if (x < -10 || x > width || y < -10 || y > height) {
                continue;
            }
            g.fill(x - 1, y - 1, x + 11, y + 11, Ui.INK);
            Ui.frame(g, x - 2, y - 2, 14, 14, resource.strategic ? Ui.GOLD : Ui.BRONZE_DARK);
            g.pose().pushPose();
            g.pose().translate(x, y, -148); // los objetos se dibujan 150 por delante
            g.pose().scale(0.625F, 0.625F, 1);
            g.renderItem(ResourceIcons.of(resource), 0, 0);
            g.pose().popPose();
        }
        g.pose().popPose();
    }

    /** Lo que se investiga y la idea que se madura, y cuanto les falta. Al pulsarlos se abre su arbol. */
    private void renderStudies(GuiGraphics g, ClientGame game, int mouseX, int mouseY) {
        if (game.viewer() < 0) {
            return;
        }
        Study<Technology> research = game.research();
        Technology technology = research.current();
        renderStudy(g, RESEARCH_Y, overResearch(game, mouseX, mouseY), game.state().needsResearch(game.viewer()), research, game.science(), Ui.TEAL,
                technology == null ? ResearchScreen.SCIENCE : ResearchScreen.icon(technology), technology == null ? null : ResearchScreen.name(technology),
                "civicraft.research", "I");
        Study<Idea> ideas = game.culture().study();
        Idea idea = ideas.current();
        renderStudy(g, CULTURE_Y, overCulture(game, mouseX, mouseY), game.state().needsIdea(game.viewer()), ideas, game.cultureIncome(), Ui.VIOLET,
                idea == null ? IdeaScreen.CULTURE : IdeaScreen.icon(idea), idea == null ? null : ClientGame.ideaName(idea), "civicraft.culture", "O");
    }

    private <T extends Lore<T>> void renderStudy(GuiGraphics g, int y, boolean lit, boolean waiting, Study<T> study, int income, int color, ItemStack icon,
            @Nullable Component name, String texts, String key) {
        T current = study.current();
        g.fill(MARGIN, y, MARGIN + PANEL_WIDTH, y + RESEARCH_HEIGHT, lit ? 0xFF33466A : Ui.INK);
        if (current != null) {
            int spent = Math.min(study.cost(current), study.progress().getOrDefault(current, 0) + study.spare());
            g.fill(MARGIN + 1, y + RESEARCH_HEIGHT - 3, MARGIN + 1 + (PANEL_WIDTH - 2) * spent / study.cost(current), y + RESEARCH_HEIGHT - 1, color);
        }
        Ui.frame(g, MARGIN, y, PANEL_WIDTH, RESEARCH_HEIGHT, lit || waiting ? Ui.GOLD : Ui.BRONZE);
        g.renderItem(icon, MARGIN + 2, y + 1);
        int turns = current == null ? -1 : study.turnsFor(current, income);
        Component side = turns >= 0 ? Component.translatable("civicraft.city.turns", turns) : Component.literal(key);
        int end = MARGIN + PANEL_WIDTH - 6 - font.width(side);
        Component text = name != null ? name : Component.translatable(texts + (waiting ? ".choose" : ".title"));
        float scale = Math.min(1, (float) (end - 4 - MARGIN - 21) / font.width(text));
        Ui.scaled(g, text, MARGIN + 21, y + 5 + 4 * (1 - scale), scale, waiting ? Ui.GOLD : Ui.PARCHMENT);
        g.drawString(font, side, end, y + 5, turns >= 0 ? color : Ui.MUTED, true);
    }

    private static boolean overStudy(@Nullable ClientGame game, int y, double mouseX, double mouseY) {
        return game != null && game.viewer() >= 0 && CityPanel.own(game) == null && mouseX >= MARGIN && mouseX < MARGIN + PANEL_WIDTH
                && mouseY >= y && mouseY < y + RESEARCH_HEIGHT;
    }

    private static boolean overResearch(@Nullable ClientGame game, double mouseX, double mouseY) {
        return overStudy(game, RESEARCH_Y, mouseX, mouseY);
    }

    private static boolean overCulture(@Nullable ClientGame game, double mouseX, double mouseY) {
        return overStudy(game, CULTURE_Y, mouseX, mouseY);
    }

    /** Boton del gobierno, al lado del de las ideas. Se ilumina si hay un hueco que llenar. */
    private void renderGovernment(GuiGraphics g, ClientGame game, int mouseX, int mouseY) {
        if (game.viewer() < 0) {
            return;
        }
        boolean lit = overGovernment(game, mouseX, mouseY);
        boolean waiting = game.state().needsPolicy(game.viewer());
        int x = victoryX(game);
        g.fill(x, CULTURE_Y, x + RESEARCH_HEIGHT + 2, CULTURE_Y + RESEARCH_HEIGHT, lit ? 0xFF33466A : Ui.INK);
        Ui.frame(g, x, CULTURE_Y, RESEARCH_HEIGHT + 2, RESEARCH_HEIGHT, lit || waiting ? Ui.GOLD : Ui.BRONZE);
        g.renderItem(GovernmentScreen.icon(game.culture().government()), x + 2, CULTURE_Y + 1);
        if (waiting || game.suitor() >= 0) {
            // Lo que piden los demas urge mas que un hueco libre.
            Component text = game.suitor() >= 0 ? Component.translatable(game.isOffering(game.suitor()) ? "civicraft.peoples.pick.deal" : "civicraft.peoples.pick") : Component.translatable("civicraft.government.pick");
            int left = playersX(game) + RESEARCH_HEIGHT + 2;
            g.fill(left, CULTURE_Y + 2, left + 10 + font.width(text), CULTURE_Y + RESEARCH_HEIGHT - 2, Ui.INK);
            g.drawString(font, text, left + 5, CULTURE_Y + 5, Ui.GOLD, true);
        }
        if (lit) {
            g.renderTooltip(font, Component.translatable("civicraft.government.button", GovernmentScreen.name(game.culture().government())), mouseX, mouseY);
        }
    }

    private static boolean overGovernment(@Nullable ClientGame game, double mouseX, double mouseY) {
        return game != null && game.viewer() >= 0 && CityPanel.own(game) == null && mouseX >= victoryX(game) && mouseX < victoryX(game) + RESEARCH_HEIGHT + 2
                && mouseY >= CULTURE_Y && mouseY < CULTURE_Y + RESEARCH_HEIGHT;
    }

    /** Boton de los demas pueblos, al lado del del gobierno. Se ilumina si alguno espera respuesta, y se pone rojo en guerra. */
    private void renderPeoples(GuiGraphics g, ClientGame game, int mouseX, int mouseY) {
        boolean lit = overPeoples(game, mouseX, mouseY);
        int x = playersX(game);
        boolean war = game.viewer() >= 0 && game.state().diplomacy().enemies(game.viewer()).stream().anyMatch(game::isAround);
        g.fill(x, CULTURE_Y, x + RESEARCH_HEIGHT + 2, CULTURE_Y + RESEARCH_HEIGHT, lit ? 0xFF33466A : Ui.INK);
        Ui.frame(g, x, CULTURE_Y, RESEARCH_HEIGHT + 2, RESEARCH_HEIGHT, lit || game.suitor() >= 0 ? Ui.GOLD : war ? 0xFFC24A3A : Ui.BRONZE);
        g.renderItem(new ItemStack(war ? Items.IRON_SWORD : Items.WRITABLE_BOOK), x + 2, CULTURE_Y + 1);
        if (lit) {
            g.renderTooltip(font, game.suitor() >= 0 ? Component.translatable(game.isOffering(game.suitor()) ? "civicraft.notice.deal.offer" : "civicraft.notice.peace.offer", game.playerName(game.suitor()))
                    : Component.translatable("civicraft.peoples.open"), mouseX, mouseY);
        }
    }

    private static boolean overPeoples(@Nullable ClientGame game, double mouseX, double mouseY) {
        return game != null && CityPanel.own(game) == null && mouseX >= playersX(game) && mouseX < playersX(game) + RESEARCH_HEIGHT + 2
                && mouseY >= CULTURE_Y && mouseY < CULTURE_Y + RESEARCH_HEIGHT;
    }

    /** Boton de la corona, al lado del de tecnologias. */
    private void renderVictory(GuiGraphics g, ClientGame game, int mouseX, int mouseY) {
        boolean lit = overVictory(game, mouseX, mouseY);
        int x = victoryX(game);
        g.fill(x, RESEARCH_Y, x + RESEARCH_HEIGHT + 2, RESEARCH_Y + RESEARCH_HEIGHT, lit ? 0xFF33466A : Ui.INK);
        Ui.frame(g, x, RESEARCH_Y, RESEARCH_HEIGHT + 2, RESEARCH_HEIGHT, lit ? Ui.GOLD : Ui.BRONZE);
        Ui.crown(g, x + 5, RESEARCH_Y + 5, lit ? 0xFFFFFFFF : Ui.GOLD);
        if (lit) {
            g.renderTooltip(font, Component.translatable("civicraft.victory.open"), mouseX, mouseY);
        }
    }

    private static int victoryX(ClientGame game) {
        return MARGIN + (game.viewer() < 0 ? 0 : PANEL_WIDTH + 4); // quien observa no tiene panel de tecnologias
    }

    private static boolean overVictory(@Nullable ClientGame game, double mouseX, double mouseY) {
        return game != null && CityPanel.own(game) == null && mouseX >= victoryX(game) && mouseX < victoryX(game) + RESEARCH_HEIGHT + 2
                && mouseY >= RESEARCH_Y && mouseY < RESEARCH_Y + RESEARCH_HEIGHT;
    }

    /** Boton de los jugadores y, si hay mas de uno, el color de cada uno: con marca, ha terminado; apagado, no esta. */
    private void renderPlayers(GuiGraphics g, ClientGame game, int mouseX, int mouseY) {
        boolean lit = overPlayers(game, mouseX, mouseY);
        int x = playersX(game);
        g.fill(x, RESEARCH_Y, x + playersWidth(game), RESEARCH_Y + RESEARCH_HEIGHT, lit ? 0xFF33466A : Ui.INK);
        Ui.frame(g, x, RESEARCH_Y, playersWidth(game), RESEARCH_HEIGHT, lit ? Ui.GOLD : Ui.BRONZE);
        Ui.people(g, x + 5, RESEARCH_Y + 4, lit ? 0xFFFFFFFF : Ui.GOLD);
        x += PIPS;
        int step = pip(game);
        int size = step - 2;
        for (int player : pips(game)) {
            Table.Seat seat = game.table().seats().get(player);
            boolean away = !seat.present() || !game.race().isAlive(player);
            int color = GameSetup.playerColor(player);
            g.fill(x, RESEARCH_Y + 9 - size / 2, x + size, RESEARCH_Y + 9 + size / 2, away ? 0xFF000000 | (color & 0xFCFCFC) >> 2 : 0xFF000000 | color);
            Ui.frame(g, x, RESEARCH_Y + 9 - size / 2, size, size, player == game.viewer() ? 0xFFFFFFFF : 0xFF10131A);
            if (seat.ready()) {
                g.drawString(font, "✔", x + size / 2 - 3, RESEARCH_Y + 5, 0xFFFFFFFF, true);
            }
            x += step;
        }
        if (lit) {
            g.renderTooltip(font, Component.translatable("civicraft.players.open_screen"), mouseX, mouseY);
        }
    }

    /** Lo que ocupa cada color: con la mesa llena se aprietan para no llegar a los datos de la casilla. */
    private static int pip(ClientGame game) {
        return pips(game).size() > 6 ? PIP - 2 : PIP;
    }

    /** Jugadores que lleva alguien, si son varios. */
    private static List<Integer> pips(ClientGame game) {
        List<Integer> taken = IntStream.range(0, game.table().seats().size())
                .filter(player -> !game.table().seats().get(player).isFree()).boxed().toList();
        return taken.size() < 2 ? List.of() : taken;
    }

    private static int playersX(ClientGame game) {
        return victoryX(game) + RESEARCH_HEIGHT + 6;
    }

    private static int playersWidth(ClientGame game) {
        List<Integer> pips = pips(game);
        return PIPS + (pips.isEmpty() ? 0 : 2 + pips.size() * pip(game));
    }

    private static boolean overPlayers(@Nullable ClientGame game, double mouseX, double mouseY) {
        return game != null && CityPanel.own(game) == null && mouseX >= playersX(game) && mouseX < playersX(game) + playersWidth(game)
                && mouseY >= RESEARCH_Y && mouseY < RESEARCH_Y + RESEARCH_HEIGHT;
    }

    private static int emeraldsX(ClientGame game) {
        return CityPanel.own(game) != null ? MARGIN + CityPanel.WIDTH + 6 : playersX(game) + playersWidth(game) + 4;
    }

    private boolean overEmeralds(@Nullable ClientGame game, double mouseX, double mouseY) {
        return game != null && mouseX >= emeraldsX(game) && mouseX < emeraldsX(game) + emeraldsWidth
                && mouseY >= RESEARCH_Y && mouseY < RESEARCH_Y + RESEARCH_HEIGHT;
    }

    /** Las esmeraldas reunidas y las que entran cada turno. Con una ciudad abierta, al lado de su lista. */
    private void renderEmeralds(GuiGraphics g, ClientGame game, int mouseX, int mouseY) {
        emeraldsWidth = 0;
        if (game.viewer() < 0) {
            return;
        }
        GameState.Budget budget = game.state().budget(game.viewer(), game.faction(game.viewer()), game.board().map());
        int hoard = game.state().emeraldsOf(game.viewer());
        if (budget.cities() == 0 && hoard == 0) {
            return;
        }
        Component text = Component.translatable("civicraft.board.emeralds", hoard, budget.income());
        int x = emeraldsX(game);
        int w = font.width(text) + 26;
        emeraldsWidth = w;
        g.fill(x, RESEARCH_Y, x + w, RESEARCH_Y + RESEARCH_HEIGHT, Ui.INK);
        Ui.frame(g, x, RESEARCH_Y, w, RESEARCH_HEIGHT, Ui.BRONZE);
        g.renderItem(new ItemStack(Items.EMERALD), x + 2, RESEARCH_Y + 1);
        g.drawString(font, text, x + 21, RESEARCH_Y + 5, Ui.EMERALD, true);
        if (overEmeralds(game, mouseX, mouseY)) {
            List<FormattedCharSequence> lines = new ArrayList<>();
            lines.add(Component.translatable("civicraft.board.emeralds.cities", budget.cities()).getVisualOrderText());
            lines.add(Component.translatable("civicraft.board.emeralds.troops", budget.wages(), budget.troops(), budget.free()).getVisualOrderText());
            if (budget.bonds() != 0) {
                lines.add(Component.translatable("civicraft.board.emeralds.bonds", budget.bonds()).getVisualOrderText());
            }
            if (budget.trade() != 0) {
                lines.add(Component.translatable("civicraft.board.emeralds.trade", budget.trade()).getVisualOrderText());
            }
            if (budget.pacts() != 0) {
                lines.add(Component.translatable("civicraft.board.emeralds.pacts", (budget.pacts() > 0 ? "+" : "") + budget.pacts()).getVisualOrderText());
            }
            lines.addAll(font.split(Component.translatable("civicraft.board.emeralds.hint").withStyle(ChatFormatting.GRAY), 200));
            g.renderTooltip(font, lines, mouseX, mouseY);
        }
    }

    /** Lista de lo que falta por hacer este turno. Cada linea lleva a su unidad o ciudad. */
    private void renderPending(GuiGraphics g, ClientGame game) {
        int y = PENDING_Y;
        for (ClientGame.Pending pending : visiblePending(game)) {
            Component text = pendingText(game, pending);
            boolean active = game.isSelected(pending);
            g.fill(MARGIN, y, MARGIN + font.width(text) + 14, y + PENDING_ROW - 1, Ui.INK);
            g.fill(MARGIN, y, MARGIN + 3, y + PENDING_ROW - 1, active ? Ui.GOLD : Ui.BRONZE_DARK);
            g.drawString(font, text, MARGIN + 8, y + 3, active ? Ui.GOLD : Ui.PARCHMENT, true);
            y += PENDING_ROW;
        }
    }

    private int pendingWidth(@Nullable ClientGame game) {
        return game == null ? 0 : visiblePending(game).stream().mapToInt(p -> font.width(pendingText(game, p)) + 18).max().orElse(0);
    }

    private static Component pendingText(ClientGame game, ClientGame.Pending pending) {
        return pending.unit() != null
                ? Component.translatable("civicraft.pending.unit",
                        ClientGame.unitName(pending.unit()))
                : Component.translatable(pending.armed() ? "civicraft.pending.armed" : "civicraft.pending.city", game.cityName(pending.city()));
    }

    private static List<ClientGame.Pending> visiblePending(ClientGame game) {
        List<ClientGame.Pending> pending = CityPanel.own(game) != null ? List.of()
                : game.pending().stream().filter(p -> p.council() == null).toList(); // de lo demas ya avisa su panel
        return pending.subList(0, Math.min(PENDING_MAX, pending.size()));
    }

    @Nullable
    private ClientGame.Pending pendingAt(ClientGame game, double mouseX, double mouseY) {
        List<ClientGame.Pending> pending = visiblePending(game);
        int row = (int) Math.floor((mouseY - PENDING_Y) / PENDING_ROW);
        return mouseX >= MARGIN && mouseX < MARGIN + 110 && row >= 0 && row < pending.size() ? pending.get(row) : null;
    }

    private void renderTileInfo(GuiGraphics g, ClientGame game) {
        if (game.hovered() < 0) {
            return;
        }
        if (!game.isUncovered(game.hovered())) {
            Component unknown = Component.translatable("civicraft.board.unexplored");
            int w = font.width(unknown) + 16;
            Ui.panel(g, width - MARGIN - w, MARGIN, w, 20);
            g.drawString(font, unknown, width - MARGIN - w + 8, MARGIN + 6, Ui.MUTED, true);
            return;
        }
        Tile tile = game.state().tile(game.hovered(), game.board().map());
        MutableComponent name = Guise.text("civicraft.terrain." + tile.terrain().id());
        if (tile.relief() != Relief.FLAT) {
            name.append(" · ").append(Component.translatable("civicraft.relief." + tile.relief().id()));
        }
        if (tile.feature() != Feature.NONE && tile.feature() != Feature.VOID) {
            name.append(" · ").append(Guise.text("civicraft.feature." + tile.feature().id()));
        }
        Improvement improvement = game.state().improvementAt(game.hovered());
        MutableComponent extra = Component.empty();
        if (tile.resource() != Resource.NONE) {
            extra.append(ClientGame.resourceName(tile.resource()));
        }
        if (improvement != null) {
            extra.append(tile.resource() == Resource.NONE ? "" : " · ").append(ClientGame.improvementName(improvement.kind()));
            if (improvement.pillaged()) {
                extra.append(" ").append(Component.translatable("civicraft.improvement.pillaged"));
            }
        }
        Road road = game.state().roadAt(game.hovered());
        if (road != null) {
            extra.append(tile.resource() == Resource.NONE && improvement == null ? "" : " · ")
                    .append(Component.translatable(road.rails() ? "civicraft.board.rails" : "civicraft.board.road"));
        }
        boolean camp = game.state().campAt(game.hovered()) != null;
        if (camp) {
            extra.append(Component.translatable("civicraft.board.camp"));
        }
        boolean gateway = tile.feature() == Feature.GATEWAY;
        if (gateway) {
            extra.append(Component.translatable("civicraft.board.gateway"));
        }
        boolean special = camp || gateway || road != null || tile.resource() != Resource.NONE || improvement != null;
        int player = Math.max(0, game.viewer());
        City land = game.state().territoryOf(game.hovered());
        boolean burns = tile.isPassable() && game.board().map().isScorching(game.hovered()) && (land == null || land.owner() != player);
        Component cost = tile.isPassable()
                ? Component.translatable("civicraft.board.cost", game.faction(player).movementCost(tile))
                        .append(burns ? Component.translatable("civicraft.board.burns").withColor(RED) : Component.empty())
                : Component.translatable(tile.isNavigable() ? "civicraft.board.navigable" : "civicraft.board.impassable");
        Component food = Component.translatable("civicraft.board.food", game.state().food(game.hovered(), game.board().map(), game.faction(player)));
        Component production = Component.translatable("civicraft.board.production",
                game.state().production(game.hovered(), game.board().map()));
        int yields = font.width(food) + 8 + font.width(production);
        int w = Math.max(Math.max(font.width(name), font.width(extra)), font.width(cost) + 10 + yields) + 16;
        int x = width - MARGIN - w;
        int last = MARGIN + (special ? 29 : 18);
        Ui.panel(g, x, MARGIN, w, last + 14 - MARGIN);
        g.drawString(font, name, x + 8, MARGIN + 7, Ui.PARCHMENT, true);
        g.drawString(font, extra, x + 8, MARGIN + 18, improvement != null && improvement.pillaged() ? RED : Ui.GOLD, true);
        g.drawString(font, cost, x + 8, last, tile.isPassable() || tile.isNavigable() ? Ui.TEAL : RED, true);
        g.drawString(font, food, x + w - 8 - yields, last, GREEN, true);
        g.drawString(font, production, x + w - 8 - font.width(production), last, 0xFFE39A5B, true);
    }

    /** Lo que pasara si la unidad seleccionada ataca la casilla que hay bajo el raton, o si la ciudad le dispara. */
    private void renderForecast(GuiGraphics g, ClientGame game) {
        Strike strike = game.strikes().get(game.hovered());
        if (strike == null || game.isFighting()) {
            if (!renderFerry(g, game) && !renderBorder(g, game)) {
                renderRoute(g, game);
            }
            return;
        }
        City city = game.state().cityAt(strike.target());
        Unit victim = game.state().unitAt(strike.target());
        boolean walled = city != null && city.walls() > 0;
        int health = walled ? city.walls() : city != null ? city.health() : victim.health();
        boolean robbery = city == null && victim.type() == UnitType.MERCHANT && (strike.captured() || strike.targetFalls()) && !strike.isVolley();
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable(strike.isVolley() ? "civicraft.strike.shoot" : "civicraft.strike.title",
                city != null ? game.cityName(city) : ClientGame.unitName(victim)).withColor(Ui.GOLD));
        lines.add(Component.translatable(walled
                ? strike.dealt() >= health ? "civicraft.strike.breaches" : "civicraft.strike.batters"
                : robbery ? "civicraft.strike.robs"
                : strike.captured()
                ? city != null ? "civicraft.strike.takes_city"
                : victim.type() == UnitType.CLERIC ? "civicraft.strike.silences" : "civicraft.strike.captures"
                : strike.targetFalls() ? city != null ? "civicraft.strike.breaks" : "civicraft.strike.kills"
                : strike.pushedTo() >= 0 ? victim.type() == UnitType.CLERIC ? "civicraft.strike.shoos" : "civicraft.strike.pushes"
                : "civicraft.strike.deals", robbery ? Caravan.LOOT : strike.dealt(), health).withColor(GREEN));
        if (strike.splash() > 0) {
            lines.add(Component.translatable("civicraft.strike.splash", ClientGame.unitName(game.state().unitAt(strike.behind())), strike.splash()).withColor(GREEN));
        }
        if (strike.isVolley()) {
            lines.add(Component.translatable(strike.from() == game.selectedCity().tile() ? "civicraft.strike.from_walls" : "civicraft.strike.from_barracks")
                    .withColor(Ui.PARCHMENT));
        } else {
            boolean raid = game.selected().type().isTransport();
            Unit fighter = raid ? game.selected().cargo() : game.selected();
            Unit guard = game.state().interceptor(fighter, strike.target(), game.board().map());
            if (guard != null) {
                lines.add(Component.translatable("civicraft.strike.guarded", ClientGame.unitName(guard)).withColor(RED));
            }
            lines.add(Component.translatable(strike.attackerFalls() ? "civicraft.strike.dies"
                    : strike.taken() == 0 ? "civicraft.strike.unharmed" : "civicraft.strike.takes",
                    strike.taken(), fighter.health()).withColor(strike.taken() == 0 ? Ui.PARCHMENT : RED));
            int siege = city == null && (strike.captured() || victim.type() == UnitType.CLERIC) ? 0
                    : game.state().siege(fighter, strike.target(), game.board().map());
            if (siege > 0) {
                lines.add(Component.translatable("civicraft.strike.siege", siege).withColor(Ui.GOLD));
            }
            if (raid && !strike.captured() || raid && city != null) {
                lines.add(Component.translatable("civicraft.strike.surf", GameState.SURF).withColor(RED));
            }
        }
        int w = lines.stream().mapToInt(font::width).max().orElse(0) + 16;
        // Con una ciudad abierta, a la derecha esta su panel: va donde estaba la indicacion de como disparar.
        int x = strike.isVolley() ? (width - w) / 2 : width - MARGIN - w;
        int y = strike.isVolley() ? HINT_Y : MARGIN + 45;
        Ui.panel(g, x, y, w, 10 + 11 * lines.size());
        for (int i = 0; i < lines.size(); i++) {
            g.drawString(font, lines.get(i), x + 8, y + 7 + 11 * i, Ui.PARCHMENT, true);
        }
    }

    /** Si el clic derecho en la casilla que hay bajo el raton haria subir o bajar a alguien de una barca, quien. */
    private boolean renderFerry(GuiGraphics g, ClientGame game) {
        boolean landing = game.landings().contains(game.hovered());
        if (!landing && game.ferryAt(game.hovered()) == null) {
            return false;
        }
        Unit passenger = landing ? game.selected().cargo() : game.selected();
        Component text = Component.translatable(landing ? "civicraft.board.land" : "civicraft.board.embark", ClientGame.unitName(passenger));
        int w = font.width(text) + 16;
        Ui.panel(g, width - MARGIN - w, MARGIN + 45, w, 20);
        g.drawString(font, text, width - MARGIN - w + 8, MARGIN + 51, GREEN, true);
        return true;
    }

    /** Si lo que impide atacar o entrar en la casilla que hay bajo el raton es la paz, con quien. */
    private boolean renderBorder(GuiGraphics g, ClientGame game) {
        int peaceful = game.peacefulTarget(game.hovered());
        int gatekeeper = peaceful >= 0 ? -1 : game.gatekeeper(game.hovered());
        if (peaceful < 0 && gatekeeper < 0) {
            return false;
        }
        Component text = peaceful >= 0 ? Component.translatable("civicraft.board.peaceful", game.playerName(peaceful))
                : Component.translatable("civicraft.board.closed", game.playerName(gatekeeper));
        int w = font.width(text) + 16;
        Ui.panel(g, width - MARGIN - w, MARGIN + 45, w, peaceful >= 0 ? 31 : 20);
        g.drawString(font, text, width - MARGIN - w + 8, MARGIN + 51, Ui.GOLD, true);
        if (peaceful >= 0) {
            g.drawString(font, Component.translatable("civicraft.board.peaceful.hint"), width - MARGIN - w + 8, MARGIN + 62, Ui.MUTED, true);
        }
        return true;
    }

    /** Lo que gasta y cuando llega la unidad que iria por el camino dibujado. */
    private void renderRoute(GuiGraphics g, ClientGame game) {
        ClientGame.Route route = game.route();
        if (route == null) {
            return;
        }
        Component text = switch (route.turns()) {
            case 0 -> Component.translatable("civicraft.route.now", route.spent(), route.unit().movesLeft());
            case 1 -> Component.translatable("civicraft.route.tomorrow");
            default -> Component.translatable("civicraft.route.turns", route.turns());
        };
        int w = font.width(text) + 16;
        Ui.panel(g, width - MARGIN - w, MARGIN + 45, w, 20);
        g.drawString(font, text, width - MARGIN - w + 8, MARGIN + 51, route.turns() == 0 ? Ui.TEAL : Ui.GOLD, true);
    }

    /** Lo que cuesta entrar en cada casilla del camino. */
    private void renderTolls(GuiGraphics g, ClientGame game) {
        ClientGame.Route route = game.route();
        if (route == null || !route.active()) {
            return;
        }
        for (Journey.Leg leg : route.legs()) {
            Vec2 at = onScreen(game, leg.tile(), 0, -4.5, width, height);
            String text = String.valueOf(leg.cost());
            int x = (int) at.x - font.width(text) / 2;
            int y = (int) at.y;
            g.fill(x - 3, y - 2, x + font.width(text) + 2, y + 9, Ui.INK);
            g.drawString(font, text, x, y, leg.turn() == 0 ? Ui.TEAL : Ui.GOLD, true);
        }
    }

    /** Lo que cuesta cada casilla que se puede comprar. */
    private void renderPrices(GuiGraphics g, ClientGame game) {
        game.plots().forEach((tile, price) -> tag(g, game, tile, String.valueOf(price), Items.EMERALD, game.affords(price) ? Ui.EMERALD : Ui.MUTED));
    }

    /** Lo que daria el barrio que se esta colocando en cada casilla. Las mejores, en dorado. */
    private void renderYields(GuiGraphics g, ClientGame game) {
        Map<Integer, Integer> yields = game.placementYields();
        int best = yields.values().stream().mapToInt(Integer::intValue).max().orElse(0);
        Item icon = switch (game.placing()) {
            case CAMPUS -> Items.BOOK;
            case INDUSTRIAL_QUARTER -> Items.IRON_PICKAXE;
            case null, default -> Items.EMERALD;
        };
        yields.forEach((tile, yield) -> tag(g, game, tile, "+" + yield, icon, yield == best ? Ui.GOLD : Ui.MUTED));
    }

    /** Un cartelito con un icono y una cifra sobre una casilla. En gris, sin marco. */
    private void tag(GuiGraphics g, ClientGame game, int tile, String text, Item icon, int color) {
        Vec2 at = onScreen(game, tile, 0, 0, width, height);
        int w = font.width(text) + 15;
        int x = (int) at.x - w / 2;
        int y = (int) at.y - 6;
        g.fill(x, y, x + w, y + 13, Ui.INK);
        if (color != Ui.MUTED) {
            Ui.frame(g, x, y, w, 13, tile == game.hovered() ? 0xFFFFFFFF : color);
        }
        g.pose().pushPose();
        g.pose().translate(0, 0, -125); // los objetos se pintan por delante: que no atraviesen los paneles
        CityPanel.small(g, new ItemStack(icon), x + 2, y + 1);
        g.pose().popPose();
        g.drawString(font, text, x + 13, y + 3, color, true);
    }

    private void renderMinimap(GuiGraphics g, ClientGame game) {
        Ui.panel(g, mapX - 4, mapY - 4, mapWidth + 8, mapHeight + 8);
        // La vuelta que se ve es la que centra el mapa en la camara.
        double lap = game.board().grid().widthInBlocks();
        double pan = game.camera().x() / lap - 0.5;
        pan -= Math.floor(pan);
        g.fill(mapX, mapY, mapX + mapWidth, mapY + mapHeight, 0xFF0B0813);
        game.minimap().draw(g, mapX, mapY, mapWidth, mapHeight, pan);
        g.enableScissor(mapX, mapY, mapX + mapWidth, mapY + mapHeight);
        for (City city : game.state().cities()) {
            int color = GameSetup.playerColor(city.owner());
            for (int tile : city.territory()) {
                if (game.isUncovered(tile)) {
                    minimapMark(g, game, tile, pan, 1, 0xA0000000 | color);
                }
            }
            if (!game.isUncovered(city.tile())) {
                continue;
            }
            minimapMark(g, game, city.tile(), pan, 3, 0xFF10131A);
            minimapMark(g, game, city.tile(), pan, 2, 0xFF000000 | color);
        }
        for (Camp camp : game.state().camps()) {
            if (game.isUncovered(camp.tile())) {
                minimapMark(g, game, camp.tile(), pan, 3, 0xFFE0402F);
                minimapMark(g, game, camp.tile(), pan, 2, 0xFF10131A);
            }
        }
        for (Unit unit : game.state().units()) {
            minimapMark(g, game, unit.tile(), pan, 2, 0xFF10131A);
            minimapMark(g, game, unit.tile(), pan, 1, 0xFF000000 | GameSetup.playerColor(unit.owner()));
        }
        if (game.alarm() >= 0) {
            minimapMark(g, game, game.alarm(), pan, 5, 0xFFFFFFFF);
            minimapMark(g, game, game.alarm(), pan, 4, 0xFFFF3B2F);
        }
        Vec3 nw = game.camera().groundAt(0, 0, aspect());
        Vec3 se = game.camera().groundAt(1, 1, aspect());
        double halfWidth = (game.camera().x() - nw.x) * 0.85;
        int left = mapX + (int) ((0.5 - halfWidth / lap) * mapWidth);
        int right = mapX + (int) ((0.5 + halfWidth / lap) * mapWidth);
        int top = mapY + (int) (nw.z / game.board().grid().depthInBlocks() * mapHeight);
        int bottom = mapY + (int) (se.z / game.board().grid().depthInBlocks() * mapHeight);
        Ui.frame(g, left, top, right - left, bottom - top, 0xFFFFFFFF);
        g.disableScissor();
    }

    /** Cuadrado centrado en una casilla del minimapa. */
    private void minimapMark(GuiGraphics g, ClientGame game, int tile, double pan, int radius, int color) {
        HexGrid grid = game.board().grid();
        double u = HexGrid.centerX(grid.col(tile), grid.row(tile)) / grid.widthInBlocks() - pan;
        int x = mapX + (int) ((u - Math.floor(u)) * mapWidth);
        int y = mapY + (int) (HexGrid.centerZ(grid.row(tile)) / grid.depthInBlocks() * mapHeight);
        g.fill(x - radius, y - radius, x + radius, y + radius, color);
    }

    // --- Combate ---

    /** Barras de vida de las unidades heridas y cifras de dano de los golpes. */
    static void renderHealth(GuiGraphics g, ClientGame game, int width, int height) {
        Font font = Ui.font();
        for (Unit unit : game.state().units()) {
            int health = game.shown(unit).health();
            if (health < Unit.MAX_HEALTH && !game.isFighting(unit)) {
                Vec2 at = onScreen(game, unit.tile(), 1, 5.5, width, height);
                healthBar(g, (int) at.x - 11, (int) at.y, 22, (float) health / Unit.MAX_HEALTH, unit.poison() > 0);
            }
        }
        for (ClientGame.DamageMark mark : game.damageMarks()) {
            Vec2 at = onScreen(game, mark.tile(), 12 + 5 * mark.t(), 0, width, height);
            String text = "-" + mark.amount();
            int alpha = (int) (255 * Math.min(1, 2.2F * (1 - mark.t()))) << 24;
            if ((alpha >>> 24) > 8) { // con menos, la fuente lo dibuja opaco
                g.pose().pushPose();
                g.pose().translate(at.x, at.y, 0);
                g.pose().scale(2, 2, 1);
                g.drawString(font, text, -font.width(text) / 2, 0, alpha | 0xFF6A55, true);
                g.pose().popPose();
            }
        }
    }

    private static void healthBar(GuiGraphics g, int x, int y, int w, float share, boolean poisoned) {
        g.fill(x - 1, y - 1, x + w + 1, y + 3, 0xE0101218);
        g.fill(x, y, x + Math.max(1, Math.round(w * share)), y + 2, poisoned ? POISON : share > 0.6 ? GREEN : share > 0.3 ? 0xFFF2C14E : 0xFFE0503A);
    }

    /** Punto de la pantalla sobre una casilla, a {@code up} bloques del suelo y {@code south} al sur de su centro. */
    private static Vec2 onScreen(ClientGame game, int tile, double up, double south, int width, int height) {
        HexGrid grid = game.board().grid();
        int row = grid.row(tile);
        double x = grid.nearestCopyX(HexGrid.centerX(grid.col(tile), row), game.camera().x());
        double z = HexGrid.centerZ(row) + south;
        Vec2 at = game.camera().project(new Vec3(x, game.heightAt(x, z) + up, z), aspect());
        return new Vec2(at.x * width, at.y * height);
    }

    // --- Ciudades ---

    /** Cartel sobre cada ciudad: habitantes, nombre y lo que falta para el siguiente. */
    private void renderPlates(GuiGraphics g, ClientGame game) {
        plates.clear();
        HexGrid grid = game.board().grid();
        for (City city : game.shownCities()) {
            if (!game.isUncovered(city.tile())) {
                continue; // solo se conoce su frontera
            }
            int row = grid.row(city.tile());
            double x = grid.nearestCopyX(HexGrid.centerX(grid.col(city.tile()), row), game.camera().x());
            // Sobre la casa del norte: ni tapa a la guarnicion ni a quien este en la casilla de detras.
            double z = HexGrid.centerZ(row) - 5;
            Vec2 at = game.camera().project(new Vec3(x, TerrainShape.LAND_Y + 7, z), aspect());
            Component name = game.cityName(city);
            String population = String.valueOf(city.population());
            int box = Math.max(PLATE_HEIGHT, font.width(population) + 8);
            boolean capital = game.race().isCapital(city.tile());
            CityState free = CityState.of(city.owner());
            int crown = capital ? Ui.CROWN_WIDTH + 4 : free != null ? 11 : 0;
            int faith = city.religion() < 0 ? 0 : FaithIcons.SMALL + 3;
            int w = box + crown + font.width(name) + faith + 10;
            int px = (int) (at.x * width) - w / 2;
            int py = (int) (at.y * height) - PLATE_HEIGHT;
            if (px > width || px + w < 0 || py > height || py + PLATE_HEIGHT < 0) {
                continue;
            }
            City selected = game.selectedCity();
            int color = 0xFF000000 | GameSetup.playerColor(city.owner());
            g.fill(px, py, px + w, py + PLATE_HEIGHT, Ui.INK);
            g.fill(px, py, px + box, py + PLATE_HEIGHT, color);
            g.drawString(font, population, px + (box - font.width(population) + 1) / 2, py + 4, free != null ? 0xFF20160A : 0xFFFFFFFF, free == null);
            if (capital) {
                Ui.crown(g, px + box + 5, py + 3, Ui.GOLD);
            } else if (free != null) {
                Ui.item(g, CityPanel.emblem(free.trade), px + box + 3, py + 1, 10);
            }
            g.drawString(font, name, px + box + 5 + crown, py + 3, Ui.PARCHMENT, true);
            if (faith > 0) {
                FaithIcons.small(g, city.religion(), px + w - 5 - FaithIcons.SMALL, py + 2);
            }
            int track = w - box - 2;
            g.fill(px + box + 1, py + PLATE_HEIGHT - 3, px + box + 1 + track * city.food() / city.foodToGrow(game.faction(city.owner())),
                    py + PLATE_HEIGHT - 1, GREEN);
            Ui.frame(g, px - 1, py - 1, w + 2, PLATE_HEIGHT + 2,
                    selected != null && selected.tile() == city.tile() ? Ui.GOLD : Ui.BRONZE_DARK);
            int bar = py + PLATE_HEIGHT + 3;
            if (city.walls() > 0) {
                g.fill(px - 1, bar - 1, px + w + 1, bar + 3, 0xE0101218);
                g.fill(px, bar, px + Math.max(1, w * city.walls() / city.maxWalls()), bar + 2, STONE);
                bar += 4;
            }
            if (city.health() < City.MAX_HEALTH) {
                healthBar(g, px, bar, w, (float) city.health() / City.MAX_HEALTH, false);
            }
            plates.add(new Plate(city, px, py, w));
        }
    }

    /** El cartel de una expedicion que esta de camino. Al pulsarlo se va a su portal. */
    private record Voyage(int top, int bottom, int portal) {
    }

    /** Lo ancho de un cartel que se puede pulsar, a cada lado del centro. */
    private static final int VOYAGE_HALF = 90;
    private final List<Voyage> voyages = new ArrayList<>();

    @Nullable
    private Voyage voyageAt(double mouseX, double mouseY) {
        return Math.abs(mouseX - width / 2.0) > VOYAGE_HALF ? null
                : voyages.stream().filter(voyage -> mouseY >= voyage.top() && mouseY < voyage.bottom()).findFirst().orElse(null);
    }

    private void renderNotices(GuiGraphics g, ClientGame game) {
        // Sin ciudad abierta, debajo de los botones de las ideas y del gobierno.
        int y = game.viewer() >= 0 && CityPanel.own(game) == null ? Math.max(HINT_Y, CULTURE_Y + RESEARCH_HEIGHT + 3) : HINT_Y;
        voyages.clear();
        for (int player = 0; player < game.race().standings().size() && game.race().outcome() == null; player++) {
            City gate = game.state().launchpad(player);
            if (gate == null) {
                continue;
            }
            boolean own = player == game.viewer();
            int top = y;
            y = banner(g, own ? Component.translatable("civicraft.board.journey.own", gate.industry().journey())
                    : Component.translatable("civicraft.board.journey", game.playerName(player), gate.industry().journey()), y, own ? Ui.TEAL : RED);
            voyages.add(new Voyage(top, y - 2, gate.industry().siteOf(Project.END_PORTAL)));
        }
        if (game.placing() != null) {
            y = banner(g, game.placing().isWonder() ? Component.translatable("civicraft.city.place.wonder", Guise.text("civicraft.wonder.site." + game.placing().id()))
                    : Component.translatable(game.placing().isDistrict() ? "civicraft.city.place." + game.placing().id() : "civicraft.city.place"), y, Ui.TEAL);
        }
        if (game.isBrowsingLand()) {
            y = banner(g, Component.translatable("civicraft.city.land.choose"), y, Ui.EMERALD);
        }
        if (game.placing() == null && !game.isBrowsingLand() && game.selectedCity() != null && !game.strikes().isEmpty()
                && !game.strikes().containsKey(game.hovered()) && !game.isFighting()) {
            y = banner(g, Component.translatable("civicraft.city.shoot"), y, RED);
        }
        List<ClientGame.Notice> notices = game.notices();
        for (ClientGame.Notice notice : notices.subList(Math.max(0, notices.size() - 4), notices.size())) {
            y = banner(g, notice.text(), y, Ui.GOLD);
        }
    }

    /**
     * Cartel centrado. Se parte en lineas para no pisar los paneles de la ciudad abierta ni la lista de pendientes.
     *
     * @return la Y siguiente
     */
    private int banner(GuiGraphics g, Component text, int y, int color) {
        ClientGame game = ClientGame.current();
        int side = MARGIN + (game != null && CityPanel.own(game) != null ? CityPanel.WIDTH + 4 : pendingWidth(game));
        List<FormattedCharSequence> lines = font.split(text, width - 2 * side - 16);
        int w = lines.stream().mapToInt(font::width).max().orElse(0) + 16;
        int h = lines.size() * 10 + 10;
        Ui.panel(g, (width - w) / 2, y, w, h);
        for (int i = 0; i < lines.size(); i++) {
            g.drawString(font, lines.get(i), (width - font.width(lines.get(i))) / 2, y + 6 + i * 10, color, true);
        }
        return y + h + 2;
    }

    // --- Unidades ---

    /** Y de un panel de la altura dada apoyado sobre el boton de pasar turno. */
    private int panelY(int panelHeight) {
        return height - MARGIN - 22 - 4 - panelHeight;
    }

    private void renderUnit(GuiGraphics g, ClientGame game, int mouseX, int mouseY) {
        boolean raided = game.isRaided(); // que no tape el ataque
        Unit unit = raided || game.selected() == null ? null : game.shown(game.selected());
        action.visible = !raided && canAct(game);
        explore.visible = !raided && game.canExplore();
        Fusion fusion = raided ? null : fusion(game);
        merge.visible = fusion != null;
        if (merge.visible) {
            merge.setY(panelY(46) - 46 - (action.visible ? 22 : 0) - (explore.visible ? 22 : 0));
            merge.active = fusion.missing() == null;
            merge.setMessage(Ui.fit(fusion.missing() == null ? Component.translatable("civicraft.fusion.join", ClientGame.unitName(fusion.result()))
                    : Component.translatable("civicraft.problem.missing_technology", ClientGame.technologyName(fusion.missing())), PANEL_WIDTH - 8));
        }
        if (explore.visible) {
            boolean exploring = unit.order() == Order.EXPLORE;
            explore.setY(panelY(46) - (action.visible ? 68 : 46));
            explore.setSelected(exploring);
            explore.setMessage(Component.translatable(exploring ? "civicraft.order.explore.stop" : "civicraft.order.explore"));
        }
        skip.visible = sleep.visible = unit != null && unit.owner() == game.viewer();
        if (unit == null) {
            return;
        }
        int w = PANEL_WIDTH;
        int x = width - MARGIN - w;
        int y = panelY(46);
        Ui.panel(g, x, y, w, 46);
        g.fill(x + 5, y + 5, x + 37, y + 41, Ui.INK_LIGHT);
        Ui.frame(g, x + 5, y + 5, 32, 36, 0xFF000000 | GameSetup.playerColor(unit.owner()));
        g.enableScissor(x + 6, y + 6, x + 36, y + 40);
        Diorama.portrait(g, unit, game.look(unit.owner()), x + 6, y + 6, 1, Util.getMillis() % 3_600_000L / 1000F);
        g.disableScissor();
        Component name = ClientGame.unitName(unit);
        Ui.scaled(g, name, x + 42, y + 8, Math.min(1, (w - 48F) / font.width(name)), Ui.GOLD);
        Ui.paragraph(g, unit.owner() == game.viewer()
                ? Component.translatable(switch (unit.order()) {
                    case SLEEP -> "civicraft.order.asleep";
                    case EXPLORE -> "civicraft.order.exploring";
                    case TRAVEL -> "civicraft.order.traveling";
                    case TRADE -> "civicraft.order.trading";
                    default -> "civicraft.board.moves";
                },
                        unit.movesLeft(), game.state().movement(unit))
                : game.playerName(unit.owner()), x + 42, y + 19, w - 48, Ui.PARCHMENT);
        Component detail = unit.type() == UnitType.BUILDER ? Component.translatable("civicraft.unit.charges", unit.charges())
                : unit.type() == UnitType.CLERIC ? Component.translatable("civicraft.unit.sermons", unit.charges())
                : unit.type().isTransport() ? unit.cargo() == null ? Component.translatable("civicraft.unit.empty")
                : Component.translatable("civicraft.unit.cargo", ClientGame.unitName(unit.cargo()))
                : game.state().caravan(unit.id()) != null ? Component.translatable("civicraft.caravan.with", game.cityName(game.state().cityAt(game.state().caravan(unit.id()).to())))
                : unit.type().isCivilian() ? Component.translatable("civicraft.unit.civilian")
                : Component.translatable(unit.type().isRanged() ? "civicraft.unit.stats_ranged" : "civicraft.unit.stats", unit.health(), game.state().strength(unit, unit.tile(), game.board().setup(), game.board().map()));
        boolean fits = font.width(detail) <= w - 48;
        Ui.scaled(g, detail, x + 42, y + (fits ? 31 : 33), fits ? 1 : Ui.smallTextScale(), unit.poison() > 0 ? POISON : Ui.MUTED);
        if (mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + 46) {
            g.renderTooltip(font, font.split(game.unitDescription(unit), 170), mouseX, mouseY);
        }
        skip.active = unit.needsOrders();
        sleep.setMessage(Component.translatable(unit.order() == Order.SLEEP ? "civicraft.order.wake" : "civicraft.order.sleep"));
        sleep.active = unit.order() != Order.TRADE;
        Task task = game.task();
        if (game.merchant() != null) {
            boolean trading = unit.order() == Order.TRADE;
            boolean home = trading || game.state().depot(unit, game.board().map()) != null;
            action.active = trading || home && !game.ventures().isEmpty();
            action.setMessage(Component.translatable(trading ? "civicraft.caravan.close" : !home ? "civicraft.caravan.away"
                    : game.ventures().isEmpty() ? "civicraft.caravan.none" : "civicraft.caravan.open"));
        } else if (task != null) {
            action.active = task.problem() == null;
            action.setMessage(task.problem() == Task.Problem.MISSING_TECHNOLOGY
                    ? Component.translatable("civicraft.problem.missing_technology", ClientGame.technologyName(Technology.of(task.kind())))
                    : task.problem() != null ? Component.translatable("civicraft.task." + task.problem().id())
                    : task.action() == Task.Action.PREACH ? Component.translatable("civicraft.task.preach")
                    : Component.translatable("civicraft.task." + task.action().id(),
                            ClientGame.improvementName(task.kind())));
        } else if (action.visible) {
            FoundingProblem problem = game.foundingProblem();
            action.active = problem == null;
            action.setMessage(Component.translatable(problem == null ? "civicraft.board.found_city"
                    : "civicraft.founding." + problem.id()));
        }
    }

    // --- Entrada ---

    private boolean overHud(double mouseX, double mouseY) {
        ClientGame game = ClientGame.current();
        return overMinimap(mouseX, mouseY)
                || mouseX >= width - MARGIN - PANEL_WIDTH && mouseY >= height - MARGIN - 22
                || plateAt(mouseX, mouseY) != null || voyageAt(mouseX, mouseY) != null
                || overResearch(game, mouseX, mouseY) || overCulture(game, mouseX, mouseY) || overGovernment(game, mouseX, mouseY) || overVictory(game, mouseX, mouseY)
                || overPeoples(game, mouseX, mouseY) || overPlayers(game, mouseX, mouseY) || overEmeralds(game, mouseX, mouseY) || tips.contains(mouseX, mouseY)
                || game != null && cityPanel.contains(game, mouseX, mouseY)
                || game != null && pendingAt(game, mouseX, mouseY) != null
                || game != null && mouseX >= width - MARGIN - PANEL_WIDTH && mouseY >= panelTop(game);
    }

    /** Borde superior de lo que haya sobre el boton de pasar turno. */
    private int panelTop(ClientGame game) {
        Unit unit = game.selected();
        if (unit == null) {
            return height;
        }
        int rows = (canAct(game) ? 1 : 0) + (game.canExplore() ? 1 : 0) + (fusion(game) != null ? 1 : 0);
        return panelY(46) - (unit.owner() == game.viewer() ? 22 : 0) - (rows == 0 ? 0 : 2 + rows * 22);
    }

    @Nullable
    private City plateAt(double mouseX, double mouseY) {
        return plates.stream().filter(p -> p.contains(mouseX, mouseY)).map(Plate::city).findFirst().orElse(null);
    }

    private boolean overMinimap(double mouseX, double mouseY) {
        ClientGame game = ClientGame.current();
        return game != null && CityPanel.own(game) == null
                && mouseX >= mapX && mouseX < mapX + mapWidth && mouseY >= mapY && mouseY < mapY + mapHeight;
    }

    private void panWithKeys(ClientGame game) {
        long now = Util.getMillis();
        double amount = Math.min(0.1, (now - lastFrame) / 1000.0) * game.camera().distance();
        lastFrame = now;
        double dx = axis(minecraft.options.keyLeft, GLFW.GLFW_KEY_LEFT, minecraft.options.keyRight, GLFW.GLFW_KEY_RIGHT);
        double dz = axis(minecraft.options.keyUp, GLFW.GLFW_KEY_UP, minecraft.options.keyDown, GLFW.GLFW_KEY_DOWN);
        if (dx != 0 || dz != 0) {
            game.touch();
            game.camera().pan(dx * amount, dz * amount);
        }
    }

    private int axis(KeyMapping negative, int negativeKey, KeyMapping positive, int positiveKey) {
        return (isDown(positive) || isDown(positiveKey) ? 1 : 0) - (isDown(negative) || isDown(negativeKey) ? 1 : 0);
    }

    private boolean isDown(KeyMapping mapping) {
        return mapping.getKey().getType() == InputConstants.Type.KEYSYM && isDown(mapping.getKey().getValue());
    }

    private boolean isDown(int key) {
        return key >= 0 && InputConstants.isKeyDown(minecraft.getWindow().getWindow(), key);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        aimed = true;
        ClientGame game = ClientGame.current();
        if (game != null) {
            game.touch();
        }
        if (super.mouseClicked(mouseX, mouseY, button) || game == null) {
            setFocused(null); // que Intro y Espacio no repulsen el boton
            return true;
        }
        panned = false;
        if (button == 0 && overResearch(game, mouseX, mouseY)) {
            game.open(ClientGame.Council.SCIENCE);
        } else if (button == 0 && overCulture(game, mouseX, mouseY)) {
            game.open(ClientGame.Council.CULTURE);
        } else if (button == 0 && overGovernment(game, mouseX, mouseY)) {
            game.open(ClientGame.Council.GOVERNMENT);
        } else if (button == 0 && overVictory(game, mouseX, mouseY)) {
            game.openVictory();
        } else if (button == 0 && overPeoples(game, mouseX, mouseY)) {
            game.openPeoples();
        } else if (button == 0 && overPlayers(game, mouseX, mouseY)) {
            game.openPlayers();
        } else if (button == 0 && overEmeralds(game, mouseX, mouseY)) {
            minecraft.setScreen(new GuideScreen(null, new Page(Topic.ECONOMY)));
        } else if (button == 0 && voyageAt(mouseX, mouseY) != null) {
            game.camera().lookAt(voyageAt(mouseX, mouseY).portal());
            panned = true;
        } else if (button == 0 && tips.click(game, mouseX, mouseY)) {
            panned = true;
        } else if (button == 0 && cityPanel.click(game, mouseX, mouseY)) {
            panned = true; // al soltar el boton no hay que elegir la casilla de detras
        } else if (button == 1 && (game.placing() != null || game.isBrowsingLand())) {
            game.cancelPlacing();
        } else if (button == 0 && overMinimap(mouseX, mouseY)) {
            draggingMinimap = true;
            lookAtMinimap(game, mouseX, mouseY);
        } else if (button == 1 && game.hovered() >= 0) {
            game.orderTo(game.hovered());
        }
        return true;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        ClientGame game = ClientGame.current();
        if (game == null || button != 0 && button != 2) {
            return false;
        }
        game.touch();
        if (draggingMinimap) {
            return true;
        }
        // El terreno sigue al raton
        Vec3 before = game.camera().groundAt((mouseX - dragX) / width, (mouseY - dragY) / height, aspect());
        Vec3 after = game.camera().groundAt(mouseX / width, mouseY / height, aspect());
        panned = true;
        game.camera().pan(before.x - after.x, before.z - after.z);
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        ClientGame game = ClientGame.current();
        if (game != null && button == 0 && aimed && !draggingMinimap && !panned) {
            City plate = plateAt(mouseX, mouseY);
            ClientGame.Pending pending = pendingAt(game, mouseX, mouseY);
            if (pending != null) {
                game.goTo(pending);
            } else if (game.placing() != null && game.placementSites().contains(game.hovered())) {
                game.placeAt(game.hovered());
            } else if (game.plots().containsKey(game.hovered())) {
                if (game.affords(game.plots().get(game.hovered()))) {
                    game.buyLand(game.hovered());
                }
            } else if (plate != null) {
                game.selectCity(plate);
            } else if (!overHud(mouseX, mouseY) && game.hovered() >= 0) {
                game.selectAt(game.hovered());
            }
        }
        draggingMinimap = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    private void lookAtMinimap(ClientGame game, double mouseX, double mouseY) {
        double lap = game.board().grid().widthInBlocks();
        BoardCamera camera = game.camera();
        camera.lookAt(camera.x() + ((mouseX - mapX) / mapWidth - 0.5) * lap,
                (mouseY - mapY) / mapHeight * game.board().grid().depthInBlocks());
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        ClientGame game = ClientGame.current();
        if (game != null) {
            game.touch();
            if (!cityPanel.scroll(game, mouseX, mouseY, scrollY)) {
                game.camera().zoom(scrollY);
            }
        }
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        ClientGame game = ClientGame.current();
        if (game == null) {
            return false;
        }
        game.touch();
        switch (key) {
            case GLFW.GLFW_KEY_SPACE -> game.order(Order.SKIP);
            case GLFW.GLFW_KEY_F -> toggleSleep();
            case GLFW.GLFW_KEY_E -> game.toggleExploring();
            case GLFW.GLFW_KEY_ESCAPE -> {
                if (game.placing() != null || game.isBrowsingLand()) {
                    game.cancelPlacing();
                    return true;
                }
                if (game.selectedCity() != null) {
                    game.select(null);
                    return true;
                }
                minecraft.setScreen(null); // pauseGame no hace nada si ya hay una pantalla abierta
                minecraft.pauseGame(false);
            }
            case GLFW.GLFW_KEY_T -> // En diferido, para que la propia T no se escriba en el. Al cerrarse vuelve el tablero.
                    minecraft.tell(() -> minecraft.setScreen(new ChatScreen("")));
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> endTurn();
            case GLFW.GLFW_KEY_TAB -> game.selectNext();
            case GLFW.GLFW_KEY_I -> game.open(ClientGame.Council.SCIENCE);
            case GLFW.GLFW_KEY_O -> game.open(ClientGame.Council.CULTURE);
            case GLFW.GLFW_KEY_L -> game.open(ClientGame.Council.GOVERNMENT);
            case GLFW.GLFW_KEY_V -> game.openVictory();
            case GLFW.GLFW_KEY_P -> game.openPlayers();
            case GLFW.GLFW_KEY_N -> game.openPeoples();
            case GLFW.GLFW_KEY_H -> openGuide(game);
            case GLFW.GLFW_KEY_G -> game.toggleGrid();
            case GLFW.GLFW_KEY_B -> act(game);
            case GLFW.GLFW_KEY_U -> propose(game);
            case GLFW.GLFW_KEY_R -> game.toggleResources();
            case GLFW.GLFW_KEY_C -> {
                if (game.selected() != null) {
                    game.camera().lookAt(game.selected().tile());
                } else if (game.selectedCity() != null) {
                    game.camera().lookAt(game.selectedCity().tile());
                }
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    private void endTurn() {
        ClientGame game = ClientGame.current();
        if (game != null) {
            game.endTurn();
        }
    }
}
