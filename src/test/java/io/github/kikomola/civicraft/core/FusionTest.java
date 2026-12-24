package io.github.kikomola.civicraft.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

/** Tropas que se ayudan: cercos, manadas y monturas. */
class FusionTest {
    private static final HexGrid GRID = new HexGrid(16, 11);
    private static final GameSetup SETUP = new GameSetup(MapSize.TINY, MapShape.PANGAEA, 0, List.of(Faction.SIROCCO, Faction.TAIGA));
    private static final int HOME = GRID.index(4, 5);
    private static final int NEXT = GRID.index(5, 5);
    private static final int BEYOND = GRID.index(6, 5);
    private static final int FAR = GRID.index(12, 5);
    private static final BoardMap MAP = map();

    private static BoardMap map() {
        Tile[] tiles = new Tile[GRID.tileCount()];
        Arrays.fill(tiles, new Tile(Terrain.GRASSLAND, Relief.FLAT, Feature.NONE));
        return new BoardMap(GRID, tiles, 0);
    }

    private static Unit unit(int id, UnitType type, int owner, int tile) {
        return new Unit(id, type, owner, tile, type.movement);
    }

    private static Unit hurt(int id, UnitType type, int owner, int tile, int health) {
        return new Unit(id, type, owner, tile, type.movement, Order.NONE, health);
    }

    /** Un estado en el que el primer jugador lo sabe todo. */
    private static GameState learned(Unit... units) {
        return new GameState(1, List.of(units), List.of(), 0, List.of(Research.knowing(Set.of(Technology.values()))));
    }

    private static Strike strike(GameState state, int target) {
        return state.strike(state.unit(0), target, SETUP, MAP);
    }

    /** Casillas que rodean a la victima, sin la del atacante. */
    private static int around(int i) {
        return GRID.within(NEXT, 1).stream().filter(tile -> tile != NEXT && tile != HOME).toList().get(i);
    }

    private static GameState besieging(UnitType attacker, UnitType... helpers) {
        List<Unit> units = new ArrayList<>(List.of(unit(0, attacker, 0, HOME), unit(1, UnitType.IRON_GOLEM, 1, NEXT)));
        for (UnitType helper : helpers) {
            units.add(unit(units.size(), helper, 0, around(units.size() - 2)));
        }
        return new GameState(1, units, List.of());
    }

    @Test
    void companionsAroundTheTargetHelp() {
        UnitType militia = UnitType.MILITIA;
        for (int helpers = 0; helpers < 5; helpers++) {
            UnitType[] all = new UnitType[helpers];
            Arrays.fill(all, militia);
            int help = Math.min(6, 3 * helpers);
            GameState state = besieging(militia, all);
            assertEquals(help, state.siege(state.unit(0), NEXT, MAP));
            assertEquals(Strike.damage(20 + help, 42), strike(state, NEXT).dealt());
            assertEquals(Strike.damage(42, 20 + help), strike(state, NEXT).taken());
        }
        assertEquals(Strike.damage(20, 42), strike(besieging(militia, UnitType.SETTLER), NEXT).dealt(), "los civiles no cercan");
        GameState foreign = new GameState(1, List.of(unit(0, militia, 0, HOME), unit(1, militia, 1, NEXT), unit(2, militia, 1, around(0))), List.of());
        assertEquals(0, foreign.siege(foreign.unit(0), NEXT, MAP), "las del rival, menos");
    }

    @Test
    void wolvesCountTwice() {
        assertEquals(6, siege(UnitType.WOLVES, UnitType.MILITIA));
        assertEquals(6, siege(UnitType.MILITIA, UnitType.WOLVES));
        assertEquals(6, siege(UnitType.WOLVES, UnitType.WOLVES, UnitType.WOLVES));
        assertEquals(0, siege(UnitType.WOLVES));
    }

    private static int siege(UnitType attacker, UnitType... helpers) {
        GameState state = besieging(attacker, helpers);
        return state.siege(state.unit(0), NEXT, MAP);
    }

