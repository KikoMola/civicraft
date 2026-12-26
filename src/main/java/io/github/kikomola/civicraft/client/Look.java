package io.github.kikomola.civicraft.client;

import io.github.kikomola.civicraft.core.Faction;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * Aspecto de una faccion en las pantallas y en sus unidades. Con que construye esta en {@link io.github.kikomola.civicraft.world.Style}.
 *
 * @param people    de que estan hechas sus gentes
 * @param villager  ropa de sus aldeanos: el bioma del que son
 * @param leader    oficio de quien la dirige
 * @param boat      madera de sus barcas
 * @param boatItem  la barca como objeto
 * @param skyTop    cielo de su tierra, arriba
 * @param skyBottom y en el horizonte
 */
public record Look(People people, String villager, String leader, Boat.Type boat, Item boatItem, int skyTop, int skyBottom) {
    private static final Look SIROCCO = new Look("desert", "cartographer", Boat.Type.ACACIA, Items.ACACIA_CHEST_BOAT, 0xFF6FB2DA, 0xFFF6D9A0);
    private static final Look BLIZZARD = new Look("snow", "weaponsmith", Boat.Type.SPRUCE, Items.SPRUCE_CHEST_BOAT, 0xFF39506F, 0xFFB9CFE0);

    private static final Look MEADOW = new Look("plains", "farmer", Boat.Type.OAK, Items.OAK_CHEST_BOAT, 0xFF5FA8E8, 0xFFD6EFC0);
    private static final Look SAVANNA = new Look("savanna", "leatherworker", Boat.Type.JUNGLE, Items.JUNGLE_CHEST_BOAT, 0xFF7C6BB5, 0xFFF7B267);
    private static final Look TAIGA = new Look("taiga", "fletcher", Boat.Type.DARK_OAK, Items.DARK_OAK_CHEST_BOAT, 0xFF2E5D5A, 0xFFB5D3B0);

    private static final Look RAIDERS = new Look(People.ILLAGERS, "", "leader", Boat.Type.BIRCH, Items.BIRCH_CHEST_BOAT, 0xFF3B4454, 0xFFB4AEA2);

    /** Sus barcas, cuando no hay lava por la que ir, son de mangle: la madera mas roja. */
    private static final Look PIGLINS = new Look(People.PIGLINS, "", "leader", Boat.Type.MANGROVE, Items.MANGROVE_CHEST_BOAT, 0xFF3A0D12, 0xFFC4502B);

    private static final Look ENDERMEN = new Look(People.ENDERMEN, "", "leader", Boat.Type.CHERRY, Items.CHERRY_CHEST_BOAT, 0xFF0D0716, 0xFF6E4B8F);

    /** Los modelos con los que se dibuja a los civiles, a la milicia y a quien va montado. */
    enum People {
        VILLAGERS, ILLAGERS, PIGLINS, ENDERMEN
    }

    private Look(String villager, String leader, Boat.Type boat, Item boatItem, int skyTop, int skyBottom) {
        this(People.VILLAGERS, villager, leader, boat, boatItem, skyTop, skyBottom);
    }

    public static Look of(Faction faction) {
        return switch (faction) {
            case SIROCCO -> SIROCCO;
            case BLIZZARD -> BLIZZARD;
            case MEADOW -> MEADOW;
            case SAVANNA -> SAVANNA;
            case TAIGA -> TAIGA;
            case PIGLINS -> PIGLINS;
            case ENDERMEN -> ENDERMEN;
            case NEUTRAL -> MEADOW; // cada una es del estilo de su tierra: ver CityState.kin
            case RAIDERS, BARBARIANS -> RAIDERS; // los barbaros no tienen ni lideres ni ciudades
        };
    }

    public void sky(GuiGraphics g, int x, int y, int width, int height) {
        g.fillGradient(x, y, x + width, y + height, skyTop, skyBottom);
    }
}
