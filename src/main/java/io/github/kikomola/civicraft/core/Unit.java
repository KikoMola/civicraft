package io.github.kikomola.civicraft.core;

/**
 * Unidad sobre el tablero. {@code movesLeft} se rellena al empezar cada turno.
 *
 * @param charges obras o sermones que le quedan a un constructor o a un clerigo
 * @param cargo   unidad que lleva a bordo, o {@code null}. Mientras navega no esta en el tablero
 */
public record Unit(int id, UnitType type, int owner, int tile, int movesLeft, Order order, int health, int charges, Unit cargo) {
    public static final int MAX_HEALTH = 100;

    public Unit(int id, UnitType type, int owner, int tile, int movesLeft) {
        this(id, type, owner, tile, movesLeft, Order.NONE, MAX_HEALTH);
    }

    Unit(int id, UnitType type, int owner, int tile, int movesLeft, Order order, int health) {
        this(id, type, owner, tile, movesLeft, order, health, type.charges(), null);
    }

    public Unit movedTo(int newTile, int newMovesLeft) {
        return new Unit(id, type, owner, newTile, newMovesLeft, Order.NONE, health, charges,
                cargo == null ? null : cargo.movedTo(newTile, cargo.movesLeft));
    }

    public Unit with(Order newOrder) {
        return new Unit(id, type, owner, tile, movesLeft, newOrder, health, charges, cargo);
    }

    /** Recibe un golpe. Si dormia o exploraba, lo deja. */
    Unit hurt(int damage) {
        return new Unit(id, type, owner, tile, movesLeft, Order.NONE, health - damage, charges, cargo);
    }

    /** Pasa a manos de otro jugador con lo que lleve a bordo. No puede usarla hasta su proximo turno. */
    Unit capturedBy(int player) {
        return new Unit(id, type, player, tile, 0, Order.NONE, health, charges, cargo == null ? null : cargo.capturedBy(player));
    }

    /** Ha dedicado el turno a una obra o a predicar. */
    Unit worked(int newCharges) {
        return new Unit(id, type, owner, tile, 0, Order.NONE, health, newCharges, cargo);
    }

    /** Ha dedicado el turno a saquear, y se repone con lo que ha encontrado. */
    Unit fed(int healing) {
        return new Unit(id, type, owner, tile, 0, Order.NONE, Math.min(MAX_HEALTH, health + healing), charges, cargo);
    }

    /** Sube a bordo a una unidad, que gasta su turno en ello, o deja la barca vacia. Vuelve a esperar ordenes. */
    public Unit carrying(Unit passenger) {
        return new Unit(id, type, owner, tile, movesLeft, Order.NONE, health, charges,
                passenger == null ? null : passenger.movedTo(tile, 0));
    }

    /** Si no se ha movido ni ha atacado este turno. */
    boolean isRested() {
        return movesLeft == type.movement;
    }

    /**
     * Empieza un turno: recupera los movimientos y algo de vida y, si no duerme ni explora, vuelve a esperar ordenes.
     * A bordo no se cura nadie.
     */
    public Unit refreshed(int healing) {
        return new Unit(id, type, owner, tile, type.movement, order == Order.SKIP ? Order.NONE : order,
                Math.min(MAX_HEALTH, health + healing), charges, cargo == null ? null : cargo.refreshed(0));
    }

    /** Si aun puede hacer algo este turno y el jugador no le ha dicho que no. */
    public boolean needsOrders() {
        return movesLeft > 0 && order == Order.NONE;
    }
}
