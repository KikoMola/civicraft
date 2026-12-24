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
    static final long MILLIS_PER_TILE = 350;
    /** Lo que se ve tras el impacto: caidas, retroceso y entrada en la casilla ganada. */
    private static final long AFTERMATH = 900;

    final Strike strike;
    final Unit attacker;
    @Nullable
    final Unit defender;
    /** La ciudad atacada antes del golpe, si el objetivo es una ciudad. */
    @Nullable
    final City city;
    private final List<Integer> approach;
    private final long start = Util.getMillis();
    private boolean landed;

    /** @param approach casillas hasta la posicion de ataque, incluida la de salida */
    Battle(Strike strike, Unit attacker, @Nullable Unit defender, @Nullable City city, List<Integer> approach) {
        this.strike = strike;
        this.attacker = attacker;
        this.defender = defender;
        this.city = city;
        this.approach = approach;
    }

    /** Milisegundos desde que el atacante llega a su sitio hasta que alcanza al objetivo. */
    private static long windup(UnitType type) {
        return type.isRanged() ? 650 : 450;
    }

    private long inPosition() {
        return start + (approach.size() - 1) * MILLIS_PER_TILE;
    }

    long impact() {
        return inPosition() + windup(attacker.type());
    }

    private long end() {
        return impact() + AFTERMATH;
    }

    boolean isOver() {
        return Util.getMillis() >= end();
    }

    boolean hasLanded() {
        return Util.getMillis() >= impact();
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
        return Math.clamp((float) (Util.getMillis() - impact()) / AFTERMATH, 0, 1);
    }

    /** Si hay algo volando hacia el objetivo, por donde va, de 0 a 1; si no, -1. */
    double projectile() {
        double t = (Util.getMillis() - inPosition() - 200) / (windup(attacker.type()) - 200.0);
        return attacker.type().isRanged() && !strike.captured() && t > 0 && t < 1 ? t : -1;
    }

    Actor attackerNow() {
        long now = Util.getMillis();
        if (now < inPosition()) {
            double progress = (double) (now - start) / MILLIS_PER_TILE;
            int leg = Math.min((int) progress, approach.size() - 2);
            return new Actor(attacker, approach.get(leg), approach.get(leg + 1), progress - leg, true, 0, false, 0);
        }
        float after = aftermath();
        float swing = Math.clamp((float) (now - inPosition()) / (windup(attacker.type()) + 250), 0, 1);
        boolean enters = strike.targetFalls() && !attacker.type().isRanged();
        double lunge = 0;
        if (!attacker.type().isRanged()) {
            double reach = Math.clamp((double) (now - inPosition()) / windup(attacker.type()), 0, 1);
            lunge = after == 0 ? 0.5 * reach * reach : enters ? 0.5 + 0.5 * after : 0.5 * (1 - after);
        }
        return new Actor(attacker, strike.from(), strike.target(), lunge, false, swing,
                strike.taken() > 0 && after > 0 && after < 0.3, strike.attackerFalls() ? after : 0);
    }

    Actor defenderNow() {
        float after = aftermath();
        boolean falls = city != null ? strike.captured() : strike.targetFalls();
        boolean facing = Util.getMillis() >= inPosition();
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
