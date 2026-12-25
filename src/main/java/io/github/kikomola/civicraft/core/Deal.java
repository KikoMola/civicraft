package io.github.kikomola.civicraft.core;

import java.util.HashSet;
import java.util.List;

/**
 * Lo que un pueblo le propone a otro. Si estan en guerra, firmarlo es tambien firmar la paz.
 *
 * @param turn  cuando se propuso
 * @param gives lo que da quien lo propone
 * @param asks  lo que pide a cambio
 */
public record Deal(int from, int to, int turn, List<Article> gives, List<Article> asks) {
    /** Turnos que dura lo que se da poco a poco. */
    public static final int TERM = 15;
    /** Turnos que sigue en pie una propuesta sin respuesta. */
    public static final int OFFER = 3;
    /** Lo mas que se puede dar cada turno. */
    public static final int MAX_TRIBUTE = 30;
    /** Cuantas esmeraldas de favor hacen un punto de simpatia. */
    private static final int GRATITUDE = 10;

    /**
     * Algo que uno de los dos sigue dando.
     *
     * @param until ultimo turno en el que cuenta
     */
    public record Pact(int giver, Article article, int until) {
    }

    public Deal {
        gives = List.copyOf(gives);
        asks = List.copyOf(asks);
    }

    /** El mismo trato, contado por el otro. */
    public Deal mirrored() {
        return new Deal(to, from, turn, asks, gives);
    }

    /** Lo que da uno de los dos. */
    public List<Article> givenBy(int player) {
        return player == from ? gives : asks;
    }

    public boolean isEmpty() {
        return gives.isEmpty() && asks.isEmpty();
    }

    /** Si dice lo mismo que otro, lo proponga quien lo proponga. */
    public boolean matches(Deal other) {
        return other != null && new HashSet<>(givenBy(from)).equals(new HashSet<>(other.givenBy(from))) && new HashSet<>(givenBy(to)).equals(new HashSet<>(other.givenBy(to)));
    }

    /** La simpatia que gana uno de los dos por lo que sale ganando. */
    int favor(int player) {
        int received = givenBy(player == from ? to : from).stream().mapToInt(Article::tariff).sum();
        return Math.max(0, received - givenBy(player).stream().mapToInt(Article::tariff).sum()) / GRATITUDE;
    }
}
