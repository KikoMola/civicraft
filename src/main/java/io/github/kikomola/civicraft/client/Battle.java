package io.github.kikomola.civicraft.client;

import java.util.List;

import javax.annotation.Nullable;

import io.github.kikomola.civicraft.core.City;
import io.github.kikomola.civicraft.core.Strike;
import io.github.kikomola.civicraft.core.Unit;
import io.github.kikomola.civicraft.core.UnitType;
import net.minecraft.Util;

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

    final Strike strike;
    final Unit attacker;
    @Nullable
    final Unit defender;
    /** La ciudad atacada antes del golpe, si el objetivo es una ciudad. */
    @Nullable
    final City city;
    private final List<Integer> approach;
    private final long start = Util.getMillis();
    private boolean aimed;
    private boolean landed;

    /** @param approach casillas hasta la posicion de ataque, incluida la de salida */
    Battle(Strike strike, Unit attacker, @Nullable Unit defender, @Nullable City city, List<Integer> approach) {
        this.strike = strike;
        this.attacker = attacker;
        this.defender = defender;
        this.city = city;
        this.approach = approach;
    }

    /** Capturar a un civil no lleva golpe. */
    boolean isPeaceful() {
        return strike.captured() && city == null || isShooing();
    }

    /** Si solo aparta a un clerigo. */
    boolean isShooing() {
        return defender != null && city == null && defender.type() == UnitType.CLERIC && strike.pushedTo() >= 0;
    }

    /** Milisegundos desde que el atacante llega a su sitio hasta que alcanza al objetivo. */
    private long windup() {
        return isPeaceful() ? 450 : switch (attacker.type()) {
            case WARDEN -> 1900;
            case GHAST -> 1100;
            // El rayo va cambiando de color segun se carga.
            case GUARDIAN -> 1300;
            case ELDER_GUARDIAN -> 1800;
            case SNOW_GOLEM, BEAR_GUNNER, LLAMA, PATROL, SIEGE_BEAST, SKELETON, SPIDER_JOCKEY, SHULKER, PORTER -> 650;
            case HOGLIN, BRUTE_RIDER -> 550;
            case CREEPER -> 1100; // lo que tarda en hincharse
            case RAVAGER -> 700;
            default -> 450;
        };
    }

    /** Lo que dura el gesto de ataque entero. */
    private long gesture() {
        return attacker.type() == UnitType.WARDEN ? UnitModels.SONIC_BOOM_MILLIS : windup() + 250;
    }

    /** Si el atacante no se mueve de su sitio al golpear. */
    private boolean isStatic() {
        return attacker.type().isRanged() || attacker.type() == UnitType.WARDEN && !isPeaceful();
    }

    private long inPosition() {
        return start + (approach.size() - 1) * MILLIS_PER_TILE;
    }

    long impact() {
        return inPosition() + windup();
    }

    /** El warden necesita mas para terminar su animacion. */
    private long rest() {
        return attacker.type() == UnitType.WARDEN ? AFTERMATH + 300 : AFTERMATH;
    }

    private long end() {
        return impact() + rest();
    }

    boolean isOver() {
        return Util.getMillis() >= end();
    }

    boolean hasLanded() {
        return Util.getMillis() >= impact();
    }

    /** Verdadero una sola vez, cuando el atacante ya esta en su sitio y empieza el gesto. */
    boolean justAimed() {
        if (aimed || Util.getMillis() < inPosition()) {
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
        return Math.clamp((float) (Util.getMillis() - impact()) / rest(), 0, 1);
    }

    private boolean hasBeam() {
        return attacker.type() == UnitType.GUARDIAN || attacker.type() == UnitType.ELDER_GUARDIAN;
    }

    /** Lo cargado que esta el rayo de un guardian, de 0 a 1, o -1 si no hay rayo. Tras el impacto aun dura un instante. */
    float beam() {
        double t = (Util.getMillis() - inPosition()) / (double) windup();
        return hasBeam() && !isPeaceful() && t > 0.08 && t < 1.12 ? (float) Math.min(1, t) : -1;
    }

    /** Si hay algo volando hacia el objetivo, por donde va, de 0 a 1; si no, -1. */
    double projectile() {
        if (hasBeam()) {
            return -1;
        }
        double t = (Util.getMillis() - impact() + FLIGHT) / (double) FLIGHT;
        return attacker.type().isRanged() && !isPeaceful() && t > 0 && t < 1 ? t : -1;
    }

    Actor attackerNow() {
        long now = Util.getMillis();
        if (now < inPosition()) {
            double progress = (double) (now - start) / MILLIS_PER_TILE;
            int leg = Math.min((int) progress, approach.size() - 2);
            return new Actor(attacker, approach.get(leg), approach.get(leg + 1), progress - leg, true, 0, false, 0);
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

    Actor defenderNow() {
        float after = aftermath();
        boolean falls = city != null ? strike.captured() : strike.targetFalls();
        boolean facing = Util.getMillis() >= inPosition();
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
     */
    record Actor(Unit unit, int from, int to, double t, boolean walking, float strike, boolean hurt, float fall) {
        static Actor idle(Unit unit) {
            return new Actor(unit, unit.tile(), unit.tile(), 0, false, 0, false, 0);
        }
    }
}
