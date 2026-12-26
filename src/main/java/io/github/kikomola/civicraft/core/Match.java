package io.github.kikomola.civicraft.core;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * La partida entera: el estado real y lo que cada jugador sabe de el. Las ordenes se deciden con lo que sabe
 * quien las da y se resuelven con lo que hay de verdad. Inmutable: cada accion devuelve una partida nueva, o
 * esta misma si no era legal.
 *
 * @param outcome como ha acabado, o {@code null}. Se puede seguir jugando, pero el resultado ya no cambia
 */
public record Match(Board board, GameState state, List<Knowledge> knowledge, Victory.Outcome outcome) {
    /** A que distancia de una tropa ajena se detiene quien va de camino. */
    private static final int CAUTION = 2;

    public Match {
        knowledge = List.copyOf(knowledge);
    }

    public static Match start(Board board) {
        return resume(board, GameState.start(board.setup(), board.map()), List.of(), null);
    }

    /** @param knowledge lo que sabia cada jugador; a quien falte se le supone recien llegado */
    public static Match resume(Board board, GameState state, List<Knowledge> knowledge, Victory.Outcome outcome) {
        List<Knowledge> all = new ArrayList<>(knowledge);
        while (all.size() < board.setup().players().size()) {
            all.add(Knowledge.NONE);
        }
        return new Match(board, state.curated(), all, outcome).observed(null);
    }

    /** @param before el estado que ya habian mirado, o {@code null}: a quien siga viendo desde los mismos sitios no hace falta calcularselo */
    private Match observed(GameState before) {
        List<Knowledge> next = new ArrayList<>();
        for (int player = 0; player < knowledge.size(); player++) {
            Knowledge known = knowledge.get(player);
            int viewer = player;
            List<Integer> friends = informants(state.diplomacy(), player);
            boolean same = before != null && Sight.isUnchanged(player, before, state) && (before.diplomacy() == state.diplomacy() || friends.equals(informants(before.diplomacy(), viewer)))
                    && friends.stream().allMatch(ally -> Sight.isUnchanged(ally, before, state));
            // Si tampoco ha cambiado ninguna ciudad, no hay nada nuevo que saber.
            next.add(same && before.cities() == state.cities() && before.camps().equals(state.camps()) && before.roads() == state.roads() ? known
                    : known.observing(player, state, same ? known.visible() : sight(player, friends), board.grid().tileCount()));
            next.set(player, next.get(player).charting(charts(player)));
        }
        return new Match(board, state.with(introduced(next)), next, outcome != null ? outcome : Victory.reached(state, knowledge.size())).inspired(before);
    }

    /** Quienes le cuentan a un jugador lo que ven: sus aliados y las ciudades-estado que protege. */
    private static List<Integer> informants(Diplomacy diplomacy, int player) {
        return Stream.concat(diplomacy.allies(player).stream(), diplomacy.wards(player).stream()).toList();
    }

    /** Lo que le ensenan a un jugador los cartografos amigos: la tierra de alrededor de su ciudad. */
    private List<Integer> charts(int player) {
        return state.cities().stream().filter(city -> CityState.is(city.owner()) && CityState.of(city.owner()).trade == CityState.Trade.MAPMAKERS && state.diplomacy().isFriend(player, city.owner()))
                .flatMap(city -> board.grid().within(city.tile(), CityStates.CHARTED).stream()).toList();
    }

    /** Lo que ve un jugador, con lo que le cuentan sus aliados. */
    private BitSet sight(int player, List<Integer> allies) {
        BitSet seen = Sight.of(player, state, board.map());
        allies.forEach(ally -> seen.or(Sight.of(ally, state, board.map())));
        return seen;
    }

