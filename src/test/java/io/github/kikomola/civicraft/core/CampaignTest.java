package io.github.kikomola.civicraft.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/** Como hacen la guerra y buscan la victoria los jugadores que lleva la maquina. */
class CampaignTest {
    private static final HexGrid GRID = new HexGrid(24, 11);
    private static final Tile MEADOW = new Tile(Terrain.GRASSLAND, Relief.FLAT, Feature.NONE);
    private static final Tile SEA = new Tile(Terrain.COAST, Relief.FLAT, Feature.NONE);

    private static int at(int col, int row) {
        return GRID.index(col, row);
    }

    /** Dos jugadores; la maquina, el primero, con la ambicion que se pida. */
    private static GameSetup setup(Ambition ambition) {
        return new GameSetup(MapSize.TINY, MapShape.PANGAEA, ambition.ordinal(), List.of(Faction.SIROCCO, Faction.BLIZZARD));
    }

    private static BoardMap map(int... sea) {
        Set<Integer> columns = new HashSet<>(IntStream.of(sea).boxed().toList());
        Tile[] tiles = IntStream.range(0, GRID.tileCount()).mapToObj(tile -> columns.contains(GRID.col(tile)) ? SEA : MEADOW).toArray(Tile[]::new);
        return new BoardMap(GRID, tiles, 0);
    }

    private static Unit unit(int id, UnitType type, int owner, int tile) {
        return new Unit(id, type, owner, tile, type.movement);
    }

    private static City city(int owner, int tile, int population, int walls, Project... built) {
        Map<Project, Integer> done = new HashMap<>();
        for (Project project : built) {
            done.put(project, tile + 1);
        }
        return new City(owner, 0, tile, population, 0, GRID.within(tile, 1), new Industry(List.of(), done, Map.of()), owner,
                City.MAX_HEALTH, walls);
    }

    private static Match match(Ambition ambition, BoardMap map, List<City> cities, List<Research> research, Unit... units) {
        return Match.resume(new Board(setup(ambition), map, new TerrainShape(map)),
                new GameState(1, List.of(units), cities, 100, research), List.of(), null);
    }

    /** Juega solo la maquina. */
    private static Match play(Match match, int turns) {
        return play(match, turns, Skill.RUTHLESS);
    }

    private static Match play(Match match, int turns, Skill skill) {
        for (int i = 0; i < turns && match.outcome() == null; i++) {
            List<Deed> deeds = Bot.play(match, 0, skill);
            match = (deeds.isEmpty() ? match : deeds.getLast().after()).endTurn().match();
        }
        return match;
    }

    @Test
    void ambitionsAreSharedOut() {
        Set<Ambition> all = new HashSet<>();
        for (int player = 0; player < 3; player++) {
            all.add(Ambition.of(setup(Ambition.CONQUEST), player));
        }
        assertEquals(Set.of(Ambition.values()), all);
        for (Ambition ambition : Ambition.values()) {
            assertEquals(ambition, Ambition.of(setup(ambition), 0));
        }
    }

    @Test
    void anArmyTakesAWeakCity() {
        Match match = match(Ambition.CONQUEST, map(), List.of(city(0, at(5, 5), 3, 0), city(1, at(11, 5), 3, 0)), List.of(),
                unit(1, UnitType.IRON_GOLEM, 0, at(8, 4)), unit(2, UnitType.IRON_GOLEM, 0, at(8, 5)), unit(3, UnitType.IRON_GOLEM, 0, at(8, 6)),
                unit(4, UnitType.IRON_GOLEM, 0, at(7, 5)), unit(5, UnitType.IRON_GOLEM, 0, at(7, 4)));
        assertEquals(Victory.MILITARY, play(match, 12).outcome().victory());
    }

    @Test
    void wardensOpenTheWallsForTheRest() {
        Match match = match(Ambition.CONQUEST, map(), List.of(city(0, at(5, 5), 3, 0), city(1, at(11, 5), 3, City.BASE_WALLS)), List.of(),
                unit(1, UnitType.WARDEN, 0, at(8, 4)), unit(2, UnitType.WARDEN, 0, at(8, 5)), unit(3, UnitType.IRON_GOLEM, 0, at(8, 6)),
                unit(4, UnitType.IRON_GOLEM, 0, at(7, 5)), unit(5, UnitType.IRON_GOLEM, 0, at(7, 4)));
        assertEquals(Victory.MILITARY, play(match, 12).outcome().victory());
    }

