package io.github.kikomola.civicraft.core;

import java.util.List;

/**
 * Todo lo que define una partida nueva. Quien la crea empieza en el sitio 0; ver {@link Table}.
 *
 * @param world      donde se juega
 * @param rivals     como juega la maquina a quienes no lleve nadie
 * @param barbarians si salen campamentos en tierra de nadie; ver {@link Barbarians}
 * @param totalWar   si estan todos contra todos hasta el final, sin diplomacia que valga; ver {@link Diplomacy}
 * @param cityStates cuantas ciudades-estado hay; ver {@link CityState}. Donde nadie habla con nadie, ninguna
 */
public record GameSetup(World world, MapSize size, MapShape shape, long seed, List<Faction> players, Skill rivals,
        boolean barbarians, boolean totalWar, CityState.Share cityStates) {
    public GameSetup {
        players = List.copyOf(players);
        cityStates = totalWar ? CityState.Share.NONE : cityStates;
        if (players.isEmpty() || players.size() > size.maxPlayers) {
            throw new IllegalArgumentException("Numero de jugadores no valido para " + size + ": " + players.size());
        }
    }

    /** Una partida sin ciudades-estado. */
    public GameSetup(World world, MapSize size, MapShape shape, long seed, List<Faction> players, Skill rivals, boolean barbarians, boolean totalWar) {
        this(world, size, shape, seed, players, rivals, barbarians, totalWar, CityState.Share.NONE);
    }

    /** Una partida a cara de perro: nadie se habla, y las maquinas juegan lo mejor que saben. */
    public GameSetup(MapSize size, MapShape shape, long seed, List<Faction> players) {
        this(World.OVERWORLD, size, shape, seed, players, Skill.RUTHLESS, false, true);
    }

    /** El pueblo de un jugador, contando a los barbaros y a las ciudades-estado. */
    public Faction faction(int player) {
        return player == Barbarians.OWNER ? Faction.BARBARIANS : CityState.is(player) ? Faction.NEUTRAL : players.get(player);
    }

    /** Colores de jugador, en orden. */
    private static final int[] PLAYER_COLORS = {
            0xE24B4B, 0x4B8BE2, 0x57C257, 0xE2C14B, 0xA65BD9, 0xE2844B, 0x4BD0C6, 0xE06BB0};
    private static final int BARBARIAN_COLOR = 0x3A3F38;
    private static final int CITY_STATE_COLOR = 0xCFC6AE;

    public static int playerColor(int player) {
        return player == Barbarians.OWNER ? BARBARIAN_COLOR : CityState.is(player) ? CITY_STATE_COLOR : PLAYER_COLORS[player % PLAYER_COLORS.length];
    }
}
