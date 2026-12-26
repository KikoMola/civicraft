package io.github.kikomola.civicraft.client;

import java.util.List;
import java.util.stream.Stream;

import javax.annotation.Nullable;

import io.github.kikomola.civicraft.core.City;
import io.github.kikomola.civicraft.core.Strike;
import io.github.kikomola.civicraft.core.Unit;
import io.github.kikomola.civicraft.core.UnitType;

/**
 * Representacion de un ataque: el atacante se acerca, golpea y el objetivo lo encaja. El estado de la partida ya
 * es el posterior, asi que aqui se guarda como estaban los contendientes para dibujarlos hasta el impacto.
 */
final class Battle {
    /** Lo que se tarda en recorrer cada casilla. */
    static final long MILLIS_PER_TILE = 350;
    /** Lo que se ve tras el impacto: caidas, retroceso y entrada en la casilla ganada. */
    private static final long AFTERMATH = 900;
    /** Lo que tarda un proyectil en llegar. */
    private static final long FLIGHT = 450;
    /** Lo que tarda en ponerse en marcha quien sale de un nido, y lo que tarda por casilla. */
    private static final long TAKEOFF = 700;
    private static final long CRUISE = 130;
    /** A que distancia de su objetivo dispara un wither, en casillas. El dragon le pasa por encima. */
    private static final double STANDOFF = 1.7;
    /** Lo que duran fuera los colmillos de un invocador. */
    private static final long FANGS = 700;

    final Strike strike;
    /** {@code null} si dispara una ciudad. */
    @Nullable
    final Unit attacker;
    /** La barca desde la que asalta la costa, como estaba antes, o {@code null} si pisa tierra. */
    @Nullable
    final Unit boat;
    /** A quien pertenece quien ataca, o -1 si no se sabe. */
    final int owner;
    @Nullable
    final Unit defender;
    /** A quien alcanza ademas del objetivo, si alcanza a alguien. */
    @Nullable
    final Unit second;
    /** La ciudad atacada antes del golpe, si el objetivo es una ciudad. */
    @Nullable
    final City city;
    /** El wither que sale al paso de quien ataca, si hay alguno. */
    @Nullable
    final Unit guard;
    /** Casillas que hay entre quien ataca y su objetivo. */
    private final int reach;
    private final List<Integer> approach;
    private final long start = Clock.now();
    private boolean aimed;
    private boolean landed;

    /** @param approach casillas hasta la posicion de ataque, incluida la de salida */
    Battle(Strike strike, @Nullable Unit attacker, int owner, @Nullable Unit defender, @Nullable Unit second, @Nullable City city, @Nullable Unit guard, int reach,
            List<Integer> approach) {
        this.strike = strike;
        boolean raid = attacker != null && attacker.type().isTransport();
        boat = raid ? attacker : null;
        this.attacker = raid ? attacker.cargo().movedTo(strike.from(), 0) : attacker;
        this.owner = owner;
        this.defender = defender;
        this.second = second;
        this.city = city;
        this.guard = guard;
        this.reach = Math.max(1, reach);
        this.approach = approach;
    }

    private boolean is(UnitType type) {
        return attacker != null && attacker.type() == type;
    }

    /** Si una unidad toma parte y hay que dibujarla como estaba. */
    boolean involves(Unit unit) {
        return Stream.of(attacker, boat, defender, second, guard).anyMatch(one -> one != null && one.id() == unit.id());
    }

    /** Capturar a un civil no lleva golpe. */
    boolean isPeaceful() {
        return strike.captured() && city == null || isShooing();
    }

    /** Si solo aparta a un clerigo. */
    boolean isShooing() {
        return defender != null && city == null && defender.type() == UnitType.CLERIC && strike.pushedTo() >= 0;
    }

    /** Si quien ataca sale de su nido, descarga y vuelve a el. */
    boolean isSortie() {
        return attacker != null && attacker.type().isAircraft() && !isPeaceful();
    }

    /** Hasta donde llega del camino a su objetivo, de 0 a 1. */
    private double stop() {
        return is(UnitType.DRAGON) ? 1 : Math.max(0, 1 - STANDOFF / reach);
    }

    /** Milisegundos desde que el atacante llega a su sitio hasta que alcanza al objetivo. */
    private long windup() {
        return isSortie() ? TAKEOFF + CRUISE * reach : isPeaceful() ? 450 : attacker == null ? 800 : switch (attacker.type()) {
            case WARDEN -> 1900;
            case GHAST -> 1100;
            // El rayo va cambiando de color segun se carga.
            case GUARDIAN -> 1300;
            case ELDER_GUARDIAN -> 1800;
            case SNOW_GOLEM, BEAR_GUNNER, LLAMA, PATROL, SIEGE_BEAST, SKELETON, SPIDER_JOCKEY, SHULKER, PORTER -> 650;
            case HOGLIN, BRUTE_RIDER -> 550;
            case WITCH, BREEZE -> 650;
            case EVOKER -> 1200;
            case CREEPER -> 1100; // lo que tarda en hincharse
            case RAVAGER -> 700;
            default -> 450;
        };
    }

