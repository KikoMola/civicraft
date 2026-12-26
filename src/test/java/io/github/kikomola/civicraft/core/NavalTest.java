package io.github.kikomola.civicraft.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

class NavalTest {
    private static final HexGrid GRID = new HexGrid(16, 11);
    private static final GameSetup SETUP =
            new GameSetup(MapSize.TINY, MapShape.PANGAEA, 0, List.of(Faction.SIROCCO, Faction.BLIZZARD));
    private static final Tile GRASS = new Tile(Terrain.GRASSLAND, Relief.FLAT, Feature.NONE);
    private static final Tile SHALLOWS = new Tile(Terrain.COAST, Relief.FLAT, Feature.NONE);
    private static final Tile DEEP = new Tile(Terrain.OCEAN, Relief.FLAT, Feature.NONE);
    /** Dos orillas en la misma fila: tierra hasta la 4, costa en 5 y 6, oceano de 7 a 9, costa en la 10 y tierra desde la 11. */
    private static final BoardMap MAP = map(Map.of());

    private static final Research SAILOR = Research.knowing(List.of(Technology.FISHING));
    private static final Research NAVIGATOR = Research.knowing(List.of(Technology.FISHING, Technology.CARTOGRAPHY));

    private static int at(int col) {
        return GRID.index(col, 5);
    }

    private static BoardMap map(Map<Integer, Tile> changes) {
        Tile[] tiles = new Tile[GRID.tileCount()];
        for (int i = 0; i < tiles.length; i++) {
            int col = GRID.col(i);
            tiles[i] = col == 5 || col == 6 || col == 10 ? SHALLOWS : col >= 7 && col <= 9 ? DEEP : GRASS;
        }
        changes.forEach((tile, value) -> tiles[tile] = value);
        return new BoardMap(GRID, tiles, 0);
    }

    private static Unit unit(int id, UnitType type, int owner, int tile) {
        return new Unit(id, type, owner, tile, type.movement);
    }

    private static City city(int owner, int tile, int population, Map<Project, Integer> built, Improvement... improvements) {
        List<Integer> land = new ArrayList<>(List.of(tile));
        for (int d = 0; d < HexGrid.DIRECTIONS; d++) {
            land.add(GRID.neighbor(tile, d));
        }
        return new City(owner, 0, tile, population, 0, land, new Industry(List.of(), built, Map.of()), owner, City.MAX_HEALTH, 0,
                List.of(improvements), 0, Faith.NONE);
    }

    private static GameState state(Research research, List<City> cities, Unit... units) {
        return new GameState(1, List.of(units), cities, 0, List.of(research, Research.NONE));
    }

    private static GameState state(Research research, Unit... units) {
        return state(research, List.of(), units);
    }

    private static GameState turn(GameState state) {
        return state.endTurn(SETUP, MAP);
    }

    @Test
    void boatsNeedCartographyToCrossTheOcean() {
        Unit boat = unit(0, UnitType.BOAT, 0, at(5));
        var coastal = state(SAILOR, boat).reachable(boat, MAP, Faction.SIROCCO);
        assertTrue(coastal.containsKey(at(6)));
        assertTrue(coastal.keySet().stream().allMatch(tile -> MAP.tile(tile).terrain() == Terrain.COAST));
        var open = state(NAVIGATOR, boat).reachable(boat, MAP, Faction.SIROCCO);
        assertTrue(open.containsKey(at(9)));
        assertEquals(UnitType.BOAT.movement - 4, open.get(at(9)).movesLeft(), "navegar cuesta 1 por casilla");
        assertFalse(open.containsKey(at(4)), "en tierra no entra");
    }

    @Test
    void shipsStayOutOfSeaIceButEnterTheirOwnPorts() {
        BoardMap icy = map(Map.of(at(6), new Tile(Terrain.COAST, Relief.FLAT, Feature.SEA_ICE)));
        Unit boat = unit(0, UnitType.BOAT, 0, at(5));
        assertFalse(state(SAILOR, boat).reachable(boat, icy, Faction.SIROCCO).containsKey(at(6)));
        assertTrue(state(SAILOR, List.of(city(0, at(4), 1, Map.of())), boat).reachable(boat, MAP, Faction.SIROCCO).containsKey(at(4)));
        assertFalse(state(SAILOR, List.of(city(1, at(4), 1, Map.of())), boat).reachable(boat, MAP, Faction.SIROCCO).containsKey(at(4)));
    }

