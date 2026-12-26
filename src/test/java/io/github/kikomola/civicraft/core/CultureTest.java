package io.github.kikomola.civicraft.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.Map;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/** Las ideas, los gobiernos y las cartas. */
class CultureTest {
    private static final HexGrid GRID = new HexGrid(18, 12);
    private static final int HOME = GRID.index(5, 5);
    private static final int EAST = GRID.neighbor(HOME, 0);
    private static final int SOUTH_EAST = GRID.neighbor(HOME, 1);
    private static final int WEST = GRID.neighbor(HOME, 3);
    private static final int FAR = GRID.index(12, 5);
    private static final int CLOSE = GRID.neighbor(FAR, 0);
    /** Pradera, con un bosque al este de casa. */
    private static final BoardMap MAP = map();
    private static final GameSetup SETUP = new GameSetup(MapSize.TINY, MapShape.PANGAEA, 1, List.of(Faction.SIROCCO, Faction.SIROCCO));
    private static final List<Idea> ALL = List.of(Idea.values());
    private static final Research WISE = Research.knowing(List.of(Technology.values()));

    private static BoardMap map() {
        Tile[] tiles = new Tile[GRID.tileCount()];
        Arrays.fill(tiles, new Tile(Terrain.GRASSLAND, Relief.FLAT, Feature.NONE));
        tiles[EAST] = new Tile(Terrain.GRASSLAND, Relief.FLAT, Feature.FOREST);
        return new BoardMap(GRID, tiles, 0);
    }

    private static City city(int owner, int tile, int population, Map<Project, Integer> built, Improvement... improvements) {
        List<Integer> land = Stream.concat(Stream.of(tile), IntStream.range(0, HexGrid.DIRECTIONS).mapToObj(d -> GRID.neighbor(tile, d))).toList();
        return new City(owner, 0, tile, population, 0, land, new Industry(List.of(), built, Map.of()), owner, City.MAX_HEALTH, 0, List.of(improvements), 0, Faith.NONE);
    }

    private static Unit unit(int id, UnitType type, int owner, int tile) {
        return new Unit(id, type, owner, tile, type.movement);
    }

    private static GameState state(Culture culture, List<City> cities, Unit... units) {
        return new GameState(1, List.of(units), cities, 100, List.of(WISE, WISE), List.of(culture), List.of(100, 100), List.of(), List.of(), Fog.CLEAR);
    }

    /** Con todas las ideas, un gobierno que ya ha surtido efecto y estas cartas. */
    private static Culture ruled(Government government, Policy... policies) {
        Culture culture = new Culture(Culture.knowing(ALL).study(), government, List.of(), 0, false);
        for (Policy policy : policies) {
            assertTrue(culture.hasRoomFor(policy), policy + " no cabe");
            culture = culture.enacting(policy);
        }
        return culture;
    }

    private static Nation nation(Culture culture) {
        return new Nation(Faction.SIROCCO, WISE, culture, HOME, Set.of());
    }

    // --- El arbol ---

    @Test
    void theTreeCanBeClimbed() {
        for (Idea idea : Idea.values()) {
            assertTrue(idea.era() >= 1 && idea.era() <= Idea.ERAS && idea.row() >= 1 && idea.row() <= Idea.ROWS);
            assertEquals(idea.era() == 1, idea.requires().isEmpty());
            idea.requires().forEach(need -> assertTrue(need.era() < idea.era(), idea + " pide " + need));
            assertEquals(1, Stream.of(Idea.values()).filter(other -> other.era() == idea.era() && other.row() == idea.row()).count());
        }
        assertEquals(Idea.ERAS * Idea.ROWS, Idea.values().length);
        for (Project project : Project.values()) {
            assertFalse(Technology.of(project) != null && Idea.of(project) != null, project + " no puede pedir las dos cosas");
        }
    }

