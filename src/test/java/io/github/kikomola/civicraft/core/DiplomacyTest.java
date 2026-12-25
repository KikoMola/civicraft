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

import org.junit.jupiter.api.Test;

class DiplomacyTest {
    private static final HexGrid GRID = new HexGrid(24, 11);
    private static final GameSetup SETUP = new GameSetup(World.OVERWORLD, MapSize.TINY, MapShape.PANGAEA, 0,
            List.of(Faction.SIROCCO, Faction.BLIZZARD, Faction.MEADOW), Skill.RUTHLESS, false, false);
    private static final BoardMap MAP = map();
    /** La ciudad del jugador 1 y sus alrededores. */
    private static final int TOWN = at(10);

    private static BoardMap map() {
        Tile[] tiles = new Tile[GRID.tileCount()];
        Arrays.fill(tiles, new Tile(Terrain.GRASSLAND, Relief.FLAT, Feature.NONE));
        return new BoardMap(GRID, tiles, 0);
    }

    private static int at(int col) {
        return GRID.index(col, 5);
    }

    private static Unit unit(int id, UnitType type, int owner, int tile) {
        return new Unit(id, type, owner, tile, type.movement);
    }

    private static City town(int owner, int tile) {
        return new City(owner, 0, tile, 5, 0, new ArrayList<>(GRID.within(tile, 1)));
    }

    private static GameState state(Diplomacy diplomacy, List<Unit> units, City... cities) {
        return new GameState(1, units, List.of(cities), 100, List.of(Research.NONE, Research.NONE, Research.NONE)).with(diplomacy);
    }

    /** Los jugadores 0 y 1 se conocen desde el turno 1. */
    private static Diplomacy met() {
        return Diplomacy.PEACE.meeting(0, 1, 1);
    }

    private static Diplomacy open() {
        return met().opening(1, 0, true);
    }

    private static Match match(GameState state) {
        return Match.resume(new Board(SETUP, MAP, new TerrainShape(MAP)), state, List.of(), null);
    }

    // --- Conocerse ---

    @Test
    void peoplesStartInPeaceUnlessItIsTotalWar() {
        assertEquals(Diplomacy.Footing.PEACE, Match.start(Board.of(SETUP)).state().diplomacy().footing());
        GameSetup rage = new GameSetup(World.OVERWORLD, MapSize.TINY, MapShape.PANGAEA, 0, SETUP.players(), Skill.RUTHLESS, false, true);
        assertEquals(Diplomacy.Footing.TOTAL_WAR, Match.start(Board.of(rage)).state().diplomacy().footing());
    }

    @Test
    void whoSeesAnotherPeopleMeetsIt() {
        Match match = match(state(Diplomacy.PEACE, List.of(unit(0, UnitType.MILITIA, 0, at(2)), unit(1, UnitType.MILITIA, 1, at(4)),
                unit(2, UnitType.MILITIA, 2, at(14)), unit(3, UnitType.ZOMBIE, Barbarians.OWNER, at(1)))));
        Diplomacy diplomacy = match.state().diplomacy();
        assertTrue(diplomacy.haveMet(0, 1));
        assertFalse(diplomacy.atWar(0, 1));
        assertFalse(diplomacy.haveMet(0, 2));
        assertFalse(diplomacy.atWar(0, 2), "tampoco se ataca a quien no se conoce");
        assertTrue(diplomacy.atWar(0, Barbarians.OWNER));
        assertEquals(1, diplomacy.relations().size(), "con los barbaros no hay trato");
    }

    @Test
    void oldGamesGoOnAtWarButMaySignPeace() {
        Diplomacy old = Diplomacy.WAR.meeting(0, 1, 40);
        assertTrue(old.atWar(0, 1));
        assertTrue(old.atWar(0, 2));
        assertNull(old.peaceProblem(0, 1, 45));
        assertFalse(old.asking(0, 1, 45).asking(1, 0, 46).atWar(0, 1));
    }

    // --- Guerra y paz ---

    @Test
    void warNeedsAnAcquaintanceAndNoTruce() {
        assertEquals(Relation.Problem.UNKNOWN, Diplomacy.PEACE.warProblem(0, 1, 5));
        assertSame(Diplomacy.PEACE, Diplomacy.PEACE.declaring(0, 1, 5));
        Diplomacy war = met().declaring(0, 1, 5);
        assertTrue(war.atWar(1, 0));
        assertEquals(0, war.between(0, 1).aggressor());
        assertEquals(List.of(1), war.enemies(0));
        Diplomacy truce = war.asking(0, 1, 10).asking(1, 0, 11);
        assertFalse(truce.atWar(0, 1));
        assertEquals(Relation.TRUCE, truce.between(0, 1).truceLeft(11));
        assertEquals(Relation.Problem.TRUCE, truce.warProblem(1, 0, 20));
        assertSame(truce, truce.declaring(1, 0, 20));
        assertTrue(truce.declaring(1, 0, 21).atWar(0, 1));
    }

