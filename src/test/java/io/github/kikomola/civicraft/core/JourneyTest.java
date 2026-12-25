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
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** El camino que se ensena y el que siguen solas las unidades que van lejos. */
class JourneyTest {
    private static final HexGrid GRID = new HexGrid(24, 11);
    private static final GameSetup SETUP = new GameSetup(MapSize.TINY, MapShape.PANGAEA, 0, List.of(Faction.SIROCCO, Faction.BLIZZARD));
    private static final Tile MEADOW = new Tile(Terrain.GRASSLAND, Relief.FLAT, Feature.NONE);
    private static final Tile PEAK = new Tile(Terrain.GRASSLAND, Relief.MOUNTAIN, Feature.NONE);
    private static final Tile HILL = new Tile(Terrain.GRASSLAND, Relief.HILLS, Feature.NONE);
    private static final int ROW = 5;

    private static int at(int col) {
        return GRID.index(col, ROW);
    }

    /** Un pasillo de una casilla de ancho entre montanas, con colinas en algunas columnas. */
    private static Board corridor(int... hills) {
        Tile[] tiles = new Tile[GRID.tileCount()];
        Arrays.setAll(tiles, tile -> GRID.row(tile) == ROW ? MEADOW : PEAK);
        Arrays.stream(hills).forEach(col -> tiles[at(col)] = HILL);
        BoardMap map = new BoardMap(GRID, tiles, 0);
        return new Board(SETUP, map, new TerrainShape(map));
    }

    private static Unit unit(int id, UnitType type, int owner, int col) {
        return new Unit(id, type, owner, at(col), type.movement);
    }

    /** Todo explorado, pero sin ver mas alla de lo normal. */
    private static Match match(Board board, Unit... units) {
        java.util.BitSet all = new java.util.BitSet();
        all.set(0, GRID.tileCount());
        Knowledge wise = new Knowledge(all, new java.util.BitSet(), List.of(), List.of(), List.of());
        return Match.resume(board, new GameState(1, List.of(units), List.of()), List.of(wise, wise), null);
    }

    private static Journey journey(Match match, int col) {
        return Journey.of(match.view(0), match.state().unit(0), at(col), match.board().map(), Faction.SIROCCO);
    }

    private static Match pass(Match match) {
        return match.endTurn().match();
    }

    @Test
    void itTellsWhatEachStepCostsAndWhenItArrives() {
        List<Journey.Leg> legs = journey(match(corridor(3), unit(0, UnitType.MILITIA, 0, 1)), 5).legs();
        assertEquals(List.of(at(2), at(3), at(4), at(5)), legs.stream().map(Journey.Leg::tile).toList());
        assertEquals(List.of(1, 2, 1, 1), legs.stream().map(Journey.Leg::cost).toList());
        // Con 2 de movimiento: uno al llano, otro turno entero para la colina y un tercero para lo que queda.
        assertEquals(List.of(0, 1, 2, 2), legs.stream().map(Journey.Leg::turn).toList());
    }

    @Test
    void thereIsNoWayToWhereItCannotStay() {
        Match match = match(corridor(), unit(0, UnitType.MILITIA, 0, 1), unit(1, UnitType.MILITIA, 0, 3), unit(2, UnitType.MILITIA, 1, 7));
        assertNull(journey(match, 1), "ya esta ahi");
        assertNull(journey(match, 3), "hay otra suya");
        assertNotNull(journey(match, 5), "entre las suyas se pasa");
        assertNull(Journey.of(match.view(0), match.state().unit(0), GRID.index(4, 2), match.board().map(), Faction.SIROCCO), "es una montana");
        assertSame(match, match.travel(0, at(3), 0).match());
        assertSame(match, match.travel(0, at(9), 1).match(), "no es suya");
    }

    @Test
    void itStopsBeforeAFriendWhenItWouldEndTheTurnOnTop() {
        Match match = match(corridor(), unit(0, UnitType.MILITIA, 0, 1), unit(1, UnitType.MILITIA, 0, 3));
        List<Journey.Leg> legs = journey(match, 4).legs();
        assertEquals(List.of(0, 1, 1), legs.stream().map(Journey.Leg::turn).toList());
        assertFalse(legs.get(1).stop());
    }