    @Test
    void citiesCanBeSurroundedToo() {
        City city = new City(1, 0, NEXT, 3, 0, List.of(NEXT));
        Unit alone = unit(0, UnitType.MILITIA, 0, HOME);
        int lone = strike(new GameState(1, List.of(alone), List.of(city)), NEXT).dealt();
        int helped = strike(new GameState(1, List.of(alone, unit(1, UnitType.MILITIA, 0, BEYOND)), List.of(city)), NEXT).dealt();
        assertTrue(helped > lone);
    }

    @Test
    void equalTroopsFormAHerd() {
        GameState state = learned(hurt(0, UnitType.CAT, 0, HOME, 41), unit(1, UnitType.CAT, 0, NEXT), unit(2, UnitType.MILITIA, 0, around(0)));
        List<Fusion> options = state.fusions(state.unit(0), MAP);
        assertEquals(List.of(1), options.stream().map(option -> option.partner().id()).toList());
        GameState after = state.merge(0, 1, 0, MAP);
        assertEquals(2, after.units().size());
        assertNull(after.unit(1));
        Unit herd = after.unit(0);
        assertTrue(herd.herd());
        assertEquals(NEXT, herd.tile());
        assertEquals(71, herd.health());
        assertEquals(UnitType.CAT.strength + Strike.HERD - 2, Strike.strength(herd));
        assertEquals(0, herd.movesLeft(), "juntarse ocupa el turno");
        GameState rested = after.endTurn(SETUP, MAP);
        assertEquals(UnitType.CAT.movement, rested.unit(0).movesLeft());
        assertFalse(rested.unit(0).struck());
    }

    @Test
    void aHerdDoesNotGrowAnyMore() {
        GameState pair = learned(unit(0, UnitType.CAT, 0, HOME), unit(1, UnitType.CAT, 0, NEXT), unit(2, UnitType.CAT, 0, around(0)))
                .merge(0, 1, 0, MAP);
        assertEquals(List.of(), pair.fusions(pair.unit(2), MAP));
        assertSame(pair, pair.merge(2, 0, 0, MAP));
    }

    @Test
    void everyVillageHasItsMount() {
        assertMount(UnitType.DUNE_LANCER, UnitType.MILITIA, UnitType.CAMEL_SCOUT);
        assertMount(UnitType.BEAR_GUNNER, UnitType.SNOW_GOLEM, UnitType.POLAR_BEAR);
        assertMount(UnitType.CAVALRY, UnitType.MILITIA, UnitType.HORSE_RIDER);
        assertMount(UnitType.FALCONER, UnitType.MILITIA, UnitType.PARROT);
        assertMount(UnitType.TRACKER, UnitType.MILITIA, UnitType.WOLVES);
        assertMount(UnitType.SIEGE_BEAST, UnitType.PATROL, UnitType.RAVAGER);
        assertFalse(UnitType.CAVALRY.isGregarious(), "las monturas no se juntan");
    }

    private static void assertMount(UnitType mount, UnitType one, UnitType other) {
        for (boolean swapped : new boolean[] {false, true}) {
            GameState state = learned(unit(0, swapped ? other : one, 0, HOME), unit(1, swapped ? one : other, 0, NEXT));
            Unit rider = state.merge(0, 1, 0, MAP).unit(0);
            assertEquals(mount, rider.type());
            assertFalse(rider.herd());
        }
        assertEquals(Set.of(one, other), Fusion.partsOf(mount));
    }

    @Test
    void joiningNeedsItsTechnology() {
        Unit militia = unit(0, UnitType.MILITIA, 0, HOME);
        GameState herd = new GameState(1, List.of(militia, unit(1, UnitType.MILITIA, 0, NEXT)), List.of());
        assertEquals(Technology.TAMING, herd.fusions(militia, MAP).getFirst().missing());
        assertSame(herd, herd.merge(0, 1, 0, MAP));
        GameState mount = new GameState(1, List.of(militia, unit(1, UnitType.CAMEL_SCOUT, 0, NEXT)), List.of(), 0,
                List.of(Research.knowing(Set.of(Technology.HUSBANDRY))));
        assertNull(mount.fusions(militia, MAP).getFirst().missing());
        assertEquals(UnitType.DUNE_LANCER, mount.merge(0, 1, 0, MAP).unit(0).type());
    }

