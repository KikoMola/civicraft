package io.github.kikomola.civicraft.core;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.BitSet;
import java.util.List;

import org.junit.jupiter.api.Test;

class RoadTest {
    private static final HexGrid GRID = new HexGrid(24, 11);
    private static final GameSetup SETUP = new GameSetup(MapSize.TINY, MapShape.PANGAEA, 0, List.of(Faction.SIROCCO, Faction.BLIZZARD));
    private static final Tile MEADOW = new Tile(Terrain.GRASSLAND, Relief.FLAT, Feature.NONE);
    private static final Tile WOODS = new Tile(Terrain.GRASSLAND, Relief.HILLS, Feature.FOREST);
    private static final Tile PEAK = new Tile(Terrain.GRASSLAND, Relief.MOUNTAIN, Feature.NONE);
    private static final int ROW = 5;
    private static final int WEST = at(3);
    private static final int EAST = at(8);

    private static int at(int col) {
        return GRID.index(col, ROW);
    }

    /** Un pasillo de una casilla de ancho entre montanas, todo de colinas con bosque. */
    private static BoardMap corridor() {
        Tile[] tiles = new Tile[GRID.tileCount()];
        Arrays.setAll(tiles, tile -> GRID.row(tile) == ROW ? WOODS : PEAK);
        return new BoardMap(GRID, tiles, 0);
    }

    private static City city(int owner, int tile) {
        return new City(owner, 0, tile, 1, 0, List.of(tile));
    }

    private static GameState state(Research research, List<Road> roads, List<City> cities, Unit... units) {
        return new GameState(1, List.of(units), cities, 9, List.of(research, Research.NONE), List.of(), List.of(), List.of(), roads, Fog.CLEAR);
    }

    private static List<Road> stretch(boolean rails, int from, int to) {
        return java.util.stream.IntStream.rangeClosed(from, to).mapToObj(col -> new Road(at(col), 0, rails)).toList();
    }

    private static final List<City> PAIR = List.of(city(0, WEST), city(0, EAST));

    @Test
    void aCityOpensAStretchEveryTurnTowardsTheOther() {
        BoardMap map = corridor();
        GameState now = state(Research.knowing(List.of(Technology.TRAILS)), List.of(), PAIR);
        for (int built = 1; built <= 4; built++) {
            now = now.endTurn(SETUP, map);
            assertEquals(stretch(false, 8 - built, 7), now.roads(), "sale de la mas nueva");
        }
        GameState done = now.endTurn(SETUP, map);
        assertSame(now.roads(), done.roads(), "ya estan unidas");
    }

    @Test
    void nobodyOpensRoadsWithoutKnowingHow() {
        assertTrue(state(Research.NONE, List.of(), PAIR).endTurn(SETUP, corridor()).roads().isEmpty());
        GameState alone = state(Research.knowing(List.of(Technology.TRAILS)), List.of(), List.of(city(0, WEST), city(1, EAST)));
        assertTrue(alone.endTurn(SETUP, corridor()).roads().isEmpty(), "la otra no es suya");
    }

    @Test
    void theyDoNotCrossSomeoneElsesLand() {
        City fence = city(1, at(6));
        GameState cut = state(Research.knowing(List.of(Technology.TRAILS)), List.of(), List.of(city(0, WEST), fence, city(0, EAST)));
        // Por el otro lado del tablero queda demasiado lejos.
        assertTrue(cut.endTurn(SETUP, corridor()).roads().isEmpty());
    }

    @Test
    void railsReplaceTheOldRoads() {
        BoardMap map = corridor();
        GameState now = state(Research.knowing(List.of(Technology.TRAILS, Technology.RAILWAYS)), stretch(false, 4, 7), PAIR);
        now = now.endTurn(SETUP, map);
        assertEquals(1, now.roads().stream().filter(Road::rails).count());
        for (int i = 0; i < 3; i++) {
            now = now.endTurn(SETUP, map);
        }
        assertEquals(stretch(true, 4, 7), now.roads());
    }

