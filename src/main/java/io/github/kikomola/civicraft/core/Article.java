package io.github.kikomola.civicraft.core;

import java.util.Locale;

/**
 * Algo que un pueblo le da a otro en un {@link Deal trato}.
 *
 * @param value cuantas esmeraldas, el recurso, la casilla de la ciudad o contra quien es la guerra, segun lo que sea
 */
public record Article(Kind kind, int value) {
    public enum Kind {
        /** De una vez. */
        EMERALDS(Idea.BARTER, false),
        /** Esmeraldas cada turno mientras dure el trato. */
        TRIBUTE(Idea.BARTER, true),
        /** Un yacimiento de un recurso estrategico, mientras dure el trato. */
        RESOURCE(Idea.BARTER, true),
        /** Todo lo que ha explorado. */
        MAPS(Idea.BARTER, false),
        /** Dejar pasar por su tierra, sin poder echarse atras mientras dure el trato. */
        BORDERS(Idea.FIRST_GOVERNMENTS, true),
        CITY(Idea.CENSUS, false),
        /** Declarar la guerra a otro pueblo contra el que ya lucha quien lo pide. */
        WAR(Idea.MERCENARIES, false),
        /** Hacerse amigos o aliados. No lo da uno: es de los dos. */
        BOND(Idea.FIRST_GOVERNMENTS, false);

        /** La que tiene que saber quien lo propone. */
        public final Idea idea;
        /** Si dura {@link Deal#TERM} turnos en vez de darse de una vez. */
        public final boolean lasting;

        Kind(Idea idea, boolean lasting) {
            this.idea = idea;
            this.lasting = lasting;
        }

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    static Article resource(Resource resource) {
        return new Article(Kind.RESOURCE, resource.ordinal());
    }

    public static Article bond(Bond.Kind kind) {
        return new Article(Kind.BOND, kind.ordinal());
    }

    /** Lo que los uniria, si es que se trata de eso. */
    public Bond.Kind bond() {
        return kind == Kind.BOND && value >= 0 && value < Bond.Kind.values().length ? Bond.Kind.values()[value] : null;
    }

    /** La idea que tiene que conocer quien lo propone. */
    public Idea idea() {
        return bond() == null ? kind.idea : bond().idea;
    }

    /** El recurso del que se trata, si es que es uno. */
    public Resource resource() {
        return value >= 0 && value < Resource.values().length ? Resource.values()[value] : Resource.NONE;
    }

    /** Lo que vale para cualquiera, en esmeraldas. Con esto se mide un favor. */
    int tariff() {
        return switch (kind) {
            case EMERALDS -> value;
            case TRIBUTE -> value * 12;
            case RESOURCE -> 40;
            case MAPS -> 15;
            case BORDERS -> 10;
            case CITY -> 250;
            case WAR -> 100;
            case BOND -> 0;
        };
    }
}
