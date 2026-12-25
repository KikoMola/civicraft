package io.github.kikomola.civicraft.client.screen;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import javax.annotation.Nullable;

import org.lwjgl.glfw.GLFW;

import io.github.kikomola.civicraft.client.ClientGame;
import io.github.kikomola.civicraft.client.Diorama;
import io.github.kikomola.civicraft.client.Look;
import io.github.kikomola.civicraft.core.Article;
import io.github.kikomola.civicraft.core.Bond;
import io.github.kikomola.civicraft.core.City;
import io.github.kikomola.civicraft.core.Deal;
import io.github.kikomola.civicraft.core.Diplomacy;
import io.github.kikomola.civicraft.core.Faction;
import io.github.kikomola.civicraft.core.GameState;
import io.github.kikomola.civicraft.core.Parley;
import io.github.kikomola.civicraft.core.Relation;
import io.github.kikomola.civicraft.core.Resource;
import io.github.kikomola.civicraft.core.Verdict;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** La mesa de negociar: a un lado lo que se da, al otro lo que se pide y, debajo, lo que contesta el otro. */
public class DealScreen extends Screen {
    private static final int MARGIN = 10;
    private static final int TOP = 26;
    private static final int GAP = 8;
    private static final int HEAD = 17;
    private static final int ROW = 17;
    /** Lo que ocupa la respuesta, abajo del todo. */
    private static final int TALK = 62;
    /** Lo que ocupa lo que es de los dos, entre las columnas y la respuesta. */
    private static final int BONDS = 20;
    private static final int BUTTON = 18;
    private static final int STEPPER = 13;
    private static final int GREEN = 0xFF9BD05A;
    private static final int RED = 0xFFE08A7A;

    private final int rival;
    /** Lo que pone cada uno: primero quien mira. */
    private final Side ours;
    private final Side theirs;
    /** La ultima propuesta del otro que se ha puesto sobre la mesa. */
    @Nullable
    private Deal seen;
    /** Si se ha cambiado algo y aun no se le ha preguntado que le parece. */
    private boolean asking = true;
    @Nullable
    private Verdict verdict;
    private UiButton sign;
    private UiButton even;
    private UiButton refuse;

    /** Lo que puede dar uno de los dos y lo que ha puesto. */
    private static final class Side {
        final int giver;
        final List<Article> chosen = new ArrayList<>();
        int scroll;

        Side(int giver) {
            this.giver = giver;
        }

        /** Lo que ha puesto de algo, o {@code null}. De esmeraldas solo hay una linea, sean las que sean. */
        @Nullable
        Article placed(Article article) {
            return chosen.stream().filter(other -> isCounted(article) ? other.kind() == article.kind() : other.equals(article)).findFirst().orElse(null);
        }

        void put(Article article, boolean in) {
            Article before = placed(article);
            if (before != null) {
                chosen.remove(before);
            }
            if (in) {
                chosen.add(article);
            }
        }
    }

    public DealScreen(int viewer, int rival) {
        super(Component.translatable("civicraft.deal.title"));
        this.rival = rival;
        this.ours = new Side(viewer);
        this.theirs = new Side(rival);
    }

    private static boolean isCounted(Article article) {
        return article.kind() == Article.Kind.EMERALDS || article.kind() == Article.Kind.TRIBUTE;
    }

    @Override
    protected void init() {
        int w = Math.min(120, width / 4);
        int x = width - MARGIN - 7 - w;
        int y = talkY() + 7;
        sign = addRenderableWidget(new UiButton(x, y, w, BUTTON, Component.empty(), UiButton.Style.PRIMARY, () -> ask(Verdict.Request.SIGN)));
        even = addRenderableWidget(new UiButton(x, y + BUTTON + 8, w, BUTTON, Component.translatable("civicraft.deal.even"), UiButton.Style.NORMAL, () -> ask(Verdict.Request.EVEN)));
        refuse = addRenderableWidget(new UiButton(x, y + BUTTON + 8, w, BUTTON, Component.empty(), UiButton.Style.NORMAL, () -> {
            ClientGame game = ClientGame.current();
            if (game != null) {
                game.talk(rival, Parley.REFUSE_DEAL);
                onClose();
            }
        }));
    }

    private int talkY() {
        return height - 8 - TALK;
    }

    private int bondsY() {
        return talkY() - 4 - BONDS;
    }

