package io.github.kikomola.civicraft.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

class CaravanTest {
    private static final HexGrid GRID = new HexGrid(48, 11);
    private static final GameSetup SETUP = new GameSetup(World.OVERWORLD, MapSize.SMALL, MapShape.PANGAEA, 0,
            List.of(Faction.TAIGA, Faction.MEADOW, Faction.SAVANNA, Faction.SIROCCO), Skill.RUTHLESS, false, false);
    private static final BoardMap MAP = map();
    /** La capital del primero, otra ciudad suya, la del segundo y la del tercero, que queda lejos. */
    private static final int HOME = at(10);
    private static final int COLONY = at(4);
    private static final int ABROAD = at(20);
    private static final int FAR = at(34);

    private static int at(int col) {
        return GRID.index(col, 5);
    }

    private static BoardMap map(int... sea) {
        Tile[] tiles = new Tile[GRID.tileCount()];
        Arrays.fill(tiles, new Tile(Terrain.GRASSLAND, Relief.FLAT, Feature.NONE));
        for (int col : sea) {
            for (int row = 0; row < 11; row++) {
                tiles[GRID.index(col, row)] = new Tile(Terrain.COAST, Relief.FLAT, Feature.NONE);
            }
        }
        return new BoardMap(GRID, tiles, 0);
    }

    private static City town(int owner, int tile, Project... built) {
        City city = new City(owner, 0, tile, 5, 0, new ArrayList<>(GRID.within(tile, 1)));
        for (Project project : built) {
            city = city.with(city.industry().build(project, tile));
        }
        return city;
    }

    private static Match match(BoardMap map, Diplomacy diplomacy, Unit... units) {
        List<City> cities = List.of(town(0, HOME, Project.MARKET), town(0, COLONY), town(1, ABROAD), town(2, FAR));
        Research trader = Research.knowing(List.of(Technology.TRADE));
        GameState state = new GameState(20, List.of(units), cities, 100, List.of(trader, Research.NONE, Research.NONE, Research.NONE), List.of(),
                List.of(100, 100, 100, 100), List.of(), List.of(), Fog.CLEAR).with(diplomacy);
        BitSet all = new BitSet();
        all.set(0, GRID.tileCount());
        Knowledge known = new Knowledge(all, new BitSet(), cities, List.of(), List.of());
        return Match.resume(new Board(SETUP, map, new TerrainShape(map)), state, List.of(known, known, known, known), null);
    }

    private static Diplomacy met() {
        return Diplomacy.PEACE.meeting(0, 1, 1).meeting(0, 2, 1).meeting(1, 2, 1);
    }

    private static Unit merchant(int tile) {
        return new Unit(0, UnitType.MERCHANT, 0, tile, 3);
    }

    private static Unit troop(int id, int owner, int tile) {
        return new Unit(id, UnitType.MILITIA, owner, tile, 2);
    }

    private static List<Integer> goals(Match match) {
        return match.view(0).ventures(match.state().unit(0), match.board().map()).stream().map(Caravan::to).toList();
    }

    private static int income(Match match, int player) {
        return match.state().budget(player, SETUP.faction(player), match.board().map()).trade();
    }

    @Test
    void aMerchantLeavesFromATownForTheOnesWithinReach() {
        Match match = match(MAP, met(), merchant(HOME));
        assertEquals(List.of(COLONY, ABROAD), goals(match), "las mas cercanas primero, y la del tercero queda lejos");
        assertEquals(List.of(), goals(match(MAP, met(), merchant(at(14)))), "en medio del campo no");
        assertEquals(List.of(COLONY, ABROAD), goals(match(MAP, met(), merchant(at(11)))), "al lado de la ciudad vale");
        assertEquals(List.of(COLONY), goals(match(MAP, met().declaring(0, 1, 15), merchant(HOME))), "con un enemigo no se comercia");
        assertSame(match, match.trade(0, FAR, 0));
        assertSame(match, match.trade(0, ABROAD, 1), "no es suyo");
    }

    @Test
    void tradeAbroadPaysBothEveryTurn() {
        Match match = match(MAP, met(), merchant(HOME)).trade(0, ABROAD, 0);
        Caravan caravan = match.state().caravan(0);
        assertEquals(HOME, caravan.from());
        assertEquals(ABROAD, caravan.to());
        assertEquals(10, caravan.length());
        assertEquals(Caravan.PROFIT, income(match, 0));
        assertEquals(Caravan.TOLL, income(match, 1));
        assertEquals(0, income(match, 2));
        assertEquals(1, match.view(1).caravans().size(), "a quien llega le consta");
        assertEquals(0, match.view(2).caravans().size(), "a los demas, no");
        assertTrue(match.opinion(1, 0).reasons().stream().anyMatch(reason -> reason.motive() == Opinion.Motive.COMMERCE));
        assertFalse(match.state().unit(0).needsOrders());
        Match next = match.endTurn().match();
        assertEquals(match.state().budget(0, SETUP.faction(0), MAP).income(), next.state().emeraldsOf(0) - 100);
    }

