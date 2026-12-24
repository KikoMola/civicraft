package io.github.kikomola.civicraft;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

// Punto de entrada comun: se carga tanto en cliente como en servidor dedicado.
// No importar aqui nada de net.minecraft.client: haria crashear el servidor.
@Mod(CiviCraft.MOD_ID)
public class CiviCraft {
    // Debe coincidir con mod_id en gradle.properties
    public static final String MOD_ID = "civicraft";
    public static final Logger LOGGER = LogUtils.getLogger();

    public CiviCraft(IEventBus modEventBus, ModContainer modContainer) {
        modEventBus.addListener(this::commonSetup);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        LOGGER.info("CiviCraft cargado (setup comun)");
    }
}
