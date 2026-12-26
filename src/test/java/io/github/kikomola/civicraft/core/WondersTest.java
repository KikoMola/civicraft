package io.github.kikomola.civicraft.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Set;
import java.util.Map;

import org.junit.jupiter.api.Test;

/** Las maravillas: solo hay una de cada, van en su paisaje y sirven a quien gobierne su ciudad. */
class WondersTest {
    private static final HexGrid GRID = new HexGrid(16, 10);
    private static final int HOME = GRID.index(3, 5);
    private static final int AWAY = GRID.index(10, 5);
    private static final int EAST = GRID.neighbor(HOME, 0);
    private static final int SOUTH_EAST = GRID.neighbor(HOME, 1);
    private static final int SOUTH_WEST = GRID.neighbor(HOME, 2);
    private static final int WEST = GRID.neighbor(HOME, 3);
    private static final int NORTH_WEST = GRID.neighbor(HOME, 4);
    private static final int NORTH_EAST = GRID.neighbor(HOME, 5);
    private static final Research WISE = Research.knowing(List.of(Technology.values()));
    private static final Culture CULTURED = Culture.knowing(List.of(Idea.values()));
    private static final GameSetup SETUP = new GameSetup(MapSize.TINY, MapShape.PANGAEA, 0, List.of(Faction.SIROCCO, Faction.SIROCCO));
    /** Pradera pelada. Alrededor de la ciudad: desierto al este, selva al sureste, bosque al suroeste, colina al oeste, montana al noroeste y mar al noreste. */
    private static final BoardMap MAP = map();

    private static BoardMap map() {
        Tile[] tiles = new Tile[GRID.tileCount()];
        Arrays.fill(tiles, new Tile(Terrain.TUNDRA, Relief.FLAT, Feature.NONE));
        tiles[EAST] = new Tile(Terrain.DESERT, Relief.FLAT, Feature.NONE);
        tiles[SOUTH_EAST] = new Tile(Terrain.PLAINS, Relief.FLAT, Feature.JUNGLE);
        tiles[SOUTH_WEST] = new Tile(Terrain.TUNDRA, Relief.FLAT, Feature.FOREST);
        tiles[WEST] = new Tile(Terrain.TUNDRA, Relief.HILLS, Feature.NONE);
        tiles[NORTH_WEST] = new Tile(Terrain.TUNDRA, Relief.MOUNTAIN, Feature.NONE);
        tiles[NORTH_EAST] = new Tile(Terrain.COAST, Relief.FLAT, Feature.NONE);
        return new BoardMap(GRID, tiles, 0);
    }

    private static City city(int owner, int tile, Industry industry, Improvement... improvements) {
        List<Integer> land = new ArrayList<>(List.of(tile));
        for (int d = 0; d < HexGrid.DIRECTIONS; d++) {
            land.add(GRID.neighbor(tile, d));
        }
        return new City(owner, 0, tile, 6, 0, land, industry, owner, City.MAX_HEALTH, 0, List.of(improvements), 0, Faith.NONE);
    }

