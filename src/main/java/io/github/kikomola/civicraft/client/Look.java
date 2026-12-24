package io.github.kikomola.civicraft.client;

import io.github.kikomola.civicraft.core.Faction;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * Aspecto de una faccion en las pantallas y en sus unidades. Con que construye esta en {@link io.github.kikomola.civicraft.world.Style}.
 *
 * @param villager  ropa de sus aldeanos: el bioma del que son
 * @param leader    oficio de quien la dirige
 * @param boat      madera de sus barcas
 * @param boatItem  la barca como objeto
 * @param skyTop    cielo de su tierra, arriba
 * @param skyBottom y en el horizonte
 */
public record Look(String villager, String leader, Boat.Type boat, Item boatItem, int skyTop, int skyBottom) {
    private static final Look SIROCCO = new Look("desert", "cartographer", Boat.Type.ACACIA, Items.ACACIA_CHEST_BOAT, 0xFF6FB2DA, 0xFFF6D9A0);
    private static final Look BLIZZARD = new Look("snow", "weaponsmith", Boat.Type.SPRUCE, Items.SPRUCE_CHEST_BOAT, 0xFF39506F, 0xFFB9CFE0);

    public static Look of(Faction faction) {
        return switch (faction) {
            case SIROCCO -> SIROCCO;
            case BLIZZARD -> BLIZZARD;
        };
    }

    public void sky(GuiGraphics g, int x, int y, int width, int height) {
        g.fillGradient(x, y, x + width, y + height, skyTop, skyBottom);
    }
}
