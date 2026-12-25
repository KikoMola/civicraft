package io.github.kikomola.civicraft.client.screen;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import javax.annotation.Nullable;

import org.lwjgl.glfw.GLFW;

import io.github.kikomola.civicraft.client.ClientGame;
import io.github.kikomola.civicraft.client.Guise;
import io.github.kikomola.civicraft.core.Faction;
import io.github.kikomola.civicraft.core.Improvement;
import io.github.kikomola.civicraft.core.Project;
import io.github.kikomola.civicraft.core.Research;
import io.github.kikomola.civicraft.core.Technology;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Arbol de tecnologias: una columna por edad y lineas entre cada una y lo que pide. La ultima ocupa toda la suya. */
public class ResearchScreen extends Screen {
    private static final int TOP = 40;
    private static final int BOTTOM = 18;
    private static final int LAST_WIDTH = 60;
    private static final int GREEN = 0xFF9BD05A;
    private static final int LOCKED = 0xFF8A8474;
    private static final int WIRE = 0xFF4A4432;

    private record Node(int x, int y, int w, int h) {
    }

    private static final ItemStack SCIENCE = new ItemStack(Items.BOOK);
    /** Lado del libro que acompana a un coste. */
    private static final int BOOK = 11;

    /** Esquina de cada tecnologia. En cada columna, por el orden en que estan escritas. */
    private final Map<Technology, Node> nodes = new EnumMap<>(Technology.class);
    private int nodeWidth;
    private int nodeHeight;
    private int rows;
    /** Distancia entre dos filas. */
    private int pitch;

    public ResearchScreen() {
        super(Component.translatable("civicraft.research.title"));
    }

    @Override
    protected void init() {
        nodes.clear();
        int gap = Math.max(12, width / 30);
        int columns = Technology.ERAS - 1;
        nodeWidth = Math.min(150, (width - 16 - LAST_WIDTH - gap * columns) / columns);
        int left = (width - (nodeWidth + gap) * columns - LAST_WIDTH) / 2;
        rows = 0;
        for (Technology technology : Technology.values()) {
            rows = Math.max(rows, countAfter(technology) + 1);
        }
        pitch = Math.min(52, (height - TOP - BOTTOM) / rows);
        nodeHeight = Math.min(38, pitch - 3);
        for (Technology technology : Technology.values()) {
            int x = left + (technology.era - 1) * (nodeWidth + gap);
            if (technology.era == Technology.ERAS) {
                nodes.put(technology, new Node(x, TOP, LAST_WIDTH, pitch * (rows - 1) + nodeHeight));
                continue;
            }
            // Una columna mas corta se alinea por abajo: arriba queda sitio para lo que venga del mar.
            int row = rows - 1 - countAfter(technology);
            nodes.put(technology, new Node(x, TOP + row * pitch, nodeWidth, nodeHeight));
        }
    }

    /** Cuantas tecnologias de su edad estan escritas despues. */
    private static int countAfter(Technology technology) {
        int count = 0;
        for (Technology other : Technology.values()) {
            count += other.era == technology.era && other.ordinal() > technology.ordinal() ? 1 : 0;
        }
        return count;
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
        if (game == null) {
            return;
        }
        Research research = game.research();
        int science = game.science();
        g.fill(0, 0, width, 20, 0xE00C1322);
        g.fill(0, 20, width, 21, Ui.BRONZE);
        g.drawString(font, title, 10, 6, Ui.GOLD, true);
        Component income = Component.translatable("civicraft.research.income", science);
        g.drawString(font, income, width - 10 - font.width(income), 6, Ui.TEAL, true);
        for (int era = 1; era <= Technology.ERAS; era++) {
            int x = columnX(era);
            Ui.heading(g, Component.translatable("civicraft.research.era." + era), x, 27, era == Technology.ERAS ? LAST_WIDTH : nodeWidth);
        }
        Technology hovered = at(mouseX, mouseY);
        List<Technology> path = hovered == null || research.has(hovered) ? List.of() : game.pathTo(hovered);
        // Las lineas del camino, al final para que no las tapen las demas.
        for (boolean lit : new boolean[] {false, true}) {
            for (Technology technology : Technology.values()) {
                for (Technology need : technology.requires) {
                    boolean onPath = path.contains(technology) && (path.contains(need) || research.has(need));
                    if (onPath == lit) {
                        wire(g, need, technology, onPath ? Ui.GOLD : research.has(need) ? GREEN : WIRE);
                    }
                }
            }
        }
        for (Technology technology : Technology.values()) {
            if (technology.era == Technology.ERAS) {
                renderLast(g, game, research, science, technology, technology == hovered, path.contains(technology));
            } else {
                renderNode(g, game, research, science, technology, technology == hovered, path.contains(technology));
            }
        }
        Component hint = Component.translatable("civicraft.research.hint");
        g.drawString(font, hint, (width - font.width(hint)) / 2, height - 13, Ui.MUTED, true);
        if (hovered != null) {
            g.renderTooltip(font, tooltip(game, research, science, hovered), mouseX, mouseY);
        }
    }