    @Test
    void peaceHasToWaitFiveTurns() {
        Diplomacy war = met().declaring(0, 1, 3);
        assertEquals(Relation.Problem.TOO_SOON, war.peaceProblem(1, 0, 7));
        assertSame(war, war.asking(1, 0, 7));
        assertTrue(war.asking(1, 0, 8).between(0, 1).isAsking(1));
    }

    @Test
    void anOfferExpiresAndARefusalHasToBeWaitedOut() {
        Diplomacy asked = met().declaring(0, 1, 1).asking(0, 1, 6);
        assertEquals(Relation.Problem.WAITING, asked.peaceProblem(0, 1, 7));
        assertNull(asked.peaceProblem(1, 0, 7), "al otro le basta con decir que si");
        assertTrue(asked.refreshed(8).between(0, 1).isAsking(0));
        assertFalse(asked.refreshed(9).between(0, 1).isAsking(0));
        Diplomacy refused = asked.refusing(1, 0, 7);
        assertFalse(refused.between(0, 1).isAsking(0));
        assertEquals(Relation.Problem.WAITING, refused.peaceProblem(0, 1, 9));
        assertNull(refused.peaceProblem(0, 1, 10));
        assertNull(refused.peaceProblem(1, 0, 8), "quien rechaza si puede ofrecerla");
        assertSame(asked, asked.refusing(0, 1, 7), "nadie rechaza lo suyo");
    }

    @Test
    void inTotalWarNobodyTalks() {
        Diplomacy rage = Diplomacy.TOTAL_WAR.meeting(0, 1, 1);
        assertTrue(rage.atWar(0, 1));
        assertEquals(Relation.Problem.TOTAL_WAR, rage.peaceProblem(0, 1, 50));
        assertSame(rage, rage.asking(0, 1, 50));
        assertSame(rage, rage.opening(0, 1, true));
    }

    @Test
    void othersOnlyKnowWhetherYouAreAtWar() {
        Diplomacy all = met().meeting(1, 2, 1).declaring(1, 2, 2).asking(1, 2, 7);
        assertEquals(List.of(all.between(0, 1)), all.seenBy(0).relations(), "del 2 no se sabe nada");
        Relation seen = all.meeting(0, 2, 3).seenBy(0).between(1, 2);
        assertTrue(seen.war());
        assertFalse(seen.isAsking(1), "las ofertas son entre ellos");
        assertTrue(all.seenBy(2).between(1, 2).isAsking(1));
    }

    // --- En paz no se ataca ---

    @Test
    void nobodyStrikesAtPeace() {
        List<Unit> units = List.of(unit(0, UnitType.MILITIA, 0, at(8)), unit(1, UnitType.MILITIA, 1, at(7)));
        GameState peace = state(open(), units, town(1, TOWN));
        assertNull(peace.strike(units.getFirst(), at(7), SETUP, MAP));
        GameState war = peace.parley(Parley.DECLARE_WAR, 0, 1, MAP);
        assertNotNull(war.strike(war.unit(0), at(7), SETUP, MAP));
    }

    @Test
    void aForeignClericCanOnlyBeShooedFromHome() {
        Unit guard = unit(0, UnitType.MILITIA, 1, TOWN);
        GameState peace = state(met(), List.of(guard, unit(1, UnitType.CLERIC, 0, at(11)), unit(2, UnitType.BUILDER, 0, at(9))), town(1, TOWN));
        assertTrue(peace.strike(guard, at(11), SETUP, MAP).pushedTo() >= 0);
        assertNull(peace.strike(guard, at(9), SETUP, MAP), "a un constructor no se le toca");
        Unit away = unit(0, UnitType.MILITIA, 1, at(4));
        GameState abroad = state(met(), List.of(away, unit(1, UnitType.CLERIC, 0, at(5))), town(1, TOWN));
        assertNull(abroad.strike(away, at(5), SETUP, MAP));
    }

    @Test
    void sermonsConvinceFewerWithClosedBorders() {
        City town = town(1, TOWN);
        int free = town.preached(0, false).faith().of(0);
        assertEquals(free - 1, town.preached(0, true).faith().of(0));
        GameState closed = state(met(), List.of(), town);
        assertTrue(closed.isGuarded(town, 0));
        assertFalse(state(open(), List.of(), town).isGuarded(town, 0));
        assertFalse(state(met().declaring(0, 1, 1), List.of(), town).isGuarded(town, 1));
    }

    // --- Fronteras ---

    @Test
    void closedBordersStopTroopsButNotScoutsNorClerics() {
        Unit guard = unit(0, UnitType.MILITIA, 0, at(8));
        List<Unit> units = List.of(guard, unit(1, UnitType.CAMEL_SCOUT, 0, at(7)), unit(2, UnitType.CLERIC, 0, at(6)));
        GameState closed = state(met(), units, town(1, TOWN));
        assertFalse(closed.reachable(guard, MAP, Faction.SIROCCO).containsKey(at(9)));
        assertTrue(closed.isBarred(guard, at(8), at(9)));
        assertTrue(closed.reachable(units.get(1), MAP, Faction.SIROCCO).containsKey(at(9)));
        assertFalse(closed.isBarred(units.get(2), at(8), at(9)));
        assertTrue(state(open(), units, town(1, TOWN)).reachable(guard, MAP, Faction.SIROCCO).containsKey(at(9)));
        assertTrue(state(met().declaring(0, 1, 1), units, town(1, TOWN)).reachable(guard, MAP, Faction.SIROCCO).containsKey(at(9)));
        assertFalse(state(Diplomacy.PEACE, units, town(1, TOWN)).reachable(guard, MAP, Faction.SIROCCO).containsKey(at(9)), "ni sin conocerse");
    }

