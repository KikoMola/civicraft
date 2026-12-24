package io.github.kikomola.civicraft.game;

import io.github.kikomola.civicraft.CiviCraft;
import io.github.kikomola.civicraft.core.Board;
import io.github.kikomola.civicraft.core.GameState;
import io.github.kikomola.civicraft.core.HexGrid;
import io.github.kikomola.civicraft.core.TerrainShape;
import io.github.kikomola.civicraft.network.Payloads;
import io.github.kikomola.civicraft.world.BoardChunkGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.PrimaryLevelData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Conecta la partida con el ciclo de vida del servidor y con los mensajes de los jugadores. */
@EventBusSubscriber(modid = CiviCraft.MOD_ID)
public final class GameEvents {
    private GameEvents() {
    }

    /** Aparecer sobre la salida del jugador, sin la busqueda de spawn de vanilla. */
    @SubscribeEvent
    static void onCreateSpawn(LevelEvent.CreateSpawnPosition event) {
        if (event.getLevel() instanceof ServerLevel level
                && level.getChunkSource().getGenerator() instanceof BoardChunkGenerator generator) {
            Board board = generator.board();
            int home = GameState.start(board.setup(), board.map()).units().getFirst().tile();
            int col = board.grid().col(home);
            int row = board.grid().row(home);
            event.getSettings().setSpawn(BlockPos.containing(HexGrid.centerX(col, row),
                    TerrainShape.LAND_Y + 1, HexGrid.centerZ(row)), 0);
            event.setCanceled(true);
        }
    }

    /** Evita que vanilla avise de "ajustes experimentales" cada vez que se carga la partida. */
    @SubscribeEvent
    static void onServerStarted(ServerStartedEvent event) {
        if (BoardGame.get(event.getServer()) != null
                && event.getServer().getWorldData() instanceof PrimaryLevelData data) {
            data.withConfirmedWarning(true);
        }
    }

    @SubscribeEvent
    static void onJoin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            BoardGame game = BoardGame.get(player.server);
            if (game != null) {
                player.setGameMode(GameType.SPECTATOR);
                game.join(player.getUUID());
                sync(game, player);
            }
        }
    }

    public static void handleMove(Payloads.MoveUnit message, IPayloadContext context) {
        Player player = context.player();
        BoardGame game = BoardGame.get(player.getServer());
        if (game != null && game.move(game.playerOf(player.getUUID()), message.unit(), message.tile())) {
            syncAll(game, player.getServer());
        }
    }

    public static void handleEndTurn(Payloads.EndTurn message, IPayloadContext context) {
        Player player = context.player();
        BoardGame game = BoardGame.get(player.getServer());
        if (game != null && game.endTurn(game.playerOf(player.getUUID()))) {
            syncAll(game, player.getServer());
        }
    }

    private static void syncAll(BoardGame game, MinecraftServer server) {
        server.getPlayerList().getPlayers().forEach(player -> sync(game, player));
    }

    private static void sync(BoardGame game, ServerPlayer player) {
        PacketDistributor.sendToPlayer(player,
                new Payloads.Sync(game.board().setup(), game.state(), game.playerOf(player.getUUID())));
    }
}
