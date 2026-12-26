package io.github.kikomola.civicraft.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

/** Los consejos salen cuando vienen a cuento, y solo entonces. */
class TipTest {
    private static final HexGrid GRID = new HexGrid(24, 16);
    private static final GameSetup SETUP = new GameSetup(MapSize.TINY, MapShape.PANGAEA, 0, List.of(Faction.PIGLINS, Faction.BLIZZARD));
    private static final int HOME = GRID.index(4, 8);
    private static final int NEXT = GRID.index(5, 8);
    private static final int FAR = GRID.index(14, 8);
    private static final int GATEWAY = GRID.index(14, 3);
    private static final BoardMap MAP = map(World.OVERWORLD);
    private static final Industry BUSY = new Industry(List.of(new Industry.Job(Project.LIBRARY, -1, 0)), Map.of(), Map.of());

    /** Pradera, con lava en la columna 20 si es el Nether y un portal si es el End. */
    private static BoardMap map(World world) {
        Tile[] tiles = new Tile[GRID.tileCount()];
        Arrays.fill(tiles, new Tile(Terrain.GRASSLAND, Relief.FLAT, Feature.NONE));
        for (int row = 0; row < GRID.rows(); row++) {
            tiles[GRID.index(20, row)] = new Tile(Terrain.COAST, Relief.FLAT, Feature.NONE);
        }
        if (world.hasGateways()) {
            tiles[GATEWAY] = new Tile(Terrain.GRASSLAND, Relief.FLAT, Feature.GATEWAY);
        }
        return new BoardMap(GRID, tiles, 0, world);
    }

    private static Unit unit(int id, UnitType type, int owner, int tile) {
        return new Unit(id, type, owner, tile, 0);
    }

    private static City city(int owner, int tile, int population, Industry industry) {
        return new City(owner, 0, tile, population, 0, GRID.within(tile, 1), industry, owner, City.MAX_HEALTH, 0, List.of(), 0, Faith.NONE);
    }

    /** Un primer turno sin nada que comentar, salvo lo que se anada. */
    private static GameState quiet(City home, Unit... units) {
        Research busy = Research.NONE.planning(Technology.MINING, false);
        return new GameState(1, List.of(units), List.of(home), 0, List.of(busy, busy));
    }

    private static GameState quiet(Unit... units) {
        return quiet(city(0, HOME, 1, BUSY), units);
    }

    private static Tip next(GameState state) {
        return next(state, MAP);
    }

    private static Tip next(GameState state, BoardMap map) {
        return Tip.next(state, 0, Set.of(), SETUP, map);
    }

    @Test
    void nothingToSayWhenAllIsWell() {
        assertNull(next(quiet()));
        assertNull(next(quiet(unit(0, UnitType.MILITIA, 0, NEXT))));
    }

    @Test
    void beginnersAreTakenThroughTheFirstTurns() {
        GameState start = new GameState(1, List.of(unit(0, UnitType.SETTLER, 0, HOME)), List.of());
        assertEquals(Tip.FOUND, next(start));
        assertEquals(Tip.PRODUCE, next(quiet(city(0, HOME, 1, Industry.EMPTY))));
        assertEquals(Tip.RESEARCH, next(new GameState(1, List.of(), List.of(city(0, HOME, 1, BUSY)))));
        Unit scout = new Unit(0, UnitType.STRIDER, 0, NEXT, UnitType.STRIDER.movement);
        assertEquals(Tip.EXPLORE, next(quiet(scout)));
        assertNull(next(quiet(scout.with(Order.EXPLORE))));
        assertEquals(Tip.IMPROVE, next(quiet(unit(0, UnitType.BUILDER, 0, NEXT))));
        assertEquals(Tip.EXPAND, next(quiet(city(0, HOME, 3, BUSY))));
        assertNull(next(quiet(city(0, HOME, 3, BUSY), unit(0, UnitType.SETTLER, 0, NEXT))), "ya va uno de camino");
    }

    @Test
    void dangersComeFirst() {
        Unit builder = unit(0, UnitType.BUILDER, 0, NEXT);
        Unit militia = unit(1, UnitType.MILITIA, 0, HOME);
        assertEquals(Tip.FIGHT, next(quiet(builder, militia, unit(2, UnitType.MILITIA, 1, GRID.index(6, 8)))));
        assertEquals(Tip.IMPROVE, next(quiet(builder, militia, unit(2, UnitType.MILITIA, 1, FAR))), "ese esta muy lejos");
        assertEquals(Tip.IMPROVE, next(quiet(builder, militia, unit(2, UnitType.SETTLER, 1, GRID.index(6, 8)))), "un colono no es un peligro");
        assertEquals(Tip.MONSTERS, next(quiet(builder, unit(2, UnitType.ZOMBIE, Barbarians.OWNER, FAR))));
        assertEquals(Tip.HURT, next(quiet(builder, new Unit(3, UnitType.MILITIA, 0, FAR, 0, Order.NONE, 40))));
        GameState met = quiet(builder, militia, unit(2, UnitType.MILITIA, 1, GRID.index(6, 8))).with(Diplomacy.PEACE.meeting(0, 1, 1));
        assertEquals(Tip.MEET, next(met), "en paz no es un peligro");
        GameState camp = quiet(builder);
        assertEquals(Tip.MONSTERS, next(camp.with(List.of(new Camp(FAR, 0)), camp.units(), 0)));
    }

