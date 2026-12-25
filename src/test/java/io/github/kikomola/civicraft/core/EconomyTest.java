package io.github.kikomola.civicraft.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.BitSet;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class EconomyTest {
    private static final HexGrid GRID = new HexGrid(16, 11);
    private static final GameSetup SETUP =
            new GameSetup(MapSize.TINY, MapShape.PANGAEA, 0, List.of(Faction.SIROCCO, Faction.BLIZZARD));
    private static final int HOME = GRID.index(4, 5);
    private static final int EAST = GRID.index(5, 5);
    /** En la segunda corona de la ciudad. */
    private static final int NEAR = GRID.index(6, 5);
    /** En la tercera. */
    private static final int FAR = GRID.index(7, 5);
    private static final BoardMap MAP = map();

    /** Pradera con hierro al este de la ciudad. */
    private static BoardMap map() {
        Tile[] tiles = new Tile[GRID.tileCount()];
        Tile meadow = new Tile(Terrain.GRASSLAND, Relief.FLAT, Feature.NONE);
        Arrays.fill(tiles, meadow);
        tiles[EAST] = new Tile(Terrain.GRASSLAND, Relief.HILLS, Feature.NONE).with(Resource.IRON);
        return new BoardMap(GRID, tiles, 0);
    }

    private static City city(int population, Industry industry, Improvement... improvements) {
        return new City(0, 0, HOME, population, 0, GRID.within(HOME, 1), industry, 0, City.MAX_HEALTH, 0, List.of(improvements), 0, Faith.NONE);
    }

    private static City making(Project project, int progress) {
        return city(1, Industry.EMPTY.with(List.of(new Industry.Job(project, -1, progress))));
    }

    private static Industry with(Project... built) {
        Industry industry = Industry.EMPTY;
        for (Project project : built) {
            industry = industry.build(project, HOME);
        }
        return industry;
    }

    private static GameState rich(int emeralds, City city) {
        return new GameState(1, List.of(), List.of(city), 0, List.of(), List.of(), List.of(emeralds), List.of(), List.of(), Fog.CLEAR);
    }

    private static GameState army(int troops, City... cities) {
        return new GameState(1, IntStream.range(0, troops).mapToObj(i -> new Unit(i, UnitType.MILITIA, 0, GRID.index(i % 16, 9 + i / 16), 0)).toList(),
                List.of(cities), 0, List.of(), List.of(), List.of(100), List.of(), List.of(), Fog.CLEAR);
    }

    /** Lo que le falta a lo que se esta haciendo. */
    private static int left(Industry industry) {
        return industry.remaining(industry.queue().getFirst(), Culture.NONE);
    }

    @Test
    void citiesEarnFromPeopleResourcesAndTrade() {
        assertEquals(1, city(1, Industry.EMPTY).emeralds(MAP, Nation.of(Faction.SIROCCO, Research.NONE)));
        assertEquals(3, city(8, Industry.EMPTY).emeralds(MAP, Nation.of(Faction.SIROCCO, Research.NONE)));
        Improvement mine = new Improvement(EAST, Improvement.Kind.MINE, false);
        assertEquals(2, city(1, Industry.EMPTY, mine).emeralds(MAP, Nation.of(Faction.SIROCCO, Research.NONE)));
        assertEquals(1, city(1, Industry.EMPTY, new Improvement(EAST, Improvement.Kind.MINE, true)).emeralds(MAP, Nation.of(Faction.SIROCCO, Research.NONE)));
        assertEquals(4, city(1, with(Project.MARKET)).emeralds(MAP, Nation.of(Faction.SIROCCO, Research.NONE)));
        assertEquals(5, city(1, with(Project.MARKET, Project.HARBOR)).emeralds(MAP, Nation.of(Faction.SIROCCO, Research.NONE)));
    }

    @Test
    void emeraldsPileUpEveryTurn() {
        GameState later = rich(5, city(1, Industry.EMPTY)).endTurn(SETUP, MAP).endTurn(SETUP, MAP);
        assertEquals(7, later.emeraldsOf(0));
        assertEquals(0, later.emeraldsOf(1), "quien no tiene ciudades no gana nada");
    }

    @Test
    void eachTroopBeyondTheFreeOnesCostsTheSame() {
        City town = city(16, with(Project.MARKET)); // da 8
        assertEquals(8, army(GameState.FREE_TROOPS, town).budget(0, Faction.SIROCCO, MAP).income());
        assertEquals(7, army(GameState.FREE_TROOPS + 1, town).budget(0, Faction.SIROCCO, MAP).income());
        assertEquals(6, army(GameState.FREE_TROOPS + 2, town).budget(0, Faction.SIROCCO, MAP).income());
    }

    @Test
    void anOversizedArmyNeverTakesMoreThanHalf() {
        GameState horde = army(25, city(16, with(Project.MARKET)));
        assertEquals(4, horde.budget(0, Faction.SIROCCO, MAP).income());
        GameState later = horde.endTurn(SETUP, MAP);
        assertTrue(later.emeraldsOf(0) > horde.emeraldsOf(0), "lo ahorrado no se toca");
        assertEquals(25, later.units().size(), "nadie se marcha");
        assertEquals(0, army(25).budget(0, Faction.SIROCCO, MAP).income(), "sin ciudades no se debe nada");
    }

    @Test
    void civiliansAndScoutsWorkForFree() {
        City town = city(16, with(Project.MARKET));
        List<Unit> people = IntStream.range(0, 9).mapToObj(i -> new Unit(i, i % 2 == 0 ? UnitType.BUILDER : UnitType.CAMEL_SCOUT, 0, i, 0)).toList();
        assertEquals(0, new GameState(1, people, List.of(town)).budget(0, Faction.SIROCCO, MAP).wages());
    }

    @Test
    void emeraldsFinishUnitsAndBuildings() {
        for (Project project : List.of(Project.VANGUARD, Project.SETTLER, Project.LIBRARY)) {
            City home = making(project, 3);
            int price = rich(0, home).price(home, Faction.SIROCCO);
            assertEquals(3 * (project.cost - 3), price);
            GameState poor = rich(price - 1, home);
            assertSame(poor, poor.buy(HOME, 0, SETUP));
            GameState bought = rich(price + 4, home).buy(HOME, 0, SETUP);
            assertEquals(4, bought.emeraldsOf(0));
            assertEquals(0, left(bought.cityAt(HOME).industry()));
            assertSame(bought, bought.buy(HOME, 0, SETUP), "no se paga dos veces");
        }
        City school = making(Project.LIBRARY, 0);
        assertTrue(rich(500, school).buy(HOME, 0, SETUP).endTurn(SETUP, MAP).cityAt(HOME).industry().has(Project.LIBRARY));
    }

    @Test
    void zonesAndTheRaceForTheEndAreNotForSale() {
        for (Project project : List.of(Project.CAMP, Project.HARBOR, Project.END_PORTAL, Project.ENDER_EYES, Project.EXPEDITION)) {
            City home = making(project, 0);
            assertEquals(-1, rich(9999, home).price(home, Faction.SIROCCO), project.name());
        }
        City home = making(Project.VANGUARD, 0);
        GameState state = rich(500, home);
        assertSame(state, state.buy(HOME, 1, SETUP), "la ciudad es de otro");
    }

    @Test
    void landIsBoughtOneRingAtATime() {
        City home = city(1, Industry.EMPTY);
        GameState state = rich(200, home);
        assertEquals(12, state.frontier(home, MAP).size());
        assertFalse(state.frontier(home, MAP).contains(FAR));
        assertSame(state, state.buyLand(HOME, FAR, 0, SETUP, MAP));
        assertSame(state, state.buyLand(HOME, NEAR, 1, SETUP, MAP));
        int price = state.landPrice(home, NEAR, Faction.SIROCCO, MAP);
        GameState poor = rich(price - 1, home);
        assertSame(poor, poor.buyLand(HOME, NEAR, 0, SETUP, MAP));
        GameState wider = state.buyLand(HOME, NEAR, 0, SETUP, MAP);
        City grown = wider.cityAt(HOME);
        assertTrue(grown.territory().contains(NEAR));
        assertEquals(200 - price, wider.emeraldsOf(0));
        assertSame(wider, wider.buyLand(HOME, NEAR, 0, SETUP, MAP), "ya es suya");
        assertTrue(wider.landPrice(grown, FAR, Faction.SIROCCO, MAP) > wider.landPrice(grown, GRID.index(6, 4), Faction.SIROCCO, MAP));
        assertTrue(wider.landPrice(grown, GRID.index(6, 4), Faction.SIROCCO, MAP) > price, "cada una encarece las siguientes");
        assertEquals(home.turnsToExpand(), grown.turnsToExpand(), "comprar no retrasa la que llega sola");
    }

    @Test
    void landOfOthersIsNotForSale() {
        City home = city(1, Industry.EMPTY);
        City rival = new City(1, 0, FAR, 1, 0, GRID.within(FAR, 1));
        GameState state = new GameState(1, List.of(), List.of(home, rival), 0, List.of(), List.of(), List.of(500), List.of(), List.of(), Fog.CLEAR);
        assertFalse(state.frontier(home, MAP).contains(NEAR));
        assertSame(state, state.buyLand(HOME, NEAR, 0, SETUP, MAP));
    }

    @Test
    void botsSpendWhatTheyHave() {
        Match match = Match.start(Board.of(new GameSetup(MapSize.TINY, MapShape.PANGAEA, 7, List.of(Faction.SIROCCO, Faction.BLIZZARD))));
        int spent = 0;
        for (int turn = 0; turn < 40 && match.outcome() == null; turn++) {
            for (int player = 0; player < 2; player++) {
                int before = match.state().emeraldsOf(player);
                List<Deed> deeds = Bot.play(match, player);
                match = deeds.isEmpty() ? match : deeds.getLast().after();
                spent += before - match.state().emeraldsOf(player);
            }
            match = match.endTurn().match();
        }
        assertTrue(spent > 100, "gastado: " + spent);
    }

    @Test
    void rivalsCannotSeeTheHoard() {
        GameState state = new GameState(1, List.of(), List.of(), 0, List.of(), List.of(), List.of(7, 9), List.of(), List.of(), Fog.CLEAR);
        GameState view = Knowledge.NONE.observing(1, state, new BitSet(), GRID.tileCount()).view(1, state, GRID);
        assertEquals(9, view.emeraldsOf(1));
        assertEquals(0, view.emeraldsOf(0));
    }
}
