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
 * @param sparks   las que le cuestan menos porque ya ha hecho lo que las inspira ({@link Eureka})
 * @param spare    ciencia que no se ha dedicado a nada; se suma en cuanto haya un plan
 */
public record Research(Set<Technology> known, List<Technology> plan, Map<Technology, Integer> progress, Set<Technology> sparks, int spare) {
    public static final Research NONE = new Research(Set.of(), List.of(), Map.of(), Set.of(), 0);
    private static final int FISHING_FOOD = 1;
    private static final int IRRIGATION_FOOD = 1;
    private static final int BONE_MEAL_FOOD = 1;
    private static final int BREEDING_FOOD = 1;
    private static final int BREEDING_PRODUCTION = 1;
    private static final int REDSTONE_PRODUCTION = 1;
    private static final int CARPENTRY_PRODUCTION = 1;
    private static final int CARTOGRAPHY_SIGHT = 1;
    private static final int CAMPFIRES_HEALING = 5;
    private static final int BREWING_HEALING = 10;
    private static final int CONDUITS_MOVEMENT = 1;
    private static final int CONDUITS_SIGHT = 2;
    private static final int PRINTING_SCIENCE = 2;
    /** Esmeraldas que cuesta cada punto de produccion que le falte a algo. */
    private static final int JOB_PRICE = 3;
    private static final int CHEAP_JOB_PRICE = 2;

    public Research {
        known = Set.copyOf(known);
        plan = List.copyOf(plan);
        progress = Map.copyOf(progress);
        sparks = Set.copyOf(sparks);
    }

    /** Quien conoce estas tecnologias y, por tanto, las que hacen falta para llegar a ellas. */
    public static Research knowing(Collection<Technology> technologies) {
        Set<Technology> all = new HashSet<>();
        technologies.forEach(technology -> all.addAll(technology.lineage()));
        return new Research(all, List.of(), Map.of(), Set.of(), 0);
    }

    /**
     * Una investigacion guardada, puesta al dia con el arbol de ahora: a nadie le falta algo que hoy haga falta para lo que ya sabe.
     *
     * @param old si es de antes de que el arbol tuviera ocho edades. Entonces algunas cosas venian con otra tecnologia
     */
    public static Research resumed(Set<Technology> known, List<Technology> plan, Map<Technology, Integer> progress, Set<Technology> sparks, int spare, boolean old) {
        Set<Technology> all = new HashSet<>(known);
        if (old && known.contains(Technology.WRITING)) {
            all.add(Technology.RITES);
        }
        if (old && known.contains(Technology.THE_END)) {
            all.addAll(List.of(Technology.STRONGHOLDS, Technology.ENDER_EYES));
        }
        Research research = new Research(knowing(all).known, List.of(), Map.of(), sparks, 0);
        for (Technology technology : plan) {
            research = research.planning(technology, true);
        }
        Map<Technology, Integer> begun = new HashMap<>(progress);
        begun.keySet().removeAll(research.known);
        return new Research(research.known, research.plan, begun, sparks, spare);
    }

    public boolean has(Technology technology) {
        return known.contains(technology);
    }

    // --- Chispas ---

    /** Si ya ha hecho lo que la inspira. */
    public boolean isSparked(Technology technology) {
        return sparks.contains(technology);
    }

    /** Ciencia que le cuesta a el. */
    public int cost(Technology technology) {
        return isSparked(technology) ? Math.ceilDiv(technology.cost * (100 - Eureka.DISCOUNT), 100) : technology.cost;
    }

    /** Ciencia que le falta para una, sin contar las que hagan falta antes. */
    public int remaining(Technology technology) {
        return Math.max(0, cost(technology) - progress.getOrDefault(technology, 0));
    }

