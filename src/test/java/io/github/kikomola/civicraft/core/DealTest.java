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

class DealTest {
    private static final HexGrid GRID = new HexGrid(40, 11);
    private static final GameSetup SETUP = new GameSetup(World.OVERWORLD, MapSize.TINY, MapShape.PANGAEA, 0,
            List.of(Faction.SIROCCO, Faction.TAIGA, Faction.MEADOW), Skill.RUTHLESS, false, false);
    private static final int HOME = at(3);
    private static final int TOWN = at(15);
    private static final int COLONY = at(20);
    private static final int THIRD = at(30);
    private static final int MINE = GRID.neighbor(HOME, 0);
    private static final BoardMap MAP = map();

    private static int at(int col) {
        return GRID.index(col, 5);
    }

    private static BoardMap map() {
        Tile[] tiles = new Tile[GRID.tileCount()];
        Arrays.fill(tiles, new Tile(Terrain.GRASSLAND, Relief.FLAT, Feature.NONE));
        tiles[MINE] = new Tile(Terrain.GRASSLAND, Relief.HILLS, Feature.NONE, Resource.IRON);
        return new BoardMap(GRID, tiles, 0);
    }

    private static City town(int owner, int tile) {
        return new City(owner, 0, tile, 5, 0, new ArrayList<>(GRID.within(tile, 1)));
    }

    private static Diplomacy met() {
        return Diplomacy.PEACE.meeting(0, 1, 1).meeting(0, 2, 1).meeting(1, 2, 1);
    }

    /** El 0 tiene una mina de hierro, el 1 dos ciudades, y cada uno 200 esmeraldas. Todos saben pactarlo todo. */
    private static Match match(int turn, Diplomacy diplomacy, Unit... units) {
        Culture wise = Culture.knowing(Arrays.stream(Article.Kind.values()).map(kind -> kind.idea).toList());
        City mining = town(0, HOME).with(new Improvement(MINE, Improvement.Kind.MINE, false));
        GameState state = new GameState(turn, List.of(units), List.of(mining, town(1, TOWN), town(1, COLONY), town(2, THIRD)), 100,
                List.of(Research.NONE, Research.NONE, Research.NONE), List.of(wise, wise, wise), List.of(200, 200, 200), List.of(), List.of(), Fog.CLEAR).with(diplomacy);
        return Match.resume(new Board(SETUP, MAP, new TerrainShape(MAP)), state, List.of(), null);
    }

    private static Article emeralds(int amount) {
        return new Article(Article.Kind.EMERALDS, amount);
    }

    private static Article any(Article.Kind kind, int value) {
        return new Article(kind, value);
    }

    private static Deal deal(List<Article> gives, List<Article> asks) {
        return new Deal(0, 1, 0, gives, asks);
    }

    private static Match signed(Match match, List<Article> gives, List<Article> asks) {
        Match offered = match.offer(deal(gives, asks));
        assertNotNull(offered.state().diplomacy().between(0, 1).trade().offer(), "la propuesta queda sobre la mesa");
        return offered.parley(Parley.ACCEPT_DEAL, 1, 0);
    }

    // --- Proponer y firmar ---

    @Test
    void anOfferWaitsForAnAnswer() {
        Match offered = match(20, met()).offer(deal(List.of(emeralds(50)), List.of(any(Article.Kind.MAPS, 0))));
        assertEquals(200, offered.state().emeraldsOf(0), "aun no ha cambiado nada de manos");
        assertSame(offered, offered.parley(Parley.ACCEPT_DEAL, 0, 1), "nadie firma por el otro");
        Match refused = offered.parley(Parley.REFUSE_DEAL, 1, 0);
        assertNull(refused.state().diplomacy().between(0, 1).trade().offer());
        assertEquals(20, refused.state().diplomacy().between(0, 1).stand(1).refused());
        Match withdrawn = offered.parley(Parley.REFUSE_DEAL, 0, 1);
        assertNull(withdrawn.state().diplomacy().between(0, 1).trade().offer());
        assertEquals(0, withdrawn.state().diplomacy().between(0, 1).stand(0).refused());
        assertNotNull(offered.state().diplomacy().refreshed(22).between(0, 1).trade().offer());
        assertNull(offered.state().diplomacy().refreshed(23).between(0, 1).trade().offer(), "a los 3 turnos caduca");
        assertNull(offered.view(2).diplomacy().between(0, 1).trade().offer(), "los demas no se enteran");
    }

