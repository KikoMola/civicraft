package io.github.kikomola.civicraft.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

/** Los edificios que suben de nivel. */
class LevelsTest {
    private static final HexGrid GRID = new HexGrid(12, 10);
    private static final GameSetup SETUP = new GameSetup(MapSize.TINY, MapShape.PANGAEA, 1, List.of(Faction.SIROCCO, Faction.BLIZZARD));
    private static final int HOME = GRID.index(4, 5);
    private static final int NEXT = GRID.index(5, 5);
    private static final BoardMap MAP = map();
    private static final Research WISE = Research.knowing(List.of(Technology.values()));

    private static BoardMap map() {
        Tile[] tiles = new Tile[GRID.tileCount()];
        Arrays.fill(tiles, new Tile(Terrain.DESERT, Relief.FLAT, Feature.NONE));
        return new BoardMap(GRID, tiles, 0);
    }

    private static City city(int walls, Project... built) {
        Map<Project, Integer> all = new HashMap<>();
        for (Project project : built) {
            all.put(project, project.zone() == null ? HOME : NEXT);
        }
        return new City(0, 0, HOME, 4, 0, List.of(HOME, NEXT), new Industry(List.of(), all, Map.of()), 0, City.MAX_HEALTH, walls);
    }

    private static City making(City city, Project project, int progress) {
        return city.with(new Industry(List.of(new Industry.Job(project, -1, progress)), city.industry().built(), Map.of()));
    }

    private static GameState state(City city, Unit... units) {
        return new GameState(1, List.of(units), List.of(city), 10, List.of(WISE, WISE));
    }

    @Test
    void eachLevelLeadsToTheNext() {
        assertEquals(Project.MILL, Project.GRANARY.next());
        assertEquals(Project.HARBOR, Project.LIGHTHOUSE.previous());
        assertEquals(List.of(1, 2, 3), List.of(Project.WALLS.level(), Project.REINFORCED_WALLS.level(), Project.OBSIDIAN_WALLS.level()));
        assertNull(Project.BARRACKS.previous(), "el campamento no es un cuartel peor");
        assertNull(Project.ENDER_EYES.previous(), "ni el portal, unos ojos peores");
        assertEquals(1, Project.SHIPYARD.level());
        assertTrue(Project.DRY_DOCK.isNaval() && !Project.DRY_DOCK.isMarine());
        for (Project project : Project.values()) {
            if (project.previous() != null) {
                assertEquals(project, project.previous().next());
                assertTrue(project.cost > project.previous().cost, "mejorar cuesta mas: " + project);
                assertTrue(Lore.of(project).era() > Lore.of(project.previous()).era(), "y se aprende despues: " + project);
            }
        }
    }

    @Test
    void levelsAreBuiltInOrder() {
        City bare = city(0);
        assertEquals(ProjectProblem.MISSING_REQUIREMENT, state(bare).problem(bare, Project.MILL, MAP));
        City fed = city(0, Project.GRANARY);
        assertNull(state(fed).problem(fed, Project.MILL, MAP));
        assertEquals(ProjectProblem.MISSING_REQUIREMENT, state(fed).problem(fed, Project.GREENHOUSE, MAP));
        assertEquals(1, fed.industry().level(Project.GRANARY));
        assertEquals(3, city(0, Project.GRANARY, Project.MILL, Project.GREENHOUSE).industry().level(Project.GRANARY));
    }

    @Test
    void granariesAndHarborsGiveMoreWithEachLevel() {
        int base = 100 + city(0).surplus(MAP, Nation.of(Faction.SIROCCO, WISE), 100);
        assertEquals(base + 2, 100 + city(0, Project.GRANARY).surplus(MAP, Nation.of(Faction.SIROCCO, WISE), 100));
        assertEquals(base + 4, 100 + city(0, Project.GRANARY, Project.MILL).surplus(MAP, Nation.of(Faction.SIROCCO, WISE), 100));
        assertEquals(base + 7, 100 + city(0, Project.GRANARY, Project.MILL, Project.GREENHOUSE).surplus(MAP, Nation.of(Faction.SIROCCO, WISE), 100));
        City port = city(0, Project.HARBOR, Project.LIGHTHOUSE);
        assertEquals(2 + city(0, Project.HARBOR).emeralds(MAP, Nation.of(Faction.SIROCCO, Research.NONE)), port.emeralds(MAP, Nation.of(Faction.SIROCCO, Research.NONE)));
        assertEquals(2 + city(0, Project.SHIPYARD).production(MAP, Nation.of(Faction.SIROCCO, WISE)),
                city(0, Project.SHIPYARD, Project.DRY_DOCK).production(MAP, Nation.of(Faction.SIROCCO, WISE)));
    }

