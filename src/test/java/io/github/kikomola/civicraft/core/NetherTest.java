package io.github.kikomola.civicraft.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

/** Las reglas propias del Nether y de sus piglins. */
class NetherTest {
    private static final HexGrid GRID = new HexGrid(16, 11);
    private static final GameSetup SETUP = new GameSetup(World.NETHER, MapSize.TINY, MapShape.PANGAEA, 0,
            List.of(Faction.PIGLINS, Faction.BLIZZARD), Skill.RUTHLESS, true);
    private static final int SHORE = GRID.index(5, 5);
    private static final int LAVA = GRID.index(6, 5);
    private static final int INLAND = GRID.index(3, 5);

    private static BoardMap map(World world) {
        Tile[] tiles = new Tile[GRID.tileCount()];
        Arrays.fill(tiles, new Tile(Terrain.PLAINS, Relief.FLAT, Feature.NONE));
        tiles[LAVA] = new Tile(Terrain.COAST, Relief.FLAT, Feature.NONE);
        return new BoardMap(GRID, tiles, 0, world);
    }

    private static Unit unit(int id, UnitType type, int owner, int tile) {
        return new Unit(id, type, owner, tile, type.movement);
    }

    private static City city(int owner, int tile, List<Integer> territory, Industry industry, Improvement... improvements) {
        return new City(owner, 0, tile, 1, 0, territory, industry, owner, City.MAX_HEALTH, 0, List.of(improvements), 0, Faith.NONE);
    }

    private static Industry training(Project project, int progress) {
        return Industry.EMPTY.with(List.of(new Industry.Job(project, -1, progress)));
    }

    private static int healthAfterTurn(GameState state, World world) {
        return state.endTurn(SETUP, map(world)).unit(0).health();
    }

    @Test
    void lavaBurnsWhoeverEndsTheTurnBesideIt() {
        GameState shore = new GameState(1, List.of(unit(0, UnitType.MILITIA, 0, SHORE)), List.of());
        assertEquals(100 - World.SCORCH, healthAfterTurn(shore, World.NETHER));
        assertEquals(100, healthAfterTurn(shore, World.OVERWORLD));
        GameState inland = new GameState(1, List.of(unit(0, UnitType.MILITIA, 0, INLAND)), List.of());
        assertEquals(100, healthAfterTurn(inland, World.NETHER));
    }

    @Test
    void lavaNeverKills() {
        Unit weak = unit(0, UnitType.MILITIA, 0, SHORE).hurt(97);
        assertTrue(healthAfterTurn(new GameState(1, List.of(weak), List.of()), World.NETHER) >= 1);
    }

    @Test
    void homeFlyersAndLavaWalkersAreSafe() {
        City home = city(0, INLAND, List.of(INLAND, SHORE), Industry.EMPTY);
        assertEquals(100, healthAfterTurn(new GameState(1, List.of(unit(0, UnitType.MILITIA, 0, SHORE)), List.of(home)), World.NETHER));
        for (UnitType type : List.of(UnitType.STRIDER, UnitType.BEES, UnitType.PARROT)) {
            assertEquals(100, healthAfterTurn(new GameState(1, List.of(unit(0, type, 0, SHORE)), List.of()), World.NETHER), type.id());
        }
    }

    @Test
    void striderWalksOnLava() {
        GameState state = new GameState(1, List.of(unit(0, UnitType.STRIDER, 0, SHORE), unit(1, UnitType.MILITIA, 0, INLAND)), List.of());
        assertTrue(state.canEnter(state.unit(0), LAVA, map(World.NETHER)));
        assertFalse(state.canEnter(state.unit(1), LAVA, map(World.NETHER)));
    }

    @Test
    void everyKindOfLandAppears() {
        Map<Terrain, Integer> seen = new EnumMap<>(Terrain.class);
        Map<Feature, Integer> features = new EnumMap<>(Feature.class);
        for (MapShape shape : MapShape.values()) {
            for (long seed = 0; seed < 4; seed++) {
                BoardMap map = MapGenerator.generate(World.NETHER, MapSize.SMALL, shape, seed);
                assertEquals(World.NETHER, map.world());
                for (int tile = 0; tile < map.grid().tileCount(); tile++) {
                    seen.merge(map.tile(tile).terrain(), 1, Integer::sum);
                    features.merge(map.tile(tile).feature(), 1, Integer::sum);
                }
            }
        }
        int land = seen.entrySet().stream().filter(entry -> !entry.getKey().water && entry.getKey() != Terrain.POLAR_ICE)
                .mapToInt(Map.Entry::getValue).sum();
        for (Terrain terrain : List.of(Terrain.GRASSLAND, Terrain.PLAINS, Terrain.DESERT, Terrain.TUNDRA, Terrain.SNOW)) {
            assertTrue(seen.getOrDefault(terrain, 0) > land / 25, terrain + ": " + seen);
        }
        assertTrue(features.get(Feature.JUNGLE) > 0 && features.get(Feature.FOREST) > 0, features.toString());
    }

