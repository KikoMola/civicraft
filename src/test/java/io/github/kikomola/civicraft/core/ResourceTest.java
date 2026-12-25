package io.github.kikomola.civicraft.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class ResourceTest {
    private static final HexGrid GRID = new HexGrid(16, 11);
    private static final GameSetup SETUP =
            new GameSetup(MapSize.TINY, MapShape.PANGAEA, 0, List.of(Faction.SIROCCO, Faction.BLIZZARD));
    private static final int HOME = GRID.index(4, 5);
    private static final int EAST = GRID.index(5, 5);
    private static final int WEST = GRID.index(3, 5);
    private static final int FAR = GRID.index(10, 5);
    private static final Tile MEADOW = new Tile(Terrain.GRASSLAND, Relief.FLAT, Feature.NONE);
    private static final Tile HILL = new Tile(Terrain.GRASSLAND, Relief.HILLS, Feature.NONE);

    /** Pradera con hierro al este de la ciudad y un cerdo al oeste. */
    private static final BoardMap MAP = map(Map.of(EAST, HILL.with(Resource.IRON), WEST, MEADOW.with(Resource.PIGS)));

    private static BoardMap map(Map<Integer, Tile> special) {
        Tile[] tiles = new Tile[GRID.tileCount()];
        Arrays.fill(tiles, MEADOW);
        special.forEach((tile, value) -> tiles[tile] = value);
        return new BoardMap(GRID, tiles, 0);
    }

    private static Unit unit(int id, UnitType type, int owner, int tile) {
        return new Unit(id, type, owner, tile, type.movement);
    }

    private static City city(int population, Industry industry) {
        return new City(0, 0, HOME, population, 0,
                List.of(HOME, EAST, WEST, GRID.index(4, 4), GRID.index(4, 6), GRID.index(3, 4), GRID.index(3, 6)),
                industry, 0, City.MAX_HEALTH, 0);
    }

    private static final Research SMITH = Research.knowing(List.of(Technology.SMELTING, Technology.HUSBANDRY));

    private static GameState state(City city, Unit... units) {
        return new GameState(1, List.of(units), List.of(city), 0, List.of(SMITH));
    }

    private static final Industry ARMY = new Industry(List.of(), Map.of(Project.CAMP, GRID.index(3, 4), Project.BARRACKS, GRID.index(3, 4)), Map.of());

    @Test
    void aFarmFeedsOneMoreAndTakesAChargeAndTheTurn() {
        int field = GRID.index(4, 4);
        GameState before = state(city(1, Industry.EMPTY), unit(0, UnitType.BUILDER, 0, field));
        assertEquals(new Task(Task.Action.BUILD, Improvement.Kind.FARM, null), before.task(before.unit(0), MAP, Faction.SIROCCO));
        assertSame(before, before.work(0, 1, SETUP, MAP), "la unidad es de otro");

        GameState after = before.work(0, 0, SETUP, MAP);
        assertEquals(2, after.unit(0).charges());
        assertEquals(0, after.unit(0).movesLeft());
        assertEquals(before.food(field, MAP, Faction.SIROCCO) + 1, after.food(field, MAP, Faction.SIROCCO));
        assertEquals(before.cityAt(HOME).surplus(MAP, Nation.of(Faction.SIROCCO, SMITH), 0) + 1, after.cityAt(HOME).surplus(MAP, Nation.of(Faction.SIROCCO, SMITH), 0));
        assertEquals(List.of(field), after.cityAt(HOME).worked(MAP, Nation.of(Faction.SIROCCO, SMITH)), "la ciudad prefiere la casilla mejorada");
        assertSame(after, after.work(0, 0, SETUP, MAP));
        assertEquals(Task.Problem.ALREADY_THERE, after.endTurn(SETUP, MAP).task(after.endTurn(SETUP, MAP).unit(0), MAP, Faction.SIROCCO).problem());
    }

    @Test
    void theBuilderIsSpentWithItsThirdWork() {
        GameState state = state(city(1, Industry.EMPTY), unit(0, UnitType.BUILDER, 0, EAST));
        for (int tile : new int[] {EAST, WEST, GRID.index(4, 6)}) {
            assertNotNull(state.unit(0));
            state = state.placing(0, tile, 2).work(0, 0, SETUP, MAP);
        }
        assertNull(state.unit(0));
        assertEquals(List.of(Improvement.Kind.MINE, Improvement.Kind.PASTURE, Improvement.Kind.FARM),
                state.cityAt(HOME).improvements().stream().map(Improvement::kind).toList());
    }

    @Test
    void buildersOnlyWorkSuitableOwnTiles() {
        int camp = GRID.index(3, 4);
        GameState state = state(city(1, ARMY), unit(0, UnitType.BUILDER, 0, FAR), unit(1, UnitType.BUILDER, 0, HOME),
                unit(2, UnitType.BUILDER, 0, camp), unit(3, UnitType.BUILDER, 1, EAST), unit(4, UnitType.SETTLER, 0, WEST));
        assertEquals(Task.Problem.NOT_OUR_LAND, state.task(state.unit(0), MAP, Faction.SIROCCO).problem());
        assertEquals(Task.Problem.UNSUITABLE, state.task(state.unit(1), MAP, Faction.SIROCCO).problem());
        assertEquals(Task.Problem.UNSUITABLE, state.task(state.unit(2), MAP, Faction.SIROCCO).problem());
        assertEquals(Task.Problem.NOT_OUR_LAND, state.task(state.unit(3), MAP, Faction.BLIZZARD).problem());
        assertNull(state.task(state.unit(4), MAP, Faction.SIROCCO));
        for (Unit unit : state.units()) {
            assertSame(state, state.work(unit.id(), unit.owner(), SETUP, MAP));
        }
        assertEquals(5, state.worksites(0, MAP, Faction.SIROCCO).size(), "todo el territorio menos el centro y el campamento");
        assertTrue(state.worksites(1, MAP, Faction.BLIZZARD).isEmpty());
    }

    @Test
    void whatFitsDependsOnTheGroundAndTheFaction() {
        Tile dune = new Tile(Terrain.DESERT, Relief.FLAT, Feature.NONE);
        Tile forest = new Tile(Terrain.GRASSLAND, Relief.HILLS, Feature.FOREST);
        assertEquals(Improvement.Kind.FARM, Improvement.fitting(dune, Faction.SIROCCO));
        assertNull(Improvement.fitting(dune, Faction.BLIZZARD));
        assertEquals(Improvement.Kind.FARM, Improvement.fitting(dune.with(Resource.WHEAT), Faction.BLIZZARD));
        assertEquals(Improvement.Kind.MINE, Improvement.fitting(HILL, Faction.SIROCCO));
        assertEquals(Improvement.Kind.MINE, Improvement.fitting(dune.with(Resource.GHAST_TEARS), Faction.BLIZZARD));
        assertEquals(Improvement.Kind.SAWMILL, Improvement.fitting(forest, Faction.SIROCCO));
        assertNull(Improvement.fitting(new Tile(Terrain.COAST, Relief.FLAT, Feature.NONE), Faction.SIROCCO));
        assertEquals(Improvement.Kind.PLATFORM, Improvement.fitting(new Tile(Terrain.COAST, Relief.FLAT, Feature.NONE, Resource.FISH), Faction.SIROCCO));
        assertEquals(3, Faction.SIROCCO.food(dune.with(Resource.WHEAT)), "el recurso se suma a lo que da su tierra");
    }

    @Test
    void heavyTroopsNeedAWorkingMine() {
        GameState state = state(city(4, ARMY), unit(0, UnitType.BUILDER, 0, EAST), unit(1, UnitType.MILITIA, 1, FAR));
        assertEquals(ProjectProblem.MISSING_RESOURCE, state.problem(state.cityAt(HOME), Project.HEAVY, MAP));
        assertSame(state, state.enqueue(HOME, Project.HEAVY, -1, 0, MAP));
        assertNull(state.problem(state.cityAt(HOME), Project.MILITIA, MAP), "las milicias no piden nada");

        GameState mined = state.work(0, 0, SETUP, MAP);
        assertEquals(1, mined.sources(0, Resource.IRON, MAP));
        assertEquals(0, mined.sources(1, Resource.IRON, MAP));
        GameState forging = mined.enqueue(HOME, Project.HEAVY, -1, 0, MAP).enqueue(HOME, Project.MILITIA, -1, 0, MAP).endTurn(SETUP, MAP);
        int progress = forging.cityAt(HOME).industry().queue().getFirst().progress();
        assertTrue(progress > 0);

        // Un enemigo saquea la mina: el golem se aparta con lo avanzado y la ciudad sigue con lo siguiente.
        GameState raided = forging.placing(0, WEST, 2).placing(1, EAST, 2);
        assertEquals(new Task(Task.Action.PILLAGE, Improvement.Kind.MINE, null), raided.task(raided.unit(1), MAP, Faction.BLIZZARD));
        raided = raided.work(1, 1, SETUP, MAP);
        assertTrue(raided.improvementAt(EAST).pillaged());
        assertNull(raided.task(raided.unit(1), MAP, Faction.BLIZZARD), "ya no queda nada que saquear");
        assertEquals(0, raided.sources(0, Resource.IRON, MAP));
        assertEquals(HILL.with(Resource.IRON).production(), raided.production(EAST, MAP));
        raided = raided.endTurn(SETUP, MAP);
        Industry industry = raided.cityAt(HOME).industry();
        assertEquals(Project.MILITIA, industry.queue().getFirst().project());
        assertTrue(industry.queue().getFirst().progress() > 0);
        assertEquals(progress, industry.shelved().get(Project.HEAVY));

        // Repararla no gasta al constructor.
        GameState repaired = raided.placing(1, FAR, 2).placing(0, EAST, 2);
        int charges = repaired.unit(0).charges();
        repaired = repaired.work(0, 0, SETUP, MAP);
        assertEquals(charges, repaired.unit(0).charges());
        assertEquals(1, repaired.sources(0, Resource.IRON, MAP));
    }

    @Test
    void pillagingHealsAndOnlyGroundTroopsDoIt() {
        City farmed = city(1, Industry.EMPTY).with(new Improvement(EAST, Improvement.Kind.MINE, false));
        GameState state = state(farmed, new Unit(0, UnitType.MILITIA, 1, EAST, 2, Order.NONE, 50));
        GameState after = state.work(0, 1, SETUP, MAP);
        assertEquals(75, after.unit(0).health());
        assertEquals(0, after.unit(0).movesLeft());
        for (UnitType type : new UnitType[] {UnitType.GHAST, UnitType.SETTLER}) {
            GameState other = state(farmed, unit(0, type, 1, EAST));
            assertNull(other.task(other.unit(0), MAP, Faction.BLIZZARD));
        }
        GameState owner = state(farmed, unit(0, UnitType.MILITIA, 0, EAST));
        assertNull(owner.task(owner.unit(0), MAP, Faction.SIROCCO), "nadie saquea lo suyo");
    }

    @Test
    void aCityExploitsWhatItIsBuiltOnAndZonesLeaveResourcesAlone() {
        BoardMap onIron = map(Map.of(HOME, HILL.with(Resource.IRON), EAST, MEADOW.with(Resource.WHEAT)));
        City city = city(1, Industry.EMPTY).with(new Improvement(WEST, Improvement.Kind.FARM, false));
        assertEquals(1, state(city).sources(0, Resource.IRON, onIron));
        assertFalse(city.zoneSites(Project.CAMP, onIron).contains(EAST));
        assertFalse(city.zoneSites(Project.CAMP, onIron).contains(WEST));
        assertEquals(4, city.zoneSites(Project.CAMP, onIron).size());
        City taken = city.capturedBy(1);
        assertEquals(city.improvements(), taken.improvements());
        assertEquals(1, state(taken).sources(1, Resource.IRON, onIron));
    }

    @Test
    void herdsVaryWithoutTouchingTheRestOfTheMap() {
        BoardMap map = MapGenerator.generate(MapSize.STANDARD, MapShape.CONTINENTS, 3);
        Set<Resource> herds = EnumSet.noneOf(Resource.class);
        for (int i = 0; i < map.grid().tileCount(); i++) {
            Resource resource = map.tile(i).resource();
            if (resource.isLivestock()) {
                herds.add(resource);
                assertEquals(Improvement.Kind.PASTURE, resource.improvement);
            }
        }
        assertEquals(EnumSet.of(Resource.PIGS, Resource.COWS, Resource.SHEEP, Resource.CHICKENS), herds);
    }

    @ParameterizedTest
    @EnumSource(MapShape.class)
    void everyMapHasEveryDepositAndEveryPlayerStartsNearFood(MapShape shape) {
        for (MapSize size : MapSize.values()) {
            for (long seed = 0; seed < 12; seed++) {
                BoardMap map = MapGenerator.generate(size, shape, seed);
                int[] count = new int[Resource.values().length];
                for (int i = 0; i < map.grid().tileCount(); i++) {
                    Resource resource = map.tile(i).resource();
                    count[resource.ordinal()]++;
                    if (resource == Resource.NONE) {
                        continue;
                    }
                    for (int d = 0; d < HexGrid.DIRECTIONS; d++) {
                        int nb = map.grid().neighbor(i, d);
                        assertTrue(nb < 0 || map.tile(nb).resource() == Resource.NONE, "recursos pegados");
                    }
                    assertTrue(resource == Resource.FISH ? map.tile(i).terrain().water
                            : Improvement.fitting(map.tile(i), Faction.SIROCCO) == resource.improvement);
                }
                // Las clases de ganado se reparten los pastos: en un mapa pequeno puede faltar alguna, pero no todas.
                assertTrue(Arrays.stream(Resource.values()).filter(Resource::isLivestock).mapToInt(r -> count[r.ordinal()]).sum() > 0);
                for (Resource resource : Resource.values()) {
                    assertTrue(resource.isLivestock() || count[resource.ordinal()] >= (resource.strategic ? 2 : 1), size + " " + seed + ": falta " + resource);
                }
                List<Faction> players = IntStream.range(0, size.defaultPlayers).mapToObj(i -> Faction.PLAYABLE.get(i % Faction.PLAYABLE.size())).toList();
                for (int start : StartPositions.choose(map, players)) {
                    assertTrue(StartPositions.bonusesNear(map, start) >= StartPositions.START_BONUSES,
                            "salida pobre en " + size + " " + seed);
                }
            }
        }
    }
}
