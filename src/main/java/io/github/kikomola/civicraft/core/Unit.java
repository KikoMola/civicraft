package io.github.kikomola.civicraft.core;

/**
 * Unidad sobre el tablero. {@code movesLeft} se rellena al empezar cada turno.
 *
 * @param charges obras que le quedan a un constructor
 */
public record Unit(int id, UnitType type, int owner, int tile, int movesLeft, Order order, int health, int charges) {
    public static final int MAX_HEALTH = 100;

    public Unit(int id, UnitType type, int owner, int tile, int movesLeft) {
        this(id, type, owner, tile, movesLeft, Order.NONE, MAX_HEALTH);
    }

    Unit(int id, UnitType type, int owner, int tile, int movesLeft, Order order, int health) {
        this(id, type, owner, tile, movesLeft, order, health, type.charges());
    }

    public Unit movedTo(int newTile, int newMovesLeft) {
        return new Unit(id, type, owner, newTile, newMovesLeft, Order.NONE, health, charges);
    }

    public Unit with(Order newOrder) {
        return new Unit(id, type, owner, tile, movesLeft, newOrder, health, charges);
    }

    /** Recibe un golpe. Si dormia o exploraba, lo deja. */
    Unit hurt(int damage) {
        return new Unit(id, type, owner, tile, movesLeft, Order.NONE, health - damage, charges);
    }

    /** Pasa a manos de otro jugador, que no puede usarla hasta su proximo turno. */
    Unit capturedBy(int player) {
        return new Unit(id, type, player, tile, 0, Order.NONE, health, charges);
    }

    /** Ha dedicado el turno a una obra. */
    Unit worked(int newCharges) {
        return new Unit(id, type, owner, tile, 0, Order.NONE, health, newCharges);
    }

    /** Ha dedicado el turno a saquear, y se repone con lo que ha encontrado. */
    Unit fed(int healing) {
        return new Unit(id, type, owner, tile, 0, Order.NONE, Math.min(MAX_HEALTH, health + healing), charges);
    }

    /** Si no se ha movido ni ha atacado este turno. */
    boolean isRested() {
        return movesLeft == type.movement;
    }

    /** Empieza un turno: recupera los movimientos y algo de vida y, si no duerme ni explora, vuelve a esperar ordenes. */
    public Unit refreshed(int healing) {
        return new Unit(id, type, owner, tile, type.movement, order == Order.SKIP ? Order.NONE : order,
                Math.min(MAX_HEALTH, health + healing), charges);
    }

    /** Si aun puede hacer algo este turno y el jugador no le ha dicho que no. */
    public boolean needsOrders() {
        return movesLeft > 0 && order == Order.NONE;
    }
}