    private static Industry built(Object... pairs) {
        Map<Project, Integer> all = new HashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            all.put((Project) pairs[i], (Integer) pairs[i + 1]);
        }
        return new Industry(List.of(), all, Map.of());
    }

    private static Industry building(Project project, int tile, int missing) {
        return new Industry(List.of(new Industry.Job(project, tile, project.cost - missing)), Map.of(), Map.of());
    }

    private static GameState state(List<Unit> units, City... cities) {
        return new GameState(1, units, List.of(cities), 0, List.of(WISE, WISE), List.of(CULTURED, CULTURED), List.of(0, 0), List.of(), List.of(), Fog.CLEAR).curated();
    }

    private static Match match(GameState state) {
        return Match.resume(new Board(SETUP, MAP, new TerrainShape(MAP)), state, List.of(), null);
    }

    @Test
    void eachWonderWantsItsLandscape() {
        City city = city(0, HOME, built(Project.CAMPUS, EAST));
        City bare = city(0, HOME, Industry.EMPTY);
        assertEquals(List.of(EAST), bare.zoneSites(Project.DESERT_PYRAMID, MAP));
        assertEquals(List.of(SOUTH_EAST), bare.zoneSites(Project.JUNGLE_TEMPLE, MAP));
        assertEquals(List.of(SOUTH_WEST), bare.zoneSites(Project.WOODLAND_MANSION, MAP));
        assertEquals(List.of(NORTH_EAST), bare.zoneSites(Project.OCEAN_MONUMENT, MAP));
        assertEquals(List.of(WEST), bare.zoneSites(Project.OMINOUS_CHAMBER, MAP));
        assertEquals(List.of(WEST), bare.zoneSites(Project.ANCIENT_CITY, MAP), "la unica pegada a la montana que se puede pisar");
        assertEquals(List.of(EAST), bare.zoneSites(Project.NETHERITE_BEACON, MAP));
        assertTrue(bare.zoneSites(Project.GREAT_LIBRARY, MAP).isEmpty());
        assertEquals(List.of(SOUTH_EAST), city.zoneSites(Project.GREAT_LIBRARY, MAP));
        GameState state = state(List.of(), bare);
        assertEquals(ProjectProblem.NO_SITE, state.problem(bare, Project.GREAT_LIBRARY, MAP));
        assertSame(state, state.enqueue(HOME, Project.DESERT_PYRAMID, SOUTH_EAST, 0, MAP));
        assertTrue(state.enqueue(HOME, Project.DESERT_PYRAMID, EAST, 0, MAP).cityAt(HOME).industry().isQueued(Project.DESERT_PYRAMID));
    }

    @Test
    void theyAreOpenedByIdeasAndTechnologies() {
        for (Project project : Project.values()) {
            if (project.isWonder()) {
                assertEquals(Project.Theme.WONDERS, project.theme());
                assertFalse(project.isForSale(), project.toString());
                assertFalse(project.isDistrict(), project.toString());
                assertTrue(Lore.of(project).era() > 1, project.toString());
            }
        }
        assertEquals(Idea.NOBILITY, Idea.of(Project.WOODLAND_MANSION));
    }

    @Test
    void onlyTheFirstToFinishGetsIt() {
        City slow = city(1, AWAY, building(Project.NETHERITE_BEACON, GRID.neighbor(AWAY, 0), 250));
        GameState after = state(List.of(), city(0, HOME, building(Project.NETHERITE_BEACON, EAST, 1)), slow).endTurn(SETUP, MAP);
        assertEquals(0, after.wonderOwner(Project.NETHERITE_BEACON));
        assertTrue(after.cityAt(AWAY).industry().queue().isEmpty());
        assertEquals(0, after.cityAt(AWAY).industry().progress(Project.NETHERITE_BEACON), "lo hecho no se guarda");
        GameState alone = state(List.of(), slow).endTurn(SETUP, MAP);
        assertEquals(alone.emeraldsOf(1) + 100 / GameState.SALVAGE, after.emeraldsOf(1));
        assertEquals(ProjectProblem.TAKEN, after.problem(after.cityAt(AWAY), Project.NETHERITE_BEACON, MAP));
        assertEquals(ProjectProblem.ALREADY_THERE, after.problem(after.cityAt(HOME), Project.NETHERITE_BEACON, MAP));
    }

    @Test
    void thePutAsideOnesAreLostToo() {
        City idle = city(1, AWAY, new Industry(List.of(), Map.of(), Map.of(Project.OMINOUS_CHAMBER, 41, Project.CAMPUS, 5)));
        GameState after = state(List.of(), city(0, HOME, building(Project.OMINOUS_CHAMBER, WEST, 1)), idle).endTurn(SETUP, MAP);
        assertEquals(Map.of(Project.CAMPUS, 5), after.cityAt(AWAY).industry().shelved());
        assertEquals(state(List.of(), idle).endTurn(SETUP, MAP).emeraldsOf(1) + 20, after.emeraldsOf(1));
    }

    @Test
    void aPeopleWorksOnEachInOneCityOnly() {
        City second = city(0, AWAY, Industry.EMPTY);
        GameState state = state(List.of(), city(0, HOME, building(Project.NETHERITE_BEACON, EAST, 250)), second);
        assertEquals(ProjectProblem.ELSEWHERE, state.problem(second, Project.NETHERITE_BEACON, MAP));
        assertNull(state.problem(city(1, AWAY, Industry.EMPTY), Project.NETHERITE_BEACON, MAP), "otro pueblo si puede competir");
    }

    @Test
    void everybodyHearsAboutThem() {
        Research sheltered = Research.knowing(List.of(Technology.TRIAL_CHAMBERS));
        Match match = match(new GameState(1, List.of(), List.of(city(0, HOME, built(Project.OMINOUS_CHAMBER, WEST)), city(1, AWAY, Industry.EMPTY)), 0,
                List.of(WISE, sheltered)));
        GameState view = match.view(1);
        assertNull(view.cityAt(HOME), "esa ciudad no la conoce");
        assertEquals(0, view.wonderOwner(Project.OMINOUS_CHAMBER));
        assertEquals(ProjectProblem.TAKEN, view.problem(view.cityAt(AWAY), Project.OMINOUS_CHAMBER, MAP));
        assertEquals(-1, view.wonderOwner(Project.ANCIENT_CITY));
        assertEquals(Culture.NONE, view.culture(0));
    }

    @Test
    void whoeverTakesTheCityTakesTheWonder() {
        City city = city(0, HOME, built(Project.OMINOUS_CHAMBER, WEST, Project.WOODLAND_MANSION, SOUTH_WEST));
        GameState mine = state(List.of(), city);
        GameState lost = state(List.of(), city.capturedBy(1));
        UnitType troop = UnitType.MILITIA;
        assertEquals(2, mine.culture(0).strength(troop) - CULTURED.strength(troop));
        assertEquals(CULTURED, lost.culture(0));
        assertEquals(2, lost.culture(1).strength(troop) - CULTURED.strength(troop));
        assertEquals(0, mine.culture(0).strength(UnitType.SETTLER));
    }

    @Test
    void losingTheMansionDropsACard() {
        Culture tribe = CULTURED.holding(Map.of(Project.WOODLAND_MANSION, SOUTH_WEST));
        assertEquals(CULTURED.slots(Policy.Kind.WILD) + 1, tribe.slots(Policy.Kind.WILD));
        Culture full = tribe;
        for (Policy policy : Policy.values()) {
            full = full.enacting(policy);
        }
        Culture less = full.holding(Map.of());
        assertEquals(full.policies().size() - 1, less.policies().size());
        assertEquals(full.unrest(), less.unrest());
        assertEquals(full.policies().subList(0, 1), less.policies().subList(0, 1));
    }

    @Test
    void theLibrarySparksTheDearestTwo() {
        Research young = Research.knowing(List.of(Technology.MINING, Technology.POTTERY, Technology.WRITING));
        GameState state = new GameState(1, List.of(), List.of(city(0, HOME, building(Project.GREAT_LIBRARY, SOUTH_EAST, 1))), 0, List.of(young));
        Research after = state.endTurn(SETUP, MAP).research(0);
        List<Technology> sparked = Arrays.stream(Technology.values()).filter(after::isSparked).toList();
        assertEquals(2, sparked.size());
        assertTrue(sparked.contains(Technology.TEACHING), "la mas cara de las que estan a mano");
        assertTrue(sparked.contains(Technology.MASONRY));
    }

    @Test
    void theOthersPayOffToo() {
        City plain = city(0, HOME, Industry.EMPTY);
        GameState before = state(List.of(), plain);
        GameState jungle = state(List.of(), city(0, HOME, Industry.EMPTY), city(0, AWAY, built(Project.JUNGLE_TEMPLE, GRID.neighbor(AWAY, 0))));
        assertEquals(before.food(SOUTH_EAST, MAP, Faction.SIROCCO) + 1, jungle.food(SOUTH_EAST, MAP, Faction.SIROCCO));
        assertEquals(before.food(EAST, MAP, Faction.SIROCCO), jungle.food(EAST, MAP, Faction.SIROCCO));
        City small = plain.grown(2, 0);
        assertEquals(before.surplus(small, MAP, Faction.SIROCCO) + 1, jungle.surplus(small, MAP, Faction.SIROCCO));

        Culture rich = CULTURED.holding(Map.of(Project.ANCIENT_CITY, WEST, Project.OCEAN_MONUMENT, NORTH_EAST, Project.DESERT_PYRAMID, EAST));
        assertEquals(18, Industry.EMPTY.cost(Project.WARDEN, rich));
        assertEquals(15, built(Project.ARMORY, EAST).cost(Project.WARDEN, rich), "36 menos un quinto, y luego la mitad");
        assertEquals(Project.GHAST.cost, Industry.EMPTY.cost(Project.GHAST, rich));
        assertEquals(1, rich.movement(UnitType.BOAT));
        assertEquals(0, rich.movement(UnitType.MILITIA));

        GameState pyramid = state(List.of(), city(0, HOME, new Industry(List.of(new Industry.Job(Project.BUILDER, -1, 9)), Map.of(Project.DESERT_PYRAMID, EAST), Map.of())));
        assertEquals(WISE.charges(UnitType.BUILDER) + 1, pyramid.endTurn(SETUP, MAP).units().getFirst().charges());
    }

    @Test
    void theBeaconReachesSixTiles() {
        GameState lit = state(List.of(), city(0, HOME, built(Project.NETHERITE_BEACON, EAST)));
        Unit guard = new Unit(1, UnitType.MILITIA, 0, HOME, 2);
        int near = GRID.index(GRID.col(EAST) + Culture.BEACON_RANGE, GRID.row(EAST));
        int far = GRID.index(GRID.col(EAST) + Culture.BEACON_RANGE + 1, GRID.row(EAST));
        assertEquals(Culture.BEACON_RANGE, GRID.distance(EAST, near));
        assertEquals(4, lit.strength(guard, near, SETUP, MAP) - lit.strength(guard, far, SETUP, MAP));
        Unit rival = new Unit(2, UnitType.MILITIA, 1, HOME, 2);
        assertEquals(lit.strength(rival, far, SETUP, MAP), lit.strength(rival, near, SETUP, MAP));
    }

    @Test
    void theyGiveCultureAndLegacyMakesThemShine() {
        City plain = city(0, HOME, Industry.EMPTY);
        City proud = city(0, HOME, built(Project.OMINOUS_CHAMBER, WEST, Project.DESERT_PYRAMID, EAST));
        Nation plainly = new Nation(Faction.SIROCCO, WISE, CULTURED, -1, Set.of());
        assertEquals(plain.culture(MAP, plainly) + 4, proud.culture(MAP, plainly));
        Culture legacy = CULTURED.adopting(Government.MONARCHY).enacting(Policy.LEGACY);
        Nation heirs = new Nation(Faction.SIROCCO, WISE, new Culture(legacy.study(), legacy.government(), legacy.policies(), 0, false), -1, Set.of());
        assertEquals(proud.culture(MAP, plainly) + 2, proud.culture(MAP, heirs));
        assertEquals(proud.science(MAP, plainly) + 2, proud.science(MAP, heirs));
        assertEquals(proud.emeralds(MAP, plainly) + 2, proud.emeralds(MAP, heirs));
        City farm = city(0, HOME, built(Project.OMINOUS_CHAMBER, WEST), new Improvement(SOUTH_EAST, Improvement.Kind.FARM, false));
        assertEquals(1 + 2 + 1, farm.districtYield(Project.ARTS_PLAZA, SOUTH_WEST, MAP), "la maravilla al oeste y la granja al este");
    }

    /** Si la ciudad que mas produce no tiene donde poner el portal, va en otra. */
    @Test
    void botsFindRoomForThePortal() {
        List<Improvement> works = new ArrayList<>();
        for (int tile : new int[] {EAST, WEST, SOUTH_EAST, SOUTH_WEST}) {
            works.add(new Improvement(tile, Improvement.Kind.MINE, false));
        }
        City crowded = city(0, HOME, built(Project.WORKSHOP, HOME), works.toArray(Improvement[]::new));
        City roomy = city(0, AWAY, Industry.EMPTY);
        assertTrue(crowded.zoneSites(Project.END_PORTAL, MAP).isEmpty());
        Steward steward = new Steward(state(List.of(), crowded, roomy), 0, Faction.SIROCCO, MAP, Ambition.SCIENCE, Skill.RUTHLESS, 0, false);
        assertEquals(AWAY, steward.spaceport().tile());
    }
}
