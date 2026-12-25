package io.github.kikomola.civicraft.client;

import java.util.List;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexSorting;
import io.github.kikomola.civicraft.core.HexGrid;
import io.github.kikomola.civicraft.core.Rehearsal;
import io.github.kikomola.civicraft.core.Rehearsal.Act;
import io.github.kikomola.civicraft.core.Rehearsal.Cast;
import io.github.kikomola.civicraft.core.Rehearsal.Scene;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

/**
 * El campo de pruebas: un trozo de tablero sin partida ni mundo detras en el que ver una animacion las veces que haga falta. Lo que
 * se ve lo dibuja el mismo codigo que en una partida, asi que lo que falle aqui falla tambien alli.
 */
public final class Playground implements AutoCloseable {
    /** Lo que se espera antes de empezar, para ver como esta todo. */
    private static final long CURTAIN = 450;
    /** Lo que se deja ver el final. */
    private static final long BOW = 1000;
    /** Lo que duran las escenas en las que no pasa nada que tenga un final. */
    private static final long STILL = 3000;
    /** Una obra se mira con calma, antes y despues de terminarla. */
    private static final long SITE = 1300;
    private static final long OPENING = 2600;
    private static final long AILMENT = 600;
    /** Mas lejos se verian los bordes del decorado. */
    private static final double FARTHEST = 105;
    private static final double CLOSE_UP = 86;

    private final Landscape landscape = new Landscape();
    private Rehearsal rehearsal;
    private List<Act> acts;
    private ClientGame game;
    /** Lo que se esta viendo, o {@code null} si todos esperan. */
    @Nullable
    private Act act;
    private Scene scene;
    private boolean performed;
    /** Cuando empezo la escena y, si ya ha terminado, cuando lo hizo. */
    private long start;
    private long end;
    private long ailed;
    private boolean looping;

    public Playground(Cast cast) {
        cast(cast);
    }

    /** Cambia el reparto. Si lo que se estaba viendo sigue siendo posible, vuelve a empezar. */
    public void cast(Cast cast) {
        double before = rehearsal == null ? 0 : aside();
        rehearsal = Rehearsal.of(cast);
        acts = rehearsal.acts();
        BoardCamera old = game == null ? null : game.camera();
        game = ClientGame.rehearse(rehearsal.board(), rehearsal.idle());
        if (old != null) {
            game.camera().copy(old);
            game.camera().pan(0, aside() - before);
        }
        Sparks.clear();
        Act again = act;
        act = null;
        if (again != null && acts.contains(again)) {
            play(again);
        }
    }

    public Cast cast() {
        return rehearsal.cast();
    }

    /** Lo que se puede ver con este reparto. */
    public List<Act> acts() {
        return acts;
    }

    @Nullable
    public Act act() {
        return act;
    }

    public ClientGame game() {
        return game;
    }

    public void play(Act next) {
        if (acts.contains(next)) {
            act = next;
            scene = rehearsal.play(next);
            game.rewind(scene.before());
            Sparks.clear();
            performed = false;
            start = Clock.now();
            end = -1;
        }
    }

    public void stop() {
        act = null;
        game.rewind(rehearsal.idle());
        Sparks.clear();
    }

    public boolean isLooping() {
        return looping;
    }

    public void setLooping(boolean looping) {
        this.looping = looping;
    }

    /** @param rate 1 es el ritmo de la partida; 0, parado */
    public void setRate(double rate) {
        Clock.setRate(rate);
    }

    private void direct() {
        long now = Clock.now();
        if (now - ailed > AILMENT) {
            ailed = now;
            game.ail();
        }
        if (act == null) {
            return;
        }
        if (!performed && now - start >= (act == Act.RAISE ? SITE : CURTAIN) && landscape.isReady()) {
            performed = true;
            Vec3 view = game.camera().target();
            game.perform(scene);
            game.camera().lookAt(view.x, view.z); // las partidas llevan la camara a donde pasa algo, pero aqui ya esta
        }
        boolean still = scene.before() == scene.after();
        if (performed && end < 0 && !game.isActing() && (!still || now - start >= STILL)) {
            end = now;
        }
        if (end >= 0 && now - end >= (act == Act.RAISE ? OPENING : BOW)) {
            if (looping) {
                play(act);
            } else {
                stop();
            }
        }
    }

