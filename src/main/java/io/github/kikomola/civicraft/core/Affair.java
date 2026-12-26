package io.github.kikomola.civicraft.core;

/** Lo que un pueblo puede acordar con una {@link CityState ciudad-estado}, ademas de hacerle regalos. */
public enum Affair {
    /** Que entre en una guerra suya, contra la ciudad que se le senale. Si ya esta en ella, que vaya a por otra. */
    HIRE,
    /** Que se una a el para siempre. */
    ANNEX,
    /** Devolverle la libertad a la que otro habia tomado. */
    FREE;

    /** Por que no se puede. */
    public enum Problem {
        /** No la conoce, o no estan en paz. */
        ESTRANGED,
        /** Aun no es su amiga. */
        COLD,
        /** El enemigo la protege, o le tiene mas ley que a quien se lo pide. */
        LOYAL,
        /** Ya esta en una guerra. */
        BUSY,
        /** No hay con quien pelear, o no es enemigo de quien lo pide. */
        PEACE,
        /** Queda demasiado lejos, o al otro lado del mar. */
        FAR,
        /** No la protege quien lo pide. */
        UNPROTECTED,
        /** La protege desde hace poco. */
        TOO_SOON,
        /** No tiene bastantes esmeraldas. */
        POOR,
        /** No hay nada que devolver. */
        FREE
    }
}