    private int columnWidth() {
        return (width - MARGIN * 2 - GAP) / 2;
    }

    private int columnX(Side side) {
        return side == ours ? MARGIN : MARGIN + columnWidth() + GAP;
    }

    private int rowsTop() {
        return TOP + HEAD + 5;
    }

    private int visibleRows() {
        return Math.max(1, (bondsY() - 4 - 4 - rowsTop()) / ROW);
    }

    // --- Lo que hay sobre la mesa ---

    private Deal deal(ClientGame game) {
        return new Deal(ours.giver, rival, game.state().turn(), ours.chosen, theirs.chosen);
    }

    @Nullable
    private Relation relation(ClientGame game) {
        return game.state().diplomacy().between(ours.giver, rival);
    }

    /** Lo que propone el otro y espera respuesta, o {@code null}. */
    @Nullable
    private Deal offer(ClientGame game) {
        Relation relation = relation(game);
        Deal offer = relation == null ? null : relation.trade().offer();
        return offer != null && offer.from() == rival ? offer : null;
    }

    private boolean isPerson(ClientGame game) {
        return !game.table().seats().get(rival).isFree();
    }

    private void ask(Verdict.Request request) {
        ClientGame game = ClientGame.current();
        if (game != null) {
            verdict = null;
            game.bargain(deal(game), request);
        }
    }

    /** Lo que contesta el otro. */
    public void hear(Verdict answer) {
        ClientGame game = ClientGame.current();
        if (game == null || answer.deal().to() != rival) {
            return;
        }
        if (answer.answer() == Verdict.Answer.SIGNED) {
            onClose();
            return;
        }
        verdict = answer;
        lay(answer.deal());
    }

    /** Pone un trato sobre la mesa. */
    private void lay(Deal deal) {
        ours.chosen.clear();
        ours.chosen.addAll(deal.givenBy(ours.giver));
        theirs.chosen.clear();
        theirs.chosen.addAll(deal.givenBy(rival));
        // Lo que es de los dos, siempre en el mismo sitio.
        List<Article> shared = theirs.chosen.stream().filter(article -> article.kind() == Article.Kind.BOND).toList();
        theirs.chosen.removeAll(shared);
        ours.chosen.addAll(shared);
    }

    @Override
    public void tick() {
        ClientGame game = ClientGame.current();
        if (game == null || relation(game) == null || !game.race().isAlive(rival)) {
            onClose();
            return;
        }
        Deal offer = offer(game);
        if (offer != null && !offer.equals(seen)) {
            seen = offer;
            lay(offer);
            asking = true;
        }
        if (asking) {
            asking = false;
            if (!isBare(game)) {
                ask(Verdict.Request.ASK);
            }
        }
    }

    /** Si no hay nada que preguntar: la mesa vacia solo dice algo en guerra. */
    private boolean isBare(ClientGame game) {
        return ours.chosen.isEmpty() && theirs.chosen.isEmpty() && !game.state().atWar(ours.giver, rival);
    }

    // --- Lo que se puede poner ---

    /** @param missing si no sabe como se pacta */
    private record Line(Article article, int most, boolean missing) {
    }

    private List<Line> lines(ClientGame game, Side side) {
        GameState state = game.state();
        int taker = side == ours ? rival : ours.giver;
        int purse = side == ours ? game.state().emeraldsOf(ours.giver) : game.race().standings().get(rival).might().emeralds();
        List<Line> lines = new ArrayList<>();
        for (Article.Kind kind : Article.Kind.values()) {
            if (kind == Article.Kind.BOND) {
                continue; // va aparte
            }
            if (!state.culture(ours.giver).has(kind.idea)) {
                // Lo que ha puesto el otro se ve aunque uno no sepa pactarlo.
                List<Article> placed = side.chosen.stream().filter(article -> article.kind() == kind).toList();
                placed.forEach(article -> lines.add(new Line(isCounted(article) ? new Article(kind, 0) : article, article.value(), false)));
                if (placed.isEmpty()) {
                    lines.add(new Line(new Article(kind, 0), 0, true));
                }
                continue;
            }
            List<Article> options = switch (kind) {
                case EMERALDS, TRIBUTE, MAPS, BORDERS -> List.of(new Article(kind, 0));
                case RESOURCE -> Arrays.stream(Resource.values()).filter(resource -> resource.strategic).map(resource -> new Article(kind, resource.ordinal())).toList();
                case CITY -> state.cities().stream().map(city -> new Article(kind, city.tile())).toList();
                case WAR -> game.acquaintances().stream().map(foe -> new Article(kind, foe)).toList();
                case BOND -> List.of();
            };
            for (Article option : options) {
                if (isCounted(option)) {
                    lines.add(new Line(option, kind == Article.Kind.EMERALDS ? purse : Deal.MAX_TRIBUTE, false));
                } else if (state.canGive(side.giver, taker, option, game.board().map())) {
                    lines.add(new Line(option, 0, false));
                }
            }
        }
        return lines;
    }