    private int columnX(int era) {
        for (Technology technology : Technology.values()) {
            if (technology.era == era) {
                return nodes.get(technology).x();
            }
        }
        return 0;
    }

    /** Del borde derecho de una al izquierdo de la otra, con el codo entre ambas. */
    private void wire(GuiGraphics g, Technology from, Technology to, int color) {
        Node a = nodes.get(from);
        Node b = nodes.get(to);
        int start = a.x() + a.w();
        int y1 = a.y() + a.h() / 2;
        if (to.era == Technology.ERAS) {
            g.fill(start, y1, b.x(), y1 + 1, color); // ocupa toda su columna: se llega en linea recta
            return;
        }
        // Cada una dobla en su propia vertical: si no, no se sabria a cual sigue cada linea.
        int row = (a.y() - TOP) / pitch;
        int middle = b.x() - (b.x() - start) * (row + 1) / (rows + 1);
        // Quien pide varias recibe cada linea a su altura.
        int entry = to.requires.indexOf(from);
        int y2 = b.y() + nodeHeight * (entry + 1) / (to.requires.size() + 1);
        g.fill(start, y1, middle + 1, y1 + 1, color);
        g.fill(middle, Math.min(y1, y2), middle + 1, Math.max(y1, y2) + 1, color);
        g.fill(middle, y2, b.x(), y2 + 1, color);
    }

    private void renderNode(GuiGraphics g, ClientGame game, Research research, int science, Technology technology, boolean lit, boolean onPath) {
        Node node = nodes.get(technology);
        int x = node.x();
        int y = node.y();
        boolean known = research.has(technology);
        boolean current = research.current() == technology;
        boolean ready = research.canStart(technology);
        int place = research.plan().indexOf(technology);
        g.fill(x, y, x + nodeWidth, y + nodeHeight, known ? 0xFF1D3326 : lit ? 0xFF33466A : ready || current ? Ui.INK_LIGHT : 0xFF151D2C);
        int spent = research.progress().getOrDefault(technology, 0) + (current ? research.spare() : 0);
        if (!known && spent > 0) {
            int bar = nodeWidth * Math.min(spent, technology.cost) / technology.cost;
            g.fill(x, y + nodeHeight - 3, x + bar, y + nodeHeight, Ui.TEAL);
        }
        Ui.frame(g, x, y, nodeWidth, nodeHeight, known ? GREEN : current || onPath ? Ui.GOLD : place > 0 ? Ui.TEAL : ready ? Ui.BRONZE : Ui.BRONZE_DARK);
        g.renderItem(icon(technology), x + 4, y + (nodeHeight - 16) / 2);
        g.drawString(font, name(technology), x + 24, y + Math.max(3, nodeHeight / 2 - 11), known ? GREEN : ready || current ? Ui.PARCHMENT : LOCKED, true);

        int textY = y + nodeHeight / 2 + 2;
        if (!known) {
            int turns = research.turnsFor(technology, science);
            renderTime(g, technology, turns, x + 24, textY, current ? Ui.GOLD : ready || place > 0 ? Ui.TEAL : LOCKED);
        } else {
            g.drawString(font, "✔", x + 24, textY, GREEN, true);
        }
        int iconX = x + nodeWidth - 5;
        for (ItemStack unlock : unlocks(technology, game.faction(Math.max(0, game.viewer()))).reversed()) {
            iconX -= 13;
            g.pose().pushPose();
            g.pose().translate(iconX, textY - 3, 0);
            g.pose().scale(0.75F, 0.75F, 1);
            g.renderItem(unlock, 0, 0);
            g.pose().popPose();
        }
        renderPlace(g, research, technology, x, y);
    }