    @Test
    void itGoesOnEveryTurnUntilItArrives() {
        Match match = match(corridor(), unit(0, UnitType.MILITIA, 0, 1));
        Match.Roaming first = match.travel(0, at(6), 0);
        assertEquals(List.of(at(1), at(2), at(3)), first.trails().getFirst().path());
        match = first.match();
        assertEquals(Order.TRAVEL, match.state().unit(0).order());
        assertTrue(match.state().idleUnits(0).isEmpty());
        match = pass(match);
        assertEquals(at(5), match.state().unit(0).tile());
        match = pass(match);
        assertEquals(at(6), match.state().unit(0).tile());
        assertEquals(Order.NONE, match.state().unit(0).order());
        assertEquals(1, match.state().unit(0).movesLeft(), "lo que sobra es suyo");
    }

    @Test
    void itStopsWhenSomeoneShowsUp() {
        Match match = match(corridor(), unit(0, UnitType.MILITIA, 0, 1), unit(1, UnitType.MILITIA, 1, 7)).travel(0, at(5), 0).match();
        match = pass(match);
        Unit stopped = match.state().unit(0);
        assertEquals(at(5), stopped.tile());
        match = match(corridor(), unit(0, UnitType.CAMEL_SCOUT, 0, 1), unit(1, UnitType.MILITIA, 1, 6)).travel(0, at(7), 0).match();
        assertEquals(at(3), match.state().unit(0).tile(), "no da la vuelta al mundo por quien se ha encontrado");
        assertEquals(Order.NONE, match.state().unit(0).order());
        // Al empezar el turno con alguien al lado, se lo piensa.
        Match near = match(corridor(), unit(0, UnitType.MILITIA, 0, 1).heading(at(9)), unit(1, UnitType.SETTLER, 1, 12));
        assertEquals(Order.TRAVEL, pass(near).state().unit(0).order());
        near = match(corridor(), unit(0, UnitType.MILITIA, 0, 3).heading(at(1)), unit(1, UnitType.MILITIA, 1, 5));
        assertEquals(at(3), pass(near).state().unit(0).tile());
        assertEquals(Order.NONE, pass(near).state().unit(0).order());
    }

    @Test
    void aBlowOrAnotherOrderTakesItOffTheRoad() {
        Unit traveler = unit(0, UnitType.MILITIA, 0, 1).heading(at(9));
        assertEquals(Order.NONE, traveler.hurt(10).order());
        assertEquals(-1, traveler.hurt(10).goal());
        assertEquals(-1, traveler.with(Order.SLEEP).goal());
        assertEquals(at(9), traveler.refreshed(0, traveler.type().movement).goal());
        assertEquals(Order.NONE, unit(0, UnitType.MILITIA, 0, 1).with(Order.TRAVEL).order(), "sin destino no hay camino");
    }

    /** Lo que se dibuja para este turno es justo lo que el juego deja hacer. */
    @ParameterizedTest
    @EnumSource(MapShape.class)
    void itAgreesWithWhatCanBeReachedThisTurn(MapShape shape) {
        for (Faction faction : Faction.PLAYABLE) {
            GameSetup setup = new GameSetup(MapSize.TINY, shape, 7, List.of(faction, Faction.BLIZZARD));
            Match match = Match.start(Board.of(setup));
            for (int turn = 0; turn < 12; turn++) {
                List<Deed> deeds = Bot.play(match, 0);
                match = (deeds.isEmpty() ? match : deeds.getLast().after()).endTurn().match();
            }
            GameState view = match.view(0);
            BoardMap map = match.board().map();
            for (Unit unit : view.units().stream().filter(u -> u.owner() == 0).toList()) {
                Map<Integer, GameState.Step> reachable = view.reachable(unit, map, faction);
                List<Integer> today = new ArrayList<>();
                for (int tile = 0; tile < map.grid().tileCount(); tile++) {
                    Journey journey = map.grid().distance(unit.tile(), tile) > 6 ? null : Journey.of(view, unit, tile, map, faction);
                    if (journey != null && journey.turns() == 0) {
                        today.add(tile);
                    }
                }
                List<Integer> expected = reachable.keySet().stream().filter(tile -> map.grid().distance(unit.tile(), tile) <= 6).sorted().toList();
                assertEquals(expected, today, () -> faction + " " + unit);
            }
        }
    }
}
