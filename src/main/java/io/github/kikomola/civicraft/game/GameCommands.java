package io.github.kikomola.civicraft.game;

import java.util.List;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import io.github.kikomola.civicraft.CiviCraft;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Para operadores, en espanol o en ingles. {@code /meridiano jugador <n>} o {@code player}: sentarse en el sitio de otro
 * jugador, que si lo lleva otra persona se queda con el tuyo. {@code /meridiano liberar <n>} o {@code free}: dejar un
 * sitio libre para quien entre despues.
 */
@EventBusSubscriber(modid = CiviCraft.MOD_ID)
public final class GameCommands {
    private GameCommands() {
    }

    @SubscribeEvent
    static void onRegister(RegisterCommandsEvent event) {
        LiteralArgumentBuilder<CommandSourceStack> command = Commands.literal("meridiano")
                .requires(source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS));
        for (String name : List.of("jugador", "player")) {
            command.then(Commands.literal(name).then(Commands.argument("n", IntegerArgumentType.integer(1))
                    .executes(context -> sit(context.getSource(), IntegerArgumentType.getInteger(context, "n")))));
        }
        for (String name : List.of("liberar", "free")) {
            command.then(Commands.literal(name).then(Commands.argument("n", IntegerArgumentType.integer(1))
                    .executes(context -> free(context.getSource(), IntegerArgumentType.getInteger(context, "n")))));
        }
        event.getDispatcher().register(command);
    }

    private static int sit(CommandSourceStack source, int number) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        BoardGame game = BoardGame.get(source.getServer());
        if (game == null || number > game.table().seats().size()) {
            source.sendFailure(Component.translatable("civicraft.command.no_player", number));
            return 0;
        }
        GameEvents.update(game, source.getServer(),
                () -> game.sit(player.getUUID(), player.getGameProfile().getName(), number - 1));
        return number;
    }

    private static int free(CommandSourceStack source, int number) {
        BoardGame game = BoardGame.get(source.getServer());
        if (game == null || !GameEvents.update(game, source.getServer(), () -> game.free(number - 1))) {
            source.sendFailure(Component.translatable("civicraft.command.no_one", number));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("civicraft.command.freed", number), true);
        return number;
    }
}
