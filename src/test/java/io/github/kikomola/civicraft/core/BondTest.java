package io.github.kikomola.civicraft.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

class BondTest {
    private static final HexGrid GRID = new HexGrid(48, 11);
    private static final GameSetup SETUP = new GameSetup(World.OVERWORLD, MapSize.SMALL, MapShape.PANGAEA, 0,
            List.of(Faction.TAIGA, Faction.MEADOW, Faction.SAVANNA, Faction.SIROCCO), Skill.RUTHLESS, false, false);
    private static final BoardMap MAP = map();
    private static final int[] HOMES = {at(3), at(15), at(27), at(39)};

    private static int at(int col) {
        return GRID.index(col, 5);
    }

    private static BoardMap map() {
        Tile[] tiles = new Tile[GRID.tileCount()];
        Arrays.fill(tiles, new Tile(Terrain.GRASSLAND, Relief.FLAT, Feature.NONE));
        return new BoardMap(GRID, tiles, 0);
    }

    private static City town(int owner) {
        return new City(owner, 0, HOMES[owner], 5, 0, new ArrayList<>(GRID.within(HOMES[owner], 1)));
    }

    private static Diplomacy met() {
        Diplomacy diplomacy = Diplomacy.PEACE;
        for (int one = 0; one < 4; one++) {
            for (int other = one + 1; other < 4; other++) {
                diplomacy = diplomacy.meeting(one, other, 1);
            }
        }
        return diplomacy;
    }

    private static Match match(int turn, Diplomacy diplomacy, Unit... units) {
        Culture wise = Culture.knowing(List.of(Idea.BARTER, Idea.FIRST_GOVERNMENTS, Idea.NOBILITY));
        GameState state = new GameState(turn, List.of(units), List.of(town(0), town(1), town(2), town(3)), 100,
                List.of(Research.NONE, Research.NONE, Research.NONE, Research.NONE), List.of(wise, wise, wise, wise), List.of(200, 200, 200, 200), List.of(), List.of(), Fog.CLEAR)
                .with(diplomacy);
        return Match.resume(new Board(SETUP, MAP, new TerrainShape(MAP)), state, List.of(), null);
    }

    private static Deal union(int from, int to, Bond.Kind kind) {
        return new Deal(from, to, 0, List.of(Article.bond(kind)), List.of());
    }

    private static Match bonded(Match match, int from, int to, Bond.Kind... kinds) {
        for (Bond.Kind kind : kinds) {
            match = match.offer(union(from, to, kind)).parley(Parley.ACCEPT_DEAL, to, from);
        }
        return match;
    }

    private static Match allied(Match match, int one, int other, Bond.Kind kind) {
        Match next = bonded(match, one, other, Bond.Kind.FRIENDSHIP, kind);
        assertEquals(kind, next.state().diplomacy().between(one, other).bond().kind());
        return next;
    }

    private static Bond bond(Match match) {
        return match.state().diplomacy().between(0, 1).bond();
    }

    // --- Amistad ---

    @Test
    void friendsNeitherAttackNorDenounceEachOther() {
        Match match = bonded(match(20, met()), 0, 1, Bond.Kind.FRIENDSHIP);
        assertEquals(new Bond(Bond.Kind.FRIENDSHIP, 35), bond(match));
        assertEquals(Relation.Problem.FRIENDS, match.state().diplomacy().warProblem(0, 1, 20));
        assertSame(match, match.parley(Parley.DECLARE_WAR, 0, 1));
        assertSame(match, match.parley(Parley.DENOUNCE, 1, 0));
        assertTrue(match.state().diplomacy().closes(0, 1), "ser amigos no abre la frontera");
        assertEquals(bond(match), match.view(2).diplomacy().between(0, 1).bond(), "lo sabe todo el mundo");
        assertTrue(match.opinion(1, 0).reasons().stream().anyMatch(reason -> reason.motive() == Opinion.Motive.FRIENDS));
    }

    @Test
    void aGrudgeOrADenunciationGetsInTheWay() {
        Match angry = match(20, met().wronging(0, 1, Bond.GRUDGE));
        assertSame(angry, angry.offer(union(0, 1, Bond.Kind.FRIENDSHIP)));
        Match denounced = match(20, met().denouncing(1, 0, 18));
        assertSame(denounced, denounced.offer(union(0, 1, Bond.Kind.FRIENDSHIP)));
        Match war = match(30, met().declaring(0, 1, 10));
        assertSame(war, war.offer(union(0, 1, Bond.Kind.FRIENDSHIP)));
    }

