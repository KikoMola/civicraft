package io.github.kikomola.civicraft.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Lo que piensa el lider de un pueblo de otro, con los motivos. */
public record Opinion(List<Reason> reasons) {
    public static final Opinion NONE = new Opinion(List.of());

    private static final int AGENDA = 15;
    private static final int WAR = -25;
    private static final int DENOUNCED = -15;
    private static final int BORDERS = 8;
    private static final int ALLIES_OF_FORTUNE = 10;
    private static final int FELLOWSHIP = 6;
    private static final int BUSINESS = 5;
    private static final int COMMERCE = 5;
    private static final int FRIENDS = 10;
    private static final int ALLIES = 15;
    /** Cada cuantos turnos de paz se gana un punto, y cuantos como mucho. */
    private static final int HABIT = 4;
    private static final int OLD_FRIENDS = 12;
    private static final int WORST_GRUDGE = 60;

    public enum Motive {
        /** Hace lo que le gusta a su lider, o lo que le molesta. */
        LIKES, DISLIKES,
        /** Los agravios que le guarda. */
        GRUDGE,
        WAR, DENOUNCED, FRIENDS, ALLIES, GIFTS, DEALS, COMMERCE, OPEN_BORDERS, LONG_PEACE, COMMON_ENEMY, SAME_FAITH;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public record Reason(Motive motive, int value) {
    }

    /** De peor a mejor. */
    public enum Mood {
        HOSTILE, WARY, NEUTRAL, KIND, FRIENDLY;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public Opinion {
        reasons = List.copyOf(reasons);
    }

    public int total() {
        return reasons.stream().mapToInt(Reason::value).sum();
    }

    public Mood mood() {
        int total = total();
        return total >= 25 ? Mood.FRIENDLY : total >= 8 ? Mood.KIND : total > -8 ? Mood.NEUTRAL : total > -25 ? Mood.WARY : Mood.HOSTILE;
    }

    /**
     * Lo que piensa un lider de otro pueblo que conoce.
     *
     * @param view lo que sabe el lider
     * @param race como va la partida, visto por el
     */
    static Opinion of(GameState view, Race race, GameSetup setup, BoardMap map, int leader, int other) {
        Diplomacy diplomacy = view.diplomacy();
        Relation relation = diplomacy.between(leader, other);
        if (relation == null || !diplomacy.hasTalks()) {
            return NONE;
        }
        List<Reason> reasons = new ArrayList<>();
        int taste = Agenda.judge(view, race, setup.faction(leader), leader, other, map);
        add(reasons, taste > 0 ? Motive.LIKES : Motive.DISLIKES, taste * AGENDA);
        add(reasons, Motive.WAR, relation.war() ? WAR : 0);
        add(reasons, Motive.GRUDGE, -Math.min(WORST_GRUDGE, relation.stand(leader).grudge() * 2 / 3));
        add(reasons, Motive.DENOUNCED, relation.stand(other).denounced() > 0 ? DENOUNCED : 0);
        add(reasons, relation.isAllied() ? Motive.ALLIES : Motive.FRIENDS, relation.isAllied() ? ALLIES : relation.bond() != null ? FRIENDS : 0);
        add(reasons, Motive.GIFTS, relation.stand(leader).favor() * (setup.faction(leader) == Faction.PIGLINS ? 2 : 1));
        add(reasons, Motive.DEALS, relation.trade().pacts().isEmpty() ? 0 : BUSINESS);
        add(reasons, Motive.COMMERCE, view.trades(leader, other) ? COMMERCE : 0);
        add(reasons, Motive.OPEN_BORDERS, relation.isOpen(other) ? BORDERS : 0);
        add(reasons, Motive.LONG_PEACE, relation.war() ? 0 : Math.min(OLD_FRIENDS, (view.turn() - relation.since()) / HABIT));
        List<Integer> foes = diplomacy.enemies(other);
        add(reasons, Motive.COMMON_ENEMY, !relation.war() && diplomacy.enemies(leader).stream().anyMatch(foe -> foes.contains(foe) && race.isAlive(foe)) ? ALLIES_OF_FORTUNE : 0);
        int faith = race.standings().get(leader).religion();
        add(reasons, Motive.SAME_FAITH, faith >= 0 && faith == race.standings().get(other).religion() ? FELLOWSHIP : 0);
        return new Opinion(reasons);
    }

    private static void add(List<Reason> reasons, Motive motive, int value) {
        if (value != 0) {
            reasons.add(new Reason(motive, value));
        }
    }
}
