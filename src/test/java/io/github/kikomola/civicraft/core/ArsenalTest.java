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
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

/** Los disparos de las ciudades y las tres tropas a distancia que tienen todos. */
class ArsenalTest {
    private static final HexGrid GRID = new HexGrid(24, 11);
    private static final GameSetup SETUP = new GameSetup(MapSize.TINY, MapShape.PANGAEA, 0, List.of(Faction.SIROCCO, Faction.BLIZZARD));
    private static final int HOME = at(8);
    private static final int CAMP = at(9);
    private static final BoardMap MAP = map();
    private static final Research ARCHERS = Research.knowing(List.of(Technology.ARCHERY));

    private static int at(int col) {
        return GRID.index(col, 5);
    }

    private static BoardMap map() {
        Tile[] tiles = new Tile[GRID.tileCount()];
        Arrays.fill(tiles, new Tile(Terrain.GRASSLAND, Relief.FLAT, Feature.NONE));
        return new BoardMap(GRID, tiles, 0);
    }

    private static City city(int walls, Map<Project, Integer> built) {
        return new City(0, 0, HOME, 3, 0, GRID.within(HOME, 1), new Industry(List.of(), built, Map.of()), 0, City.MAX_HEALTH, walls);
    }

    private static final Map<Project, Integer> FORT = Map.of(Project.WALLS, HOME, Project.CAMP, CAMP, Project.BARRACKS, CAMP);

    private static Match match(Research research, City city, Unit... units) {
        GameState state = new GameState(1, List.of(units), city == null ? List.of() : List.of(city), 100, List.of(research, Research.NONE), List.of(), List.of(0, 0),
                List.of(), List.of(), Fog.CLEAR);
        return Match.resume(new Board(SETUP, MAP, new TerrainShape(MAP)), state, List.of(), null);
    }

    private static Unit unit(int id, UnitType type, int owner, int tile) {
        return new Unit(id, type, owner, tile, type.movement);
    }

    // --- Disparos ---

    @Test
    void theWallAndTheBarracksShootOnceEach() {
        Match match = match(ARCHERS, city(100, FORT), unit(1, UnitType.MILITIA, 1, at(10)));
        Strike first = match.volley(HOME, at(10), 0);
        assertTrue(first.isVolley());
        assertEquals(0, first.taken());
        assertEquals(HOME, first.from(), "a igual fuerza, la primera que hay");
        Match once = match.fire(HOME, at(10), 0);
        assertEquals(Unit.MAX_HEALTH - first.dealt(), once.state().unit(1).health());
        assertEquals(CAMP, once.volley(HOME, at(10), 0).from());
        Match twice = once.fire(HOME, at(10), 0);
        assertNull(twice.volley(HOME, at(10), 0));
        assertSame(twice, twice.fire(HOME, at(10), 0));
        assertEquals(List.of(), twice.state().endTurn(SETUP, MAP).cityAt(HOME).fired());
    }

    @Test
    void theyReachTwoTilesFromWhereTheyAre() {
        Match match = match(ARCHERS, city(100, FORT), unit(1, UnitType.MILITIA, 1, at(11)), unit(2, UnitType.MILITIA, 1, at(6)), unit(3, UnitType.MILITIA, 1, at(5)));
        assertEquals(CAMP, match.volley(HOME, at(11), 0).from(), "al este solo llega el cuartel");
        assertEquals(HOME, match.volley(HOME, at(6), 0).from());
        assertNull(match.volley(HOME, at(5), 0));
        assertEquals(Set.of(at(11), at(6)), match.view(0).volleys(match.state().cityAt(HOME), SETUP, MAP).keySet());
    }

    @Test
    void theyNeedToKnowHowAndSomewhereToShootFrom() {
        Unit rival = unit(1, UnitType.MILITIA, 1, at(9));
        assertNull(match(Research.NONE, city(100, FORT), rival).volley(HOME, at(9), 0));
        assertNull(match(ARCHERS, city(0, Map.of(Project.WALLS, HOME)), rival).volley(HOME, at(9), 0), "la muralla ha caido");
        assertNull(match(ARCHERS, city(0, Map.of(Project.CAMP, CAMP)), rival).volley(HOME, at(9), 0), "un campamento sin cuartel no basta");
        assertNull(match(ARCHERS, city(100, FORT), rival).volley(HOME, at(9), 1), "no es suya");
    }

    @Test
    void civiliansAreSpared() {
        Match match = match(ARCHERS, city(100, FORT), unit(1, UnitType.SETTLER, 1, at(10)), unit(2, UnitType.CLERIC, 1, at(9)), unit(3, UnitType.MILITIA, 0, at(7)));
        assertEquals(Map.of(), match.view(0).volleys(match.state().cityAt(HOME), SETUP, MAP));
    }

    @Test
    void betterWallsShootHarder() {
        Unit rival = unit(1, UnitType.MILITIA, 1, at(7));
        int simple = match(ARCHERS, city(100, Map.of(Project.WALLS, HOME)), rival).volley(HOME, at(7), 0).dealt();
        int obsidian = match(ARCHERS, city(100, Map.of(Project.WALLS, HOME, Project.REINFORCED_WALLS, HOME, Project.OBSIDIAN_WALLS, HOME)), rival).volley(HOME, at(7), 0).dealt();
        Research smiths = Research.knowing(List.of(Technology.ARMOR));
        int armored = match(smiths, city(100, Map.of(Project.WALLS, HOME)), rival).volley(HOME, at(7), 0).dealt();
        assertTrue(simple < armored && armored < obsidian, simple + " " + armored + " " + obsidian);
    }

