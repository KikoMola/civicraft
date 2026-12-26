package io.github.kikomola.civicraft.core;

import java.util.Collections;
import java.util.List;

/**
 * Los oficios de las {@link CityState ciudades-estado} que ayudan a un pueblo, tantas veces como ciudades haya.
 *
 * @param friends los de sus amigas, incluidas las que protege
 * @param wards   los de las que protege
 */
public record Patronage(List<CityState.Trade> friends, List<CityState.Trade> wards) {
    public static final Patronage NONE = new Patronage(List.of(), List.of());

    public Patronage {
        friends = List.copyOf(friends);
        wards = List.copyOf(wards);
    }

    int friends(CityState.Trade trade) {
        return Collections.frequency(friends, trade);
    }

    int wards(CityState.Trade trade) {
        return Collections.frequency(wards, trade);
    }
}