    @Test
    void proposingTheSameIsSaying() {
        Match offered = match(20, met()).offer(deal(List.of(emeralds(50)), List.of()));
        Match agreed = offered.offer(new Deal(1, 0, 0, List.of(), List.of(emeralds(50))));
        assertEquals(150, agreed.state().emeraldsOf(0));
        assertEquals(250, agreed.state().emeraldsOf(1));
        Match counter = offered.offer(new Deal(1, 0, 0, List.of(), List.of(emeralds(60))));
        assertEquals(1, counter.state().diplomacy().between(0, 1).trade().offer().from(), "si no es lo mismo, es otra propuesta");
    }

    @Test
    void someThingsCannotBeOffered() {
        Match match = match(20, met());
        for (List<Article> gives : List.of(List.of(emeralds(201)), List.of(emeralds(0)), List.of(emeralds(-5)), List.of(emeralds(5), emeralds(6)),
                List.of(any(Article.Kind.TRIBUTE, Deal.MAX_TRIBUTE + 1)), List.of(any(Article.Kind.CITY, HOME)), List.of(any(Article.Kind.CITY, TOWN)),
                List.of(any(Article.Kind.WAR, 2)), List.of(Article.resource(Resource.SCULK)), List.of(any(Article.Kind.RESOURCE, 999)), List.<Article>of())) {
            assertSame(match, match.offer(deal(gives, List.of())), gives.toString());
        }
        assertSame(match, match.offer(deal(List.of(), List.of(any(Article.Kind.CITY, TOWN)))), "las capitales no se tocan");
        GameState ignorant = new GameState(20, List.of(), match.state().cities(), 100, List.of(), List.of(), List.of(200, 200, 200), List.of(), List.of(), Fog.CLEAR).with(met());
        assertSame(ignorant, ignorant.offered(deal(List.of(emeralds(5)), List.of()), MAP), "hay que saber pactarlo");
        assertSame(Diplomacy.TOTAL_WAR, match.state().with(Diplomacy.TOTAL_WAR).offered(deal(List.of(emeralds(5)), List.of()), MAP).diplomacy());
    }

    // --- Lo que se da ---

    @Test
    void tributeIsPaidEachTurnForFifteen() {
        Match match = signed(match(20, met()), List.of(any(Article.Kind.TRIBUTE, 4)), List.of());
        GameState state = match.state();
        assertEquals(-4, state.budget(0, Faction.SIROCCO, MAP).pacts());
        assertEquals(4, state.budget(1, Faction.TAIGA, MAP).pacts());
        int plain = match(20, met()).state().endTurn(SETUP, MAP).emeraldsOf(0);
        assertEquals(plain - 4, state.endTurn(SETUP, MAP).emeraldsOf(0));
        for (int i = 0; i < Deal.TERM; i++) {
            state = state.endTurn(SETUP, MAP);
        }
        assertEquals(1, state.diplomacy().between(0, 1).trade().pacts().size());
        assertTrue(state.endTurn(SETUP, MAP).diplomacy().between(0, 1).trade().pacts().isEmpty());
    }

