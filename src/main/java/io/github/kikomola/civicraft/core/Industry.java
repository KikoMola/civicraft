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
 */
public record Industry(List<Job> queue, Map<Project, Integer> built, Map<Project, Integer> shelved) {
    public static final int QUEUE_LIMIT = 5;
    public static final Industry EMPTY = new Industry(List.of(), Map.of(), Map.of());

    /** @param tile casilla elegida para una zona, o -1 */
    public record Job(Project project, int tile, int progress) {
        public int remaining() {
            return project.cost - progress;
        }

        Job advanced(int points) {
            return new Job(project, tile, Math.min(project.cost, progress + points));
        }
    }

    public Industry {
        queue = List.copyOf(queue);
        built = Map.copyOf(built);
        shelved = Map.copyOf(shelved);
    }

    public boolean has(Project project) {
        return built.containsKey(project);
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
        return new Industry(newQueue, built, shelved);
    }

    Industry add(Project project, int tile) {
        List<Job> jobs = new ArrayList<>(queue);
        jobs.add(new Job(project, tile, shelved.getOrDefault(project, 0)));
        Map<Project, Integer> rest = new HashMap<>(shelved);
        rest.remove(project);
        return new Industry(jobs, built, rest);
    }

    Industry remove(int index) {
        List<Job> jobs = new ArrayList<>(queue);
        Job job = jobs.remove(index);
        Map<Project, Integer> saved = new HashMap<>(shelved);
        if (job.progress() > 0) {
            saved.merge(job.project(), job.progress(), Math::max);
        }
        return new Industry(jobs, built, saved);
    }

    /** Adelanta un puesto un trabajo de la cola. */
    Industry promote(int index) {
        List<Job> jobs = new ArrayList<>(queue);
        jobs.add(index - 1, jobs.remove(index));
        return with(jobs);
    }

    /** Quita el primer trabajo, ya terminado, y pasa al siguiente lo que ha sobrado. */
    Industry finishFirst(int leftover) {
        List<Job> jobs = new ArrayList<>(queue);
        jobs.removeFirst();
        if (!jobs.isEmpty()) {
            jobs.set(0, jobs.getFirst().advanced(leftover));
        }
        return with(jobs);
    }

    Industry build(Project project, int tile) {
        Map<Project, Integer> next = new HashMap<>(built);
        next.put(project, tile);
        return new Industry(queue, next, shelved);
    }

    Industry demolish(Project project) {
        Map<Project, Integer> next = new HashMap<>(built);
        next.remove(project);
        return new Industry(queue, next, shelved);
    }
}