    @Test
    void aPassengerBoardsSailsAndLands() {
        GameState shore = state(NAVIGATOR, unit(0, UnitType.SETTLER, 0, at(4)), unit(1, UnitType.BOAT, 0, at(5)));
        GameState aboard = shore.move(0, at(5), 0, SETUP, MAP);
        assertNull(aboard.unit(0), "ya no esta en el tablero");
        assertEquals(UnitType.SETTLER, aboard.unit(1).cargo().type());
        assertEquals(1, aboard.carrier(0).id());
        assertEquals(UnitType.BOAT.movement, aboard.unit(1).movesLeft(), "la barca aun puede zarpar");
        assertTrue(aboard.landings(aboard.unit(1), MAP).isEmpty(), "quien acaba de subir no baja");

        GameState crossed = aboard.move(1, at(9), 0, SETUP, MAP);
        assertEquals(at(9), crossed.unit(1).cargo().tile());
        crossed = turn(crossed).move(1, at(10), 0, SETUP, MAP);
        assertTrue(crossed.landings(crossed.unit(1), MAP).contains(at(11)));
        GameState landed = crossed.move(1, at(11), 0, SETUP, MAP);
        assertEquals(at(11), landed.unit(0).tile());
        assertEquals(0, landed.unit(0).movesLeft(), "desembarcar gasta su turno");
        assertNull(landed.unit(1).cargo());
        assertEquals(at(10), landed.unit(1).tile());
        assertEquals(crossed.unit(1).movesLeft() - 1, landed.unit(1).movesLeft());
        assertNotNull(turn(landed).foundCity(0, 0, SETUP, MAP).cityAt(at(11)));
    }

    @Test
    void oneBoatCarriesOneLandUnit() {
        GameState state = state(NAVIGATOR, unit(0, UnitType.SETTLER, 0, at(4)), unit(1, UnitType.BOAT, 0, at(5)),
                unit(2, UnitType.MILITIA, 0, at(3)), unit(3, UnitType.GHAST, 0, GRID.index(4, 4)), unit(4, UnitType.MILITIA, 1, GRID.index(4, 6)));
        assertFalse(state.reachable(state.unit(3), MAP, Faction.SIROCCO).containsKey(at(5)), "un ghast no cabe");
        assertFalse(state.reachable(state.unit(4), MAP, Faction.BLIZZARD).containsKey(at(5)), "no es su barca");
        GameState full = state.move(0, at(5), 0, SETUP, MAP);
        GameState near = full.move(2, at(4), 0, SETUP, MAP);
        assertFalse(turn(near).reachable(turn(near).unit(2), MAP, Faction.SIROCCO).containsKey(at(5)), "va llena");
    }

    @Test
    void theMatchBoardsAndLandsToo() {
        Board board = new Board(SETUP, MAP, new TerrainShape(MAP));
        Match match = Match.resume(board,
                state(NAVIGATOR, unit(0, UnitType.MILITIA, 0, at(3)), unit(1, UnitType.BOAT, 0, at(5))), List.of(), null);
        match = match.move(0, at(5), 0);
        assertEquals(0, match.state().unit(1).cargo().id());
        match = match.endTurn().match();
        Match landed = match.move(1, at(4), 0);
        assertEquals(at(4), landed.state().unit(0).tile());
        assertSame(match, match.move(1, at(2), 0), "demasiado lejos");
    }

    /** Una barca propia pegada a la orilla de enfrente, con un pasajero listo para bajar. */
    private static Unit loaded(UnitType passenger) {
        Unit raider = unit(0, passenger, 0, at(10));
        return new Unit(1, UnitType.BOAT, 0, at(10), UnitType.BOAT.movement, Order.NONE, Unit.MAX_HEALTH, 0, raider, 0, false, false, false, -1, 0, false);
    }

