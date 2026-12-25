package io.github.kikomola.civicraft.core;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Lo que un pueblo descubre con su cultura: la manera de gobernarse y de hacer las cosas. Es otro arbol, con las mismas
 * edades que el de {@link Technology} salvo El End.
 */
public enum Idea implements Lore<Idea> {
    // Madera.
    VILLAGE_CODE(1, 1, List.of()),
    BARTER(1, 2, List.of()),
    PATROLS(1, 3, List.of()),
    FIRESIDE_TALES(1, 4, List.of(Project.JUKEBOX)),

    // Piedra.
    FIRST_GOVERNMENTS(2, 1, List.of(), VILLAGE_CODE),
    COLONIZATION(2, 2, List.of(), BARTER),
    LEVIES(2, 3, List.of(), PATROLS),
    THEOLOGY(2, 4, List.of(Project.HOLY_SITE), FIRESIDE_TALES),

    // Cobre.
    CENSUS(3, 1, List.of(), FIRST_GOVERNMENTS, COLONIZATION),
    GUILDS(3, 2, List.of(), COLONIZATION),
    MERCENARIES(3, 3, List.of(), LEVIES),
    FESTIVALS(3, 4, List.of(Project.ARTS_PLAZA), THEOLOGY),

    // Hierro.
    NOBILITY(4, 1, List.of(Project.WOODLAND_MANSION), CENSUS),
    URBANISM(4, 2, List.of(), CENSUS, GUILDS),
    LOGISTICS(4, 3, List.of(), GUILDS, MERCENARIES),
    SECLUSION(4, 4, List.of(Project.MONASTERY), FESTIVALS),

    // Redstone.
    KINGDOMS(5, 1, List.of(), NOBILITY, SECLUSION),
    FAIRS(5, 2, List.of(), URBANISM),
    SIEGES(5, 3, List.of(), LOGISTICS),
    DRAMA(5, 4, List.of(Project.THEATER), SECLUSION),

    // Diamante.
    /** Ademas, cabe una carta mas de cualquier clase. */
    BUREAUCRACY(6, 1, List.of(), KINGDOMS, FAIRS),
    ENLIGHTENMENT(6, 2, List.of(), FAIRS, DRAMA),
    ROYAL_GUARD(6, 3, List.of(), KINGDOMS, SIEGES),
    LITURGY(6, 4, List.of(Project.CATHEDRAL), DRAMA),

    // Netherita.
    LEGACY(7, 1, List.of(), BUREAUCRACY),
    END_RACE(7, 2, List.of(), ENLIGHTENMENT),
    TOTAL_WAR(7, 3, List.of(), ROYAL_GUARD),
    ARCHAEOLOGY(7, 4, List.of(Project.MUSEUM), ENLIGHTENMENT, LITURGY);

    public static final int ERAS = 7;
    /** Filas del arbol: el estado, la economia, la guerra y las artes. */
    public static final int ROWS = 4;
    private static final Map<Project, Idea> BY_PROJECT = new EnumMap<>(Project.class);

    static {
        for (Idea idea : values()) {
            idea.projects.forEach(project -> BY_PROJECT.put(project, idea));
        }
    }

    private final int era;
    private final int row;
    private final int cost;
    private final List<Idea> requires;
    /** Lo que permite producir. */
    public final List<Project> projects;

    Idea(int era, int row, List<Project> projects, Idea... requires) {
        this.era = era;
        this.row = row;
        cost = new int[] {8, 22, 52, 105, 180, 290, 430}[era - 1];
        this.projects = projects;
        this.requires = List.of(requires);
    }

    @Override
    public int era() {
        return era;
    }

    @Override
    public int row() {
        return row;
    }

    /** Cultura que cuesta. */
    @Override
    public int cost() {
        return cost;
    }

    @Override
    public List<Idea> requires() {
        return requires;
    }

    @Override
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** La que permite un proyecto, o {@code null} si no depende de ninguna. */
    public static Idea of(Project project) {
        return BY_PROJECT.get(project);
    }

    /** Los gobiernos que trae. */
    public List<Government> governments() {
        return Arrays.stream(Government.values()).filter(government -> government.idea == this).toList();
    }

    /** Las cartas que trae. */
    public List<Policy> policies() {
        return Arrays.stream(Policy.values()).filter(policy -> policy.idea == this).toList();
    }
}
