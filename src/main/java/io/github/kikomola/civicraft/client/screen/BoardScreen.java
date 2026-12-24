package io.github.kikomola.civicraft.client.screen;

import org.lwjgl.glfw.GLFW;

import com.mojang.blaze3d.platform.InputConstants;

import io.github.kikomola.civicraft.client.BoardCamera;
import io.github.kikomola.civicraft.client.ClientGame;
import io.github.kikomola.civicraft.client.Diorama;
import io.github.kikomola.civicraft.core.Feature;
import io.github.kikomola.civicraft.core.GameSetup;
import io.github.kikomola.civicraft.core.HexGrid;
import io.github.kikomola.civicraft.core.Relief;
import io.github.kikomola.civicraft.core.Tile;
import io.github.kikomola.civicraft.core.Unit;
import net.minecraft.Util;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.phys.Vec3;

/** Manejo de la partida: transparente, con el tablero detras. */
public class BoardScreen extends Screen {
    private static final int MARGIN = 6;

    private long lastFrame = Util.getMillis();
    private boolean draggingMinimap;
    private boolean panned;
    private int mapX;
    private int mapY;
    private int mapWidth;
    private int mapHeight;
    private UiButton endTurn;

    public BoardScreen() {
        super(Component.translatable("civicraft.board.title"));
    }

    @Override
    protected void init() {
        ClientGame game = ClientGame.current();
        if (game == null) {
            return;
        }
        mapWidth = Math.min(150, width / 3);
        mapHeight = game.minimap().heightFor(mapWidth);
        mapX = MARGIN + 4;
        mapY = height - MARGIN - 4 - mapHeight;
        endTurn = addRenderableWidget(new UiButton(width - MARGIN - 110, height - MARGIN - 22, 110, 22,
                Component.translatable("civicraft.board.end_turn"), UiButton.Style.PRIMARY, this::endTurn));
        endTurn.active = game.viewer() >= 0;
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

        renderTurn(g, game);
        renderTileInfo(g, game);
        renderMinimap(g, game);
        renderUnit(g, game);
        super.render(g, mouseX, mouseY, partialTick);
    }

    private double aspect() {
        return (double) minecraft.getWindow().getWidth() / minecraft.getWindow().getHeight();
    }

    // --- HUD ---

    private void renderTurn(GuiGraphics g, ClientGame game) {
        Component turn = Component.translatable("civicraft.board.turn", game.state().turn());
        Component who = game.viewer() < 0 ? Component.translatable("civicraft.board.observer")
                : Component.translatable("civicraft.faction." + game.faction(game.viewer()).id());
        int w = font.width(turn) + font.width(who) + 34;
        Ui.panel(g, MARGIN, MARGIN, w, 20);
        if (game.viewer() >= 0) {
            g.fill(MARGIN + 7, MARGIN + 6, MARGIN + 15, MARGIN + 14, 0xFF000000 | GameSetup.playerColor(game.viewer()));
        }
        g.drawString(font, who, MARGIN + 19, MARGIN + 6, Ui.PARCHMENT, true);
        g.drawString(font, turn, MARGIN + w - 7 - font.width(turn), MARGIN + 6, Ui.GOLD, true);
    }

    private void renderTileInfo(GuiGraphics g, ClientGame game) {
        if (game.hovered() < 0) {
            return;
        }
        Tile tile = game.board().map().tile(game.hovered());
        MutableComponent name = Component.translatable("civicraft.terrain." + tile.terrain().id());
        if (tile.relief() != Relief.FLAT) {
            name.append(" · ").append(Component.translatable("civicraft.relief." + tile.relief().id()));
        }
        if (tile.feature() != Feature.NONE) {
            name.append(" · ").append(Component.translatable("civicraft.feature." + tile.feature().id()));
        }
        int player = Math.max(0, game.viewer());
        Component cost = tile.isPassable()
                ? Component.translatable("civicraft.board.cost", game.faction(player).movementCost(tile))
                : Component.translatable("civicraft.board.impassable");
        int w = Math.max(font.width(name), font.width(cost)) + 16;
        int x = width - MARGIN - w;
        Ui.panel(g, x, MARGIN, w, 32);
        g.drawString(font, name, x + 8, MARGIN + 7, Ui.PARCHMENT, true);
        g.drawString(font, cost, x + 8, MARGIN + 18, tile.isPassable() ? Ui.TEAL : 0xFFE08A7A, true);
    }

