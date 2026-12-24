package io.github.kikomola.civicraft.core;

import java.util.List;

/**
 * Todo lo que define una partida nueva. Quien la crea empieza en el sitio 0; ver {@link Table}.
 *
 * @param rivals como juega la maquina a quienes no lleve nadie
 */
public record GameSetup(MapSize size, MapShape shape, long seed, List<Faction> players, Skill rivals) {
    public GameSetup {
        players = List.copyOf(players);
        if (players.isEmpty() || players.size() > size.maxPlayers) {
            throw new IllegalArgumentException("Numero de jugadores no valido para " + size + ": " + players.size());
        }
    }

    public GameSetup(MapSize size, MapShape shape, long seed, List<Faction> players) {
        this(size, shape, seed, players, Skill.RUTHLESS);
    }

    /** Colores de jugador, en orden. */
    private static final int[] PLAYER_COLORS = {
            0xE24B4B, 0x4B8BE2, 0x57C257, 0xE2C14B, 0xA65BD9, 0xE2844B, 0x4BD0C6, 0xE06BB0};

    public static int playerColor(int player) {
        return PLAYER_COLORS[player % PLAYER_COLORS.length];
    }
}
