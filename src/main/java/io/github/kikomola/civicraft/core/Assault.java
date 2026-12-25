package io.github.kikomola.civicraft.core;

import java.util.List;
import java.util.function.IntPredicate;

/**
 * Un ataque tal y como se le cuenta a alguien. Lleva al atacante porque quien lo recibe puede no haberlo visto venir.
 *
 * @param attacker la unidad antes de atacar, o {@code null} si dispara una ciudad
 * @param approach casillas por las que se acerca, de la primera que se ve a la de ataque
 */
public record Assault(Strike strike, Unit attacker, List<Integer> approach) {
    public Assault {
        approach = List.copyOf(approach);
    }

    Assault seenBy(IntPredicate visible) {
        Trail trail = new Trail(attacker.id(), approach).seenBy(visible);
        return new Assault(strike, attacker, trail == null ? List.of(strike.from()) : trail.path());
    }
}