    @Test
    void tradeAtHomeFeedsTheOtherTown() {
        Match before = match(MAP, met(), merchant(HOME));
        Match after = before.trade(0, COLONY, 0);
        assertEquals(0, income(after, 0));
        City colony = after.state().cityAt(COLONY);
        assertEquals(before.state().surplus(colony, MAP, SETUP.faction(0)) + Caravan.GOODS, after.state().surplus(colony, MAP, SETUP.faction(0)));
        assertEquals(colony.production(MAP, before.state().nation(0, SETUP.faction(0))) + Caravan.GOODS,
                colony.production(MAP, after.state().nation(0, SETUP.faction(0))));
        City home = after.state().cityAt(HOME);
        assertEquals(before.state().surplus(home, MAP, SETUP.faction(0)), after.state().surplus(home, MAP, SETUP.faction(0)), "la que lo manda no gana nada");
    }

    @Test
    void theMerchantComesAndGoesAndLeavesARoad() {
        Match match = match(MAP, met(), merchant(HOME)).trade(0, COLONY, 0);
        List<Integer> path = match.state().caravan(0).path();
        List<Integer> stops = new ArrayList<>();
        for (int turn = 0; turn < 8; turn++) {
            Match.Roaming next = match.endTurn();
            assertTrue(next.trails().stream().anyMatch(trail -> trail.unit() == 0));
            match = next.match();
            stops.add(path.indexOf(match.state().unit(0).tile()));
            assertEquals(0, match.state().unit(0).movesLeft(), "no se le puede mandar a otro sitio");
        }
        assertEquals(List.of(3, 4, 1, 4, 3, 2, 5, 2), stops, "da la vuelta antes de entrar en las ciudades");
        Match done = match;
        assertTrue(path.subList(1, path.size() - 1).stream().allMatch(tile -> done.state().roadAt(tile) != null));
        assertNotEquals(null, match.state().caravan(0));
    }

    @Test
    void somebodyInTheWayDoesNotCutTheRoute() {
        Match match = match(MAP, met(), merchant(HOME)).trade(0, COLONY, 0);
        List<Integer> path = match.state().caravan(0).path();
        Match busy = match(MAP, met(), merchant(HOME), troop(1, 1, path.get(3))).trade(0, COLONY, 0).endTurn().match();
        assertEquals(path.get(2), busy.state().unit(0).tile(), "no se para donde hay alguien");
        assertEquals(path.get(5), busy.endTurn().match().state().unit(0).tile(), "pero pasa de largo");
    }

    @Test
    void eachTownTakesOnlyOneOfYours() {
        Match match = match(MAP, met(), merchant(HOME), new Unit(1, UnitType.MERCHANT, 0, at(9), 3)).trade(0, ABROAD, 0);
        assertEquals(List.of(COLONY), match.view(0).ventures(match.state().unit(1), MAP).stream().map(Caravan::to).toList());
    }

    @Test
    void oneMerchantForEachMarket() {
        Match match = match(MAP, met());
        assertNull(match.state().problem(match.state().cityAt(HOME), Project.MERCHANT, MAP));
        assertEquals(ProjectProblem.MISSING_REQUIREMENT, match.state().problem(match.state().cityAt(COLONY), Project.MERCHANT, MAP));
        Match full = match(MAP, met(), merchant(at(14)));
        assertEquals(ProjectProblem.ENOUGH, full.state().problem(full.state().cityAt(HOME), Project.MERCHANT, MAP));
        GameState ordered = match.state().enqueue(HOME, Project.MERCHANT, -1, 0, MAP);
        assertEquals(ProjectProblem.ENOUGH, ordered.problem(ordered.cityAt(HOME), Project.MERCHANT, MAP), "los encargados tambien cuentan");
        assertEquals(1, ordered.cityAt(HOME).industry().queue().size());
    }

    @Test
    void warCutsTheRouteAndTheMerchantGoesHome() {
        Match match = match(MAP, met(), merchant(HOME)).trade(0, ABROAD, 0).endTurn().match();
        assertNotEquals(HOME, match.state().unit(0).tile());
        Match war = match.parley(Parley.DECLARE_WAR, 1, 0);
        assertNull(war.state().caravan(0));
        assertEquals(HOME, war.state().unit(0).tile());
        assertEquals(0, income(war, 0));
        assertEquals(List.of(COLONY), goals(war.with(war.state().order(0, Order.SKIP, 0))));
        Match other = match.parley(Parley.DECLARE_WAR, 2, 0);
        assertEquals(1, other.state().caravans().size(), "la guerra de un tercero no la corta");
    }

    @Test
    void anyOtherOrderClosesTheRoute() {
        Match match = match(MAP, met(), merchant(HOME)).trade(0, ABROAD, 0).endTurn().match();
        assertSame(match.state(), match.state().order(0, Order.TRADE, 0));
        Match closed = match.with(match.state().order(0, Order.NONE, 0));
        assertEquals(0, closed.state().caravans().size());
        assertEquals(HOME, closed.state().unit(0).tile());
    }