    // --- Camara ---

    /** Encuadra el escenario. @param left parte del ancho de la pantalla que tapan los paneles por la izquierda @param bottom y por abajo */
    public void frame(double left, double bottom) {
        Vec3 center = BoardRenderer.tileCenter(game.board(), rehearsal.center());
        double high = 2 * Math.tan(Math.toRadians(BoardCamera.FOV) / 2) * CLOSE_UP;
        game.camera().jumpTo(center.x - HexGrid.TILE_WIDTH / 2.0 - high * aspect() * left / 2, center.z + aside() + high * bottom / 2, CLOSE_UP);
    }

    /** Con algo al lado de la ciudad, se mira un poco mas abajo para que quepa. */
    private double aside() {
        return hasLandmark(rehearsal.cast()) ? HexGrid.ROW_SPACING / 2.0 : 0;
    }

    private static boolean hasLandmark(Cast cast) {
        return cast.rival().isCity() && cast.landmark() != null;
    }

    public void pan(double dx, double dy, int height) {
        double blocks = 2 * Math.tan(Math.toRadians(BoardCamera.FOV) / 2) * game.camera().distance() / height;
        game.camera().pan(-dx * blocks, -dy * blocks);
    }

    public void zoom(double steps) {
        if (steps > 0 || game.camera().distance() < FARTHEST) {
            game.camera().zoom(steps);
        }
    }

    private static double aspect() {
        var window = Minecraft.getInstance().getWindow();
        return (double) window.getWidth() / window.getHeight();
    }

    // --- Dibujo ---

    /** Avanza y dibuja el escenario en toda la pantalla, por detras de lo que venga despues. @param seconds desde el fotograma anterior */
    public void draw(double seconds) {
        landscape.show(rehearsal, game.shownCities(), game.state().camps());
        landscape.build();
        direct();
        game.camera().update(seconds);
        game.animate(seconds);

        Minecraft mc = Minecraft.getInstance();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        Vec3 eye = game.camera().position();
        double reach = game.camera().distance() * 1.6;
        Matrix4f view = new Matrix4f().rotation(game.camera().rotation().conjugate());
        Matrix4f projection = new Matrix4f().setPerspective((float) Math.toRadians(BoardCamera.FOV), (float) aspect(), 0.5F, 1000);
        float fog = RenderSystem.getShaderFogStart();
        RenderSystem.setShaderFogStart(Float.MAX_VALUE);
        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
        RenderSystem.backupProjectionMatrix();
        RenderSystem.setProjectionMatrix(projection, VertexSorting.DISTANCE_TO_ORIGIN);
        RenderSystem.getModelViewStack().pushMatrix().set(view);
        RenderSystem.applyModelViewMatrix();
        RenderSystem.enableDepthTest();
        Lighting.setupLevel();
        // Con los graficos en su mejor calidad, lo transparente se dibuja en lienzos que solo existen dentro de un mundo. Asi no los usa.
        mc.gameRenderer.setPanoramicMode(true);

        landscape.drawLand(eye, reach, view, projection);
        landscape.drawProps(eye, reach, buffers);
        BoardRenderer.stars(game, eye);
        BoardRenderer.units(game, eye);
        landscape.drawBeams(eye, reach, buffers);
        landscape.drawWater(eye, reach, view, projection);
        Sparks.draw(game, eye);
        BoardRenderer.portals(game, eye);
        BoardRenderer.overlays(game, eye);

        mc.gameRenderer.setPanoramicMode(false);
        RenderSystem.getModelViewStack().popMatrix();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.restoreProjectionMatrix();
        RenderSystem.setShaderFogStart(fog);
        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
        RenderSystem.defaultBlendFunc();
        Lighting.setupFor3DItems();
    }

    @Override
    public void close() {
        landscape.close();
        ClientGame.clear();
        Sparks.clear();
        Clock.reset();
    }
}
