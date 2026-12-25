package io.github.kikomola.civicraft.core;

import java.util.List;

/**
 * Lo que un jugador sabe de como va la partida.
 *
 * @param standings como va cada jugador
 * @param outcome   como ha acabado, o {@code null} si sigue abierta
 * @param opinions  lo que piensa de el cada uno de los demas, o vacio si no hace al caso
 */
public record Race(List<Standing> standings, Victory.Outcome outcome, List<Opinion> opinions) {
    public Race {
        standings = List.copyOf(standings);
        opinions = List.copyOf(opinions);
    }

    public Race(List<Standing> standings, Victory.Outcome outcome) {
        this(standings, outcome, List.of());
    }

    public Opinion opinionOf(int player) {
        return player < opinions.size() ? opinions.get(player) : Opinion.NONE;
    }

    /**
     * Un jugador en su camino a la victoria.
     *
     * @param alive   si le queda alguna unidad o ciudad
     * @param capital casilla de su capital, o -1 si quien mira no sabe donde esta
     * @param religion fe de mas de la mitad de sus ciudades, o -1 si no hay ninguna. Tambien es publica
     * @param steps   pasos dados hacia la victoria cientifica, de los {@link Victory#STEPS} que tiene. Son publicos
     * @param journey turnos que le faltan por llegar a su expedicion, o 0 si no tiene ninguna de camino. Tambien se sabe
     * @param might   lo que tiene, o {@link #HIDDEN} para quien aun no lo conoce
     */
    public record Standing(boolean alive, int capital, int steps, int religion, int journey, Might might) {
    }

    /**
     * Lo que cuentan de un pueblo quienes lo conocen.
     *
     * @param army la fuerza de todas sus tropas juntas
     * @param lore tecnologias que sabe
     * @param emeralds las que tiene guardadas
     */
    public record Might(int cities, int army, int lore, int emeralds) {
    }

    public static final Might HIDDEN = new Might(0, 0, 0, 0);

    public boolean isAlive(int player) {
        return player >= 0 && player < standings.size() && standings.get(player).alive();
    }

    /** Cuantos de los pueblos que quedan siguen la fe de un jugador. */
    public long peoplesOf(int religion) {
        return standings.stream().filter(standing -> standing.alive() && standing.religion() == religion).count();
    }

    /** Si en esa casilla esta la capital de alguien. */
    public boolean isCapital(int tile) {
        return standings.stream().anyMatch(standing -> standing.capital() == tile);
    }
}
