package io.github.kikomola.civicraft.client.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import javax.annotation.Nullable;

import io.github.kikomola.civicraft.client.ClientGame;
import io.github.kikomola.civicraft.client.Diorama;
import io.github.kikomola.civicraft.client.Look;
import io.github.kikomola.civicraft.core.Bond;
import io.github.kikomola.civicraft.core.Diplomacy;
import io.github.kikomola.civicraft.core.Faction;
import io.github.kikomola.civicraft.core.GameSetup;
import io.github.kikomola.civicraft.core.GameState;
import io.github.kikomola.civicraft.core.Opinion;
import io.github.kikomola.civicraft.core.Parley;
import io.github.kikomola.civicraft.core.Race;
import io.github.kikomola.civicraft.core.Relation;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.MutableComponent;
import org.lwjgl.glfw.GLFW;

/** Los pueblos que se conocen: como se esta con cada uno y lo que se le puede decir. */
public class PeoplesScreen extends Screen {
    private static final int MARGIN = 10;
    private static final int TOP = 30;
    private static final int BOTTOM = 20;
    private static final int LIST = 112;
    private static final int ROW = 21;
    private static final int BUTTON = 18;
    /** El ancho de una columna de la tabla que compara a los dos pueblos. */
    private static final int COLUMN = 44;
    /** Lo que ocupa lo que piensa el lider, debajo de su retrato. */
    private static final int THOUGHTS = 60;
    private static final int GREEN = 0xFF9BD05A;
    private static final int RED = 0xFFE08A7A;

    /** El pueblo elegido, o -1 para el primero. */
    private int chosen;
    /** Si ya se ha pulsado una vez declarar la guerra, y falta confirmarlo. */
    private boolean armed;
    /** Lo mismo, con dejar de ser amigos. */
    private boolean parting;
    private final List<UiButton> tabs = new ArrayList<>();
    private UiButton main;
    private UiButton denounce;
    private UiButton other;
    private UiButton haggle;

    /** @param chosen de quien se quiere hablar, o -1 @param armed si es para declararle la guerra */
    public PeoplesScreen(int chosen, boolean armed) {
        super(Component.translatable("civicraft.peoples.title"));
        this.chosen = chosen;
        this.armed = armed;
    }

    @Override
    protected void init() {
        ClientGame game = ClientGame.current();
        if (game == null) {
            return;
        }
        int third = (panelWidth() - 10 - 8) / 3;
        int y = height - BOTTOM - 7 - BUTTON;
        main = addRenderableWidget(new UiButton(panelX() + 5, y, third, BUTTON, Component.empty(), UiButton.Style.NORMAL, () -> press(game, true)));
        denounce = addRenderableWidget(new UiButton(panelX() + 9 + third, y, third, BUTTON, Component.translatable("civicraft.peoples.denounce"),
                UiButton.Style.NORMAL, () -> speakOut(game)));
        other = addRenderableWidget(new UiButton(panelX() + 13 + third * 2, y, third, BUTTON, Component.empty(), UiButton.Style.NORMAL, () -> press(game, false)));
        haggle = addRenderableWidget(new UiButton(panelX() + 5, y - BUTTON - 5, (int) (panelWidth() * 0.32), BUTTON, Component.empty(), UiButton.Style.NORMAL,
                () -> minecraft.setScreen(new DealScreen(game.viewer(), chosen))));
        refresh(game);
    }

    private static int panelX() {
        return MARGIN + LIST + 6;
    }

    private int panelWidth() {
        return width - MARGIN - panelX();
    }

