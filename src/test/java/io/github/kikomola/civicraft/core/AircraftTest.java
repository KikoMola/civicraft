package io.github.kikomola.civicraft.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

/** El dragon y los withers: su nido, lo que atacan sin dejarlo y quien les sale al paso. */
class AircraftTest {
    private static final HexGrid GRID = new HexGrid(40, 11);
    private static final GameSetup SETUP = new GameSetup(MapSize.TINY, MapShape.PANGAEA, 0, List.of(Faction.SIROCCO, Faction.BLIZZARD));
    private static final int HOME = at(5);
    private static final int ROOST = at(6);
    private static final int OUTPOST = at(14);
    private static final BoardMap MAP = map();
    private static final Research WISE = Research.knowing(List.of(Technology.values()));

    private static int at(int col) {
        return GRID.index(col, 5);
    }

    private static BoardMap map() {
        Tile[] tiles = new Tile[GRID.tileCount()];
        Arrays.fill(tiles, new Tile(Terrain.GRASSLAND, Relief.FLAT, Feature.NONE));
        return new BoardMap(GRID, tiles, 0);
    }

    private static City city(int owner, int tile, Industry industry) {
        return new City(owner, tile, tile, 6, 0, GRID.within(tile, 1), industry, owner, City.MAX_HEALTH, 0);
    }

    private static City aerie(Industry.Job... jobs) {
        return city(0, HOME, new Industry(List.of(jobs), Map.of(Project.ROOST, ROOST), Map.of()));
    }

    private static Unit unit(int id, UnitType type, int owner, int tile) {
        return new Unit(id, type, owner, tile, type.movement);
    }

    private static GameState state(List<City> cities, Unit... units) {
        return new GameState(1, List.of(units), cities, 100, List.of(WISE, WISE), List.of(), List.of(0, 0), List.of(), List.of(), Fog.CLEAR);
    }

    private static Match match(GameState state) {
        return Match.resume(new Board(SETUP, MAP, new TerrainShape(MAP)), state, List.of(), null);
    }

    // --- Ataque ---

    @Test
    void itStrikesFromAfarAndGoesBackToItsRoost() {
        GameState state = state(List.of(aerie()), unit(1, UnitType.DRAGON, 0, ROOST), unit(2, UnitType.MILITIA, 1, at(16)), unit(3, UnitType.MILITIA, 1, at(17)));
        Unit dragon = state.unit(1);
        assertEquals(10, GRID.distance(ROOST, at(16)));
        assertNull(state.strike(dragon, at(17), SETUP, MAP), "no se mueve para llegar mas lejos");
        Strike strike = state.strike(dragon, at(16), SETUP, MAP);
        assertEquals(ROOST, strike.from());
        assertEquals(0, strike.taken());
        assertFalse(strike.advances());
        GameState after = state.apply(strike);
        assertEquals(ROOST, after.unit(1).tile());
        assertNull(after.strike(after.unit(1), at(17), SETUP, MAP));
        assertTrue(after.reachable(after.unit(1), MAP, Faction.SIROCCO).isEmpty(), "atacar gasta el turno");
    }

    @Test
    void itNeedsSomeoneToSeeTheTarget() {
        Match match = match(state(List.of(aerie()), unit(1, UnitType.DRAGON, 0, ROOST), unit(2, UnitType.MILITIA, 1, at(15))));
        assertNull(match.strike(1, at(15), 0));
        assertNotNull(match(state(List.of(aerie()), unit(1, UnitType.DRAGON, 0, ROOST), unit(2, UnitType.MILITIA, 1, at(15)), unit(3, UnitType.CAMEL_SCOUT, 0, at(13)))).strike(1, at(15), 0));
    }

    @Test
    void citiesOnlyFallToThoseOnFoot() {
        City rival = city(1, OUTPOST, Industry.EMPTY).hurt(City.MAX_HEALTH - 1);
        GameState state = state(List.of(aerie(), rival), unit(1, UnitType.DRAGON, 0, ROOST));
        Strike strike = state.strike(state.unit(1), OUTPOST, SETUP, MAP);
        assertFalse(strike.captured());
        GameState after = state.apply(strike).endTurn(SETUP, MAP);
        assertEquals(1, after.cityAt(OUTPOST).owner());
    }