    private static Component name(ClientGame game, Article article) {
        String key = "civicraft.deal." + article.kind().id();
        return switch (article.kind()) {
            case EMERALDS, TRIBUTE, MAPS, BORDERS -> Component.translatable(key);
            case RESOURCE -> Component.translatable(key, ClientGame.resourceName(article.resource()));
            case CITY -> {
                City city = game.state().cityAt(article.value());
                yield Component.translatable(key, city == null ? Component.literal("?") : game.cityName(city));
            }
            case WAR -> Component.translatable(key, game.playerName(article.value()));
            case BOND -> ClientGame.bondName(article.bond());
        };
    }

    static ItemStack icon(Article article) {
        return switch (article.kind()) {
            case EMERALDS -> new ItemStack(Items.EMERALD);
            case TRIBUTE -> new ItemStack(Items.EMERALD_BLOCK);
            case RESOURCE -> article.resource() == Resource.NONE ? new ItemStack(Items.RAW_IRON) : ResourceIcons.of(article.resource());
            case MAPS -> new ItemStack(Items.FILLED_MAP);
            case BORDERS -> new ItemStack(Items.OAK_FENCE_GATE);
            case CITY -> new ItemStack(Items.BELL);
            case WAR -> new ItemStack(Items.IRON_SWORD);
            case BOND -> icon(article.bond());
        };
    }

    // --- Lo que es de los dos ---

    static ItemStack icon(Bond.Kind kind) {
        return new ItemStack(switch (kind) {
            case FRIENDSHIP -> Items.POPPY;
            case SCIENCE -> Items.BOOK;
            case TRADE -> Items.EMERALD;
            case WAR -> Items.IRON_SWORD;
            case FAITH -> Items.CANDLE;
        });
    }

    /** Lo que se puede proponer ahora: ser amigos y, a quien ya lo es, una alianza. */
    private List<Bond.Kind> bonds(ClientGame game) {
        Relation relation = relation(game);
        return relation == null || relation.war() ? List.of() : relation.bond() == null ? List.of(Bond.Kind.FRIENDSHIP) : Bond.Kind.alliances();
    }

    @Nullable
    private Bond.Kind bond() {
        return ours.chosen.stream().map(Article::bond).filter(Objects::nonNull).findFirst().orElse(null);
    }

    /** Por que no se puede proponer algo de eso, o {@code null} si se puede. */
    @Nullable
    private Component objection(ClientGame game, Bond.Kind kind) {
        Diplomacy diplomacy = game.state().diplomacy();
        Relation relation = relation(game);
        if (!game.state().culture(ours.giver).has(kind.idea)) {
            return Component.translatable("civicraft.bond.needs", ClientGame.ideaName(kind.idea));
        }
        if (relation == null || diplomacy.canBond(ours.giver, rival, kind, game.state().turn())) {
            return null;
        }
        if (relation.isAllied(kind)) {
            return Component.translatable("civicraft.bond.renew", relation.bond().until() - Bond.RENEWAL);
        }
        for (int player : new int[] {ours.giver, rival}) {
            int ally = diplomacy.ally(player, kind);
            if (ally >= 0) {
                return Component.translatable(player == ours.giver ? "civicraft.bond.taken.us" : "civicraft.bond.taken.them", game.playerName(ally));
            }
        }
        return Component.translatable("civicraft.bond.grudge", Bond.GRUDGE);
    }

    /** El recuadro de cada opcion, de izquierda a derecha. */
    private int bondsX() {
        return MARGIN + 7 + font.width(Component.translatable("civicraft.bond.title")) + 8;
    }

    private int bondWidth(int count) {
        return Math.min(120, (width - MARGIN - 4 - bondsX()) / Math.max(1, count));
    }