    @Test
    void culturePerTurnAdvancesThePlan() {
        GameState state = state(Culture.NONE, List.of(city(0, HOME, 4, Map.of(Project.JUKEBOX, HOME))));
        assertEquals(1 + 2 + 2, state.culture(0, Faction.SIROCCO, MAP));
        assertTrue(state.needsIdea(0));
        assertFalse(state.needsIdea(1), "sin ciudades no hay cultura");
        GameState planned = state.ponder(Idea.COLONIZATION, false, 0);
        assertEquals(List.of(Idea.BARTER, Idea.COLONIZATION), planned.culture(0).study().plan());
        assertSame(planned, planned.ponder(Idea.COLONIZATION, false, 0));
        GameState later = planned.endTurn(SETUP, MAP).endTurn(SETUP, MAP);
        assertTrue(later.culture(0).has(Idea.BARTER));
        assertTrue(later.culture(0).open(), "acaba de descubrir algo");
        assertFalse(later.endTurn(SETUP, MAP).culture(0).open());
    }

    @Test
    void ideasOpenBuildingsAndDistricts() {
        City home = city(0, HOME, 9, Map.of(Project.TEMPLE, HOME));
        GameState young = state(Culture.NONE, List.of(home));
        for (Project project : List.of(Project.JUKEBOX, Project.ARTS_PLAZA, Project.HOLY_SITE, Project.MONASTERY)) {
            assertEquals(ProjectProblem.MISSING_IDEA, young.problem(home, project, MAP));
        }
        GameState grown = state(Culture.knowing(ALL), List.of(home));
        assertNull(grown.problem(home, Project.JUKEBOX, MAP));
        assertNull(grown.problem(home, Project.HOLY_SITE, MAP));
        assertEquals(ProjectProblem.MISSING_DISTRICT, grown.problem(home, Project.MONASTERY, MAP));
    }

    @Test
    void buildingsAndDistrictsGiveCulture() {
        Nation nation = nation(Culture.NONE);
        int base = city(0, HOME, 4, Map.of()).culture(MAP, nation);
        assertEquals(3, base);
        assertEquals(base + 1 + 9, city(0, HOME, 4, Map.of(Project.ARTS_PLAZA, WEST, Project.JUKEBOX, HOME, Project.THEATER, WEST, Project.MUSEUM, WEST)).culture(MAP, nation));
        City farmer = city(0, HOME, 4, Map.of(), new Improvement(EAST, Improvement.Kind.FARM, false), new Improvement(WEST, Improvement.Kind.FARM, true));
        assertEquals(2, farmer.districtYield(Project.ARTS_PLAZA, SOUTH_EAST, MAP));
        assertEquals(1, farmer.districtYield(Project.ARTS_PLAZA, GRID.neighbor(HOME, 2), MAP), "la granja saqueada no cuenta");
        assertEquals(2, farmer.districtYield(Project.HOLY_SITE, SOUTH_EAST, MAP), "toca el bosque");
        City cleared = city(0, HOME, 4, Map.of(Project.CAMP, EAST));
        assertEquals(1, cleared.districtYield(Project.HOLY_SITE, SOUTH_EAST, MAP), "en una zona ya no hay arboles");
    }

    @Test
    void nobodySeesWhatOthersThink() {
        Match match = Match.resume(new Board(SETUP, MAP, new TerrainShape(MAP)),
                state(ruled(Government.MONARCHY), List.of(city(0, HOME, 1, Map.of()), city(1, FAR, 1, Map.of()))), List.of(), null);
        assertEquals(Government.MONARCHY, match.view(0).culture(0).government());
        assertEquals(Culture.NONE, match.view(1).culture(0));
    }

    // --- Gobiernos y cartas ---

    @Test
    void cardsNeedRoomOfTheirKind() {
        Culture tribe = Culture.knowing(ALL.stream().filter(idea -> idea != Idea.BUREAUCRACY && idea != Idea.LEGACY).toList());
        assertFalse(tribe.has(Idea.BUREAUCRACY));
        Culture one = tribe.enacting(Policy.DISCIPLINE);
        assertSame(one, one.enacting(Policy.CONSCRIPTION), "la tribu solo tiene un hueco de guerra");
        assertSame(one, one.enacting(Policy.DISCIPLINE));
        assertTrue(one.hasRoom());
        Culture two = one.enacting(Policy.TRADE_POSTS);
        assertFalse(two.hasRoom());
        assertSame(Culture.NONE, Culture.NONE.enacting(Policy.DISCIPLINE), "hay que haberla descubierto");
        Culture wild = new Culture(tribe.study(), Government.OLIGARCHY, List.of(), 0, false).enacting(Policy.DISCIPLINE).enacting(Policy.CONSCRIPTION);
        assertEquals(2, wild.policies().size(), "la segunda va en el comodin");
        assertFalse(wild.hasRoomFor(Policy.SAPPERS));
        assertTrue(wild.hasRoomFor(Policy.CRAFTSMEN));
        assertEquals(1, Culture.knowing(ALL).slots(Policy.Kind.WILD), "la burocracia abre otro");
    }

