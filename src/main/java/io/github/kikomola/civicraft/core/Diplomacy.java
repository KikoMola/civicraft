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
 * @param courts    a quien le tiene ley cada ciudad-estado. La que no aparezca no se la tiene a nadie
 */
public record Diplomacy(Footing footing, List<Relation> relations, List<Court> courts) {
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
        courts = List.copyOf(courts);
    }

    Diplomacy(Footing footing, List<Relation> relations) {
        this(footing, relations, List.of());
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
        return relation == null || !relation.isOpen(owner) && !isFriend(visitor, owner);
    }

    private static boolean isWild(int one, int other) {
        return one == Barbarians.OWNER || other == Barbarians.OWNER;
    }

    // --- Lo que se puede hacer ---

    /** Que impide a un pueblo declararle la guerra a otro con el que esta en paz, o {@code null} si puede. */
    public Relation.Problem warProblem(int player, int rival, int turn) {
        Relation relation = between(player, rival);
        return relation == null ? Relation.Problem.UNKNOWN : relation.bond() != null ? Relation.Problem.FRIENDS
                : relation.truceLeft(turn) > 0 ? Relation.Problem.TRUCE : null;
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
                : relation.bond() != null ? Relation.Problem.FRIENDS : relation.war() || relation.stand(player).denounced() > 0 ? Relation.Problem.WAITING : null;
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
        return new Diplomacy(footing, all, courts);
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
        relation = deal.bond() == null ? relation : relation.with(Bond.of(deal.bond(), turn));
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

    // --- Ciudades-estado ---

    /** A quien le tiene ley una ciudad-estado. */
    public Court court(int owner) {
        return courts.stream().filter(court -> court.owner() == owner).findFirst().orElseGet(() -> Court.of(owner));
    }

    /** Si una ciudad-estado es amiga de un pueblo. */
    public boolean isFriend(int player, int owner) {
        return CityState.is(owner) && court(owner).isFriend(player);
    }

    /** Las ciudades-estado que protege un pueblo. */
    public List<Integer> wards(int player) {
        return courts.stream().filter(court -> court.patron() == player).map(Court::owner).toList();
    }

    Diplomacy with(Court next) {
        if (next.equals(court(next.owner()))) {
            return this;
        }
        List<Court> all = new ArrayList<>(courts);
        all.removeIf(court -> court.owner() == next.owner());
        all.add(next);
        all.sort((a, b) -> a.owner() - b.owner());
        return new Diplomacy(footing, relations, all);
    }

    /** Sin las ciudades-estado que ya no lo son. */
    Diplomacy keeping(Predicate<Court> alive) {
        return courts.stream().allMatch(alive) ? this : new Diplomacy(footing, relations, courts.stream().filter(alive).toList());
    }

    /** Un pueblo ataca a una ciudad-estado, que ya no quiere saber nada de el. A las demas que lo conozcan tampoco les hace gracia. */
    Diplomacy slighting(int player, int victim, int turn) {
        Diplomacy next = with(court(victim).forsaking(player, turn));
        for (Court court : courts) {
            next = court.owner() == victim ? next : next.with(court.earning(player, -Math.min(Court.SLIGHT, court.favor(player)), turn));
        }
        // Quien la protegia tiene con que justificar una guerra.
        int patron = court(victim).patron();
        Relation relation = patron == player ? null : between(patron, player);
        return relation == null ? next : next.with(relation.with(patron, relation.stand(patron).resenting(Math.max(Relation.JUST, next.between(patron, player).stand(patron).grudge()))));
    }

    /** Un pueblo se queda con una ciudad-estado. @param bought si ha sido por las buenas: a sus otros amigos no les hace gracia */
    Diplomacy taking(int player, int owner, int turn, boolean bought) {
        Diplomacy next = this;
        for (Relation relation : bought ? relations : List.<Relation>of()) {
            int friend = relation.involves(player) ? relation.other(player) : -1;
            if (friend >= 0 && isFriend(friend, owner)) {
                next = next.with(relation.with(friend, relation.stand(friend).resenting(relation.stand(friend).grudge() + Court.JEALOUSY)));
            }
        }
        return next.with(court(owner).fallen(player, turn));
    }

    /** Una ciudad-estado vuelve a ser libre, en paz con todos y agradecida a un pueblo. */
    Diplomacy freeing(int player, int owner, int turn) {
        Diplomacy next = this;
        for (Relation relation : relations) {
            next = relation.involves(owner) ? next.with(Relation.of(relation.low(), relation.high(), false, turn)) : next;
        }
        return next.meeting(player, owner, turn).with(Court.of(owner).earning(player, Court.GRATITUDE, turn));
    }

    /** Una ciudad-estado entra en la guerra de otro. */
    Diplomacy enlisting(int owner, Court.Hire hire, int turn) {
        Diplomacy next = meeting(owner, hire.foe(), turn);
        return next.with(next.between(owner, hire.foe()).atWar(-1, turn)).with(court(owner).forsaking(hire.foe(), turn).with(hire));
    }

    /** Se acaba la guerra a sueldo de una ciudad-estado. */
    Diplomacy dismissing(int owner, int turn) {
        Relation relation = between(owner, court(owner).hire().foe());
        Diplomacy next = with(court(owner).with((Court.Hire) null));
        return relation == null || !relation.war() ? next : next.with(relation.atPeace(turn));
    }

    /** Un pueblo arrasa un campamento, y se lo agradecen las ciudades-estado que lo hubieran pedido. */
    Diplomacy clearing(int player, int turn) {
        Diplomacy next = this;
        for (Court court : courts) {
            if (court.errand() != null && court.errand().kind() == Errand.Kind.CAMP && isWelcome(player, court.owner())) {
                next = next.with(court.earning(player, Court.REWARD, turn).with((Errand) null));
            }
        }
        return next;
    }

    /** Si un pueblo se puede ganar el favor de una ciudad-estado: la conoce y no estan en guerra. */
    public boolean isWelcome(int player, int owner) {
        return hasTalks() && CityState.is(owner) && haveMet(player, owner) && !atWar(player, owner);
    }

    // --- Amistades y alianzas ---

    /** Los pueblos aliados de uno. */
    public List<Integer> allies(int player) {
        return relations.stream().filter(relation -> relation.involves(player) && relation.isAllied()).map(relation -> relation.other(player)).toList();
    }

    /** El pueblo con el que se tiene una alianza de una clase, o -1. Solo cabe una de cada. */
    public int ally(int player, Bond.Kind kind) {
        for (Relation relation : relations) {
            if (relation.involves(player) && relation.isAllied(kind)) {
                return relation.other(player);
            }
        }
        return -1;
    }

    /** Si dos pueblos que se conocen podrian hacerse amigos, o aliados si ya lo son. */
    public boolean canBond(int one, int other, Bond.Kind kind, int turn) {
        Relation relation = between(one, other);
        if (relation == null || relation.war() || !hasTalks()) {
            return false;
        }
        for (Relation.Stand stand : new Relation.Stand[] {relation.first(), relation.second()}) {
            if (stand.denounced() > 0 || stand.grudge() >= Bond.GRUDGE) {
                return false;
            }
        }
        Bond bond = relation.bond();
        if (!kind.isAlliance()) {
            return bond == null || bond.kind() == kind && bond.isEnding(turn);
        }
        return bond != null && (bond.kind() != kind || bond.isEnding(turn))
                && (ally(one, kind) < 0 || ally(one, kind) == other) && (ally(other, kind) < 0 || ally(other, kind) == one);
    }

    /** Un pueblo deja de ser amigo o aliado de otro antes de tiempo. @param excused si nadie se lo puede echar en cara */
    Diplomacy parting(int player, int rival, int turn, boolean excused) {
        Relation relation = between(player, rival);
        if (relation == null || relation.bond() == null) {
            return this;
        }
        Diplomacy next = with(relation.parted(excused ? 0 : turn + Bond.NOTICE));
        return excused ? next : next.wronging(player, rival, Bond.BETRAYAL);
    }

    /** Los que entran en guerra con quien ataca a otro, por defenderlo: sus aliados, salvo los que tambien sean amigos del atacante. */
    public List<Integer> defenders(int victim, int attacker) {
        return allies(victim).stream().filter(ally -> ally != attacker && !atWar(ally, attacker))
                .filter(ally -> between(ally, attacker) == null || between(ally, attacker).bond() == null).toList();
    }

    /** Un pueblo entra en guerra con otro que ha atacado a su aliado. Aqui no hay tregua que valga. */
    Diplomacy defending(int ally, int attacker, int turn) {
        Diplomacy next = meeting(ally, attacker, turn);
        return next.with(next.between(ally, attacker).atWar(-1, turn));
    }

    /** Dos pueblos que van a pelearse cierran las fronteras. */
    Diplomacy barring(int one, int other) {
        Relation relation = between(one, other);
        return relation == null ? this : with(relation.barred());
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
                int share = witness == victim ? grievances : haveMet(witness, victim) && !atWar(witness, victim) ? isFriend(witness, victim) && grievances == GameState.CITY_STATE_TAKEN ? grievances : grievances / 2 : 0;
                next = share == 0 ? next : next.with(relation.with(witness, relation.stand(witness).resenting(relation.stand(witness).grudge() + share)));
            }
        }
        return next;
    }

    /** Empieza un turno. */
    Diplomacy refreshed(int turn) {
        List<Relation> next = relations.stream().map(relation -> relation.refreshed(turn)).toList();
        return next.equals(relations) ? this : new Diplomacy(footing, next, courts);
    }

    /** Lo que sabe un jugador: lo suyo, y en que estan entre si los pueblos que conoce. */
    Diplomacy seenBy(int player) {
        return new Diplomacy(footing, relations.stream().filter(relation -> relation.involves(player)
                        || haveMet(player, relation.low()) && haveMet(player, relation.high()))
                .map(relation -> relation.involves(player) ? relation : relation.inPublic()).toList(),
                courts.stream().filter(court -> haveMet(player, court.owner())).toList());
    }
}
