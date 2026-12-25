package io.github.kikomola.civicraft.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
        assertEquals(32, wild.strength(bear, HOME, SETUP, MAP));
        assertEquals(40, home.strength(bear, HOME, SETUP, MAP));
        assertEquals(32, home.strength(bear, NEXT, SETUP, MAP));
        assertEquals(32, abroad.strength(bear, HOME, SETUP, MAP));
        assertEquals(36, home.strength(bear.hurt(40), HOME, SETUP, MAP), "herido pierde lo mismo que cualquiera");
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
        assertEquals(farmed.production(fields, Nation.of(Faction.BLIZZARD, known)) + 1, farmed.production(fields, Nation.of(Faction.SIROCCO, known)));
        assertEquals(town.production(fields, Nation.of(Faction.BLIZZARD, known)), town.production(fields, Nation.of(Faction.SIROCCO, known)));
    }

    @Test
    void blizzardCitiesHoldAndRepairBetter() {
        City town = city(1, HOME, List.of(HOME));
        assertEquals(town.strength(null, Nation.of(Faction.SIROCCO, Research.NONE)) + 5, town.strength(null, Nation.of(Faction.BLIZZARD, Research.NONE)));
        City damaged = new City(1, 0, HOME, 1, 0, List.of(HOME), Industry.EMPTY, 1, 100, 0, List.of(), 0, Faith.NONE);
        assertEquals(2 * (damaged.repaired(Nation.of(Faction.SIROCCO, Research.NONE)).health() - 100), damaged.repaired(Nation.of(Faction.BLIZZARD, Research.NONE)).health() - 100);
    }

    private static final BoardMap WOODS = map(Map.of(HOME, new Tile(Terrain.GRASSLAND, Relief.FLAT, Feature.FOREST)));

    private static GameSetup setup(Faction faction) {
        return new GameSetup(MapSize.TINY, MapShape.PANGAEA, 0, List.of(faction, Faction.BLIZZARD));
    }

    private static City training(Faction faction, Project project, int population) {
        Industry industry = new Industry(List.of(new Industry.Job(project, -1, project.cost - 1)), Map.of(), Map.of());
        return new City(0, 0, HOME, population, 0, List.of(HOME, NEXT), industry, 0, City.MAX_HEALTH, 0, List.of(), 0, Faith.NONE);
    }

    @Test
    void meadowCitiesGrowOnLess() {
        City town = city(0, HOME, List.of(HOME));
        assertEquals((int) Math.ceil(town.foodToGrow(Faction.TAIGA) * 0.75), town.foodToGrow(Faction.MEADOW));
    }

    @Test
    void savannaSettlersTakeNobodyWithThem() {
        for (Faction faction : List.of(Faction.SAVANNA, Faction.SIROCCO)) {
            GameState after = new GameState(1, List.of(), List.of(training(faction, Project.SETTLER, 3))).endTurn(setup(faction), MAP);
            assertEquals(UnitType.SETTLER, after.units().getFirst().type());
            assertEquals(faction == Faction.SAVANNA ? 3 : 2, after.cities().getFirst().population());
        }
    }

    @Test
    void taigaFightsBetterAmongTrees() {
        Unit militia = unit(0, UnitType.MILITIA, 0, HOME);
        GameState state = new GameState(1, List.of(militia), List.of());
        assertEquals(20, state.strength(militia, HOME, setup(Faction.TAIGA), MAP));
        assertEquals(25, state.strength(militia, HOME, setup(Faction.TAIGA), WOODS));
        assertEquals(20, state.strength(militia, HOME, setup(Faction.SAVANNA), WOODS));
    }

    @Test
    void beesPoisonAndPoisonNeverKills() {
        GameState state = new GameState(1, List.of(unit(0, UnitType.BEES, 0, HOME), unit(1, UnitType.MILITIA, 1, NEXT)), List.of());
        GameState stung = state.apply(strike(state, NEXT, MAP));
        int health = stung.unit(1).health();
        assertEquals(2, stung.unit(1).poison());
        GameState later = stung.endTurn(SETUP, MAP);
        assertEquals(health - 10, later.unit(1).health());
        assertEquals(health - 20, later.endTurn(SETUP, MAP).unit(1).health());
        GameState cured = later.endTurn(SETUP, MAP);
        assertEquals(0, cured.unit(1).poison());
        assertEquals(health - 10, cured.endTurn(SETUP, MAP).unit(1).health(), "pasado el veneno, descansa y se cura");
        Unit dying = unit(1, UnitType.MILITIA, 1, NEXT).hurt(95).poisoned();
        assertEquals(1, new GameState(1, List.of(dying), List.of()).endTurn(SETUP, MAP).unit(1).health());
    }

    @Test
    void beesCannotTakeCities() {
        City fallen = new City(1, 0, NEXT, 1, 0, List.of(NEXT), Industry.EMPTY, 1, 1, 0, List.of(), 0, Faith.NONE);
        GameState state = new GameState(1, List.of(unit(0, UnitType.BEES, 0, HOME)), List.of(fallen));
        Strike strike = strike(state, NEXT, MAP);
        assertEquals(false, strike.captured());
        GameState after = state.apply(strike);
        assertEquals(1, after.cities().getFirst().owner());
        assertNull(strike(after, NEXT, MAP), "ya no hay nada que hacerle");
    }

    @Test
    void cowsHitHarderWithARunUp() {
        GameState close = new GameState(1, List.of(unit(0, UnitType.COWS, 0, HOME), unit(1, UnitType.MILITIA, 1, NEXT)), List.of());
        GameState away = new GameState(1, List.of(unit(0, UnitType.COWS, 0, HOME), unit(1, UnitType.MILITIA, 1, BEYOND)), List.of());
        assertEquals(Strike.damage(30, 20), strike(close, NEXT, MAP).dealt());
        assertEquals(Strike.damage(34, 20), strike(away, BEYOND, MAP).dealt());
    }

    @Test
    void armadilloTakesHalfWhenAttackedButNotWhenAttacking() {
        GameState state = new GameState(1, List.of(unit(0, UnitType.MILITIA, 0, HOME), unit(1, UnitType.ARMADILLO, 1, NEXT)), List.of());
        assertEquals(Strike.damage(20, 28) / 2.0, strike(state, NEXT, MAP).dealt(), 0.5);
        GameState other = new GameState(1, List.of(unit(0, UnitType.ARMADILLO, 0, HOME), unit(1, UnitType.MILITIA, 1, NEXT)), List.of());
        assertEquals(Strike.damage(20, 28), strike(other, NEXT, MAP).taken());
    }

    @Test
    void foxTakesTheLootHome() {
        City victim = city(1, at(8, 5), List.of(at(8, 5), NEXT), new Improvement(NEXT, Improvement.Kind.FARM, false));
        for (UnitType type : List.of(UnitType.FOX, UnitType.MILITIA)) {
            City home = new City(0, 0, at(2, 5), 1, 0, List.of(at(2, 5)),
                    new Industry(List.of(new Industry.Job(Project.WALLS, -1, 0)), Map.of(), Map.of()), 0, City.MAX_HEALTH, 0, List.of(), 0, Faith.NONE);
            GameState state = new GameState(1, List.of(unit(0, type, 0, NEXT)), List.of(home, victim));
            Task task = state.task(state.unit(0), MAP, Faction.TAIGA);
            assertEquals(Task.Action.PILLAGE, task.action());
            GameState after = state.work(0, 0, SETUP, MAP);
            assertEquals(type == UnitType.FOX ? 8 : 0, after.cities().getFirst().industry().queue().getFirst().progress());
        }
    }

    @Test
    void allayNursesItsNeighbours() {
        Unit tired = unit(1, UnitType.MILITIA, 0, NEXT).hurt(50).movedTo(NEXT, 0);
        GameState state = new GameState(1, List.of(unit(0, UnitType.ALLAY, 0, HOME), tired, unit(2, UnitType.MILITIA, 1, at(4, 4)).hurt(50).movedTo(at(4, 4), 0)), List.of());
        GameState after = state.endTurn(SETUP, MAP);
        assertEquals(60, after.unit(1).health());
        assertEquals(50, after.unit(2).health(), "a los ajenos no");
    }

    @Test
    void everyFactionHasItsOwnTroops() {
        List<UnitType> all = Faction.PLAYABLE.stream().flatMap(f -> List.of(f.scout, f.vanguard, f.heavy).stream()).toList();
        assertEquals(all.size(), all.stream().distinct().count());
        for (Faction faction : Faction.PLAYABLE) {
            assertEquals(true, faction.scout.isScout());
            assertEquals(true, faction.vanguard.isTroop() && faction.heavy.isTroop());
            assertEquals(faction.heavy, Project.HEAVY.unit(faction));
        }
    }

    private static City working(int owner, int tile) {
        return new City(owner, 0, tile, 1, 0, List.of(tile), new Industry(List.of(new Industry.Job(Project.WALLS, -1, 0)), Map.of(), Map.of()),
                owner, City.MAX_HEALTH, 0, List.of(), 0, Faith.NONE);
    }

    private static int progress(GameState state) {
        return state.cities().stream().filter(city -> city.tile() == at(2, 5)).findFirst().orElseThrow().industry().queue().getFirst().progress();
    }

    @Test
    void raidersLiveOffTheirNeighbours() {
        GameSetup setup = new GameSetup(MapSize.TINY, MapShape.PANGAEA, 0, List.of(Faction.RAIDERS, Faction.BLIZZARD));
        City victim = city(1, at(8, 5), List.of(at(8, 5), NEXT), new Improvement(NEXT, Improvement.Kind.FARM, false));
        GameState state = new GameState(1, List.of(unit(0, UnitType.MILITIA, 0, NEXT)), List.of(working(0, at(2, 5)), victim));
        assertEquals(6, progress(state.work(0, 0, setup, MAP)), "saquee quien saquee");
        assertEquals(0, progress(state.work(0, 0, SETUP, MAP)), "los demas, nada");
        assertTrue(Faction.RAIDERS.isHomeland(new Tile(Terrain.DESERT, Relief.HILLS, Feature.NONE)));
        assertFalse(Faction.RAIDERS.isHomeland(FLAT));
    }

    @Test
    void takingACityPaysTheRaiders() {
        for (Faction faction : List.of(Faction.RAIDERS, Faction.SIROCCO)) {
            GameSetup setup = new GameSetup(MapSize.TINY, MapShape.PANGAEA, 0, List.of(faction, Faction.BLIZZARD));
            City fallen = new City(1, 0, NEXT, 3, 0, List.of(NEXT), Industry.EMPTY, 1, 1, 0, List.of(), 0, Faith.NONE);
            GameState state = new GameState(1, List.of(unit(0, UnitType.MILITIA, 0, HOME)), List.of(working(0, at(2, 5)), fallen));
            Match after = Match.resume(new Board(setup, MAP, new TerrainShape(MAP)), state, List.of(), null).attack(0, NEXT, 0);
            assertEquals(0, after.state().cityAt(NEXT).owner());
            assertEquals(faction == Faction.RAIDERS ? 20 : 0, progress(after.state()));
        }
    }

    @Test
    void vindicatorHitsHarderThanItHolds() {
        GameState attacking = new GameState(1, List.of(unit(0, UnitType.VINDICATOR, 0, HOME), unit(1, UnitType.MILITIA, 1, NEXT)), List.of());
        assertEquals(Strike.damage(22, 20), strike(attacking, NEXT, MAP).dealt());
        GameState holding = new GameState(1, List.of(unit(0, UnitType.MILITIA, 0, HOME), unit(1, UnitType.VINDICATOR, 1, NEXT)), List.of());
        assertEquals(Strike.damage(20, 18), strike(holding, NEXT, MAP).dealt());
    }

    @Test
    void ravagerRamsWallsWithAllItsWeight() {
        City walled = new City(1, 0, NEXT, 3, 0, List.of(NEXT), Industry.EMPTY, 1, City.MAX_HEALTH, 100, List.of(), 0, Faith.NONE);
        int[] dealt = new int[2];
        for (int i = 0; i < 2; i++) {
            GameState state = new GameState(1, List.of(unit(0, i == 0 ? UnitType.RAVAGER : UnitType.POLAR_BEAR, 0, HOME)), List.of(walled));
            dealt[i] = strike(state, NEXT, MAP).dealt();
        }
        assertTrue(dealt[0] > 2 * dealt[1], dealt[0] + " y " + dealt[1]);
    }
}
