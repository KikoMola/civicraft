package io.github.kikomola.civicraft.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

/** Lo que distingue a unas facciones de otras: habilidades y tropas propias. */
class FactionTest {
    private static final HexGrid GRID = new HexGrid(16, 11);
    private static final GameSetup SETUP =
            new GameSetup(MapSize.TINY, MapShape.PANGAEA, 0, List.of(Faction.SIROCCO, Faction.BLIZZARD));
    private static final Tile FLAT = new Tile(Terrain.GRASSLAND, Relief.FLAT, Feature.NONE);
    private static final int HOME = at(4, 5);
    private static final int NEXT = at(5, 5);
    private static final int BEYOND = at(6, 5);

    private static int at(int col, int row) {
        return GRID.index(col, row);
    }

    private static BoardMap map(Map<Integer, Tile> special) {
        Tile[] tiles = new Tile[GRID.tileCount()];
        Arrays.fill(tiles, FLAT);
        special.forEach((tile, value) -> tiles[tile] = value);
        return new BoardMap(GRID, tiles, 0);
    }

    private static final BoardMap MAP = map(Map.of());

    private static Unit unit(int id, UnitType type, int owner, int tile) {
        return new Unit(id, type, owner, tile, type.movement);
    }

    private static City city(int owner, int tile, List<Integer> territory, Improvement... improvements) {
        return new City(owner, 0, tile, 1, 0, territory, Industry.EMPTY, owner, City.MAX_HEALTH, 0, List.of(improvements), 0, Faith.NONE);
    }

    private static Strike strike(GameState state, int target, BoardMap map) {
        return state.strike(state.unit(0), target, SETUP, map);
    }

    @Test
    void goatPushesTheSurvivorOneTileBack() {
        GameState state = new GameState(1, List.of(unit(0, UnitType.GOAT, 0, HOME), unit(1, UnitType.MILITIA, 1, NEXT)), List.of());
        Strike ram = strike(state, NEXT, MAP);
        assertEquals(BEYOND, ram.pushedTo());
        GameState after = state.apply(ram);
        assertEquals(BEYOND, after.unit(1).tile());
        assertEquals(HOME, after.unit(0).tile());
        assertEquals(100 - ram.dealt(), after.unit(1).health());

        GameState militia = new GameState(1, List.of(unit(0, UnitType.MILITIA, 0, HOME), unit(1, UnitType.MILITIA, 1, NEXT)), List.of());
        assertEquals(-1, strike(militia, NEXT, MAP).pushedTo());
    }

    @Test
    void goatCannotPushAgainstAnObstacle() {
        Unit goat = unit(0, UnitType.GOAT, 0, HOME);
        Unit victim = unit(1, UnitType.MILITIA, 1, NEXT);
        GameState open = new GameState(1, List.of(goat, victim), List.of());
        assertEquals(-1, strike(open, NEXT, map(Map.of(BEYOND, new Tile(Terrain.GRASSLAND, Relief.MOUNTAIN, Feature.NONE)))).pushedTo());
        GameState crowded = new GameState(1, List.of(goat, victim, unit(2, UnitType.MILITIA, 1, BEYOND)), List.of());
        assertEquals(-1, strike(crowded, NEXT, MAP).pushedTo());
        // Hay alguien detras, pero quien ataca no lo sabia: la tropa se queda donde estaba.
        GameState after = crowded.apply(strike(open, NEXT, MAP));
        assertEquals(NEXT, after.unit(1).tile());
        GameState behind = new GameState(1, List.of(goat, victim), List.of(city(0, BEYOND, List.of(BEYOND))));
        assertEquals(-1, strike(behind, NEXT, MAP).pushedTo(), "no se empuja dentro de una ciudad");
        Strike lethal = strike(new GameState(1, List.of(goat, victim.hurt(95)), List.of()), NEXT, MAP);
        assertEquals(-1, lethal.pushedTo());
    }

    @Test
    void polarBearIsStrongerAtHome() {
        Unit bear = unit(0, UnitType.POLAR_BEAR, 1, HOME);
        GameState wild = new GameState(1, List.of(bear), List.of());
        GameState home = new GameState(1, List.of(bear), List.of(city(1, at(4, 7), List.of(at(4, 7), HOME))));
        GameState abroad = new GameState(1, List.of(bear), List.of(city(0, at(4, 7), List.of(at(4, 7), HOME))));
        assertEquals(32, wild.strength(bear, HOME));
        assertEquals(40, home.strength(bear, HOME));
        assertEquals(32, home.strength(bear, NEXT));
        assertEquals(32, abroad.strength(bear, HOME));
        assertEquals(36, home.strength(bear.hurt(40), HOME), "herido pierde lo mismo que cualquiera");
    }