    @Test
    void changingGovernmentCostsATurn() {
        Culture tribe = Culture.knowing(ALL).enacting(Policy.DISCIPLINE).enacting(Policy.TRADE_POSTS).enacting(Policy.CONSCRIPTION);
        assertEquals(3, tribe.policies().size());
        Culture republic = tribe.adopting(Government.REPUBLIC);
        assertEquals(List.of(Policy.DISCIPLINE, Policy.TRADE_POSTS, Policy.CONSCRIPTION), republic.policies(), "caben en los comodines");
        assertFalse(republic.isSettled());
        assertEquals(0, republic.discipline());
        assertEquals(0, republic.savings(Project.LIBRARY));
        Culture settled = republic.advanced(0);
        assertTrue(settled.isSettled());
        assertEquals(2, settled.discipline());
        assertEquals(10, settled.savings(Project.LIBRARY));
        assertSame(Culture.NONE, Culture.NONE.adopting(Government.MONARCHY));
        assertSame(tribe, tribe.adopting(Government.TRIBE));
    }

    @Test
    void removingACardIsFreeOnlyAfterADiscovery() {
        Culture closed = ruled(Government.TRIBE, Policy.DISCIPLINE, Policy.TRADE_POSTS);
        Culture torn = closed.repealing(Policy.DISCIPLINE);
        assertFalse(torn.isSettled());
        assertTrue(torn.repealing(Policy.TRADE_POSTS).unrest() == 1, "de una vez, cuesta lo mismo");
        Culture open = new Culture(closed.study(), closed.government(), closed.policies(), 0, true);
        assertTrue(open.repealing(Policy.DISCIPLINE).isSettled());
        assertSame(open, open.repealing(Policy.SAPPERS));
    }

    @Test
    void someCardsMakeThingsCheaper() {
        Industry industry = Industry.EMPTY;
        Culture economy = ruled(Government.MERCHANT_LEAGUE, Policy.PUBLIC_WORKS, Policy.HOMESTEADS, Policy.CRAFTSMEN, Policy.CITY_PLANNING, Policy.CONSCRIPTION, Policy.END_FUND);
        assertEquals(7, industry.cost(Project.BUILDER, economy));
        assertEquals(5, industry.cost(Project.SETTLER, economy));
        assertEquals(17, industry.cost(Project.LIBRARY, economy));
        assertEquals(30, industry.cost(Project.CAMPUS, economy));
        assertEquals(30, industry.cost(Project.CAMP, economy), "el campamento no es un barrio");
        assertEquals(9, industry.cost(Project.MILITIA, economy));
        assertEquals(8, industry.cost(Project.SCOUT, economy), "un explorador no es una tropa");
        assertEquals(298, industry.cost(Project.END_PORTAL, economy));
        assertEquals(8, industry.cost(Project.CLERIC, ruled(Government.THEOCRACY)));
        assertEquals(15, industry.cost(Project.LIBRARY, ruled(Government.REPUBLIC, Policy.CRAFTSMEN)));
        City home = city(0, HOME, 4, Map.of());
        GameState plain = state(Culture.NONE, List.of(home)).enqueue(HOME, Project.GRANARY, -1, 0, MAP);
        GameState league = state(ruled(Government.MERCHANT_LEAGUE), List.of(home)).enqueue(HOME, Project.GRANARY, -1, 0, MAP);
        assertEquals(36, plain.price(plain.cityAt(HOME), Faction.SIROCCO), "2 por punto, con cofres de ender");
        assertEquals(27, league.price(league.cityAt(HOME), Faction.SIROCCO));
    }

