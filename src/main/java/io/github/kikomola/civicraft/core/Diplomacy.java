package io.github.kikomola.civicraft.core;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;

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
        return relation == null || !relation.isOpen(owner);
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

    /** Que impide a un pueblo denunciar a otro, o {@code null} si puede. */
    public Relation.Problem denounceProblem(int player, int rival) {
        Relation relation = between(player, rival);
        return !hasTalks() ? Relation.Problem.TOTAL_WAR : relation == null ? Relation.Problem.UNKNOWN
                : relation.war() || relation.stand(player).denounced() > 0 ? Relation.Problem.WAITING : null;
    }

    /** Lo justificada que estaria una guerra. @param threat si el rival esta a punto de ganar */
    public Relation.Cause cause(int player, int rival, int turn, boolean threat) {
        Relation relation = between(player, rival);
        Relation.Stand stand = relation == null ? Relation.Stand.NEUTRAL : relation.stand(player);
        return threat || stand.grudge() >= Relation.JUST ? Relation.Cause.JUST
                : stand.denounced() > 0 && turn - stand.denounced() >= Relation.NOTICE ? Relation.Cause.FORMAL : Relation.Cause.SURPRISE;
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
                : relation.with(player, relation.stand(player).asking(turn)));
    }

    /** Un pueblo rechaza la paz que le ofrece otro. */
    Diplomacy refusing(int player, int rival, int turn) {
        Relation relation = between(player, rival);
        if (relation == null || !relation.isAsking(rival)) {
            return this;
        }
        return with(relation.with(rival, relation.stand(rival).asking(0))
                .with(player, relation.stand(player).refusing(turn)));
    }

    /** Un pueblo abre o cierra sus fronteras a otro con el que esta en paz. */
    Diplomacy opening(int player, int guest, boolean open) {
        Relation relation = between(player, guest);
        if (relation == null || relation.war() || relation.stand(player).opens() == open) {
            return this;
        }
        return with(relation.with(player, relation.stand(player).opening(open)));
    }

    /** Un pueblo le propone un trato a otro. Sustituye a cualquier otro que hubiera sobre la mesa. */
    Diplomacy offering(Deal deal) {
        Relation relation = between(deal.from(), deal.to());
        return with(relation.with(relation.trade().offering(deal)));
    }

    /** Un pueblo no acepta el trato que le propone otro, o retira el suyo. */
    Diplomacy declining(int player, int rival, int turn) {
        Relation relation = between(player, rival);
        Deal offer = relation == null ? null : relation.trade().offer();
        if (offer == null) {
            return this;
        }
        Diplomacy next = with(relation.with(relation.trade().offering(null)));
        return offer.from() == player ? next : next.with(next.between(player, rival).with(player, relation.stand(player).refusing(turn)));
    }

    /** Dos pueblos cierran un trato. Si estaban en guerra, desde ahora estan en paz. */
    Diplomacy signing(Deal deal, int turn) {
        Relation relation = between(deal.from(), deal.to());
        relation = relation.war() ? relation.atPeace(turn) : relation;
        relation = relation.with(relation.trade().signing(deal, turn));
        for (int player : new int[] {deal.from(), deal.to()}) {
            relation = relation.with(player, relation.stand(player).thanking(deal.favor(player)));
        }
        return with(relation);
    }

    /** Sin los pactos que ya no se pueden cumplir. */
    Diplomacy without(Predicate<Deal.Pact> broken) {
        Diplomacy next = this;
        for (Relation relation : relations) {
            Relation.Trade trade = relation.trade();
            if (trade.pacts().stream().anyMatch(broken)) {
                next = next.with(relation.with(new Relation.Trade(trade.offer(), trade.pacts().stream().filter(broken.negate()).toList(), trade.signed())));
            }
        }
        return next;
    }

    /** Lo que un pueblo recibe de los demas cada turno por lo pactado o, si no, lo que les da. */
    Stream<Article> pacts(int player, boolean incoming) {
        return relations.stream().filter(relation -> relation.involves(player)).flatMap(relation -> relation.trade().pacts().stream())
                .filter(pact -> pact.giver() == player != incoming).map(Deal.Pact::article);
    }

    /** Un pueblo denuncia a otro ante todos. */
    Diplomacy denouncing(int player, int rival, int turn) {
        Relation relation = between(player, rival);
        return denounceProblem(player, rival) != null ? this : with(relation.with(player, relation.stand(player).denouncing(turn)));
    }

    /** Un pueblo le hace algo a otro, que se lo guarda. Los demas que conozcan a los dos, la mitad, salvo quien se alegre porque lucha contra el. */
    Diplomacy wronging(int culprit, int victim, int grievances) {
        if (!hasTalks() || grievances <= 0 || culprit == victim) {
            return this;
        }
        Diplomacy next = this;
        for (Relation relation : relations) {
            if (relation.involves(culprit)) {
                int witness = relation.other(culprit);
                int share = witness == victim ? grievances : haveMet(witness, victim) && !atWar(witness, victim) ? grievances / 2 : 0;
                next = share == 0 ? next : next.with(relation.with(witness, relation.stand(witness).resenting(relation.stand(witness).grudge() + share)));
            }
        }
        return next;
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
