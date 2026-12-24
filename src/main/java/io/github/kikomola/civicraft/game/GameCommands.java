package io.github.kikomola.civicraft.game;

import com.mojang.brigadier.arguments.IntegerArgumentType;

import io.github.kikomola.civicraft.CiviCraft;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * {@code /meridiano jugador <n>}: sentarse en el sitio de otro jugador. Mientras los rivales no jueguen solos,
 * es la forma de moverlos: para probar o para turnarse dos personas en el mismo ordenador.
 */
@EventBusSubscriber(modid = CiviCraft.MOD_ID)
public final class GameCommands {
    private GameCommands() {
    }

    @SubscribeEvent
    static void onRegister(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("meridiano")
                .requires(source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("jugador").then(Commands.argument("n", IntegerArgumentType.integer(1))
                        .executes(context -> sit(context.getSource(), IntegerArgumentType.getInteger(context, "n"))))));
    }

    private static int sit(CommandSourceStack source, int number) {
        BoardGame game = BoardGame.get(source.getServer());
        if (game == null || !game.sit(number - 1)) {
            source.sendFailure(Component.translatable("civicraft.command.no_player", number));
            return 0;
        }
        GameEvents.syncAll(game, source.getServer());
        return number;
    }
}
