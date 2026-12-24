package io.github.kikomola.civicraft.core;

/**
 * Resultado de un ataque. El combate no tiene azar, asi que el mismo calculo sirve de prevision para el
 * jugador, para aplicarlo en el servidor y para contarselo a los clientes.
 *
 * @param attacker     unidad que ataca
 * @param from         casilla desde la que golpea, a la que antes se acerca si hace falta
 * @param target       casilla atacada
 * @param dealt        vida que pierde el objetivo o, si es una ciudad amurallada, su muralla
 * @param taken        vida que pierde el atacante
 * @param targetFalls  la unidad atacada muere o la ciudad se queda sin defensas
 * @param attackerFalls el atacante muere
 * @param captured     el civil o la ciudad cambia de manos
 * @param advances     el atacante ocupa la casilla atacada
 */
public record Strike(int attacker, int from, int target, int dealt, int taken, boolean targetFalls,
        boolean attackerFalls, boolean captured, boolean advances) {
    /** Dano entre dos fuerzas iguales. */
    private static final double EVEN_DAMAGE = 30;
    /** Diferencia de fuerza que multiplica el dano por 2,7. */
    private static final double SCALE = 25;
    /** Lo que suma a quien se defiende cada ventaja del terreno: colina y bosque. */
    private static final int COVER = 3;

    /** Lo que se tarda en representar cada casilla recorrida. */
    public static final long MILLIS_PER_TILE = 350;

    /**
     * Milisegundos desde que el atacante llega a su sitio hasta que alcanza al objetivo. Los clientes lo usan
     * para la animacion y el servidor para no tocar los bloques antes del impacto.
     */
    public static long windup(UnitType type) {
        return switch (type) {
            case WARDEN -> 1900;
            case GHAST -> 1100;
            // El rayo va cambiando de color segun se carga.
            case GUARDIAN -> 1300;
            case ELDER_GUARDIAN -> 1800;
            case SNOW_GOLEM -> 650;
            default -> 450;
        };
    }

    static int damage(int attack, int defense) {
        return Math.max(1, (int) Math.round(EVEN_DAMAGE * Math.exp((attack - defense) / SCALE)));
    }

    /** Fuerza de una unidad segun su estado: pierde un punto por cada diez de vida. */
    public static int strength(Unit unit) {
        return Math.max(1, unit.type().strength - (Unit.MAX_HEALTH - unit.health()) / 10);
    }

    static int cover(Tile tile) {
        return (tile.relief() == Relief.HILLS ? COVER : 0) + (tile.feature() == Feature.FOREST ? COVER : 0);
    }
}