    @Test
    void everyWorldHasItsOwn() {
        GameState shore = quiet(unit(0, UnitType.MILITIA, 0, GRID.index(19, 8)));
        assertEquals(Tip.LAVA, next(shore, map(World.NETHER)));
        assertNull(next(shore));
        assertEquals(Tip.GATEWAY, next(quiet(unit(0, UnitType.MILITIA, 0, GRID.index(13, 3))), map(World.END)));
        assertFalse(Topic.BOATS.fits(World.END));
        for (Tip tip : Tip.values()) {
            assertTrue(tip.topic.fits(World.OVERWORLD));
        }
    }

    @Test
    void theRestWaitsForItsMoment() {
        assertEquals(Tip.PREACH, next(quiet(unit(0, UnitType.CLERIC, 0, NEXT))));
        assertEquals(Tip.HERESY, next(quiet(city(0, HOME, 1, BUSY).with(Faith.united(1, 1)))));
        assertNull(next(quiet(city(0, HOME, 1, BUSY).with(Faith.united(0, 1)))));
        assertEquals(Tip.SAIL, next(quiet(unit(0, UnitType.BOAT, 0, GRID.index(20, 8)))));
        Industry troops = new Industry(List.of(new Industry.Job(Project.VANGUARD, -1, 5)), Map.of(), Map.of());
        GameState poor = quiet(city(0, HOME, 1, troops));
        assertNull(next(poor));
        assertEquals(Tip.BUY, next(new GameState(1, poor.units(), poor.cities(), 0, poor.research(), List.of(), List.of(50), List.of(), List.of(), Fog.CLEAR)));
        GameState war = new GameState(1, List.of(unit(0, UnitType.MILITIA, 0, FAR)), List.of(city(0, HOME, 1, BUSY), city(1, FAR + 2, 1, BUSY)), 0,
                poor.research());
        assertEquals(Tip.SIEGE, next(war));
        Research tamer = Research.knowing(List.of(Technology.values()));
        GameState pair = quiet(new Unit(0, UnitType.MILITIA, 0, FAR, 2), unit(1, UnitType.MILITIA, 0, FAR + 1));
        assertNull(next(pair));
        assertEquals(Tip.UNITE, next(new GameState(1, pair.units(), pair.cities(), 0, List.of(tamer))));
    }

    @Test
    void whatIsReadDoesNotComeBack() {
        GameState late = new GameState(30, List.of(), quiet().cities(), 0, quiet().research());
        Set<Tip> seen = EnumSet.noneOf(Tip.class);
        for (Tip expected : List.of(Tip.TURNS, Tip.ARM, Tip.WIN)) {
            assertEquals(expected, Tip.next(late, 0, seen, SETUP, MAP));
            seen.add(expected);
        }
        assertNull(Tip.next(late, 0, seen, SETUP, MAP));
    }

    @Test
    void theEncyclopediaKnowsEveryMonster() {
        for (World world : World.values()) {
            BoardMap map = map(world);
            Set<UnitType> known = EnumSet.copyOf(Barbarians.monsters(world));
            Set<UnitType> met = EnumSet.noneOf(UnitType.class);
            for (int turn = 1; turn < 200; turn++) {
                for (int col : new int[] {4, 19}) {
                    met.add(Barbarians.monster(turn, new Camp(GRID.index(col, turn % GRID.rows()), 0), map));
                }
            }
            assertEquals(met, known);
        }
    }

    @Test
    void cityStatesAreIntroducedWhenAGiftIsPossible() {
        int tintal = CityState.TINTAL.owner();
        GameState calm = quiet();
        GameState rich = new GameState(12, List.of(), List.of(calm.cities().getFirst(), city(tintal, FAR, 3, BUSY)), 0, calm.research(), List.of(), List.of(30), List.of(), List.of(), Fog.CLEAR);
        GameState met = rich.with(Diplomacy.PEACE.meeting(0, tintal, 12));
        assertEquals(Tip.COURT, next(met));
        assertNotEquals(Tip.COURT, next(met.withEmeralds(0, 0)), "aun no puede regalarle nada");
        assertNotEquals(Tip.COURT, next(rich.with(Diplomacy.PEACE)), "aun no se conocen");
    }
}
