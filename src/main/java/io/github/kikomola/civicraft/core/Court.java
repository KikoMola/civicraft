package io.github.kikomola.civicraft.core;

import java.util.ArrayList;
import java.util.List;

/**
 * A quien le tiene ley una {@link CityState ciudad-estado}. Con {@link #FRIEND} de favor es amiga de un pueblo, y del que mas tenga,
 * si llega a {@link #PATRON}, su protegida.
 *
 * @param owner  la ciudad-estado
 * @param suits  como le va con ella a cada jugador
 * @param patron quien la protege, o -1
 * @param since  desde que turno
 * @param errand lo que pide ahora, o {@code null}
 */
public record Court(int owner, List<Suit> suits, int patron, int since, Errand errand) {
    public static final int FRIEND = 30;
    public static final int PATRON = 60;
    public static final int MOST = 100;
    /** Favor que da un regalo, la mitad por cada uno seguido, y lo menos que da. */
    public static final int GIFT = 12;
    static final int LEAST_GIFT = 3;
    /** Lo menos que cuesta: despues, tantas esmeraldas como turnos lleve la partida. */
    static final int CHEAPEST_GIFT = 10;
    /** Turnos sin regalarle nada para que vuelva a valorarlos el doble. */
    static final int NOVELTY = 10;
    /** Favor que da hacer lo que pide, y el que quitan las demas cuando se ataca a una. */
    public static final int REWARD = 25;
    public static final int SLIGHT = 30;
    /** Cada cuantos turnos se olvida un punto. */
    public static final int FADING = 2;
    /** Favor que da cada turno una ruta comercial. */
    public static final int ROUTE = 1;

    /**
     * Como le va a un pueblo con ella.
     *
     * @param lavish cuantos regalos seguidos le ha hecho
     * @param gifted turno del ultimo
     */
    public record Suit(int favor, int lavish, int gifted) {
        static final Suit NONE = new Suit(0, 0, 0);

        public Suit {
            favor = Math.clamp(favor, 0, MOST);
        }

        Suit earning(int more) {
            return new Suit(favor + more, lavish, gifted);
        }
    }

    public Court {
        suits = List.copyOf(suits);
    }

    static Court of(int owner) {
        return new Court(owner, List.of(), -1, 0, null);
    }

    public Suit suit(int player) {
        return player >= 0 && player < suits.size() ? suits.get(player) : Suit.NONE;
    }

    public int favor(int player) {
        return suit(player).favor();
    }

    public boolean isFriend(int player) {
        return favor(player) >= FRIEND;
    }

    /** Lo que cuesta un regalo en un turno. Igual para todos. */
    public static int price(int turn) {
        return Math.max(CHEAPEST_GIFT, turn);
    }

    /** Favor que daria ahora un regalo de un jugador. */
    public int thanks(int player) {
        return Math.min(MOST - favor(player), Math.max(LEAST_GIFT, GIFT >> suit(player).lavish()));
    }

    /** Un pueblo le hace un regalo. */
    Court thanking(int player, int turn) {
        return with(player, new Suit(favor(player) + thanks(player), suit(player).lavish() + 1, turn), turn);
    }

    Court earning(int player, int more, int turn) {
        return more == 0 ? this : with(player, suit(player).earning(more), turn);
    }

    Court with(Errand next) {
        return new Court(owner, suits, patron, since, next);
    }

    /** Pasa un turno para un jugador. @param more lo que se gana por lo que tiene con ella */
    Court fading(int player, int more, int turn) {
        Suit suit = suit(player);
        boolean calm = suit.lavish() > 0 && turn - suit.gifted() >= NOVELTY;
        Suit next = new Suit(suit.favor() + more - (turn % FADING == 0 ? 1 : 0), suit.lavish() - (calm ? 1 : 0), calm ? turn : suit.gifted());
        return next.equals(suit) ? this : with(player, next, turn);
    }

    /** Se olvida de un pueblo. */
    Court forsaking(int player, int turn) {
        return favor(player) == 0 ? this : with(player, new Suit(0, suit(player).lavish(), suit(player).gifted()), turn);
    }

    private Court with(int player, Suit next, int turn) {
        List<Suit> all = new ArrayList<>(suits);
        while (all.size() <= player) {
            all.add(Suit.NONE);
        }
        all.set(player, next);
        // Quien ya la protege solo deja de hacerlo si otro lo adelanta.
        int best = patron >= 0 && all.get(patron).favor() >= PATRON ? patron : -1;
        for (int other = 0; other < all.size(); other++) {
            if (all.get(other).favor() >= PATRON && (best < 0 || all.get(other).favor() > all.get(best).favor())) {
                best = other;
            }
        }
        return new Court(owner, all, best, best == patron ? since : turn, errand);
    }
}