    /** Las relaciones con los pueblos que se acaban de encontrar. Basta con que uno vea una unidad o una ciudad del otro. */
    private Diplomacy introduced(List<Knowledge> known) {
        Diplomacy diplomacy = state.diplomacy();
        for (int player = 0; player < known.size(); player++) {
            Knowledge seen = known.get(player);
            for (Unit unit : state.units()) {
                if (unit.owner() != player && unit.owner() != Barbarians.OWNER && seen.visible().get(unit.tile()) && !diplomacy.haveMet(player, unit.owner())) {
                    diplomacy = diplomacy.meeting(player, unit.owner(), state.turn());
                }
            }
            for (City city : seen.cities()) {
                if (city.owner() != player && !diplomacy.haveMet(player, city.owner())) {
                    diplomacy = diplomacy.meeting(player, city.owner(), state.turn());
                }
            }
        }
        return diplomacy;
    }

    /** Con las chispas que hayan saltado desde entonces. */
    private Match inspired(GameState before) {
        GameState next = state;
        for (int player = 0; player < knowledge.size(); player++) {
            if (!state.isAlive(player)) {
                continue;
            }
            Research research = state.research(player);
            GameState view = view(player);
            for (Technology technology : Technology.of(board.map().world())) {
                if (!research.has(technology) && !research.isSparked(technology) && Eureka.of(technology, view, player, board.map()).isLit()) {
                    next = next.sparked(technology, player);
                }
            }
            if (before != null && Eureka.splurging(before, state, player)) {
                next = next.sparked(Technology.ENDER_CHESTS, player);
            }
        }
        return next == state ? this : new Match(board, next, knowledge, outcome);
    }

    /** Lo que un jugador sabe de como va la partida. */
    public Race race(int player) {
        List<Race.Standing> standings = new ArrayList<>();
        for (int other = 0; other < knowledge.size(); other++) {
            City capital = state.capital(other);
            City launchpad = state.launchpad(other);
            boolean known = capital != null
                    && (player == Table.OBSERVER || knowledge.get(player).memoryOf(capital.tile()) != null);
            standings.add(new Race.Standing(state.isAlive(other), known ? capital.tile() : -1, Victory.steps(other, state),
                    state.religionOf(other), launchpad == null ? 0 : launchpad.industry().journey(),
                    player == other || player == Table.OBSERVER || state.diplomacy().haveMet(player, other) ? state.might(other) : Race.HIDDEN));
        }
        return new Race(standings, outcome);
    }

    /** Como va la partida, vista por un jugador, con lo que piensan de el los que lo conocen. */
    public Race judged(int player) {
        Race race = race(player);
        return player == Table.OBSERVER || !state.diplomacy().hasTalks() ? race : new Race(race.standings(), outcome, IntStream.range(0, knowledge.size())
                .mapToObj(other -> state.isAlive(other) ? opinion(other, player) : Opinion.NONE).toList());
    }

    /** Lo que piensa un lider de otro pueblo, con lo que sabe. */
    Opinion opinion(int leader, int other) {
        return state.diplomacy().haveMet(leader, other) ? Opinion.of(view(leader), race(leader), board.setup(), board.map(), leader, other) : Opinion.NONE;
    }

    /** Esta partida en otro estado, una vez que todos lo han mirado. */
    public Match with(GameState next) {
        return next == state ? this : new Match(board, (next.cities() == state.cities() && next.diplomacy().courts().equals(state.diplomacy().courts()) ? next : next.curated()).razed(board.map()).bereft(board.map()), knowledge, outcome).observed(state);
    }

    /** Un pueblo le dice algo a otro. Si es que si a un trato con mapas, tambien se los reparten. */
    public Match parley(Parley word, int player, int rival) {
        Relation relation = state.diplomacy().between(player, rival);
        Deal deal = relation == null || word != Parley.ACCEPT_DEAL ? null : relation.trade().offer();
        GameState next = state.parley(word, player, rival, board.map());
        if (next == state || deal == null) {
            return with(next);
        }
        List<Knowledge> all = new ArrayList<>(knowledge);
        for (int teller : new int[] {deal.from(), deal.to()}) {
            if (deal.givenBy(teller).stream().anyMatch(article -> article.kind() == Article.Kind.MAPS)) {
                int listener = teller == deal.from() ? deal.to() : deal.from();
                all.set(listener, knowledge.get(listener).sharing(knowledge.get(teller)));
            }
        }
        return new Match(board, state, all, outcome).with(next);
    }

