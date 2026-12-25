package io.github.kikomola.civicraft.client.screen;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.annotation.Nullable;

import org.lwjgl.glfw.GLFW;

import io.github.kikomola.civicraft.client.ClientGame;
import io.github.kikomola.civicraft.client.Guise;
import io.github.kikomola.civicraft.core.Faction;
import io.github.kikomola.civicraft.core.Lore;
import io.github.kikomola.civicraft.core.Study;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Un arbol de cosas que aprender: una columna por edad, una fila por rama y lineas entre cada una y lo que pide. No cabe entero,
 * asi que se desplaza de lado.
 */
abstract class TreeScreen<T extends Lore<T>> extends Screen {
    private static final int TOP = 42;
    private static final int BOTTOM = 23;
    private static final int SIDE = 12;
    static final int GREEN = 0xFF9BD05A;
    private static final int LOCKED = 0xFF8A8474;
    private static final int WIRE = 0xFF4A4432;
    /** Madera, piedra, cobre, hierro, redstone, diamante, netherita y El End. */
    private static final int[] ERA_COLORS = {0xFFC99A5B, 0xFFA9ADB3, 0xFFE08A62, 0xFFDFE3E8, 0xFFF0685A, 0xFF5FE0D6, 0xFFA08D94, 0xFFE3E6A0};

    private record Node(int x, int y) {
    }

    private static final ItemStack SPARK = new ItemStack(Items.BLAZE_POWDER);
    /** Lado del icono que acompana a un coste. */
    private static final int COIN = 11;
    /** Lo que hay que arrastrar para que no cuente como un clic. */
    private static final int DRAG = 4;

    private final Tabs tab;
    /** Los textos propios de este arbol empiezan asi. */
    private final String texts;
    private final int eras;
    private final int rows;
    /** Color de los puntos con los que se aprende. */
    private final int color;
    private final ItemStack coin;
    /** Esquina de cada cosa, sin contar el desplazamiento. */
    private final Map<T, Node> nodes = new LinkedHashMap<>();
    private int nodeWidth;
    private int nodeHeight;
    /** Distancia entre dos columnas y entre dos filas. */
    private int stride;
    private int pitch;

    /** Cuanto se ha desplazado el arbol, y hasta donde va camino de hacerlo. */
    private double scroll;
    private double goal = -1;
    private double dragged = -1;
    private EditBox search;
    private String sought = "";

    TreeScreen(Tabs tab, String texts, int eras, int rows, int color, ItemStack coin) {
        super(tab.title());
        this.tab = tab;
        this.texts = texts;
        this.eras = eras;
        this.rows = rows;
        this.color = color;
        this.coin = coin;
    }

    /** Lo que se puede aprender en el mundo de la partida. */
    abstract List<T> topics();

    abstract Study<T> study(ClientGame game);

    /** Puntos por turno. */
    abstract int income(ClientGame game);

    abstract void learn(ClientGame game, T topic, boolean append);

    abstract Component nameOf(T topic);

    abstract Component description(T topic);

    abstract ItemStack iconOf(T topic);

    /** Lo que trae, para pintarlo al pie. */
    abstract List<ItemStack> unlocks(T topic, Faction faction);

    /** Una linea por cada cosa que trae. */
    abstract List<Component> gains(ClientGame game, T topic, Faction faction);

    /** Lo que la abarata, o {@code null}. */
    @Nullable
    abstract Component spark(ClientGame game, Study<T> study, T topic);

