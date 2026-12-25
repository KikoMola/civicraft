package io.github.kikomola.civicraft.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.HashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class FaithTest {
    private static final HexGrid GRID = new HexGrid(30, 11);
    private static final GameSetup SETUP = new GameSetup(MapSize.TINY, MapShape.PANGAEA, 0,
            List.of(Faction.SIROCCO, Faction.BLIZZARD, Faction.SIROCCO));
    private static final BoardMap MAP = map();
    private static final Board BOARD = new Board(SETUP, MAP, new TerrainShape(MAP));
    private static final Research LITERATE = Research.knowing(List.of(Technology.RITES));
    private static final int HOME = GRID.index(3, 5);

    private static BoardMap map() {
        Tile[] tiles = new Tile[GRID.tileCount()];
        Arrays.fill(tiles, new Tile(Terrain.GRASSLAND, Relief.FLAT, Feature.NONE));
        return new BoardMap(GRID, tiles, 0);
    }

    private static int at(int col) {
        return GRID.index(col, 5);
    }

    private static City city(int owner, int tile, int population, Faith faith, Project... built) {
        Map<Project, Integer> done = new HashMap<>();
        for (Project project : built) {
            done.put(project, tile);
        }
        return new City(owner, 0, tile, population, 0, List.of(tile), new Industry(List.of(), done, Map.of()),
                owner, City.MAX_HEALTH, 0, List.of(), 0, faith);
    }

    private static Faith faith(Integer... followers) {
        return new Faith(List.of(followers));
    }

    private static Unit cleric(int id, int owner, int tile) {
        return new Unit(id, UnitType.CLERIC, owner, tile, UnitType.CLERIC.movement);
    }

    private static GameState state(int turn, List<Unit> units, City... cities) {
        return new GameState(turn, units, List.of(cities), 10, List.of(LITERATE, LITERATE, LITERATE));
    }

    @Test
    void aFaithRulesWithMoreThanHalf() {
        assertEquals(-1, city(0, HOME, 4, faith(2)).religion());
        assertEquals(0, city(0, HOME, 4, faith(3)).religion());
        assertEquals(1, city(0, HOME, 5, faith(2, 3)).religion());
        assertEquals(-1, city(0, HOME, 5, Faith.NONE).religion());
    }

    @Test
    void believersNeverOutnumberInhabitants() {
        assertEquals(faith(0, 3), city(0, HOME, 3, faith(1, 4)).faith(), "se van antes los de la fe con menos seguidores");
        assertEquals(faith(4), city(0, HOME, 3, faith(3)).grown(4, 0).faith(), "quien nace sigue la de su ciudad");
        assertEquals(faith(1), city(0, HOME, 3, faith(1)).grown(4, 0).faith());
        assertEquals(faith(2), city(0, HOME, 3, faith(3)).grown(2, 0).faith());
    }

    @Test
    void sermonsStartWithUnbelievers() {
        assertEquals(faith(2, 2), city(1, HOME, 5, faith(0, 2)).preached(0, false).faith());
        assertEquals(faith(2, 3), city(1, HOME, 5, faith(0, 5)).preached(0, false).faith());
        assertEquals(faith(5), city(1, HOME, 5, faith(4)).preached(0, false).faith());
    }

    @Test
    void aTempleOfAnotherFaithResists() {
        assertEquals(faith(1, 4), city(1, HOME, 5, faith(0, 5), Project.TEMPLE).preached(0, false).faith());
        assertEquals(faith(2, 2), city(1, HOME, 5, faith(0, 2), Project.TEMPLE).preached(0, false).faith(), "sin fe que defender");
    }

    @Test
    void nobodyKillsAClericButTheyCanBeShooedAway() {
        Unit guard = new Unit(1, UnitType.MILITIA, 1, at(8), UnitType.MILITIA.movement);
        GameState state = state(1, List.of(cleric(0, 0, at(9)), guard, new Unit(2, UnitType.BUILDER, 0, at(7), 2)), city(0, HOME, 3, Faith.NONE));
        Strike shoo = state.strike(guard, at(9), SETUP, MAP);
        assertEquals(at(10), shoo.pushedTo());
        assertEquals(0, shoo.dealt());
        GameState shooed = state.apply(shoo);
        assertEquals(at(10), shooed.unit(0).tile());
        assertEquals(Unit.MAX_HEALTH, shooed.unit(0).health());
        assertEquals(0, shooed.unit(1).movesLeft());
        GameState other = state.apply(state.strike(guard, at(7), SETUP, MAP));
        assertEquals(1, other.unit(2).owner(), "a los demas se los queda");
    }

    @Test
    void corneredClericsPreachNoMore() {
        Unit guard = new Unit(1, UnitType.MILITIA, 1, at(8), UnitType.MILITIA.movement);
        List<Unit> crowd = new ArrayList<>(List.of(cleric(0, 0, at(9)), guard));
        for (int d = 0; d < HexGrid.DIRECTIONS; d++) {
            int beside = MAP.grid().neighbor(at(9), d);
            if (beside != at(8)) {
                crowd.add(new Unit(2 + d, UnitType.MILITIA, 1, beside, 2));
            }
        }
        GameState state = state(1, crowd, city(0, HOME, 3, Faith.NONE));
        Strike caught = state.strike(guard, at(9), SETUP, MAP);
        assertTrue(caught.captured());
        assertNull(state.apply(caught).unit(0));
    }

    @Test
    void clericsPreachNearCities() {
        City rival = city(1, at(5), 4, Faith.NONE);
        GameState state = state(1, List.of(cleric(0, 0, at(3)), cleric(1, 0, at(8))), rival);
        assertEquals(new Task(Task.Action.PREACH, null, null), state.task(state.unit(0), MAP, Faction.SIROCCO));
        assertEquals(Task.Problem.NO_CITY, state.task(state.unit(1), MAP, Faction.SIROCCO).problem());
        assertSame(state, state.work(0, 1, SETUP, MAP), "no es suyo");

        GameState preached = state.work(0, 0, SETUP, MAP);
        assertEquals(faith(2), preached.cityAt(at(5)).faith());
        assertEquals(2, preached.unit(0).charges());
        assertEquals(0, preached.unit(0).movesLeft());
        assertEquals(Task.Problem.NO_MOVES, preached.task(preached.unit(0), MAP, Faction.SIROCCO).problem());

        GameState again = state(1, List.of(preached.unit(0).refreshed(0, UnitType.CLERIC.movement)), preached.cityAt(at(5))).work(0, 0, SETUP, MAP);
        assertEquals(faith(4), again.cityAt(at(5)).faith());
        assertEquals(Task.Problem.CONVERTED, again.task(again.unit(0), MAP, Faction.SIROCCO).problem());
    }

    @Test
    void theLastSermonSpendsTheCleric() {
        Unit tired = new Unit(0, UnitType.CLERIC, 0, at(4), 3, Order.NONE, Unit.MAX_HEALTH, 1, null);
        GameState state = state(1, List.of(tired), city(1, at(5), 4, Faith.NONE)).work(0, 0, SETUP, MAP);
        assertNull(state.unit(0));
        assertEquals(2, state.cityAt(at(5)).faith().of(0));
    }

    @Test
    void clericsChooseTheCityWithMostToConvert() {
        GameState state = state(1, List.of(cleric(0, 0, at(4))), city(0, at(3), 6, faith(5)), city(1, at(5), 4, faith(1)));
        assertEquals(at(5), state.audience(state.unit(0), MAP).tile());
    }

    @Test
    void aTempleConvertsItsCity() {
        Industry works = new Industry(List.of(new Industry.Job(Project.TEMPLE, -1, Project.TEMPLE.cost - 1)), Map.of(), Map.of());
        City city = city(1, HOME, 3, faith(3)).with(works);
        GameState state = state(1, List.of(), city).endTurn(SETUP, MAP);
        assertEquals(faith(0, 3), state.cityAt(HOME).faith());
        assertNull(state.problem(state.cityAt(HOME), Project.CLERIC, MAP));
        assertEquals(ProjectProblem.MISSING_REQUIREMENT, state.problem(city(1, at(9), 3, Faith.NONE), Project.CLERIC, MAP));
    }

    @Test
    void faithSpreadsBetweenNeighboursNowAndThen() {
        City holy = city(0, HOME, 2, faith(2), Project.TEMPLE);
        City near = city(1, at(9), 3, faith(0, 3));
        City far = city(2, at(20), 3, Faith.NONE);
        GameState quiet = state(1, List.of(), holy, near, far).endTurn(SETUP, MAP);
        assertEquals(faith(0, 3), quiet.cityAt(at(9)).faith());
        GameState spread = state(Faith.SPREAD_TURNS - 1, List.of(), holy, near, far).endTurn(SETUP, MAP);
        assertEquals(1, spread.cityAt(at(9)).faith().of(0), "pesa mas el templo vecino que la fe propia");
        assertEquals(Faith.NONE, spread.cityAt(at(20)).faith());
        GameState even = state(Faith.SPREAD_TURNS - 1, List.of(), holy, city(1, at(9), 3, faith(0, 3), Project.TEMPLE))
                .endTurn(SETUP, MAP);
        assertEquals(0, even.cityAt(at(9)).faith().of(0), "con un templo se resiste");
    }

    @Test
    void aSharedFaithWins() {
        City holy = city(0, HOME, 2, faith(2));
        City second = city(1, at(9), 4, faith(1, 2));
        City third = city(2, at(20), 3, faith(3));
        GameState open = state(1, List.of(cleric(0, 0, at(8))), holy, second, third);
        Match match = Match.resume(BOARD, open, List.of(), null);
        assertNull(match.outcome());
        assertEquals(0, match.race(0).standings().get(2).religion());
        assertEquals(2, match.race(0).peoplesOf(0));
        Match won = match.with(match.state().work(0, 0, SETUP, MAP));
        assertEquals(new Victory.Outcome(0, Victory.RELIGIOUS, 1), won.outcome());
    }

    @Test
    void peoplesWithoutCitiesFollowNobody() {
        GameState state = state(1, List.of(cleric(5, 2, at(20))), city(0, HOME, 2, faith(2)), city(1, at(9), 4, faith(4)));
        assertNull(Victory.reached(state, 3), "el tercero aun no ha fundado");
        assertEquals(Victory.RELIGIOUS, Victory.reached(state(1, List.of(), city(0, HOME, 2, faith(2)), city(1, at(9), 4, faith(4))), 3)
                .victory(), "y si ya no esta, no cuenta");
    }

    @Test
    void aPeopleFollowsTheFaithOfMostOfItsCities() {
        GameState state = state(1, List.of(), city(0, HOME, 2, faith(2)), city(0, at(9), 2, faith(0, 2)));
        assertEquals(-1, state.religionOf(0));
        state = state(1, List.of(), city(0, HOME, 2, faith(2)), city(0, at(9), 2, faith(0, 2)), city(0, at(20), 2, faith(2)));
        assertEquals(0, state.religionOf(0));
    }
}
