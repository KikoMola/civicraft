package io.github.kikomola.civicraft.client.screen;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;

import javax.annotation.Nullable;

import io.github.kikomola.civicraft.client.ClientGame;
import io.github.kikomola.civicraft.client.Guise;
import io.github.kikomola.civicraft.core.Barbarians;
import io.github.kikomola.civicraft.core.CityState;
import io.github.kikomola.civicraft.core.Faction;
import io.github.kikomola.civicraft.core.Feature;
import io.github.kikomola.civicraft.core.Fusion;
import io.github.kikomola.civicraft.core.Government;
import io.github.kikomola.civicraft.core.Idea;
import io.github.kikomola.civicraft.core.Improvement;
import io.github.kikomola.civicraft.core.Policy;
import io.github.kikomola.civicraft.core.Project;
import io.github.kikomola.civicraft.core.Relief;
import io.github.kikomola.civicraft.core.Resource;
import io.github.kikomola.civicraft.core.Strike;
import io.github.kikomola.civicraft.core.Technology;
import io.github.kikomola.civicraft.core.Terrain;
import io.github.kikomola.civicraft.core.Tile;
import io.github.kikomola.civicraft.core.Topic;
import io.github.kikomola.civicraft.core.UnitType;
import io.github.kikomola.civicraft.core.World;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Una pagina de la enciclopedia. Casi todo lo que cuenta sale de las propias reglas, asi que no puede quedarse anticuado.
 *
 * @param subject de lo que trata: un tema, una faccion, una tropa, un edificio...
 */
record Page(Enum<?> subject) {
    enum Section {
        TOPICS, FACTIONS, UNITS, BUILDINGS, TECHNOLOGIES, IDEAS, LAND;

        Component title() {
            return Component.translatable("civicraft.guide.section." + name().toLowerCase(Locale.ROOT));
        }
    }

    /** Unas cuantas paginas seguidas, con su titulo si lo llevan. */
    record Group(@Nullable Component title, List<Page> pages) {
    }

    /** Paginas a las que lleva otra, y por que. */
    record Links(String why, List<Page> pages) {
    }

    private static final Tile FLAT = new Tile(Terrain.TUNDRA, Relief.FLAT, Feature.NONE);

    // --- El indice ---

    static List<Group> index(Section section) {
        World world = Guise.world();
        return switch (section) {
            case TOPICS -> List.of(new Group(null, pages(Stream.of(Topic.values()).filter(topic -> topic.fits(world)))));
            case FACTIONS -> List.of(new Group(null, pages(Faction.PLAYABLE.stream())));
            case UNITS -> {
                List<Group> groups = new ArrayList<>();
                groups.add(group("common", projects(Project.Kind.UNIT).filter(project -> !project.isPeculiar()).map(project -> project.unit(Faction.SIROCCO))));
                for (Faction faction : Faction.PLAYABLE) {
                    groups.add(new Group(Component.translatable("civicraft.faction." + faction.id() + ".short"), pages(troops(faction).stream())));
                }
                groups.add(group("monsters", Barbarians.monsters(world).stream()));
                yield groups;
            }
            case BUILDINGS -> List.of(group("zone", projects(Project.Kind.ZONE).filter(project -> !project.isWonder())),
                    group("wonder", projects(Project.Kind.ZONE).filter(Project::isWonder)), group("building", Stream.concat(projects(Project.Kind.BUILDING), projects(Project.Kind.ERRAND))),
                    group("improvement", Stream.of(Improvement.Kind.values()).filter(kind -> kind != Improvement.Kind.PLATFORM || world.hasSeas())));
            case TECHNOLOGIES -> Stream.iterate(1, era -> era <= Technology.ERAS, era -> era + 1)
                    .map(era -> new Group(Guise.text("civicraft.research.era." + era),
                            pages(Technology.of(world).stream().filter(technology -> technology.era() == era)))).toList();
            case IDEAS -> List.of(group("government", Stream.of(Government.values())), group("war", policies(Policy.Kind.WAR)),
                    group("economy", policies(Policy.Kind.ECONOMY)), group("wild", policies(Policy.Kind.WILD)), group("idea", Stream.of(Idea.values())));
            case LAND -> List.of(group("resource", Stream.of(Resource.values()).filter(Page::exists)), group("terrain", Stream.of(Terrain.values())),
                    group("relief", Stream.of(Relief.HILLS, Relief.MOUNTAIN)), group("feature", Stream.of(Feature.values()).filter(Page::exists)));
        };
    }