    @Test
    void askingForItIsTheSameAsOfferingIt() {
        Match offered = match(20, met()).offer(new Deal(0, 1, 0, List.of(), List.of(Article.bond(Bond.Kind.FRIENDSHIP))));
        assertEquals(Bond.Kind.FRIENDSHIP, offered.state().diplomacy().between(0, 1).trade().offer().bond());
        assertEquals(Bond.Kind.FRIENDSHIP, bond(offered.offer(union(1, 0, Bond.Kind.FRIENDSHIP))).kind(), "si los dos proponen lo mismo, esta hecho");
    }

    @Test
    void friendshipFadesUnlessItIsRenewed() {
        Diplomacy friends = bonded(match(20, met()), 0, 1, Bond.Kind.FRIENDSHIP).state().diplomacy();
        assertFalse(friends.canBond(0, 1, Bond.Kind.FRIENDSHIP, 29));
        assertTrue(friends.canBond(0, 1, Bond.Kind.FRIENDSHIP, 30));
        assertEquals(35, friends.refreshed(35).between(0, 1).bond().until());
        assertNull(friends.refreshed(36).between(0, 1).bond());
    }

    // --- Alianzas ---

    @Test
    void onlyFriendsBecomeAllies() {
        Match strangers = match(20, met());
        assertSame(strangers, strangers.offer(union(0, 1, Bond.Kind.SCIENCE)));
        Match match = allied(strangers, 0, 1, Bond.Kind.SCIENCE);
        assertEquals(40, bond(match).until());
        assertEquals(Bond.Kind.FRIENDSHIP, match.state().diplomacy().refreshed(41).between(0, 1).bond().kind(), "despues siguen siendo amigos");
        Match other = bonded(match, 0, 2, Bond.Kind.FRIENDSHIP);
        assertSame(other, other.offer(union(0, 2, Bond.Kind.SCIENCE)), "solo una de cada");
        assertEquals(Bond.Kind.TRADE, bonded(other, 0, 2, Bond.Kind.TRADE).state().diplomacy().between(0, 2).bond().kind());
    }

    @Test
    void alliesShareSightAndRoads() {
        Match match = match(20, met());
        assertFalse(match.sees(0, HOMES[1]));
        Match allied = allied(match, 0, 1, Bond.Kind.FAITH);
        assertTrue(allied.sees(0, HOMES[1]));
        assertTrue(allied.sees(1, HOMES[0]));
        assertFalse(allied.sees(0, HOMES[2]));
        assertFalse(allied.state().diplomacy().closes(1, 0));
        assertFalse(allied.parley(Parley.CLOSE_BORDERS, 1, 0).state().diplomacy().closes(1, 0));
        Match parted = allied.parley(Parley.PART, 0, 1);
        assertFalse(parted.sees(0, HOMES[1]));
        assertTrue(parted.state().diplomacy().closes(1, 0));
    }

    @Test
    void eachKindGivesSomethingElse() {
        Match alone = match(20, met());
        GameState scholars = allied(alone, 0, 1, Bond.Kind.SCIENCE).state();
        int science = alone.state().science(0, Faction.TAIGA, MAP);
        assertEquals(science + science * Bond.SCIENCE_BONUS / 100, scholars.science(0, Faction.TAIGA, MAP));
        GameState merchants = allied(alone, 0, 1, Bond.Kind.TRADE).state();
        assertEquals(alone.state().budget(1, Faction.MEADOW, MAP).income() + Bond.TRADE_BONUS, merchants.budget(1, Faction.MEADOW, MAP).income());
        assertEquals(alone.state().endTurn(SETUP, MAP).emeraldsOf(1) + Bond.TRADE_BONUS, merchants.endTurn(SETUP, MAP).emeraldsOf(1));
    }

    @Test
    void brothersInArmsFightBetterTogether() {
        Match allies = allied(match(20, met()), 0, 1, Bond.Kind.WAR);
        assertEquals(0, allies.state().comradeship(0, 2));
        GameState one = allies.state().with(allies.state().diplomacy().declaring(0, 2, 20));
        assertEquals(0, one.comradeship(0, 2), "cada uno en su guerra no vale");
        GameState both = one.with(one.diplomacy().declaring(1, 2, 20));
        assertEquals(Bond.WAR_BONUS, both.comradeship(0, 2));
        assertEquals(Bond.WAR_BONUS, both.comradeship(1, 2));
        assertEquals(0, both.comradeship(2, 0));
        assertEquals(0, both.comradeship(0, Barbarians.OWNER));
    }