    @Test
    void killingWithAVolleyIsAVictoryLikeAnyOther() {
        Match match = match(ARCHERS, city(100, FORT), unit(1, UnitType.MILITIA, 1, at(9)).hurt(95));
        Match after = match.fire(HOME, at(9), 0);
        assertNull(after.state().unit(1));
        Assault assault = match.assault(match.volley(HOME, at(9), 0), 1);
        assertNotNull(assault);
        assertNull(assault.attacker());
        assertEquals(List.of(HOME), assault.approach());
    }

    @Test
    void theBotsShootWhoComesClose() {
        Match match = match(ARCHERS, city(100, FORT), unit(1, UnitType.MILITIA, 1, at(9)), unit(2, UnitType.MILITIA, 0, HOME));
        List<Deed> deeds = Bot.play(match, 0);
        assertTrue(deeds.stream().anyMatch(deed -> deed.strike() != null && deed.strike().isVolley()));
    }

    // --- Tropas ---

    @Test
    void witchesPoisonFromAfar() {
        Match match = match(Research.NONE, null, unit(1, UnitType.WITCH, 0, at(8)), unit(2, UnitType.MILITIA, 1, at(10)));
        Match after = match.attack(1, at(10), 0);
        assertEquals(at(8), after.state().unit(1).tile());
        assertEquals(Unit.MAX_HEALTH, after.state().unit(1).health());
        assertEquals(Unit.POISON_TURNS, after.state().unit(2).poison());
    }

    @Test
    void breezesBlowTheirTargetAway() {
        Match match = match(Research.NONE, null, unit(1, UnitType.BREEZE, 0, at(8)), unit(2, UnitType.IRON_GOLEM, 1, at(10)));
        Match after = match.attack(1, at(10), 0);
        assertEquals(at(11), after.state().unit(2).tile());
        assertEquals(3, GRID.distance(at(8), at(11)));
    }

    @Test
    void fangsReachWhoIsBehind() {
        Unit evoker = unit(1, UnitType.EVOKER, 0, at(8));
        Unit front = unit(2, UnitType.IRON_GOLEM, 1, at(10));
        Match match = match(Research.NONE, null, evoker, front, unit(3, UnitType.MILITIA, 1, at(11)));
        Strike strike = match.view(0).strike(evoker, at(10), SETUP, MAP);
        assertEquals(at(11), strike.behind());
        assertTrue(strike.splash() > strike.dealt(), "la milicia aguanta menos que el golem");
        GameState after = match.attack(1, at(10), 0).state();
        assertEquals(Unit.MAX_HEALTH - strike.dealt(), after.unit(2).health());
        assertEquals(Unit.MAX_HEALTH - strike.splash(), after.unit(3).health());
        Match friends = match(Research.NONE, null, evoker, front, unit(3, UnitType.MILITIA, 0, at(11)));
        assertEquals(-1, friends.view(0).strike(evoker, at(10), SETUP, MAP).behind(), "a los suyos los respeta");
    }

    // --- Chispas ---

    @Test
    void winningAFightTeachesArchery() {
        Unit weak = unit(2, UnitType.MILITIA, 1, at(9)).hurt(95);
        Match even = match(Research.NONE, null, unit(1, UnitType.MILITIA, 0, at(8)), weak).attack(1, at(9), 0);
        assertTrue(even.state().research(0).isSparked(Technology.ARCHERY));
        assertFalse(even.state().research(0).isSparked(Technology.TRIAL_CHAMBERS));
        Match upset = match(Research.NONE, null, unit(1, UnitType.MILITIA, 0, at(8)), unit(2, UnitType.IRON_GOLEM, 1, at(9)).hurt(99)).attack(1, at(9), 0);
        assertTrue(upset.state().research(0).isSparked(Technology.TRIAL_CHAMBERS));
    }

    @Test
    void soDoesHoldingTheLine() {
        Match match = match(Research.NONE, null, unit(1, UnitType.MILITIA, 0, at(8)).hurt(95), unit(2, UnitType.IRON_GOLEM, 1, at(9)));
        Match after = match.attack(1, at(9), 0);
        assertNull(after.state().unit(1));
        assertTrue(after.state().research(1).isSparked(Technology.ARCHERY));
        assertFalse(after.state().research(0).isSparked(Technology.ARCHERY));
    }

    @Test
    void theMonstersLearnNothing() {
        List<Unit> units = new ArrayList<>(List.of(unit(1, UnitType.ZOMBIE, Barbarians.OWNER, at(8)), unit(2, UnitType.MILITIA, 0, at(9)).hurt(99)));
        Match after = match(Research.NONE, null, units.toArray(Unit[]::new)).attack(1, at(9), Barbarians.OWNER);
        assertNull(after.state().unit(2));
        assertEquals(2, after.state().research().size());
    }
}
