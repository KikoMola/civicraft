package io.github.kikomola.civicraft.core;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Lo que un jugador sabe de la partida: que ve, que ha explorado y como eran las ciudades y donde estaban
 * los campamentos la ultima vez que los vio. Inmutable, como {@link GameState}.
 */
public record Knowledge(BitSet explored, BitSet visible, List<City> cities, List<Camp> camps, List<Road> roads) {
    public static final Knowledge NONE = new Knowledge(new BitSet(), new BitSet(), List.of(), List.of(), List.of());

    public Knowledge {
        cities = List.copyOf(cities);
        camps = List.copyOf(camps);
        roads = List.copyOf(roads);
    }

    /** Lo que sabe tras mirar el tablero tal y como esta. @param seen lo que ve ahora */
    Knowledge observing(int player, GameState state, BitSet seen, int tiles) {
        BitSet all = (BitSet) explored.clone();
        boolean charted = state.research(player).seesEverything();
        if (charted) {
            all.set(0, tiles);
        }
        all.or(seen);
        List<City> known = new ArrayList<>();
        for (City city : state.cities()) {
            City memory = memoryOf(city.tile());
            boolean watched = city.owner() == player || inSight(city, seen)
                    || memory != null && (memory.owner() == player || inSight(memory, seen));
            if (watched) {
                known.add(city);
            } else if (memory != null || charted) {
                known.add(memory != null ? memory : city);
            }
        }
        List<Camp> dens = new ArrayList<>(camps.stream().filter(camp -> !seen.get(camp.tile())).toList());
        state.camps().stream().filter(camp -> seen.get(camp.tile())).forEach(dens::add);
        // Los propios los conoce siempre. De los demas, lo ultimo que vio de cada tramo.
        List<Road> ways = new ArrayList<>(state.roads().stream().filter(road -> road.owner() == player || seen.get(road.tile())).toList());
        BitSet fresh = Road.tiles(ways, false);
        roads.stream().filter(road -> !fresh.get(road.tile())).forEach(ways::add);
        return new Knowledge(all, seen, known, dens, ways);
    }

    /** Lo que sabe tras mirar un mapa de unas casillas. */
    Knowledge charting(List<Integer> tiles) {
        if (tiles.stream().allMatch(explored::get)) {
            return this;
        }
        BitSet all = (BitSet) explored.clone();
        tiles.forEach(all::set);
        return new Knowledge(all, visible, cities, camps, roads);
    }

    /** Lo que sabe tras enterarse de que existe una ciudad que no veia. */
    Knowledge learning(City city) {
        List<City> known = new ArrayList<>(cities);
        known.add(city);
        return new Knowledge(explored, visible, known, camps, roads);
    }

    /** Lo que sabe tras mirar los mapas de otro. Lo que ya habia visto por su cuenta no cambia. */
    Knowledge sharing(Knowledge other) {
        BitSet all = (BitSet) explored.clone();
        all.or(other.explored);
        List<City> known = new ArrayList<>(cities);
        other.cities.stream().filter(city -> memoryOf(city.tile()) == null).forEach(known::add);
        List<Camp> dens = new ArrayList<>(camps);
        other.camps.stream().filter(camp -> !explored.get(camp.tile())).forEach(dens::add);
        BitSet paved = Road.tiles(roads, false);
        List<Road> ways = new ArrayList<>(roads);
        other.roads.stream().filter(road -> !paved.get(road.tile())).forEach(ways::add);
        return new Knowledge(all, visible, known, dens, ways);
    }

    City memoryOf(int tile) {
        for (City city : cities) {
            if (city.tile() == tile) {
                return city;
            }
        }
        return null;
    }

    private static boolean inSight(City city, BitSet seen) {
        for (int tile : city.territory()) {
            if (seen.get(tile)) {
                return true;
            }
        }
        return false;
    }

    /** Si una unidad pasa desapercibida para un jugador aunque mire hacia ella: no tiene a nadie al lado. */
    private static boolean isHidden(Unit unit, int player, GameState state, HexGrid grid) {
        return unit.type().trait == UnitType.Trait.STEALTH && unit.owner() != player
                && state.units().stream().noneMatch(u -> u.owner() == player && grid.distance(u.tile(), unit.tile()) <= 1)
                && state.cities().stream().noneMatch(c -> c.owner() == player && grid.distance(c.tile(), unit.tile()) <= 1);
    }

    /** El estado tal y como lo conoce el jugador: sin las unidades que no ve ni lo que saben o tienen los demas, y con las ciudades que recuerda. */
    GameState view(int player, GameState state, HexGrid grid) {
        List<Research> own = new ArrayList<>();
        List<Culture> cultures = new ArrayList<>();
        List<Integer> emeralds = new ArrayList<>();
        for (int i = 0; i <= player; i++) {
            own.add(i == player ? state.research(player) : Research.NONE);
            cultures.add(i == player ? state.culture(player) : Culture.NONE);
            emeralds.add(i == player ? state.emeraldsOf(player) : 0);
        }
        Map<Project, Integer> wonders = new EnumMap<>(Project.class);
        for (int i = 0; i < state.cultures().size(); i++) {
            for (Project wonder : state.cultures().get(i).wonders().keySet()) {
                wonders.put(wonder, i);
            }
        }
        return new GameState(state.turn(), state.units().stream().filter(u -> visible.get(u.tile()) && !isHidden(u, player, state, grid))
                .map(u -> u.owner() != player && u.order() == Order.TRAVEL ? u.with(Order.NONE) : u).toList(), // adonde van es cosa suya
                cities, state.nextUnit(), own, cultures, emeralds, camps, roads, caravans(player, state), state.diplomacy().seenBy(player), new Fog(explored, visible, wonders));
    }

    /** Las rutas que conoce un jugador: las suyas, las que llegan a sus ciudades y las de los comerciantes que tenga a la vista. */
    private List<Caravan> caravans(int player, GameState state) {
        return state.caravans().stream().filter(caravan -> {
            City to = state.cityAt(caravan.to());
            Unit merchant = state.unit(caravan.merchant());
            return caravan.owner() == player || to != null && to.owner() == player || merchant != null && visible.get(merchant.tile());
        }).toList();
    }
}
