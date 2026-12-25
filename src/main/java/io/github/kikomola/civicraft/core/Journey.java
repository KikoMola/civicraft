package io.github.kikomola.civicraft.core;

import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Set;

/**
 * El camino mas corto de una unidad hasta una casilla, repartido en turnos con las mismas reglas que
 * {@link GameState#reachable}. Solo cuenta con lo que sabe su jugador.
 *
 * @param legs los pasos, sin la casilla de salida
 */
public record Journey(List<Leg> legs) {
    /**
     * @param cost lo que cuesta entrar en la casilla
     * @param turn turno en el que se llega, siendo 0 el actual
     * @param stop si puede quedarse en ella: no la ocupa otra unidad propia
     */
    public record Leg(int tile, int cost, int turn, boolean stop) {
    }

    /** Llegada a una casilla. @param spent movimiento gastado hasta ahi, contando el que se pierde al parar a descansar */
    private record Node(int tile, int spent, int turn, int left, int cost, Node previous) {
    }

    public Journey {
        legs = List.copyOf(legs);
    }

    /** @return {@code null} si no conoce ningun camino */
    public static Journey of(GameState view, Unit unit, int goal, BoardMap map, Faction faction) {
        Set<Integer> friends = new HashSet<>();
        Set<Integer> blocked = new HashSet<>();
        view.units().stream().filter(other -> other.id() != unit.id()).forEach(other -> (other.owner() == unit.owner() ? friends : blocked).add(other.tile()));
        view.cities().stream().filter(city -> city.owner() != unit.owner()).map(City::tile).forEach(blocked::add);
        Unit host = view.unitAt(goal);
        boolean boards = host != null && GameState.canBoard(unit, host);
        if (goal == unit.tile() || !boards && (friends.contains(goal) || blocked.contains(goal) || !view.fog().isExplored(goal) || !view.canEnter(unit, goal, map))) {
            return null;
        }
        if (unit.type().isAircraft()) {
            // De nido en nido, y de una vez.
            GameState.Step landing = view.reachable(unit, map, faction).get(goal);
            return landing == null ? null
                    : new Journey(landing.walk().stream().skip(1).map(step -> new Leg(step.tile(), 1, 0, step.tile() == goal)).toList());
        }
        int full = view.movement(unit);
        int[] best = new int[map.grid().tileCount()];
        Arrays.fill(best, Integer.MAX_VALUE);
        Ways ways = new Ways(view, unit, map, faction);
        PriorityQueue<Node> queue = new PriorityQueue<>((a, b) -> a.spent != b.spent ? a.spent - b.spent : a.tile - b.tile);
        best[unit.tile()] = 0;
        queue.add(new Node(unit.tile(), 0, 0, unit.movesLeft(), 0, null));
        while (!queue.isEmpty()) {
            Node here = queue.poll();
            if (here.tile == goal) {
                return trace(here, friends, goal);
            }
            if (here.spent > best[here.tile]) {
                continue;
            }
            ways.from(here.tile, (nb, cost) -> {
                boolean last = nb == goal;
                int toll = last && boards ? 1 : cost; // a una barca se sube con lo que quede
                if (!(last && boards) && (blocked.contains(nb) || !view.fog().isExplored(nb) || !view.canEnter(unit, nb, map))) {
                    return;
                }
                boolean crowded = !last && friends.contains(nb);
                Node next = here.left > 0 && (toll <= here.left || here.left == full) ? step(here, nb, toll, here.turn, here.left, 0) : null;
                if (next == null || crowded && next.left == 0) {
                    // Hay que parar antes de entrar, y donde este otra unidad propia no se puede.
                    if (friends.contains(here.tile) || here.left == full) {
                        return;
                    }
                    next = step(here, nb, toll, here.turn + 1, full, here.left + (view.isScorched(unit, here.tile, map) ? World.DETOUR : 0));
                    if (crowded && next.left == 0) {
                        return;
                    }
                }
                if (next.spent < best[nb]) {
                    best[nb] = next.spent;
                    queue.add(next);
                }
            });
        }
        return null;
    }

    private static Node step(Node here, int tile, int toll, int turn, int left, int wasted) {
        int paid = Math.min(toll, left);
        return new Node(tile, here.spent + wasted + paid, turn, left - paid, toll, here);
    }

    private static Journey trace(Node end, Set<Integer> friends, int goal) {
        LinkedList<Leg> legs = new LinkedList<>();
        for (Node node = end; node.previous != null; node = node.previous) {
            legs.addFirst(new Leg(node.tile, node.cost, node.turn, node.tile == goal || !friends.contains(node.tile)));
        }
        return new Journey(legs);
    }

    /** Turnos que faltan para llegar, siendo 0 que llega en este. */
    public int turns() {
        return legs.getLast().turn;
    }

    /** La primera casilla a la que llega este turno y en la que puede quedarse, o -1 si no le llega para ninguna. */
    int nextStop() {
        return legs.stream().filter(leg -> leg.turn == 0 && leg.stop).mapToInt(Leg::tile).findFirst().orElse(-1);
    }
}
