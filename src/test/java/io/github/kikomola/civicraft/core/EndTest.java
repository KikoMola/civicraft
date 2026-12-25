package io.github.kikomola.civicraft.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.BitSet;
import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

/** Las reglas propias del End y de sus endermen. */
class EndTest {
    private static final HexGrid GRID = new HexGrid(20, 11);
    private static final GameSetup SETUP = new GameSetup(World.END, MapSize.TINY, MapShape.PANGAEA, 0,
            List.of(Faction.ENDERMEN, Faction.BLIZZARD), Skill.RUTHLESS, true, true);
    /** Dos islas, con el vacio de la columna 8 a la 12, y un portal en cada una. */
    private static final int WEST = GRID.index(5, 5);
    private static final int EAST = GRID.index(15, 5);
    private static final BoardMap MAP = map();

    private static BoardMap map() {
        Tile[] tiles = new Tile[GRID.tileCount()];
        for (int tile = 0; tile < tiles.length; tile++) {
            boolean gap = GRID.col(tile) >= 8 && GRID.col(tile) <= 12 || GRID.col(tile) >= 18;
            tiles[tile] = gap ? new Tile(Terrain.COAST, Relief.FLAT, Feature.VOID)
                    : new Tile(Terrain.PLAINS, Relief.FLAT, tile == WEST || tile == EAST ? Feature.GATEWAY : Feature.NONE);
        }
        return new BoardMap(GRID, tiles, 0, World.END);
    }

    private static Unit unit(int id, UnitType type, int owner, int tile) {
        return new Unit(id, type, owner, tile, type.movement);
    }

    private static City city(int owner, int tile) {
        return new City(owner, 0, tile, 1, 0, List.of(tile), Industry.EMPTY, owner, City.MAX_HEALTH, 0, List.of(), 0, Faith.NONE);
    }

    private static GameState state(List<City> cities, Unit... units) {
        return new GameState(1, List.of(units), cities);
    }

    // --- El mundo ---

    @Test
    void theVoidStopsEveryoneWhoCannotFly() {
        GameState state = state(List.of(), unit(0, UnitType.MILITIA, 0, WEST), unit(1, UnitType.STRIDER, 0, WEST + 1), unit(2, UnitType.BEES, 0, WEST - 1));
        int nothing = GRID.index(8, 5);
        assertFalse(state.canEnter(state.unit(0), nothing, MAP));
        assertFalse(state.canEnter(state.unit(1), nothing, MAP));
        assertTrue(state.canEnter(state.unit(2), nothing, MAP));
        City coast = city(0, GRID.index(7, 5));
        GameState learned = new GameState(1, List.of(), List.of(coast), 0, List.of(Research.knowing(List.of(Technology.values()))), List.of(), List.of(), List.of(), List.of(), Fog.CLEAR);
        assertEquals(ProjectProblem.NO_WATER, learned.problem(coast, Project.BOAT, MAP));
    }

    @Test
    void gatewaysAreOneStepApart() {
        GameState state = state(List.of(), unit(0, UnitType.MILITIA, 0, WEST));
        var reachable = state.reachable(state.unit(0), MAP, Faction.BLIZZARD);
        assertEquals(UnitType.MILITIA.movement - 1, reachable.get(EAST).movesLeft());
        assertTrue(reachable.containsKey(EAST + 1));
        GameState blocked = state(List.of(), unit(0, UnitType.MILITIA, 0, WEST), unit(1, UnitType.MILITIA, 1, EAST));
        assertFalse(blocked.reachable(blocked.unit(0), MAP, Faction.BLIZZARD).containsKey(EAST));
    }

    @Test
    void fromAGatewayOneSeesTheOthers() {
        BitSet seen = Sight.of(0, state(List.of(), unit(0, UnitType.MILITIA, 0, WEST)), MAP);
        assertTrue(seen.get(EAST) && seen.get(EAST + 1));
        assertFalse(Sight.of(0, state(List.of(), unit(0, UnitType.MILITIA, 0, WEST - 1)), MAP).get(EAST));
    }

    @Test
    void longRoutesGoThroughGateways() {
        GameState state = state(List.of(), unit(0, UnitType.MILITIA, 0, WEST - 3));
        Routes routes = Routes.of(state, state.unit(0), MAP, Faction.BLIZZARD, 30);
        assertEquals(List.of(WEST - 3, WEST - 2, WEST - 1, WEST, EAST, EAST + 1), routes.to(EAST + 1));
    }