    @Nullable
    private Bond.Kind bondAt(ClientGame game, double mouseX, double mouseY) {
        List<Bond.Kind> bonds = bonds(game);
        int index = (int) Math.floor((mouseX - bondsX()) / bondWidth(bonds.size()));
        return mouseY < bondsY() || mouseY >= bondsY() + BONDS || index < 0 || index >= bonds.size() ? null : bonds.get(index);
    }

    private void renderBonds(GuiGraphics g, ClientGame game, int mouseX, int mouseY) {
        int y = bondsY();
        Ui.panel(g, MARGIN, y, width - MARGIN * 2, BONDS);
        g.drawString(font, Component.translatable("civicraft.bond.title"), MARGIN + 7, y + 6, Ui.GOLD, true);
        List<Bond.Kind> bonds = bonds(game);
        if (bonds.isEmpty()) {
            g.drawString(font, Component.translatable("civicraft.bond.peace"), bondsX(), y + 6, Ui.MUTED, true);
            return;
        }
        Relation relation = relation(game);
        int w = bondWidth(bonds.size()) - 4;
        Bond.Kind hovered = bondAt(game, mouseX, mouseY);
        for (int i = 0; i < bonds.size(); i++) {
            Bond.Kind kind = bonds.get(i);
            int x = bondsX() + i * (w + 4);
            boolean free = objection(game, kind) == null;
            boolean on = kind == bond();
            boolean current = relation.isAllied(kind);
            g.fill(x, y + 3, x + w, y + BONDS - 3, on ? 0xFF3A3520 : free && kind == hovered ? 0xFF26344E : 0x40000000);
            Ui.frame(g, x, y + 3, w, BONDS - 6, on ? Ui.GOLD : current ? GREEN : free ? Ui.BRONZE : Ui.BRONZE_DARK);
            g.pose().pushPose();
            g.pose().translate(x + 3, y + 4, 0);
            g.pose().scale(0.75F, 0.75F, 1);
            g.renderItem(icon(kind), 0, 0);
            g.pose().popPose();
            g.drawString(font, Ui.fit(Component.translatable("civicraft.bond." + kind.id() + ".short"), w - 22), x + 18, y + 6, on ? Ui.GOLD : current ? GREEN : free ? Ui.PARCHMENT : Ui.MUTED, true);
        }
    }

    /** Que da cada cosa y, si no se puede proponer, por que. */
    private void renderBondHint(GuiGraphics g, ClientGame game, int mouseX, int mouseY) {
        Bond.Kind kind = bondAt(game, mouseX, mouseY);
        if (kind == null) {
            return;
        }
        List<Component> lines = new ArrayList<>(List.of(ClientGame.bondName(kind).copy().withColor(Ui.GOLD & 0xFFFFFF)));
        String key = "civicraft.bond." + kind.id() + ".desc";
        lines.add(switch (kind) {
            case FRIENDSHIP, FAITH -> Component.translatable(key);
            case SCIENCE -> Component.translatable(key, Bond.SCIENCE_BONUS);
            case TRADE -> Component.translatable(key, Bond.TRADE_BONUS);
            case WAR -> Component.translatable(key, Bond.WAR_BONUS);
        });
        if (kind.isAlliance()) {
            lines.add(Component.translatable("civicraft.bond.alliance.desc"));
        }
        lines.add(Component.translatable("civicraft.bond.term", kind.term).withColor(Ui.MUTED & 0xFFFFFF));
        Component objection = objection(game, kind);
        if (objection != null) {
            lines.add(objection.copy().withColor(RED & 0xFFFFFF));
        }
        // Por encima, para no tapar lo que contesta el otro.
        List<FormattedCharSequence> text = lines.stream().flatMap(line -> font.split(line, 210).stream()).toList();
        g.renderTooltip(font, text, mouseX, bondsY() - 4 - text.size() * 10 + 12 - 2);
    }

