package io.github.kikomola.civicraft.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class OpinionTest {
    private static final HexGrid GRID = new HexGrid(40, 11);
    private static final int HOME = at(3);
    private static final int TOWN = at(15);
    private static final int THIRD = at(28);

    private static int at(int col) {
        return GRID.index(col, 5);
    }

    private static BoardMap map(Terrain terrain) {
        Tile[] tiles = new Tile[GRID.tileCount()];
        Arrays.fill(tiles, new Tile(terrain, Relief.FLAT, Feature.NONE));
        return new BoardMap(GRID, tiles, 0);
    }

    private static Unit unit(int id, UnitType type, int owner, int tile) {
        return new Unit(id, type, owner, tile, type.movement);
    }

    private static City town(int owner, int tile) {
        return new City(owner, 0, tile, 5, 0, new ArrayList<>(GRID.within(tile, 1)));
    }

    /** Los tres se conocen desde el primer turno. */
    private static Diplomacy met() {
        return Diplomacy.PEACE.meeting(0, 1, 1).meeting(0, 2, 1).meeting(1, 2, 1);
    }

    private static Match match(Faction leader, Terrain terrain, int turn, Diplomacy diplomacy, List<Unit> units, City... cities) {
        GameSetup setup = new GameSetup(World.OVERWORLD, MapSize.TINY, MapShape.PANGAEA, 0,
                List.of(Faction.SIROCCO, leader, leader == Faction.MEADOW ? Faction.TAIGA : Faction.MEADOW), Skill.RUTHLESS, false, false);
        BoardMap map = map(terrain);
        GameState state = new GameState(turn, units, List.of(cities), 100, List.of(Research.NONE, Research.NONE, Research.NONE)).with(diplomacy);
        return Match.resume(new Board(setup, map, new TerrainShape(map)), state, List.of(), null);
    }

    /** Lo que opina de 0 el lider de 1, en cuanto a su agenda. */
    private static int taste(Match match) {
        return match.opinion(1, 0).reasons().stream().filter(reason -> reason.motive() == Opinion.Motive.LIKES || reason.motive() == Opinion.Motive.DISLIKES)
                .mapToInt(reason -> Integer.signum(reason.value())).sum();
    }

    // --- Agravios ---

    @Test
    void aSurpriseWarIsHeldAgainstYouByEveryone() {
        Match match = match(Faction.BLIZZARD, Terrain.GRASSLAND, 10, met(), List.of(), town(0, HOME), town(1, TOWN), town(2, THIRD));
        GameState war = match.state().parley(Parley.DECLARE_WAR, 0, 1, match.board().map());
        assertEquals(50, war.diplomacy().between(0, 1).stand(1).grudge());
        assertEquals(25, war.diplomacy().between(0, 2).stand(2).grudge(), "los demas, la mitad");
        assertEquals(0, war.diplomacy().between(0, 1).stand(0).grudge());
        assertEquals(0, war.diplomacy().between(1, 2).stand(2).grudge());
    }

    @Test
    void denouncingFirstMakesItFormal() {
        Diplomacy denounced = met().denouncing(0, 1, 10);
        assertEquals(Relation.Cause.SURPRISE, denounced.cause(0, 1, 14, false));
        assertEquals(Relation.Cause.FORMAL, denounced.cause(0, 1, 15, false));
        assertEquals(Relation.Cause.SURPRISE, denounced.cause(1, 0, 15, false), "solo vale para quien denuncia");
        assertEquals(Relation.Problem.WAITING, denounced.denounceProblem(0, 1));
        assertSame(denounced, denounced.denouncing(0, 1, 12));
        assertEquals(10, denounced.refreshed(39).between(0, 1).stand(0).denounced());
        assertEquals(0, denounced.refreshed(40).between(0, 1).stand(0).denounced(), "se olvida");
        assertNull(met().denounceProblem(0, 1));
        assertEquals(Relation.Problem.UNKNOWN, Diplomacy.PEACE.denounceProblem(0, 1));
    }

    @Test
    void whoHasSufferedEnoughHasJustCause() {
        Diplomacy wronged = met().wronging(0, 1, Relation.JUST);
        assertEquals(Relation.Cause.JUST, wronged.cause(1, 0, 5, false));
        assertEquals(Relation.Cause.SURPRISE, wronged.refreshed(6).cause(1, 0, 6, false), "un turno despues ya falta uno");
        assertEquals(Relation.Cause.JUST, met().cause(2, 0, 5, true), "y cualquiera contra quien va a ganar");
        Match match = match(Faction.BLIZZARD, Terrain.GRASSLAND, 10, wronged, List.of(), town(0, HOME), town(1, TOWN));
        assertEquals(0, match.state().parley(Parley.DECLARE_WAR, 1, 0, match.board().map()).diplomacy().between(0, 1).stand(0).grudge());
    }

    @Test
    void grievancesFadeAndSurviveWarAndPeace() {
        Diplomacy wronged = met().wronging(0, 1, 30);
        assertEquals(29, wronged.refreshed(2).between(0, 1).stand(1).grudge());
        Diplomacy war = wronged.declaring(1, 0, 5);
        assertEquals(30, war.between(0, 1).stand(1).grudge());
        assertEquals(30, war.asking(0, 1, 10).asking(1, 0, 10).between(0, 1).stand(1).grudge());
        assertEquals(Relation.WORST, wronged.wronging(0, 1, 1000).between(0, 1).stand(1).grudge());
    }

    @Test
    void anEnemyOfTheVictimDoesNotMind() {
        Diplomacy war = met().declaring(1, 2, 2).wronging(0, 1, 40);
        assertEquals(0, war.between(0, 2).stand(2).grudge());
        assertEquals(40, war.between(0, 1).stand(1).grudge());
        assertSame(Diplomacy.TOTAL_WAR, Diplomacy.TOTAL_WAR.wronging(0, 1, 40));
    }

    @Test
    void takingACityHurtsMoreIfItIsTheCapital() {
        Diplomacy war = met().declaring(0, 1, 2);
        Match match = match(Faction.BLIZZARD, Terrain.GRASSLAND, 10, war, List.of(), town(0, HOME), town(1, TOWN), town(1, at(20)));
        assertEquals(GameState.CAPITAL_TAKEN, match.state().resented(0, match.state().cityAt(TOWN)).diplomacy().between(0, 1).stand(1).grudge());
        assertEquals(GameState.CITY_TAKEN, match.state().resented(0, match.state().cityAt(at(20))).diplomacy().between(0, 1).stand(1).grudge());
        City lost = town(0, HOME).capturedBy(1);
        assertSame(match.state(), match.state().resented(0, lost), "recuperar lo suyo no es un agravio");
    }

    @Test
    void pillagingIsAlsoAGrievance() {
        Diplomacy war = met().declaring(0, 1, 2);
        int farm = GRID.neighbor(TOWN, 0);
        City town = town(1, TOWN).with(new Improvement(farm, Improvement.Kind.FARM, false));
        Match match = match(Faction.BLIZZARD, Terrain.GRASSLAND, 10, war, List.of(unit(1, UnitType.MILITIA, 0, farm)), town(0, HOME), town);
        assertEquals(GameState.PILLAGED, match.state().work(1, 0, match.board().setup(), match.board().map()).diplomacy().between(0, 1).stand(1).grudge());
    }

    // --- Opinion ---

    @Test
    void nobodyThinksAnythingOfAStranger() {
        Match match = match(Faction.BLIZZARD, Terrain.GRASSLAND, 10, Diplomacy.PEACE, List.of(), town(0, HOME), town(1, TOWN));
        assertSame(Opinion.NONE, match.opinion(1, 0));
        assertEquals(Opinion.Mood.NEUTRAL, match.judged(0).opinionOf(1).mood());
        assertTrue(match.race(0).opinions().isEmpty());
    }

    @Test
    void anOpinionAddsUpItsReasons() {
        Diplomacy diplomacy = met().opening(0, 1, true).declaring(1, 2, 3).declaring(0, 2, 3).denouncing(0, 1, 4).wronging(0, 1, 9);
        Match match = match(Faction.RAIDERS, Terrain.GRASSLAND, 13, diplomacy, List.of(), town(0, HOME), town(1, TOWN), town(2, THIRD));
        Opinion opinion = match.opinion(1, 0);
        assertEquals(List.of(new Opinion.Reason(Opinion.Motive.GRUDGE, -6), new Opinion.Reason(Opinion.Motive.DENOUNCED, -15),
                new Opinion.Reason(Opinion.Motive.OPEN_BORDERS, 8), new Opinion.Reason(Opinion.Motive.LONG_PEACE, 3),
                new Opinion.Reason(Opinion.Motive.COMMON_ENEMY, 10)), opinion.reasons());
        assertEquals(0, opinion.total());
        assertEquals(opinion, match.judged(0).opinionOf(1));
        assertEquals(Opinion.NONE, match.judged(0).opinionOf(0));
    }

    @Test
    void warSpoilsAnyOpinion() {
        Match match = match(Faction.RAIDERS, Terrain.GRASSLAND, 10, met().declaring(0, 1, 9), List.of(), town(0, HOME), town(1, TOWN));
        assertEquals(Opinion.Mood.HOSTILE, match.opinion(1, 0).mood());
    }

    @Test
    void moodsGoFromWorstToBest() {
        assertEquals(List.of(Opinion.Mood.HOSTILE, Opinion.Mood.WARY, Opinion.Mood.NEUTRAL, Opinion.Mood.KIND, Opinion.Mood.FRIENDLY),
                List.of(-25, -8, 0, 8, 25).stream().map(value -> new Opinion(List.of(new Opinion.Reason(Opinion.Motive.LIKES, value))).mood()).toList());
    }

    // --- Agendas ---

    @Test
    void theSmithLikesWallsAndWantsTheSnowForItself() {
        List<Unit> lookout = List.of(unit(1, UnitType.CAMEL_SCOUT, 1, at(4)));
        assertEquals(0, taste(match(Faction.BLIZZARD, Terrain.GRASSLAND, 10, met(), lookout, town(0, HOME), town(1, TOWN))));
        City walled = town(0, HOME).with(new Industry(List.of(), Map.of(Project.WALLS, HOME), Map.of()));
        assertEquals(1, taste(match(Faction.BLIZZARD, Terrain.GRASSLAND, 10, met(), lookout, walled, town(1, TOWN))));
        assertEquals(-1, taste(match(Faction.BLIZZARD, Terrain.SNOW, 10, met(), lookout, walled, town(1, TOWN))));
    }

    @Test
    void theFarmerWantsPeace() {
        assertEquals(1, taste(match(Faction.MEADOW, Terrain.GRASSLAND, 30, met(), List.of(), town(0, HOME), town(1, TOWN))));
        assertEquals(0, taste(match(Faction.MEADOW, Terrain.GRASSLAND, 10, met(), List.of(), town(0, HOME), town(1, TOWN))), "al principio no tiene merito");
        assertEquals(-1, taste(match(Faction.MEADOW, Terrain.GRASSLAND, 30, met().declaring(0, 2, 25), List.of(), town(0, HOME), town(1, TOWN))));
        assertEquals(0, taste(match(Faction.MEADOW, Terrain.GRASSLAND, 30, met().declaring(2, 0, 25), List.of(), town(0, HOME), town(1, TOWN))), "defenderse no molesta");
    }

    @Test
    void theWandererWantsOpenRoads() {
        assertEquals(-1, taste(match(Faction.SAVANNA, Terrain.GRASSLAND, 10, met(), List.of(), town(0, HOME), town(1, TOWN))));
        assertEquals(1, taste(match(Faction.SAVANNA, Terrain.GRASSLAND, 10, met().opening(0, 1, true), List.of(), town(0, HOME), town(1, TOWN))));
        assertEquals(0, taste(match(Faction.SAVANNA, Terrain.GRASSLAND, 10, met().opening(0, 2, true), List.of(), town(0, HOME), town(1, TOWN))));
    }

    @Test
    void theHuntressWatchesHerBorder() {
        assertEquals(1, taste(match(Faction.TAIGA, Terrain.GRASSLAND, 10, met(), List.of(), town(0, HOME), town(1, TOWN))));
        assertEquals(-1, taste(match(Faction.TAIGA, Terrain.GRASSLAND, 10, met(), List.of(unit(1, UnitType.MILITIA, 0, TOWN - 2)), town(0, HOME), town(1, TOWN))));
        assertEquals(1, taste(match(Faction.TAIGA, Terrain.GRASSLAND, 10, met(), List.of(unit(1, UnitType.CAMEL_SCOUT, 0, TOWN - 2)), town(0, HOME), town(1, TOWN))));
    }

    @Test
    void theRaidersRespectStrength() {
        Unit guard = unit(1, UnitType.MILITIA, 1, TOWN);
        assertEquals(-1, taste(match(Faction.RAIDERS, Terrain.GRASSLAND, 10, met(), List.of(guard), town(0, HOME), town(1, TOWN))));
        assertEquals(1, taste(match(Faction.RAIDERS, Terrain.GRASSLAND, 10, met(), List.of(guard, unit(2, UnitType.MILITIA, 0, HOME),
                unit(3, UnitType.MILITIA, 0, HOME + 1)), town(0, HOME), town(1, TOWN))));
    }

    @Test
    void theEndermenWantRoom() {
        assertEquals(1, taste(match(Faction.ENDERMEN, Terrain.GRASSLAND, 10, met(), List.of(), town(0, HOME), town(1, TOWN))));
        assertEquals(-1, taste(match(Faction.ENDERMEN, Terrain.GRASSLAND, 10, met(), List.of(unit(1, UnitType.ENDERMAN, 1, TOWN - 2)), town(0, TOWN - 4), town(1, TOWN))));
    }

    // --- La maquina ---

    @Test
    void theComputerOpensItsBorderToWhoItLikes() {
        Match match = match(Faction.TAIGA, Terrain.GRASSLAND, 10, met().opening(0, 1, true), List.of(), town(0, HOME), town(1, TOWN));
        assertTrue(Bot.answer(match, 1).getLast().after().state().diplomacy().between(0, 1).stand(1).opens());
        Match hated = match(Faction.TAIGA, Terrain.GRASSLAND, 10, met().opening(0, 1, true).wronging(0, 1, 100), List.of(), town(0, HOME), town(1, TOWN));
        assertTrue(Bot.answer(hated, 1).stream().noneMatch(deed -> deed.after().state().diplomacy().between(0, 1).stand(1).opens()), "ni a cambio, si no lo soporta");
    }
}
