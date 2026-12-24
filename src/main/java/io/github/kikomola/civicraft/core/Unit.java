package io.github.kikomola.civicraft.core;

/** Unidad sobre el tablero. {@code movesLeft} se rellena al empezar cada turno. */
public record Unit(int id, UnitType type, int owner, int tile, int movesLeft, Order order) {
    public Unit(int id, UnitType type, int owner, int tile, int movesLeft) {
        this(id, type, owner, tile, movesLeft, Order.NONE);
    }

    public Unit movedTo(int newTile, int newMovesLeft) {
        return new Unit(id, type, owner, newTile, newMovesLeft);
    }

    public Unit with(Order newOrder) {
        return new Unit(id, type, owner, tile, movesLeft, newOrder);
    }

    /** Empieza un turno: recupera los movimientos y, si no duerme, vuelve a esperar ordenes. */
    public Unit refreshed() {
        return new Unit(id, type, owner, tile, type.movement, order == Order.SLEEP ? order : Order.NONE);
    }

    /** Si aun puede hacer algo este turno y el jugador no le ha dicho que no. */
    public boolean needsOrders() {
        return movesLeft > 0 && order == Order.NONE;
    }
}
