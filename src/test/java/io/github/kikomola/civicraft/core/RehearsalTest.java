package io.github.kikomola.civicraft.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.kikomola.civicraft.core.Rehearsal.Act;
import io.github.kikomola.civicraft.core.Rehearsal.Cast;
import io.github.kikomola.civicraft.core.Rehearsal.Role;
import io.github.kikomola.civicraft.core.Rehearsal.Scene;
import java.util.List;
import org.junit.jupiter.api.Test;

class RehearsalTest {
    private static final Role MILITIA = new Role(Faction.SAVANNA, UnitType.MILITIA, false);
    private static final Role TOWN = new Role(Faction.SAVANNA, null, false);
    private static final Role FORTRESS = new Role(Faction.SAVANNA, null, true);

    private static Role role(Faction faction, UnitType unit) {
        return new Role(faction, unit, false);
    }

    private static Rehearsal with(Role lead, Role rival, boolean mortal) {
        return Rehearsal.of(new Cast(World.OVERWORLD, lead, rival, mortal));
    }

    @Test
    void everyTroopCanBeSeenFighting() {
        for (World world : World.values()) {
            for (Faction faction : Faction.values()) {
                for (UnitType type : Rehearsal.roster(faction, world)) {
                    Rehearsal rehearsal = Rehearsal.of(new Cast(world, role(faction, type), MILITIA, false));
                    String who = world + " " + faction + " " + type;
                    assertEquals(!type.isCivilian(), rehearsal.acts().contains(Act.ATTACK), who);
                    assertTrue(rehearsal.acts().containsAll(List.of(Act.MARCH, Act.POISON, Act.LEVITATE)), who);
                    // A quien anda por el agua no puede ir a buscarle un miliciano.
                    assertEquals(!type.sails, rehearsal.acts().contains(Act.DEFEND), who);
                }
            }
        }
    }

    @Test
    void thereAreAsManyMonstersAsInTheCamps() {
        for (World world : World.values()) {
            assertEquals(Barbarians.monsters(world), Rehearsal.roster(Faction.BARBARIANS, world));
        }
        assertFalse(Rehearsal.roster(Faction.SIROCCO, World.END).stream().anyMatch(type -> type.sails));
        assertTrue(Rehearsal.roster(Faction.SIROCCO, World.OVERWORLD).containsAll(List.of(UnitType.CAMEL_SCOUT, UnitType.CAT, UnitType.SNIFFER, UnitType.DUNE_LANCER)));
    }

    @Test
    void theApproachGoesFromTheMarkToTheBlow() {
        Scene scene = with(role(Faction.SIROCCO, UnitType.CAT), MILITIA, false).play(Act.ATTACK);
        List<Integer> approach = scene.assault().approach();
        assertEquals(3, approach.size());
        assertEquals(scene.before().unit(0).tile(), approach.getFirst());
        assertEquals(scene.assault().strike().from(), approach.getLast());
        assertTrue(scene.after().unit(1).health() < Unit.MAX_HEALTH);
    }

    @Test
    void whoeverIsDyingFalls() {
        Role golem = role(Faction.SIROCCO, UnitType.IRON_GOLEM);
        assertNull(with(golem, MILITIA, true).play(Act.ATTACK).after().unit(1));
        assertNull(with(golem, MILITIA, true).play(Act.DEFEND).after().unit(0));
        assertNotNull(with(golem, MILITIA, false).play(Act.DEFEND).after().unit(0));
    }

    @Test
    void citiesLoseTheirWallsAndThenFall() {
        Role warden = role(Faction.SIROCCO, UnitType.WARDEN);
        assertEquals(City.BASE_WALLS, with(warden, FORTRESS, false).idle().cities().getFirst().walls());
        assertEquals(0, with(warden, FORTRESS, true).play(Act.ATTACK).after().cities().getFirst().walls());
        assertEquals(0, with(warden, TOWN, true).play(Act.ATTACK).after().cities().getFirst().owner());
        assertNull(with(warden, TOWN, false).play(Act.DEFEND));
    }

    @Test
    void shipsHaveWater() {
        Role elder = role(Faction.SIROCCO, UnitType.ELDER_GUARDIAN);
        assertTrue(with(elder, FORTRESS, false).acts().contains(Act.ATTACK));
        assertTrue(with(elder, elder, false).acts().containsAll(List.of(Act.ATTACK, Act.DEFEND, Act.MARCH, Act.UNITE)));
        assertFalse(with(elder, MILITIA, false).acts().contains(Act.RAZE));
        // Por el agua solo se llega volando.
        assertTrue(with(role(Faction.MEADOW, UnitType.BEES), elder, false).acts().contains(Act.ATTACK));
        assertFalse(with(MILITIA, elder, false).acts().contains(Act.ATTACK));
    }

    @Test
    void unionsMakeHerdsAndMounts() {
        Unit herd = with(role(Faction.TAIGA, UnitType.WOLVES), MILITIA, false).play(Act.UNITE).after().unit(0);
        assertTrue(herd.herd());
        assertEquals(UnitType.DUNE_LANCER, with(role(Faction.SIROCCO, UnitType.DUNE_LANCER), MILITIA, false).play(Act.UNITE).after().unit(0).type());
        assertEquals(UnitType.DUNE_LANCER, with(role(Faction.SIROCCO, UnitType.CAMEL_SCOUT), MILITIA, false).play(Act.UNITE).after().unit(0).type());
        assertNull(with(role(Faction.SIROCCO, UnitType.SETTLER), MILITIA, false).play(Act.UNITE));
    }

    @Test
    void someActsAreForSomeOnly() {
        assertNotNull(with(role(Faction.SIROCCO, UnitType.WARDEN), MILITIA, false).play(Act.EMERGE));
        assertNull(with(MILITIA, MILITIA, false).play(Act.EMERGE));
        assertNull(with(role(Faction.SIROCCO, UnitType.CLERIC), MILITIA, false).play(Act.PREACH));
        Scene sermon = with(role(Faction.SIROCCO, UnitType.CLERIC), TOWN, false).play(Act.PREACH);
        assertNotEquals(sermon.before().cities().getFirst().faith(), sermon.after().cities().getFirst().faith());
        assertEquals(Victory.SCIENTIFIC, with(MILITIA, TOWN, false).play(Act.DEPART).race().outcome().victory());
        assertTrue(with(MILITIA, MILITIA, false).play(Act.RAZE).after().camps().isEmpty());
        assertNull(with(role(Faction.BARBARIANS, UnitType.ZOMBIE), MILITIA, false).play(Act.RAZE));
    }

    @Test
    void castsWithTheSameSceneryShareIt() {
        Role cat = role(Faction.SIROCCO, UnitType.CAT);
        assertEquals(new Cast(World.NETHER, cat, MILITIA, false).decor(), new Cast(World.NETHER, cat, FORTRESS, true).decor());
    }
}