    @Test
    void someCardsPayOff() {
        City market = city(0, HOME, 8, Map.of(Project.MARKET, HOME, Project.CAMPUS, WEST));
        Nation plain = nation(Culture.NONE);
        assertEquals(market.emeralds(MAP, plain) + 2, market.emeralds(MAP, nation(ruled(Government.REPUBLIC, Policy.TAX_ROLLS))));
        assertEquals(market.emeralds(MAP, plain) + 2, market.emeralds(MAP, nation(ruled(Government.REPUBLIC, Policy.MARKET_DAYS))));
        assertEquals(market.science(MAP, plain) + 2, market.science(MAP, nation(ruled(Government.REPUBLIC, Policy.SCHOLARS))));
        City village = city(0, FAR, 8, Map.of());
        assertEquals(village.emeralds(MAP, plain), village.emeralds(MAP, nation(ruled(Government.REPUBLIC, Policy.MARKET_DAYS))));
    }

    @Test
    void autocracyFavorsTheCapital() {
        City capital = city(0, HOME, 3, Map.of());
        City village = city(0, FAR, 3, Map.of());
        GameState state = state(ruled(Government.AUTOCRACY), List.of(village, capital));
        Nation nation = state.nation(0, Faction.SIROCCO);
        assertEquals(FAR, nation.capital(), "la primera que fundo");
        Nation plain = nation(Culture.NONE);
        assertEquals(village.science(MAP, plain) + 2, village.science(MAP, nation));
        assertEquals(village.culture(MAP, plain) + 2, village.culture(MAP, nation));
        assertEquals(village.production(MAP, plain) + 2, village.production(MAP, nation));
        assertEquals(village.emeralds(MAP, plain) + 2, village.emeralds(MAP, nation));
        assertEquals(capital.production(MAP, plain), capital.production(MAP, nation));
    }

    @Test
    void someCardsFight() {
        City fort = city(1, HOME, 1, Map.of());
        Unit militia = unit(0, UnitType.MILITIA, 0, FAR);
        Unit rival = unit(1, UnitType.MILITIA, 1, CLOSE);
        GameState plain = state(Culture.NONE, List.of(fort), militia, rival);
        GameState oligarchy = state(ruled(Government.OLIGARCHY), List.of(fort), militia, rival);
        assertEquals(plain.strength(militia, FAR, SETUP, MAP) + 3, oligarchy.strength(militia, FAR, SETUP, MAP));
        assertEquals(20, oligarchy.strength(unit(5, UnitType.MILITIA, 1, WEST), WEST, SETUP, MAP), "al rival no le toca");
        GameState drilled = state(ruled(Government.TRIBE, Policy.DISCIPLINE), List.of(fort), militia, rival);
        assertTrue(drilled.strike(rival, FAR, SETUP, MAP).dealt() < plain.strike(rival, FAR, SETUP, MAP).dealt());
        assertEquals(plain.strike(militia, CLOSE, SETUP, MAP).dealt(), drilled.strike(militia, CLOSE, SETUP, MAP).dealt(), "solo al defenderse");
        assertEquals(fort.strength(null, nation(Culture.NONE)) + 6, fort.strength(null, nation(ruled(Government.TRIBE, Policy.PALACE_GUARD))));
        Unit zombie = new Unit(2, UnitType.ZOMBIE, Barbarians.OWNER, CLOSE, 2);
        GameState haunted = state(Culture.NONE, List.of(), militia, zombie);
        GameState watchful = state(ruled(Government.TRIBE, Policy.NIGHT_WATCH), List.of(), militia, zombie);
        assertTrue(watchful.strike(militia, CLOSE, SETUP, MAP).dealt() > haunted.strike(militia, CLOSE, SETUP, MAP).dealt());
        assertTrue(watchful.strike(zombie, FAR, SETUP, MAP).dealt() < haunted.strike(zombie, FAR, SETUP, MAP).dealt());
        assertEquals(Sight.reach(militia, haunted) + 1, Sight.reach(militia, watchful));
    }

    @Test
    void sappersBreakWallsAndMonarchsMendThem() {
        City walled = new City(1, 0, CLOSE, 1, 0, List.of(CLOSE), new Industry(List.of(), Map.of(Project.WALLS, CLOSE), Map.of()), 1, City.MAX_HEALTH, 60);
        Unit militia = unit(0, UnitType.MILITIA, 0, FAR);
        int before = state(Culture.NONE, List.of(walled), militia).strike(militia, CLOSE, SETUP, MAP).dealt();
        int after = state(ruled(Government.TRIBE, Policy.SAPPERS), List.of(walled), militia).strike(militia, CLOSE, SETUP, MAP).dealt();
        assertTrue(after > before);
        assertEquals(2 * (walled.repaired(nation(Culture.NONE)).walls() - 60), walled.repaired(nation(ruled(Government.MONARCHY))).walls() - 60);
    }

