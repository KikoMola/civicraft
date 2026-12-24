package io.github.kikomola.civicraft.core;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;

/** Lo buena que es cada casilla para fundar en ella, segun lo que conoce un jugador. */
final class Homestead {
    /** Por debajo de esto no merece la pena formar un colono. */
    static final double WORTHWHILE = 22;
    /** Con esto se conforma un colono que ya esta hecho. */
    static final double MODEST = 12;
    /** Cuanto cuenta lo que da cada casilla segun lo lejos que quede del centro: la ciudad tarda en llegar a ella. */
    private static final double[] NEARNESS = {0.5, 1, 0.45, 0.15};
    private static final double UNKNOWN = 1.5;
    private static final double STRATEGIC = 4;
    private static final double HARBOUR = 3;
    private static final int NOBODY = -1;

    private final GameState view;
    private final int player;
    private final Faction faction;
    private final BoardMap map;
    private final int[] landlords;
    /** Recursos estrategicos que le faltan. */
    private final Set<Resource> lacking = EnumSet.noneOf(Resource.class);

    private Homestead(GameState view, int player, Faction faction, BoardMap map) {
        this.view = view;
        this.player = player;
        this.faction = faction;
        this.map = map;
        landlords = new int[map.grid().tileCount()];
        Arrays.fill(landlords, NOBODY);
        for (City city : view.cities()) {
            city.territory().forEach(tile -> landlords[tile] = city.owner());
        }
        for (Resource resource : Resource.values()) {
            if (resource.strategic && view.sources(player, resource, map) == 0) {
                lacking.add(resource);
            }
        }
    }

    /** Lo que vale cada casilla del mapa, o 0 donde no se puede fundar. */
    static double[] survey(GameState view, int player, Faction faction, BoardMap map) {
        Homestead homestead = new Homestead(view, player, faction, map);
        double[] values = new double[map.grid().tileCount()];
        for (int tile = 0; tile < values.length; tile++) {
            values[tile] = homestead.value(tile);
        }
        return values;
    }

    private double value(int tile) {
        HexGrid grid = map.grid();
        if (!map.tile(tile).isPassable() || map.isGateway(tile) || !view.fog().isExplored(tile) || landlords[tile] != NOBODY && landlords[tile] != player
                || view.cities().stream().anyMatch(city -> grid.distance(city.tile(), tile) < GameState.CITY_SPACING)) {
            return 0;
        }
        double value = 0;
        boolean coastal = false;
        for (int near : grid.within(tile, GameState.CITY_REACH)) {
            int distance = grid.distance(tile, near);
            if (!view.fog().isExplored(near)) {
                value += NEARNESS[distance] * UNKNOWN;
            } else if (landlords[near] == NOBODY) {
                Tile land = map.tile(near);
                coastal |= distance == 1 && land.isNavigable();
                // La comida vale mas: es lo que hace crecer a la ciudad.
                value += NEARNESS[distance] * (1.5 * faction.food(land) + land.production()
                        + (lacking.contains(land.resource()) ? STRATEGIC : 0));
            }
        }
        return value + (coastal ? HARBOUR : 0);
    }
}
