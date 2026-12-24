package io.github.kikomola.civicraft.core;

import java.util.ArrayList;
import java.util.List;

/**
 * La partida entera: el estado real y lo que cada jugador sabe de el. Las ordenes se deciden con lo que sabe
 * quien las da y se resuelven con lo que hay de verdad. Inmutable: cada accion devuelve una partida nueva, o
 * esta misma si no era legal.
 */
public record Match(Board board, GameState state, List<Knowledge> knowledge) {
    public Match {
        knowledge = List.copyOf(knowledge);
    }

    public static Match start(Board board) {
        return resume(board, GameState.start(board.setup(), board.map()), List.of());
    }

    /** @param knowledge lo que sabia cada jugador; a quien falte se le supone recien llegado */
    public static Match resume(Board board, GameState state, List<Knowledge> knowledge) {
        List<Knowledge> all = new ArrayList<>(knowledge);
        while (all.size() < board.setup().players().size()) {
            all.add(Knowledge.NONE);
        }
        return new Match(board, state, all).observed();
    }

    private Match observed() {
        List<Knowledge> next = new ArrayList<>();
        for (int player = 0; player < knowledge.size(); player++) {
            next.add(knowledge.get(player).observing(player, state, board.map()));
        }
        return new Match(board, state, next);
    }

    /** Esta partida en otro estado, una vez que todos lo han mirado. */
    public Match with(GameState next) {
        return next == state ? this : new Match(board, next, knowledge).observed();
    }

    /** El estado tal y como lo conoce un jugador. */
    public GameState view(int player) {
        return knowledge.get(player).view(state);
    }

    /** Mueve la unidad casilla a casilla. Si topa con algo que su dueno no veia, se queda delante. */
    public Match move(int unitId, int destination, int player) {
        GameState view = view(player);
        Unit unit = view.unit(unitId);
        if (unit == null || unit.owner() != player) {
            return this;
        }
        var reachable = view.reachable(unit, board.map(), board.setup().players().get(player));
        if (!reachable.containsKey(destination)) {
            return this;
        }
        Match match = this;
        List<Integer> path = GameState.path(reachable, unit.tile(), destination);
        for (int tile : path.subList(1, path.size())) {
            if (state.isTaken(tile, player)) {
                break;
            }
            match = match.with(match.state.placing(unitId, tile, reachable.get(tile).movesLeft()));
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
                return new Match(board, state, all);
            }
        }
        return this;
    }
}