    @Test
    void onlyOwnNeighboursWithMovesLeftCanJoin() {
        Unit militia = unit(0, UnitType.MILITIA, 0, HOME);
        GameState apart = learned(militia, unit(1, UnitType.MILITIA, 0, BEYOND));
        assertEquals(List.of(), apart.fusions(militia, MAP));
        GameState foreign = learned(militia, unit(1, UnitType.MILITIA, 1, NEXT));
        assertEquals(List.of(), foreign.fusions(militia, MAP));
        GameState tired = learned(militia.movedTo(HOME, 0), unit(1, UnitType.MILITIA, 0, NEXT));
        assertSame(tired, tired.merge(0, 1, 0, MAP));
        GameState ours = learned(militia, unit(1, UnitType.MILITIA, 0, NEXT));
        assertSame(ours, ours.merge(0, 1, 1, MAP), "nadie junta las tropas de otro");
    }

    @Test
    void cavalryRidesOnAfterStrikingButStrikesOnce() {
        GameState state = learned(unit(0, UnitType.CAVALRY, 0, HOME), unit(1, UnitType.IRON_GOLEM, 1, NEXT));
        GameState after = state.apply(strike(state, NEXT));
        assertEquals(2, after.unit(0).movesLeft());
        assertNull(strike(after, NEXT));
        assertFalse(after.reachable(after.unit(0), MAP, Faction.MEADOW).isEmpty());
        assertNotNull(strike(after.endTurn(SETUP, MAP), NEXT));

        GameState militia = learned(unit(0, UnitType.MILITIA, 0, HOME), unit(1, UnitType.IRON_GOLEM, 1, NEXT));
        assertEquals(0, militia.apply(strike(militia, NEXT)).unit(0).movesLeft());
    }

    @Test
    void trackersFollowTheBlood() {
        int fresh = strike(learned(unit(0, UnitType.TRACKER, 0, HOME), unit(1, UnitType.IRON_GOLEM, 1, NEXT)), NEXT).dealt();
        int bleeding = strike(learned(unit(0, UnitType.TRACKER, 0, HOME), hurt(1, UnitType.IRON_GOLEM, 1, NEXT, 70)), NEXT).dealt();
        assertEquals(Strike.damage(25, 42), fresh);
        assertEquals(Strike.damage(25 + 6, 42 - 3), bleeding);
    }

    @Test
    void falconersSeeFartherThanAnyone() {
        GameState state = learned(unit(0, UnitType.FALCONER, 0, HOME));
        assertTrue(Sight.of(0, state, MAP).get(GRID.index(9, 5)));
        assertFalse(Sight.of(0, state, MAP).get(FAR));
    }

    @Test
    void theMachineMountsItsIdleScouts() {
        GameSetup setup = new GameSetup(MapSize.TINY, MapShape.PANGAEA, 0, List.of(Faction.SIROCCO, Faction.TAIGA));
        City city = new City(0, 0, HOME, 1, 0, List.copyOf(GRID.within(HOME, 1)));
        GameState state = new GameState(5, List.of(unit(0, UnitType.MILITIA, 0, HOME), unit(1, UnitType.CAMEL_SCOUT, 0, GRID.index(7, 5)),
                unit(2, UnitType.MILITIA, 1, GRID.index(14, 9))), List.of(city), 0, List.of(Research.knowing(Set.of(Technology.HUSBANDRY))));
        Match match = Match.resume(new Board(setup, MAP, new TerrainShape(MAP)), state, List.of(), null);
        for (int turn = 0; turn < 12; turn++) {
            List<Deed> deeds = Bot.play(match, 0);
            match = (deeds.isEmpty() ? match : deeds.getLast().after()).endTurn().match();
        }
        assertTrue(match.state().units().stream().anyMatch(unit -> unit.type() == UnitType.DUNE_LANCER));
    }
}