    @Test
    void snifferFeedsTheCityWhoseLandItWalks() {
        City town = city(0, HOME, List.of(HOME, NEXT));
        GameState alone = new GameState(1, List.of(), List.of(town));
        int food = alone.surplus(town, MAP, Faction.SIROCCO);
        assertEquals(food + 3, new GameState(1, List.of(unit(0, UnitType.SNIFFER, 0, NEXT)), List.of(town)).surplus(town, MAP, Faction.SIROCCO));
        assertEquals(food + 3, new GameState(1, List.of(unit(0, UnitType.SNIFFER, 0, NEXT), unit(1, UnitType.SNIFFER, 0, HOME)),
                List.of(town)).surplus(town, MAP, Faction.SIROCCO), "dos no encuentran mas que uno");
        assertEquals(food, new GameState(1, List.of(unit(0, UnitType.SNIFFER, 0, BEYOND)), List.of(town)).surplus(town, MAP, Faction.SIROCCO));
        assertEquals(food, new GameState(1, List.of(unit(0, UnitType.SNIFFER, 1, NEXT)), List.of(town)).surplus(town, MAP, Faction.SIROCCO));
    }

    @Test
    void catsAreOnlySeenFromNextToThem() {
        Unit guard = unit(0, UnitType.MILITIA, 0, HOME);
        for (int distance = 1; distance <= 2; distance++) {
            int tile = at(4 + distance, 5);
            Match cats = Match.resume(new Board(SETUP, MAP, new TerrainShape(MAP)), new GameState(1, List.of(guard, unit(1, UnitType.CAT, 1, tile)), List.of()), List.of(), null);
            assertNotNull(cats.view(1).unitAt(tile), "su jugador siempre los ve");
            if (distance == 1) {
                assertNotNull(cats.view(0).unitAt(tile));
            } else {
                assertNull(cats.view(0).unitAt(tile));
            }
            Match goats = Match.resume(new Board(SETUP, MAP, new TerrainShape(MAP)), new GameState(1, List.of(guard, unit(1, UnitType.GOAT, 1, tile)), List.of()), List.of(), null);
            assertNotNull(goats.view(0).unitAt(tile));
        }
    }

    @Test
    void siroccoTradesWithWhatItExploits() {
        Tile wheat = new Tile(Terrain.GRASSLAND, Relief.FLAT, Feature.NONE, Resource.WHEAT);
        BoardMap fields = map(Map.of(NEXT, wheat, BEYOND, wheat));
        City town = city(0, HOME, List.of(HOME, NEXT, BEYOND));
        City farmed = city(0, HOME, List.of(HOME, NEXT, BEYOND), new Improvement(NEXT, Improvement.Kind.FARM, false), new Improvement(BEYOND, Improvement.Kind.FARM, false));
        Research known = Research.NONE;
        assertEquals(0, town.goods(fields));
        assertEquals(1, farmed.goods(fields), "dos campos de lo mismo cuentan una vez");
        assertEquals(farmed.production(fields, Faction.BLIZZARD, known) + 1, farmed.production(fields, Faction.SIROCCO, known));
        assertEquals(town.production(fields, Faction.BLIZZARD, known), town.production(fields, Faction.SIROCCO, known));
    }

    @Test
    void blizzardCitiesHoldAndRepairBetter() {
        City town = city(1, HOME, List.of(HOME));
        assertEquals(town.strength(null, Faction.SIROCCO) + 5, town.strength(null, Faction.BLIZZARD));
        City damaged = new City(1, 0, HOME, 1, 0, List.of(HOME), Industry.EMPTY, 1, 100, 0, List.of(), 0, Faith.NONE);
        assertEquals(2 * (damaged.repaired(Faction.SIROCCO).health() - 100), damaged.repaired(Faction.BLIZZARD).health() - 100);
    }

    @Test
    void everyFactionHasItsOwnTroops() {
        List<UnitType> all = Arrays.stream(Faction.values()).flatMap(f -> List.of(f.scout, f.vanguard, f.heavy).stream()).toList();
        assertEquals(all.size(), all.stream().distinct().count());
        for (Faction faction : Faction.values()) {
            assertEquals(true, faction.scout.isScout());
            assertEquals(true, faction.vanguard.isTroop() && faction.heavy.isTroop());
            assertEquals(faction.heavy, Project.HEAVY.unit(faction));
        }
    }
}