    /** Pone al dia la lista y lo que se puede hacer: mientras se mira pueden cambiar las dos cosas. */
    private void refresh(ClientGame game) {
        List<Integer> known = game.acquaintances();
        if (!known.contains(chosen)) {
            chosen = known.isEmpty() ? -1 : known.getFirst();
            armed = false;
        }
        if (tabs.size() != known.size()) {
            tabs.forEach(this::removeWidget);
            tabs.clear();
            for (int i = 0; i < known.size(); i++) {
                tabs.add(addRenderableWidget(new Tab(game, MARGIN, TOP + i * ROW, i)));
            }
        }
        Relation relation = relation(game);
        main.visible = other.visible = relation != null && game.state().diplomacy().hasTalks() && game.state().isAlive(game.viewer());
        denounce.visible = main.visible && !relation.war();
        haggle.visible = main.visible;
        if (!main.visible) {
            return;
        }
        boolean offered = relation.trade().offer() != null && relation.trade().offer().from() == chosen;
        haggle.setMessage(Component.translatable(offered ? "civicraft.peoples.haggle.offered" : "civicraft.peoples.haggle"));
        haggle.setSelected(offered);
        haggle.active = !relation.war() || problem(game) != Relation.Problem.TOO_SOON;
        Bond bond = relation.bond();
        parting &= bond != null;
        denounce.active = bond != null || game.state().diplomacy().denounceProblem(game.viewer(), chosen) == null;
        denounce.setMessage(Component.translatable(bond == null ? "civicraft.peoples.denounce" : parting ? "civicraft.peoples.part.sure"
                : bond.isAlliance() ? "civicraft.peoples.part.allies" : "civicraft.peoples.part.friends"));
        denounce.setSelected(parting);
        if (relation.war()) {
            boolean asked = relation.isAsking(chosen);
            main.setMessage(Component.translatable(asked ? "civicraft.peoples.sign" : "civicraft.peoples.offer"));
            main.active = problem(game) == null;
            other.setMessage(Component.translatable("civicraft.peoples.refuse"));
            other.visible = asked;
        } else {
            boolean open = relation.isOpen(game.viewer());
            main.setMessage(Component.translatable(open ? "civicraft.peoples.borders.close" : "civicraft.peoples.borders.open"));
            main.active = !relation.isBound(game.viewer());
            other.setMessage(Component.translatable(armed ? "civicraft.peoples.war.sure" : "civicraft.peoples.war"));
            other.setSelected(armed);
            other.active = problem(game) == null;
        }
        main.setSelected(relation.war() && relation.isAsking(chosen));
        if (!relation.war()) {
            return;
        }
        other.active = true;
        other.setSelected(false);
    }

    /** Lo que se sabe de la relacion con el elegido, o {@code null} si quien mira no juega. */
    @Nullable
    private Relation relation(ClientGame game) {
        return chosen < 0 || game.viewer() < 0 ? null : game.state().diplomacy().between(game.viewer(), chosen);
    }

    /** Por que no se puede declarar la guerra o, si ya la hay, ofrecer la paz. */
    @Nullable
    private Relation.Problem problem(ClientGame game) {
        Diplomacy diplomacy = game.state().diplomacy();
        int turn = game.state().turn();
        return diplomacy.atWar(game.viewer(), chosen) ? diplomacy.peaceProblem(game.viewer(), chosen, turn) : diplomacy.warProblem(game.viewer(), chosen, turn);
    }

    /** El boton del medio: denunciarlo ante todos o, si es un amigo, dejar de serlo. */
    private void speakOut(ClientGame game) {
        Relation relation = relation(game);
        if (relation == null || relation.bond() == null) {
            game.talk(chosen, Parley.DENOUNCE);
        } else if (parting) {
            parting = false;
            game.talk(chosen, Parley.PART);
        } else {
            parting = true;
        }
    }

