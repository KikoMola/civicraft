package io.github.kikomola.civicraft.core;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/** Decide a que ciudad ajena ir y si hay fuerzas para tomarla, con lo que sabe un jugador que lleva la maquina. */
final class General {
    /** Hasta donde se busca enemigo, en casillas a pie desde las ciudades propias. */
    private static final int THEATRE = 24;
    /** A que distancia del objetivo esperan las que llegan antes. */
    static final int CAMP_NEAR = 2;
    static final int CAMP_FAR = 4;
    /** Hasta donde se extiende la reunion en torno a la ciudad de la que se sale. */
    static final int MUSTER = 3;
    /** Tropas que se cuenta con poder llevar en barca a la vez. */
    static final int LANDING_FORCE = 12;
    /** Barcas con las que hacerlo, en mas de un viaje si hace falta. */
    static final int FLEET = 8;
    /** Tropas a bordo con las que sale la flota. */
    private static final int WAVE = 5;
    /** Tropas a bordo con las que sale de todas formas de vez en cuando, y cada cuantos turnos. */
    private static final int SQUAD = 3;
    private static final int TIDE = 10;
    /** Hasta donde se navega para atacar, en casillas. */
    private static final int LONGEST_VOYAGE = 40;
    /** A que distancia de una ciudad propia se junta la flota. */
    static final int HARBOUR = 3;
    /** Tropas que caben en un frente: las demas solo se estorbarian. */
    static final int HOST = 14;
    /** Turnos en los que tiene que caer una ciudad para que compense el asedio. */
    private static final int PATIENCE = 6;
    /** Fuerza que se le supone a la guarnicion que no se ve. */
    private static final UnitType EXPECTED_GARRISON = UnitType.MILITIA;

    /** Tropas que hacen falta, ademas de dos por cada una que defienda, para tomar una ciudad a base de insistir. */
    private static final int HORDE = 8;
    /** Las que bastan si es la ultima ocasion de parar a su dueno. */
    private static final int LAST_STAND = 3;
    /** A que distancia de una ciudad estan las tropas que la defenderan. */
    private static final int RELIEF = 6;
    /** Lo que quita las ganas de un asedio asi. */
    private static final double RELUCTANCE = 40;

    enum Stage {
        /** Reunirse en casa hasta ser bastantes. */
        MUSTER,
        /** Ir todas juntas. */
        MARCH,
        /** Atacar la ciudad. */
        STORM
    }

    /**
     * @param base  ciudad propia de la que se sale, o {@code null} si hay que cruzar el mar
     * @param steps casillas a pie hasta el objetivo desde cada una, o {@link Integer#MAX_VALUE} si no se llega
     */
    record Campaign(City target, City base, int[] steps, Stage stage) {
        boolean isOverseas() {
            return base == null;
        }

        /** Si a una tropa hay que llevarla en barca. */
        boolean needsBoat(Unit unit) {
            return isOverseas() && unit.type().medium == UnitType.Medium.LAND && steps[unit.tile()] > THEATRE;
        }
    }

    /** Lo que anima a seguir con un asedio cada tropa que ya esta alli, para no ir de una ciudad a otra sin tomar ninguna. */
    private static final double MOMENTUM = 2;

    private final GameState view;
    private final Race race;
    private final List<Faction> factions;
    private final int player;
    private final BoardMap map;
    /** La tierra de quienes no dejan pasar a su ejercito. */
    private final BitSet barred;

    /** @param factions la de cada jugador */
    General(GameState view, Race race, List<Faction> factions, int player, BoardMap map) {
        this.view = view;
        this.race = race;
        this.factions = factions;
        this.player = player;
        this.map = map;
        barred = view.barred(new Unit(-1, UnitType.MILITIA, player, 0, 0));
    }

    /** Las tropas de un ejercito que bastan para una campana por tierra, las mas cercanas al objetivo. */
    List<Unit> host(List<Unit> army, Campaign campaign) {
        return army.stream().filter(unit -> unit.type().medium != UnitType.Medium.LAND || campaign.steps()[unit.tile()] <= THEATRE).sorted(Comparator.<Unit>comparingInt(unit -> unit.type().medium == UnitType.Medium.LAND
                ? campaign.steps()[unit.tile()] : map.grid().distance(unit.tile(), campaign.target().tile()))).limit(HOST).toList();
    }

