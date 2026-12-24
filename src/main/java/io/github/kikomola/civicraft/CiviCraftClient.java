package io.github.kikomola.civicraft;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

// Punto de entrada de cliente: no se carga en servidores dedicados,
// asi que aqui si se puede usar codigo de net.minecraft.client.
@Mod(value = CiviCraft.MOD_ID, dist = Dist.CLIENT)
public class CiviCraftClient {
    public CiviCraftClient(IEventBus modEventBus) {
        modEventBus.addListener(this::clientSetup);
    }

    private void clientSetup(FMLClientSetupEvent event) {
        CiviCraft.LOGGER.info("CiviCraft cargado (setup de cliente)");
    }
}