    /** La del final: el vacio del End detras y todo centrado. */
    private void renderLast(GuiGraphics g, ClientGame game, Research research, int science, Technology technology, boolean lit, boolean onPath) {
        Node node = nodes.get(technology);
        int x = node.x();
        int y = node.y();
        int middle = x + node.w() / 2;
        int center = y + node.h() / 2;
        boolean known = research.has(technology);
        boolean current = research.current() == technology;
        boolean ready = research.canStart(technology);
        Ui.stars(g, x, y, node.w(), node.h(), known ? 1 : lit ? 0.8F : ready || current ? 0.6F : 0.3F);
        int spent = research.progress().getOrDefault(technology, 0) + (current ? research.spare() : 0);
        if (!known && spent > 0) {
            int bar = node.h() * Math.min(spent, technology.cost) / technology.cost;
            g.fill(x + node.w() - 3, y + node.h() - bar, x + node.w(), y + node.h(), Ui.TEAL);
        }
        Ui.frame(g, x, y, node.w(), node.h(), known ? GREEN : current || onPath ? Ui.GOLD
                : research.plan().contains(technology) ? Ui.TEAL : ready ? Ui.BRONZE : Ui.BRONZE_DARK);
        g.pose().pushPose();
        g.pose().translate(middle - 16, center - 46, 0);
        g.pose().scale(2, 2, 1);
        g.renderItem(icon(technology), 0, 0);
        g.pose().popPose();
        Component name = name(technology);
        g.drawString(font, name, middle - font.width(name) / 2, center - 6, known ? GREEN : ready || current ? Ui.PARCHMENT : LOCKED, true);
        int turns = research.turnsFor(technology, science);
        if (known) {
            g.drawString(font, "✔", middle - font.width("✔") / 2, center + 6, GREEN, true);
        } else {
            renderTime(g, technology, turns, middle - timeWidth(technology, turns) / 2, center + 6, current ? Ui.GOLD : ready ? Ui.TEAL : LOCKED);
        }
        List<ItemStack> unlocks = unlocks(technology, game.faction(Math.max(0, game.viewer())));
        for (int i = 0; i < unlocks.size(); i++) {
            g.renderItem(unlocks.get(i), middle + 17 * i - 17 * unlocks.size() / 2, center + 24);
        }
        renderPlace(g, research, technology, x, y);
    }

    /** Lo que tarda o, sin ciencia para calcularlo, lo que cuesta: el numero y un libro, que con palabras no cabe junto a los iconos. */
    private void renderTime(GuiGraphics g, Technology technology, int turns, int x, int y, int color) {
        Component text = time(technology, turns);
        g.drawString(font, text, x, y, color, true);
        if (turns < 0) {
            g.pose().pushPose();
            g.pose().translate(x + font.width(text) + 1, y - 1.5F, 0);
            g.pose().scale(BOOK / 16F, BOOK / 16F, 1);
            g.renderItem(SCIENCE, 0, 0);
            g.pose().popPose();
        }
    }

    private int timeWidth(Technology technology, int turns) {
        return font.width(time(technology, turns)) + (turns < 0 ? BOOK + 1 : 0);
    }

    private static Component time(Technology technology, int turns) {
        return turns < 0 ? Component.literal(String.valueOf(technology.cost)) : Component.translatable("civicraft.city.turns", turns);
    }

    /** Numero de orden en el plan. */
    private void renderPlace(GuiGraphics g, Research research, Technology technology, int x, int y) {
        int place = research.plan().indexOf(technology);
        if (place >= 0 && research.plan().size() > 1) {
            String number = String.valueOf(place + 1);
            int badge = font.width(number) + 5;
            g.pose().pushPose();
            g.pose().translate(0, 0, 160); // por delante de los objetos
            g.fill(x - 3, y - 3, x - 3 + badge, y + 8, place == 0 ? Ui.GOLD : Ui.TEAL);
            g.drawString(font, number, x, y - 1, 0xFF10131A, false);
            g.pose().popPose();
        }
    }

