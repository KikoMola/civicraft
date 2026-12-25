package io.github.kikomola.civicraft.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class VictoryTest {
    private static final HexGrid GRID = new HexGrid(24, 11);
    private static final GameSetup SETUP =
            new GameSetup(MapSize.TINY, MapShape.PANGAEA, 0, List.of(Faction.SIROCCO, Faction.BLIZZARD));
    private static final BoardMap MAP = map();
    private static final Board BOARD = new Board(SETUP, MAP, new TerrainShape(MAP));
    private static final Research SCHOLAR = Research.knowing(List.of(Technology.STRONGHOLDS, Technology.ENDER_EYES, Technology.THE_END));
    private static final int HOME = GRID.index(3, 5);
    private static final int RIVAL = GRID.index(9, 5);
    private static final int COLONY = GRID.index(15, 5);

    private static BoardMap map() {
        Tile[] tiles = new Tile[GRID.tileCount()];
        Arrays.fill(tiles, new Tile(Terrain.GRASSLAND, Relief.FLAT, Feature.NONE));
        return new BoardMap(GRID, tiles, 0);
    }

    private static City city(int owner, int founder, int tile, int health, Project... built) {
        Map<Project, Integer> done = new java.util.HashMap<>();
        for (Project project : built) {
            done.put(project, tile + 1);
        }
        return new City(owner, 0, tile, 3, 0, List.of(tile, tile - 1, tile + 1), new Industry(List.of(), done, Map.of()),
                founder, health, 0);
    }

    private static City city(int owner, int founder, int tile) {
        return city(owner, founder, tile, City.MAX_HEALTH);
    }

    private static Unit unit(int id, UnitType type, int owner, int tile) {
        return new Unit(id, type, owner, tile, type.movement);
    }

    private static Match match(List<Unit> units, List<City> cities, Research... research) {
        return Match.resume(BOARD, new GameState(1, units, cities, 0, List.of(research)), List.of(), null);
    }

    @Test
    void takingTheLastCapitalWins() {
        Match match = match(List.of(unit(0, UnitType.IRON_GOLEM, 0, RIVAL - 1), unit(1, UnitType.MILITIA, 1, COLONY + 1)),
                List.of(city(0, 0, HOME), city(1, 1, RIVAL, 1), city(1, 1, COLONY)));
        assertNull(match.outcome());
        Match won = match.attack(0, RIVAL, 0);
        assertEquals(new Victory.Outcome(0, Victory.MILITARY, 1), won.outcome());
        assertTrue(won.race(1).isAlive(1), "aun le queda una colonia, pero ha perdido");
    }

    @Test
    void otherCitiesDoNotCount() {
        Match match = match(List.of(unit(0, UnitType.IRON_GOLEM, 0, COLONY - 1)),
                List.of(city(0, 0, HOME), city(1, 1, RIVAL), city(1, 1, COLONY, 1)));
        Match taken = match.attack(0, COLONY, 0);
        assertEquals(0, taken.state().cityAt(COLONY).owner());
        assertNull(taken.outcome());
    }

    @Test
    void whoLosesTheirOwnCapitalCannotDominate() {
        Match swapped = match(List.of(), List.of(city(1, 0, HOME), city(0, 1, RIVAL)));
        assertNull(swapped.outcome());
    }

    @Test
    void bigGamesSpareOneRival() {
        assertEquals(List.of(2, 3, 3, 4, 6), List.of(2, 3, 4, 5, 8).stream().map(Victory::capitals).toList());
        assertEquals(List.of(1, 2, 3, 3, 6), List.of(1, 2, 3, 4, 8).stream().map(Victory::flocks).toList());
        List<City> three = List.of(city(0, 0, HOME), city(0, 1, RIVAL), city(0, 2, COLONY), city(3, 3, COLONY + 4));
        assertEquals(new Victory.Outcome(0, Victory.MILITARY, 1), Victory.reached(new GameState(1, List.of(), three), 4));
        List<City> two = List.of(city(0, 0, HOME), city(0, 1, RIVAL), city(2, 2, COLONY), city(3, 3, COLONY + 4));
        assertNull(Victory.reached(new GameState(1, List.of(), two), 4));
        List<City> homeless = List.of(city(3, 0, HOME), city(0, 1, RIVAL), city(0, 2, COLONY), city(0, 3, COLONY + 4));
        assertNull(Victory.reached(new GameState(1, List.of(), homeless), 4), "la propia no se perdona");
    }

    @Test
    void aRivalWithoutCapitalHasToBeWipedOut() {
        List<City> cities = List.of(city(0, 0, HOME));
        List<Unit> units = List.of(unit(0, UnitType.IRON_GOLEM, 0, RIVAL), unit(1, UnitType.SETTLER, 1, RIVAL + 1));
        Match match = match(units, cities);
        assertNull(match.outcome());
        Match won = match.attack(0, RIVAL + 1, 0);
        assertFalse(won.race(0).isAlive(1));
        assertEquals(Victory.MILITARY, won.outcome().victory());
    }

    @Test
    void nobodyWinsBeforeAnythingHappensNorAlone() {
        assertNull(Match.start(BOARD).outcome());
        GameSetup alone = new GameSetup(MapSize.TINY, MapShape.PANGAEA, 0, List.of(Faction.SIROCCO));
        Match match = Match.resume(new Board(alone, MAP, new TerrainShape(MAP)),
                new GameState(1, List.of(), List.of(city(0, 0, HOME))), List.of(), null);
        assertNull(match.outcome());
    }

    @Test
    void theCapitalIsTheFirstCityFounded() {
        GameState state = new GameState(1, List.of(), List.of(city(1, 1, RIVAL), city(1, 0, HOME), city(0, 0, COLONY)));
        assertEquals(HOME, state.capital(0).tile(), "aunque ya no sea suya");
        assertEquals(RIVAL, state.capital(1).tile());
        assertNull(state.capital(2));
    }

    /** Una ciudad con el portal abierto y algo en la cola a falta de un punto. */
    private static City gate(int owner, int tile, Project first) {
        Industry last = new Industry(List.of(new Industry.Job(first, -1, first.cost - 1)),
                Map.of(Project.END_PORTAL, tile + 1, Project.ENDER_EYES, tile + 1), Map.of());
        return new City(owner, 0, tile, 1, 0, List.of(tile, tile + 1), last, owner, City.MAX_HEALTH, 0);
    }

    /** La misma, con la expedicion ya de camino. */
    private static City launched(int owner, int tile) {
        City gate = gate(owner, tile, Project.LIBRARY);
        return gate.with(gate.industry().with(List.of()).build(Project.EXPEDITION, tile + 1));
    }

    private static Match race(City... cities) {
        return Match.resume(BOARD, new GameState(7, List.of(), List.of(cities), 0, List.of(SCHOLAR, SCHOLAR)), List.of(), null);
    }

    @Test
    void theExpeditionWinsWhenItArrives() {
        Match match = race(gate(0, HOME, Project.EXPEDITION), city(1, 1, RIVAL));
        assertEquals(3, match.race(1).standings().get(0).steps(), "los rivales se enteran");
        match = match.endTurn().match();
        assertNull(match.outcome(), "salir no es llegar");
        assertEquals(HOME + 1, match.state().cityAt(HOME).industry().built().get(Project.EXPEDITION), "va en el portal");
        for (int left = Industry.JOURNEY; left > 0; left--) {
            assertEquals(Victory.LAUNCHED, match.race(1).standings().get(0).steps());
            assertEquals(left, match.race(1).standings().get(0).journey(), "y saben cuanto le falta");
            assertNull(match.outcome());
            match = match.endTurn().match();
        }
        assertEquals(new Victory.Outcome(0, Victory.SCIENTIFIC, 8 + Industry.JOURNEY), match.outcome());
        assertEquals(Victory.STEPS, match.race(1).standings().get(0).steps());
        assertEquals(0, match.race(1).standings().get(0).journey());
    }

    @Test
    void suppliesFromAnyCityShortenTheJourney() {
        Industry packing = new Industry(List.of(new Industry.Job(Project.SUPPLIES, -1, Project.SUPPLIES.cost - 1)), Map.of(), Map.of());
        Match match = race(launched(0, HOME), city(0, 0, COLONY).with(packing), city(1, 1, RIVAL)).endTurn().match();
        assertEquals(Industry.JOURNEY - 2, match.state().cityAt(HOME).industry().journey(), "el turno que pasa y el que se ahorra");
        assertFalse(match.state().cityAt(COLONY).industry().has(Project.SUPPLIES), "no quedan en la ciudad");
        assertNull(match.state().problem(match.state().cityAt(COLONY), Project.SUPPLIES, MAP), "se pueden mandar mas");
    }

    @Test
    void suppliesNeedAnExpeditionOnItsWay() {
        GameState state = race(gate(0, HOME, Project.EXPEDITION), launched(1, RIVAL)).state();
        assertEquals(ProjectProblem.NOT_TRAVELLING, state.problem(state.cityAt(HOME), Project.SUPPLIES, MAP), "la de otro no cuenta");
        GameState lost = race(gate(0, HOME, Project.SUPPLIES), city(1, 1, RIVAL)).endTurn().match().state();
        assertTrue(lost.cityAt(HOME).industry().queue().isEmpty());
        assertEquals(Project.SUPPLIES.cost - 1, lost.cityAt(HOME).industry().progress(Project.SUPPLIES), "se apartan, por si sale otra");
    }

    @Test
    void takingTheCityLosesTheExpeditionButNotThePortal() {
        City taken = launched(0, HOME).capturedBy(1);
        assertFalse(taken.industry().has(Project.EXPEDITION));
        assertFalse(taken.industry().isTravelling());
        assertTrue(taken.industry().has(Project.ENDER_EYES));
        assertEquals(3, Victory.steps(1, race(taken, city(1, 1, RIVAL)).state()), "le falta enviar la suya");
    }

    @Test
    void thePortalShowsEveryCapital() {
        City portal = city(0, 0, HOME, City.MAX_HEALTH, Project.END_PORTAL);
        assertTrue(race(portal, city(1, 1, RIVAL)).sees(0, RIVAL));
        assertFalse(race(portal, city(1, 1, RIVAL)).sees(1, HOME), "a los demas no les ensena nada");
        assertFalse(race(city(0, 0, HOME), city(1, 1, RIVAL)).sees(0, RIVAL));
    }

    @Test
    void anOpenPortalIsSeenByEveryoneAndHelpsScience() {
        City shut = city(0, 0, HOME, City.MAX_HEALTH, Project.END_PORTAL);
        City open = city(0, 0, HOME, City.MAX_HEALTH, Project.END_PORTAL, Project.ENDER_EYES);
        assertTrue(race(open, city(1, 1, RIVAL)).sees(1, HOME));
        City crowd = shut.grown(30, 0);
        City bright = open.grown(30, 0);
        int before = race(crowd, city(1, 1, RIVAL)).state().science(0, Faction.SIROCCO, MAP);
        assertEquals(before + before * GameState.EYES_SCIENCE / 100, race(bright, city(1, 1, RIVAL)).state().science(0, Faction.SIROCCO, MAP));
        assertTrue(before >= 10);
    }

    @Test
    void theResultStandsIfTheGameGoesOn() {
        Match won = match(List.of(unit(0, UnitType.MILITIA, 1, RIVAL - 1)), List.of(city(0, 0, HOME), city(0, 1, RIVAL, 1)));
        Victory.Outcome outcome = won.outcome();
        assertNotNull(outcome);
        Match later = won.endTurn().match();
        assertSame(outcome, later.outcome());
        Match retaken = won.attack(0, RIVAL, 1);
        assertEquals(1, retaken.state().cityAt(RIVAL).owner());
        assertSame(outcome, retaken.outcome());
        assertSame(outcome, Match.resume(BOARD, retaken.state(), retaken.knowledge(), outcome).outcome());
    }

    @Test
    void stepsNeedTheTechnologyAndASingleCity() {
        City portal = city(0, 0, HOME, City.MAX_HEALTH, Project.END_PORTAL, Project.ENDER_EYES);
        City colony = city(0, 0, COLONY, City.MAX_HEALTH, Project.END_PORTAL);
        GameState state = new GameState(1, List.of(), List.of(colony, portal), 0, List.of(Research.NONE));
        assertEquals(0, Victory.steps(0, state), "un portal conquistado no basta");
        state = new GameState(1, List.of(), List.of(colony, portal), 0, List.of(SCHOLAR));
        assertEquals(3, Victory.steps(0, state));
        assertEquals(1, Victory.steps(0, new GameState(1, List.of(), List.of(), 0, List.of(SCHOLAR))));
    }

    @Test
    void eachStepToTheEndIsAtTheEndOfItsOwnBranch() {
        List<Technology> steps = List.of(Technology.STRONGHOLDS, Technology.ENDER_EYES, Technology.THE_END);
        List<Project> projects = List.of(Project.END_PORTAL, Project.ENDER_EYES, Project.EXPEDITION);
        for (int i = 0; i < steps.size(); i++) {
            Technology step = steps.get(i);
            assertEquals(step, Technology.of(projects.get(i)));
            assertEquals(Technology.ERAS, step.era());
            assertTrue(steps.stream().filter(other -> other != step).noneMatch(step.lineage()::contains));
            assertTrue(step.lineage().size() < Technology.values().length / 2, "se puede ganar sin saberlo todo");
        }
    }

    @Test
    void campAndPortalNeedDifferentTiles() {
        City city = city(0, 0, HOME);
        GameState state = new GameState(1, List.of(), List.of(city), 0, List.of(SCHOLAR));
        state = state.enqueue(HOME, Project.CAMP, HOME + 1, 0, MAP);
        assertSame(state, state.enqueue(HOME, Project.END_PORTAL, HOME + 1, 0, MAP), "la reserva el campamento");
        assertSame(state, state.enqueue(HOME, Project.ENDER_EYES, -1, 0, MAP), "primero, el portal");
        GameState both = state.enqueue(HOME, Project.END_PORTAL, HOME - 1, 0, MAP);
        assertEquals(HOME - 1, both.cityAt(HOME).industry().siteOf(Project.END_PORTAL));
        assertFalse(both.worksites(0, MAP, Faction.SIROCCO).contains(HOME - 1));
    }

    @Test
    void theRaceHidesUnknownCapitals() {
        Match match = match(List.of(unit(0, UnitType.CAMEL_SCOUT, 0, HOME + 1)), List.of(city(0, 0, HOME), city(1, 1, COLONY)));
        List<Race.Standing> seen = match.race(0).standings();
        assertEquals(HOME, seen.get(0).capital());
        assertEquals(-1, seen.get(1).capital());
        assertTrue(seen.get(1).alive());
        List<Unit> closer = new ArrayList<>(List.of(unit(0, UnitType.CAMEL_SCOUT, 0, COLONY - 2)));
        Match found = match.with(new GameState(1, closer, match.state().cities()));
        assertEquals(COLONY, found.race(0).standings().get(1).capital());
        assertTrue(found.race(0).isCapital(COLONY));
    }
}