    @Test
    void openingIsOneWayAndClosingSendsVisitorsHome() {
        Unit guest = unit(0, UnitType.MILITIA, 0, at(9));
        Unit scout = unit(1, UnitType.CAMEL_SCOUT, 0, at(11));
        GameState state = state(open(), List.of(guest, scout), town(1, TOWN));
        assertFalse(state.diplomacy().closes(1, 0));
        assertTrue(state.diplomacy().closes(0, 1), "abrirla no obliga al otro");
        GameState closed = state.parley(Parley.CLOSE_BORDERS, 1, 0, MAP);
        assertNull(closed.territoryOf(closed.unit(0).tile()));
        assertEquals(1, GRID.distance(at(9), closed.unit(0).tile()), "sale por el sitio mas cercano");
        assertEquals(at(11), closed.unit(1).tile(), "los exploradores se quedan");
        assertSame(state, state.parley(Parley.OPEN_BORDERS, 1, 0, MAP), "ya estaba abierta");
    }

    @Test
    void warStartsAndEndsWithEverybodyAtHome() {
        GameState state = state(open(), List.of(unit(0, UnitType.MILITIA, 0, at(9))), town(1, TOWN));
        GameState war = state.parley(Parley.DECLARE_WAR, 0, 1, MAP);
        assertNull(war.territoryOf(war.unit(0).tile()), "nadie declara la guerra con las tropas ya dentro");
        GameState invaded = state(met().declaring(0, 1, 1), List.of(unit(0, UnitType.MILITIA, 0, at(9))), town(1, TOWN));
        GameState asked = after(invaded, 5).parley(Parley.OFFER_PEACE, 0, 1, MAP);
        assertEquals(at(9), asked.unit(0).tile());
        GameState signed = asked.parley(Parley.OFFER_PEACE, 1, 0, MAP);
        assertFalse(signed.atWar(0, 1));
        assertNull(signed.territoryOf(signed.unit(0).tile()));
    }

    private static GameState after(GameState state, int turns) {
        for (int i = 0; i < turns; i++) {
            state = state.endTurn(SETUP, MAP);
        }
        return state;
    }

    // --- Las maquinas ---

    @Test
    void aBotAnswersAnOfferAtOnce() {
        Diplomacy asked = met().declaring(0, 1, 1).asking(0, 1, 30);
        List<Unit> units = List.of(unit(0, UnitType.MILITIA, 0, at(4)), unit(1, UnitType.MILITIA, 1, at(9)));
        GameState state = new GameState(30, units, List.of(town(0, at(2)), town(1, TOWN)), 100, List.of(Research.NONE, Research.NONE, Research.NONE)).with(asked);
        List<Deed> answer = Bot.answer(match(state), 1);
        assertFalse(answer.isEmpty());
        GameState answered = answer.getLast().after().state();
        assertFalse(answered.diplomacy().between(0, 1).isAsking(0), "que si o que no, pero contesta");
        assertFalse(answered.atWar(0, 1), "tras treinta turnos de guerra parejos, que si");
    }

    @Test
    void aBotOpensItsBordersToWhoOpensThem() {
        List<Unit> units = List.of(unit(0, UnitType.MILITIA, 0, at(4)), unit(1, UnitType.MILITIA, 1, at(9)));
        GameState state = state(met().opening(0, 1, true), units, town(0, at(2)), town(1, TOWN));
        GameState answered = Bot.answer(match(state), 1).getLast().after().state();
        assertTrue(answered.diplomacy().between(0, 1).stand(1).opens());
    }

    @Test
    void botsAtPeaceNeverHitEachOther() {
        Board board = Board.of(new GameSetup(World.OVERWORLD, MapSize.TINY, MapShape.PANGAEA, 7, SETUP.players(), Skill.RUTHLESS, false, false));
        Match match = Match.start(board);
        for (int turn = 0; turn < 40; turn++) {
            for (int player = 0; player < 3; player++) {
                for (Deed deed : Bot.play(match, player)) {
                    if (deed.strike() != null) {
                        GameState before = deed.before().state();
                        City city = before.cityAt(deed.strike().target());
                        Unit victim = before.unitAt(deed.strike().target());
                        assertTrue(before.atWar(player, city != null ? city.owner() : victim.owner()) || victim != null && victim.type() == UnitType.CLERIC, "turno " + turn);
                    }
                    match = deed.after();
                }
            }
            match = match.endTurn().match();
        }
    }
}
