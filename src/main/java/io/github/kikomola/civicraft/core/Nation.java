package io.github.kikomola.civicraft.core;

import java.util.Set;

/**
 * Todo lo que un pueblo aporta a sus ciudades, sean cuales sean.
 *
 * @param capital casilla de su capital, o -1 si no tiene
 * @param supplied las ciudades a las que llega una ruta de otra de las suyas
 */
public record Nation(Faction faction, Research research, Culture culture, int capital, Set<Integer> supplied) {
    /** Uno sin ideas ni capital. */
    static Nation of(Faction faction, Research research) {
        return new Nation(faction, research, Culture.NONE, -1, Set.of());
    }

    /** Lo que da de mas de cada cosa una ciudad por ser la capital. */
    int bonus(City city) {
        return city.tile() == capital ? culture.capitalYield() : 0;
    }

    /** Comida que le mandan las ciudades-estado. */
    int larder(City city) {
        return culture.larder(city.tile() == capital);
    }

    /** Ciencia que le mandan. */
    int lore(City city) {
        return city.tile() == capital ? culture.lore() : 0;
    }

    /** Comida y produccion que le llegan de otra ciudad propia. */
    int goods(City city) {
        return supplied.contains(city.tile()) ? Caravan.GOODS : 0;
    }
}
