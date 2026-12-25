package io.github.kikomola.civicraft.core;

import java.util.ArrayList;
import java.util.List;

/**
 * Como se llevan entre si los pueblos. Solo hay relacion entre los que ya se conocen. Los barbaros no hablan con nadie.
 *
 * @param footing   como estan dos pueblos mientras no digan otra cosa
 * @param relations las de cada pareja, una vez que se han encontrado
 */
public record Diplomacy(Footing footing, List<Relation> relations) {
    public enum Footing {
        /** Los que se encuentran estan en paz. */
        PEACE,
        /** Los que se encuentran estan en guerra, pero pueden firmar la paz. Asi siguen las partidas de antes de que la hubiera. */
        WAR,
        /** Todos contra todos hasta el final. */
        TOTAL_WAR
    }

    public static final Diplomacy PEACE = new Diplomacy(Footing.PEACE, List.of());
    public static final Diplomacy WAR = new Diplomacy(Footing.WAR, List.of());
    public static final Diplomacy TOTAL_WAR = new Diplomacy(Footing.TOTAL_WAR, List.of());

    public Diplomacy {
        relations = List.copyOf(relations);
    }

    /** Si en esta partida se puede hablar con los demas. */
    public boolean hasTalks() {
        return footing != Footing.TOTAL_WAR;
    }

    /** La relacion entre dos pueblos, o {@code null} si aun no se conocen. */
    public Relation between(int one, int other) {
        for (Relation relation : relations) {
            if (relation.involves(one) && relation.involves(other) && one != other) {
                return relation;
            }
        }
        return null;
    }

    public boolean haveMet(int one, int other) {
        return between(one, other) != null;
    }

    /** Si dos pueblos pueden atacarse. Con los barbaros, siempre. */
    public boolean atWar(int one, int other) {
        if (one == other) {
            return false;
        }
        Relation relation = isWild(one, other) ? null : between(one, other);
        return relation != null ? relation.war() : isWild(one, other) || footing != Footing.PEACE;
    }

    /** Los pueblos con los que esta en guerra uno, de los que conoce. */
    public List<Integer> enemies(int player) {
        return relations.stream().filter(relation -> relation.war() && relation.involves(player)).map(relation -> relation.other(player)).toList();
    }

    /** Si un pueblo no deja entrar en su territorio a las tropas de otro. A quien ataca no hay frontera que lo pare. */
    public boolean closes(int owner, int visitor) {
        if (owner == visitor || isWild(owner, visitor) || atWar(owner, visitor)) {
            return false;
        }
        Relation relation = between(owner, visitor);
        return relation == null || !relation.stand(owner).opens();
    }

    private static boolean isWild(int one, int other) {
        return one == Barbarians.OWNER || other == Barbarians.OWNER;
    }

    // --- Lo que se puede hacer ---

    /** Que impide a un pueblo declararle la guerra a otro con el que esta en paz, o {@code null} si puede. */
    public Relation.Problem warProblem(int player, int rival, int turn) {
        Relation relation = between(player, rival);
        return relation == null ? Relation.Problem.UNKNOWN : relation.truceLeft(turn) > 0 ? Relation.Problem.TRUCE : null;
    }

    /** Que impide a un pueblo ofrecerle la paz a otro con el que esta en guerra, o {@code null} si puede. */
    public Relation.Problem peaceProblem(int player, int rival, int turn) {
        Relation relation = between(player, rival);
        if (!hasTalks()) {
            return Relation.Problem.TOTAL_WAR;
        }
        if (relation == null) {
            return Relation.Problem.UNKNOWN;
        }
        if (relation.isAsking(rival)) {
            return null; // basta con decir que si
        }
        int refused = relation.stand(rival).refused();
        return turn - relation.since() < Relation.FIRST_TALKS ? Relation.Problem.TOO_SOON
                : relation.isAsking(player) || refused > 0 && turn - refused < Relation.OFFER ? Relation.Problem.WAITING : null;
    }

    private Diplomacy with(Relation next) {
        List<Relation> all = new ArrayList<>(relations);
        all.removeIf(relation -> relation.low() == next.low() && relation.high() == next.high());
        all.add(next);
        all.sort((a, b) -> a.low() != b.low() ? a.low() - b.low() : a.high() - b.high()); // que el orden no dependa de quien hable antes
        return new Diplomacy(footing, all);
    }

    /** Dos pueblos se encuentran. */
    Diplomacy meeting(int one, int other, int turn) {
        return haveMet(one, other) ? this : with(Relation.of(one, other, footing != Footing.PEACE, turn));
    }

    /** Un pueblo le declara la guerra a otro, o nada si no puede. */
    Diplomacy declaring(int player, int rival, int turn) {
        return atWar(player, rival) || warProblem(player, rival, turn) != null ? this : with(between(player, rival).atWar(player, turn));
    }

    /** Como estaria todo si dos pueblos se hicieran la guerra, puedan declararsela ahora o no. */
    public Diplomacy inWar(int one, int other) {
        return with(Relation.of(one, other, true, 0));
    }

    /** Un pueblo le ofrece la paz a otro. Si el otro ya se la habia ofrecido, queda firmada. */
    Diplomacy asking(int player, int rival, int turn) {
        if (!atWar(player, rival) || peaceProblem(player, rival, turn) != null) {
            return this;
        }
        Relation relation = between(player, rival);
        return with(relation.isAsking(rival) ? relation.atPeace(turn)
                : relation.with(player, new Relation.Stand(false, turn, relation.stand(player).refused())));
    }

    /** Un pueblo rechaza la paz que le ofrece otro. */
    Diplomacy refusing(int player, int rival, int turn) {
        Relation relation = between(player, rival);
        if (relation == null || !relation.isAsking(rival)) {
            return this;
        }
        return with(relation.with(rival, new Relation.Stand(false, 0, relation.stand(rival).refused()))
                .with(player, new Relation.Stand(false, relation.stand(player).asked(), turn)));
    }

    /** Un pueblo abre o cierra sus fronteras a otro con el que esta en paz. */
    Diplomacy opening(int player, int guest, boolean open) {
        Relation relation = between(player, guest);
        if (relation == null || relation.war() || relation.stand(player).opens() == open) {
            return this;
        }
        return with(relation.with(player, new Relation.Stand(open, 0, 0)));
    }

    /** Empieza un turno. */
    Diplomacy refreshed(int turn) {
        List<Relation> next = relations.stream().map(relation -> relation.refreshed(turn)).toList();
        return next.equals(relations) ? this : new Diplomacy(footing, next);
    }

    /** Lo que sabe un jugador: lo suyo, y en que estan entre si los pueblos que conoce. */
    Diplomacy seenBy(int player) {
        return new Diplomacy(footing, relations.stream().filter(relation -> relation.involves(player)
                        || haveMet(player, relation.low()) && haveMet(player, relation.high()))
                .map(relation -> relation.involves(player) ? relation : relation.inPublic()).toList());
    }
}
