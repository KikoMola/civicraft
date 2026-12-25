package io.github.kikomola.civicraft.client;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import io.github.kikomola.civicraft.core.Project;
import io.github.kikomola.civicraft.core.Tip;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Preferencias de este jugador, en {@code config/civicraft-client.toml}. */
public final class ClientSettings {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();
    private static final ModConfigSpec.BooleanValue AUTO_TURN = BUILDER
            .comment("Pasar turno solo cuando no queda nada pendiente", "End the turn by itself once nothing is pending")
            .define("autoTurn", true);
    private static final ModConfigSpec.BooleanValue TIPS = BUILDER
            .comment("Dar consejos a quien empieza", "Show tips to beginners")
            .define("tips", true);
    private static final ModConfigSpec.ConfigValue<List<? extends String>> READ_TIPS = BUILDER
            .comment("Consejos que ya se han leido y no vuelven a salir", "Tips already read, which do not show up again")
            .defineListAllowEmpty("readTips", List.of(), () -> "", String.class::isInstance);
    private static final ModConfigSpec.ConfigValue<List<? extends String>> FOLDED = BUILDER
            .comment("Apartados plegados en la lista de produccion", "Folded sections of the production list")
            .defineListAllowEmpty("folded", List.of(), () -> "", String.class::isInstance);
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

    public static boolean tips() {
        return TIPS.get();
    }

    /** Al volver a encenderlos se olvida cuales estaban leidos. */
    public static void setTips(boolean value) {
        TIPS.set(value);
        if (value) {
            READ_TIPS.set(List.of());
        }
        SPEC.save();
    }

    /** Si el jugador ha plegado un apartado de la lista de produccion. */
    public static boolean isFolded(Project.Theme theme) {
        return FOLDED.get().contains(theme.id());
    }

    public static void toggleFolded(Project.Theme theme) {
        FOLDED.set(Stream.of(Project.Theme.values()).filter(other -> isFolded(other) != (other == theme)).map(Project.Theme::id).toList());
        FOLDED.save();
    }

    public static Set<Tip> readTips() {
        Set<Tip> read = EnumSet.noneOf(Tip.class);
        Stream.of(Tip.values()).filter(tip -> READ_TIPS.get().contains(tip.id())).forEach(read::add);
        return read;
    }

    public static void setRead(Tip tip) {
        Set<Tip> read = readTips();
        if (read.add(tip)) {
            READ_TIPS.set(read.stream().map(Tip::id).toList());
            READ_TIPS.save();
        }
    }
}
