package io.github.kikomola.civicraft.core;

import java.util.Locale;

/** Lo que un pueblo le puede decir a otro. */
public enum Parley {
    DECLARE_WAR,
    /** Ofrecer la paz o, si ya la ha ofrecido el otro, firmarla. */
    OFFER_PEACE,
    REFUSE_PEACE,
    /** Firmar el trato que ha propuesto el otro. */
    ACCEPT_DEAL,
    /** Rechazar el trato del otro, o retirar el propio. */
    REFUSE_DEAL,
    /** Ante todos. Sin haberlo hecho antes, una guerra es por sorpresa. */
    DENOUNCE,
    /** Dejar de ser amigos o aliados antes de tiempo. */
    PART,
    OPEN_BORDERS,
    CLOSE_BORDERS,
    /** Hacerle un regalo a una ciudad-estado. */
    GIFT;

    /** Si tiene sentido decirselo a una ciudad-estado: con ellas no hay tratos ni denuncias. */
    public boolean suitsCityStates() {
        return this == DECLARE_WAR || this == OFFER_PEACE || this == GIFT;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
