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

class SiegeTest {
    private static final HexGrid GRID = new HexGrid(16, 11);
    private static final GameSetup SETUP =
            new GameSetup(MapSize.TINY, MapShape.PANGAEA, 0, List.of(Faction.SIROCCO, Faction.BLIZZARD));
    private static final int HOME = GRID.index(4, 5);
    private static final int NEXT = GRID.index(5, 5);
    private static final int FAR = GRID.index(6, 5);

    /** Pradera con una columna entera de otro terreno que separa {@link #HOME} de {@link #FAR}. */
    private static BoardMap map(Tile barrier) {
        Tile[] tiles = new Tile[GRID.tileCount()];
        Arrays.fill(tiles, new Tile(Terrain.GRASSLAND, Relief.FLAT, Feature.NONE));
        for (int row = 0; row < GRID.rows(); row++) {
            tiles[GRID.index(5, row)] = barrier;
        }
        return new BoardMap(GRID, tiles, 0);
    }

    private static final BoardMap MAP = map(new Tile(Terrain.GRASSLAND, Relief.FLAT, Feature.NONE));
    private static final BoardMap SEA = map(new Tile(Terrain.OCEAN, Relief.FLAT, Feature.NONE));
    private static final BoardMap PEAKS = map(new Tile(Terrain.GRASSLAND, Relief.MOUNTAIN, Feature.NONE));

    private static Unit unit(int id, UnitType type, int owner, int tile) {
        return new Unit(id, type, owner, tile, type.movement);
    }

    private static GameState siege(UnitType type, int walls) {
        City city = new City(1, 0, NEXT, 4, 0, List.of(NEXT), new Industry(List.of(),
                walls > 0 ? Map.of(Project.WALLS, NEXT) : Map.of(), Map.of()), 1, City.MAX_HEALTH, walls);
        return new GameState(1, List.of(unit(0, type, 0, HOME)), List.of(city), 0,
                List.of(Research.NONE, Research.knowing(List.of(Technology.MASONRY))));
    }

    private static Strike strike(GameState state) {
        return state.strike(state.unit(0), NEXT, SETUP, MAP);
    }

    @Test
    void wallsShieldTheCityUntilTheyFall() {
        GameState before = siege(UnitType.WARDEN, 100);
        Strike first = strike(before);
        GameState cracked = before.apply(first);
        assertEquals(City.MAX_HEALTH, cracked.cityAt(NEXT).health());
        assertEquals(100 - first.dealt(), cracked.cityAt(NEXT).walls());
        assertFalse(before.cityAt(NEXT).looksLike(cracked.cityAt(NEXT)), "los danos se ven");
        assertTrue(cracked.cityAt(NEXT).industry().has(Project.WALLS));

        GameState breached = siege(UnitType.WARDEN, 5).apply(strike(siege(UnitType.WARDEN, 5)));
        City open = breached.cityAt(NEXT);
        assertEquals(0, open.walls());
        assertEquals(City.MAX_HEALTH, open.health(), "lo que sobra no pasa a la ciudad");
        assertEquals(1, open.owner());
        assertEquals(HOME, breached.unit(0).tile());
        assertNull(open.problem(Project.WALLS), "se pueden volver a construir");
        assertTrue(strike(siege(UnitType.WARDEN, 0)).dealt() > 0);
    }

    @Test
    void onlySiegeUnitsBreachWallsQuickly() {
        int warden = strike(siege(UnitType.WARDEN, 100)).dealt();
        int ghast = strike(siege(UnitType.GHAST, 100)).dealt();
        int golem = strike(siege(UnitType.IRON_GOLEM, 100)).dealt();
        assertTrue(warden >= 50, "dos estampidos bastan: " + warden);
        assertTrue(ghast < warden / 2 && ghast > golem, ghast + " " + golem);
        assertTrue(strike(siege(UnitType.IRON_GOLEM, 0)).dealt() > strike(siege(UnitType.WARDEN, 0)).dealt());
        assertTrue(strike(siege(UnitType.IRON_GOLEM, 100)).taken() > strike(siege(UnitType.IRON_GOLEM, 0)).taken());
    }

    @Test
    void standingWallsAreRepairedAndBuiltAtFullStrength() {
        GameState state = siege(UnitType.WARDEN, 40);
        assertEquals(60, state.endTurn(SETUP, MAP).cityAt(NEXT).walls());
        assertEquals(0, siege(UnitType.WARDEN, 0).endTurn(SETUP, MAP).cityAt(NEXT).walls());

        GameState building = siege(UnitType.WARDEN, 0).enqueue(NEXT, Project.WALLS, -1, 1, MAP);
        for (int i = 0; i < Project.WALLS.cost && building.cityAt(NEXT).walls() == 0; i++) {
            building = building.endTurn(SETUP, MAP);
        }
        assertEquals(City.BASE_WALLS, building.cityAt(NEXT).walls());
        assertEquals(City.WALL_STAGES, building.cityAt(NEXT).wallStage());
        assertEquals(ProjectProblem.ALREADY_THERE, building.cityAt(NEXT).problem(Project.WALLS));
    }

    @Test
    void ghastsFlyOverSeasAndMountains() {
        for (BoardMap map : List.of(SEA, PEAKS)) {
            Unit ghast = unit(0, UnitType.GHAST, 0, HOME);
            Unit militia = unit(0, UnitType.MILITIA, 0, HOME);
            GameState state = new GameState(1, List.of(ghast), List.of());
            assertEquals(2, state.reachable(ghast, map, Faction.SIROCCO).get(FAR).movesLeft());
            assertNull(state.reachable(militia, map, Faction.SIROCCO).get(NEXT));
            assertEquals(NEXT, state.move(0, NEXT, 0, SETUP, map).unit(0).tile());
        }
    }

    @Test
    void ghastsBombButNeverCapture() {
        GameState settler = new GameState(1, List.of(unit(0, UnitType.GHAST, 0, HOME), unit(1, UnitType.SETTLER, 1, FAR)), List.of());
        Strike bomb = settler.strike(settler.unit(0), FAR, SETUP, MAP);
        assertFalse(bomb.captured());
        assertEquals(HOME, bomb.from());
        assertEquals(0, bomb.taken());

        City worn = new City(1, 0, NEXT, 4, 0, List.of(NEXT), Industry.EMPTY, 1, 1, 0);
        GameState state = new GameState(1, List.of(unit(0, UnitType.GHAST, 0, HOME)), List.of(worn));
        GameState after = state.apply(strike(state));
        assertEquals(1, after.cityAt(NEXT).owner());
        assertEquals(0, after.cityAt(NEXT).health());
        assertEquals(HOME, after.unit(0).tile());
    }

    @Test
    void winnersDoNotChaseFlyersOverTheSea() {
        Unit prey = unit(1, UnitType.GHAST, 1, NEXT).hurt(99);
        GameState state = new GameState(1, List.of(unit(0, UnitType.IRON_GOLEM, 0, HOME), prey), List.of());
        Strike overSea = state.strike(state.unit(0), NEXT, SETUP, SEA);
        assertNotNull(overSea);
        assertTrue(overSea.targetFalls());
        assertEquals(HOME, state.apply(overSea).unit(0).tile());
        assertEquals(NEXT, state.apply(state.strike(state.unit(0), NEXT, SETUP, MAP)).unit(0).tile());
    }
}
