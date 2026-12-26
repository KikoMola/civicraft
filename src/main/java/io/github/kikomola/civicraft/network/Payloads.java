package io.github.kikomola.civicraft.network;

import java.util.List;
import java.util.Optional;

import io.github.kikomola.civicraft.CiviCraft;
import io.github.kikomola.civicraft.core.Affair;
import io.github.kikomola.civicraft.core.Assault;
import io.github.kikomola.civicraft.core.Deal;
import io.github.kikomola.civicraft.core.Fog;
import io.github.kikomola.civicraft.core.GameSetup;
import io.github.kikomola.civicraft.core.GameState;
import io.github.kikomola.civicraft.core.Order;
import io.github.kikomola.civicraft.core.Project;
import io.github.kikomola.civicraft.core.Race;
import io.github.kikomola.civicraft.core.Table;
import io.github.kikomola.civicraft.core.Technology;
import io.github.kikomola.civicraft.core.Government;
import io.github.kikomola.civicraft.core.Idea;
import io.github.kikomola.civicraft.core.Parley;
import io.github.kikomola.civicraft.core.Policy;
import io.github.kikomola.civicraft.core.Trail;
import io.github.kikomola.civicraft.core.Verdict;
import io.github.kikomola.civicraft.game.GameCodecs;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public final class Payloads {
    private Payloads() {
    }

    /**
     * Servidor a cliente: lo que el jugador sabe de la partida. El mapa no viaja, el cliente lo regenera desde
     * la semilla.
     *
     * @param state  estado sin lo que el jugador no ve
     * @param race   como va cada jugador: no se puede deducir de lo que se ve
     * @param table  quien juega y quien ha terminado el turno
     * @param viewer jugador que maneja quien lo recibe, o {@link Table#OBSERVER}
     * @param events como se ha llegado a este estado
     */
    public record Sync(GameSetup setup, GameState state, Race race, Table table, int viewer, Events events)
            implements CustomPacketPayload {
        public static final Type<Sync> TYPE = new Type<>(CiviCraft.id("sync"));
        /** El estado no incluye la niebla, que no se guarda con el: aqui si va. */
        private static final StreamCodec<ByteBuf, GameState> STATE = StreamCodec.composite(
                ByteBufCodecs.fromCodec(GameCodecs.STATE), state -> state,
                ByteBufCodecs.fromCodec(GameCodecs.FOG), GameState::fog,
                GameState::under);
        public static final StreamCodec<ByteBuf, Sync> CODEC = StreamCodec.composite(
                ByteBufCodecs.fromCodec(GameCodecs.SETUP), Sync::setup,
                STATE, Sync::state,
                ByteBufCodecs.fromCodec(GameCodecs.RACE), Sync::race,
                ByteBufCodecs.fromCodec(GameCodecs.TABLE), Sync::table,
                ByteBufCodecs.VAR_INT, Sync::viewer,
                Events.CODEC, Sync::events,
                Sync::new);

        @Override
        public Type<Sync> type() {
            return TYPE;
        }
    }

    /**
     * Lo que el cliente debe representar.
     *
     * @param assault ataque, si lo ha habido
     * @param trails  recorridos de las unidades del jugador que se han movido solas y de las ajenas que ve moverse
     */
    public record Events(Optional<Assault> assault, List<Trail> trails) {
        public static final Events NONE = new Events(Optional.empty(), List.of());
        static final StreamCodec<ByteBuf, Events> CODEC = StreamCodec.composite(
                ByteBufCodecs.optional(ByteBufCodecs.fromCodec(GameCodecs.ASSAULT)), Events::assault,
                ByteBufCodecs.fromCodec(GameCodecs.TRAIL.listOf()), Events::trails,
                Events::new);
    }

    /** Cliente a servidor: mover una unidad. */
    public record MoveUnit(int unit, int tile) implements CustomPacketPayload {
        public static final Type<MoveUnit> TYPE = new Type<>(CiviCraft.id("move_unit"));
        public static final StreamCodec<ByteBuf, MoveUnit> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, MoveUnit::unit, ByteBufCodecs.VAR_INT, MoveUnit::tile, MoveUnit::new);

        @Override
        public Type<MoveUnit> type() {
            return TYPE;
        }
    }

    /** Cliente a servidor: atacar lo que haya en una casilla. */
    public record Attack(int unit, int target) implements CustomPacketPayload {
        public static final Type<Attack> TYPE = new Type<>(CiviCraft.id("attack"));
        public static final StreamCodec<ByteBuf, Attack> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Attack::unit, ByteBufCodecs.VAR_INT, Attack::target, Attack::new);

        @Override
        public Type<Attack> type() {
            return TYPE;
        }
    }

    /** Cliente a servidor: que una ciudad o su cuartel dispare a la unidad que hay en una casilla. */
    public record Fire(int city, int target) implements CustomPacketPayload {
        public static final Type<Fire> TYPE = new Type<>(CiviCraft.id("fire"));
        public static final StreamCodec<ByteBuf, Fire> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Fire::city, ByteBufCodecs.VAR_INT, Fire::target, Fire::new);

        @Override
        public Type<Fire> type() {
            return TYPE;
        }
    }

    /** Cliente a servidor: fundar una ciudad con un colono. */
    public record FoundCity(int unit) implements CustomPacketPayload {
        public static final Type<FoundCity> TYPE = new Type<>(CiviCraft.id("found_city"));
        public static final StreamCodec<ByteBuf, FoundCity> CODEC =
                StreamCodec.composite(ByteBufCodecs.VAR_INT, FoundCity::unit, FoundCity::new);

        @Override
        public Type<FoundCity> type() {
            return TYPE;
        }
    }

    /** Cliente a servidor: que una unidad construya, repare o saquee donde esta. */
    public record Work(int unit) implements CustomPacketPayload {
        public static final Type<Work> TYPE = new Type<>(CiviCraft.id("work"));
        public static final StreamCodec<ByteBuf, Work> CODEC =
                StreamCodec.composite(ByteBufCodecs.VAR_INT, Work::unit, Work::new);

        @Override
        public Type<Work> type() {
            return TYPE;
        }
    }

    /** Cliente a servidor: unir para siempre una unidad a otra que tiene al lado. */
    public record Merge(int unit, int partner) implements CustomPacketPayload {
        public static final Type<Merge> TYPE = new Type<>(CiviCraft.id("merge"));
        public static final StreamCodec<ByteBuf, Merge> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Merge::unit, ByteBufCodecs.VAR_INT, Merge::partner, Merge::new);

        @Override
        public Type<Merge> type() {
            return TYPE;
        }
    }

    /** Cliente a servidor: que una unidad descanse, duerma o despierte. */
    public record OrderUnit(int unit, Order order) implements CustomPacketPayload {
        public static final Type<OrderUnit> TYPE = new Type<>(CiviCraft.id("order_unit"));
        public static final StreamCodec<ByteBuf, OrderUnit> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, OrderUnit::unit,
                ByteBufCodecs.fromCodec(GameCodecs.enumCodec(Order.class)), OrderUnit::order,
                OrderUnit::new);

        @Override
        public Type<OrderUnit> type() {
            return TYPE;
        }
    }

    /** Cliente a servidor: mandar a un comerciante a otra ciudad, desde la que este. */
    public record Trade(int unit, int city) implements CustomPacketPayload {
        public static final Type<Trade> TYPE = new Type<>(CiviCraft.id("trade"));
        public static final StreamCodec<ByteBuf, Trade> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Trade::unit,
                ByteBufCodecs.VAR_INT, Trade::city,
                Trade::new);

        @Override
        public Type<Trade> type() {
            return TYPE;
        }
    }

    /** Cliente a servidor: encargar un proyecto a una ciudad. */
    public record Enqueue(int city, Project project, int site) implements CustomPacketPayload {
        public static final Type<Enqueue> TYPE = new Type<>(CiviCraft.id("enqueue"));
        public static final StreamCodec<ByteBuf, Enqueue> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Enqueue::city,
                ByteBufCodecs.fromCodec(GameCodecs.enumCodec(Project.class)), Enqueue::project,
                ByteBufCodecs.VAR_INT, Enqueue::site,
                Enqueue::new);

        @Override
        public Type<Enqueue> type() {
            return TYPE;
        }
    }

    /** Cliente a servidor: pagar con esmeraldas lo que esta haciendo una ciudad. */
    public record Buy(int city) implements CustomPacketPayload {
        public static final Type<Buy> TYPE = new Type<>(CiviCraft.id("buy"));
        public static final StreamCodec<ByteBuf, Buy> CODEC = ByteBufCodecs.VAR_INT.map(Buy::new, Buy::city);

        @Override
        public Type<Buy> type() {
            return TYPE;
        }
    }

    /** Cliente a servidor: comprar una casilla para una ciudad. */
    public record BuyLand(int city, int tile) implements CustomPacketPayload {
        public static final Type<BuyLand> TYPE = new Type<>(CiviCraft.id("buy_land"));
        public static final StreamCodec<ByteBuf, BuyLand> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, BuyLand::city,
                ByteBufCodecs.VAR_INT, BuyLand::tile,
                BuyLand::new);

        @Override
        public Type<BuyLand> type() {
            return TYPE;
        }
    }

    /** Cliente a servidor: adelantar o retirar un trabajo de la cola. */
    public record EditQueue(int city, int index, boolean promote) implements CustomPacketPayload {
        public static final Type<EditQueue> TYPE = new Type<>(CiviCraft.id("edit_queue"));
        public static final StreamCodec<ByteBuf, EditQueue> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, EditQueue::city,
                ByteBufCodecs.VAR_INT, EditQueue::index,
                ByteBufCodecs.BOOL, EditQueue::promote,
                EditQueue::new);

        @Override
        public Type<EditQueue> type() {
            return TYPE;
        }
    }

    /** Cliente a servidor: planear la investigacion de una tecnologia. */
    public record Study(Technology technology, boolean append) implements CustomPacketPayload {
        public static final Type<Study> TYPE = new Type<>(CiviCraft.id("study"));
        public static final StreamCodec<ByteBuf, Study> CODEC = StreamCodec.composite(
                ByteBufCodecs.fromCodec(GameCodecs.enumCodec(Technology.class)), Study::technology,
                ByteBufCodecs.BOOL, Study::append,
                Study::new);

        @Override
        public Type<Study> type() {
            return TYPE;
        }
    }

    /** Cliente a servidor: planear el descubrimiento de una idea. */
    public record Ponder(Idea idea, boolean append) implements CustomPacketPayload {
        public static final Type<Ponder> TYPE = new Type<>(CiviCraft.id("ponder"));
        public static final StreamCodec<ByteBuf, Ponder> CODEC = StreamCodec.composite(
                ByteBufCodecs.fromCodec(GameCodecs.enumCodec(Idea.class)), Ponder::idea,
                ByteBufCodecs.BOOL, Ponder::append,
                Ponder::new);

        @Override
        public Type<Ponder> type() {
            return TYPE;
        }
    }

    /** Cliente a servidor: cambiar de gobierno. */
    public record Adopt(Government government) implements CustomPacketPayload {
        public static final Type<Adopt> TYPE = new Type<>(CiviCraft.id("adopt"));
        public static final StreamCodec<ByteBuf, Adopt> CODEC = StreamCodec.composite(
                ByteBufCodecs.fromCodec(GameCodecs.enumCodec(Government.class)), Adopt::government,
                Adopt::new);

        @Override
        public Type<Adopt> type() {
            return TYPE;
        }
    }

    /** Cliente a servidor: poner o quitar una carta. */
    public record Decree(Policy policy, boolean enact) implements CustomPacketPayload {
        public static final Type<Decree> TYPE = new Type<>(CiviCraft.id("decree"));
        public static final StreamCodec<ByteBuf, Decree> CODEC = StreamCodec.composite(
                ByteBufCodecs.fromCodec(GameCodecs.enumCodec(Policy.class)), Decree::policy,
                ByteBufCodecs.BOOL, Decree::enact,
                Decree::new);

        @Override
        public Type<Decree> type() {
            return TYPE;
        }
    }

    /** Cliente a servidor: decirle algo a otro pueblo. */
    /** Un trato con otro pueblo, y lo que se quiere que haga con el. */
    public record Bargain(Deal deal, Verdict.Request request) implements CustomPacketPayload {
        public static final Type<Bargain> TYPE = new Type<>(CiviCraft.id("bargain"));
        public static final StreamCodec<ByteBuf, Bargain> CODEC = StreamCodec.composite(
                ByteBufCodecs.fromCodec(GameCodecs.DEAL), Bargain::deal,
                ByteBufCodecs.fromCodec(GameCodecs.enumCodec(Verdict.Request.class)), Bargain::request,
                Bargain::new);

        @Override
        public Type<Bargain> type() {
            return TYPE;
        }
    }

    /** Lo que contesta el otro. */
    public record Answer(Verdict verdict) implements CustomPacketPayload {
        public static final Type<Answer> TYPE = new Type<>(CiviCraft.id("answer"));
        public static final StreamCodec<ByteBuf, Answer> CODEC = ByteBufCodecs.fromCodec(GameCodecs.VERDICT).map(Answer::new, Answer::verdict);

        @Override
        public Type<Answer> type() {
            return TYPE;
        }
    }

    public record Talk(int rival, Parley word) implements CustomPacketPayload {
        public static final Type<Talk> TYPE = new Type<>(CiviCraft.id("talk"));
        public static final StreamCodec<ByteBuf, Talk> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Talk::rival,
                ByteBufCodecs.fromCodec(GameCodecs.enumCodec(Parley.class)), Talk::word,
                Talk::new);

        @Override
        public Type<Talk> type() {
            return TYPE;
        }
    }

    /** Cliente a servidor: acordar algo con una ciudad-estado. @param target la ciudad a la que se la manda, o -1 */
    public record Agree(Affair affair, int city, int target) implements CustomPacketPayload {
        public static final Type<Agree> TYPE = new Type<>(CiviCraft.id("agree"));
        public static final StreamCodec<ByteBuf, Agree> CODEC = StreamCodec.composite(
                ByteBufCodecs.fromCodec(GameCodecs.enumCodec(Affair.class)), Agree::affair,
                ByteBufCodecs.VAR_INT, Agree::city,
                ByteBufCodecs.VAR_INT, Agree::target,
                Agree::new);

        @Override
        public Type<Agree> type() {
            return TYPE;
        }
    }

    /** Cliente a servidor: dar por terminado un turno, o volver a el mientras se espera a los demas. */
    public record EndTurn(int turn, boolean ready) implements CustomPacketPayload {
        public static final Type<EndTurn> TYPE = new Type<>(CiviCraft.id("end_turn"));
        public static final StreamCodec<ByteBuf, EndTurn> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, EndTurn::turn, ByteBufCodecs.BOOL, EndTurn::ready, EndTurn::new);

        @Override
        public Type<EndTurn> type() {
            return TYPE;
        }
    }

    /** Cliente a servidor: cambiarse a un sitio libre. */
    public record TakeSeat(int player) implements CustomPacketPayload {
        public static final Type<TakeSeat> TYPE = new Type<>(CiviCraft.id("take_seat"));
        public static final StreamCodec<ByteBuf, TakeSeat> CODEC =
                StreamCodec.composite(ByteBufCodecs.VAR_INT, TakeSeat::player, TakeSeat::new);

        @Override
        public Type<TakeSeat> type() {
            return TYPE;
        }
    }

    /** Cliente a servidor: la camara ha saltado a otra parte del tablero. */
    public record Look(double x, double y, double z) implements CustomPacketPayload {
        public static final Type<Look> TYPE = new Type<>(CiviCraft.id("look"));
        public static final StreamCodec<ByteBuf, Look> CODEC =
                StreamCodec.composite(ByteBufCodecs.DOUBLE, Look::x,
                        ByteBufCodecs.DOUBLE, Look::y, ByteBufCodecs.DOUBLE, Look::z, Look::new);

        @Override
        public Type<Look> type() {
            return TYPE;
        }
    }
}
