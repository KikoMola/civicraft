package io.github.kikomola.civicraft.core;

import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Las tecnologias de un jugador y lo que le aportan. Inmutable. */
public record Research(Study<Technology> study) {
    public static final Research NONE = knowing(List.of());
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

    /** Quien conoce estas tecnologias y, por tanto, las que hacen falta para llegar a ellas. */
    public static Research knowing(Collection<Technology> technologies) {
        return new Research(Study.knowing(technologies));
    }

    /**
     * Una investigacion guardada, puesta al dia con el arbol de ahora: a nadie le falta algo que hoy haga falta para lo que ya sabe.
     *
     * @param old si es de antes de que el arbol tuviera ocho edades. Entonces algunas cosas venian con otra tecnologia
     */
    public static Research resumed(Study<Technology> study, boolean old) {
        Set<Technology> known = study.known();
        Set<Technology> all = new HashSet<>(known);
        if (old && known.contains(Technology.WRITING)) {
            all.add(Technology.RITES);
        }
        if (old && known.contains(Technology.THE_END)) {
            all.addAll(List.of(Technology.STRONGHOLDS, Technology.ENDER_EYES));
        }
        return new Research(Study.resumed(all, study.plan(), study.progress(), study.sparks(), study.spare()));
    }

    public Set<Technology> known() {
        return study.known();
    }

    public boolean has(Technology technology) {
        return study.has(technology);
    }

    public boolean isSparked(Technology technology) {
        return study.isSparked(technology);
    }

    Research sparked(Technology technology) {
        return with(study.sparked(technology));
    }

    Research planning(Technology technology, boolean append) {
        return with(study.planning(technology, append));
    }

    Research advanced(int science) {
        return with(study.advanced(science));
    }

    private Research with(Study<Technology> next) {
        return next == study ? this : new Research(next);
    }

    /** Si hay algo que investigar y no se ha decidido el que. Lo del mar no a todos les hace falta. */
    public boolean isIdle() {
        return study.plan().isEmpty() && Arrays.stream(Technology.values()).anyMatch(technology -> !technology.isNaval() && !has(technology));
    }

    /** Si se sabe producir un proyecto. */
    public boolean allows(Project project) {
        return Technology.of(project) == null || has(Technology.of(project));
    }

    /** Si se sabe construir una mejora. Para repararla no hace falta. */
    public boolean allows(Improvement.Kind kind) {
        return Technology.of(kind) == null || has(Technology.of(kind));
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