    private static Stream<Policy> policies(Policy.Kind kind) {
        return Stream.of(Policy.values()).filter(policy -> policy.kind == kind);
    }

    private static Group group(String id, Stream<? extends Enum<?>> subjects) {
        return new Group(Component.translatable("civicraft.guide.group." + id), pages(subjects));
    }

    private static List<Page> pages(Stream<? extends Enum<?>> subjects) {
        return subjects.<Page>map(Page::new).toList();
    }

    private static List<Page> pages(Enum<?>... subjects) {
        return pages(Stream.of(subjects));
    }

    /** Si hay de eso en el mundo de la partida. */
    private static boolean exists(Enum<?> subject) {
        World world = Guise.world();
        return switch (subject) {
            case Topic topic -> topic.fits(world);
            case Resource resource -> resource != Resource.NONE && (world.hasSeas() || resource.improvement != Improvement.Kind.PLATFORM);
            case Feature feature -> switch (feature) {
                case NONE, VOID -> false;
                case GATEWAY -> world.hasGateways();
                case SEA_ICE -> world.hasSeas();
                default -> true;
            };
            case Improvement.Kind kind -> kind != Improvement.Kind.PLATFORM || world.hasSeas();
            case UnitType type -> !type.sails || world.hasSeas();
            case Project project -> !project.isNaval() || world.hasSeas();
            default -> true;
        };
    }

    /** Lo que se produce de una clase y sirve de algo en el mundo de la partida. */
    private static Stream<Project> projects(Project.Kind kind) {
        return Stream.of(Project.values()).filter(project -> project.kind == kind && (!project.isNaval() || Guise.world().hasSeas()));
    }

    /** Las tres tropas propias de una faccion y la montura que forman. */
    private static Set<UnitType> troops(Faction faction) {
        Set<UnitType> own = EnumSet.of(faction.scout, faction.vanguard, faction.heavy);
        Stream.of(UnitType.values()).filter(type -> Fusion.partsOf(type).stream().anyMatch(own::contains)).toList().forEach(own::add);
        return own;
    }

    Section section() {
        return switch (subject) {
            case Topic topic -> Section.TOPICS;
            case Faction faction -> Section.FACTIONS;
            case UnitType type -> Section.UNITS;
            case Project project -> Section.BUILDINGS;
            case Improvement.Kind kind -> Section.BUILDINGS;
            case Technology technology -> Section.TECHNOLOGIES;
            case Idea idea -> Section.IDEAS;
            case Government government -> Section.IDEAS;
            case Policy policy -> Section.IDEAS;
            default -> Section.LAND;
        };
    }

    boolean exists() {
        return exists(subject);
    }

    // --- Lo que cuenta ---

    Component title() {
        return switch (subject) {
            case Topic topic -> Guise.text("civicraft.topic." + topic.id());
            case Faction faction -> Component.translatable("civicraft.faction." + faction.id());
            case UnitType type -> Guise.text("civicraft.unit." + type.id());
            case Project project -> Guise.text("civicraft.project." + project.id());
            case Improvement.Kind kind -> ClientGame.improvementName(kind);
            case Technology technology -> ClientGame.technologyName(technology);
            case Idea idea -> ClientGame.ideaName(idea);
            case Government government -> GovernmentScreen.name(government);
            case Policy policy -> GovernmentScreen.name(policy);
            case Resource resource -> ClientGame.resourceName(resource);
            case Terrain terrain -> Guise.text("civicraft.terrain." + terrain.id());
            case Relief relief -> Component.translatable("civicraft.relief." + relief.id());
            default -> Guise.text("civicraft.feature." + ((Feature) subject).id());
        };
    }

    /** El titulo en el indice y en los enlaces, donde hay menos sitio. */
    Component label() {
        return subject instanceof Faction faction ? Component.translatable("civicraft.faction." + faction.id() + ".short") : title();
    }

