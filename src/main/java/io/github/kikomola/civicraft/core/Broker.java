package io.github.kikomola.civicraft.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Los tratos que se le ocurren a un pueblo que lleva la maquina: lo que le falta, lo que le sobra y quien le puede ayudar. */
final class Broker {
    /** Cada cuantos turnos le hace una propuesta al mismo pueblo, y desde cuando. */
    private static final int ROUND = 10;
    private static final int EARLY = 12;
    /** Los motivos para dejar una guerra a partir de los que pagaria por ello, y la parte de sus esmeraldas que daria. */
    private static final double DESPERATE = 2.5;
    private static final int RANSOM = 2;
    /** Lo mas que paga por un recurso y por un aliado, y lo que pide por lo que le sobra. */
    private static final int ORE_PRICE = 80;
    private static final int SWORD_PRICE = 250;
    private static final int SURPLUS_PRICE = 45;

    private final Match match;
    private final GameState view;
    private final Envoy envoy;
    private final int player;
    private final BoardMap map;
    private final Ambition ambition;

    Broker(Match match, Envoy envoy, int player, Ambition ambition) {
        this.ambition = ambition;
        this.match = match;
        this.view = match.view(player);
        this.envoy = envoy;
        this.player = player;
        this.map = match.board().map();
    }

    /** Las propuestas de este turno: una por pueblo como mucho. */
    List<Deal> deals() {
        List<Deal> deals = new ArrayList<>();
        if (!view.culture(player).has(Article.Kind.EMERALDS.idea) || view.turn() < EARLY) {
            return deals;
        }
        for (Relation relation : view.diplomacy().relations()) {
            int rival = relation.involves(player) ? relation.other(player) : -1;
            if (rival >= 0 && !CityState.is(rival) && match.state().isAlive(rival) && relation.trade().offer() == null && Math.floorMod(view.turn() + player * 3 + rival * 5, ROUND) == 0) {
                Deal deal = ideas(relation, rival).stream().filter(idea -> match.state().isFeasible(idea, map)).filter(this::suits).findFirst().orElse(null);
                if (deal != null) {
                    deals.add(deal);
                }
            }
        }
        return deals;
    }

    /** Si el mismo saldria ganando, aunque se lo propusieran a el. */
    private boolean suits(Deal deal) {
        return new Haggler(match, envoy, player, deal.to()).balance(deal) >= 0;
    }

    private List<Deal> ideas(Relation relation, int rival) {
        List<Deal> ideas = new ArrayList<>();
        int purse = view.emeraldsOf(player);
        if (relation.war()) {
            if (envoy.weariness(rival) >= DESPERATE && purse >= RANSOM) {
                ideas.add(deal(rival, List.of(new Article(Article.Kind.EMERALDS, purse / RANSOM)), List.of()));
            }
            return ideas;
        }
        List<Bond.Kind> bonds = relation.bond() == null ? List.of(Bond.Kind.FRIENDSHIP) : courtship();
        Deal union = bonds.stream().filter(kind -> view.culture(player).has(kind.idea) && view.diplomacy().canBond(player, rival, kind, view.turn())).findFirst()
                .map(kind -> deal(rival, List.of(Article.bond(kind)), List.of())).orElse(null);
        if (union != null && match.appraise(union) >= 0) {
            ideas.add(union);
        }
        // Que se una a una guerra que ya tiene.
        if (view.culture(player).has(Article.Kind.WAR.idea)) {
            view.diplomacy().enemies(player).stream().filter(foe -> !CityState.is(foe) && match.state().isAlive(foe) && envoy.edge(foe) < 1.5)
                    .min(Comparator.comparingDouble(envoy::edge))
                    .ifPresent(foe -> add(ideas, rival, new Article(Article.Kind.WAR, foe), Math.min(purse, SWORD_PRICE)));
        }
        for (Resource resource : Resource.values()) {
            if (resource.strategic && view.sources(player, resource, map) == 0 && view.sources(rival, resource, map) > 0) {
                add(ideas, rival, Article.resource(resource), Math.min(purse, ORE_PRICE));
            }
        }
        for (Resource resource : Resource.values()) {
            int price = Math.min(SURPLUS_PRICE, match.race(player).standings().get(rival).might().emeralds());
            if (resource.strategic && price > 0 && view.sources(player, resource, map) > 1 && view.sources(rival, resource, map) == 0) {
                ideas.add(deal(rival, List.of(Article.resource(resource)), List.of(new Article(Article.Kind.EMERALDS, price))));
            }
        }
        if (union != null) {
            ideas.add(union); // aunque parezca que va a decir que no, por preguntar
        }
        return ideas;
    }

    /** Las alianzas que prefiere, por orden. */
    private List<Bond.Kind> courtship() {
        Bond.Kind first = switch (ambition) {
            case CONQUEST -> Bond.Kind.WAR;
            case FAITH -> Bond.Kind.FAITH;
            case SCIENCE -> Bond.Kind.SCIENCE;
        };
        List<Bond.Kind> all = new ArrayList<>(List.of(first));
        Bond.Kind.alliances().stream().filter(kind -> kind != first).forEach(all::add);
        return all;
    }

    /** Anade la compra de algo, si hay un precio que le valga al otro y no pasa de lo que se quiere pagar. */
    private void add(List<Deal> ideas, int rival, Article wanted, int most) {
        Deal gift = deal(rival, List.of(), List.of(wanted));
        int lacking = match.appraise(gift);
        if (lacking != Haggler.NEVER && -lacking <= most) {
            ideas.add(lacking >= 0 ? gift : deal(rival, List.of(new Article(Article.Kind.EMERALDS, -lacking)), List.of(wanted)));
        }
    }

    private Deal deal(int rival, List<Article> gives, List<Article> asks) {
        return new Deal(player, rival, view.turn(), gives, asks);
    }
}
