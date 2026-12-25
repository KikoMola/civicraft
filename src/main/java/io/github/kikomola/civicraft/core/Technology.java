package io.github.kikomola.civicraft.core;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Lo que un jugador puede investigar. Van por edades: ninguna depende de otra de su edad o posterior, asi que el orden
 * en que estan escritas es siempre valido para investigarlas.
 */
public enum Technology {
    /** Ademas, costas y lagos dan mas comida. */
    FISHING(1, 10, List.of(Project.BOAT, Project.DOLPHIN, Project.HARBOR), List.of(Improvement.Kind.PLATFORM)),
    POTTERY(1, 10, List.of(Project.GRANARY), List.of()),
    HUSBANDRY(1, 10, List.of(), List.of(Improvement.Kind.PASTURE)),
    MINING(1, 10, List.of(), List.of(Improvement.Kind.MINE)),
    DRILL(1, 12, List.of(Project.CAMP, Project.MILITIA, Project.VANGUARD), List.of()),

    /** Ademas, las unidades ven mas lejos y las barcas se atreven con el oceano. */
    CARTOGRAPHY(2, 36, List.of(), List.of(), FISHING),
    /** Ademas, los bosques dan mas produccion. */
    CARPENTRY(2, 30, List.of(Project.SHIPYARD, Project.GUARDIAN), List.of(), FISHING),
    WRITING(2, 24, List.of(Project.LIBRARY, Project.TEMPLE, Project.CLERIC), List.of(), POTTERY),
    TRADE(2, 30, List.of(Project.MARKET), List.of(), POTTERY),
    /** Las granjas dan mas comida. */
    IRRIGATION(2, 30, List.of(), List.of(), POTTERY, HUSBANDRY),
    MASONRY(2, 30, List.of(Project.WALLS), List.of(), MINING),
    SMELTING(2, 36, List.of(Project.BARRACKS, Project.HEAVY), List.of(), MINING, DRILL),

    MONUMENTS(3, 200, List.of(Project.ELDER_GUARDIAN), List.of(), CARTOGRAPHY, CARPENTRY),
    /** Las unidades se curan antes. */
    BREWING(3, 160, List.of(Project.ALLAY), List.of(), WRITING, TRADE),
    TAMING(3, 180, List.of(Project.GHAST), List.of(), IRRIGATION, SMELTING),
    /** Ademas, las minas dan mas produccion. */
    REDSTONE(3, 160, List.of(Project.WORKSHOP, Project.IRON_GOLEM), List.of(), MASONRY, SMELTING),
    RESONANCE(3, 180, List.of(Project.WARDEN), List.of(), MASONRY, SMELTING),

    /** El final del arbol: abre el camino a la victoria cientifica. */
    THE_END(4, 2400, List.of(Project.END_PORTAL, Project.ENDER_EYES, Project.EXPEDITION), List.of(),
            MONUMENTS, BREWING, TAMING, REDSTONE, RESONANCE);

    public static final int ERAS = 4;
    private static final Map<Project, Technology> BY_PROJECT = new EnumMap<>(Project.class);
    private static final Map<Improvement.Kind, Technology> BY_IMPROVEMENT = new EnumMap<>(Improvement.Kind.class);

    static {
        for (Technology technology : values()) {
            technology.projects.forEach(project -> BY_PROJECT.put(project, technology));
            technology.improvements.forEach(kind -> BY_IMPROVEMENT.put(kind, technology));
        }
    }

    /** De 1 a {@link #ERAS}. */
    public final int era;
    /** Ciencia que cuesta. */
    public final int cost;
    /** Lo que permite producir. */
    public final List<Project> projects;
    /** Lo que permite construir a los constructores. */
    public final List<Improvement.Kind> improvements;
    /** Las que hay que conocer antes. */
    public final List<Technology> requires;

    Technology(int era, int cost, List<Project> projects, List<Improvement.Kind> improvements, Technology... requires) {
        this.era = era;
        this.cost = cost;
        this.projects = projects;
        this.improvements = improvements;
        this.requires = List.of(requires);
    }

    /** La que permite un proyecto, o {@code null} si se sabe hacer desde el principio. */
    public static Technology of(Project project) {
        return BY_PROJECT.get(project);
    }

    /** La que permite una mejora, o {@code null} si se sabe hacer desde el principio. */
    public static Technology of(Improvement.Kind kind) {
        return BY_IMPROVEMENT.get(kind);
    }

    /** Esta y todo lo que hay que conocer antes de ella, en un orden en el que se puede investigar. */
    List<Technology> lineage() {
        List<Technology> all = new ArrayList<>();
        for (Technology technology : requires) {
            technology.lineage().stream().filter(t -> !all.contains(t)).forEach(all::add);
        }
        all.add(this);
        return all;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
