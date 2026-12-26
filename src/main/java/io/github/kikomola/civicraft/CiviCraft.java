package io.github.kikomola.civicraft;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import io.github.kikomola.civicraft.core.Verdict;
import io.github.kikomola.civicraft.game.GameEvents;
import io.github.kikomola.civicraft.game.ServerSettings;
import io.github.kikomola.civicraft.network.Payloads;
import io.github.kikomola.civicraft.world.BoardWorld;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

// Punto de entrada comun: se carga tanto en cliente como en servidor dedicado.
// No importar aqui nada de net.minecraft.client: haria crashear el servidor.
@Mod(CiviCraft.MOD_ID)
public class CiviCraft {
    // Debe coincidir con mod_id en gradle.properties
    public static final String MOD_ID = "civicraft";
    public static final Logger LOGGER = LogUtils.getLogger();

    public CiviCraft(IEventBus modEventBus, ModContainer container) {
        if (FMLEnvironment.dist.isDedicatedServer()) {
            container.registerConfig(ModConfig.Type.STARTUP, ServerSettings.SPEC, "civicraft-new-game.toml");
        }
        BoardWorld.register(modEventBus);
        modEventBus.addListener(this::registerPayloads);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    private void registerPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("20");
        registrar.playToClient(Payloads.Sync.TYPE, Payloads.Sync.CODEC,
                (message, context) -> SyncReceiver.current.accept(message));
        registrar.playToServer(Payloads.MoveUnit.TYPE, Payloads.MoveUnit.CODEC, GameEvents::handleMove);
        registrar.playToServer(Payloads.Attack.TYPE, Payloads.Attack.CODEC, GameEvents::handleAttack);
        registrar.playToServer(Payloads.Fire.TYPE, Payloads.Fire.CODEC, GameEvents::handleFire);
        registrar.playToServer(Payloads.FoundCity.TYPE, Payloads.FoundCity.CODEC, GameEvents::handleFoundCity);
        registrar.playToServer(Payloads.Work.TYPE, Payloads.Work.CODEC, GameEvents::handleWork);
        registrar.playToServer(Payloads.Merge.TYPE, Payloads.Merge.CODEC, GameEvents::handleMerge);
        registrar.playToServer(Payloads.OrderUnit.TYPE, Payloads.OrderUnit.CODEC, GameEvents::handleOrder);
        registrar.playToServer(Payloads.Trade.TYPE, Payloads.Trade.CODEC, GameEvents::handleTrade);
        registrar.playToServer(Payloads.Enqueue.TYPE, Payloads.Enqueue.CODEC, GameEvents::handleEnqueue);
        registrar.playToServer(Payloads.Buy.TYPE, Payloads.Buy.CODEC, GameEvents::handleBuy);
        registrar.playToServer(Payloads.BuyLand.TYPE, Payloads.BuyLand.CODEC, GameEvents::handleBuyLand);
        registrar.playToServer(Payloads.EditQueue.TYPE, Payloads.EditQueue.CODEC, GameEvents::handleEditQueue);
        registrar.playToServer(Payloads.Study.TYPE, Payloads.Study.CODEC, GameEvents::handleStudy);
        registrar.playToServer(Payloads.Ponder.TYPE, Payloads.Ponder.CODEC, GameEvents::handlePonder);
        registrar.playToServer(Payloads.Adopt.TYPE, Payloads.Adopt.CODEC, GameEvents::handleAdopt);
        registrar.playToServer(Payloads.Decree.TYPE, Payloads.Decree.CODEC, GameEvents::handleDecree);
        registrar.playToClient(Payloads.Answer.TYPE, Payloads.Answer.CODEC, (message, context) -> AnswerReceiver.current.accept(message.verdict()));
        registrar.playToServer(Payloads.Bargain.TYPE, Payloads.Bargain.CODEC, GameEvents::handleBargain);
        registrar.playToServer(Payloads.Agree.TYPE, Payloads.Agree.CODEC, GameEvents::handleAgree);
        registrar.playToServer(Payloads.Talk.TYPE, Payloads.Talk.CODEC, GameEvents::handleTalk);
        registrar.playToServer(Payloads.EndTurn.TYPE, Payloads.EndTurn.CODEC, GameEvents::handleEndTurn);
        registrar.playToServer(Payloads.TakeSeat.TYPE, Payloads.TakeSeat.CODEC, GameEvents::handleTakeSeat);
        registrar.playToServer(Payloads.Look.TYPE, Payloads.Look.CODEC, GameEvents::handleLook);
    }

    /** El cliente se engancha aqui; asi el codigo comun no referencia clases de cliente. */
    public static final class SyncReceiver {
        public static java.util.function.Consumer<Payloads.Sync> current = message -> { };

        private SyncReceiver() {
        }
    }

    public static final class AnswerReceiver {
        public static java.util.function.Consumer<Verdict> current = verdict -> { };

        private AnswerReceiver() {
        }
    }
}
