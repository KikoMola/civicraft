package io.github.kikomola.civicraft.client.screen;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.annotation.Nullable;

import org.lwjgl.glfw.GLFW;

import io.github.kikomola.civicraft.client.ClientGame;
import io.github.kikomola.civicraft.client.Guise;
import io.github.kikomola.civicraft.core.Eureka;
import io.github.kikomola.civicraft.core.Faction;
import io.github.kikomola.civicraft.core.Improvement;
import io.github.kikomola.civicraft.core.Project;
import io.github.kikomola.civicraft.core.Research;
import io.github.kikomola.civicraft.core.Technology;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Arbol de tecnologias: una columna por edad, una fila por rama y lineas entre cada una y lo que pide. No cabe entero, asi que se
 * desplaza de lado.
 */
public class ResearchScreen extends Screen {
    private static final int TOP = 42;
    private static final int BOTTOM = 23;
    private static final int SIDE = 12;
    private static final int GREEN = 0xFF9BD05A;
    private static final int LOCKED = 0xFF8A8474;
    private static final int WIRE = 0xFF4A4432;
    /** Madera, piedra, cobre, hierro, redstone, diamante, netherita y El End. */
    private static final int[] ERA_COLORS = {0xFFC99A5B, 0xFFA9ADB3, 0xFFE08A62, 0xFFDFE3E8, 0xFFF0685A, 0xFF5FE0D6, 0xFFA08D94, 0xFFE3E6A0};

    private record Node(int x, int y) {
    }

    private static final ItemStack SCIENCE = new ItemStack(Items.BOOK);
    private static final ItemStack SPARK = new ItemStack(Items.BLAZE_POWDER);
    private static final int FLAME = 0xF2A33A;
    /** Lado del libro que acompana a un coste. */
    private static final int BOOK = 11;
    /** Lo que hay que arrastrar para que no cuente como un clic. */
    private static final int DRAG = 4;

    /** Esquina de cada tecnologia, sin contar el desplazamiento. */
    private final Map<Technology, Node> nodes = new EnumMap<>(Technology.class);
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

    public ResearchScreen() {
        super(Component.translatable("civicraft.research.title"));
    }

    @Override
    protected void init() {
        nodes.clear();
        int gap = Math.max(16, width / 32);
        nodeWidth = Math.clamp(width / 4 - gap, 112, 150);
        stride = nodeWidth + gap;
        pitch = Math.min(52, (height - TOP - BOTTOM) / Technology.ROWS);
        nodeHeight = Math.min(38, pitch - 3);
        for (Technology technology : Technology.of(Guise.world())) {
            nodes.put(technology, new Node(SIDE + (technology.era - 1) * stride, TOP + (technology.row - 1) * pitch));
        }
        search = new EditBox(font, width / 2 - 55, 3, 110, 14, Component.translatable("civicraft.research.search"));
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
        Research research = game == null ? Research.NONE : game.research();
        return research.current() != null ? research.current().era
                : nodes.keySet().stream().filter(technology -> !research.has(technology)).findFirst().map(technology -> technology.era).orElse(1);
    }

    private double clamped(double x) {
        return Math.clamp(x, 0, Math.max(0, SIDE * 2 + Technology.ERAS * stride - (stride - nodeWidth) - width));
    }

    /** Lleva la vista hasta la primera que coincida con lo escrito. */
    private void seek(String text) {
        sought = text;
        if (!text.isBlank()) {
            nodes.keySet().stream().filter(this::matches).findFirst()
                    .ifPresent(technology -> goal = clamped(nodes.get(technology).x() - (width - nodeWidth) / 2.0));
        }
    }

