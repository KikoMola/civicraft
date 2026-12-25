package io.github.kikomola.civicraft.core;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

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
        // Lo que es de los dos se apunta siempre en el mismo lado.
        List<Article> shared = asks.stream().filter(article -> article.kind() == Article.Kind.BOND).toList();
        gives = Stream.concat(gives.stream(), shared.stream()).toList();
        asks = asks.stream().filter(article -> article.kind() != Article.Kind.BOND).toList();
    }

    /** El mismo trato, contado por el otro. */
    public Deal mirrored() {
        return new Deal(to, from, turn, asks, gives);
    }

    /** Lo que da uno de los dos. */
    public List<Article> givenBy(int player) {
        return player == from ? gives : asks;
    }

    /** En lo que se convertirian los dos al firmarlo, o {@code null} si no va de eso. */
    public Bond.Kind bond() {
        return gives.stream().map(Article::bond).filter(Objects::nonNull).findFirst().orElse(null);
    }

    public boolean isEmpty() {
        return gives.isEmpty() && asks.isEmpty();
    }

    /** Si dice lo mismo que otro, lo proponga quien lo proponga. */
    public boolean matches(Deal other) {
        Deal same = other == null || other.from == from ? other : other.mirrored();
        return same != null && same.to == to && new HashSet<>(gives).equals(new HashSet<>(same.gives)) && new HashSet<>(asks).equals(new HashSet<>(same.asks));
    }

    /** La simpatia que gana uno de los dos por lo que sale ganando. */
    int favor(int player) {
        int received = givenBy(player == from ? to : from).stream().mapToInt(Article::tariff).sum();
        return Math.max(0, received - givenBy(player).stream().mapToInt(Article::tariff).sum()) / GRATITUDE;
    }
}
