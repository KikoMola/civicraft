package io.github.kikomola.civicraft.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

/**
 * Los barbaros: monstruos que salen de campamentos en tierra de nadie y atacan a todos por igual. No toman ciudades ni
 * ganan partidas. Como la {@link Bot maquina}, no guardan nada ni tiran dados: con la misma partida hacen siempre lo mismo.
 */
public final class Barbarians {
    /** El dueno de sus unidades: detras del ultimo jugador posible. */
    public static final int OWNER = 8;

    /** Turno en el que aparecen los primeros campamentos. */
    private static final int DAWN = 3;
    /** Casillas de tierra por campamento. */
    private static final int LAND_PER_CAMP = 120;
    private static final int MOST_CAMPS = 12;
    /** Cada cuantos turnos sale alguien de un campamento, y lo que tarda el primero. */
    private static final int RAID_TURNS = 12;
    /** Distancia minima de un campamento nuevo a cualquier ciudad o unidad, y a otro campamento. */
    private static final int WILDERNESS = 5;
    private static final int CAMP_SPACING = 7;
    /** Turnos a partir de los que salen monstruos peores, y de dos en dos. */
    private static final int DUSK = 40;
    private static final int MIDNIGHT = 90;
    /** Produccion que adelanta quien arrasa un campamento. */
    public static final int BOUNTY = 20;
    /** Puntos de movimiento hasta los que busca a quien atacar. */
    private static final int SCENT = 14;
    /** Lo que se aleja de su campamento quien no huele a nadie. */
    private static final int LEASH = 4;
    /** Cuanto dano aguanta recibir por cada punto que hace. */
    private static final double RECKLESS = 1.3;

    private final BoardMap map;
    private final HexGrid grid;
    private final GameSetup setup;
    private final List<Deed> deeds = new ArrayList<>();
    private Match match;

    private Barbarians(Match match) {
        this.match = match;
        setup = match.board().setup();
        map = match.board().map();
        grid = map.grid();
    }

    // --- Los campamentos ---

    /** Un turno mas: los campamentos envejecen, sacan gente y, si faltan, aparece otro. */
    static GameState muster(GameState state, GameSetup setup, BoardMap map) {
        if (!setup.barbarians()) {
            return state;
        }
        // Como mucho, un asaltante por campamento de media: de los demas se encargan los guardias.
        List<Camp> camps = new ArrayList<>(state.camps().stream().map(Camp::older).toList());
        List<Unit> units = new ArrayList<>(state.units());
        int[] next = {state.nextUnit()};
        for (Camp camp : camps) {
            boolean guarded = units.stream().anyMatch(unit -> unit.tile() == camp.tile());
            long raiders = units.stream().filter(unit -> unit.owner() == OWNER).count() - camps.size();
            if (camp.age() % RAID_TURNS == 0 && (!guarded || raiders < camps.size())) {
                emerge(state, camp, units, next[0]++, map);
            }
        }
        if (state.turn() >= DAWN) {
            Camp founded = founding(state, camps, map);
            if (founded != null) {
                camps.add(founded);
                units.add(new Unit(next[0]++, UnitType.ZOMBIE, OWNER, founded.tile(), UnitType.ZOMBIE.movement));
            }
        }
        return state.with(camps, units, next[0]);
    }

    /** Sale alguien: se queda en el campamento si no hay guardia y, si no, aparece al lado. */
    private static void emerge(GameState state, Camp camp, List<Unit> units, int id, BoardMap map) {
        Set<Integer> taken = new HashSet<>(units.stream().map(Unit::tile).toList());
        state.cities().forEach(city -> taken.add(city.tile()));
        UnitType type = monster(state.turn(), camp, map);
        boolean guard = !taken.contains(camp.tile());
        int tile = guard ? camp.tile() : IntStream.range(0, HexGrid.DIRECTIONS).map(d -> map.grid().neighbor(camp.tile(), d))
                .filter(nb -> nb >= 0 && map.tile(nb).isPassable() && !taken.contains(nb)).findFirst().orElse(-1);
        if (tile >= 0) {
            Unit unit = new Unit(id, guard ? UnitType.ZOMBIE : type, OWNER, tile, type.movement);
            units.add(state.turn() >= MIDNIGHT && unit.type() == UnitType.ZOMBIE ? unit.doubled() : unit);
        }
    }

