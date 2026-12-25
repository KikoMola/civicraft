package io.github.kikomola.civicraft.core;

import java.util.Map;
import java.util.Set;

/**
 * Dos unidades propias que pueden convertirse en una para siempre: dos tropas iguales, en una manada, y ciertas parejas de
 * una faccion, en una montura.
 *
 * @param partner la otra, al lado, en cuya casilla se quedan
 * @param result  la que resulta. Conserva el identificador de la primera y acaba su turno
 * @param missing tecnologia que hace falta y no se conoce, o {@code null}
 */
public record Fusion(Unit partner, Unit result, Technology missing) {
    /** Las que permiten montar y juntarse en manadas. */
    public static final Technology RIDING = Technology.HUSBANDRY;
    public static final Technology HERDING = Technology.TAMING;

    /** Las parejas que forman cada montura. */
    private static final Map<Set<UnitType>, UnitType> MOUNTS = Map.of(
            Set.of(UnitType.MILITIA, UnitType.CAMEL_SCOUT), UnitType.DUNE_LANCER,
            Set.of(UnitType.SNOW_GOLEM, UnitType.POLAR_BEAR), UnitType.BEAR_GUNNER,
            Set.of(UnitType.MILITIA, UnitType.HORSE_RIDER), UnitType.CAVALRY,
            Set.of(UnitType.MILITIA, UnitType.PARROT), UnitType.FALCONER,
            Set.of(UnitType.MILITIA, UnitType.WOLVES), UnitType.TRACKER,
            Set.of(UnitType.PATROL, UnitType.RAVAGER), UnitType.SIEGE_BEAST,
            Set.of(UnitType.HOGLIN, UnitType.PIGLIN_BRUTE), UnitType.BRUTE_RIDER,
            Set.of(UnitType.ENDERMAN, UnitType.SHULKER), UnitType.PORTER);

    /** Lo que saldria de juntarlas, o {@code null} si no pegan. */
    static Fusion of(Unit unit, Unit partner, Research known) {
        if (unit.id() == partner.id() || unit.owner() != partner.owner() || unit.herd() || partner.herd()) {
            return null;
        }
        boolean herd = unit.type() == partner.type() && unit.type().isGregarious();
        UnitType type = herd ? unit.type() : unit.type() == partner.type() ? null : MOUNTS.get(Set.of(unit.type(), partner.type()));
        if (type == null) {
            return null;
        }
        Technology needed = herd ? HERDING : RIDING;
        return new Fusion(partner, new Unit(unit.id(), type, unit.owner(), partner.tile(), 0, Order.NONE,
                (unit.health() + partner.health() + 1) / 2, 0, null, Math.max(unit.poison(), partner.poison()), herd, true, unit.adrift() || partner.adrift(), -1, Math.max(unit.armor(), partner.armor()),
                unit.trained() && partner.trained()),
                known.has(needed) ? null : needed);
    }

    /** Con quien forma montura una unidad, o {@code null}. */
    public static UnitType rider(UnitType type) {
        return MOUNTS.keySet().stream().filter(pair -> pair.contains(type)).flatMap(Set::stream).filter(other -> other != type)
                .min(UnitType::compareTo).orElse(null);
    }

    /** Las dos unidades de las que sale una montura. */
    public static Set<UnitType> partsOf(UnitType mount) {
        return MOUNTS.entrySet().stream().filter(entry -> entry.getValue() == mount).map(Map.Entry::getKey).findFirst().orElse(Set.of());
    }
}
