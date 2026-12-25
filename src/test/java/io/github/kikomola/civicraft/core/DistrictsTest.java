package io.github.kikomola.civicraft.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

/** Los barrios y los niveles de edificio que se levantan en ellos. */
class DistrictsTest {
    private static final HexGrid GRID = new HexGrid(12, 10);
    private static final int HOME = GRID.index(4, 5);
    private static final int EAST = GRID.neighbor(HOME, 0);
    /** Las dos casillas que tocan tanto a la ciudad como a la del este. */
    private static final int SOUTH_EAST = GRID.neighbor(HOME, 1);
    private static final int NORTH_EAST = GRID.neighbor(HOME, 5);
    private static final int WEST = GRID.neighbor(HOME, 3);
    /** Llano, con una montana al noreste de la ciudad. */
    private static final BoardMap MAP = map();
    private static final Research WISE = Research.knowing(List.of(Technology.values()));

    private static BoardMap map() {
        Tile[] tiles = new Tile[GRID.tileCount()];
        Arrays.fill(tiles, new Tile(Terrain.DESERT, Relief.FLAT, Feature.NONE));
        tiles[NORTH_EAST] = new Tile(Terrain.DESERT, Relief.MOUNTAIN, Feature.NONE);
        return new BoardMap(GRID, tiles, 0);
    }

    private static City city(int population, Map<Project, Integer> built, Improvement... improvements) {
        List<Integer> land = new ArrayList<>(List.of(HOME));
        for (int d = 0; d < HexGrid.DIRECTIONS; d++) {
            land.add(GRID.neighbor(HOME, d));
        }
        return new City(0, 0, HOME, population, 0, land, new Industry(List.of(), built, Map.of()), 0, City.MAX_HEALTH, 0,
                List.of(improvements), 0, Faith.NONE);
    }

    private static GameState state(City city) {
        return new GameState(1, List.of(), List.of(city), 0, List.of(WISE));
    }

    private static ProjectProblem problem(City city, Project project) {
        return state(city).problem(city, project, MAP);
    }

    @Test
    void aCityHasRoomForOneDistrictPerThreeCitizens() {
        assertEquals(ProjectProblem.TOO_FEW_CITIZENS, problem(city(2, Map.of()), Project.CAMPUS));
        assertNull(problem(city(3, Map.of()), Project.CAMPUS));
        City taught = city(5, Map.of(Project.CAMPUS, EAST));
        assertEquals(1, taught.districts());
        assertEquals(6, taught.citizensForDistrict());
        assertEquals(ProjectProblem.TOO_FEW_CITIZENS, problem(taught, Project.COMMERCIAL_QUARTER));
        assertNull(problem(city(6, Map.of(Project.CAMPUS, EAST)), Project.COMMERCIAL_QUARTER));
        assertNull(problem(city(3, Map.of(Project.CAMP, EAST)), Project.CAMPUS), "el campamento no cuenta");
    }

    @Test
    void aDistrictUnderConstructionAlreadyTakesItsPlace() {
        GameState digging = state(city(5, Map.of())).enqueue(HOME, Project.CAMPUS, EAST, 0, MAP);
        assertEquals(1, digging.cityAt(HOME).districts());
        assertSame(digging, digging.enqueue(HOME, Project.INDUSTRIAL_QUARTER, WEST, 0, MAP));
        assertFalse(digging.cityAt(HOME).zoneSites(Project.CAMP, MAP).contains(EAST));
    }

    @Test
    void higherLevelsNeedTheirDistrict() {
        assertEquals(ProjectProblem.MISSING_REQUIREMENT, problem(city(3, Map.of(Project.CAMPUS, EAST)), Project.ENCHANTING_HALL));
        assertEquals(ProjectProblem.MISSING_DISTRICT, problem(city(3, Map.of(Project.LIBRARY, HOME)), Project.ENCHANTING_HALL));
        City ready = city(3, Map.of(Project.CAMPUS, EAST, Project.LIBRARY, HOME));
        assertNull(problem(ready, Project.ENCHANTING_HALL));
        assertEquals(EAST, state(ready).enqueue(HOME, Project.ENCHANTING_HALL, -1, 0, MAP).cityAt(HOME).industry().siteOf(Project.CAMPUS));
        for (Project project : Project.values()) {
            if (project.district() != null) {
                assertTrue(project.district().isDistrict());
                assertTrue(Lore.of(project).era() > Lore.of(project.district()).era(), project.toString());
            }
        }
    }

    @Test
    void eachDistrictLikesDifferentNeighbors() {
        City plain = city(3, Map.of());
        assertEquals(2, plain.districtYield(Project.CAMPUS, EAST, MAP), "toca la montana");
        assertEquals(1, plain.districtYield(Project.CAMPUS, SOUTH_EAST, MAP));
        City miner = city(3, Map.of(), new Improvement(EAST, Improvement.Kind.MINE, false), new Improvement(WEST, Improvement.Kind.MINE, true));
        assertEquals(2, miner.districtYield(Project.INDUSTRIAL_QUARTER, SOUTH_EAST, MAP));
        assertEquals(1, miner.districtYield(Project.INDUSTRIAL_QUARTER, GRID.neighbor(HOME, 2), MAP), "la mina saqueada no ayuda");
        City busy = city(3, Map.of(Project.CAMP, EAST, Project.BARRACKS, EAST, Project.LIBRARY, HOME));
        assertEquals(2, busy.districtYield(Project.COMMERCIAL_QUARTER, SOUTH_EAST, MAP), "el centro no es una zona");
        assertEquals(1, busy.districtYield(Project.COMMERCIAL_QUARTER, WEST, MAP));
    }

    @Test
    void districtsAndLevelsPayOff() {
        City plain = city(3, Map.of());
        City wise = city(3, Map.of(Project.CAMPUS, EAST, Project.LIBRARY, HOME, Project.ENCHANTING_HALL, EAST, Project.OBSERVATORY, EAST));
        assertEquals(plain.science(MAP, Nation.of(Faction.SIROCCO, Research.NONE)) + 2 + 10, wise.science(MAP, Nation.of(Faction.SIROCCO, Research.NONE)));
        City rich = city(3, Map.of(Project.COMMERCIAL_QUARTER, EAST, Project.MARKET, HOME, Project.BANK, EAST));
        assertEquals(plain.emeralds(MAP, Nation.of(Faction.SIROCCO, Research.NONE)) + 1 + 6, rich.emeralds(MAP, Nation.of(Faction.SIROCCO, Research.NONE)));
        City smoky = city(3, Map.of(Project.INDUSTRIAL_QUARTER, EAST, Project.WORKSHOP, HOME, Project.BLAST_FURNACE, EAST, Project.FACTORY, EAST));
        assertEquals(plain.production(MAP, Nation.of(Faction.SIROCCO, Research.NONE)) + 1 + 9, smoky.production(MAP, Nation.of(Faction.SIROCCO, Research.NONE)));
    }

    @Test
    void aCityWithoutFreeLandCannotPlaceZones() {
        Tile[] tiles = new Tile[GRID.tileCount()];
        Arrays.fill(tiles, new Tile(Terrain.DESERT, Relief.MOUNTAIN, Feature.NONE));
        tiles[HOME] = new Tile(Terrain.DESERT, Relief.FLAT, Feature.NONE);
        City boxed = city(3, Map.of());
        assertEquals(ProjectProblem.NO_SITE, state(boxed).problem(boxed, Project.CAMPUS, new BoardMap(GRID, tiles, 0)));
    }
}