    static UnitType monster(int turn, Camp camp, BoardMap map) {
        int roll = roll(map, camp.tile(), turn, 100);
        boolean nether = map.world() == World.NETHER;
        boolean shore = IntStream.range(0, HexGrid.DIRECTIONS).map(d -> map.grid().neighbor(camp.tile(), d))
                .anyMatch(nb -> nb >= 0 && map.tile(nb).terrain() == Terrain.COAST);
        boolean end = map.world() == World.END;
        if (shore && roll < 35) {
            return end ? UnitType.PHANTOM : UnitType.DROWNED;
        }
        int second = roll(map, camp.tile(), turn, 7919) % 100;
        if (nether) {
            return turn >= DUSK && second < 40 ? UnitType.WITHER_SKELETON : second < 65 ? UnitType.SKELETON : UnitType.ZOMBIE;
        }
        if (end) {
            return turn >= DUSK && second < 30 ? UnitType.CREEPER : second < 50 ? UnitType.PHANTOM : second < 75 ? UnitType.SKELETON : UnitType.ZOMBIE;
        }
        if (turn < DUSK) {
            return second < 45 ? UnitType.ZOMBIE : second < 70 ? UnitType.SKELETON : UnitType.SPIDER;
        }
        return second < 30 ? UnitType.CREEPER : second < 55 ? UnitType.SPIDER_JOCKEY : second < 70 ? UnitType.SKELETON : UnitType.ZOMBIE;
    }

    /** Los que puede haber en un mundo. */
    public static List<UnitType> monsters(World world) {
        return switch (world) {
            case OVERWORLD -> List.of(UnitType.ZOMBIE, UnitType.SKELETON, UnitType.SPIDER, UnitType.DROWNED, UnitType.CREEPER, UnitType.SPIDER_JOCKEY);
            case NETHER -> List.of(UnitType.ZOMBIE, UnitType.SKELETON, UnitType.DROWNED, UnitType.WITHER_SKELETON);
            case END -> List.of(UnitType.ZOMBIE, UnitType.SKELETON, UnitType.PHANTOM, UnitType.CREEPER);
        };
    }

    private static int roll(BoardMap map, long tile, long turn, int sides) {
        return (int) Math.floorMod(Noise.hash(map.seed(), tile, turn, 4242), (long) sides);
    }

    /** Un campamento nuevo lejos de todo el mundo, o {@code null} si no hace falta o no cabe. */
    private static Camp founding(GameState state, List<Camp> camps, BoardMap map) {
        List<Integer> land = IntStream.range(0, map.grid().tileCount()).filter(tile -> map.tile(tile).isPassable()).boxed().toList();
        if (camps.size() >= Math.min(MOST_CAMPS, Math.max(2, land.size() / LAND_PER_CAMP)) || roll(map, -1, state.turn(), 3) == 0) {
            return null;
        }
        HexGrid grid = map.grid();
        return land.stream().filter(tile -> map.tile(tile).resource() == Resource.NONE && map.tile(tile).feature() == Feature.NONE
                        && state.territoryOf(tile) == null
                        && state.units().stream().allMatch(unit -> grid.distance(unit.tile(), tile) >= WILDERNESS)
                        && state.cities().stream().allMatch(city -> grid.distance(city.tile(), tile) >= WILDERNESS)
                        && camps.stream().allMatch(camp -> grid.distance(camp.tile(), tile) >= CAMP_SPACING))
                .min(Comparator.<Integer>comparingInt(tile -> roll(map, tile, state.turn(), 1 << 20)).thenComparingInt(tile -> tile))
                .map(tile -> new Camp(tile, 0)).orElse(null);
    }

    // --- Su turno ---

    /** Todo lo que hacen en su turno, por orden. */
    public static List<Deed> play(Match match) {
        if (!match.board().setup().barbarians()) {
            return List.of();
        }
        Barbarians horde = new Barbarians(match);
        List<Integer> all = match.state().units().stream().filter(unit -> unit.owner() == OWNER).map(Unit::id).toList();
        all.forEach(horde::roam);
        return List.copyOf(horde.deeds);
    }