    @Test
    void perchedItIsEasyPrey() {
        Unit golem = unit(2, UnitType.IRON_GOLEM, 1, at(8));
        GameState state = state(List.of(), unit(1, UnitType.DRAGON, 0, at(7)), golem);
        assertEquals(Strike.damage(UnitType.IRON_GOLEM.strength, UnitType.DRAGON.strength - GameState.GROUNDED), state.strike(golem, at(7), SETUP, MAP).dealt());
        City empty = city(1, OUTPOST, Industry.EMPTY);
        GameState housed = state(List.of(empty), unit(1, UnitType.DRAGON, 1, OUTPOST));
        Nation nation = Nation.of(Faction.BLIZZARD, WISE);
        assertEquals(empty.strength(null, nation), empty.strength(housed.unit(1), nation), "no guarda la plaza");
    }

    // --- Intercepcion ---

    @Test
    void aWitherMeetsWhoeverFliesOverItsLands() {
        City rival = city(1, OUTPOST, Industry.EMPTY);
        Unit dragon = unit(1, UnitType.DRAGON, 0, ROOST);
        Unit wither = unit(2, UnitType.WITHER, 1, at(16));
        GameState state = state(List.of(aerie(), rival), dragon, wither);
        Strike strike = state.strike(dragon, OUTPOST, SETUP, MAP);
        assertEquals(wither, state.interceptor(dragon, OUTPOST, MAP));
        assertEquals(Strike.damage(UnitType.WITHER.strength, UnitType.DRAGON.strength), strike.taken());
        assertEquals(state(List.of(aerie(), rival), dragon).strike(dragon, OUTPOST, SETUP, MAP).dealt(), strike.dealt(), "la descarga llega igual");
        assertEquals(Unit.MAX_HEALTH - strike.taken(), state.apply(strike).unit(1).health());
        // Tambien a los ghasts, pero no a quien va por tierra ni a quien ataca lejos de el.
        Unit ghast = unit(3, UnitType.GHAST, 0, at(12));
        Unit witch = unit(4, UnitType.WITCH, 0, GRID.index(12, 6));
        GameState crowd = state(List.of(aerie(), rival), ghast, witch, wither);
        assertTrue(crowd.strike(ghast, OUTPOST, SETUP, MAP).taken() > 0);
        assertEquals(0, crowd.strike(witch, OUTPOST, SETUP, MAP).taken());
        GameState far = state(List.of(aerie(), rival), dragon, unit(2, UnitType.WITHER, 1, at(20)));
        assertEquals(0, far.strike(dragon, OUTPOST, SETUP, MAP).taken());
    }

    @Test
    void itCanBeShotDownEvenByOneItDidNotSee() {
        City rival = city(1, OUTPOST, Industry.EMPTY);
        GameState state = state(List.of(aerie(), rival), unit(1, UnitType.DRAGON, 0, ROOST).hurt(95), unit(2, UnitType.WITHER, 1, at(18)), unit(3, UnitType.MILITIA, 0, at(12)));
        Match match = match(state);
        assertNull(match.view(0).unitAt(at(18)));
        Strike strike = match.strike(1, OUTPOST, 0);
        assertTrue(strike.attackerFalls());
        Match after = match.attack(1, OUTPOST, 0);
        assertNull(after.state().unit(1));
        assertTrue(after.state().cityAt(OUTPOST).health() < City.MAX_HEALTH);
    }

    // --- Nidos ---