    /** Los datos, en una linea o dos bajo el titulo. */
    List<Component> figures() {
        List<Component> all = new ArrayList<>();
        switch (subject) {
            case UnitType type -> {
                if (!type.isCivilian()) {
                    all.add(figure("strength", type.strength));
                    all.add(figure("range", type.range));
                }
                all.add(figure("movement", type.movement));
                all.add(figure("sight", type.sight));
                if (type.charges() > 0) {
                    all.add(figure("charges", type.charges()));
                }
                if (type.isTroop()) {
                    all.add(figure("siege", Math.round(type.siege * 100)));
                }
                Project project = project(type);
                if (project != null) {
                    all.add(figure("cost", project.cost));
                }
            }
            case Project project -> {
                all.add(figure("cost", project.cost));
                if (project.next() != null || project.previous() != null) {
                    all.add(CityPanel.level(project));
                }
            }
            case Technology technology -> all.add(figure("science", technology.cost()));
            case Idea idea -> all.add(figure("culture", idea.cost()));
            case Government government -> {
                for (Policy.Kind kind : Policy.Kind.values()) {
                    if (GovernmentScreen.slots(government, kind) > 0) {
                        all.add(Component.translatable("civicraft.government.slots", GovernmentScreen.kindName(kind), GovernmentScreen.slots(government, kind)));
                    }
                }
            }
            case Policy policy -> all.add(Component.translatable("civicraft.guide.policy", GovernmentScreen.kindName(policy.kind)));
            case Improvement.Kind kind -> addYields(all, kind.food, kind.production);
            case Resource resource -> {
                addYields(all, resource.food, resource.production);
                if (resource.strategic) {
                    all.add(Component.translatable("civicraft.guide.strategic"));
                }
            }
            case Terrain terrain -> {
                Tile tile = new Tile(terrain, Relief.FLAT, Feature.NONE);
                if (terrain != Terrain.POLAR_ICE) {
                    all.add(figure("food", tile.food()));
                    all.add(figure("production", tile.production()));
                }
                if (tile.isPassable()) {
                    all.add(figure("movement", tile.movementCost()));
                }
            }
            case Relief relief -> addDifference(all, new Tile(Terrain.TUNDRA, relief, Feature.NONE));
            case Feature feature -> addDifference(all, new Tile(Terrain.TUNDRA, Relief.FLAT, feature));
            default -> {
            }
        }
        return all;
    }

    private static Component figure(String id, Object value) {
        return Component.translatable("civicraft.guide." + id, value);
    }

    private static void addYields(List<Component> all, int food, int production) {
        if (food > 0) {
            all.add(figure("more_food", food));
        }
        if (production > 0) {
            all.add(figure("more_production", production));
        }
    }

    /** Lo que suma algo a la casilla en la que esta. */
    private static void addDifference(List<Component> all, Tile tile) {
        if (!tile.isPassable() || tile.feature() == Feature.SEA_ICE) {
            return;
        }
        addYields(all, tile.food() - FLAT.food(), tile.production() - FLAT.production());
        if (tile.movementCost() > FLAT.movementCost()) {
            all.add(figure("more_movement", tile.movementCost() - FLAT.movementCost()));
        }
        if (Strike.cover(tile) > 0) {
            all.add(figure("cover", Strike.cover(tile)));
        }
    }