    @Test
    void aSharedMineCountsForTheOther() {
        Match match = match(20, met());
        assertEquals(1, match.state().sources(0, Resource.IRON, MAP));
        GameState state = signed(match, List.of(Article.resource(Resource.IRON)), List.of(emeralds(40))).state();
        assertEquals(0, state.sources(0, Resource.IRON, MAP));
        assertEquals(1, state.sources(1, Resource.IRON, MAP));
        assertEquals(1, state.mines(0, Resource.IRON, MAP));
        assertFalse(state.canGive(0, 2, Article.resource(Resource.IRON), MAP), "no se puede dar dos veces");
        assertFalse(state.canGive(1, 2, Article.resource(Resource.IRON), MAP), "ni revender");
        City razed = state.cityAt(HOME).with(new Improvement(MINE, Improvement.Kind.MINE, true));
        GameState pillaged = new GameState(20, List.of(), List.of(razed, state.cityAt(TOWN), state.cityAt(COLONY), state.cityAt(THIRD)), 100, state.research(), state.cultures(),
                state.emeralds(), List.of(), List.of(), Fog.CLEAR).with(state.diplomacy());
        assertEquals(0, pillaged.endTurn(SETUP, MAP).sources(1, Resource.IRON, MAP), "sin mina no hay hierro que mandar");
    }

    @Test
    void mapsShowWhatTheOtherHasExplored() {
        Match match = match(20, met());
        assertFalse(match.knowledge().get(0).explored().get(THIRD));
        Match shown = signed(match, List.of(emeralds(10)), List.of(any(Article.Kind.MAPS, 0)));
        assertTrue(shown.knowledge().get(0).explored().get(COLONY));
        assertNotNull(shown.view(0).cityAt(COLONY));
        assertFalse(shown.sees(0, COLONY), "saber donde esta no es verla");
        assertFalse(shown.knowledge().get(1).explored().get(HOME), "el otro no ha pedido los suyos");
    }

    @Test
    void aPromisedBorderStaysOpen() {
        GameState state = signed(match(20, met()), List.of(any(Article.Kind.BORDERS, 0)), List.of()).state();
        assertFalse(state.diplomacy().closes(0, 1));
        assertTrue(state.diplomacy().closes(1, 0));
        assertFalse(state.parley(Parley.CLOSE_BORDERS, 0, 1, MAP).diplomacy().closes(0, 1), "se ha comprometido");
        assertTrue(state.diplomacy().refreshed(36).closes(0, 1), "al acabar el trato se cierra");
    }

    @Test
    void aCityChangesHandsWithoutAFight() {
        Match match = signed(match(20, met()), List.of(emeralds(100)), List.of(any(Article.Kind.CITY, COLONY)));
        City city = match.state().cityAt(COLONY);
        assertEquals(0, city.owner());
        assertEquals(1, city.founder());
        assertEquals(5, city.population());
        assertEquals(City.MAX_HEALTH, city.health());
        assertEquals(0, match.state().diplomacy().between(0, 1).stand(1).grudge(), "se la ha dado el");
    }

    @Test
    void anAllyCanBeHired() {
        Diplomacy war = met().declaring(0, 2, 10);
        GameState state = signed(match(20, war), List.of(emeralds(150)), List.of(any(Article.Kind.WAR, 2))).state();
        assertTrue(state.diplomacy().atWar(1, 2));
        assertEquals(1, state.diplomacy().between(1, 2).aggressor());
        assertEquals(50, state.diplomacy().between(1, 2).stand(2).grudge(), "quien la declara carga con ella");
        assertEquals(50, state.emeraldsOf(0));
    }

    // --- Guerra ---

    @Test
    void aTreatyAlsoMakesPeace() {
        Diplomacy war = met().declaring(0, 1, 16);
        Match early = match(20, war);
        assertSame(early, early.offer(deal(List.of(emeralds(50)), List.of())), "aun es pronto");
        Match match = match(21, war);
        GameState state = signed(match, List.of(emeralds(50)), List.of(any(Article.Kind.CITY, COLONY))).state();
        assertFalse(state.diplomacy().atWar(0, 1));
        assertEquals(Relation.TRUCE, state.diplomacy().between(0, 1).truceLeft(21));
        assertEquals(0, state.cityAt(COLONY).owner());
        assertFalse(signed(match, List.of(), List.of()).state().diplomacy().atWar(0, 1), "un trato vacio es la paz sin mas");
    }

    @Test
    void breakingADealByWarIsHeldAgainstYou() {
        GameState state = signed(match(20, met()), List.of(), List.of(any(Article.Kind.TRIBUTE, 3))).state();
        GameState war = state.parley(Parley.DECLARE_WAR, 0, 1, MAP);
        assertEquals(50 + GameState.DEAL_BROKEN, war.diplomacy().between(0, 1).stand(1).grudge());
        assertTrue(war.diplomacy().between(0, 1).trade().pacts().isEmpty());
    }