    private void roam(int id) {
        Unit unit = match.state().unit(id);
        boolean guard = match.state().camps().stream().anyMatch(camp -> camp.tile() == unit.tile());
        if (pounce(unit, guard) || guard) {
            return;
        }
        if (!plunder(unit)) {
            prowl(unit);
            Unit now = match.state().unit(id);
            if (now != null && !pounce(now, false)) {
                plunder(now);
            }
        }
    }

    /** Da el mejor golpe que tenga a su alcance, si alguno compensa. @param guard si no puede moverse de donde esta */
    private boolean pounce(Unit unit, boolean guard) {
        int reach = unit.type().movement + unit.type().range;
        Set<Integer> targets = new HashSet<>();
        match.state().units().stream().filter(other -> other.owner() != OWNER).forEach(other -> targets.add(other.tile()));
        match.state().cities().forEach(city -> targets.add(city.tile()));
        Strike best = null;
        double most = 0;
        for (int target : targets.stream().filter(tile -> grid.distance(tile, unit.tile()) <= reach).sorted().toList()) {
            Strike strike = match.strike(unit.id(), target, OWNER);
            double worth = strike == null || guard && (strike.from() != unit.tile() || strike.advances()) ? 0 : worth(strike, unit);
            if (worth > most) {
                best = strike;
                most = worth;
            }
        }
        return best != null && record(new Deed(match, match.attack(best.attacker(), best.target(), OWNER), best, List.of(), Table.OBSERVER));
    }

    private double worth(Strike strike, Unit unit) {
        if (strike.captured()) {
            return 100;
        }
        if (unit.type().trait == UnitType.Trait.EXPLOSIVE) {
            return strike.dealt();
        }
        return strike.attackerFalls() ? 0 : (strike.targetFalls() ? 60 : 0) + RECKLESS * strike.dealt() - strike.taken();
    }

    private boolean plunder(Unit unit) {
        Match next = match.with(match.state().work(unit.id(), OWNER, setup, map));
        return record(new Deed(match, next));
    }

    /** Va hacia lo mas cercano que pueda atacar o saquear; si no hay nada, da vueltas alrededor de su campamento. */
    private void prowl(Unit unit) {
        GameState state = match.state();
        Routes routes = Routes.of(state, unit, map, Faction.BARBARIANS, SCENT);
        Set<Integer> prey = new HashSet<>();
        for (City city : state.cities()) {
            prey.addAll(grid.within(city.tile(), 1));
            city.improvements().stream().filter(improvement -> !improvement.pillaged()).forEach(improvement -> prey.add(improvement.tile()));
        }
        state.units().stream().filter(other -> other.owner() != OWNER).forEach(other -> prey.addAll(grid.within(other.tile(), unit.type().range)));
        int goal = prey.stream().filter(tile -> routes.reaches(tile) && state.unitAt(tile) == null && state.cityAt(tile) == null)
                .min(Comparator.<Integer>comparingInt(routes::cost).thenComparingInt(tile -> tile)).orElse(-1);
        if (goal < 0) {
            Camp home = state.camps().stream().min(Comparator.comparingInt(camp -> grid.distance(camp.tile(), unit.tile()))).orElse(null);
            List<Integer> around = home == null ? List.of() : grid.within(home.tile(), LEASH).stream().sorted()
                    .filter(tile -> tile != home.tile() && routes.reaches(tile) && state.unitAt(tile) == null).toList();
            if (around.isEmpty()) {
                return;
            }
            goal = around.get(roll(map, unit.id(), state.turn() / 3, around.size()));
        }
        List<Integer> path = routes.to(goal);
        var reachable = state.reachable(unit, map, Faction.BARBARIANS);
        for (int i = path.size() - 1; i > 0; i--) {
            if (reachable.containsKey(path.get(i)) && state.unitAt(path.get(i)) == null) {
                record(new Deed(match, match.march(unit.id(), path.get(i), OWNER), Table.OBSERVER));
                return;
            }
        }
    }

    private boolean record(Deed deed) {
        if (deed.after() == match) {
            return false;
        }
        deeds.add(deed);
        match = deed.after();
        return true;
    }
}