    @Test
    void troopsRaidTheShoreFromTheirBoat() {
        Unit weak = unit(2, UnitType.MILITIA, 1, at(11)).hurt(95);
        GameState state = state(NAVIGATOR, loaded(UnitType.IRON_GOLEM), weak);
        assertFalse(state.landings(state.unit(1), MAP).contains(at(11)), "la orilla esta ocupada");
        Strike strike = state.strike(state.unit(1), at(11), SETUP, MAP);
        assertTrue(strike.targetFalls() && strike.advances());
        GameState won = state.apply(strike);
        assertEquals(at(11), won.unit(0).tile(), "salta a tierra");
        assertEquals(0, won.unit(0).movesLeft());
        assertNull(won.unit(1).cargo());
        assertNull(won.unit(2));

        GameState even = state(NAVIGATOR, loaded(UnitType.MILITIA), unit(2, UnitType.MILITIA, 1, at(11)));
        Strike surf = even.strike(even.unit(1), at(11), SETUP, MAP);
        GameState ashore = state(NAVIGATOR, unit(0, UnitType.MILITIA, 0, at(12)), unit(2, UnitType.MILITIA, 1, at(11)));
        assertTrue(surf.dealt() < ashore.strike(ashore.unit(0), at(11), SETUP, MAP).dealt(), "con el agua por la cintura se pega menos");
        GameState after = even.apply(surf);
        assertEquals(Unit.MAX_HEALTH - surf.taken(), after.unit(1).cargo().health(), "el golpe se lo lleva el pasajero");
        assertEquals(Unit.MAX_HEALTH, after.unit(1).health());
        assertNull(after.strike(after.unit(1), at(11), SETUP, MAP), "una vez por turno");
    }

    @Test
    void raidersMayDieAndTheirBoatFloats() {
        Unit boat = loaded(UnitType.MILITIA);
        boat = boat.carrying(boat.cargo().hurt(95));
        GameState state = turn(state(NAVIGATOR, boat, unit(2, UnitType.IRON_GOLEM, 1, at(11))));
        Strike strike = state.strike(state.unit(1), at(11), SETUP, MAP);
        assertTrue(strike.attackerFalls());
        GameState after = state.apply(strike);
        assertNotNull(after.unit(1));
        assertNull(after.unit(1).cargo());
        assertNull(after.unit(0));
    }

    @Test
    void whoeverIsTakenInARaidGoesAboard() {
        GameState state = state(NAVIGATOR, loaded(UnitType.LLAMA), unit(2, UnitType.SETTLER, 1, at(11)));
        GameState after = state.apply(state.strike(state.unit(1), at(11), SETUP, MAP));
        assertEquals(at(11), after.unit(0).tile());
        assertEquals(2, after.unit(1).cargo().id());
        assertEquals(0, after.unit(1).cargo().owner());
        assertEquals(2, after.units().size());

        GameState guarded = state(NAVIGATOR, loaded(UnitType.LLAMA), unit(2, UnitType.MILITIA, 1, at(11)));
        assertNull(guarded.strike(guarded.unit(1), at(11), SETUP, MAP), "a bordo no se dispara");
    }

    @Test
    void raidersTakeCitiesWithoutDefenses() {
        City broken = city(1, at(11), 3, Map.of()).hurt(City.MAX_HEALTH - 1);
        GameState state = state(NAVIGATOR, List.of(broken), loaded(UnitType.IRON_GOLEM));
        Strike strike = state.strike(state.unit(1), at(11), SETUP, MAP);
        assertTrue(strike.captured());
        GameState after = state.apply(strike);
        assertEquals(0, after.cityAt(at(11)).owner());
        assertEquals(at(11), after.unit(0).tile());
        GameState far = state(NAVIGATOR, List.of(broken), loaded(UnitType.IRON_GOLEM).movedTo(at(10), 0));
        assertNull(far.strike(far.unit(1), at(11), SETUP, MAP), "la barca ya no se mueve");
    }