    @Override
    protected void init() {
        nodes.clear();
        int gap = Math.max(16, width / 32);
        nodeWidth = Math.clamp(width / 4 - gap, 112, 150);
        stride = nodeWidth + gap;
        pitch = Math.min(52, (height - TOP - BOTTOM) / rows);
        nodeHeight = Math.min(38, pitch - 3);
        int top = TOP + (height - TOP - BOTTOM - rows * pitch) / 2;
        for (T topic : topics()) {
            nodes.put(topic, new Node(SIDE + (topic.era() - 1) * stride, top + (topic.row() - 1) * pitch));
        }
        search = new EditBox(font, Tabs.width(font) + 8, 3, 110, 14, Component.translatable("civicraft.research.search"));
        search.setHint(Component.translatable("civicraft.research.search").withColor(Ui.MUTED & 0xFFFFFF));
        search.setMaxLength(24);
        search.setValue(sought);
        search.setResponder(this::seek);
        addRenderableWidget(search);
        if (goal < 0) { // recien abierta: por donde va el jugador
            goal = scroll = clamped((frontier() - 1.6) * stride);
        }
        goal = clamped(goal);
        scroll = clamped(scroll);
    }

    /** La edad de lo que se esta investigando o, sin plan, de lo primero que falta. */
    private int frontier() {
        ClientGame game = ClientGame.current();
        if (game == null) {
            return 1;
        }
        Study<T> study = study(game);
        return study.current() != null ? study.current().era()
                : nodes.keySet().stream().filter(topic -> !study.has(topic)).findFirst().map(Lore::era).orElse(1);
    }

    private double clamped(double x) {
        return Math.clamp(x, 0, Math.max(0, SIDE * 2 + eras * stride - (stride - nodeWidth) - width));
    }

    /** Lleva la vista hasta la primera que coincida con lo escrito. */
    private void seek(String text) {
        sought = text;
        if (!text.isBlank()) {
            nodes.keySet().stream().filter(this::matches).findFirst()
                    .ifPresent(topic -> goal = clamped(nodes.get(topic).x() - (width - nodeWidth) / 2.0));
        }
    }

    /** Si su nombre, lo que hace o lo que trae contiene lo que se busca. */
    private boolean matches(T topic) {
        ClientGame game = ClientGame.current();
        if (sought.isBlank() || game == null) {
            return true;
        }
        Faction faction = game.faction(Math.max(0, game.viewer()));
        List<Component> all = new ArrayList<>(gains(game, topic, faction));
        all.addAll(List.of(nameOf(topic), description(topic)));
        String wanted = plain(sought);
        return all.stream().anyMatch(text -> plain(text.getString()).contains(wanted));
    }

