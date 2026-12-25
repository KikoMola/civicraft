package io.github.kikomola.civicraft.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class BotTest {
    private static final HexGrid GRID = new HexGrid(24, 11);
    private static final GameSetup DUEL =
            new GameSetup(MapSize.TINY, MapShape.PANGAEA, 0, List.of(Faction.SIROCCO, Faction.BLIZZARD));
    private static final Tile MEADOW = new Tile(Terrain.GRASSLAND, Relief.FLAT, Feature.NONE);
    private static final Tile SEA = new Tile(Terrain.COAST, Relief.FLAT, Feature.NONE);

    private static int at(int col, int row) {
        return GRID.index(col, row);
    }

    /** Pradera con columnas enteras de otro terreno. */
    private static BoardMap map(Map<Integer, Tile> columns) {
        Tile[] tiles = new Tile[GRID.tileCount()];
        for (int tile = 0; tile < tiles.length; tile++) {
            tiles[tile] = columns.getOrDefault(GRID.col(tile), MEADOW);
        }
        return new BoardMap(GRID, tiles, 0);
    }

    private static Unit unit(int id, UnitType type, int owner, int tile) {
        return new Unit(id, type, owner, tile, type.movement);
    }

    private static City city(int owner, int tile, int population) {
        List<Integer> territory = new ArrayList<>(GRID.within(tile, 1));
        return new City(owner, 0, tile, population, 0, territory);
    }

    private static Match match(BoardMap map, List<City> cities, List<Research> research, Unit... units) {
        return Match.resume(new Board(DUEL, map, new TerrainShape(map)),
                new GameState(1, List.of(units), cities, 100, research), List.of(), null);
    }

    private static Match match(BoardMap map, List<City> cities, Unit... units) {
        return match(map, cities, List.of(), units);
    }

    private static Match after(Match match, List<Deed> deeds) {
        return deeds.isEmpty() ? match : deeds.getLast().after();
    }

    /** Un turno entero en el que no juega nadie mas que la maquina. */
    private static Match turn(Match match) {
        for (int player = 0; player < match.knowledge().size(); player++) {
            for (Deed deed : match.state().isAlive(player) ? Bot.play(match, player) : List.<Deed>of()) {
                assertSame(match, deed.before(), "cada cosa parte de como quedo la anterior");
                match = deed.after();
            }
        }
        return match.endTurn().match();
    }

    private static Match game(MapSize size, MapShape shape, long seed, int players, int turns) {
        Match match = Match.start(Board.of(new GameSetup(size, shape, seed,
                IntStream.range(0, players).mapToObj(i -> Faction.PLAYABLE.get(i % 2)).toList())));
        for (int i = 0; i < turns; i++) {
            match = turn(match);
        }
        return match;
    }

    private static long cities(Match match, int player) {
        return match.state().cities().stream().filter(city -> city.owner() == player).count();
    }

    private static long units(Match match, int player, UnitType type) {
        return match.state().units().stream().filter(unit -> unit.owner() == player && unit.type() == type).count();
    }

    // --- Partidas enteras ---

    @ParameterizedTest
    @EnumSource(MapShape.class)
    void everyPeopleGrowsOnItsOwn(MapShape shape) {
        for (long seed = 0; seed < 3; seed++) {
            Match match = game(MapSize.SMALL, shape, seed, 3, 40);
            GameState state = match.state();
            assertTrue(state.cities().size() >= 6, () -> shape + ": " + state.cities().size() + " ciudades");
            for (int player = 0; player < 3; player++) {
                int owner = player;
                if (!state.isAlive(player)) {
                    continue;
                }
                assertTrue(cities(match, player) > 0, "todos fundan");
                assertTrue(state.research(player).known().size() >= 5, "todos investigan");
                assertTrue(match.knowledge().get(player).explored().cardinality() > 100,
                        () -> "todos exploran: " + match.knowledge().get(owner).explored().cardinality());
                assertTrue(state.cities().stream().filter(city -> city.owner() == owner)
                        .anyMatch(city -> !city.industry().built().isEmpty() || !city.improvements().isEmpty()), "todos construyen");
            }
        }
    }

    @Test
    void theSameGameIsAlwaysPlayedTheSameWay() {
        assertEquals(game(MapSize.TINY, MapShape.CONTINENTS, 7, 2, 30).state(), game(MapSize.TINY, MapShape.CONTINENTS, 7, 2, 30).state());
    }

    /** Lo que se ve se calcula solo cuando cambia algo: que no se quede atrasado. */
    @Test
    void whatIsSeenIsAlwaysUpToDate() {
        Match match = game(MapSize.TINY, MapShape.PANGAEA, 3, 2, 10);
        for (int i = 0; i < 20; i++) {
            for (int player = 0; player < 2; player++) {
                for (Deed deed : Bot.play(match, player)) {
                    match = deed.after();
                    for (int viewer = 0; viewer < 2; viewer++) {
                        assertEquals(Sight.of(viewer, match.state(), match.board().map()), match.knowledge().get(viewer).visible());
                    }
                }
            }
            match = match.endTurn().match();
        }
    }

    // --- Juego limpio ---

    @Test
    void itDoesNotKnowWhatIsHiddenInTheFog() {
        BoardMap map = map(Map.of());
        List<City> cities = List.of(city(0, at(5, 5), 3));
        Unit settler = unit(1, UnitType.SETTLER, 0, at(5, 6));
        Unit golem = unit(2, UnitType.IRON_GOLEM, 0, at(5, 4));
        Match alone = match(map, cities, settler, golem);
        Match watched = match(map, cities, settler, golem, unit(3, UnitType.WARDEN, 1, at(16, 5)), unit(4, UnitType.SETTLER, 1, at(17, 5)));
        assertEquals(after(alone, Bot.play(alone, 0)).view(0), after(watched, Bot.play(watched, 0)).view(0));
    }

    @Test
    void whoeverHasNothingDoesNothing() {
        Match match = match(map(Map.of()), List.of(city(0, at(5, 5), 1)));
        assertTrue(Bot.play(match, 1).isEmpty());
    }

    // --- Civiles ---

    @Test
    void theFirstSettlerDoesNotWanderAbout() {
        Match match = match(map(Map.of()), List.of(), unit(1, UnitType.SETTLER, 0, at(5, 5)));
        for (int i = 0; i < 3 && cities(match, 0) == 0; i++) {
            match = after(match, Bot.play(match, 0)).endTurn().match();
        }
        assertEquals(1, cities(match, 0));
    }

    @Test
    void twoSettlersDoNotFightForTheSamePlace() {
        Match match = match(map(Map.of()), List.of(city(0, at(3, 5), 1)),
                unit(1, UnitType.SETTLER, 0, at(5, 5)), unit(2, UnitType.SETTLER, 0, at(5, 6)));
        for (int i = 0; i < 12; i++) {
            match = after(match, Bot.play(match, 0)).endTurn().match();
        }
        assertTrue(cities(match, 0) >= 3, "han fundado los dos");
    }

    @Test
    void settlersTakeTheBoatWhenTheyHaveNoRoomLeft() {
        // Una isla de cuatro columnas, ya ocupada, y otra grande al otro lado de un brazo de mar.
        Map<Integer, Tile> columns = new HashMap<>();
        for (int col : List.of(0, 1, 2, 7, 8, 9, 20, 21, 22, 23)) {
            columns.put(col, SEA);
        }
        BoardMap map = map(columns);
        List<City> cities = List.of(city(0, at(5, 2), 1), city(0, at(5, 5), 1), city(0, at(5, 8), 1));
        Match match = match(map, cities, List.of(Research.knowing(List.of(Technology.FISHING))),
                unit(1, UnitType.SETTLER, 0, at(5, 5)), unit(2, UnitType.BOAT, 0, at(7, 5)));
        boolean sailed = false;
        for (int i = 0; i < 25 && cities(match, 0) == 3; i++) {
            match = after(match, Bot.play(match, 0)).endTurn().match();
            sailed |= match.state().carrier(1) != null;
        }
        assertTrue(sailed);
        assertTrue(match.state().cities().stream().anyMatch(city -> GRID.col(city.tile()) >= 10 && GRID.col(city.tile()) < 20),
                "ha fundado en la otra isla");
    }

    @Test
    void buildersImproveTheLand() {
        Match match = match(map(Map.of()), List.of(city(0, at(5, 5), 2)), List.of(Research.knowing(List.of(Technology.values()))),
                unit(1, UnitType.BUILDER, 0, at(5, 5)));
        for (int i = 0; i < 5; i++) {
            match = after(match, Bot.play(match, 0)).endTurn().match();
        }
        assertTrue(match.state().cities().getFirst().improvements().size() >= 2);
    }

    @Test
    void civiliansRunFromSoldiers() {
        Unit settler = unit(1, UnitType.SETTLER, 0, at(8, 5));
        Match match = match(map(Map.of()), List.of(city(0, at(5, 5), 2)), settler, unit(2, UnitType.MILITIA, 1, at(10, 5)));
        Unit after = after(match, Bot.play(match, 0)).state().unit(1);
        assertTrue(GRID.distance(after.tile(), at(10, 5)) > 2);
    }

    // --- Tropas ---

    @Test
    void theyExpelIntrudersOnlyWhenItPays() {
        List<City> cities = List.of(city(0, at(5, 5), 2));
        Unit golem = unit(1, UnitType.IRON_GOLEM, 0, at(5, 5));
        Match easy = match(map(Map.of()), cities, golem, unit(2, UnitType.MILITIA, 1, at(6, 5)));
        assertTrue(Bot.play(easy, 0).stream().anyMatch(deed -> deed.strike() != null));
        Match hopeless = match(map(Map.of()), cities, unit(1, UnitType.MILITIA, 0, at(5, 5)).hurt(70), unit(2, UnitType.IRON_GOLEM, 1, at(6, 5)));
        assertFalse(Bot.play(hopeless, 0).stream().anyMatch(deed -> deed.strike() != null));
    }

    @Test
    void soldiersReturnToAnEmptyCity() {
        Match match = match(map(Map.of()), List.of(city(0, at(5, 5), 2)), unit(1, UnitType.MILITIA, 0, at(9, 5)));
        for (int i = 0; i < 3; i++) {
            match = after(match, Bot.play(match, 0)).endTurn().match();
        }
        assertEquals(at(5, 5), match.state().unit(1).tile());
    }

    // --- Ciudades ---

    @Test
    void aThreatenedCityArmsItself() {
        List<Research> research = List.of(Research.knowing(List.of(Technology.DRILL)));
        City home = city(0, at(5, 5), 4).with(Industry.EMPTY.build(Project.CAMP, at(4, 5)));
        Match quiet = match(map(Map.of()), List.of(home), research);
        Match alarmed = match(map(Map.of()), List.of(home), research, unit(1, UnitType.WARDEN, 1, at(7, 5)));
        assertFalse(arms(after(quiet, Bot.play(quiet, 0))));
        assertTrue(arms(after(alarmed, Bot.play(alarmed, 0))));
    }

    private static boolean arms(Match match) {
        Industry industry = match.state().cities().getFirst().industry();
        return industry.isQueued(Project.MILITIA) || industry.isQueued(Project.VANGUARD);
    }

    @Test
    void theyKeepResearching() {
        Match match = match(map(Map.of()), List.of(city(0, at(5, 5), 4)));
        match = after(match, Bot.play(match, 0));
        assertNotNull(match.state().research(0).study().current());
        assertFalse(match.state().needsResearch(0));
    }

    // --- Lo que se cuenta ---

    @Test
    void everyAttackIsToldApartAndTheRestTogether() {
        BoardMap map = map(Map.of());
        Match start = match(map, List.of(city(1, at(9, 5), 3)), unit(1, UnitType.MILITIA, 0, at(5, 5)), unit(2, UnitType.MILITIA, 0, at(5, 4)),
                unit(3, UnitType.IRON_GOLEM, 0, at(7, 5)), unit(4, UnitType.CAMEL_SCOUT, 1, at(8, 5)));
        List<Deed> deeds = new ArrayList<>();
        Match match = start;
        for (int[] order : new int[][] {{1, at(6, 5)}, {2, at(6, 4)}}) {
            Deed deed = new Deed(match, match.march(order[0], order[1], 0), Table.OBSERVER);
            deeds.add(deed);
            match = deed.after();
        }
        Strike strike = match.strike(3, at(8, 5), 0);
        deeds.add(new Deed(match, match.attack(3, at(8, 5), 0), strike, List.of(), Table.OBSERVER));
        match = deeds.getLast().after();
        deeds.add(new Deed(match, match.endTurn(), Table.OBSERVER));

        List<Deed.Telling> victim = Deed.told(deeds, 1);
        assertEquals(3, victim.size());
        assertNotNull(victim.get(1).assault());
        assertEquals(strike, victim.get(1).assault().strike());
        assertSame(deeds.getLast().after(), victim.getLast().after());

        List<Deed.Telling> own = Deed.told(deeds, 0);
        assertEquals(Set.of(1, 2), new HashSet<>(own.getFirst().trails().stream().map(Trail::unit).toList()));
    }

    @Test
    void attacksNobodySeesAreNotTold() {
        Match start = match(map(Map.of()), List.of(city(1, at(18, 5), 1)), unit(1, UnitType.IRON_GOLEM, 0, at(5, 5)),
                unit(2, UnitType.MILITIA, 1, at(6, 5)));
        Strike strike = start.strike(1, at(6, 5), 0);
        Deed deed = new Deed(start, start.attack(1, at(6, 5), 0), strike, List.of(), Table.OBSERVER);
        assertNotNull(Deed.told(List.of(deed), 1).getFirst().assault(), "a quien lo sufre se le cuenta siempre");
        GameSetup three = new GameSetup(MapSize.TINY, MapShape.PANGAEA, 0, List.of(Faction.SIROCCO, Faction.BLIZZARD, Faction.SIROCCO));
        BoardMap map = map(Map.of());
        Match crowd = Match.resume(new Board(three, map, new TerrainShape(map)), start.state(), List.of(), null);
        Deed far = new Deed(crowd, crowd.attack(1, at(6, 5), 0), strike, List.of(), Table.OBSERVER);
        assertEquals(1, Deed.told(Arrays.asList(far, new Deed(far.after(), far.after().endTurn(), Table.OBSERVER)), 2).size());
    }

    @Test
    void aWalkInTwoStagesIsToldAsOne() {
        Match start = match(map(Map.of()), List.of(), unit(1, UnitType.CAMEL_SCOUT, 0, at(5, 5)));
        Deed first = new Deed(start, start.march(1, at(6, 5), 0), Table.OBSERVER);
        Deed second = new Deed(first.after(), first.after().march(1, at(8, 5), 0), Table.OBSERVER);
        List<Trail> trails = Deed.told(List.of(first, second), 0).getFirst().trails();
        assertEquals(1, trails.size());
        assertEquals(List.of(at(5, 5), at(6, 5), at(7, 5), at(8, 5)), trails.getFirst().path());
    }
}
