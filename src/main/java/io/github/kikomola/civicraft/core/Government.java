package io.github.kikomola.civicraft.core;

import java.util.Locale;

/** Como se gobierna un pueblo: cuantas cartas de cada clase caben y una ventaja propia. */
public enum Government {
    /** Con el que empiezan todos. */
    TRIBE(null, 1, 1, 0),
    /** La capital da mas de todo. */
    AUTOCRACY(Idea.FIRST_GOVERNMENTS, 2, 1, 0),
    /** Tropas mas fuertes cuerpo a cuerpo. */
    OLIGARCHY(Idea.FIRST_GOVERNMENTS, 1, 1, 1),
    /** Edificios mas baratos. */
    REPUBLIC(Idea.FIRST_GOVERNMENTS, 0, 2, 1),
    /** Las murallas se reparan antes y cada ciudad mantiene una tropa mas. */
    MONARCHY(Idea.KINGDOMS, 3, 1, 1),
    /** Clerigos a mitad de precio. */
    THEOCRACY(Idea.KINGDOMS, 1, 2, 2),
    /** Pagar con esmeraldas sale mas barato. */
    MERCHANT_LEAGUE(Idea.KINGDOMS, 1, 3, 1);

    /** La que lo trae, o {@code null}. */
    public final Idea idea;
    public final int war;
    public final int economy;
    public final int wild;

    Government(Idea idea, int war, int economy, int wild) {
        this.idea = idea;
        this.war = war;
        this.economy = economy;
        this.wild = wild;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