    /** El objetivo por tierra que mas merece la pena, sin contar algunos, o {@code null}. */
    Campaign march(List<Unit> army, Set<Integer> except) {
        List<City> homes = view.cities().stream().filter(city -> city.owner() == player).toList();
        Campaign best = null;
        double bestScore = Double.NEGATIVE_INFINITY;
        for (City target : army.isEmpty() ? List.<City>of() : view.cities()) {
            if (CityState.is(target.owner()) || !view.atWar(player, target.owner()) || except.contains(target.tile())) { // tomar una ciudad-estado sale mas caro de lo que vale
                continue;
            }
            int[] steps = approaches(target);
            City base = homes.stream().filter(home -> steps[home.tile()] <= THEATRE)
                    .min(Comparator.<City>comparingInt(home -> steps[home.tile()]).thenComparingInt(City::tile)).orElse(null);
            if (base == null) {
                continue;
            }
            int losses = losses(target, within(army, target, steps, THEATRE));
            double score = prize(target) - 4.0 * steps[base.tile()] - 5.0 * losses + MOMENTUM * Math.min(HOST, within(army, target, steps, CAMP_FAR).size())
                    + (City.MAX_HEALTH - target.health()) / 10.0;
            // A quien esta a punto de ganar se le ataca con lo que haya: no hay tiempo de juntar mas.
            boolean urgent = target.industry().isTravelling();
            double reluctance = urgent ? 0 : RELUCTANCE;
            int horde = urgent ? LAST_STAND : HORDE;
            if (losses < 0 && score - reluctance > bestScore && within(army, target, steps, THEATRE).size() >= horde + (urgent ? 0 : 2 * defenders(target))) {
                bestScore = score - reluctance;
                best = new Campaign(target, base, steps, within(army, target, steps, CAMP_FAR).size() >= horde ? Stage.STORM : Stage.MARCH);
            }
            if (losses >= 0 && score > bestScore) {
                bestScore = score;
                best = new Campaign(target, base, steps, losses(target, within(army, target, steps, CAMP_FAR)) >= 0 ? Stage.STORM
                        : losses(target, within(army, target, steps, steps[base.tile()] + MUSTER)) >= 0 ? Stage.MARCH : Stage.MUSTER);
            }
        }
        return best;
    }

    /**
     * El objetivo al otro lado del mar que mas merece la pena, sin contar algunos, o {@code null}. Tiene que haber una ruta
     * conocida desde las costas propias hasta una playa.
     *
     * @param army   tropas que siguen en tierra, o en el aire o el agua por su cuenta
     * @param boats  barcas que llevan tropas
     */
    Campaign invasion(List<Unit> army, List<Unit> boats, Set<Integer> except) {
        List<Unit> aboard = boats.stream().map(Unit::cargo).toList();
        List<City> homes = view.cities().stream().filter(city -> city.owner() == player).toList();
        List<Unit> recruits = army.stream().filter(unit -> unit.type().medium == UnitType.Medium.LAND)
                .sorted(Comparator.<Unit>comparingInt(unit -> -unit.type().strength)).toList();
        // La flota sale entera; una vez en alta mar, ya no se vuelve.
        boolean underWay = boats.stream().anyMatch(boat -> homes.stream().allMatch(home -> map.grid().distance(home.tile(), boat.tile()) > HARBOUR + 1));
        Campaign best = null;
        double bestScore = Double.NEGATIVE_INFINITY;
        for (City target : recruits.isEmpty() && aboard.isEmpty() || homes.isEmpty() ? List.<City>of() : view.cities()) {
            if (CityState.is(target.owner()) || !view.atWar(player, target.owner()) || except.contains(target.tile())) { // tomar una ciudad-estado sale mas caro de lo que vale
                continue;
            }
            int[] steps = approaches(target);
            int voyage = voyage(steps, homes);
            if (voyage < 0) {
                continue;
            }
            List<Unit> committed = new ArrayList<>(within(army, target, steps, THEATRE));
            committed.addAll(aboard);
            army.stream().filter(unit -> unit.type().sails && !committed.contains(unit)).forEach(committed::add);
            List<Unit> force = new ArrayList<>(committed);
            recruits.stream().filter(unit -> !committed.contains(unit)).limit(Math.max(0, LANDING_FORCE - aboard.size())).forEach(force::add);
            int losses = losses(target, force, CAMP_FAR + 1);
            List<Unit> landed = within(army, target, steps, CAMP_FAR);
            double score = prize(target) - 2.0 * voyage - 5.0 * losses + MOMENTUM * Math.min(HOST, landed.size())
                    + (City.MAX_HEALTH - target.health()) / 10.0;
            // Como por tierra: a falta de otra cosa, a base de insistir.
            boolean stubborn = losses < 0 && force.size() >= HORDE + 2 * defenders(target);
            score -= stubborn ? RELUCTANCE : 0;
            if ((losses >= 0 || stubborn) && score > bestScore) {
                bestScore = score;
                boolean full = aboard.size() >= Math.min(WAVE, aboard.size() + recruits.size()) || aboard.size() >= SQUAD && view.turn() % TIDE == 0;
                best = new Campaign(target, null, steps, losses(target, landed) >= 0 || stubborn && landed.size() >= HORDE ? Stage.STORM : full || underWay ? Stage.MARCH : Stage.MUSTER);
            }
        }
        return best;
    }

