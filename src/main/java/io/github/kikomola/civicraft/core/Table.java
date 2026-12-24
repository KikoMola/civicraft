package io.github.kikomola.civicraft.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.IntPredicate;
import java.util.function.UnaryOperator;
import java.util.stream.IntStream;

/**
 * Las personas sentadas a la partida: un sitio por jugador, en el mismo orden. Los turnos son simultaneos y pasan
 * cuando todas las que estan presentes han terminado. Inmutable, como {@link GameState}.
 */
public record Table(List<Seat> seats) {
    /** Quien mira sin jugar. */
    public static final int OBSERVER = -1;

    /**
     * Un sitio.
     *
     * @param person  quien lo ocupa, o {@code null} si esta libre. A los clientes no se les dice
     * @param name    nombre de quien lo ocupa, o vacio si esta libre
     * @param present si esta conectada ahora mismo
     * @param ready   si ha terminado el turno en curso
     */
    public record Seat(UUID person, String name, boolean present, boolean ready) {
        public static final Seat FREE = new Seat(null, "", false, false);

        public boolean isFree() {
            return name.isEmpty();
        }

        private Seat marked(boolean nowReady) {
            return new Seat(person, name, present, nowReady);
        }
    }

    public Table {
        seats = List.copyOf(seats);
    }

    public static Table of(int players) {
        return new Table(Collections.nCopies(players, Seat.FREE));
    }

    /** El sitio de una persona, o {@link #OBSERVER}. */
    public int seatOf(UUID person) {
        for (int i = 0; i < seats.size(); i++) {
            if (person.equals(seats.get(i).person())) {
                return i;
            }
        }
        return OBSERVER;
    }

    /**
     * Llega una persona: vuelve a su sitio o, si no tenia, ocupa el primero libre.
     *
     * @param playable que jugadores siguen en la partida: a los eliminados no se les sienta a nadie
     */
    public Table join(UUID person, String name, IntPredicate playable) {
        int seat = seatOf(person);
        for (int i = 0; seat == OBSERVER && i < seats.size(); i++) {
            if (seats.get(i).isFree() && playable.test(i)) {
                seat = i;
            }
        }
        return seat == OBSERVER ? this : with(seat, new Seat(person, name, true, false));
    }

    /**
     * Llega la persona duena del mundo. Si no tiene sitio y solo hay uno ocupado, era el suyo con otra cuenta: lo
     * recupera, en vez de sentarse como otro jugador en su propia partida.
     */
    public Table joinAsOwner(UUID person, String name, IntPredicate playable) {
        List<Seat> taken = seats.stream().filter(seat -> !seat.isFree()).toList();
        boolean lost = seatOf(person) == OBSERVER && taken.size() == 1 && !taken.getFirst().present();
        return lost ? sit(person, name, seats.indexOf(taken.getFirst())) : join(person, name, playable);
    }

    /** Se va una persona. Conserva el sitio, pero no se la espera. */
    public Table leave(UUID person) {
        int seat = seatOf(person);
        return seat == OBSERVER ? this : with(seat, new Seat(person, seats.get(seat).name(), false, false));
    }

    /** Sienta a una persona en un sitio. Si lo ocupaba otra, se lo cambian. */
    public Table sit(UUID person, String name, int seat) {
        int old = seatOf(person);
        if (seat < 0 || seat >= seats.size() || seat == old) {
            return this;
        }
        Table next = old == OBSERVER ? this : with(old, seats.get(seat).marked(false));
        return next.with(seat, new Seat(person, name, true, false));
    }

    /** Deja libre un sitio. */
    public Table free(int seat) {
        return seat < 0 || seat >= seats.size() ? this : with(seat, Seat.FREE);
    }

    /** Una persona termina su turno, o se lo piensa mejor. */
    public Table ready(int seat, boolean ready) {
        return with(seat, seats.get(seat).marked(ready));
    }

    /** Empieza otro turno: nadie lo ha terminado. */
    public Table newTurn() {
        return map(seat -> seat.marked(false));
    }

    /** Nadie esta conectado, como al cargar la partida. */
    public Table empty() {
        return map(seat -> new Seat(seat.person(), seat.name(), false, false));
    }

    /** Lo que se puede contar a los demas. */
    public Table anonymous() {
        return map(seat -> new Seat(null, seat.name(), seat.present(), seat.ready()));
    }

    /** A quien se espera para pasar turno: presentes que siguen en la partida y no han terminado. */
    public List<Integer> awaited(IntPredicate playable) {
        List<Integer> awaited = new ArrayList<>();
        for (int i = 0; i < seats.size(); i++) {
            if (counts(i, playable) && !seats.get(i).ready()) {
                awaited.add(i);
            }
        }
        return awaited;
    }

    /** Cuantas personas juegan ahora mismo. */
    public int playing(IntPredicate playable) {
        int count = 0;
        for (int i = 0; i < seats.size(); i++) {
            count += counts(i, playable) ? 1 : 0;
        }
        return count;
    }

    /** Si debe pasar el turno: han terminado todos, y hay alguien. */
    public boolean isDone(IntPredicate playable) {
        return playing(playable) > 0 && awaited(playable).isEmpty();
    }

    /** Si solo quedan eliminados, son ellos quienes hacen pasar los turnos para ver como acaba. */
    private boolean counts(int seat, IntPredicate playable) {
        boolean anyone = IntStream.range(0, seats.size()).anyMatch(i -> seats.get(i).present() && playable.test(i));
        return seats.get(seat).present() && (!anyone || playable.test(seat));
    }

    private Table with(int index, Seat seat) {
        if (Objects.equals(seats.get(index), seat)) {
            return this;
        }
        List<Seat> next = new ArrayList<>(seats);
        next.set(index, seat);
        return new Table(next);
    }

    private Table map(UnaryOperator<Seat> change) {
        return new Table(seats.stream().map(change).toList());
    }
}
