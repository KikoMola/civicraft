package io.github.kikomola.civicraft.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

class CourtTest {
    private static final GameSetup SETUP = new GameSetup(World.OVERWORLD, MapSize.SMALL, MapShape.PANGAEA, 5, Faction.PLAYABLE.subList(0, 3), Skill.NORMAL, false, false, CityState.Share.TWO);
    private static final Board BOARD = Board.of(SETUP);

    private static City home(GameState state, CityState.Trade trade) {
        return state.cities().stream().filter(city -> CityState.is(city.owner()) && CityState.of(city.owner()).trade == trade).findFirst().orElseThrow();
    }

    /** Una partida en la que el jugador 0 tiene ciudad, conoce a todas y le ha caido en gracia a una de ese oficio. */
    private static Match courting(CityState.Trade trade, int favor) {
        Match match = Match.start(BOARD);
        Unit settler = match.state().units().stream().filter(unit -> unit.owner() == 0 && unit.type() == UnitType.SETTLER).findFirst().orElseThrow();
        match = match.foundCity(settler.id(), 0);
        GameState state = match.state();
        Diplomacy diplomacy = state.diplomacy();
        for (City city : state.cities()) {
            diplomacy = city.owner() == 0 || diplomacy.haveMet(0, city.owner()) ? diplomacy : diplomacy.meeting(0, city.owner(), 1);
        }
        int owner = home(state, trade).owner();
        return match.with(state.with(diplomacy.with(diplomacy.court(owner).earning(0, favor, 1))));
    }

    private static City capital(Match match) {
        return match.state().capital(0);
    }

    private static Nation nation(Match match) {
        return match.state().nation(0, SETUP.faction(0));
    }

