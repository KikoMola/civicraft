package io.github.kikomola.civicraft.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class BoardTest {
    private static List<Faction> players(int n) {
        return IntStream.range(0, n).mapToObj(i -> Faction.PLAYABLE.get(i % Faction.PLAYABLE.size())).toList();
    }

    @Test
    void neighborsAreMutualAndWrapEastWestButNotOverThePoles() {
        HexGrid grid = MapSize.TINY.grid();
        for (int i = 0; i < grid.tileCount(); i++) {
            int row = grid.row(i);
            int found = 0;
            for (int d = 0; d < HexGrid.DIRECTIONS; d++) {
                int nb = grid.neighbor(i, d);
                if (nb >= 0) {
                    found++;
                    assertEquals(1, grid.distance(i, nb));
                    int self = i;
                    assertTrue(IntStream.range(0, 6).anyMatch(back -> grid.neighbor(nb, back) == self));
                }
            }
            assertEquals(row == 0 || row == grid.rows() - 1 ? 4 : 6, found);
        }
        assertEquals(grid.index(0, 5), grid.neighbor(grid.index(grid.cols() - 1, 5), 0));
        assertEquals(1, grid.distance(grid.index(0, 4), grid.index(grid.cols() - 1, 4)));
    }

    @Test
    void everyTileCenterMapsBackToItsTile() {
        for (int row = -2; row < 6; row++) {
            for (int col = -3; col < 6; col++) {
                assertEquals(new HexGrid.Cell(col, row),
                        HexGrid.cellAt(HexGrid.centerX(col, row), HexGrid.centerZ(row)));
            }
        }
    }

    @ParameterizedTest
    @EnumSource(MapShape.class)
    void mapsAreDeterministicAndHavePolesAndTheExpectedLand(MapShape shape) {
        for (MapSize size : MapSize.values()) {
            for (long seed = 0; seed < 8; seed++) {
                BoardMap map = MapGenerator.generate(size, shape, seed);
                BoardMap again = MapGenerator.generate(size, shape, seed);
                HexGrid grid = map.grid();
                int land = 0;
                for (int i = 0; i < grid.tileCount(); i++) {
                    assertEquals(map.tile(i), again.tile(i));
                    boolean pole = grid.row(i) == 0 || grid.row(i) == grid.rows() - 1;
                    assertEquals(pole, map.tile(i).terrain() == Terrain.POLAR_ICE);
                    land += map.tile(i).isLand() ? 1 : 0;
                }
                double fraction = (double) land / (grid.tileCount() - 2 * grid.cols());
                assertEquals(shape.landFraction, fraction, 0.02);
            }
        }
    }

    /** Si hubiera costura, la columna 0 y la ultima coincidirian menos que dos columnas interiores. */
    @Test
    void thereIsNoSeamWhereEastMeetsWest() {
        int seam = 0;
        int inside = 0;
        for (long seed = 0; seed < 60; seed++) {
            BoardMap map = MapGenerator.generate(MapSize.SMALL, MapShape.CONTINENTS, seed);
            int cols = map.grid().cols();
            for (int row = 1; row < map.grid().rows() - 1; row++) {
                seam += map.tile(cols - 1, row).isLand() != map.tile(0, row).isLand() ? 1 : 0;
                int c = (int) (seed * 7 % (cols - 1));
                inside += map.tile(c, row).isLand() != map.tile(c + 1, row).isLand() ? 1 : 0;
            }
        }
        assertTrue(seam < inside * 1.5, "costura visible: " + seam + " cambios frente a " + inside);
    }

    @Test
    void blockTerrainRepeatsExactlyEveryLap() {
        BoardMap map = MapGenerator.generate(MapSize.TINY, MapShape.PANGAEA, 5);
        TerrainShape shape = new TerrainShape(map);
        int lap = map.grid().widthInBlocks();
        for (int z = -20; z < map.grid().depthInBlocks() + 20; z += 3) {
            for (int x = 0; x < lap; x += 3) {
                TerrainShape.Column a = shape.column(x, z);
                for (int copy : new int[] {-lap, lap, 5 * lap}) {
                    TerrainShape.Column b = shape.column(x + copy, z);
                    assertEquals(a.topY(), b.topY());
                    assertEquals(a.tile(), b.tile());
                }
            }
        }
    }

    @ParameterizedTest
    @EnumSource(MapShape.class)
    void everyPlayerStartsWithRoomApartFromOthers(MapShape shape) {
        for (MapSize size : MapSize.values()) {
            for (long seed = 0; seed < 12; seed++) {
                BoardMap map = MapGenerator.generate(size, shape, seed);
                GameSetup setup = new GameSetup(size, shape, seed, players(size.maxPlayers));
                GameState state = GameState.start(setup, map);
                assertEquals(2 * size.maxPlayers, state.units().size(), size + " " + seed);
                assertEquals(state.units().size(), new HashSet<>(state.units().stream().map(Unit::tile).toList()).size());
                List<Integer> homes = new ArrayList<>();
                for (Unit unit : state.units()) {
                    assertTrue(map.tile(unit.tile()).isPassable());
                    if (unit.type() == UnitType.SETTLER) {
                        homes.add(unit.tile());
                    }
                }
                for (int a = 0; a < homes.size(); a++) {
                    for (int b = 0; b < a; b++) {
                        int gap = map.grid().distance(homes.get(a), homes.get(b));
                        assertTrue(gap >= 4, "salidas a " + gap + " casillas en " + size + " semilla " + seed);
                    }
                }
            }
        }
    }

    @Test
    void factionsUsuallyStartOnTheirHomeland() {
        int home = 0;
        int total = 0;
        for (long seed = 0; seed < 40; seed++) {
            BoardMap map = MapGenerator.generate(MapSize.STANDARD, MapShape.CONTINENTS, seed);
            List<Faction> players = players(4);
            List<Integer> starts = StartPositions.choose(map, players);
            for (int i = 0; i < 4; i++) {
                total++;
                home += players.get(i).isHomeland(map.tile(starts.get(i))) ? 1 : 0;
            }
        }
        assertTrue(home > total * 0.9, home + " de " + total);
    }

    @Test
    void choosingFirstIsNoAdvantage() {
        double[] room = new double[3];
        for (long seed = 0; seed < 60; seed++) {
            BoardMap map = MapGenerator.generate(MapSize.SMALL, MapShape.PANGAEA, seed);
            // Todas las facciones pasan por todos los puestos: a unas les gusta mas la orilla que a otras.
            List<Faction> players = new ArrayList<>(Faction.PLAYABLE);
            Collections.rotate(players, (int) seed);
            List<Integer> starts = StartPositions.choose(map, players.subList(0, 3));
            for (int i = 0; i < 3; i++) {
                room[i] += StartPositions.room(map, starts, starts.get(i)) / 60.0;
            }
        }
        double most = Arrays.stream(room).max().orElseThrow();
        assertTrue(Arrays.stream(room).min().orElseThrow() > 0.85 * most, Arrays.toString(room));
    }

    /** Mapa de una sola fila util con el terreno indicado en las columnas 0, 1, 2...; el resto es agua. */
    private static BoardMap strip(HexGrid grid, Tile... line) {
        Tile[] tiles = new Tile[grid.tileCount()];
        java.util.Arrays.fill(tiles, new Tile(Terrain.OCEAN, Relief.FLAT, Feature.NONE));
        for (int i = 0; i < line.length; i++) {
            tiles[grid.index(i - 1, 2)] = line[i];
        }
        return new BoardMap(grid, tiles, 0);
    }

    @Test
    void movementRulesAndHomelandAbility() {
        HexGrid grid = new HexGrid(8, 5);
        Tile flat = new Tile(Terrain.PLAINS, Relief.FLAT, Feature.NONE);
        Tile dune = new Tile(Terrain.DESERT, Relief.HILLS, Feature.NONE);
        Tile peak = new Tile(Terrain.PLAINS, Relief.MOUNTAIN, Feature.NONE);
        // Columnas -1 (=7), 0, 1, 2, 3
        BoardMap map = strip(grid, flat, flat, dune, dune, peak);
        GameSetup setup = new GameSetup(MapSize.TINY, MapShape.PANGAEA, 0, List.of(Faction.SIROCCO, Faction.BLIZZARD));
        Unit unit = new Unit(0, UnitType.SETTLER, 0, grid.index(0, 2), 2);
        GameState state = new GameState(1, List.of(unit), List.of());

        var sirocco = state.reachable(unit, map, Faction.SIROCCO);
        assertEquals(java.util.Set.of(grid.index(7, 2), grid.index(1, 2), grid.index(2, 2)), sirocco.keySet());
        assertEquals(1, sirocco.get(grid.index(1, 2)).movesLeft());
        assertEquals(List.of(grid.index(0, 2), grid.index(1, 2), grid.index(2, 2)),
                GameState.path(sirocco, grid.index(2, 2)));
        var blizzard = state.reachable(unit, map, Faction.BLIZZARD);
        assertEquals(java.util.Set.of(grid.index(7, 2), grid.index(1, 2)), blizzard.keySet());
        assertEquals(0, blizzard.get(grid.index(1, 2)).movesLeft());

        // Cruzar el borde del mapa, no poder mover unidades ajenas y recuperar puntos al pasar turno.
        GameState moved = state.move(0, grid.index(7, 2), 0, setup, map);
        assertEquals(grid.index(7, 2), moved.unit(0).tile());
        assertEquals(1, moved.unit(0).movesLeft());
        assertSame(state, state.move(0, grid.index(7, 2), 1, setup, map));
        assertSame(state, state.move(0, grid.index(3, 2), 0, setup, map));
        GameState next = moved.endTurn(setup, map);
        assertEquals(2, next.turn());
        assertEquals(2, next.unit(0).movesLeft());
        assertNotNull(next.unitAt(grid.index(7, 2)));
        assertFalse(map.tile(3, 2).isPassable());
    }

    @Test
    void onlyUnitsWaitingForOrdersArePending() {
        HexGrid grid = new HexGrid(8, 5);
        Tile flat = new Tile(Terrain.PLAINS, Relief.FLAT, Feature.NONE);
        BoardMap map = strip(grid, flat, flat, flat, flat);
        GameSetup setup = new GameSetup(MapSize.TINY, MapShape.PANGAEA, 0, List.of(Faction.SIROCCO, Faction.BLIZZARD));
        GameState state = new GameState(1, List.of(new Unit(0, UnitType.SETTLER, 0, grid.index(0, 2), 2),
                new Unit(1, UnitType.SETTLER, 1, grid.index(2, 2), 2)), List.of());
        assertEquals(List.of(state.unit(0)), state.idleUnits(0));
        assertSame(state, state.order(0, Order.SLEEP, 1), "no se dan ordenes a unidades ajenas");

        GameState skipped = state.order(0, Order.SKIP, 0);
        assertTrue(skipped.idleUnits(0).isEmpty());
        assertEquals(1, skipped.endTurn(setup, map).idleUnits(0).size(), "esperar dura un turno");
        GameState asleep = state.order(0, Order.SLEEP, 0).endTurn(setup, map);
        assertTrue(asleep.idleUnits(0).isEmpty(), "dormir dura hasta despertar");
        assertEquals(1, asleep.move(0, grid.index(7, 2), 0, setup, map).idleUnits(0).size(), "moverla la despierta");
        assertEquals(1, asleep.order(0, Order.NONE, 0).idleUnits(0).size());
    }
}
