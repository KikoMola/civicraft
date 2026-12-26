package io.github.kikomola.civicraft.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Lo que pide una {@link CityState ciudad-estado}. Se lo agradece al primer pueblo que lo haga.
 *
 * @param value el recurso, el proyecto o el pueblo del que se trata, por su numero, o -1
 * @param turn  cuando lo pidio
 */
public record Errand(Kind kind, int value, int turn) {
    public enum Kind {
        /** Arrasar un campamento de los barbaros. */
        CAMP,
        /** Que le llegue un comerciante. */
        ROUTE,
        /** Explotar un recurso estrategico que nadie explota aun. */
        RESOURCE,
        /** Firmar la paz con un amigo suyo. */
        PEACE,
        /** Convertirla. */
        FAITH,
        /** Construir algo que no tiene nadie. */
        BUILDING;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** Cada cuantos turnos pide algo nuevo, haya hecho alguien lo anterior o no, y desde cuando. */
    public static final int TERM = 20;
    static final int FIRST = 10;

    /** El recurso que pide, si pide uno. */
    public Resource resource() {
        return Resource.values()[value];
    }

    /** Lo que pide que se construya, si es eso. */
    public Project project() {
        return Project.values()[value];
    }

    /** Si un pueblo ya lo ha hecho. Los campamentos no dejan rastro: de esos se entera cuando caen. */
    boolean isDone(GameState state, int player, City home, BoardMap map) {
        return switch (kind) {
            case CAMP -> false;
            case ROUTE -> state.caravans().stream().anyMatch(caravan -> caravan.owner() == player && caravan.to() == home.tile());
            case RESOURCE -> state.mines(player, resource(), map) > 0;
            case PEACE -> {
                Relation relation = state.diplomacy().between(player, value);
                yield relation != null && !relation.war() && relation.since() >= turn && relation.truce() > relation.since();
            }
            case FAITH -> home.religion() == player;
            case BUILDING -> state.holds(player, project());
        };
    }

    /** Lo que pediria ahora una ciudad, o {@code null} si no le falta de nada. */
    static Errand ask(GameState state, City home, int players, BoardMap map) {
        List<Integer> peoples = IntStream.range(0, players).filter(state::isAlive).boxed().toList();
        List<Integer> known = peoples.stream().filter(player -> state.diplomacy().haveMet(player, home.owner())).toList();
        List<List<Errand>> wishes = new ArrayList<>();
        for (Kind kind : Kind.values()) {
            Stream<Integer> about = switch (kind) {
                case CAMP -> state.camps().isEmpty() ? Stream.empty() : Stream.of(-1);
                case ROUTE -> known.stream().anyMatch(player -> state.markets(player) > 0) ? Stream.of(-1) : Stream.empty();
                case FAITH -> known.stream().anyMatch(player -> state.religionOf(player) == player) ? Stream.of(-1) : Stream.empty();
                case RESOURCE -> IntStream.range(0, Resource.values().length).filter(i -> Resource.values()[i].strategic && isWithinReach(state, Resource.values()[i], known, map)).boxed();
                case PEACE -> known.stream().filter(friend -> state.diplomacy().isFriend(friend, home.owner())
                        && known.stream().anyMatch(player -> state.atWar(player, friend)));
                case BUILDING -> Stream.of(Project.values()).filter(project -> (project.isDistrict() || project.theme() == Project.Theme.BUILDINGS)
                        && known.stream().anyMatch(player -> state.research(player).allows(project) && state.culture(player).allows(project)
                        && state.cities().stream().anyMatch(city -> city.owner() == player && !project.isNaval() || city.owner() == player && GameState.hasWater(city, true, map))))
                        .map(Project::ordinal);
            };
            List<Errand> fresh = about.map(value -> new Errand(kind, value, state.turn()))
                    .filter(errand -> peoples.stream().noneMatch(player -> errand.isDone(state, player, home, map))).toList();
            if (!fresh.isEmpty()) {
                wishes.add(fresh);
            }
        }
        if (wishes.isEmpty()) {
            return null;
        }
        // Antes de que clase y despues cual, para que no pida siempre edificios, que son muchos.
        List<Errand> chosen = wishes.get(pick(map, home, state.turn(), wishes.size()));
        return chosen.get(pick(map, home, state.turn() + 1, chosen.size()));
    }

    /** Si alguno de esos pueblos tiene en su tierra un recurso que aun no saca. */
    private static boolean isWithinReach(GameState state, Resource resource, List<Integer> players, BoardMap map) {
        return state.cities().stream().anyMatch(city -> players.contains(city.owner()) && city.territory().stream().anyMatch(tile -> map.tile(tile).resource() == resource));
    }

    private static int pick(BoardMap map, City home, int turn, int options) {
        return (int) Math.floorMod(Noise.hash(map.seed(), home.tile(), turn, 2020), (long) options);
    }
}
