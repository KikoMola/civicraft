package io.github.kikomola.civicraft.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;

/**
 * Las ideas de un jugador y como se gobierna. Inmutable.
 *
 * @param study      las ideas que conoce y las que esta madurando
 * @param government su gobierno
 * @param policies   las cartas que tiene puestas
 * @param unrest     turnos que faltan para que el gobierno y las cartas surtan efecto. Cambiar cuesta uno
 * @param open       si este turno puede quitar cartas sin que le cueste nada: porque acaba de descubrir algo o porque ya esta cambiando
 */
public record Culture(Study<Idea> study, Government government, List<Policy> policies, int unrest, boolean open) {
    public static final Culture NONE = knowing(List.of());
    /** Turnos sin gobierno al cambiarlo, o al quitar cartas cuando no toca. */
    static final int UNREST = 1;
    // Lo que se ahorra con algunas cartas y gobiernos, en tanto por ciento.
    private static final int CONSCRIPTION_SAVINGS = 25;
    private static final int PUBLIC_WORKS_SAVINGS = 30;
    private static final int HOMESTEADS_SAVINGS = 50;
    private static final int CRAFTSMEN_SAVINGS = 15;
    private static final int CITY_PLANNING_SAVINGS = 25;
    private static final int END_FUND_SAVINGS = 15;
    private static final int REPUBLIC_SAVINGS = 10;
    private static final int THEOCRACY_SAVINGS = 50;
    private static final int MERCHANT_LEAGUE_SAVINGS = 25;
    private static final int NIGHT_WATCH_STRENGTH = 5;
    private static final int NIGHT_WATCH_SIGHT = 1;
    private static final int DISCIPLINE_STRENGTH = 2;
    private static final int OLIGARCHY_STRENGTH = 3;
    private static final int PALACE_GUARD_STRENGTH = 6;
    private static final double SAPPERS_DAMAGE = 1.5;
    private static final int SOLDIERS_PAY_TROOPS = 2;
    private static final int MONARCHY_TROOPS = 1;
    private static final int MONARCHY_REPAIR = 2;
    private static final int PLUNDER_EMERALDS = 40;
    private static final int AUTOCRACY_YIELD = 2;
    private static final int SCHOLARS_SCIENCE = 2;
    private static final int MARKET_DAYS_EMERALDS = 2;

    public Culture {
        policies = List.copyOf(policies);
    }

    /** Quien conoce estas ideas y sigue siendo una tribu. */
    public static Culture knowing(Collection<Idea> ideas) {
        return new Culture(Study.knowing(ideas), Government.TRIBE, List.of(), 0, false);
    }

    public boolean has(Idea idea) {
        return study.has(idea);
    }

    /** Si ya se sabe levantar un proyecto. */
    public boolean allows(Project project) {
        return Idea.of(project) == null || has(Idea.of(project));
    }

    public boolean allows(Government other) {
        return other.idea == null || has(other.idea);
    }

    public boolean allows(Policy policy) {
        return has(policy.idea);
    }

    /** Si queda alguna idea por descubrir y no se ha decidido cual. */
    public boolean isIdle() {
        return study.plan().isEmpty() && Arrays.stream(Idea.values()).anyMatch(idea -> !has(idea));
    }

    Culture planning(Idea idea, boolean append) {
        return with(study.planning(idea, append));
    }

    private Culture with(Study<Idea> newStudy) {
        return newStudy == study ? this : new Culture(newStudy, government, policies, unrest, open);
    }

    /** Tras un turno. Al descubrir algo se pueden cambiar las cartas. */
    Culture advanced(int points) {
        Study<Idea> next = study.advanced(points);
        return new Culture(next, government, policies, Math.max(0, unrest - 1), next.known().size() > study.known().size());
    }

    // --- Gobierno ---

    /** Huecos de una clase. */
    public int slots(Policy.Kind kind) {
        return switch (kind) {
            case WAR -> government.war;
            case ECONOMY -> government.economy;
            case WILD -> government.wild + (has(Idea.BUREAUCRACY) ? 1 : 0);
        };
    }

    /** Si estas cartas caben a la vez: las que no tengan sitio en los huecos de su clase van a los que admiten cualquiera. */
    private boolean fits(List<Policy> cards) {
        int wild = 0;
        for (Policy.Kind kind : Policy.Kind.values()) {
            int count = (int) cards.stream().filter(card -> card.kind == kind).count();
            wild += kind == Policy.Kind.WILD ? count : Math.max(0, count - slots(kind));
        }
        return wild <= slots(Policy.Kind.WILD);
    }

    /** Si una carta que no esta puesta cabe tal y como estan las demas. */
    public boolean hasRoomFor(Policy policy) {
        return fits(plus(policy));
    }

    /** Si tiene un hueco vacio y una carta que poner en el. */
    public boolean hasRoom() {
        return Arrays.stream(Policy.values()).anyMatch(policy -> allows(policy) && !policies.contains(policy) && hasRoomFor(policy));
    }

    private List<Policy> plus(Policy policy) {
        List<Policy> all = new ArrayList<>(policies);
        all.add(policy);
        return all;
    }

