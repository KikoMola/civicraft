package io.github.kikomola.civicraft.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class CityTest {
    private static final HexGrid GRID = new HexGrid(16, 11);
    private static final GameSetup SETUP =
            new GameSetup(MapSize.TINY, MapShape.PANGAEA, 0, List.of(Faction.SIROCCO, Faction.BLIZZARD));

    private static BoardMap flat(Terrain terrain) {
        Tile[] tiles = new Tile[GRID.tileCount()];
        Arrays.fill(tiles, new Tile(terrain, Relief.FLAT, Feature.NONE));
        return new BoardMap(GRID, tiles, 0);
    }

    private static Unit settler(int id, int owner, int tile) {
        return new Unit(id, UnitType.SETTLER, owner, tile, 2);
    }

    private static GameState with(Unit... units) {
        return new GameState(1, List.of(units), List.of());
    }

    private static GameState pass(GameState state, BoardMap map, int turns) {
        for (int i = 0; i < turns; i++) {
            state = state.endTurn(SETUP, map);
        }
        return state;
    }

    @Test
    void foundingUsesUpTheSettlerAndClaimsTheNeighbors() {
        BoardMap map = flat(Terrain.GRASSLAND);
        int home = GRID.index(0, 5); // pegada al borde este-oeste
        GameState state = with(settler(0, 0, home));
        assertSame(state, state.foundCity(0, 1, SETUP, map), "un colono ajeno");
        GameState founded = state.foundCity(0, 0, SETUP, map);
        assertTrue(founded.units().isEmpty());
        City city = founded.cityAt(home);
        assertEquals(1, city.population());
        assertEquals(7, city.territory().size());
        assertTrue(city.territory().contains(GRID.index(15, 5)), "el territorio cruza el borde");
        assertEquals(city, founded.territoryOf(GRID.index(1, 5)));
    }

    @Test
    void foundingNeedsAMoveSpaceAndUnclaimedLand() {
        BoardMap map = flat(Terrain.GRASSLAND);
        int home = GRID.index(4, 5);
        GameState state = with(settler(0, 0, home), settler(1, 1, GRID.index(7, 5)), settler(2, 1, GRID.index(8, 5)),
                new Unit(3, UnitType.SETTLER, 0, GRID.index(12, 5), 0), new Unit(4, UnitType.CAMEL_SCOUT, 0, GRID.index(12, 7), 4))
                .foundCity(0, 0, SETUP, map);
        assertEquals(FoundingProblem.TOO_CLOSE, state.foundingProblem(state.unit(1), map));
        assertSame(state, state.foundCity(1, 1, SETUP, map));
        assertNull(state.foundingProblem(state.unit(2), map));
        assertEquals(FoundingProblem.NO_MOVES, state.foundingProblem(state.unit(3), map));
        assertSame(state, state.foundCity(4, 0, SETUP, map), "solo fundan los colonos");

        City sprawling = new City(0, 0, home, 1, 0, List.of(home, GRID.index(8, 5)));
        GameState claimed = new GameState(1, List.of(settler(2, 1, GRID.index(8, 5))), List.of(sprawling));
        assertEquals(FoundingProblem.FOREIGN_LAND, claimed.foundingProblem(claimed.unit(2), map));
    }

    @Test
    void citiesGrowAndTakeNewLandWithinReach() {
        BoardMap map = flat(Terrain.GRASSLAND);
        int home = GRID.index(4, 5);
        GameState state = with(settler(0, 0, home)).foundCity(0, 0, SETUP, map);
        City young = state.cityAt(home);
        assertEquals(2, young.surplus(map, Nation.of(Faction.SIROCCO, Research.NONE), 0));
        assertEquals(5, young.turnsToGrow(young.surplus(map, Nation.of(Faction.SIROCCO, Research.NONE), 0), Faction.SIROCCO));
        assertEquals(1, pass(state, map, 4).cityAt(home).population());
        City grown = pass(state, map, 5).cityAt(home);
        assertEquals(2, grown.population());
        assertEquals(0, grown.food());
        assertEquals(7, grown.territory().size(), "la tierra va a su ritmo");
        assertEquals(7, pass(state, map, City.EXPANSION_TURNS - 1).cityAt(home).territory().size());
        City wider = pass(state, map, City.EXPANSION_TURNS).cityAt(home);
        assertEquals(8, wider.territory().size());
        assertEquals(City.EXPANSION_TURNS, wider.turnsToExpand());

        City old = pass(state, map, 2000).cityAt(home);
        assertEquals(new HashSet<>(old.territory()).size(), old.territory().size());
        assertTrue(old.territory().stream().allMatch(t -> GRID.distance(home, t) <= GameState.CITY_REACH));
        assertEquals(37, old.territory().size(), "llena las tres coronas y se detiene");
    }

    @Test
    void barrenLandOnlyFeedsTheFactionThatComesFromIt() {
        BoardMap desert = flat(Terrain.DESERT);
        int home = GRID.index(4, 5);
        City local = with(settler(0, 0, home)).foundCity(0, 0, SETUP, desert).cityAt(home);
        assertEquals(2, local.surplus(desert, Nation.of(Faction.SIROCCO, Research.NONE), 0));
        City stranger = with(settler(0, 1, home)).foundCity(0, 1, SETUP, desert).cityAt(home);
        assertEquals(0, stranger.surplus(desert, Nation.of(Faction.TAIGA, Research.NONE), 0));
        assertEquals(-1, stranger.turnsToGrow(stranger.surplus(desert, Nation.of(Faction.TAIGA, Research.NONE), 0), Faction.TAIGA));
        assertTrue(stranger.worked(desert, Nation.of(Faction.TAIGA, Research.NONE)).isEmpty());
        assertEquals(2, stranger.surplus(desert, Nation.of(Faction.BLIZZARD, Research.NONE), 0), "tiene la despensa llena");
    }

    @Test
    void citiesNeverShareLandAndEnemiesCannotEnter() {
        BoardMap map = flat(Terrain.GRASSLAND);
        int a = GRID.index(4, 5);
        int b = GRID.index(8, 5);
        GameState state = with(settler(0, 0, a), settler(1, 1, b), new Unit(2, UnitType.SNOW_GOLEM, 1, GRID.index(5, 5), 3),
                new Unit(3, UnitType.CAMEL_SCOUT, 0, GRID.index(3, 5), 4))
                .foundCity(0, 0, SETUP, map).foundCity(1, 1, SETUP, map);
        assertFalse(state.reachable(state.unit(2), map, Faction.BLIZZARD).containsKey(a));
        assertTrue(state.reachable(state.unit(3), map, Faction.SIROCCO).containsKey(a));
        GameState later = pass(state, map, 500);
        Set<Integer> seen = new HashSet<>();
        for (City city : later.cities()) {
            for (int tile : city.territory()) {
                assertTrue(seen.add(tile), "casilla " + tile + " con dos duenos");
            }
        }
    }

    @Test
    void foundingClearsTheVegetation() {
        Tile[] tiles = new Tile[GRID.tileCount()];
        Arrays.fill(tiles, new Tile(Terrain.PLAINS, Relief.FLAT, Feature.FOREST));
        BoardMap map = new BoardMap(GRID, tiles, 0);
        int home = GRID.index(4, 5);
        Unit scout = new Unit(1, UnitType.CAMEL_SCOUT, 0, GRID.index(5, 5), 4);
        GameState wild = with(new Unit(0, UnitType.SETTLER, 0, home, 2), scout);
        assertEquals(2, wild.tile(home, map).movementCost());
        GameState founded = wild.foundCity(0, 0, SETUP, map);
        assertEquals(3, founded.reachable(scout, map, Faction.SIROCCO).get(home).movesLeft());
    }

    /** En mapas reales, cualquier salida permite fundar de inmediato y que la ciudad crezca. */
    @ParameterizedTest
    @EnumSource(MapShape.class)
    void everyStartCanFoundACityThatGrows(MapShape shape) {
        for (long seed = 0; seed < 25; seed++) {
            List<Faction> players = List.of(Faction.SIROCCO, Faction.BLIZZARD, Faction.SIROCCO, Faction.BLIZZARD);
            GameSetup setup = new GameSetup(MapSize.STANDARD, shape, seed, players);
            BoardMap map = MapGenerator.generate(setup.size(), shape, seed);
            GameState state = GameState.start(setup, map);
            for (Unit unit : state.units()) {
                state = state.foundCity(unit.id(), unit.owner(), setup, map);
            }
            assertEquals(4, state.cities().size());
            for (int i = 0; i < 60; i++) {
                state = state.endTurn(setup, map);
            }
            for (City city : state.cities()) {
                assertTrue(city.population() >= 3, shape + " " + seed + ": " + city);
            }
        }
    }
}
