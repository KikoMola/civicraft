package io.github.kikomola.civicraft.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.UUID;
import java.util.function.IntPredicate;

import org.junit.jupiter.api.Test;

class TableTest {
    private static final UUID ANA = new UUID(0, 1);
    private static final UUID LEO = new UUID(0, 2);
    private static final UUID EVA = new UUID(0, 3);
    private static final IntPredicate ALL = player -> true;

    private static Table both() {
        return Table.of(3).join(ANA, "Ana", ALL).join(LEO, "Leo", ALL);
    }

    @Test
    void newcomersTakeTheFirstFreeSeat() {
        Table table = both();
        assertEquals(0, table.seatOf(ANA));
        assertEquals(1, table.seatOf(LEO));
        assertEquals(Table.OBSERVER, table.seatOf(EVA));
        assertTrue(table.seats().get(2).isFree());
    }

    @Test
    void whenItIsFullTheRestWatch() {
        Table table = Table.of(1).join(ANA, "Ana", ALL);
        assertSame(table, table.join(LEO, "Leo", ALL));
        assertEquals(Table.OBSERVER, table.seatOf(LEO));
    }

    @Test
    void nobodyIsGivenAnEliminatedPlayer() {
        Table table = Table.of(3).join(ANA, "Ana", player -> player != 0);
        assertEquals(1, table.seatOf(ANA));
    }

    @Test
    void theirSeatIsKeptForThemWhileAway() {
        Table table = both().leave(ANA).join(EVA, "Eva", ALL);
        assertEquals(2, table.seatOf(EVA));
        assertFalse(table.seats().getFirst().present());
        // Vuelve con otro nombre: cuenta quien es, no como se llama.
        table = table.join(ANA, "Anita", ALL);
        assertEquals(0, table.seatOf(ANA));
        assertEquals("Anita", table.seats().getFirst().name());
        assertTrue(table.seats().getFirst().present());
    }

    @Test
    void theOwnerOfTheWorldKeepsTheirSeatWithAnotherAccount() {
        Table alone = Table.of(3).join(ANA, "Ana", ALL).sit(ANA, "Ana", 1).empty();
        Table table = alone.joinAsOwner(EVA, "Eva", ALL);
        assertEquals(1, table.seatOf(EVA));
        assertEquals(Table.OBSERVER, table.seatOf(ANA));
        assertEquals(1, alone.joinAsOwner(ANA, "Ana", ALL).seatOf(ANA));
        // Con mas gente en la mesa no se sabe cual era: no se le quita el sitio a nadie.
        assertEquals(2, both().empty().joinAsOwner(EVA, "Eva", ALL).seatOf(EVA));
        assertEquals(0, Table.of(2).joinAsOwner(EVA, "Eva", ALL).seatOf(EVA));
    }

    @Test
    void theTurnWaitsForEveryonePresent() {
        Table table = both();
        assertFalse(table.isDone(ALL));
        table = table.ready(0, true);
        assertEquals(List.of(1), table.awaited(ALL));
        assertFalse(table.isDone(ALL));
        assertTrue(table.ready(1, true).isDone(ALL));
        assertFalse(table.ready(1, true).ready(0, false).isDone(ALL), "se lo ha pensado mejor");
    }

    @Test
    void aNewTurnStartsWithNobodyDone() {
        Table table = both().ready(0, true).ready(1, true).newTurn();
        assertEquals(List.of(0, 1), table.awaited(ALL));
        assertEquals(both(), table);
    }

    @Test
    void onePersonAloneDoesNotWait() {
        assertTrue(Table.of(4).join(ANA, "Ana", ALL).ready(0, true).isDone(ALL));
    }

    @Test
    void nobodyWaitsForThoseWhoLeaveOrFall() {
        Table table = both().ready(0, true);
        assertTrue(table.leave(LEO).isDone(ALL));
        assertTrue(table.isDone(player -> player != 1));
        assertFalse(table.leave(LEO).join(LEO, "Leo", ALL).isDone(ALL), "ha vuelto");
    }

    @Test
    void anEmptyTableNeverPasses() {
        assertFalse(Table.of(2).isDone(ALL));
        assertFalse(both().ready(0, true).leave(ANA).leave(LEO).isDone(ALL));
        assertFalse(both().ready(0, true).ready(1, true).empty().isDone(ALL));
    }

    @Test
    void sittingSomewhereElseLeavesTheOldSeat() {
        Table table = both().ready(0, true).sit(ANA, "Ana", 2);
        assertEquals(2, table.seatOf(ANA));
        assertTrue(table.seats().getFirst().isFree());
        assertFalse(table.seats().get(2).ready(), "su turno es otro");
    }

    @Test
    void sittingWhereSomeoneIsSwapsThem() {
        Table table = both().sit(ANA, "Ana", 1);
        assertEquals(1, table.seatOf(ANA));
        assertEquals(0, table.seatOf(LEO));
        assertTrue(table.seats().getFirst().present());
    }

    @Test
    void seatsThatDoNotExistChangeNothing() {
        Table table = both();
        assertSame(table, table.sit(ANA, "Ana", 3));
        assertSame(table, table.sit(ANA, "Ana", -1));
        assertSame(table, table.sit(ANA, "Ana", 0));
        assertSame(table, table.free(7));
    }

    @Test
    void aFreedSeatGoesToTheNext() {
        Table table = both().free(0);
        assertEquals(Table.OBSERVER, table.seatOf(ANA));
        assertEquals(0, table.join(EVA, "Eva", ALL).seatOf(EVA));
    }

    @Test
    void othersOnlyLearnTheNames() {
        Table table = both().anonymous();
        assertEquals("Ana", table.seats().getFirst().name());
        assertNull(table.seats().getFirst().person());
        assertEquals(2, table.playing(ALL));
    }

    @Test
    void whenOnlyTheFallenRemainTheyKeepTheTurnsGoing() {
        Table table = both();
        assertEquals(List.of(0), table.awaited(player -> player == 0), "mientras juegue alguien, no se les espera");
        assertFalse(table.isDone(player -> false));
        assertTrue(table.ready(0, true).ready(1, true).isDone(player -> false));
    }
}