    // --- Lo que opinan ---

    @Test
    void giftsWinFriendsForAWhile() {
        Match match = signed(match(20, met()), List.of(emeralds(100)), List.of());
        assertEquals(10, match.state().diplomacy().between(0, 1).stand(1).favor());
        assertEquals(0, match.state().diplomacy().between(0, 1).stand(0).favor());
        assertTrue(match.opinion(1, 0).reasons().contains(new Opinion.Reason(Opinion.Motive.GIFTS, 10)));
        assertEquals(9, match.state().diplomacy().refreshed(21).refreshed(22).between(0, 1).stand(1).favor());
        Match fair = signed(match(20, met()), List.of(emeralds(40)), List.of(any(Article.Kind.MAPS, 0)));
        assertEquals(2, fair.state().diplomacy().between(0, 1).stand(1).favor(), "solo cuenta lo que sale ganando");
    }

    @Test
    void theCartographerLikesWhoTradesWithHer() {
        Match match = signed(match(50, met()), List.of(emeralds(40)), List.of(any(Article.Kind.BORDERS, 0)));
        assertTrue(match.opinion(0, 1).reasons().stream().anyMatch(reason -> reason.motive() == Opinion.Motive.LIKES));
        assertTrue(match.opinion(0, 2).reasons().stream().anyMatch(reason -> reason.motive() == Opinion.Motive.DISLIKES), "y no a quien no trata con nadie");
        assertTrue(match(20, met()).opinion(0, 2).reasons().stream().noneMatch(reason -> reason.motive() == Opinion.Motive.DISLIKES), "al principio lo entiende");
    }

    // --- La maquina ---

    @Test
    void theComputerTakesGiftsAndRefusesRobbery() {
        Match match = match(20, met());
        assertEquals(Verdict.Answer.YES, match.considered(deal(List.of(emeralds(10)), List.of()), false, false).answer());
        Verdict robbery = match.considered(deal(List.of(), List.of(emeralds(100))), false, false);
        assertEquals(Verdict.Answer.NO, robbery.answer());
        assertTrue(robbery.balance() <= -100);
        assertEquals(Verdict.Answer.IMPOSSIBLE, match.considered(deal(List.of(emeralds(500)), List.of()), false, false).answer());
        assertEquals(Verdict.Answer.PERSON, match.considered(deal(List.of(), List.of(emeralds(100))), true, false).answer());
    }

    @Test
    void theComputerSaysWhatWouldBeFair() {
        Match match = match(20, met());
        Verdict fair = match.considered(deal(List.of(), List.of(any(Article.Kind.BORDERS, 0))), false, true);
        assertEquals(Verdict.Answer.YES, fair.answer());
        int price = fair.deal().gives().getFirst().value();
        assertTrue(price > 0 && price < 60, "precio " + price);
        assertEquals(Verdict.Answer.NO, match.considered(deal(List.of(emeralds(price - 1)), List.of(any(Article.Kind.BORDERS, 0))), false, false).answer(), "ni una de mas");
        Verdict sale = match.considered(deal(List.of(Article.resource(Resource.IRON)), List.of()), false, true);
        assertEquals(Article.Kind.EMERALDS, sale.deal().asks().getFirst().kind(), "tambien paga por lo que le ofrecen");
        assertEquals(Verdict.Answer.YES, sale.answer());
    }

    @Test
    void theComputerAnswersOffersInItsTurn() {
        Match offered = match(20, met()).offer(deal(List.of(emeralds(30)), List.of()));
        assertEquals(230, Bot.answer(offered, 1).getLast().after().state().emeraldsOf(1));
        Match rude = match(20, met()).offer(deal(List.of(), List.of(emeralds(30))));
        assertEquals(20, Bot.answer(rude, 1).getFirst().after().state().diplomacy().between(0, 1).stand(1).refused());
    }
}
