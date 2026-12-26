package io.github.kikomola.civicraft.game;

import java.util.List;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;

import io.github.kikomola.civicraft.CiviCraft;
import io.github.kikomola.civicraft.core.Board;
import io.github.kikomola.civicraft.core.Deed;
import io.github.kikomola.civicraft.core.GameState;
import io.github.kikomola.civicraft.core.HexGrid;
import io.github.kikomola.civicraft.core.Match;
import io.github.kikomola.civicraft.core.Table;
import io.github.kikomola.civicraft.core.TerrainShape;
import io.github.kikomola.civicraft.core.Verdict;
import io.github.kikomola.civicraft.network.Payloads;
import io.github.kikomola.civicraft.world.BoardChunkGenerator;
import io.github.kikomola.civicraft.world.BoardWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.PrimaryLevelData;
import net.minecraft.world.phys.Vec3;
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
    /** Una accion de alguien en la partida. @return si ha cambiado algo */
    private interface Action {
        boolean run(BoardGame game, int player);
    }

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

    @SubscribeEvent
    static void onServerStarted(ServerStartedEvent event) {
        MinecraftServer server = event.getServer();
        BoardGame game = BoardGame.get(server);
        if (game == null) {
            if (server.isDedicatedServer()) {
                CiviCraft.LOGGER.warn("Este mundo no es un tablero de Meridiano. Para crear uno, pon level-type={} en "
                        + "server.properties y arranca sin la carpeta del mundo", BoardWorld.PRESET.toString().replace(":", "\\:"));
            }
            return;
        }
        // Evita que vanilla avise de "ajustes experimentales" cada vez que se carga la partida.
        if (server.getWorldData() instanceof PrimaryLevelData data) {
            data.withConfirmedWarning(true);
        }
        if (game.isFresh()) {
            server.getGameRules().assignFrom(BoardWorld.gameRules(), server);
        }
    }

    @SubscribeEvent
    static void onJoin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && BoardGame.get(player.server) instanceof BoardGame game) {
            player.setGameMode(GameType.SPECTATOR);
            Match match = game.match();
            Table table = game.table();
            boolean seated = game.join(player.getUUID(), player.getGameProfile().getName(),
                    player.server.isSingleplayerOwner(player.getGameProfile()));
            publish(game, player.server, match, table, player);
            sync(game, player, game.match(), game.table(), Payloads.Events.NONE);
            if (player.server.isPublished()) {
                announce(game, player, seated);
            }
        }
    }

    @SubscribeEvent
    static void onLeave(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && BoardGame.get(player.server) instanceof BoardGame game) {
            Match match = game.match();
            Table table = game.table();
            game.leave(player.getUUID());
            publish(game, player.server, match, table, player);
        }
    }

    /** Cuenta en el chat a quien lleva quien acaba de sentarse. */
    static void announce(BoardGame game, ServerPlayer player, boolean seated) {
        if (seated) {
            var faction = game.board().setup().faction(game.playerOf(player.getUUID()));
            player.server.getPlayerList().broadcastSystemMessage(Component.translatable("civicraft.chat.seated", player.getDisplayName(),
                    Component.translatable("civicraft.faction." + faction.id())), false);
        } else {
            player.sendSystemMessage(Component.translatable("civicraft.chat.full"));
        }
    }

    // --- Mensajes ---

    public static void handleMove(Payloads.MoveUnit message, IPayloadContext context) {
        act(context, (game, player) -> game.move(player, message.unit(), message.tile()));
    }

    public static void handleAttack(Payloads.Attack message, IPayloadContext context) {
        act(context, (game, player) -> game.attack(player, message.unit(), message.target()));
    }

    public static void handleFire(Payloads.Fire message, IPayloadContext context) {
        act(context, (game, player) -> game.fire(player, message.city(), message.target()));
    }

    public static void handleOrder(Payloads.OrderUnit message, IPayloadContext context) {
        act(context, (game, player) -> game.order(player, message.unit(), message.order()));
    }

    public static void handleTrade(Payloads.Trade message, IPayloadContext context) {
        act(context, (game, player) -> game.trade(player, message.unit(), message.city()));
    }

    public static void handleFoundCity(Payloads.FoundCity message, IPayloadContext context) {
        act(context, (game, player) -> game.foundCity(player, message.unit()));
    }

    public static void handleWork(Payloads.Work message, IPayloadContext context) {
        act(context, (game, player) -> game.work(player, message.unit()));
    }

    public static void handleMerge(Payloads.Merge message, IPayloadContext context) {
        act(context, (game, player) -> game.merge(player, message.unit(), message.partner()));
    }

    public static void handleEnqueue(Payloads.Enqueue message, IPayloadContext context) {
        act(context, (game, player) -> game.enqueue(player, message.city(), message.project(), message.site()));
    }

    public static void handleBuy(Payloads.Buy message, IPayloadContext context) {
        act(context, (game, player) -> game.buy(player, message.city()));
    }

    public static void handleBuyLand(Payloads.BuyLand message, IPayloadContext context) {
        act(context, (game, player) -> game.buyLand(player, message.city(), message.tile()));
    }

    public static void handleEditQueue(Payloads.EditQueue message, IPayloadContext context) {
        act(context, (game, player) -> game.editQueue(player, message.city(), message.index(), message.promote()));
    }

    public static void handleStudy(Payloads.Study message, IPayloadContext context) {
        act(context, (game, player) -> game.study(player, message.technology(), message.append()));
    }

    public static void handlePonder(Payloads.Ponder message, IPayloadContext context) {
        act(context, (game, player) -> game.ponder(player, message.idea(), message.append()));
    }

    public static void handleAdopt(Payloads.Adopt message, IPayloadContext context) {
        act(context, (game, player) -> game.adopt(player, message.government()));
    }

    public static void handleDecree(Payloads.Decree message, IPayloadContext context) {
        act(context, (game, player) -> game.decree(player, message.policy(), message.enact()));
    }

    public static void handleTalk(Payloads.Talk message, IPayloadContext context) {
        act(context, (game, player) -> game.talk(player, message.rival(), message.word()));
    }

    public static void handleAgree(Payloads.Agree message, IPayloadContext context) {
        act(context, (game, player) -> game.agree(player, message.affair(), message.city(), message.target()));
    }

    public static void handleBargain(Payloads.Bargain message, IPayloadContext context) {
        ServerPlayer asker = (ServerPlayer) context.player();
        act(context, (game, player) -> {
            Match before = game.match();
            Verdict verdict = game.bargain(player, message.deal(), message.request());
            PacketDistributor.sendToPlayer(asker, new Payloads.Answer(verdict));
            return game.match() != before;
        });
    }

    public static void handleEndTurn(Payloads.EndTurn message, IPayloadContext context) {
        act(context, (game, player) -> game.endTurn(player, message.turn(), message.ready()));
    }

    public static void handleTakeSeat(Payloads.TakeSeat message, IPayloadContext context) {
        ServerPlayer player = (ServerPlayer) context.player();
        act(context, (game, seat) -> {
            boolean taken = game.take(player.getUUID(), player.getGameProfile().getName(), message.player());
            if (taken && player.server.isPublished()) {
                announce(game, player, true);
            }
            return taken;
        });
    }

    /**
     * La camara salta de una punta a otra del tablero, y a quien no juega en su propio ordenador el servidor lo
     * devolveria a su sitio por ir demasiado deprisa. Con esto lo da por bueno: un espectador puede ir a donde quiera.
     */
    public static void handleLook(Payloads.Look message, IPayloadContext context) {
        ServerPlayer player = (ServerPlayer) context.player();
        Vec3 to = new Vec3(message.x(), message.y(), message.z());
        if (BoardGame.get(player.server) != null && player.isSpectator() && Double.isFinite(to.lengthSqr())) {
            player.absMoveTo(to.x, to.y, to.z, player.getYRot(), player.getXRot());
            player.serverLevel().getChunkSource().move(player);
            player.connection.resetPosition();
        }
    }

    private static void act(IPayloadContext context, Action action) {
        ServerPlayer player = (ServerPlayer) context.player();
        BoardGame game = BoardGame.get(player.server);
        if (game != null) {
            update(game, player.server, () -> action.run(game, game.playerOf(player.getUUID())));
        }
    }

    /** Aplica una accion y, si era legal, se la cuenta a quien le afecte. */
    static boolean update(BoardGame game, MinecraftServer server, BooleanSupplier action) {
        Match match = game.match();
        Table table = game.table();
        boolean done = action.getAsBoolean();
        if (done) {
            publish(game, server, match, table, null);
        }
        return done;
    }

    /** Cuenta a cada uno lo que ha visto, paso a paso, salvo a quien no note ningun cambio. */
    private static void publish(BoardGame game, MinecraftServer server, Match match, Table table, ServerPlayer except) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player == except) {
                continue;
            }
            int seat = game.playerOf(player.getUUID());
            Match known = match;
            List<Deed.Telling> tellings = new ArrayList<>(Deed.told(game.deeds(), seat));
            if (tellings.isEmpty()) {
                tellings.add(new Deed.Telling(game.match(), null, List.of())); // solo ha cambiado la mesa
            }
            for (Deed.Telling telling : tellings) {
                boolean last = telling == tellings.getLast();
                var events = new Payloads.Events(Optional.ofNullable(telling.assault()), telling.trails());
                if (last && !table.equals(game.table()) || !events.equals(Payloads.Events.NONE)
                        || !known.view(seat).equals(telling.after().view(seat)) || !known.judged(seat).equals(telling.after().judged(seat))) {
                    sync(game, player, telling.after(), last ? game.table() : game.closingTable(), events);
                    known = telling.after();
                }
            }
        }
    }

    private static void sync(BoardGame game, ServerPlayer player, Match match, Table table, Payloads.Events events) {
        int seat = game.playerOf(player.getUUID());
        PacketDistributor.sendToPlayer(player,
                new Payloads.Sync(game.board().setup(), match.view(seat), match.judged(seat), table.anonymous(), seat, events));
    }
}