    @Test
    void aLoneSoldierDoesNotStartASiege() {
        Match match = match(Ambition.CONQUEST, map(), List.of(city(0, at(5, 5), 1, 0), city(1, at(9, 5), 8, City.BASE_WALLS)), List.of(),
                unit(1, UnitType.MILITIA, 0, at(6, 5)));
        Match after = play(match, 6);
        assertEquals(City.BASE_WALLS, after.state().cityAt(at(9, 5)).walls());
        assertNotNull(after.state().unit(1));
    }

    private static Unit[] army() {
        return new Unit[] {unit(1, UnitType.IRON_GOLEM, 0, at(8, 4)), unit(2, UnitType.IRON_GOLEM, 0, at(8, 5)), unit(3, UnitType.IRON_GOLEM, 0, at(8, 6)),
                unit(4, UnitType.IRON_GOLEM, 0, at(7, 5)), unit(5, UnitType.IRON_GOLEM, 0, at(7, 4))};
    }

    @Test
    void theRelaxedKeepThePeaceUnlessTheyAreAttacked() {
        List<City> cities = List.of(city(0, at(5, 5), 3, 0), city(1, at(11, 5), 3, 0));
        Match quiet = match(Ambition.CONQUEST, map(), cities, List.of(), army());
        assertNull(play(quiet, 12, Skill.RELAXED).outcome());
        assertNull(play(quiet, 12, Skill.NORMAL).outcome());
        Match hurt = match(Ambition.CONQUEST, map(), List.of(cities.getFirst().hurt(60), cities.getLast()), List.of(), army());
        assertTrue(play(hurt, 1, Skill.RELAXED).state().units().stream().anyMatch(unit -> GRID.distance(unit.tile(), at(11, 5)) <= 2));
    }

    @Test
    void theRelaxedForgetTheirCitiesForAWhile() {
        Match match = match(Ambition.SCIENCE, map(), List.of(city(0, at(5, 5), 3, 0)), List.of(), unit(1, UnitType.MILITIA, 0, at(5, 5)));
        int[] idle = new int[Skill.values().length];
        for (Skill skill : Skill.values()) {
            Match now = match;
            while (now.state().cityAt(at(5, 5)).industry().queue().isEmpty()) {
                List<Deed> deeds = Bot.play(now, 0, skill);
                now = deeds.isEmpty() ? now : deeds.getLast().after();
                if (now.state().cityAt(at(5, 5)).industry().queue().isEmpty()) {
                    now = now.endTurn().match();
                    idle[skill.ordinal()]++;
                }
            }
        }
        assertEquals(0, idle[Skill.RUTHLESS.ordinal()]);
        assertTrue(idle[Skill.NORMAL.ordinal()] < Skill.NORMAL.hesitation && idle[Skill.RELAXED.ordinal()] < Skill.RELAXED.hesitation);
    }

    @Test
    void aBigArmyGoesForSeveralCitiesAtOnce() {
        List<Unit> troops = new ArrayList<>();
        for (int i = 0; i < 24; i++) {
            troops.add(unit(i, UnitType.IRON_GOLEM, 0, at(8 + i % 3, 1 + i / 3)));
        }
        Match match = match(Ambition.CONQUEST, map(), List.of(city(0, at(9, 0), 3, 0), city(1, at(12, 2), 3, 0), city(1, at(12, 8), 3, 0)),
                List.of(), troops.toArray(Unit[]::new));
        Set<Integer> struck = new HashSet<>();
        for (int i = 0; i < 3 && match.outcome() == null; i++) {
            for (Deed deed : Bot.play(match, 0)) {
                if (deed.strike() != null) {
                    struck.add(deed.strike().target());
                }
                match = deed.after();
            }
            match = match.endTurn().match();
        }
        assertTrue(struck.containsAll(List.of(at(12, 2), at(12, 8))), struck.toString());
    }

