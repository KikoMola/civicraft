package io.github.kikomola.civicraft.core;

import java.util.List;

/**
 * Lo que un jugador sabe de como va la partida.
 *
 * @param standings como va cada jugador
 * @param outcome   como ha acabado, o {@code null} si sigue abierta
 */
public record Race(List<Standing> standings, Victory.Outcome outcome) {
    public Race {
        standings = List.copyOf(standings);
    }

    /**
     * Un jugador en su camino a la victoria.
     *
     * @param alive   si le queda alguna unidad o ciudad
     * @param capital casilla de su capital, o -1 si quien mira no sabe donde esta
     * @param steps   pasos dados hacia la victoria cientifica, de los {@link Victory#STEPS} que tiene. Son publicos
     */
    public record Standing(boolean alive, int capital, int steps) {
    }

    public boolean isAlive(int player) {
        return player >= 0 && player < standings.size() && standings.get(player).alive();
    }

    /** Si en esa casilla esta la capital de alguien. */
    public boolean isCapital(int tile) {
        return standings.stream().anyMatch(standing -> standing.capital() == tile);
    }
}
