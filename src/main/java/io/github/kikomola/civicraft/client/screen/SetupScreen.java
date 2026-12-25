package io.github.kikomola.civicraft.client.screen;

import java.util.EnumMap;
import java.util.Map;

import io.github.kikomola.civicraft.client.Guise;
import io.github.kikomola.civicraft.client.MapTexture;
import io.github.kikomola.civicraft.core.GameSetup;
import io.github.kikomola.civicraft.core.MapGenerator;
import io.github.kikomola.civicraft.core.MapShape;
import io.github.kikomola.civicraft.core.MapSize;
import io.github.kikomola.civicraft.core.Topic;
import io.github.kikomola.civicraft.core.World;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Paso 1: forma, tamano, jugadores y semilla, con un mapa de ejemplo: el que se va a jugar hay que explorarlo. */
public class SetupScreen extends Screen {
    private static final ResourceLocation MAP_PAPER =
            ResourceLocation.withDefaultNamespace("textures/map/map_background.png");
    /** Semilla de los mapas de ejemplo. */
    private static final long EXAMPLE_SEED = 4;
    private static final int MARGIN = 10;
    private static final int TOP = 36;

    private final Screen parent;
    private final GameDraft draft = new GameDraft();
    private final Map<MapShape, MapTexture> thumbnails = new EnumMap<>(MapShape.class);
    /** Ejemplo de la forma y el tamano elegidos. */
    private MapTexture example;
    private UiButton fewerPlayers;
    private UiButton morePlayers;
    private UiButton smaller;
    private UiButton larger;

    private int leftWidth;
    private int rowSize;
    private int rowPlayers;
    private int rowSeed;

    public SetupScreen(Screen parent) {
        super(Component.translatable("civicraft.setup.title"));
        this.parent = parent;
    }

    MapTexture example() {
        return example;
    }

    @Override
    protected void init() {
        if (example == null) {
            redraw();
        }
        leftWidth = Math.clamp((int) (width * 0.48), 190, 270);
        int inner = leftWidth - 16;
        int x = MARGIN + 8;
        int worldWidth = (inner - 4 * (World.values().length - 1)) / World.values().length;
        for (World world : World.values()) {
            addRenderableWidget(new WorldCard(x + world.ordinal() * (worldWidth + 4), TOP + 6, worldWidth, 20, world));
        }
        int y = TOP + 43;
        int cardWidth = (inner - 4) / 2;
        for (MapShape shape : MapShape.values()) {
            int i = shape.ordinal();
            addRenderableWidget(new ShapeCard(x + i % 2 * (cardWidth + 4), y + i / 2 * 30, cardWidth, 27, shape));
        }
        int top = y + 60;
        int space = height - 34 - 4 - top;
        int gap = Math.clamp(space / 3, 27, 42);
        rowSize = top + Math.max(0, (space - gap * 3) / 2);
        rowPlayers = rowSize + gap;
        rowSeed = rowPlayers + gap;

        smaller = addRenderableWidget(arrow(x, rowSize + 11, "◀", () -> changeSize(-1)));
        larger = addRenderableWidget(arrow(x + inner - 16, rowSize + 11, "▶", () -> changeSize(1)));
        fewerPlayers = addRenderableWidget(arrow(x, rowPlayers + 11, "◀", () -> changePlayers(-1)));
        morePlayers = addRenderableWidget(arrow(x + inner - 16, rowPlayers + 11, "▶", () -> changePlayers(1)));

        int diceWidth = font.width(Component.translatable("civicraft.setup.reroll")) + 12;
        EditBox seed = new EditBox(font, x + 1, rowSeed + 12, inner - diceWidth - 6, 14,
                Component.translatable("civicraft.setup.seed"));
        seed.setMaxLength(32);
        seed.setValue(draft.seedText);
        seed.setResponder(text -> draft.seedText = text);
        addRenderableWidget(seed);
        addRenderableWidget(new UiButton(x + inner - diceWidth, rowSeed + 11, diceWidth, 16,
                Component.translatable("civicraft.setup.reroll"), UiButton.Style.NORMAL,
                () -> seed.setValue(GameDraft.randomSeedText())));

        addRenderableWidget(new UiButton(MARGIN, height - 26, 80, 18,
                Component.translatable("gui.back"), UiButton.Style.NORMAL, this::onClose));
        addRenderableWidget(new UiButton(MARGIN + 86, height - 26, 100, 18,
                Component.translatable("civicraft.guide.how"), UiButton.Style.NORMAL,
                () -> minecraft.setScreen(new GuideScreen(this, new Page(Topic.START)))));
        addRenderableWidget(new UiButton(width - MARGIN - 130, height - 26, 130, 18,
                Component.translatable("civicraft.setup.next"), UiButton.Style.PRIMARY,
                () -> minecraft.setScreen(new FactionScreen(this, draft))));
        updateArrows();
    }