    @Test
    void strongerWallsAreLeftAsNewAndFallAltogether() {
        City worn = making(city(20, Project.WALLS), Project.REINFORCED_WALLS, Project.REINFORCED_WALLS.cost - 1);
        City better = state(worn).endTurn(SETUP, MAP).cityAt(HOME);
        assertEquals(150, better.walls());
        assertEquals(City.WALL_STAGES, better.wallStage());
        assertEquals(220, city(0, Project.WALLS, Project.REINFORCED_WALLS, Project.OBSIDIAN_WALLS).maxWalls());

        City open = making(better, Project.OBSIDIAN_WALLS, 40).battered(150);
        assertFalse(open.industry().has(Project.WALLS) || open.industry().has(Project.REINFORCED_WALLS));
        assertTrue(open.industry().queue().isEmpty(), "ya no hay nada que reforzar");
        assertEquals(40, open.industry().shelved().get(Project.OBSIDIAN_WALLS), "pero lo avanzado no se pierde");
        assertEquals(1, better.battered(149).walls());
    }

    @Test
    void armoriesAndDocksMakeTroopsCheaper() {
        Industry armed = city(0, Project.CAMP, Project.BARRACKS, Project.ARMORY).industry();
        assertEquals(29, armed.cost(Project.IRON_GOLEM, Culture.NONE), "36 menos un quinto");
        assertEquals(Project.SCOUT.cost, armed.cost(Project.SCOUT, Culture.NONE), "solo lo que sale del campamento");
        assertEquals(Project.ACADEMY.cost, armed.cost(Project.ACADEMY, Culture.NONE));
        Industry docks = city(0, Project.SHIPYARD, Project.DRY_DOCK).industry();
        assertEquals(21, docks.cost(Project.GUARDIAN, Culture.NONE));
        assertEquals(Project.BOAT.cost, docks.cost(Project.BOAT, Culture.NONE));

        City city = making(city(0, Project.CAMP, Project.BARRACKS, Project.ARMORY), Project.MILITIA, 9);
        assertEquals(WISE.jobPrice(), state(city).price(city, Faction.SIROCCO), "le falta 1 de los 10 que cuesta");
        assertEquals(UnitType.MILITIA, state(city).endTurn(SETUP, MAP).units().getFirst().type());
    }

    @Test
    void academiesTrainStrongerTroops() {
        City academy = city(0, Project.CAMP, Project.BARRACKS, Project.ARMORY, Project.ACADEMY);
        Unit cadet = state(making(academy, Project.MILITIA, 9)).endTurn(SETUP, MAP).units().getFirst();
        Unit recruit = state(making(city(0, Project.CAMP), Project.MILITIA, 11)).endTurn(SETUP, MAP).units().getFirst();
        assertTrue(cadet.trained() && !recruit.trained());
        assertEquals(Unit.TRAINING, Strike.strength(cadet) - Strike.strength(recruit));
        assertTrue(cadet.hurt(10).movedTo(NEXT, 1).trained(), "para siempre");
        assertFalse(state(making(academy, Project.SETTLER, 8)).endTurn(SETUP, MAP).units().getFirst().trained());
    }

    @Test
    void aLighthouseSpeedsUpTheWholeFleet() {
        Unit boat = new Unit(1, UnitType.BOAT, 0, NEXT, 0);
        Unit camel = new Unit(2, UnitType.CAMEL_SCOUT, 0, NEXT, 0);
        GameState dark = state(city(0, Project.HARBOR), boat, camel);
        GameState lit = state(city(0, Project.HARBOR, Project.LIGHTHOUSE), boat, camel);
        assertEquals(dark.movement(boat) + 1, lit.movement(boat));
        assertEquals(dark.movement(camel), lit.movement(camel));
        assertEquals(lit.movement(boat), lit.endTurn(SETUP, MAP).unit(1).movesLeft());
        Unit rival = new Unit(3, UnitType.BOAT, 1, NEXT, 0);
        assertEquals(dark.movement(rival), lit.movement(rival));
    }
}
