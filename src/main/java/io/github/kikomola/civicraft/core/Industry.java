package io.github.kikomola.civicraft.core;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Lo que una ciudad ha construido y lo que tiene en marcha.
 *
 * @param queue   trabajos por orden; solo avanza el primero
 * @param built   zonas y edificios terminados, con la casilla en la que estan
 * @param shelved avance de los trabajos retirados de la cola, por si se retoman
 * @param journey turnos que le faltan por llegar a la expedicion que salio de aqui; 0 si no hay ninguna de camino
 */
public record Industry(List<Job> queue, Map<Project, Integer> built, Map<Project, Integer> shelved, int journey) {
    /** Turnos que tarda en llegar una expedicion a la que nadie manda suministros. */
    public static final int JOURNEY = 10;
    public static final int QUEUE_LIMIT = 5;
    /** Lo que se ahorra una ciudad en tropas con armeria y en barcos de guerra con dique seco, en porcentaje. */
    public static final int ARMORY_SAVINGS = 20;
    public static final int DRY_DOCK_SAVINGS = 25;
    public static final Industry EMPTY = new Industry(List.of(), Map.of(), Map.of());

    /** @param tile casilla elegida para una zona, o -1 */
    public record Job(Project project, int tile, int progress) {
        Job advanced(int points) {
            return new Job(project, tile, progress + points);
        }
    }

    public Industry {
        queue = List.copyOf(queue);
        built = Map.copyOf(built);
        shelved = Map.copyOf(shelved);
    }

    public Industry(List<Job> queue, Map<Project, Integer> built, Map<Project, Integer> shelved) {
        this(queue, built, shelved, 0);
    }

    // --- La expedicion ---

    /** Si salio de aqui una expedicion que aun no ha llegado. */
    public boolean isTravelling() {
        return journey > 0;
    }

    /** Si la que salio de aqui ya ha llegado. */
    public boolean hasArrived() {
        return has(Project.EXPEDITION) && journey == 0;
    }

    /** Con la expedicion un turno mas cerca. */
    Industry nearing() {
        return new Industry(queue, built, shelved, Math.max(0, journey - 1));
    }

    /** Lo que encuentra quien toma la ciudad: ni trabajos a medias ni la expedicion, que se queda sin puerta por la que volver. */
    Industry seized() {
        Map<Project, Integer> left = new HashMap<>(built);
        left.remove(Project.EXPEDITION);
        return new Industry(List.of(), left, Map.of());
    }

    // --- Obras ---

    public boolean has(Project project) {
        return built.containsKey(project);
    }

    /** Cuantas maravillas tiene. */
    public int wonders() {
        return (int) built.keySet().stream().filter(Project::isWonder).count();
    }

    /** Lo que lleva hecho de un proyecto, este en la cola o apartado. */
    public int progress(Project project) {
        return queue.stream().filter(job -> job.project() == project).mapToInt(Job::progress).findFirst().orElse(shelved.getOrDefault(project, 0));
    }

    /** Sin nada de un proyecto que ya no podra terminar. */
    Industry without(Project project) {
        Map<Project, Integer> rest = new HashMap<>(shelved);
        rest.remove(project);
        return new Industry(queue.stream().filter(job -> job.project() != project).toList(), built, rest, journey);
    }

    /** Cuantos niveles tiene de un edificio o una zona, contando desde el primero; 0 si no tiene ninguno. */
    public int level(Project first) {
        int level = 0;
        for (Project project = first; project != null && has(project); project = project.next()) {
            level++;
        }
        return level;
    }

    /** Lo que le cuesta aqui un proyecto a un pueblo con esa cultura. */
    public int cost(Project project, Culture culture) {
        int savings = project.kind != Project.Kind.UNIT ? 0
                : project.zone() == Project.CAMP && has(Project.ARMORY) ? ARMORY_SAVINGS
                : project.zone() == Project.SHIPYARD && has(Project.DRY_DOCK) ? DRY_DOCK_SAVINGS : 0;
        int full = project.cost * (100 - savings - culture.savings(project));
        return Math.ceilDiv(full, culture.halves(project) ? 200 : 100);
    }

    /** Lo que le falta a un trabajo. */
    public int remaining(Job job, Culture culture) {
        return Math.max(0, cost(job.project(), culture) - job.progress());
    }

    public boolean isQueued(Project project) {
        return queue.stream().anyMatch(job -> job.project() == project);
    }

    /** Casilla de una zona, terminada o en obras, o -1. */
    public int siteOf(Project zone) {
        return built.getOrDefault(zone,
                queue.stream().filter(job -> job.project() == zone).map(Job::tile).findFirst().orElse(-1));
    }

    /** Si una casilla esta reservada para una zona. */
    public boolean isZone(int tile) {
        return built.containsValue(tile)
                || queue.stream().anyMatch(job -> job.project().kind == Project.Kind.ZONE && job.tile() == tile);
    }

    Industry with(List<Job> newQueue) {
        return new Industry(newQueue, built, shelved, journey);
    }

    Industry add(Project project, int tile) {
        List<Job> jobs = new ArrayList<>(queue);
        jobs.add(new Job(project, tile, shelved.getOrDefault(project, 0)));
        Map<Project, Integer> rest = new HashMap<>(shelved);
        rest.remove(project);
        return new Industry(jobs, built, rest, journey);
    }

    Industry remove(int index) {
        List<Job> jobs = new ArrayList<>(queue);
        Job job = jobs.remove(index);
        Map<Project, Integer> saved = new HashMap<>(shelved);
        if (job.progress() > 0) {
            saved.merge(job.project(), job.progress(), Math::max);
        }
        return new Industry(jobs, built, saved, journey);
    }

    /** Adelanta un puesto un trabajo de la cola. */
    Industry promote(int index) {
        List<Job> jobs = new ArrayList<>(queue);
        jobs.add(index - 1, jobs.remove(index));
        return with(jobs);
    }

    /** Avanza el primer trabajo, sin pasarse. */
    Industry advanced(int points, Culture culture) {
        List<Job> jobs = new ArrayList<>(queue);
        jobs.set(0, jobs.getFirst().advanced(Math.min(points, remaining(jobs.getFirst(), culture))));
        return with(jobs);
    }

    /** Quita el primer trabajo, ya terminado, y pasa al siguiente lo que ha sobrado. */
    Industry finishFirst(int leftover, Culture culture) {
        List<Job> jobs = new ArrayList<>(queue);
        jobs.removeFirst();
        return jobs.isEmpty() ? with(jobs) : with(jobs).advanced(leftover, culture);
    }

    Industry build(Project project, int tile) {
        Map<Project, Integer> next = new HashMap<>(built);
        next.put(project, tile);
        return new Industry(queue, next, shelved, project == Project.EXPEDITION ? JOURNEY : journey);
    }

    /** Sin un edificio ni los niveles que tenia encima. Si se estaba mejorando, eso se aparta con lo avanzado. */
    Industry demolish(Project project) {
        Industry left = project.next() == null ? this : demolish(project.next());
        for (int i = left.queue.size() - 1; i >= 0; i--) {
            left = left.queue.get(i).project().previous() == project ? left.remove(i) : left;
        }
        Map<Project, Integer> next = new HashMap<>(left.built);
        next.remove(project);
        return new Industry(left.queue, next, left.shelved, project == Project.EXPEDITION ? 0 : left.journey);
    }
}