    /** Pone una carta en un hueco vacio, que siempre se puede, o devuelve esta misma cultura si no es legal. */
    Culture enacting(Policy policy) {
        return !allows(policy) || policies.contains(policy) || !hasRoomFor(policy) ? this
                : new Culture(study, government, plus(policy), unrest, open);
    }

    /** Quita una carta. Si no acaba de descubrir nada, cuesta lo mismo que cambiar de gobierno. */
    Culture repealing(Policy policy) {
        return !policies.contains(policy) ? this
                : new Culture(study, government, policies.stream().filter(card -> card != policy).toList(), open ? unrest : UNREST, true);
    }

    /** Cambia de gobierno. Se quedan las cartas que quepan. */
    Culture adopting(Government next) {
        if (next == government || !allows(next)) {
            return this;
        }
        Culture changed = new Culture(study, next, List.of(), UNREST, true);
        for (Policy policy : policies) {
            changed = changed.enacting(policy);
        }
        return changed;
    }

    /** Si el gobierno y las cartas surten efecto. */
    public boolean isSettled() {
        return unrest == 0;
    }

    /** Si se nota una carta. */
    boolean applies(Policy policy) {
        return isSettled() && policies.contains(policy);
    }

    /** Si se nota la ventaja de un gobierno. */
    boolean applies(Government other) {
        return isSettled() && government == other;
    }

    private int with(Policy policy, int bonus) {
        return applies(policy) ? bonus : 0;
    }

    private int with(Government other, int bonus) {
        return applies(other) ? bonus : 0;
    }

    // --- Ventajas ---

    /** Lo que se ahorra en un proyecto, en tanto por ciento. */
    int savings(Project project) {
        return switch (project) {
            case BUILDER -> with(Policy.PUBLIC_WORKS, PUBLIC_WORKS_SAVINGS);
            case SETTLER -> with(Policy.HOMESTEADS, HOMESTEADS_SAVINGS);
            case CLERIC -> with(Government.THEOCRACY, THEOCRACY_SAVINGS);
            default -> project.isTroop() ? with(Policy.CONSCRIPTION, CONSCRIPTION_SAVINGS)
                    : project.isDistrict() ? with(Policy.CITY_PLANNING, CITY_PLANNING_SAVINGS)
                    : project.theme() == Project.Theme.FEATS ? with(Policy.END_FUND, END_FUND_SAVINGS)
                    : project.theme() == Project.Theme.BUILDINGS
                            ? with(Policy.CRAFTSMEN, CRAFTSMEN_SAVINGS) + with(Government.REPUBLIC, REPUBLIC_SAVINGS) : 0;
        };
    }

    /** Lo que paga en esmeraldas por algo. */
    int haggle(int price) {
        return Math.ceilDiv(price * (100 - with(Government.MERCHANT_LEAGUE, MERCHANT_LEAGUE_SAVINGS)), 100);
    }

    /** Lo que da de mas de cada cosa la capital. */
    int capitalYield() {
        return with(Government.AUTOCRACY, AUTOCRACY_YIELD);
    }

    /** Esmeraldas de mas de una ciudad. @param taxes las que ya da por sus habitantes, y {@code goods}, por sus recursos */
    int emeralds(int taxes, int goods, boolean market) {
        return with(Policy.TAX_ROLLS, taxes) + with(Policy.TRADE_POSTS, goods) + (market ? with(Policy.MARKET_DAYS, MARKET_DAYS_EMERALDS) : 0);
    }

    int campusScience() {
        return with(Policy.SCHOLARS, SCHOLARS_SCIENCE);
    }

    /** Tropas de mas que no cobran. */
    int freeTroops(int cities) {
        return with(Policy.SOLDIERS_PAY, SOLDIERS_PAY_TROOPS) + with(Government.MONARCHY, MONARCHY_TROOPS) * cities;
    }

    /** Fuerza de mas de una unidad, ataque o se defienda. */
    int strength(UnitType type) {
        return type.isTroop() && !type.isRanged() ? with(Government.OLIGARCHY, OLIGARCHY_STRENGTH) : 0;
    }

    /** Fuerza de mas al luchar contra un jugador, o contra los barbaros. */
    int zeal(int rival) {
        return rival == Barbarians.OWNER ? with(Policy.NIGHT_WATCH, NIGHT_WATCH_STRENGTH) : 0;
    }

    /** Fuerza de mas de sus unidades al defenderse. */
    int discipline() {
        return with(Policy.DISCIPLINE, DISCIPLINE_STRENGTH);
    }

    int cityStrength() {
        return with(Policy.PALACE_GUARD, PALACE_GUARD_STRENGTH);
    }

    /** Por cuanto se multiplica el dano a las murallas. */
    double wallDamage() {
        return applies(Policy.SAPPERS) ? SAPPERS_DAMAGE : 1;
    }

    /** Por cuanto se multiplica lo que se reparan las suyas. */
    int wallRepair() {
        return applies(Government.MONARCHY) ? MONARCHY_REPAIR : 1;
    }

    /** Casillas de mas a las que ve una unidad. */
    int sight(UnitType type) {
        return type.isTroop() ? with(Policy.NIGHT_WATCH, NIGHT_WATCH_SIGHT) : 0;
    }

    /** Esmeraldas que se lleva al tomar una ciudad. */
    int plunder() {
        return with(Policy.PLUNDER, PLUNDER_EMERALDS);
    }
}
