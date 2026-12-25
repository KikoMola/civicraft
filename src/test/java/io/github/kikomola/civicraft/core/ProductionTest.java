package io.github.kikomola.civicraft.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class ProductionTest {
    private static final HexGrid GRID = new HexGrid(16, 11);
    private static final GameSetup SETUP =
            new GameSetup(MapSize.TINY, MapShape.PANGAEA, 0, List.of(Faction.SIROCCO, Faction.BLIZZARD));
    private static final int HOME = GRID.index(4, 5);
    private static final int NEXT = GRID.index(5, 5);
    private static final BoardMap DESERT = map(new Tile(Terrain.DESERT, Relief.FLAT, Feature.NONE));

    private static BoardMap map(Tile tile) {
        Tile[] tiles = new Tile[GRID.tileCount()];
        Arrays.fill(tiles, tile);
        return new BoardMap(GRID, tiles, 0);
    }

    private static final Research SMITH = Research.knowing(List.of(Technology.SMELTING, Technology.POTTERY));

    /** Ciudad recien fundada en pleno desierto. */
    private static GameState city(BoardMap map) {
        return new GameState(1, List.of(new Unit(0, UnitType.SETTLER, 0, HOME, 2)), List.of(), 0, List.of(SMITH)).foundCity(0, 0, SETUP, map);
    }

    private static GameState pass(GameState state, BoardMap map, int turns) {
        for (int i = 0; i < turns; i++) {
            state = state.endTurn(SETUP, map);
        }
        return state;
    }

    private static GameState order(GameState state, Project... projects) {
        for (Project project : projects) {
            GameState next = state.enqueue(HOME, project, NEXT, 0, DESERT);
            assertTrue(next != state, "no se pudo encargar " + project);
            state = next;
        }
        return state;
    }

    /** Lo que le falta a lo que se esta haciendo. */
    private static int left(Industry industry) {
        return industry.remaining(industry.queue().getFirst(), Culture.NONE);
    }

    @Test
    void aNewCityTakesThreeTurnsForASettlerAndTenForACamp() {
        City city = city(DESERT).cityAt(HOME);
        assertEquals(3, city.turnsFor(Project.SETTLER.cost, DESERT, Nation.of(Faction.SIROCCO, SMITH)));
        assertEquals(10, city.turnsFor(Project.CAMP.cost, DESERT, Nation.of(Faction.SIROCCO, SMITH)));
        BoardMap hills = map(new Tile(Terrain.PLAINS, Relief.HILLS, Feature.FOREST));
        City rich = city(hills).cityAt(HOME);
        assertEquals(8, rich.production(hills, Nation.of(Faction.SIROCCO, SMITH)), "3 de base, 2 del centro despejado y 3 de la trabajada");
        assertEquals(4, rich.turnsFor(Project.CAMP.cost, hills, Nation.of(Faction.SIROCCO, SMITH)));
    }

    @Test
    void settlersNeedAndTakeAnInhabitant() {
        GameState state = city(DESERT);
        assertEquals(ProjectProblem.TOO_SMALL, state.problem(state.cityAt(HOME), Project.SETTLER, DESERT));
        assertSame(state, state.enqueue(HOME, Project.SETTLER, -1, 0, DESERT));
        state = order(pass(state, DESERT, 5), Project.SETTLER);
        assertEquals(2, state.cityAt(HOME).population());
        assertTrue(pass(state, DESERT, 2).units().isEmpty());
        state = pass(state, DESERT, 3);
        assertEquals(1, state.cityAt(HOME).population());
        Unit settler = state.unitAt(HOME);
        assertEquals(UnitType.SETTLER, settler.type());
        assertTrue(settler.needsOrders());
        assertTrue(settler.id() > 0, "no reutiliza el identificador del colono fundador");
        assertEquals(List.of(state.cityAt(HOME)), state.idleCities(0));
    }

    @Test
    void aFinishedSettlerWaitsUntilSomeoneCanLeave() {
        City small = city(DESERT).cityAt(HOME);
        City ready = small.with(new Industry(List.of(new Industry.Job(Project.SETTLER, -1, 8)), Map.of(), Map.of()));
        GameState state = pass(new GameState(1, List.of(), List.of(ready)), DESERT, 4);
        assertTrue(state.units().isEmpty());
        assertEquals(0, left(state.cityAt(HOME).industry()));
        state = pass(state, DESERT, 1); // nace el segundo habitante y el colono sale
        assertEquals(1, state.units().size());
        assertEquals(1, state.cityAt(HOME).population());
    }

    @Test
    void theCampUnlocksTroopsAndBarracksUnlockHeavyTroops() {
        GameState state = city(DESERT);
        for (Project project : List.of(Project.MILITIA, Project.BARRACKS, Project.HEAVY)) {
            assertEquals(ProjectProblem.MISSING_REQUIREMENT, state.problem(state.cityAt(HOME), project, DESERT));
        }
        assertSame(state, state.enqueue(HOME, Project.CAMP, HOME, 0, DESERT), "no cabe en el centro");
        assertSame(state, state.enqueue(HOME, Project.CAMP, GRID.index(9, 5), 0, DESERT), "fuera del territorio");
        assertSame(state, state.enqueue(HOME, Project.CAMP, NEXT, 1, DESERT), "ciudad ajena");
        state = order(state, Project.CAMP);
        assertEquals(ProjectProblem.ALREADY_THERE, state.problem(state.cityAt(HOME), Project.CAMP, DESERT));
        assertEquals(NEXT, state.cityAt(HOME).industry().siteOf(Project.CAMP));
        assertFalse(pass(state, DESERT, 9).cityAt(HOME).industry().has(Project.CAMP));

        state = order(pass(state, DESERT, 10), Project.MILITIA, Project.BARRACKS);
        assertFalse(state.cityAt(HOME).worked(DESERT, Nation.of(Faction.SIROCCO, SMITH)).contains(NEXT), "en una zona no se cultiva");
        state = pass(state, DESERT, 12);
        assertEquals(UnitType.MILITIA, state.units().getFirst().type());
        assertEquals(NEXT, state.cityAt(HOME).industry().built().get(Project.BARRACKS));
        assertEquals(ProjectProblem.MISSING_RESOURCE, state.problem(state.cityAt(HOME), Project.HEAVY, DESERT),
                "con cuartel ya solo falta el hierro");
    }

    @Test
    void theQueueCanBeReorderedAndKeepsWhatWasDone() {
        GameState state = pass(order(city(DESERT), Project.GRANARY, Project.SCOUT), DESERT, 2);
        assertEquals(6, state.cityAt(HOME).industry().queue().getFirst().progress());
        state = state.promoteJob(HOME, 1, 0);
        assertEquals(Project.SCOUT, state.cityAt(HOME).industry().queue().getFirst().project());
        assertEquals(6, state.cityAt(HOME).industry().queue().get(1).progress());

        GameState removed = state.cancelJob(HOME, 1, 0);
        assertEquals(1, removed.cityAt(HOME).industry().queue().size());
        assertEquals(6, order(removed, Project.GRANARY).cityAt(HOME).industry().queue().get(1).progress());
        assertSame(state, state.cancelJob(HOME, 7, 0));
        assertSame(state, state.promoteJob(HOME, 0, 0));

        // 8 de coste a 3 por turno: el punto que sobra pasa al granero.
        GameState done = pass(state, DESERT, 3);
        assertEquals(UnitType.CAMEL_SCOUT, done.unitAt(HOME).type());
        assertEquals(7, done.cityAt(HOME).industry().queue().getFirst().progress());
    }

    @Test
    void buildingsImproveTheCityAndTheQueueHasALimit() {
        City plain = city(DESERT).cityAt(HOME);
        City built = plain.with(new Industry(List.of(), Map.of(Project.GRANARY, HOME, Project.WORKSHOP, HOME), Map.of()));
        assertEquals(plain.surplus(DESERT, Nation.of(Faction.SIROCCO, SMITH), 0) + 2, built.surplus(DESERT, Nation.of(Faction.SIROCCO, SMITH), 0));
        assertEquals(plain.production(DESERT, Nation.of(Faction.SIROCCO, SMITH)) + 2, built.production(DESERT, Nation.of(Faction.SIROCCO, SMITH)));
        GameState full = order(city(DESERT), Project.SCOUT, Project.SCOUT, Project.SCOUT, Project.SCOUT, Project.SCOUT);
        assertEquals(ProjectProblem.QUEUE_FULL, full.problem(full.cityAt(HOME), Project.SCOUT, DESERT));
    }

    @Test
    void unitsComeOutNextDoorWhenTheCityIsOccupied() {
        GameState state = pass(order(city(DESERT), Project.SCOUT, Project.SCOUT), DESERT, 6);
        assertEquals(2, state.units().size());
        assertNotNull(state.unitAt(HOME));
        assertEquals(1, GRID.distance(HOME, state.units().get(1).tile()));
    }
}