    /** Lo que dura el gesto de ataque entero. */
    private long gesture() {
        return is(UnitType.WARDEN) ? UnitModels.SONIC_BOOM_MILLIS : windup() + 250;
    }

    /** Si el atacante no se mueve de su sitio al golpear. */
    private boolean isStatic() {
        return attacker.type().isRanged() || is(UnitType.WARDEN) && !isPeaceful();
    }

    private long inPosition() {
        return start + (approach.size() - 1) * MILLIS_PER_TILE;
    }

    long impact() {
        return inPosition() + windup();
    }

    /** El warden necesita mas para terminar su animacion, y quien ha salido de un nido tiene que volver. */
    private long rest() {
        return isSortie() ? TAKEOFF + CRUISE * reach : is(UnitType.WARDEN) ? AFTERMATH + 300 : AFTERMATH;
    }

    private long end() {
        return impact() + rest();
    }

    boolean isOver() {
        return Clock.now() >= end();
    }

    boolean hasLanded() {
        return Clock.now() >= impact();
    }

    /** Verdadero una sola vez, cuando el atacante ya esta en su sitio y empieza el gesto. */
    boolean justAimed() {
        if (aimed || Clock.now() < inPosition()) {
            return false;
        }
        aimed = true;
        return true;
    }

    /** Verdadero una sola vez, en el primer fotograma tras el impacto. */
    boolean justLanded() {
        if (landed || !hasLanded()) {
            return false;
        }
        landed = true;
        return true;
    }

    /** Tiempo desde el impacto hasta el final, de 0 a 1. */
    float aftermath() {
        return Math.clamp((float) (Clock.now() - impact()) / rest(), 0, 1);
    }

    private boolean hasBeam() {
        return is(UnitType.GUARDIAN) || is(UnitType.ELDER_GUARDIAN);
    }

    /** Lo cargado que esta el rayo de un guardian, de 0 a 1, o -1 si no hay rayo. Tras el impacto aun dura un instante. */
    float beam() {
        double t = (Clock.now() - inPosition()) / (double) windup();
        return hasBeam() && !isPeaceful() && t > 0.08 && t < 1.12 ? (float) Math.min(1, t) : -1;
    }

    /** Si hay algo volando hacia el objetivo, por donde va, de 0 a 1; si no, -1. */
    double projectile() {
        return projectile(0);
    }

    /** Lo mismo con otro que saliera antes. @param lead milisegundos que le saca */
    double projectile(long lead) {
        if (hasBeam() || is(UnitType.EVOKER) || is(UnitType.DRAGON)) {
            return -1;
        }
        double t = (Clock.now() + lead - impact() + FLIGHT) / (double) FLIGHT;
        return (attacker == null || attacker.type().isRanged()) && !isPeaceful() && t > 0 && t < 1 ? t : -1;
    }

    /**
     * Lo que llevan fuera los colmillos que salen en un punto de la linea, de 0 a 1, o -1 si no estan. Se cierran a mitad.
     *
     * @param share parte del camino entre quien los invoca, 0, y el objetivo, 1. Detras de el sigue la cuenta
     */
    float fangs(double share) {
        double t = (Clock.now() - impact() + FANGS / 2.0 + (1 - share) * FANGS) / FANGS;
        return is(UnitType.EVOKER) && !isPeaceful() && t > 0 && t < 1 ? (float) t : -1;
    }

    /** Quien dispara, o la casilla de la que sale el disparo, puesto en un punto del camino hasta el objetivo. */
    Actor along(double t) {
        double way = isSortie() ? stop() + (1 - stop()) * t : t;
        return new Actor(attacker != null ? attacker : defender, strike.from(), strike.target(), way, false, 0, false, 0);
    }

    /** Quien ha salido de su nido: va, descarga y vuelve. Si lo derriban, cae alli mismo. */
    private Actor sortie() {
        double ahead = Math.clamp((double) (Clock.now() - inPosition()) / windup(), 0, 1);
        float after = aftermath();
        float shot = Math.clamp((Clock.now() - impact() + 350) / 700F, 0, 1);
        boolean hurt = strike.taken() > 0 && after > 0 && after < 0.2;
        if (after == 0) {
            return new Actor(attacker, strike.from(), strike.target(), stop() * smooth(ahead), false, shot, hurt, 0, altitude(ahead));
        }
        if (strike.attackerFalls()) {
            return new Actor(attacker, strike.from(), strike.target(), stop(), false, 0, hurt, after, 1 - after);
        }
        return new Actor(attacker, strike.target(), strike.from(), 1 - stop() + stop() * smooth(after), false, after < 0.2 ? shot : 0, hurt, 0, altitude(1 - after));
    }

