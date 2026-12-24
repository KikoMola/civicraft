package io.github.kikomola.civicraft.client;

import java.util.BitSet;
import java.util.concurrent.atomic.AtomicInteger;

import com.mojang.blaze3d.platform.NativeImage;

import io.github.kikomola.civicraft.CiviCraft;
import io.github.kikomola.civicraft.core.BoardMap;
import io.github.kikomola.civicraft.core.Fog;
import io.github.kikomola.civicraft.core.Feature;
import io.github.kikomola.civicraft.core.HexGrid;
import io.github.kikomola.civicraft.core.MapColors;
import io.github.kikomola.civicraft.core.Tile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/** Imagen de un tablero con sus hexagonos. Se repite en horizontal, igual que el mapa. */
public final class MapTexture implements AutoCloseable {
    /** Bloques por pixel. */
    private static final int STEP = 2;
    /** Color de lo inexplorado, el del papel de los mapas del juego. */
    private static final int PAPER = 0xC0A882;
    private static final AtomicInteger NEXT_ID = new AtomicInteger();

    private final ResourceLocation location = CiviCraft.id("map/" + NEXT_ID.getAndIncrement());
    private final int width;
    private final int height;
    /** Casilla de cada pixel y su color sin niebla. */
    private final int[] tiles;
    private final int[] colors;
    /** Pixeles del vacio del End. */
    private final BitSet hollow = new BitSet();
    private final DynamicTexture texture;

    public MapTexture(BoardMap map) {
        width = map.grid().widthInBlocks() / STEP;
        height = map.grid().depthInBlocks() / STEP;
        tiles = new int[width * height];
        colors = new int[width * height];
        NativeImage image = new NativeImage(width, height, false);
        for (int py = 0; py < height; py++) {
            for (int px = 0; px < width; px++) {
                HexGrid.Cell cell = cellAt(px, py);
                Tile tile = map.tile(cell.col(), cell.row());
                HexGrid.Cell east = cellAt(px + 1, py);
                HexGrid.Cell south = cellAt(px, py + 1);
                double shade = 1;
                if (!cell.equals(east) || !cell.equals(south)) {
                    boolean shore = map.tile(east.col(), east.row()).terrain().water != tile.terrain().water
                            || map.tile(south.col(), south.row()).terrain().water != tile.terrain().water;
                    shade = shore ? 0.55 : 0.9;
                }
                tiles[py * width + px] = map.grid().index(cell.col(), Math.clamp(cell.row(), 0, map.grid().rows() - 1));
                colors[py * width + px] = scaled(MapColors.of(map.world(), tile), shade);
                hollow.set(py * width + px, tile.feature() == Feature.VOID);
                image.setPixelRGBA(px, py, abgr(colors[py * width + px]));
            }
        }
        texture = new DynamicTexture(image);
        Minecraft.getInstance().getTextureManager().register(location, texture);
    }

    /** Deja el vacio transparente. */
    void pierce() {
        NativeImage image = texture.getPixels();
        hollow.stream().forEach(i -> image.setPixelRGBA(i % width, i / width, 0));
        texture.upload();
    }

    /** Tapa lo que un jugador no conoce y apaga lo que no ve. Por el vacio conocido se ve lo que haya detras. */
    void veil(Fog fog) {
        NativeImage image = texture.getPixels();
        for (int i = 0; i < tiles.length; i++) {
            int level = FogLayer.level(fog, tiles[i]);
            image.setPixelRGBA(i % width, i / width, level > 0 && hollow.get(i) ? 0 : abgr(switch (level) {
                case 0 -> PAPER;
                case 1 -> faded(colors[i]);
                default -> colors[i];
            }));
        }
        texture.upload();
    }

    private static HexGrid.Cell cellAt(int px, int py) {
        return HexGrid.cellAt(px * STEP + 1, py * STEP + 1);
    }

    private static int scaled(int rgb, double shade) {
        int r = (int) ((rgb >> 16 & 0xFF) * shade);
        int g = (int) ((rgb >> 8 & 0xFF) * shade);
        int b = (int) ((rgb & 0xFF) * shade);
        return r << 16 | g << 8 | b;
    }

    private static int faded(int rgb) {
        int grey = ((rgb >> 16 & 0xFF) * 3 + (rgb >> 8 & 0xFF) * 6 + (rgb & 0xFF)) / 10;
        return scaled(rgb, 0.3) + scaled(grey << 16 | grey << 8 | grey, 0.3);
    }

    private static int abgr(int rgb) {
        return 0xFF000000 | (rgb & 0xFF) << 16 | rgb & 0xFF00 | rgb >> 16 & 0xFF;
    }

    ResourceLocation location() {
        return location;
    }

    /** Alto que corresponde a un ancho dado sin deformar el mapa. */
    public int heightFor(int drawWidth) {
        return Math.round((float) drawWidth * height / width);
    }

    public int widthFor(int drawHeight) {
        return Math.round((float) drawHeight * width / height);
    }

    /** @param pan desplazamiento horizontal en vueltas (0 a 1) */
    public void draw(GuiGraphics g, int x, int y, int drawWidth, int drawHeight, double pan) {
        g.blit(location, x, y, drawWidth, drawHeight, (float) (pan * width), 0, width, height, width, height);
    }

    @Override
    public void close() {
        Minecraft.getInstance().getTextureManager().release(location);
    }
}
