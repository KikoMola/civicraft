package io.github.kikomola.civicraft.core;

/**
 * Unidad sobre el tablero. {@code movesLeft} se rellena al empezar cada turno.
 *
 * @param charges obras o sermones que le quedan a un constructor o a un clerigo
 * @param cargo   unidad que lleva a bordo, o {@code null}. Mientras navega no esta en el tablero
 * @param poison  turnos de veneno que le quedan: mientras dure, pierde vida en vez de recuperarla
 * @param herd    si son dos tropas iguales que luchan como una
 * @param struck  si ya ha atacado este turno. Casi siempre da igual, porque atacar gasta todo el movimiento
 * @param adrift si levita: al empezar el siguiente turno solo podra dar un paso
 * @param goal   casilla a la que va por su cuenta, o -1 si no esta de camino a ninguna
 * @param armor  la que lleva puesta, de 0 a {@link #BEST_ARMOR}. Va con ella, y no con lo que sabe su jugador, porque se ve
 * @param trained si salio de una ciudad con academia militar
 */
public record Unit(int id, UnitType type, int owner, int tile, int movesLeft, Order order, int health, int charges, Unit cargo,
        int poison, boolean herd, boolean struck, boolean adrift, int goal, int armor, boolean trained) {
    public static final int MAX_HEALTH = 100;
    /** Turnos que dura el veneno y vida que quita en cada uno. Como en Minecraft, nunca mata. */
    static final int POISON_TURNS = 2;
    public static final int POISON_DAMAGE = 10;
    /** Fuerza que gana para siempre quien se forma en una academia. */
    public static final int TRAINING = 4;
    private static final int NOWHERE = -1;
    /** Ninguna, de hierro, de diamante y de netherita. */
    static final int[] ARMOR_STRENGTH = {0, 2, 5, 8};
    public static final int BEST_ARMOR = ARMOR_STRENGTH.length - 1;

    public Unit {
        order = order == Order.TRAVEL && goal < 0 ? Order.NONE : order;
        goal = order == Order.TRAVEL ? goal : NOWHERE;
    }

    public Unit(int id, UnitType type, int owner, int tile, int movesLeft) {
        this(id, type, owner, tile, movesLeft, Order.NONE, MAX_HEALTH);
    }

    Unit(int id, UnitType type, int owner, int tile, int movesLeft, Order order, int health, int charges, Unit cargo) {
        this(id, type, owner, tile, movesLeft, order, health, charges, cargo, 0, false, false, false, NOWHERE, 0, false);
    }

    Unit(int id, UnitType type, int owner, int tile, int movesLeft, Order order, int health) {
        this(id, type, owner, tile, movesLeft, order, health, type.charges(), null);
    }

    public Unit movedTo(int newTile, int newMovesLeft) {
        return new Unit(id, type, owner, newTile, newMovesLeft, Order.NONE, health, charges,
                cargo == null ? null : cargo.movedTo(newTile, cargo.movesLeft), poison, herd, struck, adrift, goal, armor, trained);
    }

    public Unit with(Order newOrder) {
        return new Unit(id, type, owner, tile, movesLeft, newOrder, health, charges, cargo, poison, herd, struck, adrift, goal, armor, trained);
    }

    /** Se pone en camino a una casilla, aunque tarde varios turnos. */
    Unit heading(int destination) {
        return new Unit(id, type, owner, tile, movesLeft, Order.TRAVEL, health, charges, cargo, poison, herd, struck, adrift, destination, armor, trained);
    }

    /** Va y viene por su cuenta, sin movimientos que gastar en otra cosa. */
    Unit trading() {
        return new Unit(id, type, owner, tile, 0, Order.TRADE, health, charges, cargo, poison, herd, struck, adrift, goal, armor, trained);
    }

    /** Recibe un golpe. Si dormia, exploraba o iba de camino, lo deja; un comerciante sigue con su ruta. */
    Unit hurt(int damage) {
        return new Unit(id, type, owner, tile, movesLeft, order == Order.TRADE ? order : Order.NONE, health - damage, charges, cargo, poison, herd, struck, adrift, goal, armor, trained);
    }

    /** Se queda con parte de la vida de otra. */
    Unit healed(int amount) {
        return new Unit(id, type, owner, tile, movesLeft, order, Math.min(MAX_HEALTH, health + amount), charges, cargo, poison, herd, struck, adrift, goal, armor, trained);
    }

    /** Se queda flotando. */
    Unit lifted() {
        return new Unit(id, type, owner, tile, movesLeft, order, health, charges, cargo, poison, herd, struck, true, goal, armor, trained);
    }

    /** Ha atacado, y le quedan esos puntos de movimiento. */
    Unit striking(int left) {
        return new Unit(id, type, owner, tile, left, Order.NONE, health, charges, cargo, poison, herd, true, adrift, goal, armor, trained);
    }

    /** Le queda veneno en la herida. */
    Unit poisoned() {
        return new Unit(id, type, owner, tile, movesLeft, order, health, charges, cargo, POISON_TURNS, herd, struck, adrift, goal, armor, trained);
    }

    /** Dos como ella que luchan como una. */
    Unit doubled() {
        return new Unit(id, type, owner, tile, movesLeft, order, health, charges, cargo, poison, true, struck, adrift, goal, armor, trained);
    }

    /** Pasa a manos de otro jugador con lo que lleve a bordo. No puede usarla hasta su proximo turno. */
    Unit capturedBy(int player) {
        return new Unit(id, type, player, tile, 0, Order.NONE, health, charges, cargo == null ? null : cargo.capturedBy(player), poison, herd, struck, adrift, goal, armor, trained);
    }

    /** Ha dedicado el turno a una obra o a predicar. */
    Unit worked(int newCharges) {
        return new Unit(id, type, owner, tile, 0, Order.NONE, health, newCharges, cargo, poison, herd, struck, adrift, goal, armor, trained);
    }

    /** Ha dedicado el turno a saquear, y se repone con lo que ha encontrado, tambien del veneno. */
    Unit fed(int healing) {
        return new Unit(id, type, owner, tile, 0, Order.NONE, Math.min(MAX_HEALTH, health + healing), charges, cargo, 0, herd, struck, adrift, goal, armor, trained);
    }

    /** Sube a bordo a una unidad, que gasta su turno en ello, o deja la barca vacia. Vuelve a esperar ordenes. */
    public Unit carrying(Unit passenger) {
        return new Unit(id, type, owner, tile, movesLeft, Order.NONE, health, charges,
                passenger == null ? null : passenger.movedTo(tile, 0), poison, herd, struck, adrift, goal, armor, trained);
    }

    /** Fuerza que le da su armadura. */
    public int protection() {
        return ARMOR_STRENGTH[armor];
    }

    /** Recien salida de la academia. */
    Unit graduated() {
        return new Unit(id, type, owner, tile, movesLeft, order, health, charges, cargo, poison, herd, struck, adrift, goal, armor, true);
    }

    /** Con la armadura que sepa hacer su pueblo. Los civiles y los exploradores van ligeros. */
    Unit wearing(int newArmor) {
        int fitting = type.isTroop() ? newArmor : 0;
        return fitting == armor ? this : new Unit(id, type, owner, tile, movesLeft, order, health, charges, cargo, poison, herd, struck, adrift, goal, fitting, trained);
    }

    /**
     * Empieza un turno: recupera los movimientos y algo de vida y, si no duerme, explora ni va de camino, vuelve a esperar ordenes.
     * A bordo no se cura nadie, y con veneno, tampoco.
     *
     * @param movement los puntos que tiene un turno entero
     */
    Unit refreshed(int healing, int movement) {
        return new Unit(id, type, owner, tile, order == Order.TRADE ? 0 : adrift ? 1 : movement, order == Order.SKIP ? Order.NONE : order,
                poison > 0 ? Math.max(1, health - POISON_DAMAGE) : Math.min(MAX_HEALTH, health + healing), charges,
                cargo == null ? null : cargo.refreshed(0, cargo.type.movement), Math.max(0, poison - 1), herd, false, false, goal, armor, trained);
    }

    /** Si aun puede hacer algo este turno y el jugador no le ha dicho que no. */
    public boolean needsOrders() {
        return movesLeft > 0 && order == Order.NONE;
    }
}