    @Test
    void armiesLiveBetterUnderSomeRulers() {
        City home = city(0, HOME, 1, Map.of());
        assertEquals(2, state(Culture.NONE, List.of(home)).budget(0, Faction.SIROCCO, MAP).free());
        assertEquals(5, state(ruled(Government.MONARCHY, Policy.SOLDIERS_PAY), List.of(home)).budget(0, Faction.SIROCCO, MAP).free());
        Unit militia = unit(0, UnitType.MILITIA, 0, HOME);
        assertEquals(2, state(Culture.NONE, List.of(home), militia).movementCosts(militia, MAP, Faction.SIROCCO).applyAsInt(EAST));
        assertEquals(1, state(ruled(Government.TRIBE, Policy.SUPPLY_LINES), List.of(home), militia).movementCosts(militia, MAP, Faction.SIROCCO).applyAsInt(EAST));
    }

    @Test
    void plunderPaysOnce() {
        City home = city(0, HOME, 1, Map.of());
        assertEquals(140, state(ruled(Government.TRIBE, Policy.PLUNDER), List.of(home)).sacked(0, FAR, SETUP, MAP).emeraldsOf(0));
        assertEquals(100, state(Culture.NONE, List.of(home)).sacked(0, FAR, SETUP, MAP).emeraldsOf(0));
    }

    @Test
    void monasteriesAndCathedralsSpreadTheFaith() {
        City cloister = new City(0, 0, HOME, 3, 0, List.of(HOME, WEST), new Industry(List.of(new Industry.Job(Project.CLERIC, -1, Project.CLERIC.cost)),
                Map.of(Project.TEMPLE, HOME, Project.HOLY_SITE, WEST, Project.MONASTERY, WEST), Map.of()), 0, City.MAX_HEALTH, 0);
        GameState next = state(Culture.knowing(ALL), List.of(cloister)).endTurn(SETUP, MAP);
        assertEquals(UnitType.CLERIC.charges() + 1, next.units().getFirst().charges());

        HexGrid grid = new HexGrid(40, 12);
        City pagan = new City(1, 0, grid.index(17, 5), 2, 0, List.of(grid.index(17, 5)));
        City holy = new City(0, 0, grid.index(5, 5), 2, 0, List.of(grid.index(5, 5)), new Industry(List.of(), Map.of(Project.TEMPLE, 0), Map.of()), 0, City.MAX_HEALTH, 0)
                .with(Faith.united(0, 2));
        assertEquals(-1, Faith.strongestAround(pagan, List.of(pagan, holy), City::religion, grid));
        City blessed = holy.with(holy.industry().build(Project.CATHEDRAL, 0));
        assertEquals(0, Faith.strongestAround(pagan, List.of(pagan, blessed), City::religion, grid));
    }

    // --- Las maquinas ---

    @Test
    void botsRuleSensibly() {
        for (Ambition ambition : Ambition.values()) {
            GameState state = state(new Culture(Culture.knowing(ALL).study(), Government.TRIBE, List.of(), 0, true), List.of(city(0, HOME, 8, Map.of(Project.MARKET, HOME))));
            Steward steward = new Steward(state, 0, Faction.SIROCCO, MAP, ambition, Skill.values()[0], 0, false);
            Government government = steward.government();
            assertTrue(government.idea == Idea.KINGDOMS, "el mejor de los que conoce: " + government);
            GameState ruled = state.adopt(government, 0);
            List<Policy> cards = new Steward(ruled, 0, Faction.SIROCCO, MAP, ambition, Skill.values()[0], 0, false).policies();
            assertEquals(government.war + government.economy + government.wild + 1, cards.size(), "llena todos los huecos");
        }
        Steward novice = new Steward(state(Culture.NONE, List.of(city(0, HOME, 1, Map.of()))), 0, Faction.SIROCCO, MAP, Ambition.CONQUEST, Skill.values()[0], 0, false);
        assertEquals(Government.TRIBE, novice.government());
        assertTrue(novice.ponder().era() >= 1);
        assertTrue(novice.policies().isEmpty());
    }
}