    /** Los parrafos. */
    List<Component> text() {
        return switch (subject) {
            case Topic topic -> Arrays.stream(Guise.text("civicraft.topic." + topic.id() + ".text").getString().split("\n"))
                    .<Component>map(Component::literal).toList();
            case Faction faction -> {
                String key = "civicraft.faction." + faction.id();
                yield List.of(Component.translatable(key + ".leader").withColor(Ui.MUTED & 0xFFFFFF),
                        Component.translatable(key + ".ability").withColor(Ui.GOLD & 0xFFFFFF).append("\n")
                                .append(Component.translatable(key + ".ability.desc").withColor(Ui.PARCHMENT & 0xFFFFFF)),
                        faction.hasHomeland() ? Component.translatable("civicraft.faction.homeland", Component.translatable(key + ".homeland"))
                                : Component.translatable(key + ".homeland"));
            }
            case UnitType type -> {
                Project project = project(type);
                Component what = project != null && !project.isPeculiar() ? Guise.text("civicraft.project." + project.id() + ".desc")
                        : Guise.text("civicraft.unit." + type.id() + ".desc");
                yield type.isGregarious() && faction(type) != Faction.BARBARIANS
                        ? List.of(what, Component.translatable("civicraft.unit.herd.of", Strike.HERD).withColor(Ui.MUTED & 0xFFFFFF)) : List.of(what);
            }
            case Project project -> {
                Component what = Guise.text("civicraft.project." + project.id() + ".desc");
                yield project.isWonder() ? List.of(what, Component.translatable("civicraft.wonder").withColor(Ui.MUTED & 0xFFFFFF)) : List.of(what);
            }
            case Improvement.Kind kind -> List.of(Guise.text("civicraft.improvement." + kind.id() + ".desc"));
            case Technology technology -> List.of(Guise.text("civicraft.technology." + technology.id() + ".desc"),
                    ResearchScreen.spark(technology).copy().withColor(Ui.MUTED & 0xFFFFFF));
            case Idea idea -> Stream.concat(Stream.of(IdeaScreen.description(idea.id())), IdeaScreen.deals(idea).stream()).toList();
            case Government government -> List.of(GovernmentScreen.effect(government));
            case Policy policy -> List.of(GovernmentScreen.effect(policy));
            case Terrain terrain when terrain.water || terrain == Terrain.POLAR_ICE -> List.of(Guise.text("civicraft.terrain." + terrain.id() + ".desc"));
            case Relief relief -> List.of(Guise.text("civicraft.relief." + relief.id() + ".desc"));
            case Feature feature -> List.of(Guise.text("civicraft.feature." + feature.id() + ".desc"));
            default -> List.of();
        };
    }

    // --- Adonde lleva ---

    List<Links> links() {
        List<Links> all = new ArrayList<>();
        switch (subject) {
            case Topic topic -> add(all, "more", related(topic));
            case Faction faction -> add(all, "troops", pages(troops(faction).stream()));
            case UnitType type -> {
                Faction faction = faction(type);
                Project project = project(type);
                add(all, "faction", faction == null || faction == Faction.BARBARIANS ? List.of() : pages(faction));
                add(all, "needs", project == null ? type.isMount() && faction != Faction.BARBARIANS ? pages(Fusion.RIDING) : List.of() : needs(project));
                add(all, "parts", pages(Fusion.partsOf(type).stream().sorted()));
                add(all, "mount", pages(Stream.of(UnitType.values()).filter(mount -> Fusion.partsOf(mount).contains(type))));
            }
            case Project project -> {
                add(all, "needs", needs(project));
                add(all, "where", home(project));
                add(all, "allows", projects(project));
            }
            case Improvement.Kind kind -> {
                Technology technology = Technology.of(kind);
                add(all, "needs", technology == null ? pages(UnitType.BUILDER) : pages(technology, UnitType.BUILDER));
                add(all, "where", pages(Stream.of(Resource.values()).filter(resource -> resource.improvement == kind && exists(resource))));
            }
            case Technology technology -> {
                add(all, "needs", pages(technology.requires().stream()));
                add(all, "allows", Stream.concat(technology.projects.stream().flatMap(project -> made(project).stream()),
                        technology.improvements.stream().map(Page::new)).filter(Page::exists).toList());
                add(all, "leads", pages(Technology.of(Guise.world()).stream().filter(next -> next.requires().contains(technology))));
            }
            case Idea idea -> {
                add(all, "needs", pages(idea.requires().stream()));
                add(all, "allows", pages(Stream.<Stream<? extends Enum<?>>>of(idea.projects.stream(), idea.governments().stream(), idea.policies().stream())
                        .flatMap(kind -> kind)));
                add(all, "leads", pages(Stream.of(Idea.values()).filter(next -> next.requires().contains(idea))));
            }
            case Government government -> add(all, "needs", government.idea == null ? List.of() : pages(government.idea));
            case Policy policy -> add(all, "needs", pages(policy.idea));
            case Resource resource -> {
                add(all, "improvement", pages(resource.improvement));
                add(all, "serves", Stream.of(Project.values()).filter(project -> project.resource == resource).flatMap(project -> made(project).stream())
                        .filter(Page::exists).toList());
            }
            case Terrain terrain -> add(all, "home", homes(new Tile(terrain, Relief.FLAT, Feature.NONE), new Tile(Terrain.LAKE, Relief.FLAT, Feature.NONE)));
            case Relief relief -> add(all, "home", homes(new Tile(Terrain.LAKE, relief, Feature.NONE), new Tile(Terrain.LAKE, Relief.FLAT, Feature.NONE)));
            case Feature feature -> add(all, "home", homes(new Tile(Terrain.LAKE, Relief.FLAT, feature), new Tile(Terrain.LAKE, Relief.FLAT, Feature.NONE)));
            default -> {
            }
        }
        return all;
    }

