package io.github.kikomola.civicraft.core;

import java.util.Locale;

/** Lo que un pueblo le puede decir a otro. */
public enum Parley {
    DECLARE_WAR,
    /** Ofrecer la paz o, si ya la ha ofrecido el otro, firmarla. */
    OFFER_PEACE,
    REFUSE_PEACE,
    OPEN_BORDERS,
    CLOSE_BORDERS;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