    /** El wither que le sale al paso: se adelanta, dispara y vuelve. */
    Actor guardNow() {
        double ahead = Math.clamp((double) (Clock.now() - inPosition()) / windup(), 0, 1);
        float after = aftermath();
        double t = 0.55 * smooth(after == 0 ? Math.max(0, 2 * ahead - 1) : 1 - after);
        float shot = Math.clamp((Clock.now() - impact() + 350) / 700F, 0, 1);
        return new Actor(guard, guard.tile(), strike.target(), t, false, after < 0.3 ? shot : 0, false, 0, (float) Math.min(1, 3 * t));
    }

    private static double smooth(double t) {
        return t * t * (3 - 2 * t);
    }

    /** Cuanto se ha elevado quien vuela de un sitio a otro, de 0 a 1. @param t lo que lleva del viaje, o lo que le queda */
    private static float altitude(double t) {
        return (float) smooth(Math.min(1, 4 * t));
    }

    /** La otra victima: solo se entera cuando llega el golpe. */
    Actor secondNow() {
        float after = aftermath();
        return new Actor(second, second.tile(), second.tile(), 0, false, 0, after > 0 && after < 0.3, strike.splash() >= second.health() ? after : 0);
    }

    Actor attackerNow() {
        long now = Clock.now();
        if (isSortie()) {
            return sortie();
        }
        if (now < inPosition()) {
            double progress = (double) (now - start) / MILLIS_PER_TILE;
            return Actor.travelling(boat != null ? boat : attacker, approach, progress);
        }
        float after = aftermath();
        float swing = isPeaceful() ? 0 : Math.clamp((float) (now - inPosition()) / gesture(), 0, 1);
        boolean enters = strike.advances();
        double lunge = enters ? after : 0;
        if (!isStatic()) {
            double reach = Math.clamp((double) (now - inPosition()) / windup(), 0, 1);
            lunge = after == 0 ? 0.5 * reach * reach : enters ? 0.5 + 0.5 * after : 0.5 * (1 - after);
        }
        return new Actor(attacker, strike.from(), strike.target(), lunge, false, swing,
                strike.taken() > 0 && after > 0 && after < 0.3, strike.attackerFalls() ? after : 0);
    }

    /** La barca de quien asalta, vacia mientras el pelea, o {@code null} si aun va en ella. */
    @Nullable
    Actor boatNow() {
        return boat == null || Clock.now() < inPosition() ? null : Actor.idle(boat.movedTo(strike.from(), 0).carrying(null));
    }

    Actor defenderNow() {
        float after = aftermath();
        boolean falls = city != null ? strike.captured() : strike.targetFalls();
        boolean facing = Clock.now() >= inPosition();
        if (strike.pushedTo() >= 0 && after > 0) {
            // Retrocede sin dejar de mirar a quien le ha empujado.
            return new Actor(defender, strike.pushedTo(), defender.tile(), 1 - Math.min(1, after * 2), false, 0, strike.dealt() > 0 && after < 0.3, 0);
        }
        return new Actor(defender, defender.tile(), facing && city == null ? strike.from() : defender.tile(), 0, false, 0,
                city == null && strike.dealt() > 0 && after > 0 && after < 0.3, falls ? after : 0);
    }

    /**
     * Unidad tal como hay que dibujarla ahora.
     *
     * @param to     casilla hacia la que mira
     * @param t      avance de {@code from} a {@code to}, de 0 a 1
     * @param strike avance de su gesto de ataque, de 0 (ninguno) a 1
     * @param hurt   si acaba de encajar un golpe
     * @param fall   avance de su caida, de 0 (en pie) a 1
     * @param lift   cuanto se ha elevado del suelo si vive en un nido, de 0 a 1
     */
    record Actor(Unit unit, int from, int to, double t, boolean walking, float strike, boolean hurt, float fall, float lift) {
        Actor(Unit unit, int from, int to, double t, boolean walking, float strike, boolean hurt, float fall) {
            this(unit, from, to, t, walking, strike, hurt, fall, 0);
        }

        /** De una casilla a la siguiente de su camino. @param leg por que paso va, con decimales */
        static Actor travelling(Unit unit, List<Integer> path, double progress) {
            int leg = Math.min((int) progress, path.size() - 2);
            float lift = unit.type().isAircraft() ? (float) smooth(Math.min(1, Math.min(progress, path.size() - 1 - progress))) : 0;
            return new Actor(unit, path.get(leg), path.get(leg + 1), progress - leg, true, 0, false, 0, lift);
        }

        static Actor idle(Unit unit) {
            return new Actor(unit, unit.tile(), unit.tile(), 0, false, 0, false, 0);
        }
    }
}