    @Test
    void nobodySettlesOnAGateway() {
        GameState state = state(List.of(), unit(0, UnitType.SETTLER, 0, WEST), unit(1, UnitType.SETTLER, 0, EAST + 1));
        assertEquals(FoundingProblem.GATEWAY, state.foundingProblem(state.unit(0), MAP));
        assertNull(state.foundingProblem(state.unit(1), MAP));
        City home = new City(0, 0, WEST + 1, 1, 0, List.of(WEST + 1, WEST), Industry.EMPTY, 0, City.MAX_HEALTH, 0, List.of(), 0, Faith.NONE);
        assertFalse(home.zoneSites(Project.CAMP, MAP).contains(WEST));
    }

    @Test
    void everyIslandWithRoomHasAGateway() {
        for (MapShape shape : MapShape.values()) {
            for (long seed = 0; seed < 6; seed++) {
                BoardMap map = MapGenerator.generate(World.END, MapSize.SMALL, shape, seed);
                int[] sizes = StartPositions.passableRegionSizes(map);
                assertTrue(map.gateways().length >= 2, shape + " " + seed);
                for (int tile = 0; tile < sizes.length; tile++) {
                    Tile here = map.tile(tile);
                    assertFalse(here.isNavigable());
                    assertTrue(here.resource() != Resource.FISH && here.resource() != Resource.PRISMARINE);
                    if (map.isGateway(tile)) {
                        assertTrue(here.isPassable() && here.resource() == Resource.NONE && sizes[tile] >= 8);
                    }
                }
                List<Integer> starts = StartPositions.choose(map, List.of(Faction.ENDERMEN, Faction.TAIGA, Faction.SIROCCO));
                Unit settler = unit(0, UnitType.MILITIA, 0, starts.getFirst());
                Routes routes = Routes.of(new GameState(1, List.of(settler), List.of()), settler, map, Faction.TAIGA, 200);
                assertTrue(starts.stream().allMatch(routes::reaches), shape + " " + seed + ": se llega a todos a pie");
                assertTrue(starts.stream().noneMatch(map::isGateway));
            }
        }
    }

    @Test
    void explorersCrossTheGateways() {
        GameSetup setup = new GameSetup(World.END, MapSize.SMALL, MapShape.ARCHIPELAGO, 3, List.of(Faction.TAIGA, Faction.ENDERMEN), Skill.RUTHLESS, false, true);
        BoardMap map = MapGenerator.generate(World.END, setup.size(), setup.shape(), setup.seed());
        Match match = Match.start(new Board(setup, map, new TerrainShape(map)));
        for (Unit unit : match.state().units()) {
            if (unit.type().isScout()) {
                match = match.explore(unit.id(), unit.owner()).match();
            }
        }
        int start = match.view(0).fog().explored().cardinality();
        for (int turn = 0; turn < 40; turn++) {
            match = match.endTurn().match();
        }
        for (int player = 0; player < 2; player++) {
            int home = StartPositions.passableRegionSizes(map)[match.state().units().get(2 * player).tile()];
            assertTrue(match.view(player).fog().explored().cardinality() > start + home, "ha salido de su isla");
        }
    }

    @Test
    void theEndHasItsOwnMonsters() {
        for (int turn = 0; turn < 200; turn++) {
            UnitType monster = Barbarians.monster(turn, new Camp(GRID.index(7, 5), 0), MAP);
            assertTrue(List.of(UnitType.ZOMBIE, UnitType.SKELETON, UnitType.PHANTOM, UnitType.CREEPER).contains(monster), monster.id());
        }
    }

    // --- Endermen ---

    @Test
    void anEndermanJumpsOverAnythingButLandsOnGround() {
        int edge = GRID.index(7, 5);
        Tile[] tiles = IntStream.range(0, GRID.tileCount()).mapToObj(MAP::tile).toArray(Tile[]::new);
        for (int row = 0; row < GRID.rows(); row++) {
            tiles[GRID.index(9, row)] = new Tile(Terrain.PLAINS, Relief.FLAT, Feature.NONE);
        }
        BoardMap map = new BoardMap(GRID, tiles, 0, World.END);
        GameState state = state(List.of(), unit(0, UnitType.ENDERMAN, 0, edge), unit(1, UnitType.MILITIA, 0, edge - 1));
        var reachable = state.reachable(state.unit(0), map, Faction.ENDERMEN);
        assertFalse(reachable.containsKey(GRID.index(8, 5)));
        assertEquals(1, reachable.get(GRID.index(9, 5)).movesLeft());
        assertFalse(state.reachable(state.unit(1), map, Faction.ENDERMEN).containsKey(GRID.index(9, 5)));
        assertNull(reachable.get(GRID.index(13, 5)));
    }