    private static UiButton arrow(int x, int y, String symbol, Runnable action) {
        return new UiButton(x, y, 16, 16, Component.literal(symbol), UiButton.Style.NORMAL, action);
    }

    private void changeSize(int delta) {
        draft.setSize(MapSize.values()[Math.clamp(draft.size.ordinal() + delta, 0, MapSize.values().length - 1)]);
        updateArrows();
        regenerate();
    }

    private void changePlayers(int delta) {
        draft.setPlayers(draft.players() + delta);
        updateArrows();
    }

    private void updateArrows() {
        smaller.active = draft.size.ordinal() > 0;
        larger.active = draft.size.ordinal() < MapSize.values().length - 1;
        fewerPlayers.active = draft.players() > MapSize.MIN_PLAYERS;
        morePlayers.active = draft.players() < draft.size.maxPlayers;
    }

    /** Vuelve a generar todos los ejemplos, porque ha cambiado el mundo. */
    private void redraw() {
        for (MapShape shape : MapShape.values()) {
            MapTexture old = thumbnails.put(shape, new MapTexture(MapGenerator.generate(draft.world, MapSize.TINY, shape, EXAMPLE_SEED)));
            if (old != null) {
                old.close();
            }
        }
        regenerate();
    }

    private void regenerate() {
        if (example != null) {
            example.close();
        }
        example = new MapTexture(MapGenerator.generate(draft.world, draft.size, draft.shape, EXAMPLE_SEED));
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        Ui.worldBackdrop(g, example, width, height);
        Ui.header(g, width, title, 1);
        int panelHeight = height - TOP - 34;
        Ui.panel(g, MARGIN, TOP, leftWidth, panelHeight);
        int x = MARGIN + 8;
        int inner = leftWidth - 16;
        Ui.heading(g, Component.translatable("civicraft.setup.shape"), x, TOP + 31, inner);

        Ui.heading(g, Component.translatable("civicraft.setup.size"), x, rowSize, inner);
        centered(g, Component.translatable("civicraft.size." + draft.size.id()).append(
                        Component.literal("  " + draft.size.cols + " × " + draft.size.rows).withColor(Ui.MUTED)),
                x + inner / 2, rowSize + 15, Ui.PARCHMENT);

        Ui.heading(g, Component.translatable("civicraft.setup.players"), x, rowPlayers, inner);
        int pips = draft.size.maxPlayers;
        int px = x + inner / 2 - (pips * 12 + 14) / 2;
        g.drawString(font, String.valueOf(draft.players()), px, rowPlayers + 15, Ui.PARCHMENT, true);
        for (int i = 0; i < pips; i++) {
            int left = px + 14 + i * 12;
            boolean on = i < draft.players();
            g.fill(left, rowPlayers + 14, left + 9, rowPlayers + 23,
                    on ? 0xFF000000 | GameSetup.playerColor(i) : 0xFF1A2438);
            Ui.frame(g, left, rowPlayers + 14, 9, 9, on ? 0xFF10131A : Ui.BRONZE_DARK);
        }
        Ui.heading(g, Component.translatable("civicraft.setup.seed"), x, rowSeed, inner);

        renderExample(g, MARGIN * 2 + leftWidth, TOP, width - leftWidth - MARGIN * 3, panelHeight);
    }

