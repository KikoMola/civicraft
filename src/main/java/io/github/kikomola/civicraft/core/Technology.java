package io.github.kikomola.civicraft.core;

import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Lo que un jugador puede investigar. Van por edades, que se llaman como los materiales de Minecraft: ninguna depende de
 * otra de su edad o posterior, asi que el orden en que estan escritas es siempre valido para investigarlas.
 */
public enum Technology implements Lore<Technology> {
    // Madera.
    /** Ademas, costas y lagos dan mas comida. */
    FISHING(1, 1, List.of(Project.BOAT, Project.DOLPHIN, Project.HARBOR), List.of(Improvement.Kind.PLATFORM)),
    HUSBANDRY(1, 2, List.of(), List.of(Improvement.Kind.PASTURE)),
    POTTERY(1, 3, List.of(Project.GRANARY), List.of()),
    /** Las ciudades se unen solas con caminos. */
    TRAILS(1, 4, List.of(), List.of()),
    MINING(1, 5, List.of(), List.of(Improvement.Kind.MINE)),
    DRILL(1, 6, List.of(Project.CAMP, Project.MILITIA, Project.VANGUARD), List.of()),
    /** Las unidades que descansan se curan antes. */
    CAMPFIRES(1, 7, List.of(), List.of()),

    // Piedra.
    /** Ademas, los bosques dan mas produccion. */
    CARPENTRY(2, 1, List.of(Project.SHIPYARD, Project.GUARDIAN), List.of(), FISHING),
    /** Las granjas dan mas comida. */
    IRRIGATION(2, 2, List.of(), List.of(), HUSBANDRY, POTTERY),
    WRITING(2, 3, List.of(Project.LIBRARY), List.of(), POTTERY),
    TRADE(2, 4, List.of(Project.MARKET, Project.MERCHANT), List.of(), POTTERY, TRAILS),
    MASONRY(2, 5, List.of(Project.WALLS, Project.DESERT_PYRAMID), List.of(), MINING),
    /** Las ciudades amuralladas y los cuarteles disparan a quien se acerque. */
    ARCHERY(2, 6, List.of(), List.of(), DRILL),
    RITES(2, 7, List.of(Project.TEMPLE, Project.CLERIC, Project.JUNGLE_TEMPLE), List.of(), CAMPFIRES),

    // Cobre.
    /** Las unidades ven mas lejos y las barcas se atreven con el oceano. */
    CARTOGRAPHY(3, 1, List.of(), List.of(), CARPENTRY),
    MILLING(3, 2, List.of(Project.MILL), List.of(), IRRIGATION),
    TEACHING(3, 3, List.of(Project.CAMPUS), List.of(), WRITING),
    COINAGE(3, 4, List.of(Project.COMMERCIAL_QUARTER), List.of(), TRADE),
    SMELTING(3, 5, List.of(Project.BARRACKS, Project.HEAVY), List.of(), MASONRY, ARCHERY),
    /** La primera de las tres que visten a las tropas. */
    ARMOR(3, 6, List.of(), List.of(), ARCHERY),
    HERBALISM(3, 7, List.of(Project.WITCH), List.of(), RITES, DRILL),

    // Hierro.
    LIGHTHOUSES(4, 1, List.of(Project.LIGHTHOUSE), List.of(), CARTOGRAPHY),
    FORESTRY(4, 2, List.of(), List.of(Improvement.Kind.SAWMILL), MILLING),
    ENCHANTING(4, 3, List.of(Project.ENCHANTING_HALL), List.of(), TEACHING, HERBALISM),
    BANKING(4, 4, List.of(Project.BANK), List.of(), COINAGE, TEACHING),
    FORGING(4, 5, List.of(Project.WORKSHOP, Project.IRON_GOLEM), List.of(), SMELTING),
    FORTIFICATION(4, 6, List.of(Project.REINFORCED_WALLS, Project.ARMORY), List.of(), ARMOR, SMELTING),
    /** Ademas, las unidades se curan aun antes. */
    BREWING(4, 7, List.of(Project.ALLAY), List.of(), HERBALISM),

    // Redstone.
    MONUMENTS(5, 1, List.of(Project.ELDER_GUARDIAN, Project.OCEAN_MONUMENT), List.of(), LIGHTHOUSES),
    /** Los pastos dan mas de todo. */
    BREEDING(5, 2, List.of(), List.of(), FORESTRY),
    /** Las bibliotecas dan mas ciencia. */
    PRINTING(5, 3, List.of(Project.GREAT_LIBRARY), List.of(), ENCHANTING),
    /** Los caminos entre ciudades llevan vias. */
    RAILWAYS(5, 4, List.of(), List.of(), BANKING, FORGING),
    /** Las minas dan mas produccion. */
    REDSTONE(5, 5, List.of(Project.INDUSTRIAL_QUARTER), List.of(), FORGING),
    RESONANCE(5, 6, List.of(Project.WARDEN, Project.ANCIENT_CITY), List.of(), FORTIFICATION),
    TAMING(5, 7, List.of(Project.GHAST), List.of(), FORGING, BREWING),

