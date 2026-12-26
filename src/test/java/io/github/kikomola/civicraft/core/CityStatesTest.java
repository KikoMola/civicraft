package io.github.kikomola.civicraft.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class CityStatesTest {
    private static GameSetup setup(World world, MapSize size, MapShape shape, long seed, int players, CityState.Share share) {
        return new GameSetup(world, size, shape, seed, Faction.PLAYABLE.subList(0, players), Skill.NORMAL, false, false, share);
    }

    private static final GameSetup SMALL = setup(World.OVERWORLD, MapSize.SMALL, MapShape.PANGAEA, 5, 2, CityState.Share.ONE);

    private static List<City> free(GameState state) {
        return state.cities().stream().filter(city -> CityState.is(city.owner())).toList();
    }

    /** Una partida con una tropa del jugador 0 pegada a la primera ciudad-estado y ya en guerra con ella. */
    private static Match siege(UnitType type) {
        Match match = Match.start(Board.of(SMALL));
        City city = free(match.state()).getFirst();
        int camp = match.board().grid().within(city.tile(), 1).stream().filter(tile -> tile != city.tile() && match.board().map().tile(tile).isPassable()).findFirst().orElseThrow();
        List<Unit> units = new ArrayList<>(match.state().units());
        units.add(new Unit(99, type, 0, camp, type.movement));
        return match.with(match.state().with(List.of(), units, 100).with(match.state().diplomacy().inWar(0, city.owner())));
    }

    @Test
    void cadaUnaEmpiezaLejosDeTodosConMurallaYGuardia() {
        for (MapShape shape : MapShape.values()) {
            for (long seed = 0; seed < 4; seed++) {
                Board board = Board.of(setup(World.OVERWORLD, MapSize.STANDARD, shape, seed, 4, CityState.Share.TWO));
                GameState state = GameState.start(board.setup(), board.map());
                List<Integer> starts = state.units().stream().filter(unit -> unit.type() == UnitType.SETTLER).map(Unit::tile).toList();
                List<City> cities = free(state);
                assertTrue(cities.size() >= 6, shape + " " + seed + ": " + cities.size());
                for (City city : cities) {
                    assertTrue(starts.stream().allMatch(start -> board.grid().distance(start, city.tile()) >= CityStates.FROM_PLAYERS));
                    assertTrue(cities.stream().allMatch(other -> other == city || board.grid().distance(other.tile(), city.tile()) >= CityStates.APART));
                    assertEquals(city.maxWalls(), city.walls());
                    assertEquals(city.owner(), state.unitAt(city.tile()).owner());
                    assertTrue(city.industry().has(CityState.of(city.owner()).trade.building));
                }
                assertEquals(cities.size(), cities.stream().map(City::owner).distinct().count());
                assertEquals(6, cities.stream().limit(6).map(city -> CityState.of(city.owner()).trade).distinct().count());
            }
        }
    }

    @Test
    void sonOpcionalesYConGuerraTotalNoHay() {
        assertEquals(2, free(GameState.start(SMALL, Board.of(SMALL).map())).size());
        GameSetup none = setup(World.OVERWORLD, MapSize.SMALL, MapShape.PANGAEA, 5, 2, CityState.Share.NONE);
        assertEquals(List.of(), GameState.start(none, Board.of(none).map()).cities());
        assertEquals(CityState.Share.NONE, new GameSetup(World.OVERWORLD, MapSize.SMALL, MapShape.PANGAEA, 5, SMALL.players(), Skill.NORMAL, false, true, CityState.Share.TWO).cityStates());
    }

    @Test
    void enOtrosMundosSeParecenAQuienViveAlli() {
        for (World world : World.values()) {
            Board board = Board.of(setup(world, MapSize.STANDARD, MapShape.CONTINENTS, 3, 3, CityState.Share.ONE));
            List<City> cities = free(GameState.start(board.setup(), board.map()));
            assertFalse(cities.isEmpty());
            for (City city : cities) {
                Faction kin = CityState.kin(board.map(), city.tile());
                assertEquals(world == World.NETHER, kin == Faction.PIGLINS);
                assertEquals(world == World.END, kin == Faction.ENDERMEN);
            }
        }
    }

    @Test
    void vivenEnPazCrecenPocoYAprendenDeLosDemas() {
        Match match = Match.start(Board.of(SMALL));
        int owner = free(match.state()).getFirst().owner();
        for (int turn = 0; turn < 60; turn++) {
            for (Deed deed : CityStates.play(match)) {
                match = deed.after();
            }
            match = match.with(match.state().study(Technology.MINING, false, 0).study(Technology.MINING, false, 1));
            match = match.endTurn().match();
        }
        City city = CityStates.home(match.state(), owner);
        assertTrue(city.territory().size() <= CityStates.LAND);
        assertTrue(city.population() > 3);
        assertFalse(city.improvements().isEmpty());
        assertEquals(3, match.state().units().stream().filter(unit -> unit.owner() == owner).count());
        assertEquals(1, free(match.state()).stream().filter(other -> other.owner() == owner).count());
        assertEquals(match.state().research(0).has(Technology.MINING), match.state().research(owner).has(Technology.MINING));
    }

    @Test
    void sabenLoQueSabeLaMitad() {
        GameState state = Match.start(Board.of(SMALL)).state();
        List<Research> taught = CityStates.schooled(List.of(Research.knowing(List.of(Technology.MINING)), Research.NONE), state);
        assertTrue(taught.get(free(state).getFirst().owner()).has(Technology.MINING));
        assertFalse(taught.get(1).has(Technology.MINING));
        assertFalse(taught.get(Barbarians.OWNER).has(Technology.MINING));
    }

    @Test
    void seLasConoceEnPazYNoDejanPasarTropas() {
        Match match = siege(UnitType.MILITIA);
        int owner = free(match.state()).getFirst().owner();
        match = match.with(match.state().with(Diplomacy.PEACE));
        assertTrue(match.state().diplomacy().haveMet(0, owner));
        assertFalse(match.state().atWar(0, owner));
        assertNull(match.strike(99, free(match.state()).getFirst().tile(), 0));
        assertTrue(match.state().diplomacy().closes(owner, 0));
        assertFalse(match.state().atWar(owner, owner + 1));
        assertTrue(match.state().atWar(owner, Barbarians.OWNER));
    }

    @Test
    void siLasAtacanSeDefiendenSinDejarLaCiudad() {
        Match match = siege(UnitType.MILITIA);
        City city = free(match.state()).getFirst();
        List<Deed> deeds = CityStates.play(match);
        assertFalse(deeds.isEmpty());
        GameState after = deeds.getLast().after().state();
        assertTrue(after.unit(99) == null || after.unit(99).health() < Unit.MAX_HEALTH);
        assertNotNull(after.unitAt(city.tile()));
        assertEquals(city.owner(), after.unitAt(city.tile()).owner());
    }

    @Test
    void firmanLaPazEnCuantoSeLaOfrecen() {
        Match match = siege(UnitType.MILITIA);
        int owner = free(match.state()).getFirst().owner();
        for (int turn = 0; turn < Relation.FIRST_TALKS; turn++) {
            match = match.endTurn().match();
        }
        match = match.parley(Parley.OFFER_PEACE, 0, owner);
        assertTrue(match.state().atWar(0, owner));
        match = CityStates.answer(match, owner).getLast().after();
        assertFalse(match.state().atWar(0, owner));
    }

    @Test
    void sePuedenTomarPeroNoCuentanParaGanar() {
        Match match = siege(UnitType.IRON_GOLEM);
        City city = free(match.state()).getFirst();
        assertTrue(match.state().capitals().isEmpty());
        match = match.with(match.state().with(List.of(), match.state().units().stream().filter(unit -> unit.tile() != city.tile()).toList(), 100));
        for (int turn = 0; turn < 40 && match.state().cityAt(city.tile()).owner() != 0; turn++) {
            match = match.attack(99, city.tile(), 0);
            match = match.endTurn().match();
            Match now = match;
            // Sin nadie que la defienda y con la tropa como nueva: aqui solo importa lo que pasa al caer.
            match = now.with(now.state().with(List.of(), now.state().units().stream().filter(unit -> !CityState.is(unit.owner()))
                    .map(unit -> unit.id() == 99 ? new Unit(99, UnitType.IRON_GOLEM, 0, unit.tile(), 2) : unit).toList(), 200 + turn));
        }
        City taken = match.state().cityAt(city.tile());
        assertEquals(0, taken.owner());
        assertEquals(city.owner(), taken.founder());
        assertTrue(match.state().capitals().isEmpty());
        assertNull(match.outcome());
        assertFalse(match.state().isAlive(city.owner()));
    }

    @Test
    void lasMaquinasJueganConEllas() {
        Match match = Match.start(Board.of(setup(World.OVERWORLD, MapSize.TINY, MapShape.CONTINENTS, 1, 3, CityState.Share.TWO)));
        for (int turn = 0; turn < 70; turn++) {
            for (int player = 0; player < 3; player++) {
                for (Deed deed : Bot.play(match, player)) {
                    match = deed.after();
                }
            }
            for (Deed deed : CityStates.play(match)) {
                match = deed.after();
            }
            match = match.endTurn().match();
        }
        assertFalse(free(match.state()).isEmpty());
        assertTrue(match.state().diplomacy().relations().stream().anyMatch(relation -> CityState.is(relation.high())));
    }
}