    @Test
    void raidersTakeTheEmeraldsAndTheMerchantIsLost() {
        Match match = match(MAP, met().declaring(2, 0, 15), merchant(HOME), troop(1, 2, GRID.index(13, 4))).trade(0, ABROAD, 0).endTurn().match();
        int prey = match.state().unit(0).tile();
        Match raid = match.attack(1, prey, 2);
        assertNull(raid.state().unit(0));
        assertEquals(match.state().emeraldsOf(2) + Caravan.LOOT, raid.state().emeraldsOf(2));
        assertEquals(match.state().emeraldsOf(0), raid.state().emeraldsOf(0), "lo que se llevan es la mercancia");
        assertEquals(0, raid.state().caravans().size());
        Match peace = match(MAP, met(), merchant(HOME), troop(1, 2, GRID.index(13, 4))).trade(0, ABROAD, 0).endTurn().match();
        assertSame(peace, peace.attack(1, peace.state().unit(0).tile(), 2), "en paz no se asalta a nadie");
    }

    @Test
    void aWoundedMerchantGoesOn() {
        BoardMap strait = map(IntStream.rangeClosed(11, 19).toArray());
        Match match = match(strait, met().declaring(2, 0, 15), merchant(HOME), troop(1, 2, GRID.index(14, 4))).trade(0, ABROAD, 0).endTurn().match();
        Match shot = match.attack(1, match.state().unit(0).tile(), 2);
        assertTrue(shot.state().unit(0).health() < Unit.MAX_HEALTH, "de barca a barca se lucha");
        assertEquals(1, shot.state().caravans().size());
        assertEquals(match.state().emeraldsOf(2), shot.state().emeraldsOf(2), "aun no se han llevado nada");
        assertNotEquals(match.state().unit(0).tile(), shot.endTurn().match().state().unit(0).tile());
    }

    @Test
    void monstersRobItToo() {
        Match match = match(MAP, met(), merchant(HOME), new Unit(1, UnitType.ZOMBIE, Barbarians.OWNER, GRID.index(13, 4), 2)).trade(0, ABROAD, 0).endTurn().match();
        Unit prey = match.state().unit(0);
        if (prey != null) {
            Unit zombie = match.state().unit(1);
            match = match.attack(zombie.id(), prey.tile(), Barbarians.OWNER);
        }
        Unit left = match.state().unit(0);
        assertTrue(left == null || left.type() == UnitType.ZOMBIE);
        assertEquals(0, match.state().caravans().size());
    }

    @Test
    void closedBordersDoNotStopIt() {
        Match match = match(MAP, met(), merchant(HOME)).trade(0, ABROAD, 0);
        assertTrue(match.state().diplomacy().closes(1, 0));
        for (int turn = 0; turn < 3; turn++) {
            match = match.endTurn().match();
        }
        assertEquals(GRID.within(ABROAD, 1).contains(match.state().unit(0).tile()), true);
    }

    @Test
    void itCrossesTheWaterBetweenTwoPorts() {
        BoardMap strait = map(IntStream.rangeClosed(11, 19).toArray());
        assertEquals(List.of(COLONY, ABROAD), goals(match(strait, met(), merchant(HOME))));
        assertEquals(List.of(COLONY), goals(match(map(13, 14), met(), merchant(HOME))), "sin salida al mar no hay barca que valga");
        Match match = match(strait, met(), merchant(HOME)).trade(0, ABROAD, 0).endTurn().match();
        assertFalse(strait.tile(match.state().unit(0).tile()).isPassable());
        assertTrue(match.state().roads().stream().noneMatch(road -> !strait.tile(road.tile()).isPassable()));
        assertEquals(HOME, match.with(match.state().order(0, Order.NONE, 0)).state().unit(0).tile(), "no se queda en mitad del mar");
    }

    @Test
    void losingTheTownItLeftFromAlsoCutsIt() {
        Match match = match(MAP, met(), merchant(HOME)).trade(0, ABROAD, 0).endTurn().match();
        GameState state = match.state();
        List<City> cities = state.cities().stream().map(city -> city.tile() == HOME ? city.capturedBy(2) : city).toList();
        Match lost = match.with(new GameState(state.turn(), state.units(), cities, state.nextUnit(), state.research(), state.cultures(), state.emeralds(),
                state.camps(), state.roads(), state.caravans(), state.diplomacy(), state.fog()));
        assertEquals(0, lost.state().caravans().size());
        assertEquals(COLONY, lost.state().unit(0).tile(), "a la que le quede mas cerca");
    }

    @Test
    void machinesTradeToo() {
        Match match = match(MAP, met(), merchant(HOME));
        List<Deed> deeds = Bot.play(match, 0);
        assertEquals(1, deeds.getLast().after().state().caravans().size());
    }
}