    private static void add(List<Links> all, String why, List<Page> pages) {
        if (!pages.isEmpty()) {
            all.add(new Links(why, pages));
        }
    }

    /** Las facciones que son de una casilla y no lo serian de otra. */
    private static List<Page> homes(Tile tile, Tile other) {
        return pages(Faction.PLAYABLE.stream().filter(faction -> faction.isHomeland(tile) && !faction.isHomeland(other)));
    }

    /** Lo que pide un proyecto: tecnologia o idea, edificio y recurso. */
    private static List<Page> needs(Project project) {
        return pages(Stream.<Enum<?>>of(Technology.of(project), Idea.of(project), project.requires, project.district(), project.resource == Resource.NONE ? null : project.resource)
                .filter(need -> need != null));
    }

    /** Donde se levanta una maravilla. */
    private static List<Page> home(Project wonder) {
        return switch (wonder) {
            case DESERT_PYRAMID -> pages(Terrain.DESERT);
            case JUNGLE_TEMPLE -> pages(Feature.JUNGLE);
            case OCEAN_MONUMENT -> pages(Terrain.COAST, Terrain.OCEAN);
            case WOODLAND_MANSION -> pages(Feature.FOREST);
            case GREAT_LIBRARY -> pages(Project.CAMPUS);
            case ANCIENT_CITY -> pages(Relief.MOUNTAIN);
            case OMINOUS_CHAMBER -> pages(Relief.HILLS);
            default -> List.of();
        };
    }

    /** Lo que pide un edificio como este. */
    private static List<Page> projects(Project building) {
        return Stream.of(Project.values()).filter(project -> project.requires == building || project.district() == building).flatMap(project -> made(project).stream()).toList();
    }

    /** Las paginas de lo que sale de un proyecto. Las tropas propias, solo las de quien mira; si no hay partida, las de todos. */
    private static List<Page> made(Project project) {
        if (project.kind != Project.Kind.UNIT) {
            return pages(project);
        }
        ClientGame game = ClientGame.current();
        List<Faction> factions = !project.isPeculiar() ? List.of(Faction.SIROCCO)
                : game != null && game.viewer() >= 0 ? List.of(game.faction(game.viewer())) : Faction.PLAYABLE;
        return pages(factions.stream().map(project::unit));
    }