    /** Si su nombre, lo que hace o lo que permite contiene lo que se busca. */
    private boolean matches(Technology technology) {
        ClientGame game = ClientGame.current();
        if (sought.isBlank() || game == null) {
            return true;
        }
        Faction faction = game.faction(Math.max(0, game.viewer()));
        List<Component> texts = new ArrayList<>(List.of(name(technology), Guise.text("civicraft.technology." + technology.id() + ".desc")));
        available(technology).forEach(project -> texts.add(game.projectName(project, faction)));
        technology.improvements.forEach(kind -> texts.add(ClientGame.improvementName(kind)));
        String wanted = plain(sought);
        return texts.stream().anyMatch(text -> plain(text.getString()).contains(wanted));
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
        g.fillGradient(0, 0, width, height, 0xD80A101C, 0xEC0A101C);
        g.fill(0, 0, width, 20, 0xE00C1322);
        g.fill(0, 20, width, 21, Ui.BRONZE);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        ClientGame game = ClientGame.current();
        if (game == null) {
            return;
        }
        scroll = Math.abs(goal - scroll) < 0.5 ? goal : Mth.lerp(Math.min(1, 0.35 * minecraft.getTimer().getRealtimeDeltaTicks()), scroll, goal);
        Research research = game.research();
        int science = game.science();
        g.drawString(font, title, 10, 6, Ui.GOLD, true);
        Component income = Component.translatable("civicraft.research.income", science);
        g.drawString(font, income, width - 10 - font.width(income), 6, Ui.TEAL, true);

        g.enableScissor(0, 21, width, height - BOTTOM + 2);
        for (int era = 1; era <= Technology.ERAS; era++) {
            int x = left(SIDE + (era - 1) * stride);
            g.drawString(font, eraName(era), x + 1, 26, ERA_COLORS[era - 1], true);
            g.fill(x, 36, x + nodeWidth, 38, ERA_COLORS[era - 1]);
        }
        Technology hovered = at(mouseX, mouseY);
        List<Technology> path = hovered == null || research.has(hovered) ? List.of() : game.pathTo(hovered);
        // Las lineas del camino, al final para que no las tapen las demas.
        for (boolean lit : new boolean[] {false, true}) {
            for (Technology technology : nodes.keySet()) {
                for (Technology need : technology.requires) {
                    boolean onPath = path.contains(technology) && (path.contains(need) || research.has(need));
                    if (onPath == lit) {
                        wire(g, need, technology, onPath ? Ui.GOLD : research.has(need) ? GREEN : WIRE);
                    }
                }
            }
        }
        for (Technology technology : nodes.keySet()) {
            renderNode(g, game, research, science, technology, technology == hovered, path.contains(technology));
        }
        g.disableScissor();

        renderOverview(g, research);
        Component hint = Component.translatable("civicraft.research.hint");
        g.drawString(font, hint, (width - font.width(hint)) / 2, height - 11, Ui.MUTED, true);
        if (hovered != null) {
            g.renderTooltip(font, tooltip(game, research, science, hovered), mouseX, mouseY);
        }
    }

    private static Component eraName(int era) {
        return Guise.text("civicraft.research.era." + era);
    }

    private int left(int x) {
        return x - (int) Math.round(scroll);
    }

    /** Todas las edades en una franja: cuanto se sabe de cada una y que parte del arbol se esta viendo. */
    private void renderOverview(GuiGraphics g, Research research) {
        int y = height - BOTTOM + 4;
        int w = (width - 2 * SIDE) / Technology.ERAS;
        for (int era = 1; era <= Technology.ERAS; era++) {
            int number = era;
            List<Technology> all = nodes.keySet().stream().filter(technology -> technology.era == number).toList();
            int known = (int) all.stream().filter(research::has).count();
            int x = SIDE + (era - 1) * w;
            g.fill(x, y, x + w - 2, y + 5, 0xFF1B2334);
            g.fill(x, y, x + (w - 2) * known / Math.max(1, all.size()), y + 5, ERA_COLORS[era - 1]);
        }
        int total = Technology.ERAS * stride;
        int from = SIDE + (int) (w * Technology.ERAS * scroll / total);
        int to = Math.min(SIDE + w * Technology.ERAS, SIDE + (int) (w * Technology.ERAS * (scroll + width - 2 * SIDE) / total));
        Ui.frame(g, from - 2, y - 2, to - from + 2, 9, Ui.PARCHMENT);
    }