    /** Si es una casilla en la que desembarcar para ir a por la ciudad a la que llevan esos pasos. */
    static boolean isBeach(int[] steps, int land) {
        return steps[land] >= CAMP_NEAR && steps[land] <= CAMP_FAR + 1;
    }

    /** Casillas de mar conocido desde las costas propias hasta la playa mas cercana, o -1 si no hay ruta. */
    private int voyage(int[] steps, List<City> homes) {
        HexGrid grid = map.grid();
        Unit boat = new Unit(-1, UnitType.BOAT, player, 0, 0);
        int[] sea = new int[grid.tileCount()];
        Arrays.fill(sea, -1);
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        for (int land = 0; land < steps.length; land++) {
            for (int d = 0; d < HexGrid.DIRECTIONS && isBeach(steps, land); d++) {
                int nb = grid.neighbor(land, d);
                if (nb >= 0 && sea[nb] < 0 && view.fog().isExplored(nb) && map.tile(nb).isNavigable() && !barred.get(nb) && view.canEnter(boat, nb, map)) {
                    sea[nb] = 0;
                    queue.add(nb);
                }
            }
        }
        while (!queue.isEmpty()) {
            int tile = queue.poll();
            if (homes.stream().anyMatch(home -> grid.distance(home.tile(), tile) <= HARBOUR)) {
                return sea[tile];
            }
            for (int d = 0; d < HexGrid.DIRECTIONS && sea[tile] < LONGEST_VOYAGE; d++) {
                int nb = grid.neighbor(tile, d);
                if (nb >= 0 && sea[nb] < 0 && view.fog().isExplored(nb) && map.tile(nb).isNavigable() && !barred.get(nb) && view.canEnter(boat, nb, map)) {
                    sea[nb] = sea[tile] + 1;
                    queue.add(nb);
                }
            }
        }
        return -1;
    }

    /** Las tropas que estan, como mucho, a esas casillas del objetivo por su camino. */
    private List<Unit> within(List<Unit> army, City target, int[] steps, int distance) {
        return army.stream().filter(unit -> switch (unit.type().medium) {
            case LAND -> steps[unit.tile()] <= distance;
            case AIR, AMPHIBIOUS -> map.grid().distance(unit.tile(), target.tile()) <= distance;
            // Los barcos ayudan si ya estan alli: no se cuenta con ellos para decidir una campana.
            case SEA -> map.grid().distance(unit.tile(), target.tile()) <= Math.min(distance, CAMP_FAR);
        }).toList();
    }

    /** Casillas a pie desde cada una hasta una ciudad, por tierra conocida y sin cruzar otras ciudades ajenas. */
    private int[] approaches(City target) {
        HexGrid grid = map.grid();
        int[] steps = new int[grid.tileCount()];
        Arrays.fill(steps, Integer.MAX_VALUE);
        steps[target.tile()] = 0;
        ArrayDeque<Integer> queue = new ArrayDeque<>(List.of(target.tile()));
        while (!queue.isEmpty()) {
            int tile = queue.poll();
            if (steps[tile] > THEATRE) {
                continue;
            }
            // Por los portales se pasa en los dos sentidos.
            for (int nb : IntStream.concat(IntStream.range(0, HexGrid.DIRECTIONS).map(d -> grid.neighbor(tile, d)),
                    IntStream.of(Ways.gateways(tile, map))).toArray()) {
                if (nb >= 0 && steps[nb] == Integer.MAX_VALUE && view.fog().isExplored(nb) && map.tile(nb).isPassable() && !barred.get(nb)) {
                    City city = view.cityAt(nb);
                    if (city == null || city.owner() == player) {
                        steps[nb] = steps[tile] + 1;
                        queue.add(nb);
                    }
                }
            }
        }
        return steps;
    }