    private void renderMinimap(GuiGraphics g, ClientGame game) {
        Ui.panel(g, mapX - 4, mapY - 4, mapWidth + 8, mapHeight + 8);
        // La vuelta que se ve es la que centra el mapa en la camara.
        double lap = game.board().grid().widthInBlocks();
        double pan = game.camera().x() / lap - 0.5;
        pan -= Math.floor(pan);
        game.minimap().draw(g, mapX, mapY, mapWidth, mapHeight, pan);
        g.enableScissor(mapX, mapY, mapX + mapWidth, mapY + mapHeight);
        for (Unit unit : game.state().units()) {
            int col = game.board().grid().col(unit.tile());
            int row = game.board().grid().row(unit.tile());
            double u = HexGrid.centerX(col, row) / lap - pan;
            int x = mapX + (int) ((u - Math.floor(u)) * mapWidth);
            int y = mapY + (int) (HexGrid.centerZ(row) / game.board().grid().depthInBlocks() * mapHeight);
            g.fill(x - 2, y - 2, x + 2, y + 2, 0xFF10131A);
            g.fill(x - 1, y - 1, x + 1, y + 1, 0xFF000000 | GameSetup.playerColor(unit.owner()));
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

    private int unitPanelY() {
        return height - MARGIN - 22 - 4 - 46;
    }

    private void renderUnit(GuiGraphics g, ClientGame game) {
        Unit unit = game.selected();
        if (unit == null) {
            return;
        }
        int w = 150;
        int x = width - MARGIN - w;
        int y = unitPanelY();
        Ui.panel(g, x, y, w, 46);
        g.fill(x + 5, y + 5, x + 37, y + 41, Ui.INK_LIGHT);
        Ui.frame(g, x + 5, y + 5, 32, 36, 0xFF000000 | GameSetup.playerColor(unit.owner()));
        g.enableScissor(x + 6, y + 6, x + 36, y + 40);
        float scale = switch (unit.type()) {
            case CAMEL_SCOUT -> 8.5F;
            default -> 14;
        };
        Diorama.unit(g, unit.type(), game.faction(unit.owner()), x + 21, y + 37, scale, Util.getMillis() % 3_600_000L / 1000F);
        g.disableScissor();
        int ty = Ui.paragraph(g, Component.translatable("civicraft.unit." + unit.type().id()), x + 42, y + 8, w - 48, Ui.GOLD);
        Ui.paragraph(g, unit.owner() == game.viewer()
                ? Component.translatable("civicraft.board.moves", unit.movesLeft(), unit.type().movement)
                : Component.translatable("civicraft.board.rival", unit.owner() + 1), x + 42, ty + 1, w - 48, Ui.PARCHMENT);
    }

    // --- Entrada ---

    private boolean overHud(double mouseX, double mouseY) {
        ClientGame game = ClientGame.current();
        return overMinimap(mouseX, mouseY)
                || mouseX >= width - MARGIN - 110 && mouseY >= height - MARGIN - 22
                || game != null && game.selected() != null && mouseX >= width - MARGIN - 150 && mouseY >= unitPanelY();
    }

    private boolean overMinimap(double mouseX, double mouseY) {
        return mouseX >= mapX && mouseX < mapX + mapWidth && mouseY >= mapY && mouseY < mapY + mapHeight;
    }

    private void panWithKeys(ClientGame game) {
        long now = Util.getMillis();
        double amount = Math.min(0.1, (now - lastFrame) / 1000.0) * game.camera().distance();
        lastFrame = now;
        double dx = axis(minecraft.options.keyLeft, GLFW.GLFW_KEY_LEFT, minecraft.options.keyRight, GLFW.GLFW_KEY_RIGHT);
        double dz = axis(minecraft.options.keyUp, GLFW.GLFW_KEY_UP, minecraft.options.keyDown, GLFW.GLFW_KEY_DOWN);
        if (dx != 0 || dz != 0) {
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
        ClientGame game = ClientGame.current();
        if (super.mouseClicked(mouseX, mouseY, button) || game == null) {
            setFocused(null); // que Intro y Espacio no repulsen el boton
            return true;
        }
        panned = false;
        if (button == 0 && overMinimap(mouseX, mouseY)) {
            draggingMinimap = true;
            lookAtMinimap(game, mouseX, mouseY);
        } else if (button == 1 && game.hovered() >= 0) {
            game.orderMove(game.hovered());
        }
        return true;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        ClientGame game = ClientGame.current();
        if (game == null || button != 0 && button != 2) {
            return false;
        }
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
        if (game != null && button == 0 && !draggingMinimap && !panned && !overHud(mouseX, mouseY) && game.hovered() >= 0) {
            game.select(game.state().unitAt(game.hovered()));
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
            game.camera().zoom(scrollY);
        }
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        ClientGame game = ClientGame.current();
        if (game == null) {
            return false;
        }
        switch (key) {
            case GLFW.GLFW_KEY_ESCAPE -> {
                minecraft.setScreen(null); // pauseGame no hace nada si ya hay una pantalla abierta
                minecraft.pauseGame(false);
            }
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> endTurn();
            case GLFW.GLFW_KEY_TAB -> game.selectNext();
            case GLFW.GLFW_KEY_G -> game.toggleGrid();
            case GLFW.GLFW_KEY_C -> {
                if (game.selected() != null) {
                    game.camera().lookAt(game.selected().tile());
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