    @Test
    void alongARoadEveryStepCostsOne() {
        BoardMap map = corridor();
        Unit walker = new Unit(0, UnitType.MILITIA, 0, WEST, 2);
        GameState wild = state(Research.NONE, List.of(), PAIR, walker);
        assertFalse(wild.reachable(walker, map, Faction.SIROCCO).containsKey(at(5)));
        GameState paved = state(Research.NONE, stretch(false, 4, 7), PAIR, walker);
        assertTrue(paved.reachable(walker, map, Faction.SIROCCO).containsKey(at(5)), "las calles tambien son camino");
        assertFalse(paved.reachable(walker, map, Faction.SIROCCO).containsKey(at(6)));
        Unit enemy = new Unit(1, UnitType.MILITIA, 1, at(5), 2);
        GameState raid = state(Research.NONE, stretch(false, 4, 7), PAIR, enemy);
        assertTrue(raid.reachable(enemy, map, Faction.BLIZZARD).containsKey(at(7)), "los usa cualquiera");
    }

    @Test
    void byRailItIsOneMoveFromCityToCity() {
        BoardMap map = corridor();
        Unit walker = new Unit(0, UnitType.MILITIA, 0, WEST, 2);
        assertFalse(state(Research.NONE, stretch(false, 4, 7), PAIR, walker).reachable(walker, map, Faction.SIROCCO).containsKey(EAST));
        GameState railed = state(Research.NONE, stretch(true, 4, 7), PAIR, walker);
        assertTrue(railed.reachable(walker, map, Faction.SIROCCO).containsKey(EAST));
        assertArrayEquals(new int[] {EAST}, Road.stations(railed, WEST, 0, GRID));
        Unit thief = new Unit(1, UnitType.MILITIA, 1, at(6), 2);
        assertFalse(state(Research.NONE, stretch(true, 4, 7), PAIR, walker, thief).reachable(walker, map, Faction.SIROCCO).containsKey(EAST),
                "hay alguien en la via");
        Unit friend = new Unit(1, UnitType.MILITIA, 0, at(6), 2);
        assertTrue(state(Research.NONE, stretch(true, 4, 7), PAIR, walker, friend).reachable(walker, map, Faction.SIROCCO).containsKey(EAST));
        Unit guest = new Unit(0, UnitType.MILITIA, 1, WEST, 2);
        assertFalse(state(Research.NONE, stretch(true, 4, 7), PAIR, guest).reachable(guest, map, Faction.BLIZZARD).containsKey(EAST), "no son sus ciudades");
    }

    @Test
    void oneOnlyKnowsTheRoadsOneHasSeen() {
        GameState all = state(Research.NONE, stretch(false, 4, 7), PAIR);
        BitSet seen = new BitSet();
        seen.set(at(6));
        Knowledge rival = Knowledge.NONE.observing(1, all, seen, GRID.tileCount());
        assertEquals(stretch(false, 6, 6), rival.roads());
        assertEquals(4, Knowledge.NONE.observing(0, all, new BitSet(), GRID.tileCount()).roads().size(), "los propios se conocen siempre");
        // Lo que ya no ve lo recuerda como estaba.
        GameState later = state(Research.NONE, stretch(true, 4, 7), PAIR);
        assertEquals(stretch(false, 6, 6), rival.observing(1, later, new BitSet(), GRID.tileCount()).roads());
        assertEquals(stretch(true, 6, 6), rival.observing(1, later, seen, GRID.tileCount()).roads());
    }

    @Test
    void sawmillsGoAmongTheTrees() {
        assertEquals(Improvement.Kind.SAWMILL, Improvement.fitting(WOODS, Faction.SIROCCO));
        assertEquals(Improvement.Kind.SAWMILL, Improvement.fitting(new Tile(Terrain.PLAINS, Relief.FLAT, Feature.JUNGLE), Faction.SIROCCO));
        assertNull(Improvement.fitting(new Tile(Terrain.GRASSLAND, Relief.FLAT, Feature.MARSH), Faction.SIROCCO));
        assertEquals(Improvement.Kind.FARM, Improvement.fitting(MEADOW, Faction.SIROCCO));
        assertFalse(Research.NONE.allows(Improvement.Kind.SAWMILL));
        assertTrue(Research.knowing(List.of(Technology.FORESTRY)).allows(Improvement.Kind.SAWMILL));
    }
}
