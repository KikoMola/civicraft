package io.github.kikomola.civicraft.core;

/**
 * Todo lo que un pueblo aporta a sus ciudades, sean cuales sean.
 *
 * @param capital casilla de su capital, o -1 si no tiene
 */
public record Nation(Faction faction, Research research, Culture culture, int capital) {
    /** Uno sin ideas ni capital. */
    static Nation of(Faction faction, Research research) {
        return new Nation(faction, research, Culture.NONE, -1);
    }

    /** Lo que da de mas de cada cosa una ciudad por ser la capital. */
    int bonus(City city) {
        return city.tile() == capital ? culture.capitalYield() : 0;
    }
}