    /** Tropas del dueno de una ciudad que hay cerca de ella. */
    private long defenders(City city) {
        return view.units().stream().filter(unit -> unit.owner() == city.owner() && unit.type().isTroop()
                && map.grid().distance(unit.tile(), city.tile()) <= RELIEF).count();
    }

    /** Lo que se gana con una ciudad. Un portal en marcha es lo mas urgente: puede ser el final. */
    private double prize(City city) {
        Industry works = city.industry();
        int portal = works.isTravelling() ? 120 : works.has(Project.ENDER_EYES) ? 60 : works.siteOf(Project.END_PORTAL) >= 0 ? 40 : 0;
        return city.population() / 2.0 + (race.isCapital(city.tile()) ? 30 : 0) + portal;
    }

    /** Las bajas que costaria tomar una ciudad, jugando el asedio turno a turno, o -1 si no caeria. */
    private int losses(City city, List<Unit> troops) {
        return losses(city, troops, CAMP_NEAR);
    }

    /** @param guarded a que distancia de la ciudad cuentan las tropas que la protegen */
    private int losses(City city, List<Unit> troops, int guarded) {
        int losses = 0;
        Unit seen = view.unitAt(city.tile());
        Unit garrison = seen != null ? seen : new Unit(-1, EXPECTED_GARRISON, city.owner(), city.tile(), 0);
        int walls = city.walls();
        int health = city.health();
        List<Unit> left = new ArrayList<>(troops);
        left.sort(Comparator.comparing((Unit unit) -> !unit.type().isRanged())); // antes los que no reciben respuesta
        // Cada tropa que ande por alli tendra ocupada a otra.
        long escort = view.units().stream().filter(unit -> unit.owner() == city.owner() && !unit.type().isCivilian()
                && unit.tile() != city.tile() && map.grid().distance(unit.tile(), city.tile()) <= guarded).count();
        left.subList(0, (int) Math.min(left.size(), escort)).clear();
        for (int turn = 0; turn < PATIENCE && !left.isEmpty(); turn++) {
            // La ciudad y su cuartel tambien disparan: se supone que a la mas malherida.
            for (int battery : walls > 0 ? city.batteries() : city.batteries().stream().filter(tile -> tile != city.tile()).toList()) {
                Unit prey = left.stream().min(Comparator.comparingInt(Unit::health)).orElse(null);
                if (prey != null) {
                    left.remove(prey);
                    Unit hurt = prey.hurt(Strike.damage(city.volley(battery), Strike.strength(prey)));
                    if (hurt.health() > 0) {
                        left.add(hurt);
                    } else {
                        losses++;
                    }
                }
            }
            int defense = city.strength(garrison, Nation.of(factions.get(city.owner()), Research.NONE)) - (walls == 0 && city.walls() > 0 ? City.WALL_STRENGTH : 0);
            int room = HexGrid.DIRECTIONS;
            // Las que caben alrededor se ayudan unas a otras.
            int siege = Math.min(GameState.MOST_SIEGE, GameState.SIEGE_STRENGTH * (left.size() - 1));
            for (Unit unit : List.copyOf(left)) {
                boolean ranged = unit.type().isRanged();
                if (!ranged && room-- <= 0) {
                    continue;
                }
                if (health == 0) {
                    if (unit.type().canSeize() && unit.type().medium == UnitType.Medium.LAND) {
                        return losses;
                    }
                    continue;
                }
                double damage = Strike.damage(Strike.strength(unit) + siege, defense);
                if (walls > 0) {
                    walls = Math.max(0, walls - (int) Math.round(damage * unit.type().siege));
                } else {
                    health = Math.max(0, health - (int) damage);
                }
                if (!ranged) {
                    left.remove(unit);
                    Unit hurt = unit.hurt(Strike.damage(defense, Strike.strength(unit) + siege));
                    if (health == 0 && walls == 0 && unit.type().canSeize()) {
                        return losses;
                    }
                    if (hurt.health() > 0) {
                        left.add(hurt);
                    } else {
                        losses++;
                    }
                }
            }
            walls = walls == 0 ? 0 : Math.min(city.maxWalls(), walls + City.WALL_REPAIR);
            health = Math.min(City.MAX_HEALTH, health + City.REPAIR);
        }
        return -1;
    }
}
