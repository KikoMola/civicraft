package io.github.kikomola.civicraft.client;

import io.github.kikomola.civicraft.core.Faction;
import io.github.kikomola.civicraft.core.UnitType;
import io.github.kikomola.civicraft.core.World;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * Los terrenos, los recursos y los monstruos son los mismos en todos los mundos, pero en cada uno se llaman y se
 * dibujan a su manera.
 */
public final class Guise {
    private Guise() {
    }

    /** El mundo de la partida en curso. En los menus, la superficie. */
    public static World world() {
        ClientGame game = ClientGame.current();
        return game == null ? World.OVERWORLD : game.board().setup().world();
    }

    public static boolean isNether() {
        return world() == World.NETHER;
    }

    public static boolean isEnd() {
        return world() == World.END;
    }

    /** Como se llama una tropa. Los ghasts de los endermen son crias de dragon. */
    public static MutableComponent unit(UnitType type, Faction faction) {
        return text("civicraft.unit." + (type == UnitType.GHAST && faction == Faction.ENDERMEN ? "hatchling" : type.id()));
    }

    /** Un texto o, si lo hay, el que le corresponde en el mundo de la partida. */
    public static MutableComponent text(String key, Object... args) {
        return text(world(), key, args);
    }

    public static MutableComponent text(World world, String key, Object... args) {
        String own = key + "." + world.id();
        return Component.translatable(I18n.exists(own) ? own : key, args);
    }
}