    @Test
    void pearlsJoinTheirCitiesForCiviliansAndScouts() {
        int west = GRID.index(2, 2);
        int east = GRID.index(16, 8);
        GameState state = state(List.of(city(0, west), city(0, east)), unit(0, UnitType.BUILDER, 0, west));
        assertEquals(1, state.reachable(state.unit(0), MAP, Faction.ENDERMEN).get(east).movesLeft());
        assertFalse(state.reachable(state.unit(0), MAP, Faction.BLIZZARD).containsKey(east));
        GameState lost = state(List.of(city(0, west), city(1, east)), unit(0, UnitType.BUILDER, 0, west));
        assertFalse(lost.reachable(lost.unit(0), MAP, Faction.ENDERMEN).containsKey(east));
        for (UnitType type : UnitType.values()) {
            if (!type.sails && !type.isAircraft()) { // esos, siempre, y volando
                GameState walker = state(List.of(city(0, west), city(0, east)), unit(0, type, 0, west));
                assertEquals(type.isCivilian() || type.isScout(), walker.reachable(walker.unit(0), MAP, Faction.ENDERMEN).containsKey(east), type.id());
            }
        }
    }

    @Test
    void roughGroundSlowsThemLess() {
        Tile rough = new Tile(Terrain.GRASSLAND, Relief.HILLS, Feature.JUNGLE);
        assertEquals(3, rough.movementCost());
        assertEquals(2, Faction.ENDERMEN.movementCost(rough));
        assertEquals(1, Faction.ENDERMEN.movementCost(new Tile(Terrain.GRASSLAND, Relief.FLAT, Feature.JUNGLE)));
        assertEquals(1, Faction.ENDERMEN.movementCost(new Tile(Terrain.GRASSLAND, Relief.FLAT, Feature.NONE)));
        assertEquals(rough.food(), Faction.ENDERMEN.food(rough));
        assertTrue(Arrays.stream(Terrain.values()).noneMatch(terrain -> Faction.ENDERMEN.isHomeland(new Tile(terrain, Relief.FLAT, Feature.NONE))));
    }

    @Test
    void endermitesHealWithTheirPrey() {
        GameState state = state(List.of(), unit(0, UnitType.ENDERMITES, 0, 45).hurt(50), unit(1, UnitType.MILITIA, 1, 46));
        Strike strike = state.strike(state.unit(0), 46, SETUP, MAP);
        assertEquals(50 - strike.taken() + strike.dealt() / GameState.LEECHED, state.apply(strike).unit(0).health());
        GameState siege = state(List.of(city(1, 46)), unit(0, UnitType.ENDERMITES, 0, 45).hurt(50));
        Strike bite = siege.strike(siege.unit(0), 46, SETUP, MAP);
        assertEquals(50 - bite.taken(), siege.apply(bite).unit(0).health());
    }

    @Test
    void shulkersLeaveTheirVictimFloating() {
        GameState state = state(List.of(), unit(0, UnitType.SHULKER, 0, 45), unit(1, UnitType.CAMEL_SCOUT, 1, 47));
        GameState after = state.apply(state.strike(state.unit(0), 47, SETUP, MAP));
        assertTrue(after.unit(1).adrift());
        GameState next = after.endTurn(SETUP, MAP);
        assertEquals(1, next.unit(1).movesLeft());
        assertFalse(next.unit(1).adrift());
        assertEquals(UnitType.CAMEL_SCOUT.movement, next.endTurn(SETUP, MAP).unit(1).movesLeft());
    }

    @Test
    void anEndermanCarriesAShulker() {
        Fusion fusion = Fusion.of(unit(0, UnitType.ENDERMAN, 0, 45), unit(1, UnitType.SHULKER, 0, 46), Research.NONE);
        assertNotNull(fusion);
        assertEquals(UnitType.PORTER, fusion.result().type());
        assertEquals(Fusion.RIDING, fusion.missing());
        assertEquals(UnitType.Trait.LEVITATION, fusion.result().type().trait, "con las manos ocupadas no se teletransporta");
    }
}
