package io.github.kikomola.civicraft.game;

import java.util.List;
import java.util.Locale;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.github.kikomola.civicraft.core.City;
import io.github.kikomola.civicraft.core.Faction;
import io.github.kikomola.civicraft.core.GameSetup;
import io.github.kikomola.civicraft.core.GameState;
import io.github.kikomola.civicraft.core.MapShape;
import io.github.kikomola.civicraft.core.MapSize;
import io.github.kikomola.civicraft.core.Order;
import io.github.kikomola.civicraft.core.Unit;
import io.github.kikomola.civicraft.core.UnitType;

/** Serializacion de las clases del nucleo, para guardar la partida y enviarla por red. */
public final class GameCodecs {
    private GameCodecs() {
    }

    public static <E extends Enum<E>> Codec<E> enumCodec(Class<E> type) {
        return Codec.STRING.comapFlatMap(name -> {
            try {
                return DataResult.success(Enum.valueOf(type, name.toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException e) {
                return DataResult.error(() -> "Valor desconocido de " + type.getSimpleName() + ": " + name);
            }
        }, value -> value.name().toLowerCase(Locale.ROOT));
    }

    public static final Codec<GameSetup> SETUP = RecordCodecBuilder.create(i -> i.group(
            enumCodec(MapSize.class).fieldOf("size").forGetter(GameSetup::size),
            enumCodec(MapShape.class).fieldOf("shape").forGetter(GameSetup::shape),
            Codec.LONG.fieldOf("seed").forGetter(GameSetup::seed),
            enumCodec(Faction.class).listOf(1, 8).fieldOf("players").forGetter(GameSetup::players)
    ).apply(i, GameSetup::new));

    public static final Codec<Unit> UNIT = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("id").forGetter(Unit::id),
            enumCodec(UnitType.class).fieldOf("type").forGetter(Unit::type),
            Codec.INT.fieldOf("owner").forGetter(Unit::owner),
            Codec.INT.fieldOf("tile").forGetter(Unit::tile),
            Codec.INT.fieldOf("moves_left").forGetter(Unit::movesLeft),
            enumCodec(Order.class).optionalFieldOf("order", Order.NONE).forGetter(Unit::order)
    ).apply(i, Unit::new));

    public static final Codec<City> CITY = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("owner").forGetter(City::owner),
            Codec.INT.fieldOf("name").forGetter(City::name),
            Codec.INT.fieldOf("tile").forGetter(City::tile),
            Codec.INT.fieldOf("population").forGetter(City::population),
            Codec.INT.fieldOf("food").forGetter(City::food),
            Codec.INT.listOf().fieldOf("territory").forGetter(City::territory)
    ).apply(i, City::new));

    public static final Codec<GameState> STATE = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("turn").forGetter(GameState::turn),
            UNIT.listOf().fieldOf("units").forGetter(GameState::units),
            // Opcional: las partidas guardadas antes de que hubiera ciudades no lo tienen.
            CITY.listOf().optionalFieldOf("cities", List.of()).forGetter(GameState::cities)
    ).apply(i, GameState::new));
}