    private static List<Page> related(Topic topic) {
        Enum<?>[] subjects = switch (topic) {
            case START -> new Enum<?>[] {Topic.CONTROLS, Topic.CITIES, Topic.VICTORY, UnitType.SETTLER, UnitType.BUILDER};
            case CONTROLS -> new Enum<?>[] {Topic.TURNS};
            case TURNS -> new Enum<?>[] {Topic.CONTROLS, Topic.RIVALS};
            case EXPLORING -> new Enum<?>[] {Topic.WORLD, Technology.CARTOGRAPHY};
            case CITIES -> new Enum<?>[] {UnitType.SETTLER, Project.GRANARY, Project.MILL, Project.GREENHOUSE, Improvement.Kind.FARM, Technology.FISHING, Technology.IRRIGATION};
            case PRODUCTION -> new Enum<?>[] {Project.WORKSHOP, Project.CAMP, Project.BARRACKS, Project.ARMORY, Project.ACADEMY, Improvement.Kind.MINE, Topic.DISTRICTS, Topic.ECONOMY};
            case DISTRICTS -> new Enum<?>[] {Project.CAMPUS, Project.INDUSTRIAL_QUARTER, Project.COMMERCIAL_QUARTER, Project.ARTS_PLAZA, Project.HOLY_SITE, Project.LIBRARY, Project.WORKSHOP, Project.MARKET, Relief.MOUNTAIN, Topic.WONDERS};
            case WONDERS -> Stream.concat(Stream.of(Project.values()).filter(Project::isWonder), Stream.of(Idea.LEGACY, Project.ARTS_PLAZA)).toArray(Enum<?>[]::new);
            case LAND -> new Enum<?>[] {UnitType.BUILDER, Improvement.Kind.FARM, Improvement.Kind.MINE, Improvement.Kind.PASTURE, Improvement.Kind.PLATFORM};
            case ECONOMY -> new Enum<?>[] {Topic.ROUTES, Project.MARKET, Project.HARBOR, Technology.TRADE, Faction.PIGLINS, Topic.CITIES};
            case SCIENCE -> new Enum<?>[] {Project.LIBRARY, Project.CAMPUS, Technology.HUSBANDRY, Technology.MINING, Technology.FISHING, Technology.PRINTING, Technology.THE_END, Topic.CULTURE};
            case CULTURE -> new Enum<?>[] {Project.JUKEBOX, Project.THEATER, Project.MUSEUM, Project.ARTS_PLAZA, Project.HOLY_SITE, Idea.VILLAGE_CODE, Idea.FIRESIDE_TALES, Topic.GOVERNMENT};
            case GOVERNMENT -> new Enum<?>[] {Government.TRIBE, Government.AUTOCRACY, Government.OLIGARCHY, Government.REPUBLIC, Idea.FIRST_GOVERNMENTS, Idea.KINGDOMS, Idea.BUREAUCRACY, Topic.CULTURE};
            case DIPLOMACY -> new Enum<?>[] {Topic.COMBAT, Topic.RELIGION, Topic.RIVALS, Topic.DEALS, Topic.CITY_STATES, UnitType.CLERIC};
            case DEALS -> new Enum<?>[] {Topic.DIPLOMACY, Idea.BARTER, Idea.FIRST_GOVERNMENTS, Idea.CENSUS, Idea.MERCENARIES, Idea.NOBILITY};
            case ROUTES -> new Enum<?>[] {UnitType.MERCHANT, Project.MARKET, Technology.TRADE, Topic.ECONOMY, Topic.CITY_STATES};
            case CITY_STATES -> Stream.concat(Stream.of(Topic.DIPLOMACY, Topic.ROUTES), Stream.of(CityState.Trade.values()).map(trade -> trade.building)).toArray(Enum<?>[]::new);
            case COMBAT -> new Enum<?>[] {Topic.DIPLOMACY, Topic.SIEGE, Topic.UNIONS, UnitType.MILITIA, UnitType.ALLAY, UnitType.WITCH, UnitType.BREEZE, UnitType.EVOKER, Technology.ARCHERY, Technology.BREWING, Technology.ARMOR};
            case SIEGE -> new Enum<?>[] {Project.WALLS, Project.REINFORCED_WALLS, Project.OBSIDIAN_WALLS, Technology.ARCHERY, UnitType.WARDEN, UnitType.GHAST, UnitType.RAVAGER, UnitType.ELDER_GUARDIAN, Topic.AIRCRAFT};
            case AIRCRAFT -> new Enum<?>[] {UnitType.DRAGON, UnitType.WITHER, Project.ROOST, Technology.INVOCATION, Technology.SOUL_RITES, Technology.END_CRYSTALS, UnitType.GHAST};
            case UNIONS -> new Enum<?>[] {Technology.HUSBANDRY, Technology.TAMING};
            case BOATS -> new Enum<?>[] {UnitType.BOAT, UnitType.DOLPHIN, UnitType.GUARDIAN, UnitType.ELDER_GUARDIAN, Project.HARBOR, Project.LIGHTHOUSE, Project.SHIPYARD, Project.DRY_DOCK, Technology.CARTOGRAPHY, Improvement.Kind.PLATFORM};
            case RELIGION -> new Enum<?>[] {Project.TEMPLE, UnitType.CLERIC, Project.MONASTERY, Project.CATHEDRAL, Technology.RITES, Topic.VICTORY};
            case VICTORY -> new Enum<?>[] {Topic.SIEGE, Topic.RELIGION, Technology.STRONGHOLDS, Technology.ENDER_EYES, Technology.THE_END, Project.END_PORTAL, Project.ENDER_EYES, Project.EXPEDITION, Project.SUPPLIES};
            case WORLD -> switch (Guise.world()) {
                case OVERWORLD -> new Enum<?>[] {Topic.EXPLORING, Topic.BOATS};
                case NETHER -> new Enum<?>[] {Topic.BOATS, UnitType.STRIDER, Terrain.COAST};
                case END -> new Enum<?>[] {Feature.GATEWAY, Faction.ENDERMEN};
            };
            case RIVALS -> new Enum<?>[] {Topic.DIPLOMACY, Topic.VICTORY, Topic.TURNS};
            case BARBARIANS -> Barbarians.monsters(Guise.world()).toArray(Enum<?>[]::new);
        };
        return pages(Stream.of(subjects).filter(Page::exists));
    }

