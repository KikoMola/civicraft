package io.github.kikomola.civicraft.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

/** Las chispas: hacer algo concreto abarata su tecnologia. */
class EurekaTest {
    private static final HexGrid GRID = new HexGrid(24, 11);
    private static final GameSetup SETUP = new GameSetup(MapSize.TINY, MapShape.PANGAEA, 0, List.of(Faction.SIROCCO, Faction.BLIZZARD));
    private static final int HOME = GRID.index(4, 5);
    private static final int EAST = GRID.index(5, 5);
    private static final int WEST = GRID.index(3, 5);
    private static final int FAR = GRID.index(12, 5);
    private static final BoardMap MAP = map();

    /** Pradera con hierro al este de la ciudad y dos casillas de mar mas alla. */
    private static BoardMap map() {
        Tile[] tiles = new Tile[GRID.tileCount()];
        Arrays.fill(tiles, new Tile(Terrain.GRASSLAND, Relief.FLAT, Feature.NONE));
        tiles[EAST] = new Tile(Terrain.GRASSLAND, Relief.HILLS, Feature.NONE, Resource.IRON);
        tiles[FAR] = new Tile(Terrain.COAST, Relief.FLAT, Feature.NONE);
        tiles[GRID.index(13, 5)] = new Tile(Terrain.COAST, Relief.FLAT, Feature.NONE);
        return new BoardMap(GRID, tiles, 0);
    }

    private static City city(int owner, int tile, int population, Map<Project, Integer> built, int walls, Improvement... improvements) {
        List<Integer> land = new ArrayList<>(List.of(tile));
        for (int d = 0; d < HexGrid.DIRECTIONS; d++) {
            land.add(GRID.neighbor(tile, d));
        }
        return new City(owner, 0, tile, population, 0, land, new Industry(List.of(), built, Map.of()), owner, City.MAX_HEALTH, walls,
                List.of(improvements), 0, Faith.NONE);
    }

    private static Match match(List<City> cities, List<Integer> emeralds, Unit... units) {
        GameState state = new GameState(1, List.of(units), cities, 100, List.of(Research.NONE, Research.NONE), List.of(), emeralds, List.of(), List.of(), Fog.CLEAR);
        return Match.resume(new Board(SETUP, MAP, new TerrainShape(MAP)), state, List.of(), null);
    }

    private static Unit unit(int id, UnitType type, int owner, int tile) {
        return new Unit(id, type, owner, tile, type.movement);
    }

    private static Set<Technology> sparks(Match match, int player) {
        return match.state().research(player).study().sparks();
    }

    @Test
    void aSparkMakesItsTechnologyCheaper() {
        Research research = Research.NONE.sparked(Technology.IRRIGATION);
        assertEquals(21, research.study().cost(Technology.IRRIGATION));
        assertEquals(Technology.WRITING.cost(), research.study().cost(Technology.WRITING));
        assertEquals(8, Research.NONE.sparked(Technology.MINING).study().cost(Technology.MINING), "lo que no es exacto se redondea hacia arriba");
        assertSame(research, research.sparked(Technology.IRRIGATION));
        Research miner = Research.knowing(List.of(Technology.MINING));
        assertSame(miner, miner.sparked(Technology.MINING), "a buenas horas");
        assertEquals(1, Research.NONE.sparked(Technology.MINING).planning(Technology.MINING, false).study().turnsFor(Technology.MINING, 8));
    }

    @Test
    void whatWasSpentBeforeTheSparkIsNotLost() {
        Research almost = Research.NONE.planning(Technology.MINING, false).advanced(11).sparked(Technology.MINING);
        assertEquals(0, almost.study().remaining(Technology.MINING));
        Research done = almost.advanced(2);
        assertTrue(done.has(Technology.MINING));
        assertEquals(5, done.study().spare(), "los 3 que sobraban y los 2 del turno");
    }

    @Test
    void theyComeFromHowThingsStand() {
        Match match = match(List.of(city(0, HOME, 3, Map.of(Project.GRANARY, HOME), 0, new Improvement(EAST, Improvement.Kind.MINE, false),
                new Improvement(WEST, Improvement.Kind.FARM, false))), List.of(70, 0), unit(1, UnitType.MILITIA, 1, GRID.index(20, 5)));
        assertEquals(Set.of(Technology.POTTERY, Technology.MINING, Technology.MASONRY, Technology.MILLING, Technology.COINAGE, Technology.SMELTING), sparks(match, 0));
        assertEquals(Set.of(), sparks(match, 1), "a cada uno, lo suyo");
        assertEquals(new Eureka(1, 2), Eureka.of(Technology.IRRIGATION, match.view(0), 0, MAP));
        assertFalse(Eureka.of(Technology.WRITING, match.view(0), 0, MAP).isLit(), "hay alguien, pero no lo sabe");
        assertTrue(Eureka.of(Technology.WRITING, match.state(), 0, MAP).isLit());
    }

    @Test
    void theyAreKeptEvenIfThingsChange() {
        Match rich = match(List.of(city(0, HOME, 3, Map.of(), 0)), List.of(70, 0));
        Match poor = rich.with(new GameState(1, List.of(), List.of(city(0, HOME, 1, Map.of(), 0)), 100, rich.state().research(), List.of(), List.of(0, 0),
                List.of(), List.of(), Fog.CLEAR));
        assertTrue(sparks(poor, 0).containsAll(Set.of(Technology.POTTERY, Technology.COINAGE)));
        assertFalse(sparks(poor, 0).contains(Technology.ENDER_CHESTS));
    }

    @Test
    void aBigPurchaseSparksEnderChests() {
        Match rich = match(List.of(city(0, HOME, 3, Map.of(), 0)), List.of(250, 0));
        Match spent = rich.with(new GameState(1, List.of(), rich.state().cities(), 100, rich.state().research(), List.of(), List.of(50, 0), List.of(), List.of(), Fog.CLEAR));
        assertTrue(sparks(spent, 0).contains(Technology.ENDER_CHESTS));
    }

    @Test
    void breakingAWallAndSinkingAShipCountForWhoDoesIt() {
        Match siege = match(List.of(city(1, HOME, 3, Map.of(Project.WALLS, HOME), 1)), List.of(), unit(1, UnitType.WARDEN, 0, WEST));
        Match broken = siege.attack(1, HOME, 0);
        assertEquals(0, broken.state().cityAt(HOME).walls());
        assertTrue(sparks(broken, 0).contains(Technology.RESONANCE));
        assertFalse(sparks(broken, 1).contains(Technology.RESONANCE));

        Unit wreck = unit(2, UnitType.GUARDIAN, 1, FAR).hurt(99);
        Match sea = match(List.of(), List.of(), unit(1, UnitType.GUARDIAN, 0, GRID.index(13, 5)), wreck).attack(1, FAR, 0);
        assertTrue(sea.state().unit(2) == null && sparks(sea, 0).contains(Technology.MONUMENTS));
    }

    @Test
    void rivalsDoNotSeeThem() {
        Match match = match(List.of(city(0, HOME, 3, Map.of(), 0)), List.of(70, 0), unit(1, UnitType.MILITIA, 1, WEST));
        assertEquals(Set.of(), match.view(1).research(0).study().sparks());
    }
}
