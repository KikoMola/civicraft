package io.github.kikomola.civicraft.client;

import net.minecraft.Util;

/** El reloj de todo lo que se mueve en el tablero. En una partida es el de siempre; en el campo de pruebas se puede parar o ralentizar. */
final class Clock {
    private static double rate = 1;
    /** El momento real en el que cambio de ritmo y lo que marcaba entonces. */
    private static long since;
    private static long shown;

    private Clock() {
    }

    /** Milisegundos, como {@link Util#getMillis()}. */
    static long now() {
        return shown + (long) ((Util.getMillis() - since) * rate);
    }

    /** @param newRate 1 es el ritmo normal, y 0 lo para */
    static void setRate(double newRate) {
        shown = now();
        since = Util.getMillis();
        rate = newRate;
    }

    /** Vuelve a dar la hora de verdad. */
    static void reset() {
        rate = 1;
        since = 0;
        shown = 0;
    }
}
