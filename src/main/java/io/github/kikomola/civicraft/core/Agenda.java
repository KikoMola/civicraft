package io.github.kikomola.civicraft.core;

import java.util.List;
import java.util.stream.Stream;

/** Lo que le gusta y lo que no soporta cada lider de los demas. Es siempre lo mismo y lo sabe todo el mundo. */
final class Agenda {
    /** Turnos sin una guerra que tiene que llevar alguien para que se le tenga por pacifico, y los que se tarda en olvidar que empezo una. */
    static final int CALM = 20;
    /** Lo cerca que ha de andar una tropa de una frontera para inquietar, y lo lejos para que se este tranquilo. */
    static final int LURKING = 2;
    static final int AWAY = 5;
    /** Distancia entre ciudades a la que ya se esta demasiado cerca, y a la que se esta comodo. */
    static final int CROWDED = 5;
    static final int SECLUDED = 8;
    /** Lo que ha de tener un ejercito, comparado con el propio, para que se le respete, y para que se le desprecie. */
    private static final double MIGHTY = 1.2;
    private static final double PUNY = 0.6;

    private Agenda() {
    }

    /**
     * Si a un lider le gusta lo que hace otro pueblo.
     *
     * @param view lo que sabe el lider
     * @return 1 si le gusta, -1 si le molesta y 0 si le da igual
     */
    static int judge(GameState view, Race race, Faction faction, int leader, int other, BoardMap map) {
        List<City> cities = view.cities().stream().filter(city -> city.owner() == other).toList();
        Stream<Relation> relations = view.diplomacy().relations().stream().filter(relation -> relation.involves(other));
        int turn = view.turn();
        return switch (faction) {
            case BLIZZARD -> cities.stream().anyMatch(city -> city.founder() == other && isCold(map.tile(city.tile()))) ? -1
                    : !cities.isEmpty() && cities.stream().allMatch(city -> city.industry().level(Project.WALLS) > 0) ? 1 : 0;
            case MEADOW -> {
                List<Relation> all = relations.toList();
                yield all.stream().anyMatch(relation -> relation.aggressor() == other && (relation.war() || turn - relation.since() < CALM)) ? -1
                        : turn > CALM && all.stream().noneMatch(relation -> relation.war() || relation.aggressor() >= 0 && turn - relation.since() < CALM) ? 1 : 0;
            }
            case SAVANNA -> view.diplomacy().between(leader, other).isOpen(other) ? 1
                    : view.diplomacy().atWar(leader, other) || relations.anyMatch(relation -> relation.isOpen(other)) ? 0 : -1;
            case TAIGA -> {
                List<Integer> home = view.cities().stream().filter(city -> city.owner() == leader).flatMap(city -> city.territory().stream()).toList();
                int nearest = view.units().stream().filter(unit -> unit.owner() == other && unit.type().isTroop())
                        .flatMap(unit -> home.stream().map(tile -> map.grid().distance(tile, unit.tile()))).min(Integer::compare).orElse(Integer.MAX_VALUE);
                yield nearest <= LURKING ? -1 : nearest > AWAY ? 1 : 0;
            }
            case RAIDERS -> {
                double army = race.standings().get(other).might().army();
                double own = race.standings().get(leader).might().army();
                yield army > own * MIGHTY ? 1 : army < own * PUNY ? -1 : 0;
            }
            case ENDERMEN -> {
                int nearest = view.cities().stream().filter(city -> city.owner() == leader)
                        .flatMap(city -> cities.stream().map(foreign -> map.grid().distance(city.tile(), foreign.tile()))).min(Integer::compare).orElse(SECLUDED);
                yield nearest <= CROWDED ? -1 : nearest >= SECLUDED ? 1 : 0;
            }
            case SIROCCO -> isRecent(view.diplomacy().between(leader, other), turn) ? 1 : turn > Relation.RECENT + CALM && relations.noneMatch(relation -> isRecent(relation, turn)) ? -1 : 0;
            case PIGLINS -> {
                Relation relation = view.diplomacy().between(leader, other);
                int refused = relation.stand(other).refused();
                yield refused > 0 && turn - refused < Relation.RECENT ? -1 : relation.stand(leader).favor() > 0 ? 1 : 0;
            }
            case BARBARIANS, NEUTRAL -> 0;
        };
    }

    /** Si dos pueblos han firmado un trato hace poco. */
    private static boolean isRecent(Relation relation, int turn) {
        return relation.trade().signed() > 0 && turn - relation.trade().signed() < Relation.RECENT;
    }

    private static boolean isCold(Tile tile) {
        return tile.terrain() == Terrain.SNOW || tile.terrain() == Terrain.TUNDRA;
    }
}
