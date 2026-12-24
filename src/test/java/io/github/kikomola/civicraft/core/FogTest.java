package io.github.kikomola.civicraft.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.BitSet;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class FogTest {
    private static final HexGrid GRID = new HexGrid(24, 11);
    private static final GameSetup SETUP =
            new GameSetup(MapSize.TINY, MapShape.PANGAEA, 0, List.of(Faction.SIROCCO, Faction.BLIZZARD));
    private static final Tile MEADOW = new Tile(Terrain.GRASSLAND, Relief.FLAT, Feature.NONE);
    private static final Tile FOREST = new Tile(Terrain.GRASSLAND, Relief.FLAT, Feature.FOREST);
    private static final Tile HILL = new Tile(Terrain.GRASSLAND, Relief.HILLS, Feature.NONE);
    private static final Tile WOODED_HILL = new Tile(Terrain.GRASSLAND, Relief.HILLS, Feature.FOREST);
    private static final Tile MOUNTAIN = new Tile(Terrain.GRASSLAND, Relief.MOUNTAIN, Feature.NONE);

    /** Casilla de la fila central, donde pasa todo. */
    private static int at(int col) {
        return GRID.index(col, 5);
    }

    /** Pradera con columnas enteras de otro terreno. */
    private static BoardMap map(Map<Integer, Tile> columns) {
        Tile[] tiles = new Tile[GRID.tileCount()];
        Arrays.fill(tiles, MEADOW);
        columns.forEach((col, tile) -> {
            for (int row = 0; row < GRID.rows(); row++) {
                tiles[GRID.index(col, row)] = tile;
            }
        });
        return new BoardMap(GRID, tiles, 0);
    }

    private static Unit unit(int id, UnitType type, int owner, int tile) {
        return new Unit(id, type, owner, tile, type.movement);
    }

    private static City city(int owner, int tile, int population) {
        return new City(owner, 0, tile, population, 0, List.of(tile));
    }

    private static Match match(BoardMap map, List<City> cities, Unit... units) {
        return Match.resume(new Board(SETUP, map, new TerrainShape(map)), new GameState(1, List.of(units), cities), List.of(), null);
    }

    private static BitSet look(Map<Integer, Tile> columns, UnitType type) {
        return Sight.from(at(4), unit(0, type, 0, at(4)), new GameState(1, List.of(), List.of()), map(columns));
    }

    @Test
    void onOpenGroundUnitsSeeEverythingInRange() {
        assertEquals(19, look(Map.of(), UnitType.MILITIA).cardinality());
        assertEquals(37, look(Map.of(), UnitType.CAMEL_SCOUT).cardinality());
    }

    @Test
    void sightWrapsAroundTheMap() {
        BoardMap map = map(Map.of());
        BitSet seen = Sight.from(at(0), unit(0, UnitType.MILITIA, 0, at(0)), new GameState(1, List.of(), List.of()), map);
        assertTrue(seen.get(at(23)));
        assertTrue(seen.get(at(22)));
        assertFalse(seen.get(at(21)));
    }

    @Test
    void obstaclesHideWhatIsBehindThem() {
        for (Tile obstacle : List.of(FOREST, HILL, WOODED_HILL, MOUNTAIN)) {
            BitSet seen = look(Map.of(5, obstacle), UnitType.MILITIA);
            assertTrue(seen.get(at(5)), "el propio obstaculo se ve: " + obstacle);
            assertFalse(seen.get(at(6)), "tapa lo de detras: " + obstacle);
        }
    }

    /** Lo que se ve desde cada casilla se guarda entre un estado y otro: solo vale mientras no se construya. */
    @Test
    void buildingOpensTheView() {
        BoardMap map = map(Map.of(5, FOREST));
        List<Unit> watcher = List.of(unit(0, UnitType.MILITIA, 0, at(4)));
        GameState wild = new GameState(1, watcher, List.of());
        GameState built = new GameState(1, watcher, List.of(city(1, at(5), 1)));
        assertFalse(Sight.of(0, wild, map).get(at(6)));
        assertTrue(Sight.of(0, built, map).get(at(6)));
        assertFalse(Sight.of(0, wild, map).get(at(6)), "ni vale para otro estado");
    }

    @Test
    void highGroundLooksOverLowObstacles() {
        assertTrue(look(Map.of(4, HILL, 5, FOREST), UnitType.MILITIA).get(at(6)));
        assertTrue(look(Map.of(4, HILL, 5, HILL), UnitType.MILITIA).get(at(6)));
        assertFalse(look(Map.of(4, HILL, 5, WOODED_HILL), UnitType.MILITIA).get(at(6)));
        assertFalse(look(Map.of(4, HILL, 5, MOUNTAIN), UnitType.MILITIA).get(at(6)));
        assertTrue(look(Map.of(5, MOUNTAIN), UnitType.GHAST).get(at(6)));
    }

    @Test
    void mountainsStandOutOverLowerObstacles() {
        assertTrue(look(Map.of(5, FOREST, 6, MOUNTAIN), UnitType.MILITIA).get(at(6)));
        assertFalse(look(Map.of(5, FOREST, 6, MOUNTAIN), UnitType.CAMEL_SCOUT).get(at(7)));
    }

    @Test
    void hiddenUnitsAreLeftOutOfTheView() {
        Match match = match(map(Map.of(5, MOUNTAIN)), List.of(), unit(0, UnitType.MILITIA, 0, at(4)),
                unit(1, UnitType.MILITIA, 1, at(6)), unit(2, UnitType.MILITIA, 1, at(3)));
        assertNull(match.view(0).unit(1));
        assertNotNull(match.view(0).unit(2));
        assertNotNull(match.view(1).unit(1));
        assertNull(match.strike(0, at(6), 0));
    }

    @Test
    void exploredGroundIsRememberedAfterLeaving() {
        Match match = match(map(Map.of()), List.of(), unit(0, UnitType.GHAST, 0, at(4)));
        match = match.move(0, at(7), 0);
        assertEquals(at(7), match.state().unit(0).tile());
        assertTrue(match.view(0).fog().isExplored(at(1)));
        assertFalse(match.view(0).fog().isVisible(at(1)));
        assertTrue(match.view(0).fog().isVisible(at(10)));
        assertFalse(match.view(1).fog().isExplored(at(4)));
    }

    @Test
    void whatIsSeenOnTheWayIsExploredToo() {
        Match before = match(map(Map.of()), List.of(), unit(0, UnitType.CAMEL_SCOUT, 0, at(4)));
        Match after = before.move(0, at(7), 0);
        BitSet along = new BitSet();
        for (int col = 4; col <= 7; col++) {
            along.or(Sight.from(at(col), unit(0, UnitType.CAMEL_SCOUT, 0, at(col)), after.state(), after.board().map()));
        }
        assertEquals(along, after.view(0).fog().explored());
    }

    @Test
    void unitsOnlyGoWhereTheirOwnerHasExplored() {
        Match match = match(map(Map.of(5, MOUNTAIN)), List.of(), unit(0, UnitType.GHAST, 0, at(4)));
        assertFalse(match.view(0).fog().isExplored(at(8)));
        assertSame(match, match.move(0, at(8), 0));
        assertFalse(match.view(0).reachable(match.view(0).unit(0), match.board().map(), Faction.SIROCCO).containsKey(at(8)));
    }

    /** Un miliciano rival se planta tras el bosque, en terreno que el jugador 0 exploro pero ya no ve. */
    private static Match ambush() {
        BoardMap map = map(Map.of(6, FOREST));
        Match match = match(map, List.of(), unit(0, UnitType.GHAST, 0, at(6)), unit(1, UnitType.MILITIA, 1, at(20)));
        match = match.with(new GameState(1, List.of(unit(2, UnitType.CAMEL_SCOUT, 0, at(5)), unit(1, UnitType.MILITIA, 1, at(20))), List.of()));
        return match.with(new GameState(1, List.of(unit(2, UnitType.CAMEL_SCOUT, 0, at(5)), unit(1, UnitType.MILITIA, 1, at(7))), List.of()));
    }

    @Test
    void bumpingIntoSomeoneHiddenStopsTheUnit() {
        Match match = ambush();
        assertNull(match.view(0).unit(1));
        Match after = match.move(2, at(7), 0);
        Unit scout = after.state().unit(2);
        assertTrue(scout.tile() != at(7) && scout.tile() != at(5));
        assertEquals(1, GRID.distance(scout.tile(), at(7)));
        assertNotNull(after.view(0).unit(1));
    }

    @Test
    void citiesAreRememberedAsTheyWere() {
        BoardMap map = map(Map.of());
        Match match = match(map, List.of(city(1, at(6), 2)), unit(0, UnitType.MILITIA, 0, at(4)));
        assertEquals(2, match.view(0).cityAt(at(6)).population());
        match = match.with(new GameState(2, List.of(unit(0, UnitType.MILITIA, 0, at(15))), List.of(city(1, at(6), 2))));
        match = match.with(new GameState(3, match.state().units(), List.of(city(1, at(6), 5), city(1, at(10), 1))));
        assertEquals(2, match.view(0).cityAt(at(6)).population());
        assertNull(match.view(0).cityAt(at(10)));
        assertEquals(5, match.view(1).cityAt(at(6)).population());
        assertNull(match.strike(0, at(6), 0));
        match = match.with(new GameState(4, List.of(unit(0, UnitType.MILITIA, 0, at(5))), match.state().cities()));
        assertEquals(5, match.view(0).cityAt(at(6)).population());
    }

    @Test
    void ownersAlwaysKnowWhenTheyLoseACity() {
        Match match = match(map(Map.of()), List.of(city(0, at(6), 2)));
        match = match.with(new GameState(2, List.of(), List.of(city(1, at(6), 1))));
        assertEquals(1, match.view(0).cityAt(at(6)).owner());
        assertFalse(match.view(0).fog().isVisible(at(6)));
    }

    @Test
    void foundingNextToAHiddenCityRevealsIt() {
        Match match = match(map(Map.of(5, MOUNTAIN)), List.of(city(1, at(7), 1)), unit(0, UnitType.SETTLER, 0, at(4)));
        assertNull(match.view(0).cityAt(at(7)));
        assertNull(match.view(0).foundingProblem(match.state().unit(0), match.board().map()));
        Match after = match.foundCity(0, 0);
        assertSame(match.state(), after.state());
        assertEquals(FoundingProblem.TOO_CLOSE, after.view(0).foundingProblem(after.state().unit(0), after.board().map()));
        assertSame(after, after.foundCity(0, 0));
    }

    @Test
    void citiesWatchTheSurroundingsOfTheirTerritory() {
        Match match = match(map(Map.of()), List.of(new City(0, 0, at(6), 1, 0, List.of(at(6), at(7)))));
        assertEquals(10, match.view(0).fog().visible().cardinality());
        assertTrue(match.view(0).fog().isVisible(at(8)));
        assertFalse(match.view(0).fog().isVisible(at(9)));
    }

    @Test
    void savedKnowledgeSurvives() {
        Match match = match(map(Map.of()), List.of(), unit(0, UnitType.GHAST, 0, at(4))).move(0, at(7), 0);
        Match loaded = Match.resume(match.board(), match.state(), match.knowledge(), null);
        assertEquals(match, loaded);
        assertFalse(Match.resume(match.board(), match.state(), List.of(), null).view(0).fog().isExplored(at(1)));
    }

    // --- Lo que se ve hacer a los demas ---

    /** Un miliciano propio a la izquierda y otro del rival a la distancia dada. */
    private static Match facing(Map<Integer, Tile> columns, UnitType rival, int distance) {
        return match(map(columns), List.of(), unit(0, UnitType.MILITIA, 0, at(4)), unit(1, rival, 1, at(4 + distance)));
    }

    @Test
    void marchesTellWhereTheUnitWent() {
        Match.Roaming moved = facing(Map.of(), UnitType.CAMEL_SCOUT, 6).march(1, at(8), 1);
        assertEquals(List.of(new Trail(1, List.of(at(10), at(9), at(8)))), moved.trails());
        assertEquals(at(8), moved.match().state().unit(1).tile());
    }

    @Test
    void marchesStopWhereSomethingHiddenIs() {
        // El bosque de la columna 6 tapa al miliciano que hay detras.
        Match match = match(map(Map.of(6, FOREST)), List.of(), unit(0, UnitType.CAMEL_SCOUT, 0, at(5)), unit(1, UnitType.MILITIA, 1, at(7)));
        Match.Roaming moved = match.march(0, at(6), 0);
        assertEquals(List.of(at(5), at(6)), moved.trails().getFirst().path());
        assertTrue(match.march(0, at(5), 0).trails().isEmpty(), "no se ha movido");
    }

    @Test
    void rivalsAreSeenComingOutOfTheFog() {
        Trail trail = new Trail(1, List.of(9, 8, 7, 6));
        assertEquals(List.of(8, 7, 6), trail.seenBy(tile -> tile < 8).path());
        assertEquals(trail, trail.seenBy(tile -> true));
        assertNull(trail.seenBy(tile -> tile > 6), "acaba donde no se ve");
        assertNull(new Trail(1, List.of(6)).seenBy(tile -> true), "sin moverse no hay recorrido");
    }

    @Test
    void theVictimLearnsWhoAttacked() {
        // Hay un bosque en medio: el golem de nieve ve por encima desde la colina, y el miliciano no lo ve a el.
        Match match = facing(Map.of(5, FOREST, 6, HILL), UnitType.SNOW_GOLEM, 2);
        assertFalse(match.sees(0, at(6)));
        Strike strike = match.strike(1, at(4), 1);
        assertNotNull(strike);
        Assault seen = match.assault(strike, 0);
        assertEquals(UnitType.SNOW_GOLEM, seen.attacker().type());
        assertEquals(List.of(at(6)), seen.approach());
    }

    @Test
    void theApproachIsOnlySeenFromWhereItComesIntoView() {
        // El ghast no ve tan lejos: le guia un companero que esta al otro lado.
        Match match = match(map(Map.of()), List.of(), unit(0, UnitType.MILITIA, 0, at(4)), unit(1, UnitType.GHAST, 1, at(9)),
                unit(2, UnitType.MILITIA, 1, at(2)));
        Strike strike = match.strike(1, at(4), 1);
        assertEquals(at(6), strike.from());
        assertEquals(List.of(at(9), at(8), at(7), at(6)), match.assault(strike, 1).approach());
        assertEquals(List.of(at(7), at(6)), match.assault(strike, 0).approach());
    }

    @Test
    void thirdPartiesOnlyKnowOfFightsTheySee() {
        GameSetup three = new GameSetup(MapSize.TINY, MapShape.PANGAEA, 0, List.of(Faction.SIROCCO, Faction.BLIZZARD, Faction.SIROCCO));
        BoardMap map = map(Map.of());
        for (int distance : new int[] {2, 9}) {
            Match match = Match.resume(new Board(three, map, new TerrainShape(map)), new GameState(1, List.of(
                    unit(0, UnitType.MILITIA, 0, at(4)), unit(1, UnitType.MILITIA, 1, at(5)),
                    unit(2, UnitType.MILITIA, 2, at(5 + distance))), List.of()), List.of(), null);
            Strike strike = match.strike(0, at(5), 0);
            assertEquals(distance == 2, match.assault(strike, 2) != null);
            assertNotNull(match.assault(strike, Table.OBSERVER));
        }
    }

    @Test
    void observersSeeEverything() {
        Match match = facing(Map.of(), UnitType.MILITIA, 12);
        assertEquals(1, match.view(0).units().size());
        assertSame(match.state(), match.view(Table.OBSERVER));
        assertEquals(2, match.race(Table.OBSERVER).standings().size());
    }
}