    private void renderExample(GuiGraphics g, int x, int y, int w, int h) {
        Ui.panel(g, x, y, w, h);
        Component description = Guise.text(draft.world, "civicraft.shape." + draft.shape.id() + ".desc");
        Component rules = Component.translatable("civicraft.world." + draft.world.id() + ".desc");
        Component note = Component.translatable("civicraft.setup.example_note");
        Ui.heading(g, Component.translatable("civicraft.setup.example", Guise.text(draft.world, "civicraft.shape." + draft.shape.id())),
                x + 8, y + 8, w - 16);
        int textLines = font.split(description, w - 16).size() + font.split(rules, w - 16).size() + font.split(note, w - 16).size();
        int footer = textLines * 10 + 20;
        int border = 5;
        int maxWidth = w - 16 - border * 2;
        int maxHeight = h - 24 - footer - border * 2;
        int mapWidth = Math.min(maxWidth, example.widthFor(maxHeight));
        int mapHeight = example.heightFor(mapWidth);
        int mx = x + (w - mapWidth) / 2;
        int my = y + 22 + (maxHeight + border * 2 - mapHeight) / 2;
        g.blit(MAP_PAPER, mx - border, my - border, mapWidth + border * 2, mapHeight + border * 2, 0, 0, 64, 64, 64, 64);
        example.draw(g, mx, my, mapWidth, mapHeight, Util.getMillis() % 90_000L / 90_000.0);
        Ui.frame(g, mx - 1, my - 1, mapWidth + 2, mapHeight + 2, 0xFF4A3516);

        int ty = Ui.paragraph(g, description, x + 8, y + h - footer, w - 16, Ui.PARCHMENT);
        ty = Ui.paragraph(g, rules, x + 8, ty + 2, w - 16, Ui.TEAL);
        Ui.paragraph(g, note, x + 8, ty + 2, w - 16, Ui.MUTED);
    }

    private void centered(GuiGraphics g, Component text, int cx, int y, int color) {
        g.drawString(font, text, cx - font.width(text) / 2, y, color, true);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
        release();
    }

    /** Libera las texturas; se llama al volver al titulo o al empezar la partida. */
    void release() {
        thumbnails.values().forEach(MapTexture::close);
        thumbnails.clear();
        if (example != null) {
            example.close();
            example = null;
        }
    }

    /** Un mundo en el que jugar. */
    private final class WorldCard extends UiButton {
        private final World world;

        WorldCard(int x, int y, int width, int height, World world) {
            super(x, y, width, height, Component.translatable("civicraft.world." + world.id()), Style.NORMAL, () -> {
                draft.world = world;
                redraw();
            });
            this.world = world;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            boolean chosen = draft.world == world;
            int x = getX();
            int y = getY();
            g.fill(x, y, x + width, y + height, chosen ? 0xFF3A3220 : isHoveredOrFocused() ? 0xFF33466A : Ui.INK_LIGHT);
            Ui.frame(g, x, y, width, height, chosen ? Ui.GOLD : isHoveredOrFocused() ? Ui.PARCHMENT : Ui.BRONZE_DARK);
            g.renderItem(new ItemStack(switch (world) {
                case OVERWORLD -> Items.GRASS_BLOCK;
                case NETHER -> Items.CRIMSON_NYLIUM;
                case END -> Items.END_STONE;
            }), x + 3, y + 2);
            float scale = font.width(getMessage()) <= width - 26 ? 1 : Ui.smallTextScale();
            Ui.scaled(g, getMessage(), x + 23, y + (height - 8 * scale) / 2, scale, chosen ? Ui.GOLD : Ui.PARCHMENT);
        }
    }

    /** Opcion de forma con una miniatura generada de verdad. */
    private final class ShapeCard extends UiButton {
        private final MapShape shape;

        ShapeCard(int x, int y, int width, int height, MapShape shape) {
            super(x, y, width, height, Component.translatable("civicraft.shape." + shape.id()), Style.NORMAL, () -> {
                draft.shape = shape;
                regenerate();
            });
            this.shape = shape;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            setMessage(Guise.text(draft.world, "civicraft.shape." + shape.id()));
            boolean chosen = draft.shape == shape;
            int x = getX();
            int y = getY();
            g.fill(x, y, x + width, y + height, chosen ? 0xFF3A3220 : isHoveredOrFocused() ? 0xFF33466A : Ui.INK_LIGHT);
            Ui.frame(g, x, y, width, height, chosen ? Ui.GOLD : isHoveredOrFocused() ? Ui.PARCHMENT : Ui.BRONZE_DARK);
            int thumbHeight = height - 6;
            int thumbWidth = Math.min(32, width / 2 - 8);
            thumbnails.get(shape).draw(g, x + 3, y + 3, thumbWidth, thumbHeight, 0);
            Ui.frame(g, x + 3, y + 3, thumbWidth, thumbHeight, 0xFF10131A);
            int tx = x + thumbWidth + 7;
            float scale = font.width(getMessage()) <= x + width - tx - 3 ? 1 : Ui.smallTextScale();
            Ui.scaled(g, getMessage(), tx, y + (height - 8 * scale) / 2, scale, chosen ? Ui.GOLD : Ui.PARCHMENT);
        }
    }
}
