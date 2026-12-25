package io.github.kikomola.civicraft.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class CombatTest {
    private static final HexGrid GRID = new HexGrid(16, 11);
    private static final GameSetup SETUP =
            new GameSetup(MapSize.TINY, MapShape.PANGAEA, 0, List.of(Faction.SIROCCO, Faction.BLIZZARD));
    private static final Tile FLAT = new Tile(Terrain.GRASSLAND, Relief.FLAT, Feature.NONE);
    private static final int HOME = GRID.index(4, 5);
    private static final int NEXT = GRID.index(5, 5);
    private static final int FAR = GRID.index(6, 5);

    /** Pradera llana con una casilla distinta en {@link #NEXT}. */
    private static BoardMap map(Tile next) {
        Tile[] tiles = new Tile[GRID.tileCount()];
        Arrays.fill(tiles, FLAT);
        tiles[NEXT] = next;
        return new BoardMap(GRID, tiles, 0);
    }

    private static final BoardMap MAP = map(FLAT);

    private static Unit unit(int id, UnitType type, int owner, int tile) {
        return new Unit(id, type, owner, tile, type.movement);
    }

    private static Unit wounded(Unit unit, int health) {
        return unit.hurt(unit.health() - health);
    }

    private static GameState state(Unit... units) {
        return new GameState(1, List.of(units), List.of());
    }

    private static City city(int population, int health) {
        return new City(1, 0, NEXT, population, 0, List.of(NEXT, FAR), new Industry(
                List.of(new Industry.Job(Project.SCOUT, -1, 3)), Map.of(Project.GRANARY, NEXT), Map.of()), 1, health, 0);
    }

    private static Strike strike(GameState state, int target, BoardMap map) {
        return state.strike(state.unit(0), target, SETUP, map);
    }

    @Test
    void equalsTradeEvenlyAndStrengthTerrainAndWoundsMatter() {
        GameState even = state(unit(0, UnitType.MILITIA, 0, HOME), unit(1, UnitType.MILITIA, 1, NEXT));
        Strike strike = strike(even, NEXT, MAP);
        assertEquals(30, strike.dealt());
        assertEquals(30, strike.taken());
        GameState after = even.apply(strike);
        assertEquals(70, after.unit(0).health());
        assertEquals(70, after.unit(1).health());
        assertEquals(0, after.unit(0).movesLeft(), "atacar gasta el movimiento");
        assertNull(strike(after, NEXT, MAP));

        Strike uphill = strike(even, NEXT, map(new Tile(Terrain.GRASSLAND, Relief.HILLS, Feature.FOREST)));
        assertTrue(uphill.dealt() < 30 && uphill.taken() > 30);
        Strike strong = strike(state(unit(0, UnitType.IRON_GOLEM, 0, HOME), even.unit(1)), NEXT, MAP);
        assertTrue(strong.dealt() > 50 && strong.taken() < 20);
        Strike weak = strike(state(wounded(even.unit(0), 40), even.unit(1)), NEXT, MAP);
        assertTrue(weak.dealt() < 30 && weak.taken() > 30);
    }

    @Test
    void theWinnerOfAMeleeTakesTheTile() {
        GameState state = state(wounded(unit(0, UnitType.MILITIA, 0, HOME), 5), wounded(unit(1, UnitType.MILITIA, 1, NEXT), 5));
        Strike strike = strike(state, NEXT, MAP);
        assertTrue(strike.targetFalls());
        assertFalse(strike.attackerFalls(), "quien gana sobrevive");
        GameState after = state.apply(strike);
        assertNull(after.unit(1));
        assertEquals(NEXT, after.unit(0).tile());
        assertEquals(1, after.unit(0).health());
        assertFalse(after.isAlive(1));

        GameState lost = state(wounded(unit(0, UnitType.CAMEL_SCOUT, 0, HOME), 5), unit(1, UnitType.IRON_GOLEM, 1, NEXT));
        after = lost.apply(strike(lost, NEXT, MAP));
        assertNull(after.unit(0));
        assertTrue(after.unit(1).health() < 100);
    }

    @Test
    void rangedUnitsHitFromAfarWithoutAnswerAndStayPut() {
        GameState state = state(unit(0, UnitType.SNOW_GOLEM, 0, HOME), wounded(unit(1, UnitType.SETTLER, 1, NEXT), 100),
                wounded(unit(2, UnitType.MILITIA, 1, FAR), 5));
        Strike strike = strike(state, FAR, MAP);
        assertEquals(HOME, strike.from());
        assertEquals(0, strike.taken());
        GameState after = state.apply(strike);
        assertNull(after.unit(2));
        assertEquals(HOME, after.unit(0).tile());
    }

    @Test
    void attackersApproachOnlyIfTheyKeepMovement() {
        GameState near = state(unit(0, UnitType.MILITIA, 0, HOME), unit(1, UnitType.MILITIA, 1, FAR));
        Strike strike = strike(near, FAR, MAP);
        assertEquals(1, GRID.distance(strike.from(), FAR));
        assertEquals(strike.from(), near.apply(strike).unit(0).tile());
        assertNull(strike(state(near.unit(0), unit(1, UnitType.MILITIA, 1, GRID.index(7, 5))), GRID.index(7, 5), MAP));
    }

    @Test
    void civiliansDoNotFightAndAreCaptured() {
        GameState state = state(unit(0, UnitType.MILITIA, 0, HOME), unit(1, UnitType.SETTLER, 1, NEXT));
        assertNull(state.strike(state.unit(1), HOME, SETUP, MAP));
        assertNull(strike(state, HOME, MAP), "no se ataca a uno mismo");
        GameState after = state.apply(strike(state, NEXT, MAP));
        assertEquals(0, after.unit(1).owner());
        assertEquals(NEXT, after.unit(1).tile());
        assertEquals(HOME, after.unit(0).tile());
        assertTrue(after.endTurn(SETUP, MAP).unit(1).needsOrders());
    }

    @Test
    void citiesProtectTheirGarrisonUntilTheyFall() {
        GameState state = new GameState(1, List.of(unit(0, UnitType.MILITIA, 0, HOME),
                wounded(unit(1, UnitType.MILITIA, 1, NEXT), 10)), List.of(city(3, 200)));
        Strike strike = strike(state, NEXT, MAP);
        assertEquals(21, state.cityAt(NEXT).strength(state.unit(1), Nation.of(Faction.SIROCCO, Research.NONE)), "10, la mitad de los habitantes y la mitad de la guarnicion");
        assertEquals(20, city(20, 200).strength(null, Nation.of(Faction.SIROCCO, Research.NONE)));
        assertEquals(20, city(40, 200).strength(null, Nation.of(Faction.SIROCCO, Research.NONE)), "los habitantes no la hacen inexpugnable");
        assertTrue(strike.dealt() < 30 && strike.taken() > 30);
        GameState after = state.apply(strike);
        assertEquals(10, after.unit(1).health());
        assertEquals(200 - strike.dealt(), after.cityAt(NEXT).health());
        assertEquals(1, after.cityAt(NEXT).owner());
        assertEquals(City.MAX_HEALTH, after.endTurn(SETUP, MAP).cityAt(NEXT).health());
    }

    @Test
    void capturedCitiesChangeHandsButKeepWhatWasBuilt() {
        GameState state = new GameState(1, List.of(unit(0, UnitType.MILITIA, 0, HOME),
                unit(1, UnitType.SETTLER, 1, NEXT)), List.of(city(3, 5)));
        GameState after = state.apply(strike(state, NEXT, MAP));
        City city = after.cityAt(NEXT);
        assertEquals(0, city.owner());
        assertEquals(1, city.founder());
        assertEquals(2, city.population());
        assertEquals(100, city.health());
        assertTrue(city.industry().has(Project.GRANARY));
        assertTrue(city.industry().queue().isEmpty());
        assertFalse(city.looksLike(state.cityAt(NEXT)), "cambia la bandera");
        assertEquals(NEXT, after.unit(0).tile());
        assertNull(after.unit(1));
        assertEquals(List.of(city), after.idleCities(0));
    }

    @Test
    void rangedUnitsWearACityDownButCannotTakeIt() {
        GameState state = new GameState(1, List.of(unit(0, UnitType.SNOW_GOLEM, 0, HOME)), List.of(city(3, 5)));
        GameState after = state.apply(strike(state, NEXT, MAP));
        assertEquals(1, after.cityAt(NEXT).owner());
        assertEquals(0, after.cityAt(NEXT).health());
        GameState empty = new GameState(1, state.units(), after.cities());
        assertNull(strike(empty, NEXT, MAP));
        GameState militia = new GameState(1, List.of(unit(0, UnitType.MILITIA, 0, HOME)), after.cities());
        assertEquals(0, militia.apply(strike(militia, NEXT, MAP)).cityAt(NEXT).owner());
    }

    @Test
    void restingHealsMoreAtHome() {
        Unit hurt = wounded(unit(0, UnitType.MILITIA, 1, HOME), 50);
        GameState state = new GameState(1, List.of(hurt, new Unit(1, UnitType.MILITIA, 1, NEXT, 2, Order.NONE, 50),
                new Unit(2, UnitType.MILITIA, 1, FAR, 2, Order.NONE, 50),
                new Unit(3, UnitType.MILITIA, 1, GRID.index(8, 8), 1, Order.NONE, 50)), List.of(city(3, 200)));
        GameState after = state.endTurn(SETUP, MAP);
        assertEquals(List.of(60, 70, 65, 50), after.units().stream().limit(4).map(Unit::health).toList());
        assertNotNull(after.cityAt(NEXT));
        assertEquals(Order.NONE, unit(0, UnitType.MILITIA, 1, HOME).with(Order.SLEEP).hurt(1).order(), "un golpe despierta");
    }
}
