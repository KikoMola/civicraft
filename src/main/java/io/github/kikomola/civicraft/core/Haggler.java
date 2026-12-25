package io.github.kikomola.civicraft.core;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;

/** Lo que le parece un trato al lider de un pueblo que lleva la maquina. */
final class Haggler {
    /** Lo que devuelve cuando no hay esmeraldas que lo arreglen. */
    static final int NEVER = Integer.MIN_VALUE;

    /** Lo que vale para el cada motivo para dejar una guerra, y entre que limites. */
    private static final double PEACE = 80;
    private static final double RELIEF = 200;
    private static final double SPITE = 600;
    private static final double CEASEFIRE_TRUST = 0.8;

    private final Match match;
    private final GameState view;
    private final Envoy envoy;
    private final int player;
    private final int rival;
    private final Opinion.Mood mood;
    private final boolean war;

    Haggler(Match match, Envoy envoy, int player, int rival) {
        this.match = match;
        this.view = match.view(player);
        this.envoy = envoy;
        this.player = player;
        this.rival = rival;
        this.mood = envoy.opinion(rival).mood();
        this.war = view.diplomacy().atWar(player, rival);
    }

    /**
     * Lo que le sobra o le falta a un trato para que lo firme, en esmeraldas que tendria que dar el otro. A partir de 0 lo firma.
     * {@link #NEVER} si no hay precio.
     */
    int balance(Deal deal) {
        if (deal.bond() != null && !envoy.trusts(rival, deal.bond())) {
            return NEVER;
        }
        double out = 0;
        for (Article article : deal.givenBy(player)) {
            double cost = cost(article);
            if (cost < 0) {
                return NEVER;
            }
            out += cost;
        }
        double in = deal.givenBy(rival).stream().mapToDouble(this::gain).sum();
        double trust = trust();
        if (war) {
            double reasons = envoy.weariness(rival);
            if (reasons == Double.NEGATIVE_INFINITY) {
                return NEVER;
            }
            out -= Math.clamp((reasons - Envoy.RELIEF) * PEACE, -SPITE, RELIEF);
        }
        return (int) Math.floor((in * trust - out) / trust);
    }

    /** El mismo trato con las esmeraldas justas para que lo firme sin salir perdiendo, o lo mas que se pueda acercar. */
    Deal evened(Deal deal) {
        int least = -match.state().emeraldsOf(player);
        int most = match.state().emeraldsOf(rival);
        if (balance(paying(deal, most)) < 0) {
            return paying(deal, most);
        }
        while (least < most) {
            int half = Math.floorDiv(least + most, 2);
            if (balance(paying(deal, half)) >= 0) {
                most = half;
            } else {
                least = half + 1;
            }
        }
        return paying(deal, least);
    }

    /** Un trato en el que el otro pone tantas esmeraldas de una vez o, si es un numero negativo, las recibe. */
    private Deal paying(Deal deal, int emeralds) {
        List<Article> theirs = priced(deal.givenBy(rival), emeralds);
        List<Article> own = priced(deal.givenBy(player), -emeralds);
        return deal.from() == rival ? new Deal(rival, player, deal.turn(), theirs, own) : new Deal(player, rival, deal.turn(), own, theirs);
    }

    private static List<Article> priced(List<Article> articles, int emeralds) {
        List<Article> priced = new ArrayList<>(articles.stream().filter(article -> article.kind() != Article.Kind.EMERALDS).toList());
        if (emeralds > 0) {
            priced.addFirst(new Article(Article.Kind.EMERALDS, emeralds));
        }
        return priced;
    }

    /** Cuanto se fia de lo que le dan. */
    private double trust() {
        return war ? CEASEFIRE_TRUST : switch (mood) {
            case HOSTILE -> 0.5;
            case WARY -> 0.75;
            case NEUTRAL -> 0.9;
            case KIND -> 1;
            case FRIENDLY -> 1.1;
        };
    }

    /** Lo que le duele dar algo, o un numero negativo si no lo da por nada. */
    private double cost(Article article) {
        BoardMap map = match.board().map();
        return switch (article.kind()) {
            case EMERALDS -> article.value();
            case TRIBUTE -> article.value() > view.budget(player, match.board().setup().faction(player), map).income() ? -1 : article.value() * Deal.TERM;
            case RESOURCE -> view.sources(player, article.resource(), map) > 1 ? 25 : 150;
            case MAPS -> Math.min(50, 5 + news(player, rival) * 0.2) * (mood.compareTo(Opinion.Mood.NEUTRAL) < 0 ? 2 : 1);
            case BORDERS -> switch (mood) {
                case HOSTILE -> 150;
                case WARY -> 60;
                case NEUTRAL -> 25;
                case KIND -> 10;
                case FRIENDLY -> 5;
            };
            case CITY -> {
                City city = view.cityAt(article.value());
                double price = city == null ? 0 : 300 + 60 * city.population();
                yield price * (city != null && city.founder() == rival ? 0.5 : 1) * (war && envoy.edge(rival) < 0.6 ? 0.5 : 1);
            }
            case WAR -> envoy.fee(article.value());
            case BOND -> 0;
        };
    }

    private double gain(Article article) {
        return switch (article.kind()) {
            case EMERALDS -> article.value();
            case TRIBUTE -> article.value() * 12;
            case RESOURCE -> view.sources(player, article.resource(), match.board().map()) == 0 ? 60 : 5;
            case MAPS -> Math.min(60, news(rival, player) * 0.3);
            case BORDERS -> 8;
            case CITY -> {
                City city = match.state().cityAt(article.value());
                yield city == null ? 0 : (120 + 25 * city.population()) * (city.founder() == player ? 2 : 1);
            }
            case WAR -> 90;
            case BOND -> 0;
        };
    }

    /** Casillas que conoce uno y el otro no. */
    private int news(int teller, int listener) {
        List<Knowledge> all = match.knowledge();
        BitSet tiles = (BitSet) all.get(teller).explored().clone();
        tiles.andNot(all.get(listener).explored());
        return tiles.cardinality();
    }
}