    /** Lo mismo con una chispa mas. */
    Research sparked(Technology technology) {
        if (has(technology) || isSparked(technology)) {
            return this;
        }
        Set<Technology> all = new HashSet<>(sparks);
        all.add(technology);
        return new Research(known, plan, progress, all, spare);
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

    /** Si hay algo que investigar y no se ha decidido el que. Lo del mar no a todos les hace falta. */
    public boolean isIdle() {
        return plan.isEmpty() && Arrays.stream(Technology.values()).anyMatch(technology -> !technology.isNaval() && !has(technology));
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
        return next.equals(plan) ? this : new Research(known, next, progress, sparks, spare);
    }

    /** Lo aprendido con la ciencia de un turno. Lo que sobra al terminar una tecnologia pasa a la siguiente. */
    Research advanced(int science) {
        int points = spare + science;
        Set<Technology> learned = new HashSet<>(known);
        List<Technology> next = new ArrayList<>(plan);
        Map<Technology, Integer> done = new HashMap<>(progress);
        while (!next.isEmpty() && points > 0) {
            Technology technology = next.getFirst();
            int missing = cost(technology) - done.getOrDefault(technology, 0); // con una chispa puede ser negativo: lo que sobra se recupera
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
        return new Research(learned, next, done, sparks, points);
    }

    /** Ciencia que falta para conocer una tecnologia, contando las que van antes en el plan o hacen falta para ella. */
    private int missing(Technology technology) {
        List<Technology> path = plan.contains(technology) ? plan.subList(0, plan.indexOf(technology) + 1) : pathTo(technology);
        int points = path.stream().mapToInt(t -> cost(t) - progress.getOrDefault(t, 0)).sum();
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
                + (has(Technology.IRRIGATION) && works(improvement, Improvement.Kind.FARM) ? IRRIGATION_FOOD : 0)
                + (has(Technology.BONE_MEAL) && works(improvement, Improvement.Kind.FARM) ? BONE_MEAL_FOOD : 0)
                + (has(Technology.BREEDING) && works(improvement, Improvement.Kind.PASTURE) ? BREEDING_FOOD : 0);
    }

    /** Produccion de mas que da una casilla. */
    int production(Tile tile, Improvement improvement) {
        return (has(Technology.REDSTONE) && works(improvement, Improvement.Kind.MINE) ? REDSTONE_PRODUCTION : 0)
                + (has(Technology.BREEDING) && works(improvement, Improvement.Kind.PASTURE) ? BREEDING_PRODUCTION : 0)
                + (has(Technology.CARPENTRY) && tile.feature() == Feature.FOREST && tile.isPassable() ? CARPENTRY_PRODUCTION : 0);
    }

    private static boolean works(Improvement improvement, Improvement.Kind kind) {
        return improvement != null && improvement.kind() == kind && !improvement.pillaged();
    }

    /** Casillas de mas a las que ve una unidad. */
    int sight(UnitType type) {
        return (has(Technology.CARTOGRAPHY) ? CARTOGRAPHY_SIGHT : 0) + (has(Technology.CONDUITS) && type.sails ? CONDUITS_SIGHT : 0);
    }

    /** Puntos de movimiento con los que empieza cada turno una unidad. */
    int movement(UnitType type) {
        return type.movement + (has(Technology.CONDUITS) && type.sails ? CONDUITS_MOVEMENT : 0);
    }

    /** La armadura que saben hacer sus herreros, de 0 a {@link Unit#BEST_ARMOR}. */
    int armorStrength() {
        return Unit.ARMOR_STRENGTH[armor()];
    }

    int armor() {
        return has(Technology.NETHERITE) ? 3 : has(Technology.DIAMOND) ? 2 : has(Technology.ARMOR) ? 1 : 0;
    }

    /** Obras o sermones con los que sale una unidad de su ciudad. */
    int charges(UnitType type) {
        return type.charges() + (type == UnitType.BUILDER && has(Technology.BONE_MEAL) ? 1 : 0);
    }

    /** Ciencia de mas que da cada biblioteca. */
    int libraryScience() {
        return has(Technology.PRINTING) ? PRINTING_SCIENCE : 0;
    }

    /** Si sus ciudades se unen con caminos. */
    boolean opensRoads() {
        return has(Technology.TRAILS);
    }

    /** Si los caminos de sus ciudades llevan vias. */
    boolean laysRails() {
        return has(Technology.RAILWAYS);
    }

    /** Si conoce el mapa entero, hasta donde nadie ha puesto un pie. */
    boolean seesEverything() {
        return has(Technology.STAR_CHARTS);
    }

    /** Esmeraldas por cada punto de produccion que se compre. */
    int jobPrice() {
        return has(Technology.ENDER_CHESTS) ? CHEAP_JOB_PRICE : JOB_PRICE;
    }

    /** Si sus barcos pueden salir a mar abierto. */
    boolean crossesOceans() {
        return has(Technology.CARTOGRAPHY);
    }

    /** Vida de mas que recuperan por turno las unidades que descansan. */
    int healing() {
        return (has(Technology.CAMPFIRES) ? CAMPFIRES_HEALING : 0) + (has(Technology.BREWING) ? BREWING_HEALING : 0);
    }

    /** Las que hacen falta para tener estos proyectos y mejoras. */
    static List<Technology> behind(Collection<Project> projects, Collection<Improvement.Kind> kinds) {
        return Arrays.stream(Technology.values()).filter(t -> t.projects.stream().anyMatch(projects::contains)
                || t.improvements.stream().anyMatch(kinds::contains)).toList();
    }
}
