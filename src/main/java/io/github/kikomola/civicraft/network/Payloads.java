package io.github.kikomola.civicraft.network;

import io.github.kikomola.civicraft.CiviCraft;
import io.github.kikomola.civicraft.core.GameSetup;
import io.github.kikomola.civicraft.core.GameState;
import io.github.kikomola.civicraft.game.GameCodecs;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public final class Payloads {
    private Payloads() {
    }

    /** Servidor a cliente: estado completo. El mapa no viaja, el cliente lo regenera desde la semilla. */
    public record Sync(GameSetup setup, GameState state, int viewer) implements CustomPacketPayload {
        public static final Type<Sync> TYPE = new Type<>(CiviCraft.id("sync"));
        public static final StreamCodec<ByteBuf, Sync> CODEC = StreamCodec.composite(
                ByteBufCodecs.fromCodec(GameCodecs.SETUP), Sync::setup,
                ByteBufCodecs.fromCodec(GameCodecs.STATE), Sync::state,
                ByteBufCodecs.VAR_INT, Sync::viewer,
                Sync::new);

        @Override
        public Type<Sync> type() {
            return TYPE;
        }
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

    /** Cliente a servidor: pasar turno. */
    public record EndTurn() implements CustomPacketPayload {
        public static final Type<EndTurn> TYPE = new Type<>(CiviCraft.id("end_turn"));
        public static final StreamCodec<ByteBuf, EndTurn> CODEC = StreamCodec.unit(new EndTurn());

        @Override
        public Type<EndTurn> type() {
            return TYPE;
        }
    }
}