    @Test
    void sinkingOrCapturingABoatIncludesItsCargo() {
        Unit loaded = unit(1, UnitType.BOAT, 0, at(6)).carrying(unit(0, UnitType.SETTLER, 0, at(6)));
        GameState state = state(NAVIGATOR, loaded, unit(2, UnitType.GUARDIAN, 1, at(5)), unit(3, UnitType.GHAST, 1, GRID.index(6, 4)));
        Strike capture = state.strike(state.unit(2), at(6), SETUP, MAP);
        assertTrue(capture.captured());
        Unit prize = state.apply(capture).unit(1);
        assertEquals(1, prize.owner());
        assertEquals(1, prize.cargo().owner());

        Strike bomb = state.strike(state.unit(3), at(6), SETUP, MAP);
        assertFalse(bomb.captured(), "desde el aire no se captura");
        GameState hit = turn(state.apply(bomb));
        GameState sunk = hit.apply(hit.strike(hit.unit(3), at(6), SETUP, MAP));
        assertNull(sunk.unit(1));
        assertNull(sunk.carrier(0));
    }

    @Test
    void civiliansAreOnlyCapturedByWhoCanReachThem() {
        GameState state = state(NAVIGATOR, unit(0, UnitType.GUARDIAN, 0, at(5)), unit(1, UnitType.SETTLER, 1, at(4)),
                unit(2, UnitType.MILITIA, 0, GRID.index(4, 4)), unit(3, UnitType.BOAT, 1, GRID.index(5, 4)));
        Strike shot = state.strike(state.unit(0), at(4), SETUP, MAP);
        assertFalse(shot.captured());
        assertTrue(shot.dealt() > 50 && shot.taken() == 0);
        Strike stab = state.strike(state.unit(2), GRID.index(5, 4), SETUP, MAP);
        assertFalse(stab.captured(), "la barca esta en el agua");
        assertFalse(stab.advances());
        assertTrue(state.strike(state.unit(2), at(4), SETUP, MAP).captured());
    }

    @Test
    void shipsComeOutOfPortsIntoTheWater() {
        City port = city(0, at(4), 1, Map.of());
        GameState state = state(NAVIGATOR, List.of(port));
        assertNull(state.problem(port, Project.BOAT, MAP));
        assertEquals(ProjectProblem.MISSING_TECHNOLOGY, state(SAILOR, List.of(port)).problem(port, Project.GUARDIAN, MAP));
        City inland = city(0, at(2), 1, Map.of());
        assertEquals(ProjectProblem.NO_WATER, state.problem(inland, Project.BOAT, MAP));
        BoardMap lake = map(Map.of(at(1), new Tile(Terrain.LAKE, Relief.FLAT, Feature.NONE)));
        assertNull(state.problem(inland, Project.BOAT, lake));
        assertEquals(ProjectProblem.NO_WATER, state.problem(inland, Project.DOLPHIN, lake), "un lago no es el mar");

        GameState next = state.enqueue(at(4), Project.BOAT, -1, 0, MAP);
        while (next.units().isEmpty()) {
            next = turn(next);
        }
        assertEquals(Terrain.COAST, MAP.tile(next.units().getFirst().tile()).terrain());
        assertEquals(1, GRID.distance(at(4), next.units().getFirst().tile()));
    }

    /** Una ciudad de interior a la que el territorio le llega hasta la costa. */
    private static City upland(Map<Project, Integer> built) {
        City city = city(0, at(2), 3, built);
        for (int col = 4; col <= 7; col++) {
            city = city.with(at(col), 0);
        }
        return city;
    }

    @Test
    void harborsOpenTheSeaToInlandCities() {
        City city = upland(Map.of());
        GameState state = state(SAILOR, List.of(city));
        assertEquals(ProjectProblem.NO_WATER, state.problem(city, Project.BOAT, MAP));
        assertEquals(List.of(at(5)), city.zoneSites(Project.HARBOR, MAP), "en la costa, pegado a tierra");
        assertTrue(city.zoneSites(Project.CAMP, MAP).contains(at(4)));
        assertFalse(city.zoneSites(Project.CAMP, MAP).contains(at(5)));
        assertSame(state, state.enqueue(at(2), Project.HARBOR, at(4), 0, MAP));

        City port = upland(Map.of(Project.HARBOR, at(5)));
        assertEquals(city.surplus(MAP, Nation.of(Faction.SIROCCO, SAILOR), 0) + 2, port.surplus(MAP, Nation.of(Faction.SIROCCO, SAILOR), 0));
        GameState open = state(SAILOR, List.of(port));
        assertNull(open.problem(port, Project.BOAT, MAP));
        assertNull(open.problem(port, Project.DOLPHIN, MAP));
        GameState next = open.enqueue(at(2), Project.BOAT, -1, 0, MAP);
        for (int i = 0; i < 30 && next.units().isEmpty(); i++) {
            next = turn(next);
        }
        assertEquals(at(5), next.units().getFirst().tile(), "sale por el muelle");
    }