    @Test
    void aSharedFaithIsNotPreachedAgainst() {
        Unit cleric = new Unit(1, UnitType.CLERIC, 0, HOMES[1] + 1, 1);
        Match match = match(20, met(), cleric);
        assertEquals(HOMES[1], match.state().audience(cleric, MAP).tile());
        GameState brethren = allied(match, 0, 1, Bond.Kind.FAITH).state();
        assertNull(brethren.audience(cleric, MAP));
        City home = brethren.cityAt(HOMES[1]);
        assertTrue(brethren.with(brethren.diplomacy().opening(1, 2, true)).isGuarded(home, 2), "ni con la frontera abierta");
    }

    // --- La guerra y las alianzas ---

    @Test
    void attackingOneMeansFightingBoth() {
        GameState state = allied(match(20, met()), 0, 1, Bond.Kind.TRADE).state().parley(Parley.DECLARE_WAR, 2, 1, MAP);
        assertTrue(state.atWar(2, 1));
        assertTrue(state.atWar(2, 0));
        assertEquals(-1, state.diplomacy().between(0, 2).aggressor(), "a esta no la ha declarado nadie");
        assertEquals(0, state.diplomacy().between(0, 2).stand(2).grudge());
        GameState own = allied(match(20, met()), 0, 1, Bond.Kind.TRADE).state().parley(Parley.DECLARE_WAR, 1, 2, MAP);
        assertFalse(own.atWar(0, 2), "solo para defenderse");
    }

    @Test
    void aFriendOfBothStaysOut() {
        Match match = bonded(allied(match(20, met()), 0, 1, Bond.Kind.TRADE), 0, 2, Bond.Kind.FRIENDSHIP);
        GameState state = match.state().parley(Parley.DECLARE_WAR, 2, 1, MAP);
        assertTrue(state.atWar(2, 1));
        assertFalse(state.atWar(2, 0));
    }

    @Test
    void troopsLeaveBeforeAWarStarts() {
        Match match = allied(match(20, met()), 0, 1, Bond.Kind.TRADE);
        Unit guest = new Unit(1, UnitType.MILITIA, 2, HOMES[0] + 1, 1);
        GameState state = match.state().with(match.state().diplomacy().opening(0, 2, true));
        GameState inside = new GameState(20, List.of(guest), state.cities(), 100, state.research(), state.cultures(), state.emeralds(), List.of(), List.of(), Fog.CLEAR).with(state.diplomacy());
        GameState war = inside.parley(Parley.DECLARE_WAR, 2, 1, MAP);
        assertTrue(GRID.distance(war.unit(1).tile(), HOMES[0]) > 1, "tambien de la tierra de quien acude");
    }

    @Test
    void walkingOutIsRemembered() {
        GameState state = allied(match(20, met()), 0, 1, Bond.Kind.TRADE).state().parley(Parley.PART, 0, 1, MAP);
        assertNull(state.diplomacy().between(0, 1).bond());
        assertEquals(Bond.BETRAYAL, state.diplomacy().between(0, 1).stand(1).grudge());
        assertEquals(Bond.BETRAYAL / 2, state.diplomacy().between(0, 2).stand(2).grudge());
        assertEquals(Relation.Problem.TRUCE, state.diplomacy().warProblem(0, 1, 20));
        assertNull(state.diplomacy().warProblem(0, 1, 20 + Bond.NOTICE));
        Diplomacy excused = allied(match(20, met()), 0, 1, Bond.Kind.TRADE).state().diplomacy().parting(0, 1, 20, true);
        assertEquals(0, excused.between(0, 1).stand(1).grudge());
        assertNull(excused.warProblem(0, 1, 20), "a quien va a ganar se le ataca ya");
    }

    // --- La maquina ---

    @Test
    void theComputerOnlyBefriendsWhoItLikes() {
        Match match = match(20, met());
        assertEquals(Verdict.Answer.NEVER, match.considered(union(0, 1, Bond.Kind.FRIENDSHIP), false, false).answer());
        Match gifted = match(60, met()).offer(new Deal(0, 1, 0, List.of(new Article(Article.Kind.EMERALDS, 200)), List.of())).parley(Parley.ACCEPT_DEAL, 1, 0);
        assertTrue(gifted.opinion(1, 0).total() >= Bond.Kind.FRIENDSHIP.trust, "opinion " + gifted.opinion(1, 0));
        assertEquals(Verdict.Answer.YES, gifted.considered(union(0, 1, Bond.Kind.FRIENDSHIP), false, false).answer());
    }
}