    /** Un pueblo le propone un trato a otro. Si es lo mismo que le habia propuesto el, queda cerrado. */
    public Match offer(Deal deal) {
        Relation relation = state.diplomacy().between(deal.from(), deal.to());
        Deal standing = relation == null ? null : relation.trade().offer();
        return standing != null && standing.from() == deal.to() && standing.matches(deal) ? parley(Parley.ACCEPT_DEAL, deal.from(), deal.to())
                : with(state.offered(deal, board.map()));
    }

    /**
     * Lo que le parece un trato a quien se lo proponen, si lo lleva la maquina: las esmeraldas que le sobran, o las que le
     * faltan si es negativo. {@link Integer#MIN_VALUE} si no lo firmaria a ningun precio.
     */
    public int appraise(Deal deal) {
        return !state.isFeasible(deal, board.map()) ? Haggler.NEVER : Bot.haggler(this, deal.to(), deal.from()).balance(deal);
    }

    /** Lo que contesta el otro a un trato, sin firmar nada todavia. @param person si lo lleva una persona @param even si se le pide que ponga el precio */
    public Verdict considered(Deal deal, boolean person, boolean even) {
        Match next = offer(deal);
        Relation relation = next.state.diplomacy().between(deal.from(), deal.to());
        if (next == this) {
            return new Verdict(deal, Verdict.Answer.IMPOSSIBLE, 0);
        }
        if (relation.trade().offer() == null || person) {
            return new Verdict(deal, relation.trade().offer() == null ? Verdict.Answer.YES : Verdict.Answer.PERSON, 0);
        }
        Haggler haggler = Bot.haggler(this, deal.to(), deal.from());
        Deal fair = even && haggler.balance(deal) != Haggler.NEVER ? haggler.evened(deal) : deal;
        int balance = state.isFeasible(fair, board.map()) ? haggler.balance(fair) : Haggler.NEVER;
        return new Verdict(fair, balance == Haggler.NEVER ? Verdict.Answer.NEVER : balance < 0 ? Verdict.Answer.NO : Verdict.Answer.YES, balance == Haggler.NEVER ? 0 : balance);
    }

    /** El estado tal y como lo conoce un jugador. Quien solo observa lo ve todo, y los que no lleva nadie, tambien. */
    public GameState view(int player) {
        return player == Table.OBSERVER || player >= Barbarians.OWNER ? state : knowledge.get(player).view(player, state, board.grid());
    }

    /** Si alguien ve ahora mismo una casilla. */
    public boolean sees(int player, int tile) {
        return player == Table.OBSERVER || player >= Barbarians.OWNER || knowledge.get(player).visible().get(tile);
    }

    /**
     * Mueve la unidad casilla a casilla. Si topa con algo que su dueno no veia, se queda en la ultima
     * casilla libre. Si el destino es una barca propia, sube a ella; si la unidad es una barca y el destino es tierra,
     * desembarca a su pasajero.
     */
    public Match move(int unitId, int destination, int player) {
        GameState view = view(player);
        Unit unit = view.unit(unitId);
        if (unit == null || unit.owner() != player) {
            return this;
        }
        if (view.landings(unit, board.map()).contains(destination)) {
            return state.isTaken(destination, player) ? this : with(state.landing(unitId, destination));
        }
        var reachable = view.reachable(unit, board.map(), board.setup().faction(player));
        if (!reachable.containsKey(destination)) {
            return this;
        }
        boolean boarding = view.unitAt(destination) != null;
        Match match = this;
        List<GameState.Step> walk = reachable.get(destination).walk();
        GameState.Step rest = walk.getFirst(); // ultima casilla en la que podria quedarse
        for (GameState.Step step : walk.subList(1, walk.size())) {
            int tile = step.tile();
            if (boarding && tile == destination) {
                return match.with(match.state.boarding(unitId, tile));
            }
            Unit other = state.unitAt(tile);
            // Volando se pasa por encima de cualquiera, pero no hay donde parar hasta el nido.
            boolean passing = other != null && other.owner() == player || unit.type().isAircraft() && tile != destination;
            if (!passing && state.isTaken(tile, player)) {
                return match.with(rest.previous() == null ? state : match.state.placing(unitId, rest.tile(), rest.movesLeft()));
            }
            match = match.with(match.state.placing(unitId, tile, step.movesLeft()));
            if (!passing) {
                rest = step;
            }
        }
        return match;
    }

