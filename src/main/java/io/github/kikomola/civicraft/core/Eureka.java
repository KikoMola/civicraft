package io.github.kikomola.civicraft.core;

import java.util.function.Predicate;
import java.util.function.ToIntFunction;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * La chispa de una tecnologia: algo concreto que, una vez hecho, la abarata para siempre. Casi todas se miran en como van
 * las cosas; unas pocas saltan en el momento ({@link #kindled}, {@link #splurging}).
 *
 * @param have lo que ya se tiene de ello
 * @param need lo que hace falta
 */
public record Eureka(int have, int need) {
    /** Lo que se ahorra, en tanto por ciento. */
    public static final int DISCOUNT = 40;
    /** Esmeraldas que hay que gastar de una vez para dar con los cofres de ender. */
    static final int SPLURGE = 200;
    /** Lo que solo pasa en un momento no se puede llevar a medias. */
    private static final Eureka DEED = new Eureka(0, 1);

    public boolean isLit() {
        return have >= need;
    }

    /** @param view el estado tal y como lo conoce el jugador */
    public static Eureka of(Technology technology, GameState view, int player, BoardMap map) {
        Sum sum = new Sum(view, player, map);
        return switch (technology) {
            case FISHING -> sum.cities(1, city -> IntStream.range(0, HexGrid.DIRECTIONS).map(d -> map.grid().neighbor(city.tile(), d))
                    .anyMatch(tile -> tile >= 0 && map.tile(tile).terrain().water));
            case HUSBANDRY -> sum.explored(tile -> tile.resource().isLivestock());
            case POTTERY -> sum.largest(3);
            case TRAILS -> sum.cities(2, city -> true);
            case MINING -> sum.explored(tile -> tile.resource().improvement == Improvement.Kind.MINE);
            case DRILL -> new Eureka(view.camps().size() + (int) view.units().stream()
                    .filter(unit -> unit.owner() != player && !unit.type().isCivilian()).count(), 1);
            case CAMPFIRES -> sum.units(1, unit -> unit.health() < Unit.MAX_HEALTH);
            case CARPENTRY -> sum.land(2, tile -> tile.feature() == Feature.FOREST);
            case IRRIGATION -> sum.improvements(2, Improvement.Kind.FARM);
            case WRITING -> new Eureka((int) Stream.concat(view.cities().stream().map(City::owner), view.units().stream().map(Unit::owner))
                    .filter(owner -> owner != player && owner < Barbarians.OWNER).distinct().count(), 1);
            case TRADE -> new Eureka((int) sum.own().flatMap(city -> city.territory().stream().filter(city::exploits))
                    .map(tile -> map.tile(tile).resource()).filter(resource -> resource != Resource.NONE).distinct().count(), 2);
            case MASONRY -> sum.improvements(1, Improvement.Kind.MINE);
            case RITES -> sum.explored(tile -> tile.isLand() && tile.relief() == Relief.MOUNTAIN);
            case CARTOGRAPHY -> new Eureka((int) sum.tiles().count(), map.grid().tileCount() / 3);
            case MILLING -> sum.built(1, Project.GRANARY);
            case TEACHING -> sum.built(1, Project.LIBRARY);
            case COINAGE -> new Eureka(view.emeraldsOf(player), 60);
            case SMELTING -> new Eureka(view.mines(player, Resource.IRON, map), 1);
            case ARMOR -> sum.units(3, unit -> unit.type().isTroop());
            case LIGHTHOUSES -> sum.built(1, Project.HARBOR);
            case FORESTRY -> sum.improvements(6, null);
            case ENCHANTING -> sum.built(1, Project.CAMPUS);
            case BANKING -> sum.built(2, Project.MARKET);
            case FORGING -> sum.improvements(3, Improvement.Kind.MINE);
            case FORTIFICATION -> sum.built(2, Project.WALLS);
            case HERBALISM -> sum.land(1, tile -> tile.feature() == Feature.MARSH || tile.feature() == Feature.JUNGLE);
            case BREWING -> sum.units(1, unit -> unit.type() == UnitType.WITCH);
            case INVOCATION -> sum.units(1, unit -> unit.type() == UnitType.WARDEN || unit.type() == UnitType.GHAST);
            case ARCHERY, MONUMENTS, ENDER_CHESTS, TRIAL_CHAMBERS -> DEED;
            case BREEDING -> sum.improvements(3, Improvement.Kind.PASTURE);
            case PRINTING -> sum.built(3, Project.LIBRARY);
            case RAILWAYS -> new Eureka((int) view.roads().stream().filter(road -> road.owner() == player).count(), 10);
            case REDSTONE -> sum.built(2, Project.WORKSHOP);
            case RESONANCE -> new Eureka(view.mines(player, Resource.SCULK, map), 1);
            case TAMING -> sum.units(1, unit -> unit.herd() || unit.type().isMount());
            case DRY_DOCKS -> sum.units(3, unit -> unit.type().sails && unit.type().isTroop());
            case GREENHOUSES -> sum.largest(12);
            case ASTRONOMY -> sum.district(1, Project.CAMPUS);
            case BAZAARS -> sum.built(2, Project.BANK);
            case BLAST_FURNACES -> sum.district(2, Project.INDUSTRIAL_QUARTER);
            case DIAMOND -> sum.built(2, Project.ARMORY);
            case CONDUITS -> new Eureka(view.mines(player, Resource.PRISMARINE, map), 1);
            case BONE_MEAL -> sum.improvements(8, Improvement.Kind.FARM);
            case STAR_CHARTS -> sum.built(2, Project.OBSERVATORY);
            case AUTOMATION -> sum.built(2, Project.BLAST_FURNACE);
            case NETHERITE -> sum.built(1, Project.ACADEMY);
            case STRONGHOLDS -> new Eureka(sum.own().mapToInt(City::population).sum(), 40);
            case ENDER_EYES -> new Eureka(view.emeraldsOf(player), 300);
            case THE_END -> sum.built(1, Project.ENDER_EYES);
            case SOUL_RITES -> sum.units(2, unit -> unit.type() == UnitType.EVOKER);
            case END_CRYSTALS -> sum.built(1, Project.ROOST);
        };
    }

    /**
     * Las que saltan con un ataque: hundir un barco, derribar una muralla y vencer a una tropa, sobre todo si es mas fuerte. Tambien vence
     * quien la ve caer al defenderse.
     *
     * @param after el estado tras el ataque
     */
    static GameState kindled(GameState before, Strike strike, int player, GameState after) {
        City city = before.cityAt(strike.target());
        Unit unit = before.unit(strike.attacker());
        Unit attacker = unit != null && unit.type().isTransport() ? unit.cargo() : unit; // quien asalta es el pasajero
        Unit target = before.unitAt(strike.target());
        GameState next = after;
        if (city != null && city.walls() > 0 && strike.dealt() >= city.walls()) {
            next = next.sparked(Technology.RESONANCE, player);
        }
        if (city == null && target != null && strike.targetFalls()) {
            next = target.type().sails ? next.sparked(Technology.MONUMENTS, player) : next;
            next = defeated(target, attacker, player, next);
        }
        return strike.attackerFalls() && attacker.type().trait != UnitType.Trait.EXPLOSIVE
                ? defeated(attacker, target, city != null ? city.owner() : target.owner(), next) : next;
    }

    /** @param winner quien la ha vencido, o {@code null} si ha sido una ciudad */
    private static GameState defeated(Unit fallen, Unit winner, int player, GameState state) {
        if (!fallen.type().isTroop()) {
            return state;
        }
        GameState next = state.sparked(Technology.ARCHERY, player);
        return winner != null && fallen.type().strength > winner.type().strength ? next.sparked(Technology.TRIAL_CHAMBERS, player) : next;
    }

    /** Si entre dos momentos de un mismo turno ha hecho un gran gasto. */
    static boolean splurging(GameState before, GameState after, int player) {
        return before.turn() == after.turn() && before.emeraldsOf(player) - after.emeraldsOf(player) >= SPLURGE;
    }

    /** Las cuentas de lo que tiene un jugador. */
    private record Sum(GameState view, int player, BoardMap map) {
        Stream<City> own() {
            return view.cities().stream().filter(city -> city.owner() == player);
        }

        Eureka cities(int need, Predicate<City> suits) {
            return new Eureka((int) own().filter(suits).count(), need);
        }

        Eureka built(int need, Project project) {
            return cities(need, city -> city.industry().has(project));
        }

        /** Habitantes de su ciudad mas poblada. */
        Eureka largest(int need) {
            return best(need, City::population);
        }

        /** Lo que gana por sus vecinas el mejor de sus barrios de una clase. */
        Eureka district(int need, Project district) {
            return best(need, city -> city.industry().has(district) ? city.districtYield(district, city.industry().siteOf(district), map) - 1 : 0);
        }

        private Eureka best(int need, ToIntFunction<City> measure) {
            return new Eureka(own().mapToInt(measure).max().orElse(0), need);
        }

        Eureka units(int need, Predicate<Unit> suits) {
            return new Eureka((int) view.units().stream().filter(unit -> unit.owner() == player && suits.test(unit)).count(), need);
        }

        /** Mejoras en pie. @param kind de que clase, o {@code null} si valen todas */
        Eureka improvements(int need, Improvement.Kind kind) {
            return new Eureka((int) own().flatMap(city -> city.improvements().stream())
                    .filter(improvement -> !improvement.pillaged() && (kind == null || improvement.kind() == kind)).count(), need);
        }

        /** Casillas dentro de sus fronteras. */
        Eureka land(int need, Predicate<Tile> suits) {
            return new Eureka((int) own().flatMap(city -> city.territory().stream()).filter(tile -> suits.test(map.tile(tile))).count(), need);
        }

        IntStream tiles() {
            return IntStream.range(0, map.grid().tileCount()).filter(view.fog()::isExplored);
        }

        Eureka explored(Predicate<Tile> suits) {
            return new Eureka(tiles().anyMatch(tile -> suits.test(map.tile(tile))) ? 1 : 0, 1);
        }
    }
}