    // --- De quien es cada tropa ---

    /** La faccion a la que pertenece una tropa, o {@code null} si es de todas. */
    @Nullable
    static Faction faction(UnitType type) {
        if (Stream.of(Project.values()).anyMatch(project -> !project.isPeculiar() && project.unit(Faction.SIROCCO) == type)) {
            return null;
        }
        return Faction.PLAYABLE.stream().filter(faction -> troops(faction).contains(type)).findFirst().orElse(Faction.BARBARIANS);
    }

    /** El proyecto del que sale una tropa, o {@code null} si no la forma ninguna ciudad. */
    @Nullable
    private static Project project(UnitType type) {
        return Stream.of(Project.values()).filter(project -> Faction.PLAYABLE.stream().anyMatch(faction -> project.unit(faction) == type))
                .findFirst().orElse(null);
    }

    // --- Iconos ---

    /** Su icono, o nada si se pinta de otra manera: las facciones y los terrenos van en su color. */
    ItemStack icon() {
        return switch (subject) {
            case Resource resource -> ResourceIcons.of(resource);
            case Technology technology -> ResearchScreen.icon(technology);
            case Idea idea -> IdeaScreen.icon(idea);
            case Government government -> GovernmentScreen.icon(government);
            case Policy policy -> GovernmentScreen.icon(policy);
            default -> new ItemStack(item());
        };
    }

    private Item item() {
        return switch (subject) {
            case Topic topic -> switch (topic) {
                case START -> Items.MAP;
                case CONTROLS -> Items.LEVER;
                case TURNS -> Items.CLOCK;
                case EXPLORING -> Items.SPYGLASS;
                case CITIES -> Items.BELL;
                case PRODUCTION -> Items.CRAFTING_TABLE;
                case DISTRICTS -> Items.LECTERN;
                case WONDERS -> Items.BEACON;
                case LAND -> Items.IRON_SHOVEL;
                case ECONOMY -> Items.EMERALD;
                case SCIENCE -> Items.BOOK;
                case CULTURE -> Items.MUSIC_DISC_CAT;
                case GOVERNMENT -> Items.BELL;
                case DIPLOMACY -> Items.WRITABLE_BOOK;
                case DEALS -> Items.POPPY;
                case ROUTES -> Items.LEAD;
                case CITY_STATES -> Items.WHITE_BANNER;
                case COMBAT -> Items.IRON_SWORD;
                case SIEGE -> Items.STONE_BRICK_WALL;
                case AIRCRAFT -> Items.DRAGON_BREATH;
                case UNIONS -> Items.LEAD;
                case BOATS -> Guise.isNether() ? Items.SADDLE : Items.OAK_CHEST_BOAT;
                case RELIGION -> Items.CANDLE;
                case VICTORY -> Items.GOLDEN_HELMET;
                case WORLD -> Items.FILLED_MAP;
                case RIVALS -> Items.PLAYER_HEAD;
                case BARBARIANS -> Items.ZOMBIE_HEAD;
            };
            case UnitType type -> {
                Project project = project(type);
                Faction faction = faction(type);
                yield project != null ? CityPanel.icon(project, faction == null ? Faction.SIROCCO : faction) : switch (type) {
                    case ZOMBIE -> Items.ROTTEN_FLESH;
                    case SKELETON -> Items.ARROW;
                    case SPIDER -> Items.SPIDER_EYE;
                    case CREEPER -> Items.GUNPOWDER;
                    case DROWNED -> Items.TRIDENT;
                    case SPIDER_JOCKEY -> Items.COBWEB;
                    case WITHER_SKELETON -> Items.WITHER_SKELETON_SKULL;
                    case PHANTOM -> Items.PHANTOM_MEMBRANE;
                    default -> Items.LEAD;
                };
            }
            case Project project -> CityPanel.icon(project, Faction.SIROCCO);
            case Improvement.Kind kind -> ResearchScreen.icon(kind);
            default -> Items.AIR;
        };
    }
}