    // Diamante.
    DRY_DOCKS(6, 1, List.of(Project.DRY_DOCK), List.of(), MONUMENTS, REDSTONE),
    GREENHOUSES(6, 2, List.of(Project.GREENHOUSE), List.of(), BREEDING),
    ASTRONOMY(6, 3, List.of(Project.OBSERVATORY), List.of(), PRINTING),
    BAZAARS(6, 4, List.of(Project.GRAND_BAZAAR), List.of(), RAILWAYS),
    BLAST_FURNACES(6, 5, List.of(Project.BLAST_FURNACE), List.of(), REDSTONE),
    DIAMOND(6, 6, List.of(Project.ACADEMY), List.of(), REDSTONE, RESONANCE),
    TRIAL_CHAMBERS(6, 7, List.of(Project.BREEZE, Project.OMINOUS_CHAMBER), List.of(), TAMING),

    // Netherita.
    /** Los barcos andan mas y ven mas lejos. */
    CONDUITS(7, 1, List.of(), List.of(), DRY_DOCKS),
    /** Las granjas vuelven a dar mas y los constructores hacen una obra mas. */
    BONE_MEAL(7, 2, List.of(), List.of(), GREENHOUSES),
    /** Descubre el mapa entero. */
    STAR_CHARTS(7, 3, List.of(), List.of(), ASTRONOMY),
    /** Terminar algo ya cuesta menos esmeraldas. */
    ENDER_CHESTS(7, 4, List.of(), List.of(), BAZAARS),
    AUTOMATION(7, 5, List.of(Project.FACTORY), List.of(), BLAST_FURNACES),
    NETHERITE(7, 6, List.of(Project.OBSIDIAN_WALLS, Project.NETHERITE_BEACON), List.of(), DIAMOND, BLAST_FURNACES),
    INVOCATION(7, 7, List.of(Project.EVOKER, Project.ROOST), List.of(), TRIAL_CHAMBERS, ASTRONOMY),

    // El End: un paso de la victoria cientifica cada una, y cada una al final de una rama distinta.
    STRONGHOLDS(8, 3, List.of(Project.END_PORTAL), List.of(), STAR_CHARTS),
    ENDER_EYES(8, 4, List.of(Project.ENDER_EYES), List.of(), ENDER_CHESTS),
    THE_END(8, 5, List.of(Project.EXPEDITION, Project.SUPPLIES), List.of(), AUTOMATION),
    // Y las dos armas mas grandes, para quien prefiera ganar por las malas.
    SOUL_RITES(8, 6, List.of(Project.WITHER), List.of(), NETHERITE, INVOCATION),
    END_CRYSTALS(8, 7, List.of(Project.DRAGON), List.of(), INVOCATION);

    public static final int ERAS = 8;
    /** Filas del arbol: cada una es una rama. */
    public static final int ROWS = 7;
    private static final Map<Project, Technology> BY_PROJECT = new EnumMap<>(Project.class);
    private static final Map<Improvement.Kind, Technology> BY_IMPROVEMENT = new EnumMap<>(Improvement.Kind.class);

    static {
        for (Technology technology : values()) {
            technology.projects.forEach(project -> BY_PROJECT.put(project, technology));
            technology.improvements.forEach(kind -> BY_IMPROVEMENT.put(kind, technology));
        }
    }

    private final int era;
    private final int row;
    private final int cost;
    private final List<Technology> requires;
    /** Lo que permite producir. */
    public final List<Project> projects;
    /** Lo que permite construir a los constructores. */
    public final List<Improvement.Kind> improvements;

    Technology(int era, int row, List<Project> projects, List<Improvement.Kind> improvements, Technology... requires) {
        this.era = era;
        this.row = row;
        cost = cost(era);
        this.projects = projects;
        this.improvements = improvements;
        this.requires = List.of(requires);
    }

    /** Ciencia que cuestan las de una edad. No es una constante porque las de un enum se crean antes. */
    private static int cost(int era) {
        return new int[] {12, 35, 85, 160, 260, 400, 560, 900}[era - 1];
    }

    /** Si solo sirve en el mar. Donde no lo hay, no se investiga. */
    public boolean isNaval() {
        return this == LIGHTHOUSES || this == MONUMENTS || this == DRY_DOCKS || this == CONDUITS;
    }

    /** Las que sirven de algo en un mundo. */
    public static List<Technology> of(World world) {
        return Stream.of(values()).filter(technology -> world.hasSeas() || !technology.isNaval()).toList();
    }

    /** La que permite un proyecto, o {@code null} si se sabe hacer desde el principio. */
    public static Technology of(Project project) {
        return BY_PROJECT.get(project);
    }

    /** La que permite una mejora, o {@code null} si se sabe hacer desde el principio. */
    public static Technology of(Improvement.Kind kind) {
        return BY_IMPROVEMENT.get(kind);
    }

    @Override
    public int era() {
        return era;
    }

    @Override
    public int row() {
        return row;
    }

    /** Ciencia que cuesta. */
    @Override
    public int cost() {
        return cost;
    }

    @Override
    public List<Technology> requires() {
        return requires;
    }

    @Override
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }
}
