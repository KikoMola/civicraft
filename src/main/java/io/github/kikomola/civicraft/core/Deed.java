package io.github.kikomola.civicraft.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Algo que ha cambiado la partida, para contarselo a cada jugador como lo ha visto.
 *
 * @param strike el ataque en que ha consistido, o {@code null} si no lo era
 * @param trails por donde han ido las unidades que se han movido
 * @param mover  quien ha dado la orden de moverlas y ya sabe por donde van, o {@link Table#OBSERVER} si se han movido solas
 */
public record Deed(Match before, Match after, Strike strike, List<Trail> trails, int mover) {
    public Deed {
        trails = List.copyOf(trails);
    }

    public Deed(Match before, Match after) {
        this(before, after, null, List.of(), Table.OBSERVER);
    }

    public Deed(Match before, Match.Roaming after, int mover) {
        this(before, after.match(), null, after.trails(), mover);
    }

    /** El ataque como lo ve un jugador, o {@code null} si no lo ha habido o no se entera. */
    private Assault assaultFor(int viewer) {
        return strike == null ? null : before.assault(strike, viewer);
    }

    /** Recorridos que hay que ensenar a un jugador: los de sus unidades, enteros, y de las ajenas lo que alcanza a ver. */
    private List<Trail> trailsFor(int viewer) {
        return trails.stream().map(trail -> {
            boolean own = ownerOf(trail) == viewer;
            return own && mover == viewer ? null : own ? trail : trail.seenBy(tile -> after.sees(viewer, tile));
        }).filter(Objects::nonNull).toList();
    }

    private int ownerOf(Trail trail) {
        Unit unit = after.state().unit(trail.unit());
        Unit ferry = after.state().carrier(trail.unit()); // puede haber subido a una barca
        return unit != null ? unit.owner() : ferry != null ? ferry.owner() : Table.OBSERVER;
    }

    /**
     * Lo que se le cuenta a un jugador de una vez.
     *
     * @param after   la partida como queda
     * @param assault un ataque del que se entera, o {@code null}
     */
    public record Telling(Match after, Assault assault, List<Trail> trails) {
        public Telling {
            trails = List.copyOf(trails);
        }
    }

    /** Lo que ha pasado, contado a un jugador en los menos pasos posibles: cada ataque que ve va aparte, y lo demas, junto. */
    public static List<Telling> told(List<Deed> deeds, int viewer) {
        List<Telling> all = new ArrayList<>();
        for (Deed deed : deeds) {
            Assault assault = deed.assaultFor(viewer);
            Telling last = all.isEmpty() ? null : all.getLast();
            if (assault == null && last != null && last.assault() == null) {
                all.set(all.size() - 1, new Telling(deed.after(), null, joined(last.trails(), deed.trailsFor(viewer))));
            } else {
                all.add(new Telling(deed.after(), assault, deed.trailsFor(viewer)));
            }
        }
        return all;
    }

    /** Dos tandas de recorridos, con uno solo por unidad si el segundo sigue donde acabo el primero. */
    private static List<Trail> joined(List<Trail> first, List<Trail> second) {
        List<Trail> all = new ArrayList<>(first);
        for (Trail trail : second) {
            int previous = -1;
            for (int i = 0; i < all.size(); i++) {
                previous = all.get(i).unit() == trail.unit() ? i : previous;
            }
            if (previous >= 0 && all.get(previous).path().getLast().equals(trail.path().getFirst())) {
                List<Integer> path = new ArrayList<>(all.get(previous).path());
                path.addAll(trail.path().subList(1, trail.path().size()));
                all.set(previous, new Trail(trail.unit(), path));
            } else {
                all.add(trail);
            }
        }
        return all;
    }
}