    @Test
    void cadaRegaloSeguidoLuceLaMitad() {
        Court court = Court.of(9);
        List<Integer> gains = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            gains.add(court.thanks(0));
            court = court.thanking(0, 5);
        }
        assertEquals(List.of(12, 6, 3, 3), gains);
        assertEquals(24, court.favor(0));
        for (int turn = 6; turn <= 5 + Court.NOVELTY; turn++) {
            court = court.fading(0, 0, turn);
        }
        assertEquals(3, court.thanks(0));
        assertEquals(3, court.suit(0).lavish());
        assertEquals(19, court.favor(0)); // un punto menos cada dos turnos
    }

    @Test
    void soloLaProtegeUnoYParaQuitarselaHayQuePasarlo() {
        Court court = Court.of(9).earning(0, 59, 1);
        assertTrue(court.isFriend(0));
        assertEquals(-1, court.patron());
        court = court.earning(0, 1, 2);
        assertEquals(0, court.patron());
        assertEquals(2, court.since());
        court = court.earning(1, 60, 3);
        assertEquals(0, court.patron());
        assertEquals(2, court.since());
        court = court.earning(1, 1, 4);
        assertEquals(1, court.patron());
        assertEquals(4, court.since());
        court = court.earning(1, -10, 5);
        assertEquals(0, court.patron());
        assertEquals(-1, court.earning(0, -1, 6).patron());
        assertEquals(Court.MOST, court.earning(0, 500, 6).favor(0));
    }

    @Test
    void unRegaloCuestaEsmeraldasYNoValeEnGuerra() {
        Match match = courting(CityState.Trade.SMITHS, 0);
        int owner = home(match.state(), CityState.Trade.SMITHS).owner();
        Match poor = match.with(match.state().withEmeralds(0, Court.price(match.state().turn()) - 1));
        assertSame(poor, poor.parley(Parley.GIFT, 0, owner));
        Match rich = match.with(match.state().withEmeralds(0, 100));
        Match given = rich.parley(Parley.GIFT, 0, owner);
        assertEquals(100 - Court.price(match.state().turn()), given.state().emeraldsOf(0));
        assertEquals(Court.GIFT, given.state().diplomacy().court(owner).favor(0));
        Match war = rich.with(rich.state().with(rich.state().diplomacy().inWar(0, owner)));
        assertSame(war, war.parley(Parley.GIFT, 0, owner));
        assertSame(rich, rich.parley(Parley.GIFT, 0, 1)); // a otro pueblo no se le regala nada asi
    }

    @Test
    void laAmigaAbreSuTierra() {
        Match match = courting(CityState.Trade.SMITHS, Court.FRIEND);
        int owner = home(match.state(), CityState.Trade.SMITHS).owner();
        assertFalse(match.state().diplomacy().closes(owner, 0));
        assertTrue(match.state().diplomacy().closes(home(match.state(), CityState.Trade.FARMERS).owner(), 0));
    }

    @Test
    void cadaOficioDaLoSuyo() {
        Match none = courting(CityState.Trade.FARMERS, 0);
        BoardMap map = BOARD.map();
        Match scholars = courting(CityState.Trade.SCHOLARS, Court.FRIEND);
        assertEquals(capital(none).science(map, nation(none)) + 2, capital(scholars).science(map, nation(scholars)));
        Match farmers = courting(CityState.Trade.FARMERS, Court.FRIEND);
        assertEquals(capital(none).surplus(map, nation(none), 0) + 2, capital(farmers).surplus(map, nation(farmers), 0));
        Match barn = courting(CityState.Trade.FARMERS, Court.PATRON);
        assertEquals(capital(none).surplus(map, nation(none), 0) + 4, capital(barn).surplus(map, nation(barn), 0));
        Culture smiths = courting(CityState.Trade.SMITHS, Court.FRIEND).state().culture(0);
        assertEquals(10, smiths.savings(Project.MILITIA));
        assertEquals(0, smiths.savings(Project.SETTLER));
        Culture masons = courting(CityState.Trade.MASONS, Court.FRIEND).state().culture(0);
        assertEquals(15, masons.savings(Project.WALLS));
        assertEquals(0, masons.savings(Project.CAMPUS));
        Culture builders = courting(CityState.Trade.MASONS, Court.PATRON).state().culture(0);
        assertEquals(10, builders.savings(Project.CAMPUS));
        assertEquals(10, builders.savings(Project.DESERT_PYRAMID));
        assertEquals(1, courting(CityState.Trade.PRIESTS, Court.FRIEND).state().culture(0).works(UnitType.CLERIC));
        assertEquals(1, courting(CityState.Trade.MAPMAKERS, Court.PATRON).state().culture(0).movement(UnitType.BOAT));
        assertEquals(0, courting(CityState.Trade.MAPMAKERS, Court.FRIEND).state().culture(0).movement(UnitType.BOAT));
    }

    @Test
    void losCartografosEnsenanSuMapaYLaProtegidaLoQueVe() {
        Match none = courting(CityState.Trade.MAPMAKERS, 0);
        City home = home(none.state(), CityState.Trade.MAPMAKERS);
        List<Integer> around = BOARD.grid().within(home.tile(), CityStates.CHARTED);
        assertFalse(around.stream().allMatch(tile -> none.view(0).fog().explored().get(tile)));
        Match friend = courting(CityState.Trade.MAPMAKERS, Court.FRIEND);
        assertTrue(around.stream().allMatch(tile -> friend.view(0).fog().explored().get(tile)));
        assertFalse(friend.sees(0, home.tile()));
        assertTrue(courting(CityState.Trade.MAPMAKERS, Court.PATRON).sees(0, home.tile()));
    }

    @Test
    void quienLasProtegeRecibeAlgoCadaTantosTurnos() {
        for (CityState.Trade trade : List.of(CityState.Trade.SMITHS, CityState.Trade.SCHOLARS)) {
            Match match = courting(trade, Court.MOST);
            long troops = match.state().units().stream().filter(unit -> unit.owner() == 0).count();
            for (int turn = 0; turn < CityStates.TOKEN; turn++) {
                match = match.endTurn().match();
            }
            assertEquals(troops + (trade == CityState.Trade.SMITHS ? 1 : 0), match.state().units().stream().filter(unit -> unit.owner() == 0).count());
            Research research = match.state().research(0);
            if (trade == CityState.Trade.SCHOLARS) {
                assertTrue(Technology.of(World.OVERWORLD).stream().anyMatch(research::isSparked));
            }
        }
    }

    @Test
    void atacarAUnaLesSientaMalATodas() {
        Match match = courting(CityState.Trade.SMITHS, 80);
        int victim = home(match.state(), CityState.Trade.SMITHS).owner();
        int witness = home(match.state(), CityState.Trade.FARMERS).owner();
        Diplomacy diplomacy = match.state().diplomacy();
        match = match.with(match.state().with(diplomacy.with(diplomacy.court(witness).earning(0, 50, 1))));
        match = match.parley(Parley.DECLARE_WAR, 0, victim);
        assertTrue(match.state().atWar(0, victim));
        assertEquals(0, match.state().diplomacy().court(victim).favor(0));
        assertEquals(-1, match.state().diplomacy().court(victim).patron());
        assertEquals(50 - Court.SLIGHT, match.state().diplomacy().court(witness).favor(0));
    }

    @Test
    void pidenAlgoQueNadieHaHechoYLoAgradecenAlPrimero() {
        Match match = courting(CityState.Trade.PRIESTS, 0);
        City home = home(match.state(), CityState.Trade.PRIESTS);
        Diplomacy diplomacy = match.state().diplomacy();
        Errand errand = new Errand(Errand.Kind.BUILDING, Project.LIBRARY.ordinal(), 1);
        match = match.with(match.state().with(diplomacy.with(diplomacy.court(home.owner()).with(errand))));
        match = match.endTurn().match();
        assertEquals(0, match.state().diplomacy().court(home.owner()).favor(0));
        City built = capital(match).with(new Industry(List.of(), Map.of(Project.LIBRARY, capital(match).tile()), Map.of()));
        match = match.with(match.state().withCity(built));
        match = match.endTurn().match();
        assertTrue(match.state().diplomacy().court(home.owner()).favor(0) >= Court.REWARD - 1);
        assertFalse(errand.equals(match.state().diplomacy().court(home.owner()).errand()));
    }

    @Test
    void loQuePidenSePuedeHacer() {
        Match match = courting(CityState.Trade.PRIESTS, 0);
        int asked = 0;
        for (int turn = 0; turn < 60; turn++) {
            match = match.endTurn().match();
            for (Court court : match.state().diplomacy().courts()) {
                Errand errand = court.errand();
                if (errand != null && errand.turn() == match.state().turn()) {
                    asked++;
                }
                City home = CityStates.home(match.state(), court.owner());
                GameState now = match.state();
                assertTrue(errand == null || IntStream.range(0, 3).noneMatch(player -> errand.isDone(now, player, home, BOARD.map())));
            }
        }
        assertTrue(asked > 0);
        assertNotNull(match.state().diplomacy().courts().getFirst());
    }

    @Test
    void unCampamentoSeAgradeceAlCaer() {
        Diplomacy diplomacy = courting(CityState.Trade.PRIESTS, 0).state().diplomacy();
        int owner = CityState.VISPERAS.owner();
        Diplomacy asked = diplomacy.with(diplomacy.court(owner).with(new Errand(Errand.Kind.CAMP, -1, 1)));
        Court after = asked.clearing(0, 4).court(owner);
        assertEquals(Court.REWARD, after.favor(0));
        assertNull(after.errand());
        assertSame(asked, asked.clearing(1, 4)); // este no la conoce
    }

    @Test
    void seEnteraDeQuienArrasaElCampamento() {
        Match match = courting(CityState.Trade.PRIESTS, 0);
        int owner = home(match.state(), CityState.Trade.PRIESTS).owner();
        Diplomacy diplomacy = match.state().diplomacy();
        GameState asked = match.state().with(diplomacy.with(diplomacy.court(owner).with(new Errand(Errand.Kind.CAMP, -1, 1))));
        int den = IntStream.range(0, BOARD.map().grid().tileCount()).filter(tile -> BOARD.map().tile(tile).isPassable() && asked.unitAt(tile) == null && asked.territoryOf(tile) == null).findFirst().orElseThrow();
        List<Unit> units = new ArrayList<>(asked.units());
        units.add(new Unit(99, UnitType.MILITIA, 0, den, 0));
        GameState after = match.with(asked.with(List.of(new Camp(den, 1)), units, 100)).state();
        assertTrue(after.camps().isEmpty());
        assertEquals(Court.REWARD, after.diplomacy().court(owner).favor(0));
    }

    @Test
    void lasMaquinasSeGananASusVecinas() {
        Match match = Match.start(Board.of(new GameSetup(World.OVERWORLD, MapSize.TINY, MapShape.PANGAEA, 1, Faction.PLAYABLE.subList(0, 3), Skill.NORMAL, false, false, CityState.Share.ONE)));
        int most = 0;
        for (int turn = 0; turn < 80; turn++) {
            for (int player = 0; player < 3; player++) {
                for (Deed deed : Bot.play(match, player)) {
                    match = deed.after();
                }
            }
            match = match.endTurn().match();
            most = Math.max(most, match.state().diplomacy().courts().stream().flatMap(court -> court.suits().stream()).mapToInt(Court.Suit::favor).max().orElse(0));
        }
        assertTrue(most >= Court.FRIEND, "" + most);
    }
}
