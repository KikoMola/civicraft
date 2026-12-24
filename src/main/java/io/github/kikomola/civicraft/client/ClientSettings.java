package io.github.kikomola.civicraft.client;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Preferencias de este jugador, en {@code config/civicraft-client.toml}. */
public final class ClientSettings {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();
    private static final ModConfigSpec.BooleanValue AUTO_TURN = BUILDER
            .comment("Pasar turno solo cuando no queda nada pendiente")
            .define("autoTurn", true);
    public static final ModConfigSpec SPEC = BUILDER.build();

    private ClientSettings() {
    }

    public static boolean autoTurn() {
        return AUTO_TURN.get();
    }

    public static void setAutoTurn(boolean value) {
        AUTO_TURN.set(value);
        AUTO_TURN.save();
    }
}