    // --- Dibujo ---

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
        renderSide(g, game, ours, mouseX, mouseY);
        renderSide(g, game, theirs, mouseX, mouseY);
        renderBonds(g, game, mouseX, mouseY);
        renderTalk(g, game);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        ClientGame game = ClientGame.current();
        if (game == null) {
            return;
        }
        Deal offer = offer(game);
        boolean standing = offer != null && offer.matches(deal(game));
        boolean person = isPerson(game);
        boolean war = game.state().atWar(ours.giver, rival);
        sign.setMessage(Component.translatable(standing ? "civicraft.deal.sign" : war && ours.chosen.isEmpty() && theirs.chosen.isEmpty() ? "civicraft.peoples.offer" : "civicraft.deal.propose"));
        sign.active = verdict != null && (verdict.answer() == Verdict.Answer.YES || verdict.answer() == Verdict.Answer.PERSON);
        refuse.visible = offer != null || person && relation(game) != null && relation(game).trade().offer() != null;
        refuse.setMessage(Component.translatable(offer != null ? "civicraft.peoples.refuse" : "civicraft.deal.withdraw"));
        even.visible = !refuse.visible && !person;
        even.active = verdict != null && (verdict.answer() == Verdict.Answer.NO || verdict.answer() == Verdict.Answer.YES && verdict.balance() > 0);
        super.render(g, mouseX, mouseY, partialTick);
        g.fill(0, 0, width, 20, 0xE00C1322);
        g.fill(0, 20, width, 21, Ui.BRONZE);
        g.drawString(font, title, 10, 6, Ui.GOLD, true);
        Component hint = Component.translatable("civicraft.deal.hint");
        g.drawString(font, hint, width - 10 - font.width(hint), 6, Ui.MUTED, true);
        renderBondHint(g, game, mouseX, mouseY);
    }

    private void renderSide(GuiGraphics g, ClientGame game, Side side, int mouseX, int mouseY) {
        int x = columnX(side);
        int w = columnWidth();
        Ui.panel(g, x, TOP, w, bondsY() - 4 - TOP);
        Component purse = Component.translatable("civicraft.deal.purse", side == ours ? game.state().emeraldsOf(ours.giver) : game.race().standings().get(rival).might().emeralds());
        g.drawString(font, purse, x + w - 9 - font.width(purse), TOP + 7, 0xFF6FE08A, true);
        Ui.heading(g, Component.translatable(side == ours ? "civicraft.deal.ours" : "civicraft.deal.theirs"), x + 9, TOP + 7, w - 26 - font.width(purse));
        List<Line> lines = lines(game, side);
        int rows = visibleRows();
        List<Component> pacts = pacts(game, side);
        side.scroll = Math.clamp(side.scroll, 0, Math.max(0, lines.size() + pacts.size() - rows));
        for (int i = 0; i < rows; i++) {
            int index = i + side.scroll;
            int y = rowsTop() + i * ROW;
            if (index < lines.size()) {
                renderLine(g, game, side, lines.get(index), x + 6, y, w - 12, mouseX, mouseY);
            } else if (index - lines.size() < pacts.size()) {
                g.drawString(font, Ui.fit(pacts.get(index - lines.size()), w - 20), x + 10, y + 4, Ui.MUTED, true);
            }
        }
        int total = lines.size() + pacts.size();
        if (total > rows) {
            int track = rows * ROW;
            int size = Math.max(8, track * rows / total);
            int top = rowsTop() + (track - size) * side.scroll / (total - rows);
            g.fill(x + w - 4, top, x + w - 2, top + size, Ui.BRONZE);
        }
    }

    /** Lo que ya se esta dando por tratos anteriores. */
    private List<Component> pacts(ClientGame game, Side side) {
        Relation relation = relation(game);
        return relation == null ? List.of() : relation.trade().pacts().stream().filter(pact -> pact.giver() == side.giver).<Component>map(pact ->
                Component.translatable("civicraft.deal.pact", pact.article().kind() == Article.Kind.TRIBUTE
                        ? Component.translatable("civicraft.deal.tribute.pact", pact.article().value()) : pact.article().kind() == Article.Kind.RESOURCE
                        ? ClientGame.resourceName(pact.article().resource()) : name(game, pact.article()), pact.until())).toList();
    }

    private void renderLine(GuiGraphics g, ClientGame game, Side side, Line line, int x, int y, int w, int mouseX, int mouseY) {
        Article placed = side.placed(line.article());
        boolean lit = !line.missing() && mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + ROW - 1;
        g.fill(x, y, x + w, y + ROW - 1, placed != null ? 0xFF3A3520 : lit ? 0xFF26344E : 0x40000000);
        if (placed != null) {
            Ui.frame(g, x, y, w, ROW - 1, Ui.GOLD);
        }
        g.pose().pushPose();
        g.pose().translate(x + 3, y + 2, 0);
        g.pose().scale(0.75F, 0.75F, 1);
        g.renderItem(icon(line.article()), 0, 0);
        g.pose().popPose();
        int left = x + 19;
        if (line.missing()) {
            Component idea = Component.translatable("civicraft.deal.needs", ClientGame.ideaName(line.article().kind().idea));
            g.drawString(font, idea, x + w - 5 - font.width(idea), y + 4, Ui.BRONZE, true);
            g.drawString(font, Ui.fit(Component.translatable("civicraft.deal." + line.article().kind().id() + ".any"), w - 30 - font.width(idea)), left, y + 4, Ui.MUTED, true);
            return;
        }
        int room = w - 24;
        if (isCounted(line.article())) {
            int value = placed == null ? 0 : placed.value();
            Component number = Component.literal(String.valueOf(value));
            int right = x + w - 2;
            stepper(g, right - STEPPER, y + 2, "+", value < line.most(), mouseX, mouseY);
            stepper(g, right - STEPPER - 34 - STEPPER, y + 2, "-", value > 0, mouseX, mouseY);
            g.drawString(font, number, right - STEPPER - 17 - font.width(number) / 2, y + 4, value > 0 ? Ui.GOLD : Ui.MUTED, true);
            room -= STEPPER * 2 + 38;
        }
        g.drawString(font, Ui.fit(name(game, line.article()), room), left, y + 4, placed != null ? Ui.GOLD : Ui.PARCHMENT, true);
    }

    private void stepper(GuiGraphics g, int x, int y, String sign, boolean active, int mouseX, int mouseY) {
        boolean lit = active && mouseX >= x && mouseX < x + STEPPER && mouseY >= y && mouseY < y + STEPPER - 1;
        g.fill(x, y, x + STEPPER, y + STEPPER - 1, lit ? 0xFF33466A : Ui.INK_LIGHT);
        Ui.frame(g, x, y, STEPPER, STEPPER - 1, lit ? Ui.GOLD : active ? Ui.BRONZE : Ui.BRONZE_DARK);
        g.drawString(font, sign, x + (STEPPER - font.width(sign)) / 2 + 1, y + 2, active ? Ui.PARCHMENT : Ui.MUTED, true);
    }

    private void renderTalk(GuiGraphics g, ClientGame game) {
        int x = MARGIN;
        int y = talkY();
        int w = width - MARGIN * 2;
        Ui.panel(g, x, y, w, TALK);
        Faction faction = game.faction(rival);
        int side = TALK - 10;
        Look.of(faction).sky(g, x + 5, y + 5, side, side);
        g.enableScissor(x + 5, y + 5, x + 5 + side, y + 5 + side);
        Diorama.leader(g, faction, x + 5 + side * 0.5F, y + 5 + side * 1.12F, side / 3.2F, Util.getMillis() % 3_600_000L / 1000F);
        g.disableScissor();
        Ui.frame(g, x + 5, y + 5, side, side, 0xFF000000 | faction.accentColor);
        int left = x + side + 14;
        int room = sign.getX() - 8 - left;
        g.drawString(font, Ui.fit(isPerson(game) ? game.playerName(rival) : Component.translatable("civicraft.faction." + faction.id() + ".leader"), room), left, y + 8, Ui.GOLD, true);
        boolean war = game.state().atWar(ours.giver, rival);
        int next = Ui.paragraph(g, reply(game), left, y + 20, room, color()) + 3;
        if (war) {
            Ui.paragraph(g, Component.translatable("civicraft.deal.peace"), left, next, room, Ui.MUTED);
        } else if (ours.chosen.stream().anyMatch(article -> article.kind().lasting) || theirs.chosen.stream().anyMatch(article -> article.kind().lasting)) {
            Ui.paragraph(g, Component.translatable("civicraft.deal.term", Deal.TERM), left, next, room, Ui.MUTED);
        } else if (bond() != null) {
            Ui.paragraph(g, Component.translatable("civicraft.bond.term", bond().term), left, next, room, Ui.MUTED);
        }
    }

    private Component reply(ClientGame game) {
        Deal offer = offer(game);
        if (offer != null && offer.matches(deal(game)) && (verdict == null || verdict.answer() != Verdict.Answer.IMPOSSIBLE)) {
            return Component.translatable("civicraft.deal.reply.theirs", offer.turn() + Deal.OFFER - game.state().turn());
        }
        if (isBare(game)) {
            return Component.translatable("civicraft.deal.reply.empty");
        }
        if (verdict == null) {
            return Component.literal("…");
        }
        String key = "civicraft.deal.reply." + verdict.answer().name().toLowerCase(Locale.ROOT);
        if (verdict.answer() == Verdict.Answer.NEVER && bond() != null) {
            int trust = game.race().opinionOf(rival).total();
            return trust < bond().trust ? Component.translatable("civicraft.bond.distrust", bond().trust, trust) : Component.translatable("civicraft.bond.declined");
        }
        return switch (verdict.answer()) {
            case NO -> Component.translatable(key, -verdict.balance());
            case YES -> Component.translatable(verdict.balance() >= 10 ? key + ".glad" : key);
            case SIGNED, NEVER, IMPOSSIBLE, PERSON -> Component.translatable(key);
        };
    }

    private int color() {
        return verdict == null ? Ui.PARCHMENT : switch (verdict.answer()) {
            case YES, SIGNED -> GREEN;
            case NO -> Ui.GOLD;
            case NEVER, IMPOSSIBLE -> RED;
            case PERSON -> Ui.PARCHMENT;
        };
    }

    // --- Raton y teclas ---

    /** La linea de un lado que hay bajo el raton, o {@code null}. */
    @Nullable
    private Line lineAt(ClientGame game, Side side, double mouseX, double mouseY) {
        int row = (int) Math.floor((mouseY - rowsTop()) / ROW);
        if (mouseX < columnX(side) + 6 || mouseX >= columnX(side) + columnWidth() - 6 || row < 0 || row >= visibleRows()) {
            return null;
        }
        List<Line> lines = lines(game, side);
        Line line = row + side.scroll < lines.size() ? lines.get(row + side.scroll) : null;
        return line == null || line.missing() ? null : line;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        ClientGame game = ClientGame.current();
        Bond.Kind kind = game == null ? null : bondAt(game, mouseX, mouseY);
        if (kind != null) {
            boolean on = kind == bond();
            if (on || objection(game, kind) == null) {
                ours.chosen.removeIf(article -> article.kind() == Article.Kind.BOND);
                ours.put(Article.bond(kind), !on);
                asking = true;
                sign.playDownSound(minecraft.getSoundManager());
            }
            return true;
        }
        for (Side side : game == null ? List.<Side>of() : List.of(ours, theirs)) {
            Line line = lineAt(game, side, mouseX, mouseY);
            if (line == null) {
                continue;
            }
            if (isCounted(line.article())) {
                int right = columnX(side) + columnWidth() - 8;
                step(side, line, mouseX >= right - STEPPER ? 1 : mouseX >= right - STEPPER * 2 - 34 && mouseX < right - STEPPER - 34 ? -1 : 0);
            } else {
                side.put(line.article(), side.placed(line.article()) == null);
                asking = true;
            }
            sign.playDownSound(minecraft.getSoundManager());
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    /** Sube o baja una cantidad: de una en una lo de cada turno y de cinco en cinco lo demas, o cinco veces mas con Mayus. */
    private void step(Side side, Line line, int way) {
        Article placed = side.placed(line.article());
        int value = placed == null ? 0 : placed.value();
        int size = (line.article().kind() == Article.Kind.EMERALDS ? 5 : 1) * (hasShiftDown() ? 5 : 1);
        int next = Math.clamp(value + (long) way * size, 0, line.most());
        if (next != value) {
            side.put(new Article(line.article().kind(), next), next > 0);
            asking = true;
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        ClientGame game = ClientGame.current();
        for (Side side : game == null ? List.<Side>of() : List.of(ours, theirs)) {
            if (mouseX >= columnX(side) && mouseX < columnX(side) + columnWidth() && mouseY < bondsY()) {
                Line line = lineAt(game, side, mouseX, mouseY);
                if (line != null && isCounted(line.article())) {
                    step(side, line, (int) Math.signum(scrollY));
                } else {
                    side.scroll -= (int) Math.signum(scrollY);
                }
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == GLFW.GLFW_KEY_N) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(new PeoplesScreen(rival, false));
    }
}
