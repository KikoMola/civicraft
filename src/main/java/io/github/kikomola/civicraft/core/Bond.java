package io.github.kikomola.civicraft.core;

import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * Lo que une a dos pueblos. Mientras dure no se pueden denunciar ni declarar la guerra. Todos lo saben.
 *
 * @param until ultimo turno en el que cuenta
 */
public record Bond(Kind kind, int until) {
    /** Turnos antes de que acabe en los que ya se puede renovar. */
    public static final int RENEWAL = 5;
    /** Los agravios a partir de los que nadie quiere ser amigo de nadie. */
    public static final int GRUDGE = 20;
    /** Los que guarda aquel a quien se deja tirado antes de tiempo, y los turnos que tiene para prepararse. */
    public static final int BETRAYAL = 40;
    public static final int NOTICE = 5;

    /** Lo que da una alianza de saber, en tanto por ciento, la de comercio, en esmeraldas por turno, y la de armas, en fuerza. */
    public static final int SCIENCE_BONUS = 10;
    public static final int TRADE_BONUS = 4;
    public static final int WAR_BONUS = 3;

    public enum Kind {
        FRIENDSHIP(Idea.FIRST_GOVERNMENTS, 15, 25),
        /** Los dos reunen mas ciencia. */
        SCIENCE(Idea.NOBILITY, 20, 45),
        /** Los dos ganan mas esmeraldas. */
        TRADE(Idea.NOBILITY, 20, 45),
        /** Los dos luchan mejor contra los que tienen por enemigos a la vez. */
        WAR(Idea.NOBILITY, 20, 45),
        /** Sus clerigos no se quitan ciudades, y a los de los demas les cuesta mas. */
        FAITH(Idea.NOBILITY, 20, 45);

        /** La que tiene que saber quien lo propone. */
        public final Idea idea;
        /** Los turnos que dura. */
        public final int term;
        /** La opinion que tiene que tener del otro un pueblo que lleva la maquina. */
        public final int trust;

        Kind(Idea idea, int term, int trust) {
            this.idea = idea;
            this.term = term;
            this.trust = trust;
        }

        /** Si ademas de no atacarse comparten lo que ven, se dejan pasar y se defienden. */
        public boolean isAlliance() {
            return this != FRIENDSHIP;
        }

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        /** Lo que se puede proponer a quien ya es amigo. */
        public static List<Kind> alliances() {
            return Stream.of(values()).filter(Kind::isAlliance).toList();
        }
    }

    static Bond of(Kind kind, int turn) {
        return new Bond(kind, turn + kind.term);
    }

    public boolean isAlliance() {
        return kind.isAlliance();
    }

    /** Si ya le queda poco y se puede volver a firmar. */
    public boolean isEnding(int turn) {
        return until - turn <= RENEWAL;
    }

    /** En lo que se queda un turno. Al acabar una alianza se sigue siendo amigo. */
    Bond refreshed(int turn) {
        return until >= turn ? this : isAlliance() ? of(Kind.FRIENDSHIP, turn) : null;
    }
}