    private List<FormattedCharSequence> tooltip(ClientGame game, Research research, int science, Technology technology) {
        List<FormattedCharSequence> lines = new ArrayList<>();
        lines.add(name(technology).copy().withColor(Ui.GOLD & 0xFFFFFF).getVisualOrderText());
        lines.addAll(font.split(Guise.text("civicraft.technology." + technology.id() + ".desc"), 190));
        Faction faction = game.faction(Math.max(0, game.viewer()));
        for (Project project : available(technology)) {
            lines.addAll(font.split(Component.translatable("civicraft.research.project", game.projectName(project, faction))
                    .withColor(GREEN & 0xFFFFFF), 190));
        }
        for (Improvement.Kind kind : technology.improvements) {
            lines.addAll(font.split(Component.translatable("civicraft.research.improvement", ClientGame.improvementName(kind))
                    .withColor(GREEN & 0xFFFFFF), 190));
        }
        if (research.has(technology)) {
            lines.add(Component.translatable("civicraft.research.known").withColor(GREEN & 0xFFFFFF).getVisualOrderText());
            return lines;
        }
        lines.add(Component.translatable("civicraft.research.progress", research.progress().getOrDefault(technology, 0), technology.cost)
                .withColor(Ui.TEAL & 0xFFFFFF).getVisualOrderText());
        List<Technology> before = game.pathTo(technology).stream().filter(t -> t != technology).toList();
        if (!before.isEmpty()) {
            var names = Component.empty();
            for (Technology need : before) {
                names.append(names.getSiblings().isEmpty() ? "" : ", ").append(name(need));
            }
            lines.addAll(font.split(Component.translatable("civicraft.research.before", names).withColor(Ui.MUTED & 0xFFFFFF), 190));
        }
        return lines;
    }

    static Component name(Technology technology) {
        return ClientGame.technologyName(technology);
    }

    static ItemStack icon(Technology technology) {
        Item item = switch (technology) {
            case FISHING -> Items.FISHING_ROD;
            case POTTERY -> Items.DECORATED_POT;
            case HUSBANDRY -> Items.LEAD;
            case MINING -> Items.STONE_PICKAXE;
            case DRILL -> Items.SHIELD;
            case CARTOGRAPHY -> Items.SPYGLASS;
            case CARPENTRY -> Items.IRON_AXE;
            case WRITING -> Items.WRITABLE_BOOK;
            case TRADE -> Items.EMERALD;
            case IRRIGATION -> Items.WATER_BUCKET;
            case MASONRY -> Items.STONECUTTER;
            case SMELTING -> Items.BLAST_FURNACE;
            case MONUMENTS -> Items.SEA_LANTERN;
            case BREWING -> Items.BREWING_STAND;
            case TAMING -> Items.SADDLE;
            case REDSTONE -> Items.REDSTONE;
            case RESONANCE -> Items.ECHO_SHARD;
            case THE_END -> Items.ENDER_EYE;
        };
        return new ItemStack(item);
    }

    /** Los proyectos de una tecnologia que sirven de algo en el mundo de la partida. */
    private static List<Project> available(Technology technology) {
        return technology.projects.stream().filter(project -> !project.isNaval() || Guise.world().hasSeas()).toList();
    }

    private static List<ItemStack> unlocks(Technology technology, Faction faction) {
        List<ItemStack> icons = new ArrayList<>();
        for (Project project : available(technology)) {
            icons.add(new ItemStack(CityPanel.icon(project, faction)));
        }
        for (Improvement.Kind kind : technology.improvements) {
            icons.add(new ItemStack(icon(kind)));
        }
        return icons;
    }

    static Item icon(Improvement.Kind kind) {
        return switch (kind) {
            case FARM -> Items.WHEAT;
            case MINE -> Items.RAW_IRON;
            case PASTURE -> Items.PORKCHOP;
            case PLATFORM -> Items.COD;
        };
    }

    // --- Entrada ---

    @Nullable
    private Technology at(double x, double y) {
        for (var entry : nodes.entrySet()) {
            Node node = entry.getValue();
            if (x >= node.x() && x < node.x() + node.w() && y >= node.y() && y < node.y() + node.h()) {
                return entry.getKey();
            }
        }
        return null;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        ClientGame game = ClientGame.current();
        Technology technology = at(mouseX, mouseY);
        if (game == null || technology == null || button != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            return super.mouseClicked(mouseX, mouseY, button);
        }
        if (game.viewer() >= 0 && !game.research().has(technology)) {
            game.study(technology, hasShiftDown());
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1));
        }
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (key == GLFW.GLFW_KEY_I) {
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
