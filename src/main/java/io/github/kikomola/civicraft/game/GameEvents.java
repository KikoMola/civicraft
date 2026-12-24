package io.github.kikomola.civicraft.game;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;

import io.github.kikomola.civicraft.CiviCraft;
import io.github.kikomola.civicraft.core.Board;
import io.github.kikomola.civicraft.core.City;
import io.github.kikomola.civicraft.core.GameState;
import io.github.kikomola.civicraft.core.HexGrid;
import io.github.kikomola.civicraft.core.Strike;
import io.github.kikomola.civicraft.core.TerrainShape;
import io.github.kikomola.civicraft.core.Unit;
import io.github.kikomola.civicraft.network.Payloads;
import io.github.kikomola.civicraft.world.BoardChunkGenerator;
import io.github.kikomola.civicraft.world.CityWorks;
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
                sync(game, player, Payloads.Events.NONE);
            }
        }
    }

    public static void handleMove(Payloads.MoveUnit message, IPayloadContext context) {
        Player player = context.player();
        BoardGame game = BoardGame.get(player.getServer());
        if (game != null) {
            update(game, player.getServer(), () -> game.move(game.playerOf(player.getUUID()), message.unit(), message.tile()));
        }
    }

    public static void handleAttack(Payloads.Attack message, IPayloadContext context) {
        Player player = context.player();
        BoardGame game = BoardGame.get(player.getServer());
        if (game != null) {
            GameState before = game.view();
            AtomicReference<Strike> strike = new AtomicReference<>();
            if (game.attack(game.playerOf(player.getUUID()), message.unit(), message.target(), strike::set)) {
                syncAll(game, player.getServer(), new Payloads.Events(Optional.ofNullable(strike.get()), List.of()));
                // Los bloques no deben delatar el resultado antes de que se vea el golpe.
                rebuildCities(game, player.getServer(), before, strike.get() == null ? 0 : delay(game, before, strike.get()));
            }
        }
    }

    private static long delay(BoardGame game, GameState before, Strike strike) {
        Unit attacker = before.unit(strike.attacker());
        int steps = game.board().grid().distance(attacker.tile(), strike.from());
        return steps * Strike.MILLIS_PER_TILE + Strike.windup(attacker.type());
    }

    public static void handleOrder(Payloads.OrderUnit message, IPayloadContext context) {
        Player player = context.player();
        BoardGame game = BoardGame.get(player.getServer());
        if (game != null) {
            update(game, player.getServer(), () -> game.order(game.playerOf(player.getUUID()), message.unit(), message.order()));
        }
    }

    public static void handleFoundCity(Payloads.FoundCity message, IPayloadContext context) {
        Player player = context.player();
        BoardGame game = BoardGame.get(player.getServer());
        if (game != null) {
            update(game, player.getServer(), () -> game.foundCity(game.playerOf(player.getUUID()), message.unit()));
        }
    }

    public static void handleWork(Payloads.Work message, IPayloadContext context) {
        Player player = context.player();
        BoardGame game = BoardGame.get(player.getServer());
        if (game != null) {
            update(game, player.getServer(), () -> game.work(game.playerOf(player.getUUID()), message.unit()));
        }
    }

    public static void handleEnqueue(Payloads.Enqueue message, IPayloadContext context) {
        Player player = context.player();
        BoardGame game = BoardGame.get(player.getServer());
        if (game != null) {
            update(game, player.getServer(), () -> game.enqueue(game.playerOf(player.getUUID()),
                    message.city(), message.project(), message.site()));
        }
    }

    public static void handleEditQueue(Payloads.EditQueue message, IPayloadContext context) {
        Player player = context.player();
        BoardGame game = BoardGame.get(player.getServer());
        if (game != null) {
            update(game, player.getServer(), () -> game.editQueue(game.playerOf(player.getUUID()),
                    message.city(), message.index(), message.promote()));
        }
    }

    public static void handleStudy(Payloads.Study message, IPayloadContext context) {
        Player player = context.player();
        BoardGame game = BoardGame.get(player.getServer());
        if (game != null) {
            update(game, player.getServer(), () -> game.study(game.playerOf(player.getUUID()), message.technology(), message.append()));
        }
    }

    public static void handleEndTurn(Payloads.EndTurn message, IPayloadContext context) {
        Player player = context.player();
        BoardGame game = BoardGame.get(player.getServer());
        if (game != null) {
            update(game, player.getServer(), () -> game.endTurn(game.playerOf(player.getUUID()), message.turn()));
        }
    }

    /** Aplica una accion y, si era legal, avisa a los jugadores y pone al dia los bloques. */
    static void update(BoardGame game, MinecraftServer server, BooleanSupplier action) {
        GameState before = game.view();
        if (!action.getAsBoolean()) {
            return;
        }
        syncAll(game, server);
        rebuildCities(game, server, before, 0);
    }

    /** El mundo muestra las ciudades como las recuerda la persona, asi que se compara lo que sabia y lo que sabe. */
    private static void rebuildCities(BoardGame game, MinecraftServer server, GameState before, long delay) {
        GameState now = game.view();
        for (City old : before.cities()) {
            if (now.cityAt(old.tile()) == null) {
                CityWorks.refreshLater(server.overworld(), game.board(), List.of(old), delay); // se ha cambiado de jugador
            }
        }
        for (City city : now.cities()) {
            City old = before.cityAt(city.tile());
            if (old == null || !old.looksLike(city)) {
                CityWorks.refreshLater(server.overworld(), game.board(), old == null ? List.of(city) : List.of(old, city), delay);
            }
        }
    }

    private static void syncAll(BoardGame game, MinecraftServer server) {
        syncAll(game, server, new Payloads.Events(Optional.empty(), game.trails()));
    }

    /** @param events lo que ha llevado a este estado, para que los clientes lo representen */
    private static void syncAll(BoardGame game, MinecraftServer server, Payloads.Events events) {
        server.getPlayerList().getPlayers().forEach(player -> sync(game, player, events));
    }

    private static void sync(BoardGame game, ServerPlayer player, Payloads.Events events) {
        GameState view = game.view();
        int alive = 0;
        for (int i = 0; i < game.board().setup().players().size(); i++) {
            alive |= game.state().isAlive(i) ? 1 << i : 0;
        }
        PacketDistributor.sendToPlayer(player, new Payloads.Sync(game.board().setup(), view, view.fog(), alive,
                game.playerOf(player.getUUID()), events));
    }
}