    @Test
    void theOverworldIsStillTheSame() {
        BoardMap plain = MapGenerator.generate(MapSize.TINY, MapShape.PANGAEA, 7);
        BoardMap nether = MapGenerator.generate(World.NETHER, MapSize.TINY, MapShape.PANGAEA, 7);
        assertEquals(World.OVERWORLD, plain.world());
        assertNotEquals(MapColors.of(World.OVERWORLD, plain.tile(40)), MapColors.of(World.NETHER, nether.tile(40)));
        for (int tile = 0; tile < plain.grid().tileCount(); tile++) {
            assertEquals(plain.tile(tile).terrain().water, nether.tile(tile).terrain().water, "la forma no depende del mundo");
        }
    }

    // --- Piglins ---

    @Test
    void citiesAndWorkingMinesGiveGold() {
        Improvement mine = new Improvement(SHORE, Improvement.Kind.MINE, false);
        Improvement ruin = new Improvement(INLAND + 1, Improvement.Kind.MINE, true);
        City home = city(0, INLAND, List.of(INLAND, SHORE, INLAND + 1), Industry.EMPTY, mine, ruin);
        GameState state = new GameState(1, List.of(), List.of(home));
        assertEquals(2, state.income(0, Faction.PIGLINS));
        assertEquals(0, state.income(0, Faction.SIROCCO));
        GameState later = state.endTurn(SETUP, map(World.NETHER)).endTurn(SETUP, map(World.NETHER));
        assertEquals(4, later.goldOf(0));
        assertEquals(0, later.goldOf(1));
    }

    private static GameState rich(int gold, City... cities) {
        return new GameState(1, List.of(), List.of(cities), 0, List.of(), List.of(gold, 0), List.of(), Fog.CLEAR);
    }

    @Test
    void goldFinishesTheTroopBeingTrained() {
        City home = city(0, INLAND, List.of(INLAND), training(Project.VANGUARD, 5));
        int price = Project.VANGUARD.cost - 5;
        GameState poor = rich(price - 1, home);
        assertEquals(price, poor.price(home, Faction.PIGLINS));
        assertSame(poor, poor.buy(INLAND, 0, SETUP));
        GameState bought = rich(price + 3, home).buy(INLAND, 0, SETUP);
        assertEquals(3, bought.goldOf(0));
        assertEquals(0, bought.cityAt(INLAND).industry().queue().getFirst().remaining());
        assertSame(bought, bought.buy(INLAND, 0, SETUP));
        assertTrue(bought.endTurn(SETUP, map(World.NETHER)).units().stream().anyMatch(unit -> unit.type() == UnitType.HOGLIN));
    }

    @Test
    void goldOnlyBuysOwnTroops() {
        City library = city(0, INLAND, List.of(INLAND), training(Project.LIBRARY, 0));
        assertEquals(-1, rich(500, library).price(library, Faction.PIGLINS));
        City troops = city(0, INLAND, List.of(INLAND), training(Project.VANGUARD, 0));
        assertEquals(-1, rich(500, troops).price(troops, Faction.BLIZZARD));
        GameState state = rich(500, troops);
        assertSame(state, state.buy(INLAND, 1, SETUP));
    }

    @Test
    void rivalsCannotSeeTheHoard() {
        GameState state = new GameState(1, List.of(), List.of(), 0, List.of(), List.of(7, 9), List.of(), Fog.CLEAR);
        GameState view = Knowledge.NONE.observing(1, state, new java.util.BitSet()).view(1, state, GRID);
        assertEquals(9, view.goldOf(1));
        assertEquals(0, view.goldOf(0));
    }

    @Test
    void hoglinKeepsRampagingAfterAKill() {
        int next = SHORE - 1;
        Unit weak = unit(1, UnitType.MILITIA, 1, INLAND).hurt(90);
        GameState state = new GameState(1, List.of(unit(0, UnitType.HOGLIN, 0, next), weak), List.of());
        GameState after = state.apply(state.strike(state.unit(0), INLAND, SETUP, map(World.NETHER)));
        assertEquals(INLAND, after.unit(0).tile());
        assertEquals(1, after.unit(0).movesLeft());
        GameState tough = new GameState(1, List.of(unit(0, UnitType.HOGLIN, 0, next), unit(1, UnitType.MILITIA, 1, INLAND)), List.of());
        assertEquals(0, tough.apply(tough.strike(tough.unit(0), INLAND, SETUP, map(World.NETHER))).unit(0).movesLeft());
    }

    @Test
    void woundsDoNotWeakenABrute() {
        assertEquals(UnitType.PIGLIN_BRUTE.strength, Strike.strength(unit(0, UnitType.PIGLIN_BRUTE, 0, INLAND).hurt(80)));
        assertEquals(UnitType.VINDICATOR.strength - 8, Strike.strength(unit(0, UnitType.VINDICATOR, 0, INLAND).hurt(80)));
    }

    @Test
    void theNetherHasItsOwnMonsters() {
        Camp camp = new Camp(INLAND, 0);
        for (int turn = 0; turn < 200; turn++) {
            UnitType monster = Barbarians.monster(turn, camp, map(World.NETHER));
            assertTrue(List.of(UnitType.ZOMBIE, UnitType.SKELETON, UnitType.DROWNED, UnitType.WITHER_SKELETON).contains(monster), monster.id());
        }
    }
}
