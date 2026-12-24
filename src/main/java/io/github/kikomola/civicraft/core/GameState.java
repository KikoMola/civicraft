package io.github.kikomola.civicraft.core;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.stream.Collectors;

/** Estado de la partida en un instante. Inmutable: cada accion devuelve un estado nuevo. */
public record GameState(int turn, List<Unit> units) {
    public GameState {
        units = List.copyOf(units);
    }

    public static GameState start(GameSetup setup, BoardMap map) {
        List<Integer> starts = StartPositions.choose(map, setup.players());
        List<Unit> units = new ArrayList<>();
        for (int player = 0; player < starts.size(); player++) {
            int home = starts.get(player);
            Faction faction = setup.players().get(player);
            units.add(new Unit(units.size(), UnitType.SETTLER, player, home, UnitType.SETTLER.movement));
            for (int d = 0; d < HexGrid.DIRECTIONS; d++) {
                int nb = map.grid().neighbor(home, d);
                if (nb >= 0 && map.tile(nb).isPassable() && units.stream().noneMatch(u -> u.tile() == nb)) {
                    units.add(new Unit(units.size(), faction.uniqueUnit, player, nb, faction.uniqueUnit.movement));
                    break;
                }
            }
        }
        return new GameState(1, units);
    }

    public Unit unit(int id) {
        for (Unit unit : units) {
            if (unit.id() == id) {
                return unit;
            }
        }
        return null;
    }

    public Unit unitAt(int tile) {
        for (Unit unit : units) {
            if (unit.tile() == tile) {
                return unit;
            }
        }
        return null;
    }

    /** Llegada a una casilla: puntos que quedarian y casilla desde la que se entra. */
    public record Step(int movesLeft, int from) {
    }

    /**
     * Casillas a las que puede llegar la unidad este turno y como. Una unidad
     * que no se ha movido siempre puede avanzar una casilla, por mucho que cueste.
     */
    public Map<Integer, Step> reachable(Unit unit, BoardMap map, Faction faction) {
        Set<Integer> occupied = units.stream().map(Unit::tile).collect(Collectors.toSet());
        Map<Integer, Step> best = new HashMap<>();
        PriorityQueue<int[]> queue = new PriorityQueue<>((a, b) -> b[1] - a[1]);
        best.put(unit.tile(), new Step(unit.movesLeft(), unit.tile()));
        queue.add(new int[] {unit.tile(), unit.movesLeft()});
        while (!queue.isEmpty()) {
            int[] entry = queue.poll();
            int tile = entry[0];
            int left = entry[1];
            if (left <= 0 || best.get(tile).movesLeft() > left) {
                continue;
            }
            boolean fresh = tile == unit.tile() && left == unit.type().movement;
            for (int d = 0; d < HexGrid.DIRECTIONS; d++) {
                int nb = map.grid().neighbor(tile, d);
                if (nb < 0 || !map.tile(nb).isPassable() || occupied.contains(nb)) {
                    continue;
                }
                int cost = faction.movementCost(map.tile(nb));
                if (cost > left && !fresh) {
                    continue;
                }
                int remaining = Math.max(0, left - cost);
                Step known = best.get(nb);
                if (known == null || remaining > known.movesLeft()) {
                    best.put(nb, new Step(remaining, tile));
                    queue.add(new int[] {nb, remaining});
                }
            }
        }
        best.remove(unit.tile());
        return best;
    }

    /** Casillas que se recorren hasta {@code destination}, incluidas la de salida y la de llegada. */
    public static List<Integer> path(Map<Integer, Step> reachable, int start, int destination) {
        List<Integer> path = new ArrayList<>();
        int tile = destination;
        path.add(tile);
        while (tile != start) {
            tile = reachable.get(tile).from();
            path.add(0, tile);
        }
        return path;
    }

    /** Mueve la unidad, o devuelve este mismo estado si el movimiento no es legal. */
    public GameState move(int unitId, int destination, int player, GameSetup setup, BoardMap map) {
        Unit unit = unit(unitId);
        if (unit == null || unit.owner() != player) {
            return this;
        }
        Step step = reachable(unit, map, setup.players().get(player)).get(destination);
        if (step == null) {
            return this;
        }
        int left = step.movesLeft();
        return new GameState(turn, units.stream().map(u -> u.id() == unitId ? u.movedTo(destination, left) : u).toList());
    }

    public GameState endTurn() {
        return new GameState(turn + 1, units.stream().map(Unit::refreshed).toList());
    }
}