    /** En minusculas y sin tildes. */
    private static String plain(String text) {
        return Normalizer.normalize(text.strip().toLowerCase(Locale.ROOT), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        Tabs.background(g, width, height);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        ClientGame game = ClientGame.current();
        if (game == null) {
            return;
        }
        scroll = Math.abs(goal - scroll) < 0.5 ? goal : Mth.lerp(Math.min(1, 0.35 * minecraft.getTimer().getRealtimeDeltaTicks()), scroll, goal);
        Study<T> study = study(game);
        int points = income(game);
        Tabs.render(g, font, tab, mouseX, mouseY);
        Component income = Component.translatable(texts + ".income", points);
        g.drawString(font, income, width - 10 - font.width(income), 6, color, true);

        g.enableScissor(0, 21, width, height - BOTTOM + 2);
        for (int era = 1; era <= eras; era++) {
            int x = left(SIDE + (era - 1) * stride);
            g.drawString(font, eraName(era), x + 1, 26, ERA_COLORS[era - 1], true);
            g.fill(x, 36, x + nodeWidth, 38, ERA_COLORS[era - 1]);
        }
        T hovered = at(mouseX, mouseY);
        List<T> path = hovered == null || study.has(hovered) ? List.of() : study.pathTo(hovered);
        // Las lineas del camino, al final para que no las tapen las demas.
        for (boolean lit : new boolean[] {false, true}) {
            for (T topic : nodes.keySet()) {
                for (T need : topic.requires()) {
                    boolean onPath = path.contains(topic) && (path.contains(need) || study.has(need));
                    if (onPath == lit) {
                        wire(g, need, topic, onPath ? Ui.GOLD : study.has(need) ? GREEN : WIRE);
                    }
                }
            }
        }
        for (T topic : nodes.keySet()) {
            renderNode(g, game, study, points, topic, topic == hovered, path.contains(topic));
        }
        g.disableScissor();

        renderOverview(g, study);
        Component hint = Component.translatable(texts + ".hint");
        g.drawString(font, hint, (width - font.width(hint)) / 2, height - 11, Ui.MUTED, true);
        if (hovered != null) {
            g.renderTooltip(font, tooltip(game, study, points, hovered), mouseX, mouseY);
        }
    }

    private static Component eraName(int era) {
        return Guise.text("civicraft.research.era." + era);
    }

    private int left(int x) {
        return x - (int) Math.round(scroll);
    }

    /** Todas las edades en una franja: cuanto se sabe de cada una y que parte del arbol se esta viendo. */
    private void renderOverview(GuiGraphics g, Study<T> study) {
        int y = height - BOTTOM + 4;
        int w = (width - 2 * SIDE) / eras;
        for (int era = 1; era <= eras; era++) {
            int number = era;
            List<T> all = nodes.keySet().stream().filter(topic -> topic.era() == number).toList();
            int known = (int) all.stream().filter(study::has).count();
            int x = SIDE + (era - 1) * w;
            g.fill(x, y, x + w - 2, y + 5, 0xFF1B2334);
            g.fill(x, y, x + (w - 2) * known / Math.max(1, all.size()), y + 5, ERA_COLORS[era - 1]);
        }
        int total = eras * stride;
        int from = SIDE + (int) (w * eras * scroll / total);
        int to = Math.min(SIDE + w * eras, SIDE + (int) (w * eras * (scroll + width - 2 * SIDE) / total));
        Ui.frame(g, from - 2, y - 2, to - from + 2, 9, Ui.PARCHMENT);
    }

    /** Del borde derecho de una al izquierdo de la otra, con el codo entre ambas. */
    private void wire(GuiGraphics g, T from, T to, int color) {
        Node a = nodes.get(from);
        Node b = nodes.get(to);
        int start = left(a.x() + nodeWidth);
        int end = left(b.x());
        int y1 = a.y() + nodeHeight / 2;
        // Cada una dobla en su propia vertical: si no, no se sabria a cual sigue cada linea.
        int middle = end - (stride - nodeWidth) * from.row() / (rows + 1);
        // Quien pide varias recibe cada linea a su altura.
        int entry = to.requires().indexOf(from);
        int y2 = b.y() + nodeHeight * (entry + 1) / (to.requires().size() + 1);
        g.fill(start, y1, middle + 1, y1 + 1, color);
        g.fill(middle, Math.min(y1, y2), middle + 1, Math.max(y1, y2) + 1, color);
        g.fill(middle, y2, end, y2 + 1, color);
    }

    private void renderNode(GuiGraphics g, ClientGame game, Study<T> study, int points, T topic, boolean lit, boolean onPath) {
        Node node = nodes.get(topic);
        int x = left(node.x());
        int y = node.y();
        if (x + nodeWidth < 0 || x > width) {
            return;
        }
        boolean known = study.has(topic);
        boolean current = study.current() == topic;
        boolean ready = study.canStart(topic);
        int place = study.plan().indexOf(topic);
        if (topic.era() == eras) {
            Ui.stars(g, x, y, nodeWidth, nodeHeight, known ? 1 : lit ? 0.8F : ready || current ? 0.6F : 0.3F);
        } else {
            g.fill(x, y, x + nodeWidth, y + nodeHeight, known ? 0xFF1D3326 : lit ? 0xFF33466A : ready || current ? Ui.INK_LIGHT : 0xFF151D2C);
        }
        int spent = study.progress().getOrDefault(topic, 0) + (current ? study.spare() : 0);
        if (!known && spent > 0) {
            int bar = nodeWidth * Math.min(spent, study.cost(topic)) / study.cost(topic);
            g.fill(x, y + nodeHeight - 3, x + bar, y + nodeHeight, color);
        }
        Ui.frame(g, x, y, nodeWidth, nodeHeight, known ? GREEN : current || onPath ? Ui.GOLD : place > 0 ? color : ready ? Ui.BRONZE : Ui.BRONZE_DARK);
        g.renderItem(iconOf(topic), x + 4, y + (nodeHeight - 16) / 2);
        renderName(g, nameOf(topic), x + 24, y + Math.max(3, nodeHeight / 2 - 11), nodeWidth - 28, known ? GREEN : ready || current ? Ui.PARCHMENT : LOCKED);

        int textY = y + nodeHeight / 2 + 2;
        if (!known) {
            int turns = study.turnsFor(topic, points);
            renderTime(g, study, topic, turns, x + 24, textY, current ? Ui.GOLD : ready || place > 0 ? color : LOCKED);
        } else {
            g.drawString(font, "✔", x + 24, textY, GREEN, true);
        }
        int iconX = x + nodeWidth - 5;
        for (ItemStack unlock : unlocks(topic, game.faction(Math.max(0, game.viewer()))).reversed()) {
            iconX -= 13;
            g.pose().pushPose();
            g.pose().translate(iconX, textY - 3, 0);
            g.pose().scale(0.75F, 0.75F, 1);
            g.renderItem(unlock, 0, 0);
            g.pose().popPose();
        }
        renderPlace(g, study, topic, x, y);
        if (!matches(topic)) {
            g.pose().pushPose();
            g.pose().translate(0, 0, 200); // por delante de los objetos
            g.fill(x - 3, y - 3, x + nodeWidth, y + nodeHeight, 0xB80A101C);
            g.pose().popPose();
        }
    }

    /** Si no cabe, encoge. */
    private void renderName(GuiGraphics g, Component name, int x, int y, int room, int color) {
        float scale = Math.min(1, (float) room / font.width(name));
        g.pose().pushPose();
        g.pose().translate(x, y + 4 * (1 - scale), 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(font, name, 0, 0, color, true);
        g.pose().popPose();
    }

    /** Lo que tarda o, sin ciencia para calcularlo, lo que cuesta: el numero y un libro, que con palabras no cabe junto a los iconos. */
    private void renderTime(GuiGraphics g, Study<T> study, T topic, int turns, int x, int y, int ink) {
        Component text = time(study, topic, turns);
        g.drawString(font, text, x, y, ink, true);
        int end = x + font.width(text) + 1;
        if (turns < 0) {
            renderSmall(g, coin, end, y);
            end += COIN;
        }
        if (study.isSparked(topic)) {
            renderSmall(g, SPARK, end, y);
        }
    }

    private static void renderSmall(GuiGraphics g, ItemStack item, int x, int y) {
        g.pose().pushPose();
        g.pose().translate(x, y - 1.5F, 0);
        g.pose().scale(COIN / 16F, COIN / 16F, 1);
        g.renderItem(item, 0, 0);
        g.pose().popPose();
    }

    private Component time(Study<T> study, T topic, int turns) {
        return turns < 0 ? Component.literal(String.valueOf(study.cost(topic))) : Component.translatable("civicraft.city.turns", turns);
    }

    /** Numero de orden en el plan. */
    private void renderPlace(GuiGraphics g, Study<T> study, T topic, int x, int y) {
        int place = study.plan().indexOf(topic);
        if (place >= 0 && study.plan().size() > 1) {
            String number = String.valueOf(place + 1);
            int badge = font.width(number) + 5;
            g.pose().pushPose();
            g.pose().translate(0, 0, 160); // por delante de los objetos
            g.fill(x - 3, y - 3, x - 3 + badge, y + 8, place == 0 ? Ui.GOLD : color);
            g.drawString(font, number, x, y - 1, 0xFF10131A, false);
            g.pose().popPose();
        }
    }

    private List<FormattedCharSequence> tooltip(ClientGame game, Study<T> study, int points, T topic) {
        List<FormattedCharSequence> lines = new ArrayList<>();
        lines.add(nameOf(topic).copy().withColor(Ui.GOLD & 0xFFFFFF).getVisualOrderText());
        lines.addAll(font.split(description(topic), 190));
        gains(game, topic, game.faction(Math.max(0, game.viewer())))
                .forEach(gain -> lines.addAll(font.split(gain.copy().withColor(GREEN & 0xFFFFFF), 190)));
        if (study.has(topic)) {
            lines.add(Component.translatable("civicraft.research.known").withColor(GREEN & 0xFFFFFF).getVisualOrderText());
            return lines;
        }
        lines.add(Component.translatable(texts + ".progress", study.progress().getOrDefault(topic, 0), study.cost(topic))
                .withColor(color & 0xFFFFFF).getVisualOrderText());
        Component spark = spark(game, study, topic);
        if (spark != null) {
            lines.addAll(font.split(spark, 190));
        }
        List<T> before = study.pathTo(topic).stream().filter(t -> t != topic).toList();
        if (!before.isEmpty()) {
            var names = Component.empty();
            for (T need : before) {
                names.append(names.getSiblings().isEmpty() ? "" : ", ").append(nameOf(need));
            }
            lines.addAll(font.split(Component.translatable("civicraft.research.before", names).withColor(Ui.MUTED & 0xFFFFFF), 190));
        }
        return lines;
    }

    // --- Entrada ---

    @Nullable
    private T at(double x, double y) {
        for (var entry : nodes.entrySet()) {
            int left = left(entry.getValue().x());
            int top = entry.getValue().y();
            if (x >= left && x < left + nodeWidth && y >= top && y < top + nodeHeight) {
                return entry.getKey();
            }
        }
        return null;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button) || Tabs.click(font, tab, mouseX, mouseY)) {
            return true;
        }
        setFocused(null);
        dragged = button == GLFW.GLFW_MOUSE_BUTTON_LEFT ? 0 : -1;
        if (dragged == 0 && mouseY >= height - BOTTOM) {
            goal = clamped((mouseX - SIDE) / (width - 2 * SIDE) * eras * stride - width / 2.0);
            dragged = -1;
        }
        return true;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (dragged >= 0) {
            dragged += Math.abs(dragX) + Math.abs(dragY);
            if (dragged > DRAG) {
                goal = scroll = clamped(scroll - dragX);
            }
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    /** Al soltar y no al pulsar: hasta entonces no se sabe si se queria arrastrar el arbol. */
    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        boolean click = dragged >= 0 && dragged <= DRAG;
        dragged = -1;
        ClientGame game = ClientGame.current();
        T topic = at(mouseX, mouseY);
        if (!click || game == null || topic == null) {
            return super.mouseReleased(mouseX, mouseY, button);
        }
        if (game.viewer() >= 0 && !study(game).has(topic)) {
            learn(game, topic, hasShiftDown());
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1));
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        goal = clamped(goal - (scrollX + scrollY) * stride / 2.0);
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (search.isFocused()) {
            if (key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_ENTER) {
                if (key == GLFW.GLFW_KEY_ESCAPE) {
                    search.setValue("");
                }
                setFocused(null);
                return true;
            }
            return super.keyPressed(key, scanCode, modifiers);
        }
        if (key == tab.key) {
            onClose();
            return true;
        }
        if (Tabs.press(tab, key)) {
            return true;
        }
        switch (key) {
            case GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_A -> goal = clamped(goal - stride);
            case GLFW.GLFW_KEY_RIGHT, GLFW.GLFW_KEY_D -> goal = clamped(goal + stride);
            case GLFW.GLFW_KEY_HOME -> goal = 0;
            case GLFW.GLFW_KEY_END -> goal = clamped(Double.MAX_VALUE);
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
        minecraft.setScreen(new BoardScreen());
    }
}
