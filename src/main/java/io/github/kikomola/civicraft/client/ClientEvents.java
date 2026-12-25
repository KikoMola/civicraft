package io.github.kikomola.civicraft.client;

import javax.annotation.Nullable;

import com.mojang.blaze3d.systems.RenderSystem;

import io.github.kikomola.civicraft.CiviCraft;
import io.github.kikomola.civicraft.client.screen.BoardScreen;
import io.github.kikomola.civicraft.client.screen.PlaygroundScreen;
import io.github.kikomola.civicraft.client.screen.SetupScreen;
import io.github.kikomola.civicraft.client.screen.UiButton;
import io.github.kikomola.civicraft.network.Payloads;
import net.minecraft.Util;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterDimensionSpecialEffectsEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Engancha la partida al bucle del cliente. */
@EventBusSubscriber(modid = CiviCraft.MOD_ID, value = Dist.CLIENT)
public final class ClientEvents {
    /** Bloques por tick a partir de los que se avisa al servidor de que la camara salta. */
    private static final double STRIDE = 6;

    private static long lastFrame;
    /** Donde estaba el jugador en el tick anterior. */
    @Nullable
    private static Vec3 told;

    private ClientEvents() {
    }

    public static void register(IEventBus modEventBus) {
        CiviCraft.SyncReceiver.current = ClientGame::receive;
        CiviCraft.AnswerReceiver.current = ClientGame::answer;
        modEventBus.addListener((EntityRenderersEvent.AddLayers event) -> UnitModels.bake(event.getEntityModels()));
        modEventBus.addListener(FogLayer::register);
        modEventBus.addListener((RegisterDimensionSpecialEffectsEvent event) ->
                event.register(CiviCraft.id("board"), new BoardEffects()));
    }

    /** Sin nubes ni cielo, que taparian el tablero visto desde arriba. */
    private static final class BoardEffects extends DimensionSpecialEffects {
        private static final Vec3 BACKDROP = new Vec3(0.06, 0.09, 0.16);
        private static final Vec3 NETHER = new Vec3(0.15, 0.04, 0.03);
        private static final Vec3 END = new Vec3(0.035, 0.02, 0.06);

        BoardEffects() {
            super(Float.NaN, true, SkyType.NONE, false, false);
        }

        @Override
        public Vec3 getBrightnessDependentFogColor(Vec3 color, float brightness) {
            return switch (Guise.world()) {
                case OVERWORLD -> BACKDROP;
                case NETHER -> NETHER;
                case END -> END;
            };
        }

        @Override
        public boolean isFoggyAt(int x, int y) {
            return false;
        }
    }

    @SubscribeEvent
    static void onTitleScreen(ScreenEvent.Init.Post event) {
        if (event.getScreen() instanceof TitleScreen title) {
            // Hueco encima del primer boton: el resto de botones baja un poco para no pisar el logo.
            int shift = 12;
            int first = title.height;
            for (var listener : event.getListenersList()) {
                if (listener instanceof AbstractWidget widget && widget.getHeight() == 20) {
                    first = Math.min(first, widget.getY());
                    widget.setY(widget.getY() + shift);
                }
            }
            int y = first + shift - 24;
            Component playground = Component.translatable("civicraft.title.playground");
            int side = Minecraft.getInstance().font.width(playground) + 12;
            event.addListener(new UiButton(title.width / 2 - 100, y, 196 - side, 20, Component.translatable("civicraft.title.play"),
                    UiButton.Style.PRIMARY, () -> Minecraft.getInstance().setScreen(new SetupScreen(title))));
            event.addListener(new UiButton(title.width / 2 + 100 - side, y, side, 20, playground, UiButton.Style.NORMAL,
                    () -> Minecraft.getInstance().setScreen(new PlaygroundScreen(title))));
        }
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (ClientGame.current() != null && mc.player != null && mc.screen == null && mc.getOverlay() == null) {
            mc.setScreen(new BoardScreen());
        }
    }

    /** El servidor desconfia de los saltos de quien no juega en su propio ordenador: se le avisa antes. */
    @SubscribeEvent
    static void beforeTick(ClientTickEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        ClientGame game = ClientGame.current();
        if (game == null || mc.player == null || mc.isPaused()) {
            return;
        }
        game.works().tick();
        Vec3 feet = mc.player.position(); // donde lo dejo el ultimo fotograma: es lo que se va a mandar en este tick
        if (!mc.hasSingleplayerServer() && (told == null || told.distanceTo(feet) > STRIDE)) {
            PacketDistributor.sendToServer(new Payloads.Look(feet.x, feet.y, feet.z));
        }
        told = feet;
    }

    @SubscribeEvent
    static void onChunkLoad(ChunkEvent.Load event) {
        ClientGame game = ClientGame.current();
        if (game != null && event.getLevel() instanceof ClientLevel level && event.getChunk() instanceof LevelChunk chunk) {
            game.works().dress(level, chunk);
        }
    }

    /** Los demas jugadores vuelan sobre el tablero, y un espectador los ve. */
    @SubscribeEvent
    static void onRenderPlayer(RenderPlayerEvent.Pre event) {
        if (ClientGame.current() != null) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientGame.clear();
        told = null;
    }

    /** La posicion se fija en cada fotograma, no en cada tick, para que el desplazamiento sea fluido. */
    @SubscribeEvent
    static void onFrame(RenderFrameEvent.Pre event) {
        long now = Util.getMillis();
        double seconds = Math.min(0.1, (now - lastFrame) / 1000.0);
        lastFrame = now;
        ClientGame game = ClientGame.current();
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (game == null || player == null) {
            return;
        }
        if (!mc.isPaused()) {
            game.camera().update(seconds);
        }
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        game.animate(seconds);
        Vec3 eye = game.camera().position();
        player.setDeltaMovement(Vec3.ZERO);
        player.moveTo(eye.x, eye.y - player.getEyeHeight(), eye.z, 180, game.camera().pitch());
        player.setOldPosAndRot();
        player.yHeadRot = player.yHeadRotO = 180;
    }

    @SubscribeEvent
    static void onFov(ViewportEvent.ComputeFov event) {
        if (ClientGame.current() != null) {
            event.setFOV(BoardCamera.FOV);
        }
    }

    @SubscribeEvent
    static void onHud(RenderGuiEvent.Pre event) {
        if (ClientGame.current() != null) {
            event.setCanceled(true); // sin mira, barra de objetos ni corazones
        }
    }

    @SubscribeEvent
    static void onRenderLevel(RenderLevelStageEvent event) {
        ClientGame game = ClientGame.current();
        if (game == null) {
            return;
        }
        Vec3 eye = event.getCamera().getPosition();
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            BoardRenderer.stars(game, eye);
            BoardRenderer.ground(game, eye);
            BoardRenderer.wildlife(game, eye);
            BoardRenderer.units(game, eye);
        } else if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            // Con la escena completa, agua y particulas incluidas en cualquier calidad de graficos.
            game.fog().draw(eye, event.getModelViewMatrix(), event.getProjectionMatrix());
            RenderSystem.getModelViewStack().pushMatrix().mul(event.getModelViewMatrix());
            RenderSystem.applyModelViewMatrix();
            BoardRenderer.portals(game, eye);
            BoardRenderer.overlays(game, eye);
            RenderSystem.getModelViewStack().popMatrix();
            RenderSystem.applyModelViewMatrix();
        }
    }
}
