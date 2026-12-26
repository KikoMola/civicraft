package io.github.kikomola.civicraft.core;

import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;

/** Consejos para quien empieza. Cada uno sale la primera vez que viene a cuento; si coinciden varios, antes el que esta escrito antes. */
public enum Tip {
    FOUND(Topic.START),
    /** Un campamento o un monstruo a la vista. */
    MONSTERS(Topic.BARBARIANS),
    /** Una tropa de un pueblo con el que se esta en guerra, cerca de una propia. */
    FIGHT(Topic.COMBAT),
    LAVA(Topic.WORLD),
    HURT(Topic.COMBAT),
    /** Otro pueblo que se deja hablar. */
    MEET(Topic.DIPLOMACY),
    /** Una ciudad-estado conocida a la que ya se le puede hacer un regalo. */
    COURT(Topic.CITY_STATES),
    PRODUCE(Topic.PRODUCTION),
    RESEARCH(Topic.SCIENCE),
    EXPLORE(Topic.EXPLORING),
    IMPROVE(Topic.LAND),
    PREACH(Topic.RELIGION),
    /** Una ciudad propia que sigue la fe de otro. */
    HERESY(Topic.RELIGION),
    UNITE(Topic.UNIONS),
    SAIL(Topic.BOATS),
    SIEGE(Topic.SIEGE),
    GATEWAY(Topic.WORLD),
    BUY(Topic.ECONOMY),
    HUNGER(Topic.CITIES),
    EXPAND(Topic.CITIES),
    TURNS(Topic.TURNS),
    ARM(Topic.COMBAT),
    WIN(Topic.VICTORY);

    /** Vida por debajo de la cual conviene retirarse. */
    private static final int WEAK = 50;
    private static final int NEARBY = 3;
    /** Habitantes con los que una ciudad ya puede mandar colonos, y con los que preocupa que no crezca. */
    private static final int GROWN = 3;
    private static final int SETTLED_TURN = 4;
    private static final int UNARMED_TURN = 15;
    private static final int LATE_TURN = 25;

    /** Donde lo cuenta mejor la enciclopedia. */
    public final Topic topic;

    Tip(Topic topic) {
        this.topic = topic;
    }

    /** El primero que viene a cuento, o {@code null}. @param state lo que sabe el jugador @param seen los que ya ha leido */
    public static Tip next(GameState state, int player, Set<Tip> seen, GameSetup setup, BoardMap map) {
        return Stream.of(values()).filter(tip -> !seen.contains(tip) && tip.applies(state, player, setup, map)).findFirst().orElse(null);
    }

    /** Si avisa de un peligro: no puede esperar a que se lea otro. */
    public boolean isUrgent() {
        return ordinal() <= HURT.ordinal();
    }

    public boolean applies(GameState state, int player, GameSetup setup, BoardMap map) {
        Faction faction = setup.faction(player);
        return switch (this) {
            case FOUND -> cities(state, player).findAny().isEmpty() && units(state, player).anyMatch(unit -> unit.type() == UnitType.SETTLER);
            case MONSTERS -> !state.camps().isEmpty() || units(state, Barbarians.OWNER).findAny().isPresent();
            case FIGHT -> troops(state, player).anyMatch(unit -> state.units().stream().anyMatch(other -> state.atWar(player, other.owner())
                    && other.owner() != Barbarians.OWNER && !other.type().isCivilian() && map.grid().distance(unit.tile(), other.tile()) <= NEARBY));
            case LAVA -> units(state, player).anyMatch(unit -> state.isScorched(unit, unit.tile(), map));
            case HURT -> units(state, player).anyMatch(unit -> unit.health() <= WEAK);
            case MEET -> state.diplomacy().hasTalks() && state.diplomacy().relations().stream()
                    .anyMatch(relation -> relation.involves(player) && !CityState.is(relation.other(player)));
            case COURT -> state.cities().stream().map(City::owner).filter(CityState::is).anyMatch(owner -> state.canGift(player, owner));
            case PRODUCE -> !state.idleCities(player).isEmpty();
            case RESEARCH -> state.needsResearch(player);
            case EXPLORE -> units(state, player).anyMatch(unit -> unit.type().isScout() && unit.needsOrders());
            case IMPROVE -> units(state, player).anyMatch(unit -> unit.type() == UnitType.BUILDER);
            case PREACH -> units(state, player).anyMatch(unit -> unit.type() == UnitType.CLERIC);
            case HERESY -> cities(state, player).anyMatch(city -> city.religion() >= 0 && city.religion() != player);
            case UNITE -> units(state, player).anyMatch(unit -> state.fusions(unit, map).stream().anyMatch(fusion -> fusion.missing() == null));
            case SAIL -> units(state, player).anyMatch(unit -> unit.type().isTransport() && unit.cargo() == null);
            case SIEGE -> troops(state, player).anyMatch(unit -> state.cities().stream()
                    .anyMatch(city -> state.atWar(player, city.owner()) && map.grid().distance(unit.tile(), city.tile()) <= NEARBY));
            case GATEWAY -> units(state, player).anyMatch(unit -> map.grid().within(unit.tile(), NEARBY).stream()
                    .anyMatch(tile -> map.isGateway(tile) && state.fog().isExplored(tile)));
            case BUY -> cities(state, player).anyMatch(city -> state.price(city, faction) > 0 && state.price(city, faction) <= state.emeraldsOf(player));
            case HUNGER -> cities(state, player).anyMatch(city -> city.population() >= GROWN && state.surplus(city, map, faction) <= 0);
            case EXPAND -> cities(state, player).count() == 1 && cities(state, player).allMatch(city -> city.population() >= GROWN)
                    && units(state, player).noneMatch(unit -> unit.type() == UnitType.SETTLER);
            case TURNS -> state.turn() >= SETTLED_TURN;
            case ARM -> state.turn() >= UNARMED_TURN && cities(state, player).findAny().isPresent()
                    && cities(state, player).noneMatch(city -> city.industry().has(Project.CAMP) || city.industry().isQueued(Project.CAMP));
            case WIN -> state.turn() >= LATE_TURN;
        };
    }

    private static Stream<Unit> units(GameState state, int player) {
        return state.units().stream().filter(unit -> unit.owner() == player);
    }

    private static Stream<Unit> troops(GameState state, int player) {
        return units(state, player).filter(unit -> !unit.type().isCivilian());
    }

    private static Stream<City> cities(GameState state, int player) {
        return state.cities().stream().filter(city -> city.owner() == player);
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
