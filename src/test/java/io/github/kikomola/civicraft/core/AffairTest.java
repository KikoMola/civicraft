package io.github.kikomola.civicraft.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class AffairTest {
    private static final GameSetup SETUP = new GameSetup(World.OVERWORLD, MapSize.SMALL, MapShape.PANGAEA, 5, Faction.PLAYABLE.subList(0, 3), Skill.NORMAL, false, false, CityState.Share.ONE);
    private static final Board BOARD = Board.of(SETUP);
    private static final BoardMap MAP = BOARD.map();

    /** Los tres pueblos con su ciudad, todos se conocen y el primero lleva 1000 esmeraldas. */
    private static Match founded() {
        Match match = Match.start(BOARD);
        for (int player = 0; player < 3; player++) {
            int owner = player;
            Unit settler = match.state().units().stream().filter(unit -> unit.owner() == owner && unit.type() == UnitType.SETTLER).findFirst().orElseThrow();
            match = match.foundCity(settler.id(), player);
        }
        Diplomacy diplomacy = match.state().diplomacy();
        for (City one : match.state().cities()) {
            for (City other : match.state().cities()) {
                diplomacy = one.owner() < other.owner() && one.owner() < 3 ? diplomacy.meeting(one.owner(), other.owner(), 1) : diplomacy;
            }
        }
        return match.with(match.state().with(diplomacy).withEmeralds(0, 2000));
    }

    private static Match favor(Match match, int player, int owner, int more) {
        Diplomacy diplomacy = match.state().diplomacy();
        return match.with(match.state().with(diplomacy.with(diplomacy.court(owner).earning(player, more, match.state().turn()))));
    }

    private static Match war(Match match, int one, int other) {
        return match.with(match.state().with(match.state().diplomacy().inWar(one, other)));
    }

    /** Una ciudad-estado y un pueblo que no sea el primero, a los que se puede ir andando de una a otro. */
    private static int[] pair(Match match) {
        for (CityState name : CityStates.alive(match.state())) {
            for (int foe = 1; foe < 3; foe++) {
                if (GameState.isMarch(CityStates.home(match.state(), name.owner()).tile(), match.state().capital(foe).tile(), MAP)) {
                    return new int[] {name.owner(), foe};
                }
            }
        }
        throw new AssertionError("ninguna cerca");
    }

    private static long troops(GameState state, int owner) {
        return state.units().stream().filter(unit -> unit.owner() == owner).count();
    }

    @Test
    void entraEnLaGuerraDeUnAmigoYVuelveACasa() {
        Match match = founded();
        int[] pair = pair(match);
        int owner = pair[0];
        int foe = pair[1];
        int target = match.state().capital(foe).tile();
        assertEquals(Affair.Problem.COLD, match.state().problem(Affair.HIRE, 0, owner, target, MAP));
        match = favor(match, 0, owner, Court.FRIEND);
        assertEquals(Affair.Problem.PEACE, match.state().problem(Affair.HIRE, 0, owner, target, MAP));
        match = war(match, 0, foe);
        assertNull(match.state().problem(Affair.HIRE, 0, owner, target, MAP));
        long before = troops(match.state(), owner);
        int price = match.state().diplomacy().court(owner).hirePrice(0, match.state().turn());
        assertEquals(30, price);
        match = match.with(match.state().agreed(Affair.HIRE, 0, owner, target, MAP));
        assertEquals(2000 - price, match.state().emeraldsOf(0));
        assertEquals(before + Court.BAND, troops(match.state(), owner));
        assertTrue(match.state().atWar(owner, foe));
        assertFalse(match.state().atWar(owner, 3 - foe));
        int start = closest(match.state(), owner, target);
        for (int turn = 0; turn < 5; turn++) {
            for (Deed deed : CityStates.play(match)) {
                match = deed.after();
            }
            match = match.endTurn().match();
        }
        assertTrue(closest(match.state(), owner, target) < start, "no se han acercado");
        assertNotNull(match.state().unitAt(CityStates.home(match.state(), owner).tile()));
        // Mientras le paguen no quiere la paz.
        match = match.parley(Parley.OFFER_PEACE, foe, owner);
        match = CityStates.answer(match, owner).getLast().after();
        assertTrue(match.state().atWar(owner, foe));
        for (int turn = 0; turn < Court.CAMPAIGN; turn++) {
            match = match.endTurn().match();
        }
        assertFalse(match.state().atWar(owner, foe));
        assertNull(match.state().diplomacy().court(owner).hire());
        assertTrue(troops(match.state(), owner) <= 1);
    }

    private static int closest(GameState state, int owner, int target) {
        return state.units().stream().filter(unit -> unit.owner() == owner).mapToInt(unit -> MAP.grid().distance(unit.tile(), target)).min().orElse(99);
    }

    @Test
    void siSeFirmaLaPazSeAcabaElContrato() {
        Match match = founded();
        int[] pair = pair(match);
        match = war(favor(match, 0, pair[0], 40), 0, pair[1]);
        match = match.with(match.state().agreed(Affair.HIRE, 0, pair[0], match.state().capital(pair[1]).tile(), MAP));
        match = match.with(match.state().with(match.state().diplomacy().asking(0, pair[1], 9).asking(pair[1], 0, 9)));
        assertFalse(match.state().atWar(0, pair[1]));
        match = match.endTurn().match();
        assertFalse(match.state().atWar(pair[0], pair[1]));
    }

    @Test
    void noVaContraQuienLeTieneMasLeyNiADosGuerras() {
        Match match = founded();
        int[] pair = pair(match);
        int target = match.state().capital(pair[1]).tile();
        match = war(favor(match, 0, pair[0], 40), 0, pair[1]);
        assertEquals(Affair.Problem.LOYAL, favor(match, pair[1], pair[0], 41).state().problem(Affair.HIRE, 0, pair[0], target, MAP));
        assertNull(favor(match, pair[1], pair[0], 40).state().problem(Affair.HIRE, 0, pair[0], target, MAP));
        assertEquals(Affair.Problem.BUSY, war(match, 3 - pair[1], pair[0]).state().problem(Affair.HIRE, 0, pair[0], target, MAP));
        assertEquals(Affair.Problem.POOR, match.state().withEmeralds(0, 29).problem(Affair.HIRE, 0, pair[0], target, MAP));
        Match patron = favor(match, 0, pair[0], 30);
        assertEquals(15, patron.state().diplomacy().court(pair[0]).hirePrice(0, 1));
        GameState hired = match.state().agreed(Affair.HIRE, 0, pair[0], target, MAP);
        assertNull(hired.withEmeralds(0, 0).problem(Affair.HIRE, 0, pair[0], target, MAP), "cambiar de objetivo no cuesta nada");
    }

    @Test
    void quienLaProtegeDesdeHaceTiempoSePuedeQuedarConElla() {
        Match match = founded();
        int owner = CityStates.alive(match.state()).getFirst().owner();
        int tile = CityStates.home(match.state(), owner).tile();
        assertEquals(Affair.Problem.UNPROTECTED, match.state().problem(Affair.ANNEX, 0, owner, -1, MAP));
        match = favor(favor(match, 0, owner, 100), 1, owner, 50);
        assertEquals(Affair.Problem.TOO_SOON, match.state().problem(Affair.ANNEX, 0, owner, -1, MAP));
        for (int turn = 0; turn < Court.TRUST; turn++) {
            match = match.endTurn().match();
        }
        int price = match.state().annexPrice(0);
        assertEquals(8 * Court.price(match.state().turn()), price);
        long guards = troops(match.state(), owner);
        long own = troops(match.state(), 0);
        int purse = match.state().emeraldsOf(0);
        match = match.with(match.state().agreed(Affair.ANNEX, 0, owner, -1, MAP));
        assertEquals(0, match.state().cityAt(tile).owner());
        assertEquals(purse - price, match.state().emeraldsOf(0));
        assertEquals(own + guards, troops(match.state(), 0));
        assertEquals(0, troops(match.state(), owner));
        assertEquals(Court.JEALOUSY, match.state().diplomacy().between(0, 1).stand(1).grudge());
        assertEquals(0, match.state().diplomacy().between(0, 2).stand(2).grudge());
        assertEquals(0, match.state().diplomacy().court(owner).favor(1));
        assertEquals(Court.annexPrice(1, match.state().turn()), match.state().annexPrice(0));
        assertEquals(Affair.Problem.FREE, match.state().problem(Affair.FREE, 0, owner, -1, MAP), "la compro el");
        match = match.endTurn().match();
        assertEquals(0, match.state().diplomacy().court(owner).taker());
    }

    @Test
    void quienSeLaQuitaAOtroPuedeDevolverleLaLibertad() {
        Match match = founded();
        int owner = CityStates.alive(match.state()).getFirst().owner();
        City home = CityStates.home(match.state(), owner);
        match = war(match, 2, owner);
        List<Unit> left = new ArrayList<>(match.state().units().stream().filter(unit -> unit.owner() != owner).toList());
        left.add(new Unit(99, UnitType.MILITIA, 0, home.tile(), 0));
        // La toma el 1 y se la quita el 0.
        GameState taken = match.state().withCity(home.capturedBy(1)).resented(1, home);
        assertEquals(1, taken.diplomacy().court(owner).taker());
        match = match.with(taken.with(List.of(), left, 100).withCity(taken.cityAt(home.tile()).capturedBy(0)));
        assertNull(match.state().problem(Affair.FREE, 0, owner, -1, MAP));
        assertEquals(Affair.Problem.FREE, match.state().problem(Affair.FREE, 1, owner, -1, MAP));
        match = match.with(match.state().agreed(Affair.FREE, 0, owner, -1, MAP));
        GameState free = match.state();
        assertEquals(owner, free.cityAt(home.tile()).owner());
        assertEquals(owner, free.unitAt(home.tile()).owner());
        assertEquals(0, free.unit(99).owner());
        assertEquals(Court.GRATITUDE, free.diplomacy().court(owner).favor(0));
        assertEquals(0, free.diplomacy().court(owner).patron());
        assertFalse(free.atWar(2, owner));
        assertSame(match, match.with(free.agreed(Affair.FREE, 0, owner, -1, MAP)));
    }

    @Test
    void atacarALaProtegidaDeOtroLeDaCausaJusta() {
        Match match = founded();
        int owner = CityStates.alive(match.state()).getFirst().owner();
        match = favor(favor(match, 1, owner, 70), 2, owner, 35);
        match = match.parley(Parley.DECLARE_WAR, 0, owner);
        Diplomacy diplomacy = match.state().diplomacy();
        assertTrue(diplomacy.between(0, 1).stand(1).grudge() >= Relation.JUST);
        assertTrue(diplomacy.between(0, 2).stand(2).grudge() < Relation.JUST);
        int before = diplomacy.between(0, 2).stand(2).grudge();
        GameState taken = match.state().resented(0, CityStates.home(match.state(), owner));
        assertEquals(before + GameState.CITY_STATE_TAKEN, taken.diplomacy().between(0, 2).stand(2).grudge());
    }
}
