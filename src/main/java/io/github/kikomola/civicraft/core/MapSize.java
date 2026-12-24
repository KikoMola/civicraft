package io.github.kikomola.civicraft.core;

import java.util.Locale;

public enum MapSize {
    TINY(32, 20, 2, 3),
    SMALL(46, 28, 3, 5),
    STANDARD(62, 38, 4, 7),
    LARGE(78, 48, 6, 8),
    HUGE(96, 58, 8, 8);

    public static final int MIN_PLAYERS = 2;

    public final int cols;
    public final int rows;
    public final int defaultPlayers;
    public final int maxPlayers;

    MapSize(int cols, int rows, int defaultPlayers, int maxPlayers) {
        this.cols = cols;
        this.rows = rows;
        this.defaultPlayers = defaultPlayers;
        this.maxPlayers = maxPlayers;
    }

    public HexGrid grid() {
        return new HexGrid(cols, rows);
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
