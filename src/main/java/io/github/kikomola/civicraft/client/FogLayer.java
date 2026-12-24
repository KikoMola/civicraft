package io.github.kikomola.civicraft.client;

import java.io.IOException;
import java.util.function.IntToLongFunction;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlConst;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;

import io.github.kikomola.civicraft.CiviCraft;
import io.github.kikomola.civicraft.core.Fog;
import io.github.kikomola.civicraft.core.HexGrid;
import io.github.kikomola.civicraft.core.TerrainShape;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import org.joml.Matrix4f;

/**
 * La niebla de guerra en pantalla: papel de mapa sobre lo inexplorado y penumbra sobre lo que ya no se ve. Va
 * por detras de las reglas para que se abra al paso de las unidades.
 */
final class FogLayer implements AutoCloseable {
    /** Niveles por segundo. */
    private static final double SPEED = 3;
    private static final ResourceLocation PAPER = ResourceLocation.withDefaultNamespace("textures/map/map_background.png");

    private static ShaderInstance shader;
    /** Copia de la escena: no se puede leer de la imagen en la que se esta dibujando. */
    private static RenderTarget scene;

    private final HexGrid grid;
    /** Lo que se muestra de cada casilla: 0 sin explorar, 1 explorada, 2 a la vista. */
    private final float[] shown;
    private final int[] target;
    /** Momento en que cada casilla empieza a cambiar. */
    private final long[] since;
    private final DynamicTexture tiles;
    private boolean moving;

    FogLayer(HexGrid grid, Fog fog) {
        this.grid = grid;
        shown = new float[grid.tileCount()];
        target = new int[grid.tileCount()];
        since = new long[grid.tileCount()];
        tiles = new DynamicTexture(new NativeImage(grid.cols(), grid.rows(), false));
        reset(fog);
    }

    static void register(RegisterShadersEvent event) {
        try {
            event.registerShader(new ShaderInstance(event.getResourceProvider(), CiviCraft.id("fog"), DefaultVertexFormat.POSITION),
                    loaded -> shader = loaded);
        } catch (IOException e) {
            throw new IllegalStateException("No se ha podido cargar el shader de la niebla", e);
        }
    }

    static int level(Fog fog, int tile) {
        return fog.isVisible(tile) ? 2 : fog.isExplored(tile) ? 1 : 0;
    }

    /** Muestra otra niebla de golpe. */
    void reset(Fog fog) {
        for (int tile = 0; tile < target.length; tile++) {
            target[tile] = level(fog, tile);
            shown[tile] = target[tile];
        }
        upload();
    }

    /** @param when momento en que debe empezar a cambiar cada casilla */
    void moveTo(Fog fog, IntToLongFunction when) {
        for (int tile = 0; tile < target.length; tile++) {
            int level = level(fog, tile);
            if (level != target[tile]) {
                target[tile] = level;
                since[tile] = when.applyAsLong(tile);
                moving = true;
            }
        }
    }

    void update(double seconds) {
        if (!moving) {
            return;
        }
        long now = Util.getMillis();
        moving = false;
        boolean changed = false;
        for (int tile = 0; tile < target.length; tile++) {
            if (shown[tile] != target[tile]) {
                moving = true;
                if (now >= since[tile]) {
                    shown[tile] = Mth.approach(shown[tile], target[tile], (float) (SPEED * seconds));
                    changed = true;
                }
            }
        }
        if (changed) {
            upload();
        }
    }

    /** Si ya se ve el terreno de una casilla. */
    boolean isUncovered(int tile) {
        return shown[tile] >= 0.5F;
    }

    private void upload() {
        for (int tile = 0; tile < shown.length; tile++) {
            tiles.getPixels().setPixelRGBA(grid.col(tile), grid.row(tile), 0xFF000000 | Math.round(shown[tile] * 127.5F));
        }
        tiles.upload();
    }

    /** Cubre la escena ya terminada. Deja en la profundidad un suelo liso donde esta el papel. */
    void draw(Vec3 eye, Matrix4f modelView, Matrix4f projection) {
        Minecraft mc = Minecraft.getInstance();
        RenderTarget main = mc.getMainRenderTarget();
        copyScene(main);
        Matrix4f viewProjection = new Matrix4f(projection).mul(modelView);
        shader.setSampler("Scene", scene.getColorTextureId());
        shader.setSampler("Depth", scene.getDepthTextureId());
        shader.setSampler("Tiles", tiles.getId());
        shader.setSampler("Paper", mc.getTextureManager().getTexture(PAPER).getId());
        shader.safeGetUniform("ViewProj").set(viewProjection);
        shader.safeGetUniform("InvViewProj").set(new Matrix4f(viewProjection).invert());
        // En floats: lejos del origen se perderia precision.
        shader.safeGetUniform("Eye").set((float) Mth.positiveModulo(eye.x, grid.widthInBlocks()), (float) eye.y, (float) eye.z);
        shader.safeGetUniform("PaperX").set((float) Mth.positiveModulo(eye.x, 192.0));
        shader.safeGetUniform("Levels").set((float) (TerrainShape.LAND_Y + 1), (float) (BoardRenderer.UNDERGROUND_Y + 1));

        RenderSystem.disableBlend();
        RenderSystem.disableCull();
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GlConst.GL_ALWAYS);
        RenderSystem.depthMask(true);
        RenderSystem.setShader(() -> shader);
        BufferBuilder quad = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
        quad.addVertex(0, 0, 0);
        quad.addVertex(1, 0, 0);
        quad.addVertex(1, 1, 0);
        quad.addVertex(0, 1, 0);
        BufferUploader.drawWithShader(quad.buildOrThrow());
        RenderSystem.depthFunc(GlConst.GL_LEQUAL);
        RenderSystem.enableCull();
    }

    private static void copyScene(RenderTarget main) {
        // Con graficos fabulosos, la composicion final estropea la profundidad de la imagen principal. La buena,
        // agua incluida, queda en el buffer de lo translucido, que en los demas modos no existe.
        RenderTarget translucent = Minecraft.getInstance().levelRenderer.getTranslucentTarget();
        RenderTarget depth = translucent != null ? translucent : main;
        if (scene == null) {
            scene = new TextureTarget(main.width, main.height, true, Minecraft.ON_OSX);
        } else if (scene.width != main.width || scene.height != main.height) {
            scene.resize(main.width, main.height, Minecraft.ON_OSX);
        }
        if (depth.isStencilEnabled() && !scene.isStencilEnabled()) {
            scene.enableStencil(); // para copiar la profundidad, ambos formatos deben coincidir
        }
        copy(main, GlConst.GL_COLOR_BUFFER_BIT);
        copy(depth, GlConst.GL_DEPTH_BUFFER_BIT);
        main.bindWrite(false);
    }

    private static void copy(RenderTarget from, int what) {
        GlStateManager._glBindFramebuffer(GlConst.GL_READ_FRAMEBUFFER, from.frameBufferId);
        GlStateManager._glBindFramebuffer(GlConst.GL_DRAW_FRAMEBUFFER, scene.frameBufferId);
        GlStateManager._glBlitFrameBuffer(0, 0, from.width, from.height, 0, 0, scene.width, scene.height, what, GlConst.GL_NEAREST);
    }

    @Override
    public void close() {
        tiles.close();
    }
}
