package io.github.kikomola.civicraft.core;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.stream.Collectors;

/** Estado de la partida en un instante. Inmutable: cada accion devuelve un estado nuevo. */
public record GameState(int turn, List<Unit> units, List<City> cities) {
    /** Distancia minima entre dos ciudades. */
    public static final int CITY_SPACING = 4;
    /** Lo mas lejos de su centro que puede llegar el territorio de una ciudad. */
    public static final int CITY_REACH = 3;

    public GameState {
        units = List.copyOf(units);
        cities = List.copyOf(cities);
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
        return new GameState(1, units, List.of());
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

    public City cityAt(int tile) {
        for (City city : cities) {
            if (city.tile() == tile) {
                return city;
            }
        }
        return null;
    }

    /** Casilla tal y como esta ahora: donde hay una ciudad ya no queda vegetacion. */
    public Tile tile(int index, BoardMap map) {
        return cityAt(index) == null ? map.tile(index) : map.tile(index).cleared();
    }

    /** Ciudad a la que pertenece una casilla, o {@code null} si es tierra de nadie. */
    public City territoryOf(int tile) {
        for (City city : cities) {
            if (city.territory().contains(tile)) {
                return city;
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
        cities.stream().filter(c -> c.owner() != unit.owner()).map(City::tile).forEach(occupied::add);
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
                int cost = faction.movementCost(tile(nb, map));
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
        return new GameState(turn, units.stream().map(u -> u.id() == unitId ? u.movedTo(destination, left) : u).toList(),
                cities);
    }

    /** Da una orden a la unidad, o devuelve este mismo estado si es ajena. */
    public GameState order(int unitId, Order order, int player) {
        Unit unit = unit(unitId);
        if (unit == null || unit.owner() != player || unit.order() == order) {
            return this;
        }
        return new GameState(turn, units.stream().map(u -> u.id() == unitId ? u.with(order) : u).toList(), cities);
    }

    /** Unidades de un jugador que esperan ordenes. */
    public List<Unit> idleUnits(int player) {
        return units.stream().filter(u -> u.owner() == player && u.needsOrders()).toList();
    }

    // --- Ciudades ---

    /** Que impide a este colono fundar en su casilla, o {@code null} si puede. */
    public FoundingProblem foundingProblem(Unit settler, BoardMap map) {
        if (cities.stream().anyMatch(c -> map.grid().distance(c.tile(), settler.tile()) < CITY_SPACING)) {
            return FoundingProblem.TOO_CLOSE;
        }
        City landlord = territoryOf(settler.tile());
        if (landlord != null && landlord.owner() != settler.owner()) {
            return FoundingProblem.FOREIGN_LAND;
        }
        return settler.movesLeft() <= 0 ? FoundingProblem.NO_MOVES : null;
    }

    /** Convierte al colono en una ciudad, o devuelve este mismo estado si no es legal. */
    public GameState foundCity(int unitId, int player, GameSetup setup, BoardMap map) {
        Unit settler = unit(unitId);
        if (settler == null || settler.owner() != player || settler.type() != UnitType.SETTLER
                || foundingProblem(settler, map) != null) {
            return this;
        }
        List<Integer> territory = new ArrayList<>();
        territory.add(settler.tile());
        for (int d = 0; d < HexGrid.DIRECTIONS; d++) {
            int nb = map.grid().neighbor(settler.tile(), d);
            if (canClaim(nb, map)) {
                territory.add(nb);
            }
        }
        Faction faction = setup.players().get(player);
        int name = (int) cities.stream().filter(c -> setup.players().get(c.owner()) == faction).count();
        List<City> grown = new ArrayList<>();
        // Si se funda en tierra de otra ciudad propia, esa casilla cambia de manos.
        for (City city : cities) {
            grown.add(new City(city.owner(), city.name(), city.tile(), city.population(), city.food(),
                    city.territory().stream().filter(t -> t != settler.tile()).toList()));
        }
        grown.add(new City(player, name, settler.tile(), 1, 0, territory));
        return new GameState(turn, units.stream().filter(u -> u.id() != unitId).toList(), grown);
    }

    private boolean canClaim(int tile, BoardMap map) {
        return tile >= 0 && map.tile(tile).terrain() != Terrain.POLAR_ICE && territoryOf(tile) == null;
    }

    public GameState endTurn(GameSetup setup, BoardMap map) {
        GameState next = new GameState(turn + 1, units.stream().map(Unit::refreshed).toList(), cities);
        for (int i = 0; i < cities.size(); i++) {
            // De una en una: dos ciudades no pueden anexionar la misma casilla en el mismo turno.
            List<City> updated = new ArrayList<>(next.cities);
            updated.set(i, next.fed(next.cities.get(i), setup, map));
            next = new GameState(next.turn, next.units, updated);
        }
        return next;
    }

    /** La ciudad tras comer un turno. Al crecer suma un habitante y una casilla. */
    private City fed(City city, GameSetup setup, BoardMap map) {
        Faction faction = setup.players().get(city.owner());
        int food = city.food() + city.surplus(map, faction);
        if (food < city.foodToGrow()) {
            return new City(city.owner(), city.name(), city.tile(), city.population(), food, city.territory());
        }
        List<Integer> territory = new ArrayList<>(city.territory());
        int claim = nextClaim(city, faction, map);
        if (claim >= 0) {
            territory.add(claim);
        }
        return new City(city.owner(), city.name(), city.tile(), city.population() + 1, food - city.foodToGrow(), territory);
    }

    /** Mejor casilla libre pegada al territorio: antes las cercanas y, entre ellas, las que mas comida dan. */
    private int nextClaim(City city, Faction faction, BoardMap map) {
        int best = -1;
        int bestScore = Integer.MIN_VALUE;
        for (int owned : city.territory()) {
            for (int d = 0; d < HexGrid.DIRECTIONS; d++) {
                int nb = map.grid().neighbor(owned, d);
                if (!canClaim(nb, map)) {
                    continue;
                }
                int distance = map.grid().distance(city.tile(), nb);
                int score = faction.food(map.tile(nb)) - 100 * distance;
                if (distance <= CITY_REACH && (score > bestScore || score == bestScore && nb < best)) {
                    best = nb;
                    bestScore = score;
                }
            }
        }
        return best;
    }
}
