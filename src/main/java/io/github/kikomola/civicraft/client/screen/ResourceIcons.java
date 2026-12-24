package io.github.kikomola.civicraft.client.screen;

import java.util.HashMap;
import java.util.Map;

import io.github.kikomola.civicraft.client.Guise;
import io.github.kikomola.civicraft.core.Resource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Objeto del juego que representa a cada recurso. */
final class ResourceIcons {
    private static final Map<Item, ItemStack> ICONS = new HashMap<>();

    private ResourceIcons() {
    }

    static ItemStack of(Resource resource) {
        return ICONS.computeIfAbsent(switch (Guise.world()) {
            case OVERWORLD -> item(resource);
            case NETHER -> nether(resource);
            case END -> end(resource);
        }, ItemStack::new);
    }

    private static Item nether(Resource resource) {
        return switch (resource) {
            case WHEAT -> Items.NETHER_WART;
            case PUMPKINS -> Items.WARPED_FUNGUS;
            case FISH -> Items.MAGMA_CREAM;
            case IRON -> Items.NETHERITE_SCRAP;
            case PRISMARINE -> Items.MAGMA_BLOCK;
            default -> item(resource);
        };
    }

    private static Item end(Resource resource) {
        return switch (resource) {
            case WHEAT -> Items.CHORUS_FRUIT;
            case PUMPKINS -> Items.CHORUS_FLOWER;
            case COWS -> Items.RED_MUSHROOM;
            case IRON -> Items.CRYING_OBSIDIAN;
            default -> item(resource);
        };
    }

    private static Item item(Resource resource) {
        return switch (resource) {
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
        };
    }
}