    /** Como {@link #move}, contando ademas por donde ha ido la unidad. Bajar de una barca no deja recorrido. */
    public Roaming march(int unitId, int destination, int player) {
        Match next = move(unitId, destination, player);
        Unit unit = state.unit(unitId);
        if (next == this) {
            return new Roaming(this, List.of());
        }
        Unit ferry = next.state.carrier(unitId);
        int end = ferry != null ? ferry.tile() : next.state.unit(unitId).tile();
        if (end == unit.tile()) {
            return new Roaming(next, List.of());
        }
        List<Integer> path = wayTo(unit, destination, player);
        return new Roaming(next, List.of(new Trail(unitId, path.subList(0, path.indexOf(end) + 1))));
    }

    /** Por donde llevaria un jugador a su unidad hasta una casilla a su alcance, incluida la de salida. */
    private List<Integer> wayTo(Unit unit, int destination, int player) {
        if (unit.tile() == destination) {
            return List.of(destination);
        }
        return GameState.path(view(player).reachable(unit, board.map(), board.setup().faction(player)), destination);
    }

    /** Una partida tras moverse algunas unidades, y por donde han ido. */
    public record Roaming(Match match, List<Trail> trails) {
    }

    /** Manda a una unidad a explorar sola. Empieza ya, con los movimientos que le queden. */
    public Roaming explore(int unitId, int player) {
        Unit unit = state.unit(unitId);
        if (unit == null || unit.owner() != player || !unit.type().isScout()) {
            return new Roaming(this, List.of());
        }
        List<Trail> trails = new ArrayList<>();
        Match next = with(state.order(unitId, Order.EXPLORE, player)).roam(unitId, trails);
        return new Roaming(next, trails);
    }

    /**
     * Manda a una unidad a una casilla a la que no llega este turno. Empieza ya, y cada turno sigue sola por donde sea mas corto
     * hasta que llegue, se quede sin camino o alguien le salga al paso.
     */
    public Roaming travel(int unitId, int destination, int player) {
        Unit unit = view(player).unit(unitId);
        if (unit == null || unit.owner() != player || Journey.of(view(player), unit, destination, board.map(), board.setup().faction(player)) == null) {
            return new Roaming(this, List.of());
        }
        List<Trail> trails = new ArrayList<>();
        return new Roaming(with(state.heading(unitId, destination)).advance(unitId, trails), trails);
    }

    /** Pasa turno y pone en marcha a las unidades que exploran solas o van de camino. */
    public Roaming endTurn() {
        Match next = with(state.endTurn(board.setup(), board.map()));
        List<Trail> trails = new ArrayList<>();
        for (Unit unit : next.state.units()) {
            if (unit.order() == Order.EXPLORE) {
                next = next.roam(unit.id(), trails);
            } else if (unit.order() == Order.TRADE) {
                next = next.trudge(unit.id(), trails);
            } else if (unit.order() == Order.TRAVEL) {
                next = next.menaces(unit).isEmpty() ? next.advance(unit.id(), trails)
                        : next.with(next.state.order(unit.id(), Order.NONE, unit.owner()));
            }
        }
        return new Roaming(next, trails);
    }

    /** Anda lo que le toque por su ruta. */
    private Match trudge(int unitId, List<Trail> trails) {
        Unit unit = state.unit(unitId);
        Caravan caravan = state.caravan(unitId);
        if (unit == null || caravan == null) {
            return this; // la han cortado mientras andaban los demas
        }
        List<Integer> walk = caravan.walk(state, state.movement(unit));
        if (walk.size() < 2) {
            return this;
        }
        trails.add(new Trail(unitId, walk));
        return with(state.trudged(caravan, walk, board.map()));
    }