    @Test
    void itOnlyPerchesOnRoostsAndCities() {
        City far = city(0, OUTPOST, Industry.EMPTY);
        GameState state = state(List.of(aerie(), far), unit(1, UnitType.DRAGON, 0, ROOST), unit(2, UnitType.MILITIA, 1, at(9)));
        Set<Integer> perches = state.reachable(state.unit(1), MAP, Faction.SIROCCO).keySet();
        Set<Integer> expected = new HashSet<>(GRID.within(ROOST, 1));
        expected.remove(ROOST);
        expected.add(OUTPOST);
        assertEquals(expected, perches);
        // Pasa por encima de quien haya, y llega sin fuerzas para atacar.
        Match moved = match(state).move(1, OUTPOST, 0);
        assertEquals(OUTPOST, moved.state().unit(1).tile());
        assertEquals(0, moved.state().unit(1).movesLeft());
        Journey journey = Journey.of(state, state.unit(1), OUTPOST, MAP, Faction.SIROCCO);
        assertEquals(0, journey.turns());
        assertEquals(OUTPOST, journey.legs().getLast().tile());
        assertNull(Journey.of(state, state.unit(1), at(10), MAP, Faction.SIROCCO));
    }

    @Test
    void theyHatchInTheRoost() {
        int cost = Project.WITHER.cost;
        City city = aerie(new Industry.Job(Project.WITHER, -1, cost), new Industry.Job(Project.WITHER, -1, cost));
        GameState state = state(List.of(city), unit(1, UnitType.DRAGON, 0, ROOST));
        GameState one = state.endTurn(SETUP, MAP);
        Unit first = one.units().getLast();
        assertEquals(UnitType.WITHER, first.type());
        assertEquals(1, GRID.distance(first.tile(), ROOST));
        assertEquals(2, one.endTurn(SETUP, MAP).units().stream().filter(unit -> unit.type() == UnitType.WITHER).count());
    }

    @Test
    void thereIsRoomForOneDragonAndThreeWithers() {
        assertEquals(1, UnitType.DRAGON.limit());
        assertEquals(3, UnitType.WITHER.limit());
        City second = city(0, OUTPOST, new Industry(List.of(), Map.of(Project.ROOST, at(15)), Map.of()));
        GameState state = state(List.of(aerie(), second));
        GameState ordered = state.enqueue(HOME, Project.DRAGON, -1, 0, MAP);
        assertNull(state.problem(second, Project.DRAGON, MAP));
        assertEquals(ProjectProblem.ENOUGH, ordered.problem(ordered.cityAt(OUTPOST), Project.DRAGON, MAP), "los encargados cuentan");
        assertSame(ordered, ordered.enqueue(HOME, Project.DRAGON, -1, 0, MAP));
        List<Unit> swarm = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            assertNull(state(List.of(aerie()), swarm.toArray(Unit[]::new)).problem(aerie(), Project.WITHER, MAP));
            swarm.add(unit(i, UnitType.WITHER, 0, at(20 + i)));
        }
        assertEquals(ProjectProblem.ENOUGH, state(List.of(aerie()), swarm.toArray(Unit[]::new)).problem(aerie(), Project.WITHER, MAP));
        swarm.set(0, unit(0, UnitType.WITHER, 1, at(20)));
        assertNull(state(List.of(aerie()), swarm.toArray(Unit[]::new)).problem(aerie(), Project.WITHER, MAP), "los ajenos, no");
        assertEquals(ProjectProblem.MISSING_REQUIREMENT, state.problem(city(0, HOME, Industry.EMPTY), Project.DRAGON, MAP));
    }

    @Test
    void theyDoNotJoinHerds() {
        GameState state = state(List.of(), unit(1, UnitType.WITHER, 0, at(10)), unit(2, UnitType.WITHER, 0, at(11)));
        assertEquals(List.of(), state.fusions(state.unit(1), MAP));
    }

    // --- Maquinas ---

    @Test
    void botsBombWithoutLeavingHome() {
        City rival = city(1, OUTPOST, Industry.EMPTY).hurt(10);
        List<Unit> army = List.of(unit(1, UnitType.DRAGON, 0, ROOST), unit(3, UnitType.MILITIA, 0, at(12)), unit(4, UnitType.MILITIA, 0, HOME));
        GameState war = new GameState(400, army, List.of(aerie(), rival), 100, List.of(WISE, WISE), List.of(), List.of(0, 0), List.of(), List.of(), Fog.CLEAR);
        assertTrue(Bot.play(match(war), 0, Skill.NORMAL).stream().anyMatch(deed -> deed.strike() != null && deed.strike().attacker() == 1), "el dragon sale a bombardear");
    }
}
