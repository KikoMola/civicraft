package io.github.kikomola.civicraft.core;

/**
 * Resultado de un ataque. El combate no tiene azar, asi que el mismo calculo sirve de prevision para el
 * jugador, para aplicarlo en el servidor y para contarselo a los clientes.
 *
 * @param attacker     unidad que ataca, o -1 si dispara una ciudad
 * @param from         casilla desde la que golpea, a la que antes se acerca si hace falta
 * @param target       casilla atacada
 * @param dealt        vida que pierde el objetivo o, si es una ciudad amurallada, su muralla
 * @param taken        vida que pierde el atacante
 * @param targetFalls  la unidad atacada muere o la ciudad se queda sin defensas
 * @param attackerFalls el atacante muere
 * @param captured     el civil o la ciudad cambia de manos
 * @param advances     el atacante ocupa la casilla atacada
 * @param pushedTo     casilla a la que sale empujada la unidad atacada, o -1
 * @param behind       casilla de otra unidad a la que tambien alcanza, o -1
 * @param splash       vida que pierde esa otra
 */
public record Strike(int attacker, int from, int target, int dealt, int taken, boolean targetFalls,
        boolean attackerFalls, boolean captured, boolean advances, int pushedTo, int behind, int splash) {
    /** Un ataque que solo alcanza a su objetivo. */
    public Strike(int attacker, int from, int target, int dealt, int taken, boolean targetFalls, boolean attackerFalls, boolean captured, boolean advances,
            int pushedTo) {
        this(attacker, from, target, dealt, taken, targetFalls, attackerFalls, captured, advances, pushedTo, -1, 0);
    }

    /** Dano entre dos fuerzas iguales. */
    private static final double EVEN_DAMAGE = 30;
    /** Diferencia de fuerza que multiplica el dano por 2,7. */
    private static final double SCALE = 25;
    /** Lo que suma a quien se defiende cada ventaja del terreno: colina y bosque. */
    private static final int COVER = 3;
    /** Fuerza que gana una tropa cuando son dos. */
    public static final int HERD = 8;

    /** Si no lo hace una unidad, sino una ciudad o su cuartel. */
    public boolean isVolley() {
        return attacker < 0;
    }

    static int damage(int attack, int defense) {
        return Math.max(1, (int) Math.round(EVEN_DAMAGE * Math.exp((attack - defense) / SCALE)));
    }

    /** Fuerza de una unidad segun su estado: pierde un punto por cada diez de vida, salvo que no sienta las heridas. {@link GameState#strength} cuenta ademas donde esta. */
    static int strength(Unit unit) {
        return Math.max(1, unit.type().strength + unit.protection() + (unit.herd() ? HERD : 0) + (unit.trained() ? Unit.TRAINING : 0)
                - (unit.type().trait == UnitType.Trait.RELENTLESS ? 0 : (Unit.MAX_HEALTH - unit.health()) / 10));
    }

    /** Fuerza que da una casilla a quien se defiende en ella. */
    public static int cover(Tile tile) {
        return (tile.relief() == Relief.HILLS ? COVER : 0) + (tile.feature() == Feature.FOREST ? COVER : 0);
    }
}