    /** Manda a un comerciante a otra ciudad, desde la propia en la que este. */
    public Match trade(int unitId, int destination, int player) {
        GameState view = view(player);
        Unit merchant = view.unit(unitId);
        return merchant == null || merchant.owner() != player ? this : view.ventures(merchant, board.map()).stream().filter(caravan -> caravan.to() == destination).findFirst()
                .map(caravan -> with(state.trading(caravan))).orElse(this);
    }

    /** Sigue su camino mientras le queden movimientos. Si no puede llegar o ve acercarse a alguien, espera ordenes. */
    private Match advance(int unitId, List<Trail> trails) {
        Unit unit = state.unit(unitId);
        int player = unit.owner();
        int goal = unit.goal();
        List<Integer> walked = new ArrayList<>(List.of(unit.tile()));
        Match match = this;
        while (true) {
            Journey journey = Journey.of(match.view(player), unit, goal, board.map(), board.setup().faction(player));
            if (journey == null) {
                match = match.with(match.state.order(unitId, Order.NONE, player));
                break;
            }
            int stop = journey.nextStop();
            Roaming step = stop < 0 ? new Roaming(match, List.of()) : match.march(unitId, stop, player);
            if (step.match == match) {
                break; // no le llega para dar ese paso, o alguien oculto se lo impide: ya seguira
            }
            Set<Integer> before = match.menaces(unit);
            match = step.match;
            step.trails.forEach(trail -> walked.addAll(trail.path().subList(1, trail.path().size())));
            unit = match.state.unit(unitId);
            if (unit == null || unit.tile() == goal || !before.containsAll(match.menaces(unit)) || match.isCut(journey, player)) {
                break;
            }
            match = match.with(match.state.heading(unitId, goal));
            unit = match.state.unit(unitId);
        }
        if (walked.size() > 1) {
            trails.add(new Trail(unitId, walked));
        }
        return match;
    }

    /** Si alguien ajeno ocupa ya un camino que se creia libre. Sin pararse, daria la vuelta y, al perderlo de vista, volveria. */
    private boolean isCut(Journey journey, int player) {
        GameState view = view(player);
        return journey.legs().stream().map(leg -> view.unitAt(leg.tile())).anyMatch(other -> other != null && other.owner() != player);
    }

    /** Las tropas enemigas que ve su jugador tan cerca de una unidad como para que se lo piense. */
    private Set<Integer> menaces(Unit unit) {
        return view(unit.owner()).units().stream().filter(other -> state.atWar(other.owner(), unit.owner()) && !other.type().isCivilian()
                && board.grid().distance(other.tile(), unit.tile()) <= CAUTION).map(Unit::id).collect(Collectors.toSet());
    }

    /** Explora mientras le queden movimientos, decidiendo de nuevo en cada casilla. Si no queda nada, espera ordenes. */
    private Match roam(int unitId, List<Trail> trails) {
        int player = state.unit(unitId).owner();
        Faction faction = board.setup().faction(player);
        List<Integer> walked = new ArrayList<>(List.of(state.unit(unitId).tile()));
        Match match = this;
        while (true) {
            Unit unit = match.state.unit(unitId);
            List<Integer> route = Explorer.route(match.view(player), unit, board.map(), faction);
            if (route == null) {
                match = match.with(match.state.order(unitId, Order.NONE, player));
                break;
            }
            Match next = match.move(unitId, route.get(1), player);
            if (next == match) {
                break; // no le llega para dar ese paso, o alguien oculto se lo impide: ya seguira
            }
            match = next.with(next.state.order(unitId, Order.EXPLORE, player));
            walked.add(route.get(1));
        }
        if (walked.size() > 1) {
            trails.add(new Trail(unitId, walked));
        }
        return match;
    }

    /**
     * El ataque que resulta de la orden, o {@code null} si no es legal: solo se ataca lo que se ve. Tampoco lo
     * hay si algo oculto corta el camino hasta el objetivo; entonces la orden es solo un movimiento.
     */
    public Strike strike(int unitId, int target, int player) {
        Strike strike = plannedStrike(unitId, target, player);
        return strike == null || ambushed(strike, player) ? null : strike;
    }

