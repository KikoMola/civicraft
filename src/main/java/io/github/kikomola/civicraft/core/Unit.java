package io.github.kikomola.civicraft.core;

/** Unidad sobre el tablero. {@code movesLeft} se rellena al empezar cada turno. */
public record Unit(int id, UnitType type, int owner, int tile, int movesLeft, Order order, int health) {
    public static final int MAX_HEALTH = 100;

    public Unit(int id, UnitType type, int owner, int tile, int movesLeft) {
        this(id, type, owner, tile, movesLeft, Order.NONE, MAX_HEALTH);
    }

    public Unit movedTo(int newTile, int newMovesLeft) {
        return new Unit(id, type, owner, newTile, newMovesLeft, Order.NONE, health);
    }

    public Unit with(Order newOrder) {
        return new Unit(id, type, owner, tile, movesLeft, newOrder, health);
    }

    /** Recibe un golpe. Si dormia, se despierta. */
    Unit hurt(int damage) {
        return new Unit(id, type, owner, tile, movesLeft, Order.NONE, health - damage);
    }

    /** Pasa a manos de otro jugador, que no puede usarla hasta su proximo turno. */
    Unit capturedBy(int player) {
        return new Unit(id, type, player, tile, 0, Order.NONE, health);
    }

    /** Si no se ha movido ni ha atacado este turno. */
    boolean isRested() {
        return movesLeft == type.movement;
    }

    /** Empieza un turno: recupera los movimientos y algo de vida y, si no duerme, vuelve a esperar ordenes. */
    public Unit refreshed(int healing) {
        return new Unit(id, type, owner, tile, type.movement, order == Order.SLEEP ? order : Order.NONE,
                Math.min(MAX_HEALTH, health + healing));
    }

    /** Si aun puede hacer algo este turno y el jugador no le ha dicho que no. */
    public boolean needsOrders() {
        return movesLeft > 0 && order == Order.NONE;
    }
}
