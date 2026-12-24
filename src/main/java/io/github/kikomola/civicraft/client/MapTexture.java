package io.github.kikomola.civicraft.client;

import java.util.concurrent.atomic.AtomicInteger;

import com.mojang.blaze3d.platform.NativeImage;

import io.github.kikomola.civicraft.CiviCraft;
import io.github.kikomola.civicraft.core.BoardMap;
import io.github.kikomola.civicraft.core.HexGrid;
import io.github.kikomola.civicraft.core.Tile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/** Imagen de un tablero con sus hexagonos. Se repite en horizontal, igual que el mapa. */
public final class MapTexture implements AutoCloseable {
    /** Bloques por pixel. */
    private static final int STEP = 2;
    private static final AtomicInteger NEXT_ID = new AtomicInteger();

    private final ResourceLocation location = CiviCraft.id("map/" + NEXT_ID.getAndIncrement());
    private final int width;
    private final int height;

    public MapTexture(BoardMap map) {
        width = map.grid().widthInBlocks() / STEP;
        height = map.grid().depthInBlocks() / STEP;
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
                image.setPixelRGBA(px, py, abgr(tile.mapColor(), shade));
            }
        }
        Minecraft.getInstance().getTextureManager().register(location, new DynamicTexture(image));
    }

    private static HexGrid.Cell cellAt(int px, int py) {
        return HexGrid.cellAt(px * STEP + 1, py * STEP + 1);
    }

    private static int abgr(int rgb, double shade) {
        int r = (int) ((rgb >> 16 & 0xFF) * shade);
        int g = (int) ((rgb >> 8 & 0xFF) * shade);
        int b = (int) ((rgb & 0xFF) * shade);
        return 0xFF000000 | b << 16 | g << 8 | r;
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