    @Test
    void armiesCrossTheSea() {
        crossTheSea(15, unit(7, UnitType.BOAT, 0, at(9, 7)), unit(8, UnitType.BOAT, 0, at(9, 3)), unit(9, UnitType.BOAT, 0, at(9, 6)),
                unit(10, UnitType.BOAT, 0, at(9, 4)));
    }

    /** Con dos barcas no cabe el ejercito: encargan las que faltan y cruzan. Lo que pase luego depende de lo que haya crecido la otra. */
    @Test
    void armiesBuildTheBoatsTheyLack() {
        Match match = readyToCross(unit(7, UnitType.BOAT, 0, at(9, 7)));
        int fleet = 0;
        int landed = 0;
        for (int turn = 0; turn < 100 && match.outcome() == null; turn++) {
            match = play(match, 1);
            List<Unit> own = match.state().units().stream().filter(unit -> unit.owner() == 0).toList();
            fleet = Math.max(fleet, (int) own.stream().filter(unit -> unit.type() == UnitType.BOAT).count());
            landed = Math.max(landed, (int) own.stream().filter(unit -> !unit.type().isCivilian() && unit.type().medium == UnitType.Medium.LAND
                    && GRID.col(unit.tile()) >= 12 && GRID.col(unit.tile()) < 20).count());
        }
        assertTrue(fleet > 2, "barcas: " + fleet);
        assertTrue(landed > 2, "tropas al otro lado: " + landed);
    }

    private static void crossTheSea(int turns, Unit... boats) {
        Match after = play(readyToCross(boats), turns);
        assertNotNull(after.outcome(), "ha desembarcado y tomado la ciudad");
        assertEquals(Victory.MILITARY, after.outcome().victory());
    }

    /** Un ejercito de golems en una isla y una ciudad enemiga en la otra, que ya conoce. */
    private static Match readyToCross(Unit... boats) {
        List<Unit> force = new ArrayList<>(List.of(boats));
        force.addAll(List.of(unit(1, UnitType.IRON_GOLEM, 0, at(7, 4)), unit(2, UnitType.IRON_GOLEM, 0, at(7, 6)),
                unit(3, UnitType.IRON_GOLEM, 0, at(8, 5)), unit(4, UnitType.IRON_GOLEM, 0, at(7, 5)),
                unit(5, UnitType.IRON_GOLEM, 0, at(6, 6)), unit(6, UnitType.BOAT, 0, at(12, 5) - 1)));
        Match match = match(Ambition.CONQUEST, map(0, 1, 2, 3, 9, 10, 11, 20, 21, 22, 23), List.of(city(0, at(6, 5), 3, 0), city(1, at(15, 5), 1, 0)),
                List.of(Research.knowing(List.of(Technology.FISHING))), force.toArray(Unit[]::new));
        assertTrue(match.view(0).fog().isExplored(at(13, 5)));
        // Lo que falta por conocer de la otra isla, como si ya la hubiera recorrido un batidor.
        Match known = match.with(new GameState(1, Stream.concat(match.state().units().stream(),
                IntStream.of(at(13, 5), at(16, 5)).mapToObj(tile -> unit(100 + tile, UnitType.CAMEL_SCOUT, 0, tile))).toList(),
                match.state().cities(), 1000, List.of(Research.knowing(List.of(Technology.FISHING)))));
        return known.with(new GameState(1, match.state().units(), match.state().cities(), 1000,
                List.of(Research.knowing(List.of(Technology.FISHING)))));
    }

    /** Dos islas con mar entre ellas, a la vista: la de la maquina a la izquierda y una ciudad debil a la derecha. */
    private static Match straits(Unit... units) {
        Stream<Unit> scouts = IntStream.of(at(9, 5), at(11, 5), at(13, 5)).mapToObj(tile -> unit(100 + tile, UnitType.CAMEL_SCOUT, 0, tile));
        return match(Ambition.CONQUEST, map(0, 1, 2, 3, 9, 10, 11, 20, 21, 22, 23), List.of(city(0, at(6, 5), 3, 0), city(1, at(15, 5), 1, 0)),
                List.of(), Stream.concat(Stream.of(units), scouts).toArray(Unit[]::new));
    }

