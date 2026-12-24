package io.github.kikomola.civicraft.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class ExplorerTest {
    private static final HexGrid GRID = new HexGrid(24, 11);
    private static final GameSetup SETUP =
            new GameSetup(MapSize.TINY, MapShape.PANGAEA, 0, List.of(Faction.SIROCCO, Faction.BLIZZARD));
    private static final Tile MEADOW = new Tile(Terrain.GRASSLAND, Relief.FLAT, Feature.NONE);
    private static final Tile PEAK = new Tile(Terrain.GRASSLAND, Relief.MOUNTAIN, Feature.NONE);
    private static final int HOME = GRID.index(5, 5);

    /** Pradera con las casillas indicadas cambiadas por montanas. */
    private static Board board(int... peaks) {
        Tile[] tiles = new Tile[GRID.tileCount()];
        Arrays.fill(tiles, MEADOW);
        Arrays.stream(peaks).forEach(peak -> tiles[peak] = PEAK);
        BoardMap map = new BoardMap(GRID, tiles, 0);
        return new Board(SETUP, map, new TerrainShape(map));
    }

    private static Match match(Board board, Unit... units) {
        return Match.resume(board, new GameState(1, List.of(units), List.of()), List.of(), null);
    }

    private static Unit unit(int id, UnitType type, int owner, int tile) {
        return new Unit(id, type, owner, tile, type.movement);
    }

    @Test
    void itStartsAtOnceAndGoesOnEveryTurnWithoutAskingForOrders() {
        Match start = match(board(), unit(0, UnitType.CAMEL_SCOUT, 0, HOME));
        Match.Roaming first = start.explore(0, 0);
        Unit scout = first.match().state().unit(0);
        assertEquals(Order.EXPLORE, scout.order());
        assertEquals(0, scout.movesLeft());
        assertTrue(first.match().state().idleUnits(0).isEmpty());
        Trail trail = first.trails().getFirst();
        assertEquals(5, trail.path().size());
        assertEquals(HOME, trail.path().getFirst());
        assertEquals(scout.tile(), trail.path().getLast());

        Match.Roaming second = first.match().endTurn();
        assertEquals(scout.tile(), second.trails().getFirst().path().getFirst());
        assertNotEquals(scout.tile(), second.match().state().unit(0).tile());
        assertTrue(second.match().knowledge().getFirst().explored().cardinality()
                > first.match().knowledge().getFirst().explored().cardinality());
    }

    @Test
    void onlyScoutsOfTheirOwnerExplore() {
        Match match = match(board(), unit(0, UnitType.SETTLER, 0, HOME), unit(1, UnitType.CAMEL_SCOUT, 1, GRID.index(9, 5)));
        assertSame(match, match.explore(0, 0).match());
        assertSame(match, match.explore(1, 0).match());
        assertSame(match, match.explore(7, 0).match());
    }

    @Test
    void movingItByHandOrHittingItStopsIt() {
        Match roaming = match(board(), unit(0, UnitType.CAMEL_SCOUT, 0, HOME)).explore(0, 0).match();
        assertEquals(Order.NONE, roaming.state().unit(0).hurt(10).order());
        GameState fresh = roaming.state().endTurn(SETUP, roaming.board().map());
        assertEquals(Order.EXPLORE, fresh.unit(0).order(), "sigue de un turno a otro");
        Match moved = roaming.with(fresh);
        int next = GRID.neighbor(fresh.unit(0).tile(), 3);
        assertEquals(Order.NONE, moved.move(0, next, 0).state().unit(0).order());
        assertEquals(1, roaming.with(fresh.order(0, Order.NONE, 0)).state().idleUnits(0).size());
    }

    /** Dos mapas que solo se diferencian en lo que el jugador no ha visto deben dar la misma ruta. */
    @Test
    void itDoesNotPeekAtTheUnknown() {
        Unit scout = unit(0, UnitType.CAMEL_SCOUT, 0, HOME);
        Match plain = match(board(), scout);
        Set<Integer> hidden = new HashSet<>();
        for (int tile = 0; tile < GRID.tileCount(); tile++) {
            if (!plain.view(0).fog().isExplored(tile)) {
                hidden.add(tile);
            }
        }
        Match walled = match(board(hidden.stream().mapToInt(i -> i).toArray()), scout);
        List<Integer> route = Explorer.route(plain.view(0), scout, plain.board().map(), Faction.SIROCCO);
        assertNotNull(route);
        assertEquals(route, Explorer.route(walled.view(0), scout, walled.board().map(), Faction.SIROCCO));
    }

    @Test
    void whenNothingIsLeftItAsksForOrders() {
        // Un valle cerrado por montanas.
        List<Integer> ring = new ArrayList<>();
        for (int tile = 0; tile < GRID.tileCount(); tile++) {
            if (GRID.distance(HOME, tile) == 2) {
                ring.add(tile);
            }
        }
        Match match = match(board(ring.stream().mapToInt(i -> i).toArray()), unit(0, UnitType.SNOW_GOLEM, 0, HOME));
        for (int turn = 0; turn < 10; turn++) {
            match = turn == 0 ? match.explore(0, 0).match() : match.endTurn().match();
        }
        assertEquals(Order.NONE, match.state().unit(0).order());
        assertEquals(1, match.state().idleUnits(0).size());
        assertNull(Explorer.route(match.view(0), match.state().unit(0), match.board().map(), Faction.SIROCCO));
    }

    /** En mapas de verdad acaba, sin quedarse dando vueltas, y conoce todo lo que puede pisar. */
    @ParameterizedTest
    @EnumSource(MapShape.class)
    void itExploresAllTheLandItCanReach(MapShape shape) {
        for (long seed = 0; seed < 2; seed++) {
            Board board = Board.of(new GameSetup(MapSize.SMALL, shape, seed, SETUP.players()));
            GameState start = GameState.start(board.setup(), board.map());
            for (int player = 0; player < 2; player++) {
                int owner = player;
                Unit scout = start.units().stream().filter(u -> u.owner() == owner && u.type().isScout()).findFirst().orElseThrow();
                Match match = Match.resume(board, new GameState(1, List.of(scout), List.of()), List.of(), null)
                        .explore(scout.id(), player).match();
                int turns = 1;
                while (match.state().unit(scout.id()).order() == Order.EXPLORE) {
                    Match.Roaming next = match.endTurn();
                    for (Trail trail : next.trails()) {
                        for (int i = 1; i < trail.path().size(); i++) {
                            assertEquals(1, board.grid().distance(trail.path().get(i - 1), trail.path().get(i)));
                        }
                    }
                    match = next.match();
                    assertTrue(turns++ < 400, shape + " " + seed + ": no termina");
                }
                Set<Integer> land = new HashSet<>(Set.of(scout.tile()));
                List<Integer> queue = new ArrayList<>(land);
                while (!queue.isEmpty()) {
                    int tile = queue.removeLast();
                    assertTrue(match.view(player).fog().isExplored(tile));
                    for (int d = 0; d < HexGrid.DIRECTIONS; d++) {
                        int nb = board.grid().neighbor(tile, d);
                        if (nb >= 0 && board.map().tile(nb).isPassable() && land.add(nb)) {
                            queue.add(nb);
                        }
                    }
                }
            }
        }
    }
}