    /** Del borde derecho de una al izquierdo de la otra, con el codo entre ambas. */
    private void wire(GuiGraphics g, Technology from, Technology to, int color) {
        Node a = nodes.get(from);
        Node b = nodes.get(to);
        int start = left(a.x() + nodeWidth);
        int end = left(b.x());
        int y1 = a.y() + nodeHeight / 2;
        // Cada una dobla en su propia vertical: si no, no se sabria a cual sigue cada linea.
        int middle = end - (stride - nodeWidth) * from.row / (Technology.ROWS + 1);
        // Quien pide varias recibe cada linea a su altura.
        int entry = to.requires.indexOf(from);
        int y2 = b.y() + nodeHeight * (entry + 1) / (to.requires.size() + 1);
        g.fill(start, y1, middle + 1, y1 + 1, color);
        g.fill(middle, Math.min(y1, y2), middle + 1, Math.max(y1, y2) + 1, color);
        g.fill(middle, y2, end, y2 + 1, color);
    }

    private void renderNode(GuiGraphics g, ClientGame game, Research research, int science, Technology technology, boolean lit, boolean onPath) {
        Node node = nodes.get(technology);
        int x = left(node.x());
        int y = node.y();
        if (x + nodeWidth < 0 || x > width) {
            return;
        }
        boolean known = research.has(technology);
        boolean current = research.current() == technology;
        boolean ready = research.canStart(technology);
        int place = research.plan().indexOf(technology);
        if (technology.era == Technology.ERAS) {
            Ui.stars(g, x, y, nodeWidth, nodeHeight, known ? 1 : lit ? 0.8F : ready || current ? 0.6F : 0.3F);
        } else {
            g.fill(x, y, x + nodeWidth, y + nodeHeight, known ? 0xFF1D3326 : lit ? 0xFF33466A : ready || current ? Ui.INK_LIGHT : 0xFF151D2C);
        }
        int spent = research.progress().getOrDefault(technology, 0) + (current ? research.spare() : 0);
        if (!known && spent > 0) {
            int bar = nodeWidth * Math.min(spent, research.cost(technology)) / research.cost(technology);
            g.fill(x, y + nodeHeight - 3, x + bar, y + nodeHeight, Ui.TEAL);
        }
        Ui.frame(g, x, y, nodeWidth, nodeHeight, known ? GREEN : current || onPath ? Ui.GOLD : place > 0 ? Ui.TEAL : ready ? Ui.BRONZE : Ui.BRONZE_DARK);
        g.renderItem(icon(technology), x + 4, y + (nodeHeight - 16) / 2);
        renderName(g, name(technology), x + 24, y + Math.max(3, nodeHeight / 2 - 11), nodeWidth - 28, known ? GREEN : ready || current ? Ui.PARCHMENT : LOCKED);

        int textY = y + nodeHeight / 2 + 2;
        if (!known) {
            int turns = research.turnsFor(technology, science);
            renderTime(g, research, technology, turns, x + 24, textY, current ? Ui.GOLD : ready || place > 0 ? Ui.TEAL : LOCKED);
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
        if (!matches(technology)) {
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
    private void renderTime(GuiGraphics g, Research research, Technology technology, int turns, int x, int y, int color) {
        Component text = time(research, technology, turns);
        g.drawString(font, text, x, y, color, true);
        int end = x + font.width(text) + 1;
        if (turns < 0) {
            renderSmall(g, SCIENCE, end, y);
            end += BOOK;
        }
        if (research.isSparked(technology)) {
            renderSmall(g, SPARK, end, y);
        }
    }

    private static void renderSmall(GuiGraphics g, ItemStack item, int x, int y) {
        g.pose().pushPose();
        g.pose().translate(x, y - 1.5F, 0);
        g.pose().scale(BOOK / 16F, BOOK / 16F, 1);
        g.renderItem(item, 0, 0);
        g.pose().popPose();
    }

    private static Component time(Research research, Technology technology, int turns) {
        return turns < 0 ? Component.literal(String.valueOf(research.cost(technology))) : Component.translatable("civicraft.city.turns", turns);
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
        lines.add(Component.translatable("civicraft.research.progress", research.progress().getOrDefault(technology, 0), research.cost(technology))
                .withColor(Ui.TEAL & 0xFFFFFF).getVisualOrderText());
        lines.addAll(font.split(spark(game, research, technology), 190));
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

    /** Lo que la abarata y cuanto lleva hecho quien mira. */
    private static Component spark(ClientGame game, Research research, Technology technology) {
        MutableComponent text = spark(technology).copy();
        if (research.isSparked(technology)) {
            return Component.literal("✔ ").append(text).withColor(GREEN & 0xFFFFFF);
        }
        Eureka eureka = Eureka.of(technology, game.state(), game.viewer(), game.board().map());
        if (eureka.need() > 1) {
            text.append(" ").append(Component.translatable("civicraft.research.spark.progress", Math.min(eureka.have(), eureka.need()), eureka.need()));
        }
        return text.withColor(FLAME);
    }

    static Component spark(Technology technology) {
        return Component.translatable("civicraft.research.spark", Eureka.DISCOUNT, Guise.text("civicraft.technology." + technology.id() + ".spark"));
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
            case ARCHERY -> Items.BOW;
            case HERBALISM -> Items.POPPY;
            case TRIAL_CHAMBERS -> Items.TRIAL_KEY;
            case INVOCATION -> Items.TOTEM_OF_UNDYING;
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
            case CAMPFIRES -> Items.CAMPFIRE;
            case TEACHING -> Items.KNOWLEDGE_BOOK;
            case ENCHANTING -> Items.LAPIS_LAZULI;
            case ASTRONOMY -> Items.AMETHYST_SHARD;
            case COINAGE -> Items.GOLD_NUGGET;
            case BANKING -> Items.GOLD_INGOT;
            case BAZAARS -> Items.CHEST_MINECART;
            case BLAST_FURNACES -> Items.LAVA_BUCKET;
            case AUTOMATION -> Items.CRAFTER;
            case TRAILS -> Items.LEATHER_BOOTS;
            case MILLING -> Items.WHEAT;
            case LIGHTHOUSES -> Items.LANTERN;
            case FORTIFICATION -> Items.CHISELED_STONE_BRICKS;
            case DRY_DOCKS -> Items.CHAIN;
            case GREENHOUSES -> Items.LIGHT_BLUE_STAINED_GLASS;
            case FORESTRY -> Items.IRON_AXE;
            case RAILWAYS -> Items.RAIL;
            case RITES -> Items.CANDLE;
            case ARMOR -> Items.CHAINMAIL_CHESTPLATE;
            case FORGING -> Items.ANVIL;
            case BREEDING -> Items.GOLDEN_CARROT;
            case PRINTING -> Items.BOOKSHELF;
            case DIAMOND -> Items.DIAMOND_CHESTPLATE;
            case CONDUITS -> Items.CONDUIT;
            case BONE_MEAL -> Items.BONE_MEAL;
            case STAR_CHARTS -> Items.FILLED_MAP;
            case ENDER_CHESTS -> Items.ENDER_CHEST;
            case NETHERITE -> Items.NETHERITE_CHESTPLATE;
            case STRONGHOLDS -> Items.MOSSY_STONE_BRICKS;
            case ENDER_EYES -> Items.ENDER_EYE;
            case THE_END -> Items.DRAGON_HEAD;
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
            case SAWMILL -> Items.STONECUTTER;
        };
    }

    // --- Entrada ---

    @Nullable
    private Technology at(double x, double y) {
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
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        setFocused(null);
        dragged = button == GLFW.GLFW_MOUSE_BUTTON_LEFT ? 0 : -1;
        if (dragged == 0 && mouseY >= height - BOTTOM) {
            goal = clamped((mouseX - SIDE) / (width - 2 * SIDE) * Technology.ERAS * stride - width / 2.0);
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
        Technology technology = at(mouseX, mouseY);
        if (!click || game == null || technology == null) {
            return super.mouseReleased(mouseX, mouseY, button);
        }
        if (game.viewer() >= 0 && !game.research().has(technology)) {
            game.study(technology, hasShiftDown());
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
        switch (key) {
            case GLFW.GLFW_KEY_I -> onClose();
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