    private static General.Campaign invasion(Match match, int aboard) {
        BoardMap map = map(0, 1, 2, 3, 9, 10, 11, 20, 21, 22, 23);
        List<Unit> golems = IntStream.range(0, 5).mapToObj(i -> unit(1 + i, UnitType.IRON_GOLEM, 0, at(7, 3 + i))).toList();
        List<Unit> boats = golems.subList(0, aboard).stream().map(golem -> unit(20 + golem.id(), UnitType.BOAT, 0, at(9, 5)).carrying(golem)).toList();
        return new General(match.view(0), match.race(0), match.board().setup().players(), 0, map).invasion(golems.subList(aboard, golems.size()), boats, Set.of());
    }

    @Test
    void theFleetWaitsUntilItIsFull() {
        Match match = straits();
        assertEquals(at(15, 5), invasion(match, 0).target().tile());
        assertEquals(General.Stage.MUSTER, invasion(match, 0).stage());
        assertEquals(General.Stage.MUSTER, invasion(match, 2).stage());
        assertEquals(General.Stage.MARCH, invasion(match, 5).stage());
    }

    @Test
    void nobodyInvadesThroughUnknownWaters() {
        Match blind = match(Ambition.CONQUEST, map(0, 1, 2, 3, 9, 10, 11, 20, 21, 22, 23),
                List.of(city(0, at(6, 5), 3, 0), city(1, at(15, 5), 1, 0)), List.of(), unit(90, UnitType.CAMEL_SCOUT, 0, at(15, 7)));
        assertNull(invasion(blind, 5));
    }

    @Test
    void everyBoatFetchesSomeoneElse() {
        Match match = match(Ambition.CONQUEST, map(0, 1, 2, 3, 9, 10, 11, 20, 21, 22, 23), List.of(city(0, at(6, 5), 3, 0), city(1, at(15, 5), 1, 0)),
                List.of(Research.knowing(List.of(Technology.FISHING))),
                Stream.concat(IntStream.of(at(11, 5), at(13, 5)).mapToObj(tile -> unit(100 + tile, UnitType.CAMEL_SCOUT, 0, tile)), Stream.of(
                        unit(1, UnitType.IRON_GOLEM, 0, at(8, 3)), unit(2, UnitType.IRON_GOLEM, 0, at(8, 7)), unit(3, UnitType.IRON_GOLEM, 0, at(7, 5)),
                        unit(6, UnitType.BOAT, 0, at(10, 5)), unit(7, UnitType.BOAT, 0, at(10, 6)))).toArray(Unit[]::new));
        Match after = play(match, 2);
        assertTrue(Stream.of(6, 7).allMatch(id -> after.state().unit(id).cargo() != null), "las dos barcas llevan tropas");
    }

    @Test
    void preachersConvertTheirNeighbours() {
        List<City> cities = List.of(city(0, at(5, 5), 3, 0), city(1, at(11, 5), 5, 0));
        Unit[] clerics = {unit(1, UnitType.CLERIC, 0, at(6, 5)), unit(2, UnitType.CLERIC, 0, at(6, 4)), unit(3, UnitType.MILITIA, 0, at(9, 5)).hurt(80)};
        assertEquals(0, play(match(Ambition.FAITH, map(), cities, List.of(), clerics), 6).state().cityAt(at(11, 5)).religion());
        assertEquals(-1, play(match(Ambition.SCIENCE, map(), cities, List.of(), clerics), 6).state().cityAt(at(11, 5)).religion());
    }

    @Test
    void scholarsReachTheEnd() {
        List<Research> wise = List.of(Research.knowing(List.of(Technology.values())));
        Match match = match(Ambition.SCIENCE, map(), List.of(city(0, at(5, 5), 12, 0), city(1, at(16, 5), 20, 100)), wise,
                unit(1, UnitType.MILITIA, 0, at(5, 5)), unit(2, UnitType.WARDEN, 1, at(16, 5)), unit(3, UnitType.WARDEN, 1, at(15, 5)));
        boolean started = false;
        for (int i = 0; i < 100 && !started; i++) {
            match = play(match, 1);
            started = match.state().cities().stream().anyMatch(city -> city.industry().siteOf(Project.END_PORTAL) >= 0);
        }
        assertNull(match.outcome(), "con quien no puede no se mete");
        assertTrue(started);
    }

