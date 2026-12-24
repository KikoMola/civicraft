package io.github.kikomola.civicraft.core;

import java.util.Locale;

public enum Relief {
    FLAT, HILLS, MOUNTAIN;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
