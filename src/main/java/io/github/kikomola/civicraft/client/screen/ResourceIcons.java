package io.github.kikomola.civicraft.client.screen;

import java.util.EnumMap;
import java.util.Map;

import io.github.kikomola.civicraft.core.Resource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Objeto del juego que representa a cada recurso. */
final class ResourceIcons {
    private static final Map<Resource, ItemStack> ICONS = new EnumMap<>(Resource.class);

    private ResourceIcons() {
    }

    static ItemStack of(Resource resource) {
        return ICONS.computeIfAbsent(resource, r -> new ItemStack(switch (r) {
            case NONE -> Items.AIR;
            case WHEAT -> Items.WHEAT;
            case PUMPKINS -> Items.PUMPKIN;
            case PIGS -> Items.PORKCHOP;
            case COWS -> Items.BEEF;
            case SHEEP -> Items.WHITE_WOOL;
            case CHICKENS -> Items.EGG;
            case FISH -> Items.COD;
            case IRON -> Items.RAW_IRON;
            case SCULK -> Items.ECHO_SHARD;
            case GHAST_TEARS -> Items.GHAST_TEAR;
            case PRISMARINE -> Items.PRISMARINE_SHARD;
        }));
    }
}
