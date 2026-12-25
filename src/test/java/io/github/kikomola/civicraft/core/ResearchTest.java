package io.github.kikomola.civicraft.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class ResearchTest {
    private static final HexGrid GRID = new HexGrid(24, 11);
    private static final GameSetup SETUP =
            new GameSetup(MapSize.TINY, MapShape.PANGAEA, 0, List.of(Faction.SIROCCO, Faction.BLIZZARD));
    private static final int HOME = GRID.index(4, 5);
    private static final int EAST = GRID.index(5, 5);
    private static final int WEST = GRID.index(3, 5);
    private static final int FAR = GRID.index(12, 5);
    private static final Tile MEADOW = new Tile(Terrain.GRASSLAND, Relief.FLAT, Feature.NONE);
    private static final Tile HILL = new Tile(Terrain.GRASSLAND, Relief.HILLS, Feature.NONE);
    private static final Tile SHORE = new Tile(Terrain.COAST, Relief.FLAT, Feature.NONE);
    /** Pradera con una colina al este de la ciudad y costa al oeste. */
    private static final BoardMap MAP = map();

    private static BoardMap map() {
        Tile[] tiles = new Tile[GRID.tileCount()];
        Arrays.fill(tiles, MEADOW);
        tiles[EAST] = HILL;
        tiles[WEST] = SHORE;
        return new BoardMap(GRID, tiles, 0);
    }

    private static Unit unit(int id, UnitType type, int owner, int tile) {
        return new Unit(id, type, owner, tile, type.movement);
    }

    private static City city(int owner, int tile, int population, Industry industry, Improvement... improvements) {
        List<Integer> land = new ArrayList<>(List.of(tile));
        for (int d = 0; d < HexGrid.DIRECTIONS; d++) {
            land.add(GRID.neighbor(tile, d));
        }
        return new City(owner, 0, tile, population, 0, land, industry, owner, City.MAX_HEALTH, 0, List.of(improvements), 0, Faith.NONE);
    }

    private static Research knowing(Technology... technologies) {
        return Research.knowing(List.of(technologies));
    }

    private static GameState state(City city, Research research, Unit... units) {
        return new GameState(1, List.of(units), List.of(city), 0, List.of(research));
    }

    @ParameterizedTest
    @EnumSource(Technology.class)
    void everyTechnologyIsReachableAndDependsOnlyOnEarlierEras(Technology technology) {
        assertTrue(technology.era() >= 1 && technology.era() <= Technology.ERAS);
        assertEquals(technology.era() == 1, technology.requires().isEmpty());
        technology.requires().forEach(t -> assertTrue(t.era() < technology.era(), technology + " pide " + t));
        assertTrue(technology.row() >= 1 && technology.row() <= Technology.ROWS);
        assertEquals(1, Stream.of(Technology.values()).filter(t -> t.era() == technology.era() && t.row() == technology.row()).count(), "dos en el mismo sitio");
        assertTrue(technology.isNaval() || technology.requires().stream().noneMatch(Technology::isNaval), "sin mar no se llegaria a " + technology);
        List<Technology> lineage = technology.lineage();
        assertEquals(technology, lineage.getLast());
        assertEquals(lineage.size(), Set.copyOf(lineage).size());
        for (int i = 0; i < lineage.size(); i++) {
            assertTrue(lineage.subList(0, i).containsAll(lineage.get(i).requires()));
        }
    }

    @Test
    void eachThingComesFromOneTechnologyAndWhatItNeedsIsKnownBefore() {
        for (Technology technology : Technology.values()) {
            for (Project project : technology.projects) {
                assertEquals(technology, Technology.of(project));
                // Los pasos hacia el End van cada uno por su rama.
                assertTrue(project.requires == null || project.theme() == Project.Theme.FEATS || technology.lineage().contains(Technology.of(project.requires)), project.toString());
                assertTrue(project.resource == Resource.NONE
                        || technology.lineage().contains(Technology.of(project.resource.improvement)), project + " pide " + project.resource);
            }
        }
        for (Project project : List.of(Project.SETTLER, Project.BUILDER, Project.SCOUT)) {
            assertTrue(Research.NONE.allows(project));
        }
        assertTrue(Research.NONE.allows(Improvement.Kind.FARM));
    }

    @Test
    void scienceComesFromCitiesTheirPeopleAndLibraries() {
        assertEquals(3, city(0, HOME, 1, Industry.EMPTY).science(MAP, Nation.of(Faction.SIROCCO, Research.NONE)));
        assertEquals(6, city(0, HOME, 4, Industry.EMPTY).science(MAP, Nation.of(Faction.SIROCCO, knowing(Technology.PRINTING))));
        City learned = city(0, HOME, 4, new Industry(List.of(), Map.of(Project.LIBRARY, HOME), Map.of()));
        assertEquals(9, learned.science(MAP, Nation.of(Faction.SIROCCO, Research.NONE)));
        assertEquals(11, learned.science(MAP, Nation.of(Faction.SIROCCO, knowing(Technology.PRINTING))));
        GameState state = new GameState(1, List.of(), List.of(learned, city(1, FAR, 2, Industry.EMPTY)));
        assertEquals(9, state.science(0, Faction.SIROCCO, MAP));
        assertEquals(4, state.science(1, Faction.SIROCCO, MAP));
        assertEquals(0, state.science(2, Faction.SIROCCO, MAP));
    }

    @Test
    void choosingAFarTechnologyPlansTheWayToIt() {
        GameState state = state(city(0, HOME, 1, Industry.EMPTY), Research.NONE);
        assertTrue(state.needsResearch(0));
        assertFalse(state.needsResearch(1), "sin ciudades no hay ciencia que emplear");
        GameState planned = state.study(Technology.IRRIGATION, false, 0);
        assertFalse(planned.needsResearch(0));
        assertEquals(List.of(Technology.HUSBANDRY, Technology.POTTERY, Technology.IRRIGATION), planned.research(0).study().plan());
        assertSame(planned, planned.study(Technology.IRRIGATION, false, 0));
        assertSame(planned, planned.study(Technology.POTTERY, true, 0), "ya estaba en el plan");
        assertEquals(List.of(Technology.HUSBANDRY, Technology.POTTERY, Technology.IRRIGATION, Technology.WRITING),
                planned.study(Technology.WRITING, true, 0).research(0).study().plan());
        assertEquals(List.of(Technology.FISHING), planned.study(Technology.FISHING, false, 0).research(0).study().plan());
        assertSame(state, state.study(Technology.MINING, false, -1), "un observador no investiga");
        assertEquals(List.of(Technology.POTTERY), state.study(Technology.POTTERY, false, 1).research(1).study().plan());
    }

    @Test
    void scienceAdvancesThePlanAndNothingIsWasted() {
        Research research = Research.NONE.planning(Technology.MINING, false).advanced(4);
        assertEquals(3, research.study().turnsFor(Technology.MINING, 3));
        assertEquals(4, research.planning(Technology.POTTERY, false).advanced(5).study().progress().get(Technology.MINING), "lo dedicado se guarda");

        Research done = research.planning(Technology.HUSBANDRY, true).advanced(11);
        assertEquals(Set.of(Technology.MINING), done.known());
        assertEquals(Technology.HUSBANDRY, done.study().current());
        assertEquals(3, done.study().progress().get(Technology.HUSBANDRY), "lo que sobra pasa a la siguiente");

        Research idle = done.advanced(20).advanced(5);
        assertTrue(idle.isIdle());
        assertEquals(16, idle.study().spare(), "sin plan, la ciencia se acumula");
        assertEquals(2, idle.study().turnsFor(Technology.MASONRY, 10));
        assertEquals(Set.of(Technology.MINING, Technology.HUSBANDRY, Technology.MASONRY),
                idle.planning(Technology.MASONRY, false).advanced(20).known());
        assertSame(done, done.planning(Technology.MINING, false), "ya se conoce");
        assertEquals(-1, done.study().turnsFor(Technology.HUSBANDRY, 0));
    }

    @Test
    void theForecastIsWhatHappens() {
        for (Technology goal : Technology.values()) {
            GameState state = state(city(0, HOME, 3, Industry.EMPTY), Research.NONE).study(goal, false, 0);
            int turns = state.research(0).study().turnsFor(goal, 5);
            Research research = state.research(0);
            for (int i = 0; i < turns; i++) {
                assertFalse(research.has(goal));
                research = research.advanced(5);
            }
            assertTrue(research.has(goal), goal.toString());
        }
        Research all = Research.knowing(EnumSet.allOf(Technology.class));
        assertFalse(all.isIdle(), "no queda nada por investigar");
        assertNull(all.study().current());
    }

    @Test
    void technologiesOpenProjectsWhenTheTurnEnds() {
        GameState state = state(city(0, HOME, 1, Industry.EMPTY), Research.NONE).study(Technology.POTTERY, false, 0);
        for (int i = 0; i < 3; i++) {
            state = state.endTurn(SETUP, MAP);
            assertEquals(ProjectProblem.MISSING_TECHNOLOGY, state.problem(state.cityAt(HOME), Project.GRANARY, MAP));
            assertSame(state, state.enqueue(HOME, Project.GRANARY, -1, 0, MAP));
        }
        state = state.endTurn(SETUP, MAP);
        assertTrue(state.research(0).has(Technology.POTTERY));
        assertNull(state.problem(state.cityAt(HOME), Project.GRANARY, MAP));
        assertEquals(ProjectProblem.MISSING_TECHNOLOGY, state.problem(state.cityAt(HOME), Project.IRON_GOLEM, MAP),
                "lo primero que falta es saber hacerlo");
    }

    @Test
    void buildersNeedToKnowTheImprovementButNotToRepairIt() {
        City city = city(0, HOME, 1, Industry.EMPTY);
        GameState state = state(city, Research.NONE, unit(0, UnitType.BUILDER, 0, EAST));
        assertEquals(new Task(Task.Action.BUILD, Improvement.Kind.MINE, Task.Problem.MISSING_TECHNOLOGY),
                state.task(state.unit(0), MAP, Faction.SIROCCO));
        assertSame(state, state.work(0, 0, SETUP, MAP));
        assertFalse(state.worksites(0, MAP, Faction.SIROCCO).contains(EAST));
        GameState miner = state(city, knowing(Technology.MINING), unit(0, UnitType.BUILDER, 0, EAST));
        assertTrue(miner.worksites(0, MAP, Faction.SIROCCO).contains(EAST));
        assertNotNull(miner.work(0, 0, SETUP, MAP).improvementAt(EAST));
        GameState ruins = state(city(0, HOME, 1, Industry.EMPTY, new Improvement(EAST, Improvement.Kind.MINE, true)),
                Research.NONE, unit(0, UnitType.BUILDER, 0, EAST));
        assertFalse(ruins.work(0, 0, SETUP, MAP).improvementAt(EAST).pillaged());
    }

    @Test
    void someTechnologiesImproveTheLand() {
        int field = GRID.index(4, 4);
        City city = city(0, HOME, 6, Industry.EMPTY, new Improvement(field, Improvement.Kind.FARM, false),
                new Improvement(EAST, Improvement.Kind.MINE, false));
        GameState plain = state(city, Research.NONE);
        GameState wise = state(city, knowing(Technology.FISHING, Technology.IRRIGATION, Technology.REDSTONE));
        assertEquals(plain.food(WEST, MAP, Faction.SIROCCO) + 1, wise.food(WEST, MAP, Faction.SIROCCO));
        assertEquals(plain.food(field, MAP, Faction.SIROCCO) + 1, wise.food(field, MAP, Faction.SIROCCO));
        assertEquals(plain.food(EAST, MAP, Faction.SIROCCO), wise.food(EAST, MAP, Faction.SIROCCO));
        assertEquals(plain.production(EAST, MAP) + 1, wise.production(EAST, MAP));
        assertEquals(city.surplus(MAP, Nation.of(Faction.SIROCCO, Research.NONE), 0) + 2, city.surplus(MAP, Nation.of(Faction.SIROCCO, wise.research(0)), 0));
        assertEquals(city.production(MAP, Nation.of(Faction.SIROCCO, Research.NONE)) + 1, city.production(MAP, Nation.of(Faction.SIROCCO, wise.research(0))));
        assertEquals(plain.food(FAR, MAP, Faction.SIROCCO), wise.food(FAR, MAP, Faction.SIROCCO), "fuera de su tierra no");
        City ruined = city(0, HOME, 6, Industry.EMPTY, new Improvement(field, Improvement.Kind.FARM, true));
        assertEquals(MEADOW.food(), state(ruined, wise.research(0)).food(field, MAP, Faction.SIROCCO), "en ruinas no");
    }

    @Test
    void someTechnologiesImproveTheTroops() {
        Unit hurt = new Unit(0, UnitType.MILITIA, 0, FAR, UnitType.MILITIA.movement, Order.NONE, 50, 0, null);
        City city = city(0, HOME, 1, Industry.EMPTY);
        assertEquals(60, state(city, Research.NONE, hurt).endTurn(SETUP, MAP).unit(0).health());
        assertEquals(65, state(city, knowing(Technology.CAMPFIRES), hurt).endTurn(SETUP, MAP).unit(0).health());
        assertEquals(75, state(city, knowing(Technology.BREWING), hurt).endTurn(SETUP, MAP).unit(0).health());
        assertEquals(19, Sight.from(FAR, hurt, state(city, Research.NONE), MAP).cardinality());
        assertEquals(37, Sight.from(FAR, hurt, state(city, knowing(Technology.CARTOGRAPHY)), MAP).cardinality());
    }

    @Test
    void armorGoesOnEveryTroopAndEveryoneSeesIt() {
        City city = city(0, HOME, 1, Industry.EMPTY);
        GameState state = new GameState(1, List.of(unit(0, UnitType.MILITIA, 0, EAST), unit(1, UnitType.CAMEL_SCOUT, 0, FAR),
                unit(2, UnitType.MILITIA, 1, GRID.neighbor(EAST, 0))), List.of(city), 0, List.of(knowing(Technology.DIAMOND), Research.NONE)).endTurn(SETUP, MAP);
        assertEquals(2, state.unit(0).armor());
        assertEquals(5, state.unit(0).protection());
        assertEquals(0, state.unit(1).armor(), "los exploradores van ligeros");
        assertEquals(0, state.unit(2).armor());
        Match match = Match.resume(new Board(SETUP, MAP, new TerrainShape(MAP)), state, List.of(), null);
        GameState rival = match.view(1);
        assertEquals(Research.NONE, rival.research(0));
        // Quien ataca ve el golpe que va a dar de verdad, aunque no sepa lo que han investigado los demas.
        assertEquals(state.strike(state.unit(2), EAST, SETUP, MAP), rival.strike(rival.unit(2), EAST, SETUP, MAP));
        assertTrue(state.strike(state.unit(2), EAST, SETUP, MAP).dealt() < state.strike(state.unit(2).wearing(3), EAST, SETUP, MAP).dealt());
    }

    @Test
    void monstersArmThemselvesOnceEveryoneElseHas() {
        List<City> cities = List.of(city(0, HOME, 1, Industry.EMPTY), city(1, FAR, 1, Industry.EMPTY));
        List<Unit> den = List.of(unit(0, UnitType.ZOMBIE, Barbarians.OWNER, GRID.index(20, 5)));
        assertEquals(0, new GameState(1, den, cities, 0, List.of(knowing(Technology.NETHERITE), Research.NONE)).endTurn(SETUP, MAP).unit(0).armor());
        assertEquals(1, new GameState(1, den, cities, 0, List.of(knowing(Technology.NETHERITE), knowing(Technology.ARMOR))).endTurn(SETUP, MAP).unit(0).armor());
    }

    @Test
    void theLastErasHelpEverywhere() {
        int field = GRID.index(4, 4);
        int herd = GRID.index(4, 6);
        City city = city(0, HOME, 6, Industry.EMPTY, new Improvement(field, Improvement.Kind.FARM, false), new Improvement(herd, Improvement.Kind.PASTURE, false));
        GameState farmer = state(city, knowing(Technology.IRRIGATION));
        GameState breeder = state(city, knowing(Technology.BREEDING));
        assertEquals(farmer.food(herd, MAP, Faction.SIROCCO) + 1, breeder.food(herd, MAP, Faction.SIROCCO));
        assertEquals(farmer.production(herd, MAP) + 1, breeder.production(herd, MAP));
        GameState master = state(city, knowing(Technology.BONE_MEAL));
        assertEquals(farmer.food(field, MAP, Faction.SIROCCO) + 1, master.food(field, MAP, Faction.SIROCCO));
        assertEquals(3, farmer.research(0).charges(UnitType.BUILDER));
        assertEquals(4, master.research(0).charges(UnitType.BUILDER));
        assertEquals(3, master.research(0).charges(UnitType.CLERIC));

        City busy = city(0, HOME, 1, new Industry(List.of(new Industry.Job(Project.MILITIA, -1, 2)), Map.of(), Map.of()));
        assertEquals(30, state(busy, Research.NONE).price(busy, Faction.SIROCCO));
        assertEquals(20, state(busy, knowing(Technology.ENDER_CHESTS)).price(busy, Faction.SIROCCO));
    }

    @Test
    void shipsGoFartherWithConduits() {
        Unit ship = unit(0, UnitType.GUARDIAN, 0, WEST);
        GameState state = state(city(0, HOME, 1, Industry.EMPTY), knowing(Technology.CONDUITS), ship, unit(1, UnitType.MILITIA, 0, EAST)).endTurn(SETUP, MAP);
        assertEquals(UnitType.GUARDIAN.movement + 1, state.unit(0).movesLeft());
        assertEquals(UnitType.MILITIA.movement, state.unit(1).movesLeft());
        assertEquals(state.movement(state.unit(0)), state.unit(0).movesLeft());
    }

    @Test
    void starChartsShowTheWholeMapButNotWhoMovesInIt() {
        City home = city(0, HOME, 1, Industry.EMPTY);
        City rival = city(1, FAR, 1, Industry.EMPTY);
        Unit guard = unit(0, UnitType.MILITIA, 1, FAR);
        Board board = new Board(SETUP, MAP, new TerrainShape(MAP));
        GameState blind = Match.resume(board, new GameState(1, List.of(guard), List.of(home, rival)), List.of(), null).view(0);
        assertFalse(blind.fog().isExplored(FAR));
        assertNull(blind.cityAt(FAR));
        GameState wise = Match.resume(board, new GameState(1, List.of(guard), List.of(home, rival), 0, List.of(knowing(Technology.STAR_CHARTS))), List.of(), null).view(0);
        assertTrue(wise.fog().isExplored(FAR));
        assertFalse(wise.fog().isVisible(FAR));
        assertNotNull(wise.cityAt(FAR));
        assertNull(wise.unitAt(FAR));
    }

    @Test
    void savedResearchFitsTheNewTree() {
        Research old = Research.resumed(new Study<>(Set.of(Technology.POTTERY, Technology.WRITING, Technology.MINING, Technology.MASONRY, Technology.DRILL, Technology.SMELTING,
                Technology.REDSTONE), List.of(Technology.RESONANCE), Map.of(Technology.RESONANCE, 50, Technology.SMELTING, 3), Set.of(), 4), true);
        assertTrue(old.allows(Project.TEMPLE), "el templo venia con la escritura");
        assertTrue(old.allows(Project.WORKSHOP), "y el taller, con la redstone");
        assertEquals(List.of(Technology.ARMOR, Technology.FORTIFICATION, Technology.RESONANCE), old.study().plan(), "con lo que ahora va antes");
        assertEquals(Map.of(Technology.RESONANCE, 50), old.study().progress());
        assertEquals(4, old.study().spare());
        Research scientist = Research.resumed(new Study<>(Set.of(Technology.THE_END), List.of(), Map.of(), Set.of(), 0), true);
        for (Project step : List.of(Project.END_PORTAL, Project.ENDER_EYES, Project.EXPEDITION)) {
            assertTrue(scientist.allows(step));
        }
        Research today = Research.resumed(new Study<>(Set.of(Technology.POTTERY, Technology.WRITING), List.of(Technology.CARTOGRAPHY), Map.of(), Set.of(), 0), false);
        assertFalse(today.allows(Project.TEMPLE));
        assertEquals(List.of(Technology.FISHING, Technology.CARPENTRY, Technology.CARTOGRAPHY), today.study().plan(), "con lo que hoy hace falta");
    }

    @Test
    void whereThereIsNoSeaNobodyStudiesIt() {
        assertFalse(Technology.of(World.END).contains(Technology.CONDUITS));
        assertEquals(Technology.values().length, Technology.of(World.NETHER).size());
        assertFalse(Research.knowing(Technology.of(World.END)).isIdle());
    }

    @Test
    void rivalsDoNotSeeWhatOthersKnow() {
        GameState state = new GameState(1, List.of(unit(0, UnitType.MILITIA, 0, HOME), unit(1, UnitType.MILITIA, 1, EAST)), List.of(), 0,
                List.of(knowing(Technology.MINING), knowing(Technology.POTTERY)));
        Match match = Match.resume(new Board(SETUP, MAP, new TerrainShape(MAP)), state, List.of(), null);
        assertTrue(match.view(0).research(0).has(Technology.MINING));
        assertEquals(Research.NONE, match.view(0).research(1));
        assertEquals(Research.NONE, match.view(1).research(0));
        assertTrue(match.view(1).research(1).has(Technology.POTTERY));
    }

    @Test
    void oldGamesKeepWhatTheyCouldAlreadyDo() {
        City army = city(0, HOME, 3, new Industry(List.of(new Industry.Job(Project.WALLS, -1, 5)),
                Map.of(Project.CAMP, EAST), Map.of(Project.GRANARY, 2)));
        GameState old = new GameState(9, List.of(unit(0, UnitType.CAMEL_SCOUT, 0, FAR), unit(1, UnitType.WARDEN, 1, EAST)), List.of(army));
        GameState state = old.inheritingResearch(SETUP);
        assertEquals(Set.of(Technology.DRILL, Technology.POTTERY, Technology.MINING, Technology.MASONRY), state.research(0).known());
        assertEquals(Set.copyOf(Technology.RESONANCE.lineage()), state.research(1).known());
        assertEquals(old.cities(), state.cities());
        assertTrue(state.endTurn(SETUP, MAP).cityAt(HOME).industry().queue().getFirst().progress() > 5);
    }

    @Test
    void capturedCitiesKeepTheirBuildingsButNotTheKnowledge() {
        City city = city(1, HOME, 3, new Industry(List.of(), Map.of(Project.GRANARY, HOME), Map.of()),
                new Improvement(EAST, Improvement.Kind.MINE, false));
        GameState taken = state(city.capturedBy(0), Research.NONE);
        assertTrue(taken.cityAt(HOME).industry().has(Project.GRANARY));
        assertEquals(HILL.production() + 1, taken.production(EAST, MAP));
        assertEquals(ProjectProblem.MISSING_TECHNOLOGY, taken.problem(taken.cityAt(HOME), Project.WALLS, MAP));
    }
}