    @Test
    void inlandCitiesWithoutCoastCannotHaveAHarbor() {
        City city = city(0, at(2), 1, Map.of());
        assertEquals(ProjectProblem.NO_COAST, state(SAILOR, List.of(city)).problem(city, Project.HARBOR, MAP));
    }

    @Test
    void warshipsNeedAShipyard() {
        Research carpenter = Research.knowing(List.of(Technology.FISHING, Technology.CARPENTRY));
        City bare = city(0, at(4), 1, Map.of());
        assertEquals(ProjectProblem.MISSING_REQUIREMENT, state(carpenter, List.of(bare)).problem(bare, Project.GUARDIAN, MAP));
        assertNull(state(carpenter, List.of(bare)).problem(bare, Project.SHIPYARD, MAP));
        City yard = upland(Map.of(Project.SHIPYARD, at(5)));
        assertNull(state(carpenter, List.of(yard)).problem(yard, Project.GUARDIAN, MAP));
        City harbor = upland(Map.of(Project.HARBOR, at(5)));
        assertEquals(ProjectProblem.MISSING_REQUIREMENT, state(carpenter, List.of(harbor)).problem(harbor, Project.GUARDIAN, MAP));
    }

    @Test
    void heavyShipsNeedPrismarine() {
        BoardMap map = map(Map.of(at(5), SHALLOWS.with(Resource.PRISMARINE)));
        Research master = Research.knowing(List.of(Technology.values()));
        City bare = city(0, at(4), 1, Map.of(Project.SHIPYARD, GRID.neighbor(at(4), 1)));
        assertEquals(ProjectProblem.MISSING_RESOURCE, state(master, List.of(bare)).problem(bare, Project.ELDER_GUARDIAN, map));
        City rich = city(0, at(4), 1, Map.of(Project.SHIPYARD, GRID.neighbor(at(4), 1)), new Improvement(at(5), Improvement.Kind.PLATFORM, false));
        assertNull(state(master, List.of(rich)).problem(rich, Project.ELDER_GUARDIAN, map));
        assertEquals(1, state(master, List.of(rich)).production(at(5), map));
    }

    @Test
    void buildersRaisePlatformsFromABoat() {
        BoardMap map = map(Map.of(at(5), SHALLOWS.with(Resource.FISH)));
        Unit boat = unit(1, UnitType.BOAT, 0, at(5));
        City port = city(0, at(4), 1, Map.of());
        GameState state = state(SAILOR, List.of(port), boat.carrying(unit(0, UnitType.BUILDER, 0, at(5))));
        assertEquals(Task.Problem.NO_MOVES, state.task(state.unit(1), map, Faction.SIROCCO).problem(), "acaba de subir");
        assertTrue(state.worksites(0, map, Faction.SIROCCO).contains(at(5)));
        state = state.endTurn(SETUP, map);
        int before = state.food(at(5), map, Faction.SIROCCO);
        GameState built = state.work(1, 0, SETUP, map);
        assertEquals(Improvement.Kind.PLATFORM, built.improvementAt(at(5)).kind());
        assertEquals(before + 1, built.food(at(5), map, Faction.SIROCCO));
        assertEquals(2, built.unit(1).cargo().charges());
        assertEquals(0, built.unit(1).movesLeft());

        assertNull(state(SAILOR, List.of(port), boat).task(boat, map, Faction.SIROCCO), "sin constructor no hay obra");
        Unit elsewhere = unit(1, UnitType.BOAT, 0, at(6)).carrying(unit(0, UnitType.BUILDER, 0, at(6)));
        assertNull(state(SAILOR, elsewhere).task(elsewhere, map, Faction.SIROCCO), "en mar abierto no hay nada que mejorar");
    }

