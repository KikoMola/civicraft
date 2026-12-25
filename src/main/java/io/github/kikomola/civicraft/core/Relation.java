package io.github.kikomola.civicraft.core;

/**
 * Como se llevan dos pueblos que ya se conocen.
 *
 * @param low       el de menor numero de los dos
 * @param war       si estan en guerra; si no, en paz
 * @param aggressor quien declaro la ultima guerra, o -1 si no hizo falta declararla
 * @param since     turno desde el que estan asi
 * @param truce     hasta que turno se han comprometido a no declararse la guerra, sin contarlo, o 0
 * @param first     lo que hace {@code low} con el otro, y {@code second}, al reves
 */
public record Relation(int low, int high, boolean war, int aggressor, int since, int truce, Stand first, Stand second) {
    /** Turnos de guerra antes de los que nadie quiere oir hablar de paz. */
    public static final int FIRST_TALKS = 5;
    /** Turnos que dura la tregua que sigue a una guerra. */
    public static final int TRUCE = 10;
    /** Turnos que sigue en pie una oferta de paz, y los que hay que esperar para hacer otra si la rechazan. */
    public static final int OFFER = 3;
    /** Turnos que pasan desde que se denuncia a alguien hasta que se le puede declarar una guerra formal, y los que vale la denuncia. */
    public static final int NOTICE = 5;
    public static final int DENUNCIATION = 30;
    /** Los agravios que hacen justa una guerra, y los que se pueden guardar como mucho. */
    public static final int JUST = 50;
    static final int WORST = 150;

    /**
     * Lo que hace un pueblo con otro.
     *
     * @param opens   si le deja pasar por su territorio
     * @param asked   turno en el que le ha ofrecido la paz, o 0 si no hay ninguna oferta suya en pie
     * @param refused turno en el que le ha rechazado la ultima oferta, o 0
     * @param denounced turno en el que lo ha denunciado ante todos, o 0
     * @param grudge  los agravios que le guarda por lo que le ha hecho
     */
    public record Stand(boolean opens, int asked, int refused, int denounced, int grudge) {
        static final Stand NEUTRAL = new Stand(false, 0, 0, 0, 0);

        Stand opening(boolean open) {
            return new Stand(open, asked, refused, denounced, grudge);
        }

        Stand asking(int turn) {
            return new Stand(opens, turn, refused, denounced, grudge);
        }

        Stand refusing(int turn) {
            return new Stand(opens, asked, turn, denounced, grudge);
        }

        Stand denouncing(int turn) {
            return new Stand(opens, asked, refused, turn, grudge);
        }

        Stand resenting(int grievances) {
            return new Stand(opens, asked, refused, denounced, Math.clamp(grievances, 0, WORST));
        }

        private Stand inPublic() {
            return new Stand(opens, 0, 0, denounced, 0);
        }

        /** Lo que queda cuando cambia todo lo demas. */
        private Stand settled() {
            return new Stand(false, 0, 0, 0, grudge);
        }
    }

    /** Lo que tiene que pasar para que atacar a otro este justificado, y lo que opinan de ello los demas si no lo esta. */
    public enum Cause {
        /** Le guarda bastantes agravios, o hay que pararlo antes de que gane. */
        JUST(0),
        /** Lo denuncio con tiempo. */
        FORMAL(20),
        SURPRISE(50);

        /** Los agravios que guarda quien recibe el ataque. */
        public final int grievances;

        Cause(int grievances) {
            this.grievances = grievances;
        }
    }

    /** Por que no se puede hacer algo con otro pueblo. */
    public enum Problem {
        /** Aun no se han encontrado. */
        UNKNOWN,
        /** Hay una tregua. */
        TRUCE,
        /** La guerra acaba de empezar. */
        TOO_SOON,
        /** Ya hay una oferta en pie, o acaban de rechazarla. */
        WAITING,
        /** En esta partida no hay paz que valga. */
        TOTAL_WAR
    }

    static Relation of(int one, int other, boolean war, int turn) {
        return new Relation(Math.min(one, other), Math.max(one, other), war, -1, turn, 0, Stand.NEUTRAL, Stand.NEUTRAL);
    }

    public boolean involves(int player) {
        return low == player || high == player;
    }

    /** Lo que hace uno de los dos con el otro. */
    public Stand stand(int player) {
        return player == low ? first : second;
    }

    public int other(int player) {
        return player == low ? high : low;
    }

    Relation with(int player, Stand stand) {
        return new Relation(low, high, war, aggressor, since, truce, player == low ? stand : first, player == low ? second : stand);
    }

    /** Los mismos dos pueblos, desde ahora en guerra: las fronteras y las ofertas ya no cuentan. */
    Relation atWar(int culprit, int turn) {
        return new Relation(low, high, true, culprit, turn, 0, first.settled(), second.settled());
    }

    Relation atPeace(int turn) {
        return new Relation(low, high, false, aggressor, turn, turn + TRUCE, first.settled(), second.settled());
    }

    /** Turnos de tregua que quedan. */
    public int truceLeft(int turn) {
        return Math.max(0, truce - turn);
    }

    /** Si uno ha ofrecido la paz y aun no le han contestado. */
    public boolean isAsking(int player) {
        return war && stand(player).asked > 0;
    }

    /** Lo que saben de ellos los demas. */
    Relation inPublic() {
        return new Relation(low, high, war, aggressor, since, truce, first.inPublic(), second.inPublic());
    }

    /** Un turno despues: caducan las ofertas y las denuncias, y los agravios se van olvidando. */
    Relation refreshed(int turn) {
        Relation next = this;
        for (int player : new int[]{low, high}) {
            Stand stand = stand(player).resenting(stand(player).grudge - 1);
            stand = stand.asked > 0 && turn - stand.asked >= OFFER ? stand.asking(0) : stand;
            next = next.with(player, stand.denounced > 0 && turn - stand.denounced >= DENUNCIATION ? stand.denouncing(0) : stand);
        }
        return next;
    }
}
