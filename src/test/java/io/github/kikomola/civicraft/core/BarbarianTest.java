package io.github.kikomola.civicraft.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class BarbarianTest {
    private static final HexGrid GRID = new HexGrid(24, 16);
    private static final GameSetup SETUP = new GameSetup(World.OVERWORLD, MapSize.TINY, MapShape.PANGAEA, 0, List.of(Faction.SIROCCO, Faction.BLIZZARD),
            Skill.NORMAL, true, true);
    private static final int WILD = Barbarians.OWNER;

    private static int at(int col, int row) {
        return GRID.index(col, row);
    }

    /** Pradera con una franja de agua en la columna 20 y una de montanas en la 16. */
    private static final BoardMap MAP = map();

    private static BoardMap map() {
        Tile[] tiles = new Tile[GRID.tileCount()];
        Arrays.fill(tiles, new Tile(Terrain.GRASSLAND, Relief.FLAT, Feature.NONE));
        for (int row = 0; row < GRID.rows(); row++) {
            tiles[at(20, row)] = new Tile(Terrain.COAST, Relief.FLAT, Feature.NONE);
            tiles[at(16, row)] = new Tile(Terrain.GRASSLAND, Relief.MOUNTAIN, Feature.NONE);
        }
        return new BoardMap(GRID, tiles, 0);
    }

    private static Unit unit(int id, UnitType type, int owner, int tile) {
        return new Unit(id, type, owner, tile, type.movement);
    }

    private static GameState state(List<Camp> camps, List<City> cities, Unit... units) {
        return new GameState(5, List.of(units), cities).with(camps, List.of(units), 0);
    }

    private static Match match(GameState state) {
        return Match.resume(new Board(SETUP, MAP, new TerrainShape(MAP)), state, List.of(), null);
    }

    private static City city(int owner, int tile, int walls) {
        return new City(owner, 0, tile, 3, 0, List.of(tile), new Industry(List.of(new Industry.Job(Project.LIBRARY, -1, 0)), Map.of(), Map.of()),
                owner, City.MAX_HEALTH, walls);
    }

    @Test
    void campsOnlyAppearWhenAskedForAndFarFromEveryone() {
        GameState state = state(List.of(), List.of(city(0, at(3, 8), 0)), unit(0, UnitType.MILITIA, 0, at(4, 8)));
        GameSetup peaceful = new GameSetup(MapSize.TINY, MapShape.PANGAEA, 0, SETUP.players());
        GameState calm = state;
        GameState wild = state;
        for (int i = 0; i < 40; i++) {
            calm = calm.endTurn(peaceful, MAP);
            wild = wild.endTurn(SETUP, MAP);
        }
        assertEquals(List.of(), calm.camps());
        assertFalse(wild.camps().isEmpty());
        for (Camp camp : wild.camps()) {
            assertTrue(GRID.distance(camp.tile(), at(3, 8)) >= 5);
            assertTrue(MAP.tile(camp.tile()).isPassable());
        }
        assertTrue(wild.units().stream().anyMatch(unit -> unit.owner() == WILD));
        assertTrue(wild.isAlive(0) && !wild.isAlive(1), "los barbaros no cuentan como pueblo");
    }

    @Test
    void whoeverStepsOnACampRazesItAndKeepsTheLoot() {
        Match before = match(state(List.of(new Camp(at(8, 8), 3)), List.of(city(0, at(3, 8), 0)), unit(0, UnitType.MILITIA, 0, at(7, 8)),
                unit(1, UnitType.BUILDER, 0, at(7, 9))));
        Match after = before.move(0, at(8, 8), 0);
        assertEquals(List.of(), after.state().camps());
        assertEquals(Barbarians.BOUNTY, after.state().cityAt(at(3, 8)).industry().queue().getFirst().progress());
        assertEquals(1, before.move(1, at(8, 8), 0).state().camps().size(), "un civil no arrasa nada");
    }

    @Test
    void campsAreRememberedAsTheyWereSeen() {
        Camp camp = new Camp(at(8, 8), 3);
        Match seen = match(state(List.of(camp), List.of(), unit(0, UnitType.CAMEL_SCOUT, 0, at(7, 8)), unit(1, UnitType.MILITIA, 1, at(9, 1))));
        assertNotNull(seen.view(0).campAt(camp.tile()));
        assertNull(seen.view(1).campAt(camp.tile()), "quien no lo ha visto no sabe nada");
        assertNotNull(seen.view(WILD).campAt(camp.tile()));
    }

    @Test
    void zombiesTurnCiviliansIntoZombies() {
        Match before = match(state(List.of(), List.of(), unit(0, UnitType.SETTLER, 0, at(8, 8)), unit(1, UnitType.ZOMBIE, WILD, at(7, 8))));
        Unit bitten = before.attack(1, at(8, 8), WILD).state().unit(0);
        assertEquals(UnitType.ZOMBIE, bitten.type());
        assertEquals(WILD, bitten.owner());
    }

    @Test
    void creepersBlowUpAndFearCats() {
        GameState state = state(List.of(), List.of(city(0, at(9, 8), City.BASE_WALLS)), unit(1, UnitType.CREEPER, WILD, at(8, 8)));
        Strike blast = match(state).strike(1, at(9, 8), WILD);
        assertTrue(blast.attackerFalls());
        assertFalse(blast.advances());
        assertTrue(blast.dealt() > 40, "revienta murallas: " + blast.dealt());
        assertNull(match(state).attack(1, at(9, 8), WILD).state().unit(1));
        GameState guarded = state(List.of(), state.cities(), unit(1, UnitType.CREEPER, WILD, at(8, 8)), unit(2, UnitType.CAT, 0, at(9, 9)));
        assertEquals(1, GRID.distance(at(9, 9), at(9, 8)));
        assertNull(match(guarded).strike(1, at(9, 8), WILD));
    }

    @Test
    void theyNeverTakeCities() {
        City fallen = city(0, at(9, 8), 0).hurt(City.MAX_HEALTH);
        Match match = match(state(List.of(), List.of(fallen), unit(1, UnitType.ZOMBIE, WILD, at(8, 8))));
        assertNull(match.strike(1, at(9, 8), WILD));
        City weak = city(0, at(9, 8), 0).hurt(City.MAX_HEALTH - 1);
        Match last = match(state(List.of(), List.of(weak), unit(1, UnitType.ZOMBIE, WILD, at(8, 8))));
        Match after = last.attack(1, at(9, 8), WILD);
        assertEquals(0, after.state().cityAt(at(9, 8)).owner());
        assertEquals(at(8, 8), after.state().unit(1).tile());
    }

    @Test
    void spidersClimbAndTheDrownedWade() {
        GameState state = state(List.of(), List.of(), unit(0, UnitType.SPIDER, WILD, at(15, 8)), unit(1, UnitType.DROWNED, WILD, at(19, 8)),
                unit(2, UnitType.ZOMBIE, WILD, at(15, 6)));
        assertTrue(state.reachable(state.unit(0), MAP, Faction.BARBARIANS).containsKey(at(17, 8)));
        assertTrue(state.reachable(state.unit(1), MAP, Faction.BARBARIANS).containsKey(at(21, 8)));
        assertFalse(state.reachable(state.unit(2), MAP, Faction.BARBARIANS).containsKey(at(16, 6)));
    }

    @Test
    void guardsStayAndRaidersHunt() {
        int den = at(6, 8);
        Match match = match(state(List.of(new Camp(den, 1)), List.of(city(0, at(12, 8), 0)), unit(0, UnitType.ZOMBIE, WILD, den),
                unit(1, UnitType.ZOMBIE, WILD, at(7, 8))));
        List<Deed> deeds = Barbarians.play(match);
        assertEquals(deeds.size(), Barbarians.play(match).size(), "siempre lo mismo");
        GameState after = deeds.getLast().after().state();
        assertEquals(den, after.unit(0).tile());
        assertTrue(GRID.distance(after.unit(1).tile(), at(12, 8)) < 5);
    }

    @Test
    void theComputerClearsCampsNearHome() {
        Camp camp = new Camp(at(8, 8), 3);
        Match match = match(state(List.of(camp), List.of(city(0, at(3, 8), 0)), unit(0, UnitType.MILITIA, 0, at(3, 8)),
                unit(1, UnitType.MILITIA, 0, at(6, 8)), unit(2, UnitType.MILITIA, 0, at(4, 9)), unit(3, UnitType.ZOMBIE, WILD, camp.tile())));
        for (int i = 0; i < 6 && !match.state().camps().isEmpty(); i++) {
            for (Deed deed : Bot.play(match, 0)) {
                match = deed.after();
            }
            match = match.with(match.state().endTurn(new GameSetup(MapSize.TINY, MapShape.PANGAEA, 0, SETUP.players()), MAP));
        }
        assertEquals(List.of(), match.state().camps());
    }
}