    private void press(ClientGame game, boolean first) {
        Relation relation = relation(game);
        if (relation == null) {
            return;
        }
        if (relation.war()) {
            game.talk(chosen, first ? Parley.OFFER_PEACE : Parley.REFUSE_PEACE);
        } else if (first) {
            game.talk(chosen, relation.stand(game.viewer()).opens() ? Parley.CLOSE_BORDERS : Parley.OPEN_BORDERS);
        } else if (armed) {
            armed = false;
            game.talk(chosen, Parley.DECLARE_WAR);
        } else {
            armed = true;
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fillGradient(0, 0, width, height, 0xD80A101C, 0xEC0A101C);
        ClientGame game = ClientGame.current();
        if (game == null) {
            return;
        }
        int h = height - TOP - BOTTOM;
        Ui.panel(g, panelX(), TOP, panelWidth(), h);
        if (chosen < 0) {
            Ui.paragraph(g, Component.translatable("civicraft.peoples.nobody"), panelX() + 9, TOP + 9, panelWidth() - 18, Ui.MUTED);
        } else {
            renderPeople(g, game, h);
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
        renderReasons(g, game, mouseX, mouseY);
        g.fill(0, 0, width, 20, 0xE00C1322);
        g.fill(0, 20, width, 21, Ui.BRONZE);
        g.drawString(font, title, 10, 6, Ui.GOLD, true);
        Component turn = Component.translatable("civicraft.board.turn", game.state().turn());
        g.drawString(font, turn, width - 10 - font.width(turn), 6, Ui.PARCHMENT, true);
        Component hint = Component.translatable("civicraft.victory.hint");
        g.drawString(font, hint, (width - font.width(hint)) / 2, height - 13, Ui.MUTED, true);
        ClientGame.Notice last = game.notices().isEmpty() ? null : game.notices().getLast();
        if (last != null) {
            // Lo que contesten, sin tener que volver al tablero.
            int w = Math.min(width - 160, font.width(last.text()) + 16);
            g.drawString(font, Ui.fit(last.text(), w), (width - Math.min(w, font.width(last.text()))) / 2, 6, Ui.TEAL, true);
        }
    }

    private void renderPeople(GuiGraphics g, ClientGame game, int h) {
        Faction faction = game.faction(chosen);
        int x = panelX();
        int sx = x + 5;
        int sy = TOP + 5;
        int sw = (int) (panelWidth() * 0.32);
        boolean person = !game.table().seats().get(chosen).isFree();
        boolean thinks = !person && relation(game) != null && game.state().diplomacy().hasTalks();
        int sh = h - 19 - BUTTON * 2 - (thinks ? THOUGHTS : 0);
        Look.of(faction).sky(g, sx, sy, sw, sh);
        g.enableScissor(sx, sy, sx + sw, sy + sh);
        Diorama.leader(g, faction, sx + sw * 0.52F, sy + sh * 0.76F, Math.min(sw / 4.6F, sh / 5.6F), Util.getMillis() % 3_600_000L / 1000F);
        g.disableScissor();
        Ui.frame(g, sx, sy, sw, sh, 0xFF000000 | faction.accentColor);
        if (thinks) {
            renderThoughts(g, game, faction, sx, sy + sh + 4, sw);
        }

        int tx = sx + sw + 9;
        int tw = x + panelWidth() - 9 - tx;
        String key = "civicraft.faction." + faction.id();
        g.fill(tx, TOP + 9, tx + 8, TOP + 17, 0xFF000000 | GameSetup.playerColor(chosen));
        Ui.heading(g, Component.translatable(key), tx + 12, TOP + 9, tw - 12);
        int y = Ui.paragraph(g, person ? Component.translatable("civicraft.peoples.person", game.playerName(chosen)) : Component.translatable(key + ".leader"),
                tx, TOP + 21, tw, Ui.MUTED) + 4;
        Relation relation = relation(game);
        if (relation != null) {
            y = Ui.paragraph(g, standing(game, relation), tx, y, tw, relation.war() ? RED : GREEN) + 4;
        }
        g.fill(tx, y, tx + tw, y + 1, Ui.BRONZE_DARK);
        y = renderMight(g, game, tx, y + 5, tw);
        if (relation != null && game.state().diplomacy().hasTalks()) {
            y = renderGrudges(g, relation.stand(chosen).grudge(), relation.stand(game.viewer()).grudge(), tx, y - 3, tw);
        }
        if (relation != null && !relation.war()) {
            y = fact(g, "civicraft.peoples.borders.theirs", relation.isOpen(chosen), tx, y, tw);
            y = fact(g, "civicraft.peoples.borders.ours", relation.isOpen(game.viewer()), tx, y, tw) + 3;
            Component advice = advice(game, relation);
            if ((armed || parting) && advice != null) {
                // A punto de declarar la guerra o de dejar tirado a alguien, lo que importa es lo que va a costar.
                Ui.paragraph(g, advice, tx, y, tw, Ui.GOLD);
                return;
            }
            Relation.Stand theirs = relation.stand(chosen);
            Relation.Stand ours = relation.stand(game.viewer());
            if (theirs.denounced() > 0) {
                y = Ui.paragraph(g, Component.translatable("civicraft.peoples.denounced.us", theirs.denounced()), tx, y, tw, RED) + 3;
            }
            if (ours.denounced() > 0) {
                y = Ui.paragraph(g, Component.translatable("civicraft.peoples.denounced.them", ours.denounced()), tx, y, tw, Ui.PARCHMENT) + 3;
            }
        }
        List<Component> foes = game.acquaintances().stream().filter(rival -> rival != chosen && game.state().diplomacy().atWar(rival, chosen))
                .map(game::playerName).toList();
        if (game.state().diplomacy().hasTalks() && !foes.isEmpty()) {
            y = Ui.paragraph(g, Component.translatable("civicraft.peoples.foes", ComponentUtils.formatList(foes, Component.literal(", "))), tx, y, tw, Ui.PARCHMENT) + 3;
        }
        List<Component> allies = game.state().diplomacy().allies(chosen).stream().filter(ally -> ally != game.viewer() && game.state().isAlive(ally)).map(game::playerName).toList();
        if (!allies.isEmpty()) {
            y = Ui.paragraph(g, Component.translatable("civicraft.peoples.allies", ComponentUtils.formatList(allies, Component.literal(", "))), tx, y, tw, Ui.PARCHMENT) + 3;
        }
        Component advice = advice(game, relation);
        if (advice != null) {
            Ui.paragraph(g, advice, tx, y, tw, Ui.GOLD);
        }
    }

    /** Lo que piensa el lider de quien mira, y lo que le gusta y le molesta de cualquiera. */
    private void renderThoughts(GuiGraphics g, ClientGame game, Faction faction, int x, int y, int w) {
        Opinion opinion = game.race().opinionOf(chosen);
        Component total = signed(opinion.total());
        g.drawString(font, Component.translatable("civicraft.mood." + opinion.mood().id()), x, y, color(opinion.mood()), true);
        g.drawString(font, total, x + w - font.width(total), y, color(opinion.mood()), true);
        g.fill(x, y + 10, x + w, y + 11, Ui.BRONZE_DARK);
        float scale = Ui.smallTextScale();
        g.pose().pushPose();
        g.pose().translate(x, y + 14, 0);
        g.pose().scale(scale, scale, 1);
        String key = "civicraft.agenda." + faction.id();
        int next = Ui.paragraph(g, Component.translatable("civicraft.agenda.likes", Component.translatable(key + ".likes")), 0, 0, (int) (w / scale), GREEN) + 3;
        Ui.paragraph(g, Component.translatable("civicraft.agenda.dislikes", Component.translatable(key + ".dislikes")), 0, next, (int) (w / scale), RED);
        g.pose().popPose();
    }

    /** Los motivos de lo que piensa el lider, con el raton encima. */
    private void renderReasons(GuiGraphics g, ClientGame game, int mouseX, int mouseY) {
        int bottom = height - BOTTOM - 14 - BUTTON * 2;
        if (chosen < 0 || mouseX < panelX() + 5 || mouseX >= panelX() + 5 + (int) (panelWidth() * 0.32) || mouseY < bottom - THOUGHTS || mouseY >= bottom
                || !game.table().seats().get(chosen).isFree() || game.race().opinions().isEmpty()) {
            return;
        }
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("civicraft.opinion.title").withColor(Ui.GOLD & 0xFFFFFF));
        for (Opinion.Reason reason : game.race().opinionOf(chosen).reasons()) {
            lines.add(signed(reason.value()).withColor((reason.value() > 0 ? GREEN : RED) & 0xFFFFFF)
                    .append(Component.literal("  ").append(Component.translatable("civicraft.opinion." + reason.motive().id())).withColor(Ui.PARCHMENT & 0xFFFFFF)));
        }
        if (lines.size() == 1) {
            lines.add(Component.translatable("civicraft.opinion.none").withColor(Ui.MUTED & 0xFFFFFF));
        }
        g.renderComponentTooltip(font, lines, mouseX, mouseY);
    }

    private static MutableComponent signed(int value) {
        return Component.literal((value > 0 ? "+" : "") + value);
    }

    private static int color(Opinion.Mood mood) {
        return switch (mood) {
            case HOSTILE -> RED;
            case WARY -> 0xFFE8B45A;
            case NEUTRAL -> Ui.PARCHMENT;
            case KIND -> GREEN;
            case FRIENDLY -> Ui.TEAL;
        };
    }

    /** Como se esta con el elegido. */
    private Component standing(ClientGame game, Relation relation) {
        if (!game.state().diplomacy().hasTalks()) {
            return Component.translatable("civicraft.peoples.total_war");
        }
        int truce = relation.truceLeft(game.state().turn());
        if (relation.bond() != null) {
            return Component.translatable("civicraft.peoples.bond", ClientGame.bondName(relation.bond().kind()), relation.bond().until());
        }
        if (!relation.war()) {
            return truce > 0 ? Component.translatable("civicraft.peoples.truce", truce) : Component.translatable("civicraft.peoples.peace", relation.since());
        }
        return relation.aggressor() < 0 ? Component.translatable("civicraft.peoples.at_war", relation.since())
                : Component.translatable(relation.aggressor() == game.viewer() ? "civicraft.peoples.at_war.ours" : "civicraft.peoples.at_war.theirs", relation.since());
    }

    /** Por que no se puede hacer algo, o lo que pasara si se hace. */
    @Nullable
    private Component advice(ClientGame game, @Nullable Relation relation) {
        if (relation == null || !main.visible) {
            return null;
        }
        if (relation.war() && relation.isAsking(chosen)) {
            return Component.translatable("civicraft.peoples.asks");
        }
        boolean winning = game.race().standings().get(chosen).journey() > 0;
        if (parting) {
            return winning ? Component.translatable("civicraft.peoples.part.excused") : Component.translatable("civicraft.peoples.part.cost", Bond.BETRAYAL, Bond.NOTICE);
        }
        Relation.Problem problem = problem(game);
        if (problem != null) {
            return switch (problem) {
                case TOO_SOON -> Component.translatable("civicraft.peoples.problem.too_soon", relation.since() + Relation.FIRST_TALKS);
                case WAITING -> Component.translatable(relation.isAsking(game.viewer()) ? "civicraft.peoples.problem.waiting" : "civicraft.peoples.problem.refused",
                        relation.stand(chosen).refused() + Relation.OFFER);
                case TRUCE, FRIENDS, UNKNOWN, TOTAL_WAR -> null; // ya se ha dicho arriba
            };
        }
        if (!armed || relation.war()) {
            return null;
        }
        Relation.Cause cause = game.state().diplomacy().cause(game.viewer(), chosen, game.state().turn(), winning);
        List<Component> defenders = game.state().diplomacy().defenders(chosen, game.viewer()).stream().filter(game.state()::isAlive).map(game::playerName).toList();
        return Component.translatable("civicraft.peoples.cause." + cause.name().toLowerCase(Locale.ROOT), cause.grievances)
                .append(relation.trade().pacts().isEmpty() ? Component.empty() : Component.literal(" ").append(Component.translatable("civicraft.peoples.war.broken", GameState.DEAL_BROKEN)))
                .append(" ").append(defenders.isEmpty() ? Component.translatable("civicraft.peoples.war.warning")
                        : Component.translatable("civicraft.peoples.war.defenders", ComponentUtils.formatList(defenders, Component.literal(", "))));
    }

    /** Lo que tiene cada uno, lado a lado. */
    private int renderMight(GuiGraphics g, ClientGame game, int x, int y, int w) {
        Race.Might theirs = game.race().standings().get(chosen).might();
        Race.Might ours = game.viewer() < 0 ? null : game.race().standings().get(game.viewer()).might();
        int right = x + w;
        if (ours != null) {
            Component them = Component.translatable("civicraft.peoples.them");
            Component you = Component.translatable("civicraft.victory.you");
            g.drawString(font, them, right - COLUMN - font.width(them), y, Ui.MUTED, true);
            g.drawString(font, you, right - font.width(you), y, Ui.MUTED, true);
            y += 11;
        }
        String[] names = {"cities", "army", "lore"};
        int[] left = {theirs.cities(), theirs.army(), theirs.lore()};
        int[] own = ours == null ? new int[3] : new int[] {ours.cities(), ours.army(), ours.lore()};
        for (int i = 0; i < names.length; i++) {
            g.drawString(font, Component.translatable("civicraft.peoples." + names[i]), x, y, Ui.PARCHMENT, true);
            String value = String.valueOf(left[i]);
            int side = ours == null ? right : right - COLUMN;
            g.drawString(font, value, side - font.width(value), y, ours == null || left[i] <= own[i] ? Ui.PARCHMENT : RED, true);
            if (ours != null) {
                String mine = String.valueOf(own[i]);
                g.drawString(font, mine, right - font.width(mine), y, own[i] > left[i] ? GREEN : Ui.PARCHMENT, true);
            }
            y += 11;
        }
        return y + 3;
    }

    /** Los agravios que se guardan uno a otro, como una fila mas de la tabla. */
    private int renderGrudges(GuiGraphics g, int theirs, int ours, int x, int y, int w) {
        g.drawString(font, Component.translatable("civicraft.peoples.grudges"), x, y, Ui.PARCHMENT, true);
        int right = x + w;
        for (int grudge : new int[] {ours, theirs}) {
            String text = String.valueOf(grudge);
            g.drawString(font, text, right - font.width(text), y, grudge >= Relation.JUST ? RED : grudge > 0 ? Ui.GOLD : Ui.MUTED, true);
            right -= COLUMN;
        }
        return y + 14;
    }

    private int fact(GuiGraphics g, String key, boolean open, int x, int y, int w) {
        Component state = Component.translatable(open ? "civicraft.peoples.borders.opened" : "civicraft.peoples.borders.closed");
        g.drawString(font, Component.translatable(key), x, y, Ui.PARCHMENT, true);
        g.drawString(font, state, x + w - font.width(state), y, open ? GREEN : Ui.MUTED, true);
        return y + 11;
    }

    /** Un pueblo de la lista, con como se esta con el. */
    private final class Tab extends UiButton {
        private final ClientGame game;
        private final int index;

        Tab(ClientGame game, int x, int y, int index) {
            super(x, y, LIST, ROW - 2, Component.empty(), Style.NORMAL, () -> {
                chosen = game.acquaintances().get(index);
                armed = false;
                parting = false;
            });
            this.game = game;
            this.index = index;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            List<Integer> known = game.acquaintances();
            if (index >= known.size()) {
                return;
            }
            int player = known.get(index);
            int x = getX();
            int y = getY();
            boolean on = player == chosen;
            g.fill(x, y, x + width, y + height, on || isHoveredOrFocused() ? 0xFF33466A : Ui.INK);
            g.fill(x, y, x + 4, y + height, 0xFF000000 | GameSetup.playerColor(player));
            Ui.frame(g, x, y, width, height, on ? Ui.GOLD : isHoveredOrFocused() ? Ui.PARCHMENT : Ui.BRONZE_DARK);
            Relation relation = game.viewer() < 0 ? null : game.state().diplomacy().between(game.viewer(), player);
            Component state = relation == null ? Component.empty() : Component.translatable(relation.war()
                    ? relation.isAsking(player) ? "civicraft.peoples.tag.asks" : "civicraft.peoples.tag.war"
                    : relation.bond() != null ? relation.isAllied() ? "civicraft.peoples.tag.allies" : "civicraft.peoples.tag.friends"
                    : relation.truceLeft(game.state().turn()) > 0 ? "civicraft.peoples.tag.truce" : "civicraft.peoples.tag.peace");
            g.drawString(font, Ui.fit(game.playerName(player), width - 18 - font.width(state)), x + 9, y + (height - 8) / 2, on ? Ui.GOLD : Ui.PARCHMENT, true);
            g.drawString(font, state, x + width - 5 - font.width(state), y + (height - 8) / 2,
                    relation != null && relation.war() ? relation.isAsking(player) ? Ui.GOLD : RED : GREEN, true);
        }
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (key == GLFW.GLFW_KEY_N) {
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
