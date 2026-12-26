package io.github.kikomola.civicraft.game;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

import io.github.kikomola.civicraft.core.CityState;
import io.github.kikomola.civicraft.core.Faction;
import io.github.kikomola.civicraft.core.GameSetup;
import io.github.kikomola.civicraft.core.MapShape;
import io.github.kikomola.civicraft.core.MapSize;
import io.github.kikomola.civicraft.core.World;
import io.github.kikomola.civicraft.core.Skill;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Como es la partida que crea un servidor dedicado, en {@code config/civicraft-new-game.toml}: ahi no hay pantallas en
 * las que elegirlo. Solo cuenta al crear el mundo, que despues lleva guardado lo suyo.
 */
public final class ServerSettings {
    private static final String RANDOM = "random";
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder().comment(
            "La partida que se crea cuando el servidor arranca sin mundo y con level-type=civicraft\\:board en server.properties",
            "The game created when the server starts without a world and with level-type=civicraft\\:board in server.properties")
            .push("game");
    private static final ModConfigSpec.EnumValue<World> WORLD = BUILDER.defineEnum("world", World.OVERWORLD);
    private static final ModConfigSpec.EnumValue<MapShape> SHAPE = BUILDER.defineEnum("shape", MapShape.CONTINENTS);
    private static final ModConfigSpec.EnumValue<MapSize> SIZE = BUILDER.defineEnum("size", MapSize.SMALL);
    private static final ModConfigSpec.IntValue PLAYERS = BUILDER
            .comment("TINY: 2-3, SMALL: 2-5, STANDARD: 2-7, LARGE, HUGE: 2-8")
            .defineInRange("players", 2, MapSize.MIN_PLAYERS, MapSize.HUGE.maxPlayers);
    private static final ModConfigSpec.ConfigValue<List<? extends String>> FACTIONS = BUILDER
            .comment("En el orden de los jugadores. A quien falte le toca una al azar",
                    "In player order. Missing ones are random", "sirocco, blizzard, " + RANDOM)
            .defineList("factions", List.of("sirocco", "blizzard"), () -> RANDOM, value -> value instanceof String);
    private static final ModConfigSpec.EnumValue<Skill> RIVALS = BUILDER
            .comment("Como juega la maquina a quienes no lleve nadie", "How the computer plays whoever nobody plays")
            .defineEnum("rivals", Skill.NORMAL);
    private static final ModConfigSpec.BooleanValue BARBARIANS = BUILDER
            .comment("Campamentos de monstruos en tierra de nadie", "Monster camps in the wilderness")
            .define("barbarians", false);
    private static final ModConfigSpec.BooleanValue TOTAL_WAR = BUILDER
            .comment("Todos contra todos hasta el final, sin diplomacia", "Everyone against everyone to the end, with no diplomacy")
            .define("totalWar", false);
    private static final ModConfigSpec.EnumValue<CityState.Share> CITY_STATES = BUILDER
            .comment("Ciudades-estado neutrales: ninguna, una por jugador o dos por jugador si caben. Con totalWar no hay",
                    "Neutral city-states: none, one per player, or two per player if they fit. None with totalWar")
            .defineEnum("cityStates", CityState.Share.ONE);
    private static final ModConfigSpec.LongValue SEED = BUILDER
            .comment("0: al azar / random")
            .defineInRange("seed", 0L, Long.MIN_VALUE, Long.MAX_VALUE);
    public static final ModConfigSpec SPEC = BUILDER.pop().build();

    private ServerSettings() {
    }

    /** La partida que pide la configuracion o, donde no la hay, una cualquiera. */
    public static GameSetup newGame() {
        boolean loaded = SPEC.isLoaded();
        MapSize size = loaded ? SIZE.get() : MapSize.TINY;
        int players = Math.min(loaded ? PLAYERS.get() : MapSize.MIN_PLAYERS, size.maxPlayers);
        List<? extends String> names = loaded ? FACTIONS.get() : List.of();
        long seed = loaded ? SEED.get() : 1;
        Random random = new Random();
        List<Faction> factions = new ArrayList<>();
        for (int i = 0; i < players; i++) {
            factions.add(faction(i < names.size() ? names.get(i) : RANDOM, random));
        }
        return new GameSetup(loaded ? WORLD.get() : World.OVERWORLD, size, loaded ? SHAPE.get() : MapShape.CONTINENTS, seed != 0 ? seed : random.nextInt(100_000_000), factions,
                loaded ? RIVALS.get() : Skill.NORMAL, loaded && BARBARIANS.get(), loaded && TOTAL_WAR.get(), loaded ? CITY_STATES.get() : CityState.Share.NONE);
    }

    private static Faction faction(String name, Random random) {
        for (Faction faction : Faction.PLAYABLE) {
            if (faction.name().toLowerCase(Locale.ROOT).equals(name.toLowerCase(Locale.ROOT))) {
                return faction;
            }
        }
        return Faction.PLAYABLE.get(random.nextInt(Faction.PLAYABLE.size()));
    }
}
