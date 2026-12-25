package io.github.kikomola.civicraft.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Lo que sabe un jugador y lo que esta aprendiendo. Inmutable.
 *
 * @param known    tecnologias que conoce
 * @param plan     las que va a investigar, por orden; solo avanza la primera
 * @param progress ciencia ya dedicada a las que no conoce. No se pierde al cambiar de plan
 * @param spare    ciencia que no se ha dedicado a nada; se suma en cuanto haya un plan
 */
public record Research(Set<Technology> known, List<Technology> plan, Map<Technology, Integer> progress, int spare) {
    public static final Research NONE = new Research(Set.of(), List.of(), Map.of(), 0);
    private static final int FISHING_FOOD = 1;
    private static final int IRRIGATION_FOOD = 1;
    private static final int REDSTONE_PRODUCTION = 1;
    private static final int CARPENTRY_PRODUCTION = 1;
    private static final int CARTOGRAPHY_SIGHT = 1;
    private static final int BREWING_HEALING = 10;

    public Research {
        known = Set.copyOf(known);
        plan = List.copyOf(plan);
        progress = Map.copyOf(progress);
    }

    /** Quien conoce estas tecnologias y, por tanto, las que hacen falta para llegar a ellas. */
    public static Research knowing(Collection<Technology> technologies) {
        Set<Technology> all = new HashSet<>();
        technologies.forEach(technology -> all.addAll(technology.lineage()));
        return new Research(all, List.of(), Map.of(), 0);
    }

    public boolean has(Technology technology) {
        return known.contains(technology);
    }

    /** Si se sabe producir un proyecto. */
    public boolean allows(Project project) {
        return Technology.of(project) == null || has(Technology.of(project));
    }

    /** Si se sabe construir una mejora. Para repararla no hace falta. */
    public boolean allows(Improvement.Kind kind) {
        return Technology.of(kind) == null || has(Technology.of(kind));
    }

    /** Si ya se conocen todas las que pide. */
    public boolean canStart(Technology technology) {
        return known.containsAll(technology.requires);
    }

    /** La que se esta investigando, o {@code null}. */
    public Technology current() {
        return plan.isEmpty() ? null : plan.getFirst();
    }

    /** Si hay algo que investigar y no se ha decidido el que. */
    public boolean isIdle() {
        return plan.isEmpty() && known.size() < Technology.values().length;
    }

    // --- Planes ---

    /** Lo que falta por investigar para conocer una tecnologia, con ella al final. */
    public List<Technology> pathTo(Technology technology) {
        return technology.lineage().stream().filter(t -> !has(t)).toList();
    }

    /**
     * Planea investigar una tecnologia, empezando por las que le falten para llegar a ella.
     *
     * @param append dejarla para cuando acabe el plan actual; si no, lo sustituye
     */
    Research planning(Technology technology, boolean append) {
        if (has(technology)) {
            return this;
        }
        List<Technology> next = new ArrayList<>(append ? plan : List.of());
        pathTo(technology).stream().filter(t -> !next.contains(t)).forEach(next::add);
        return next.equals(plan) ? this : new Research(known, next, progress, spare);
    }

    /** Lo aprendido con la ciencia de un turno. Lo que sobra al terminar una tecnologia pasa a la siguiente. */
    Research advanced(int science) {
        int points = spare + science;
        Set<Technology> learned = new HashSet<>(known);
        List<Technology> next = new ArrayList<>(plan);
        Map<Technology, Integer> done = new HashMap<>(progress);
        while (!next.isEmpty() && points > 0) {
            Technology technology = next.getFirst();
            int missing = technology.cost - done.getOrDefault(technology, 0);
            if (points < missing) {
                done.merge(technology, points, Integer::sum);
                points = 0;
            } else {
                points -= missing;
                learned.add(technology);
                next.removeFirst();
                done.remove(technology);
            }
        }
        return new Research(learned, next, done, points);
    }

    /** Ciencia que falta para conocer una tecnologia, contando las que van antes en el plan o hacen falta para ella. */
    private int missing(Technology technology) {
        List<Technology> path = plan.contains(technology) ? plan.subList(0, plan.indexOf(technology) + 1) : pathTo(technology);
        int points = path.stream().mapToInt(t -> t.cost - progress.getOrDefault(t, 0)).sum();
        return Math.max(0, points - spare);
    }

    /** Turnos que faltan para conocerla con {@code science} por turno, nunca menos de uno, o -1 si no hay ciencia. */
    public int turnsFor(Technology technology, int science) {
        return science <= 0 ? -1 : Math.max(1, Math.ceilDiv(missing(technology), science));
    }

    // --- Ventajas ---

    /** Comida de mas que da una casilla. {@code improvement} es la obra que tenga, o {@code null}. */
    int food(Tile tile, Improvement improvement) {
        boolean shallows = tile.terrain() == Terrain.COAST || tile.terrain() == Terrain.LAKE;
        return (has(Technology.FISHING) && shallows && tile.food() > 0 ? FISHING_FOOD : 0)
                + (has(Technology.IRRIGATION) && works(improvement, Improvement.Kind.FARM) ? IRRIGATION_FOOD : 0);
    }

    /** Produccion de mas que da una casilla. */
    int production(Tile tile, Improvement improvement) {
        return (has(Technology.REDSTONE) && works(improvement, Improvement.Kind.MINE) ? REDSTONE_PRODUCTION : 0)
                + (has(Technology.CARPENTRY) && tile.feature() == Feature.FOREST && tile.isPassable() ? CARPENTRY_PRODUCTION : 0);
    }

    private static boolean works(Improvement improvement, Improvement.Kind kind) {
        return improvement != null && improvement.kind() == kind && !improvement.pillaged();
    }

    /** Casillas de mas a las que ven las unidades. */
    int sight() {
        return has(Technology.CARTOGRAPHY) ? CARTOGRAPHY_SIGHT : 0;
    }

    /** Si sus barcos pueden salir a mar abierto. */
    boolean crossesOceans() {
        return has(Technology.CARTOGRAPHY);
    }

    /** Vida de mas que recuperan por turno las unidades que descansan. */
    int healing() {
        return has(Technology.BREWING) ? BREWING_HEALING : 0;
    }

    /** Las que hacen falta para tener estos proyectos y mejoras. */
    static List<Technology> behind(Collection<Project> projects, Collection<Improvement.Kind> kinds) {
        return Arrays.stream(Technology.values()).filter(t -> t.projects.stream().anyMatch(projects::contains)
                || t.improvements.stream().anyMatch(kinds::contains)).toList();
    }
}
