package io.github.kikomola.civicraft;

import io.github.kikomola.civicraft.client.ClientEvents;
import io.github.kikomola.civicraft.client.ClientSettings;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;

// Punto de entrada de cliente: no se carga en servidores dedicados,
// asi que aqui si se puede usar codigo de net.minecraft.client.
@Mod(value = CiviCraft.MOD_ID, dist = Dist.CLIENT)
public class CiviCraftClient {
    public CiviCraftClient(IEventBus modEventBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, ClientSettings.SPEC);
        ClientEvents.register(modEventBus);
    }
}
