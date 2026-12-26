package io.github.kikomola.civicraft.core;

import java.util.Locale;

/** Cada una de las reglas que explica la enciclopedia, en el orden en el que conviene leerlas. */
public enum Topic {
    START, CONTROLS, TURNS, EXPLORING, CITIES, PRODUCTION, DISTRICTS, WONDERS, LAND, ECONOMY, SCIENCE, CULTURE, GOVERNMENT, DIPLOMACY, DEALS, ROUTES, CITY_STATES, COMBAT, SIEGE, AIRCRAFT, UNIONS, BOATS, RELIGION, VICTORY,
    WORLD, RIVALS, BARBARIANS;

    /** Si tiene algo que contar en un mundo. */
    public boolean fits(World world) {
        return this != BOATS || world.hasSeas();
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
