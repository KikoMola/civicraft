package io.github.kikomola.civicraft.core;

import java.util.Locale;

/** Una carta: una ventaja que dura mientras este puesta en un hueco del gobierno. */
public enum Policy {
    /** Mas fuerza contra los barbaros, y las tropas ven mas lejos. */
    NIGHT_WATCH(Kind.WAR, Idea.PATROLS),
    /** Mas fuerza al defenderse. */
    DISCIPLINE(Kind.WAR, Idea.VILLAGE_CODE),
    /** Tropas mas baratas. */
    CONSCRIPTION(Kind.WAR, Idea.LEVIES),
    /** Mas tropas que no cobran. */
    SOLDIERS_PAY(Kind.WAR, Idea.MERCENARIES),
    /** En sus tierras, a sus unidades les da igual el terreno. */
    SUPPLY_LINES(Kind.WAR, Idea.LOGISTICS),
    /** Mas dano a las murallas. */
    SAPPERS(Kind.WAR, Idea.SIEGES),
    /** Ciudades mas fuertes. */
    PALACE_GUARD(Kind.WAR, Idea.ROYAL_GUARD),
    /** Esmeraldas al tomar una ciudad. */
    PLUNDER(Kind.WAR, Idea.TOTAL_WAR),

    /** Constructores mas baratos. */
    PUBLIC_WORKS(Kind.ECONOMY, Idea.VILLAGE_CODE),
    /** Mas esmeraldas por cada recurso. */
    TRADE_POSTS(Kind.ECONOMY, Idea.BARTER),
    /** Colonos mas baratos. */
    HOMESTEADS(Kind.ECONOMY, Idea.COLONIZATION),
    /** Mas esmeraldas por habitantes. */
    TAX_ROLLS(Kind.ECONOMY, Idea.CENSUS),
    /** Edificios mas baratos. */
    CRAFTSMEN(Kind.ECONOMY, Idea.GUILDS),
    /** Barrios mas baratos. */
    CITY_PLANNING(Kind.ECONOMY, Idea.URBANISM),
    /** Mas esmeraldas por mercado. */
    MARKET_DAYS(Kind.ECONOMY, Idea.FAIRS),
    /** Mas ciencia por campus. */
    SCHOLARS(Kind.ECONOMY, Idea.ENLIGHTENMENT),
    /** Los pasos hacia El End, mas baratos. */
    END_FUND(Kind.ECONOMY, Idea.END_RACE),

    /** Cada maravilla da de todo un poco. */
    LEGACY(Kind.WILD, Idea.LEGACY);

    /** Los huecos en los que cabe. */
    public enum Kind {
        WAR, ECONOMY,
        /** El hueco en el que cabe cualquiera; las cartas de esta clase solo van en el. */
        WILD;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public final Kind kind;
    /** La que la trae. */
    public final Idea idea;

    Policy(Kind kind, Idea idea) {
        this.kind = kind;
        this.idea = idea;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