    /** Lo que pasa al dar la orden de atacar, haya ataque o no. */
    public Match attack(int unitId, int target, int player) {
        Strike strike = plannedStrike(unitId, target, player);
        if (strike == null) {
            return this;
        }
        if (ambushed(strike, player)) {
            return move(unitId, strike.from(), player);
        }
        GameState after = Eureka.kindled(state, strike, player, state.apply(strike));
        Unit victim = state.unitAt(target);
        if (victim != null && victim.type() == UnitType.MERCHANT && after.unit(victim.id()) == null) {
            after = after.robbed(player);
        }
        boolean conquest = strike.captured() && state.cityAt(target) != null;
        return with(conquest ? after.sacked(player, target, board.setup(), board.map()).resented(player, state.cityAt(target)) : after);
    }

    /**
     * Un ataque de esta partida como se le cuenta a un jugador, o {@code null} si no se entera. Quien lo recibe
     * se entera siempre; los demas, solo si ven la casilla atacada.
     */
    public Assault assault(Strike strike, int viewer) {
        Unit attacker = state.unit(strike.attacker());
        City city = state.cityAt(strike.target());
        Unit defender = state.unitAt(strike.target());
        boolean own = (attacker != null ? attacker.owner() : state.territoryOf(strike.from()).owner()) == viewer;
        boolean victim = city != null ? city.owner() == viewer : defender != null && defender.owner() == viewer;
        if (!own && !victim && !sees(viewer, strike.target())) {
            return null;
        }
        if (attacker == null) {
            return new Assault(strike, null, List.of(strike.from()));
        }
        Assault whole = new Assault(strike, attacker, wayTo(attacker, strike.from(), attacker.owner()));
        return own ? whole : whole.seenBy(tile -> sees(viewer, tile));
    }

    /** Lo que pasaria si una ciudad propia disparase a una casilla, o {@code null} si no puede. */
    public Strike volley(int cityTile, int target, int player) {
        GameState view = view(player);
        City city = view.cityAt(cityTile);
        return city == null || city.owner() != player ? null : view.volley(city, target, board.setup(), board.map());
    }

    /** Una ciudad propia, o su cuartel, dispara a la unidad que hay en una casilla. */
    public Match fire(int cityTile, int target, int player) {
        Strike strike = volley(cityTile, target, player);
        return strike == null ? this : with(Eureka.kindled(state, strike, player, state.apply(strike)));
    }

    private Strike plannedStrike(int unitId, int target, int player) {
        GameState view = view(player);
        Unit unit = view.unit(unitId);
        Strike strike = unit == null || unit.owner() != player ? null : view.strike(unit, target, board.setup(), board.map());
        // Quien intercepta lo hace aunque no se le hubiera visto.
        return strike == null ? null : state.intercepted(strike, board.setup(), board.map());
    }

    private boolean ambushed(Strike strike, int player) {
        List<Integer> path = wayTo(state.unit(strike.attacker()), strike.from(), player);
        return path.subList(1, path.size()).stream().anyMatch(tile -> state.isTaken(tile, player));
    }

    /** Une dos unidades propias para siempre. */
    public Match merge(int unitId, int partnerId, int player) {
        return with(state.merge(unitId, partnerId, player, board.map()));
    }

    /** Funda una ciudad. Si lo impide una que el jugador no conocia, al menos se entera de que existe. */
    public Match foundCity(int unitId, int player) {
        GameState next = state.foundCity(unitId, player, board.setup(), board.map());
        Unit settler = state.unit(unitId);
        if (next != state || settler == null || settler.owner() != player || settler.type() != UnitType.SETTLER) {
            return with(next);
        }
        List<Knowledge> all = new ArrayList<>(knowledge);
        for (City city : state.cities()) {
            if (all.get(player).memoryOf(city.tile()) == null
                    && board.grid().distance(city.tile(), settler.tile()) < GameState.CITY_SPACING) {
                all.set(player, all.get(player).learning(city));
                return new Match(board, state, all, outcome);
            }
        }
        return this;
    }
}
