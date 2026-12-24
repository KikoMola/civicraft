package io.github.kikomola.civicraft.core;

/** Como quiere ganar un jugador que lleva la maquina. Ninguna le impide defenderse ni aprovechar lo que se le ponga a tiro. */
enum Ambition {
    CONQUEST(6), SCIENCE(2), FAITH(2);

    /** Tropas que quiere por cada ciudad. */
    final int troopsPerCity;

    Ambition(int troopsPerCity) {
        this.troopsPerCity = troopsPerCity;
    }

    /** La de un jugador, que depende de la semilla: asi es la misma toda la partida y los vecinos no se parecen. */
    static Ambition of(GameSetup setup, int player) {
        return values()[(int) Math.floorMod(setup.seed() + player, (long) values().length)];
    }
}