    @Test
    void theLastJobLeavesTheBoatEmpty() {
        BoardMap map = map(Map.of(at(5), SHALLOWS.with(Resource.FISH)));
        Unit builder = new Unit(0, UnitType.BUILDER, 0, at(5), 2, Order.NONE, Unit.MAX_HEALTH, 1, null);
        Unit boat = new Unit(1, UnitType.BOAT, 0, at(5), 4, Order.NONE, Unit.MAX_HEALTH, 0, builder);
        GameState built = state(SAILOR, List.of(city(0, at(4), 1, Map.of())), boat).work(1, 0, SETUP, map);
        assertNotNull(built.improvementAt(at(5)));
        assertNull(built.unit(1).cargo());
    }

    @Test
    void warshipsPlunderPlatforms() {
        BoardMap map = map(Map.of(at(5), SHALLOWS.with(Resource.FISH)));
        City port = city(1, at(4), 1, Map.of(), new Improvement(at(5), Improvement.Kind.PLATFORM, false));
        GameState state = state(NAVIGATOR, List.of(port), unit(0, UnitType.GUARDIAN, 0, at(5)));
        assertTrue(state.work(0, 0, SETUP, map).improvementAt(at(5)).pillaged());
    }

    @Test
    void elderGuardiansTireTheCityTheyAttack() {
        City port = city(1, at(4), 3, Map.of());
        GameState state = state(NAVIGATOR, List.of(port), unit(0, UnitType.ELDER_GUARDIAN, 0, at(7)));
        int full = port.production(MAP, Nation.of(Faction.BLIZZARD, Research.NONE));
        Strike strike = state.strike(state.unit(0), at(4), SETUP, MAP);
        assertEquals(at(7), strike.from(), "llega desde tres casillas");
        assertEquals(0, strike.taken());
        GameState hit = state.apply(strike);
        City tired = hit.cityAt(at(4));
        assertEquals(City.FATIGUE_TURNS, tired.fatigue());
        assertEquals(Math.ceilDiv(full, 2), tired.production(MAP, Nation.of(Faction.BLIZZARD, Research.NONE)));
        int half = Math.ceilDiv(full, 2);
        assertEquals(City.FATIGUE_TURNS + 1, tired.turnsFor(half * City.FATIGUE_TURNS + full, MAP, Nation.of(Faction.BLIZZARD, Research.NONE)));
        for (int i = 0; i < City.FATIGUE_TURNS; i++) {
            assertTrue(hit.cityAt(at(4)).fatigue() > 0);
            hit = turn(hit);
        }
        assertEquals(0, hit.cityAt(at(4)).fatigue());

        GameState light = state(NAVIGATOR, List.of(port), unit(0, UnitType.GUARDIAN, 0, at(5)));
        assertEquals(0, light.apply(light.strike(light.unit(0), at(4), SETUP, MAP)).cityAt(at(4)).fatigue());
    }

    @Test
    void boatsExploreTheCoast() {
        Board board = new Board(SETUP, MAP, new TerrainShape(MAP));
        Match match = Match.resume(board, state(SAILOR, unit(0, UnitType.BOAT, 0, at(5))), List.of(), null);
        Match.Roaming roaming = match.explore(0, 0);
        assertEquals(1, roaming.trails().size());
        assertTrue(roaming.trails().getFirst().path().stream().allMatch(tile -> MAP.tile(tile).terrain() == Terrain.COAST));
    }

    @Test
    void prismarineLiesInTheShallowsOfEveryMap() {
        for (MapShape shape : MapShape.values()) {
            BoardMap map = MapGenerator.generate(MapSize.TINY, shape, 42);
            List<Tile> deposits = IntStream.range(0, map.grid().tileCount()).mapToObj(map::tile)
                    .filter(t -> t.resource() == Resource.PRISMARINE).toList();
            assertTrue(deposits.size() >= 2, shape + ": " + deposits.size());
            assertTrue(deposits.stream().allMatch(t -> t.terrain() == Terrain.COAST && t.isNavigable()));
        }
    }
}
