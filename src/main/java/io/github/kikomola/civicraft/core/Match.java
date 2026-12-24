package io.github.kikomola.civicraft.core;

import java.util.ArrayList;
import java.util.List;

/**
 * La partida entera: el estado real y lo que cada jugador sabe de el. Las ordenes se deciden con lo que sabe
 * quien las da y se resuelven con lo que hay de verdad. Inmutable: cada accion devuelve una partida nueva, o
 * esta misma si no era legal.
 *
 * @param outcome como ha acabado, o {@code null}. Se puede seguir jugando, pero el resultado ya no cambia
 */
public record Match(Board board, GameState state, List<Knowledge> knowledge, Victory.Outcome outcome) {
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
        return new Match(board, state, all, outcome).observed();
    }

    private Match observed() {
        List<Knowledge> next = new ArrayList<>();
        for (int player = 0; player < knowledge.size(); player++) {
            next.add(knowledge.get(player).observing(player, state, board.map()));
        }
        return new Match(board, state, next, outcome != null ? outcome : Victory.reached(state, knowledge.size()));
    }

    /** Lo que un jugador sabe de como va la partida. */
    public Race race(int player) {
        List<Race.Standing> standings = new ArrayList<>();
        for (int other = 0; other < knowledge.size(); other++) {
            City capital = state.capital(other);
            boolean known = capital != null && knowledge.get(player).memoryOf(capital.tile()) != null;
            standings.add(new Race.Standing(state.isAlive(other), known ? capital.tile() : -1, Victory.steps(other, state),
                    state.religionOf(other)));
        }
        return new Race(standings, outcome);
    }

    /** Esta partida en otro estado, una vez que todos lo han mirado. */
    public Match with(GameState next) {
        return next == state ? this : new Match(board, next, knowledge, outcome).observed();
    }

    /** El estado tal y como lo conoce un jugador. */
    public GameState view(int player) {
        return knowledge.get(player).view(player, state);
    }

    /**
     * Mueve la unidad casilla a casilla. Si topa con algo que su dueno no veia, se queda delante. Si el destino es una
     * barca propia, sube a ella; si la unidad es una barca y el destino es tierra, desembarca a su pasajero.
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
        var reachable = view.reachable(unit, board.map(), board.setup().players().get(player));
        if (!reachable.containsKey(destination)) {
            return this;
        }
        boolean boarding = view.unitAt(destination) != null;
        Match match = this;
        List<Integer> path = GameState.path(reachable, unit.tile(), destination);
        for (int tile : path.subList(1, path.size())) {
            if (boarding && tile == destination) {
                return match.with(match.state.boarding(unitId, tile));
            }
            if (state.isTaken(tile, player)) {
                break;
            }
            match = match.with(match.state.placing(unitId, tile, reachable.get(tile).movesLeft()));
        }
        return match;
    }

    /** Una partida tras moverse solas algunas unidades, y por donde han ido. */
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

    /** Pasa turno y pone en marcha a las unidades que exploran solas. */
    public Roaming endTurn() {
        Match next = with(state.endTurn(board.setup(), board.map()));
        List<Trail> trails = new ArrayList<>();
        for (Unit unit : next.state.units()) {
            if (unit.order() == Order.EXPLORE) {
                next = next.roam(unit.id(), trails);
            }
        }
        return new Roaming(next, trails);
    }

    /** Explora mientras le queden movimientos, decidiendo de nuevo en cada casilla. Si no queda nada, espera ordenes. */
    private Match roam(int unitId, List<Trail> trails) {
        int player = state.unit(unitId).owner();
        Faction faction = board.setup().players().get(player);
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
        return ambushed(strike, player) ? move(unitId, strike.from(), player) : with(state.apply(strike));
    }

    private Strike plannedStrike(int unitId, int target, int player) {
        GameState view = view(player);
        Unit unit = view.unit(unitId);
        return unit == null || unit.owner() != player ? null : view.strike(unit, target, board.setup(), board.map());
    }

    private boolean ambushed(Strike strike, int player) {
        GameState view = view(player);
        Unit unit = view.unit(strike.attacker());
        if (unit.tile() == strike.from()) {
            return false;
        }
        var reachable = view.reachable(unit, board.map(), board.setup().players().get(player));
        List<Integer> path = GameState.path(reachable, unit.tile(), strike.from());
        return path.subList(1, path.size()).stream().anyMatch(tile -> state.isTaken(tile, player));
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
