package io.github.kikomola.civicraft.core;

import java.util.Locale;

/** Lo bien que juegan los jugadores que lleva la maquina. Ninguno hace trampas: los flojos dudan, y se guardan la guerra. */
public enum Skill {
    RELAXED(80, 4, 0.5), NORMAL(40, 2, 1), RUTHLESS(0, 1, 1);

    /** Turno hasta el que no van a por las ciudades de nadie, salvo que les ataquen las suyas. */
    final int truce;
    /** Cada cuantos turnos se acuerdan de una ciudad sin trabajo. */
    final int hesitation;
    /** Parte del ejercito que les pide su ambicion. */
    final double army;

    Skill(int truce, int hesitation, double army) {
        this.truce = truce;
        this.hesitation = hesitation;
        this.army = army;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