    @Test
    void unitsPassThroughTheirOwnButDoNotStayThere() {
        BoardMap map = map();
        Unit walker = unit(1, UnitType.CAMEL_SCOUT, 0, at(5, 5));
        Match match = match(Ambition.SCIENCE, map, List.of(), List.of(), walker, unit(2, UnitType.MILITIA, 0, at(6, 5)), unit(3, UnitType.MILITIA, 1, at(9, 5)));
        var reachable = match.view(0).reachable(walker, map, Faction.SIROCCO);
        assertFalse(reachable.containsKey(at(6, 5)), "no se puede quedar encima");
        assertEquals(walker.movesLeft() - 2, reachable.get(at(7, 5)).movesLeft(), "va en linea recta");
        assertFalse(reachable.containsKey(at(9, 5)));
        Match after = match.move(1, at(7, 5), 0);
        assertEquals(at(7, 5), after.state().unit(1).tile());
        assertEquals(at(6, 5), after.state().unit(2).tile());
        assertEquals(List.of(at(5, 5), at(6, 5), at(7, 5)), match.march(1, at(7, 5), 0).trails().getFirst().path());
    }

    @Test
    void whoeverBumpsIntoSomeoneHiddenGoesBackToAFreeTile() {
        BoardMap map = map();
        // El batidor sale entre los suyos y al otro lado hay alguien a quien no ve porque lo cree en otro sitio.
        Match seen = match(Ambition.SCIENCE, map, List.of(), List.of(), unit(1, UnitType.CAMEL_SCOUT, 0, at(5, 5)), unit(2, UnitType.MILITIA, 0, at(6, 5)));
        GameState state = seen.state();
        Match blocked = new Match(seen.board(), new GameState(1, List.of(state.unit(1), state.unit(2), unit(3, UnitType.MILITIA, 1, at(7, 5))), List.of()),
                seen.knowledge(), null);
        Match after = blocked.move(1, at(7, 5), 0);
        assertEquals(3, after.state().units().stream().map(Unit::tile).distinct().count(), "nunca hay dos en la misma casilla");
    }

    /** En partidas enteras nunca hay dos unidades en una casilla, y alguien acaba ganando. */
    @Test
    void wholeGamesStaySoundAndEnd() {
        Set<Victory> victories = new HashSet<>();
        for (long seed = 1; seed <= 3 || seed <= 6 && victories.size() == 1; seed++) {
            Match match = Match.start(Board.of(new GameSetup(MapSize.TINY, MapShape.PANGAEA, seed, List.of(Faction.SIROCCO, Faction.BLIZZARD))));
            for (int turn = 0; turn < 250 && match.outcome() == null; turn++) {
                for (int player = 0; player < 2 && match.outcome() == null; player++) {
                    for (Deed deed : match.state().isAlive(player) ? Bot.play(match, player) : List.<Deed>of()) {
                        match = deed.after();
                        assertEquals(match.state().units().size(), match.state().units().stream().map(Unit::tile).distinct().count());
                    }
                }
                match = match.endTurn().match();
            }
            assertNotNull(match.outcome(), "semilla " + seed);
            victories.add(match.outcome().victory());
        }
        assertTrue(victories.size() > 1, "no siempre se gana igual: " + victories);
    }

    /** Quien funda su capital y no hace nada mas acaba perdiendola. */
    @Test
    void theyGoAfterTheDefenceless() {
        Match match = Match.start(Board.of(new GameSetup(MapSize.TINY, MapShape.PANGAEA, 0, List.of(Faction.SIROCCO, Faction.BLIZZARD))));
        int settler = match.state().units().stream().filter(unit -> unit.owner() == 1 && unit.type() == UnitType.SETTLER).findFirst().orElseThrow().id();
        match = match.foundCity(settler, 1);
        match = play(match, 100);
        assertNotNull(match.outcome());
        assertEquals(0, match.outcome().winner());
    }
}
