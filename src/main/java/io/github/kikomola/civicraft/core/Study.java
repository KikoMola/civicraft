package io.github.kikomola.civicraft.core;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Lo que se ha aprendido de un arbol y lo que se esta aprendiendo. Inmutable.
 *
 * @param known    lo que ya se conoce
 * @param plan     lo que se va a aprender, por orden; solo avanza lo primero
 * @param progress puntos ya dedicados a lo que no se conoce. No se pierden al cambiar de plan
 * @param sparks   lo que cuesta menos porque ya se ha hecho lo que lo inspira ({@link Eureka})
 * @param spare    puntos que no se han dedicado a nada; se suman en cuanto haya un plan
 */
public record Study<T extends Lore<T>>(Set<T> known, List<T> plan, Map<T, Integer> progress, Set<T> sparks, int spare) {
    public Study {
        known = Set.copyOf(known);
        plan = List.copyOf(plan);
        progress = Map.copyOf(progress);
        sparks = Set.copyOf(sparks);
    }

    /** Quien conoce esto y, por tanto, lo que hace falta para llegar a ello. */
    static <T extends Lore<T>> Study<T> knowing(Collection<T> topics) {
        Set<T> all = new HashSet<>();
        topics.forEach(topic -> all.addAll(topic.lineage()));
        return new Study<>(all, List.of(), Map.of(), Set.of(), 0);
    }

    /** Uno guardado, puesto al dia con el arbol de ahora: a nadie le falta algo que hoy haga falta para lo que ya sabe. */
    static <T extends Lore<T>> Study<T> resumed(Collection<T> known, List<T> plan, Map<T, Integer> progress, Set<T> sparks, int spare) {
        Study<T> study = knowing(known);
        for (T topic : plan) {
            study = study.planning(topic, true);
        }
        Map<T, Integer> begun = new HashMap<>(progress);
        begun.keySet().removeAll(study.known);
        return new Study<>(study.known, study.plan, begun, sparks, spare);
    }

    public boolean has(T topic) {
        return known.contains(topic);
    }

    /** Si ya se ha hecho lo que lo inspira. */
    public boolean isSparked(T topic) {
        return sparks.contains(topic);
    }

    /** Puntos que cuesta a quien estudia. */
    public int cost(T topic) {
        return isSparked(topic) ? Math.ceilDiv(topic.cost() * (100 - Eureka.DISCOUNT), 100) : topic.cost();
    }

    /** Puntos que faltan para algo, sin contar lo que haga falta antes. */
    public int remaining(T topic) {
        return Math.max(0, cost(topic) - progress.getOrDefault(topic, 0));
    }

    /** Lo mismo con una chispa mas. */
    Study<T> sparked(T topic) {
        if (has(topic) || isSparked(topic)) {
            return this;
        }
        Set<T> all = new HashSet<>(sparks);
        all.add(topic);
        return new Study<>(known, plan, progress, all, spare);
    }

    /** Si ya se conoce todo lo que pide. */
    public boolean canStart(T topic) {
        return known.containsAll(topic.requires());
    }

    /** Lo que se esta aprendiendo, o {@code null}. */
    public T current() {
        return plan.isEmpty() ? null : plan.getFirst();
    }

    /** Lo que falta por aprender para conocer algo, con ello al final. */
    public List<T> pathTo(T topic) {
        return topic.lineage().stream().filter(t -> !has(t)).toList();
    }

    /**
     * Planea aprender algo, empezando por lo que le falte para llegar a ello.
     *
     * @param append dejarlo para cuando acabe el plan actual; si no, lo sustituye
     */
    Study<T> planning(T topic, boolean append) {
        if (has(topic)) {
            return this;
        }
        List<T> next = new ArrayList<>(append ? plan : List.of());
        pathTo(topic).stream().filter(t -> !next.contains(t)).forEach(next::add);
        return next.equals(plan) ? this : new Study<>(known, next, progress, sparks, spare);
    }

    /** Lo aprendido con los puntos de un turno. Lo que sobra al terminar algo pasa a lo siguiente. */
    Study<T> advanced(int income) {
        int points = spare + income;
        Set<T> learned = new HashSet<>(known);
        List<T> next = new ArrayList<>(plan);
        Map<T, Integer> done = new HashMap<>(progress);
        while (!next.isEmpty() && points > 0) {
            T topic = next.getFirst();
            int missing = cost(topic) - done.getOrDefault(topic, 0); // con una chispa puede ser negativo: lo que sobra se recupera
            if (points < missing) {
                done.merge(topic, points, Integer::sum);
                points = 0;
            } else {
                points -= missing;
                learned.add(topic);
                next.removeFirst();
                done.remove(topic);
            }
        }
        return new Study<>(learned, next, done, sparks, points);
    }

    /** Puntos que faltan para conocer algo, contando lo que va antes en el plan o hace falta para ello. */
    private int missing(T topic) {
        List<T> path = plan.contains(topic) ? plan.subList(0, plan.indexOf(topic) + 1) : pathTo(topic);
        int points = path.stream().mapToInt(t -> cost(t) - progress.getOrDefault(t, 0)).sum();
        return Math.max(0, points - spare);
    }

    /** Turnos que faltan para conocerlo con {@code income} puntos por turno, nunca menos de uno, o -1 si no hay ninguno. */
    public int turnsFor(T topic, int income) {
        return income <= 0 ? -1 : Math.max(1, Math.ceilDiv(missing(topic), income));
    }
}
