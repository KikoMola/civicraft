package io.github.kikomola.civicraft.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;

/** Lo que investiga y lo que encarga a sus ciudades un jugador que lleva la maquina. Solo usa lo que el sabe. */
final class Steward {
    /** Hasta donde preocupa una tropa ajena, en casillas desde la ciudad. */
    static final int ALARM = 5;
    /** Lo lejos de casa que va una tropa a por un campamento, y cuantas de mas hacen falta para ello. */
    static final int OUTSKIRTS = 9;
    private static final int SWEEPERS = 2;
    /** Turno hasta el que compensa formar mas exploradores. */
    private static final int AGE_OF_DISCOVERY = 40;
    private static final int SCOUTS = 2;
    /** Barcas para explorar los mares y llevar colonos a otras costas. */
    private static final int BOATS = 2;
    /** Tropas por cada allay que las cuida. */
    private static final int WARD = 6;
    /** Guardianes que acompanan a una flota. */
    private static final int ESCORTS = 3;
    /** Por muchas ciudades que tenga, mas tropas solo se estorban. */
    private static final int MOST_TROOPS = 90;
    /** Turno a partir del cual quien no ha ganado a su manera prueba con la ciencia, para que la partida no se eternice. */
    private static final int LAST_RESORT = 160;
    private static final List<Project> RACE = List.of(Project.END_PORTAL, Project.ENDER_EYES, Project.EXPEDITION);
    /** Con menos ciudades, en tierra no debe de quedar sitio: hay que buscarlo al otro lado del mar. */
    private static final int CRAMPED = 3;
    /** Turnos que esta dispuesta una ciudad a dedicar a una maravilla. */
    private static final int PATIENCE = 14;
    /** A que distancia de otro pueblo conviene amurallarse. */
    private static final int BORDER = 9;

    private final GameState view;
    private final int player;
    private final Faction faction;
    private final BoardMap map;
    private final Ambition ambition;
    private final Skill skill;
    /** Barcas que hacen falta para la guerra. */
    private final int fleet;
    private final int boats;
    /** Tropas que hacen falta cuanto antes, ademas de las que guardan las ciudades, para cruzar el mar. */
    private final int recruits;
    private final List<City> cities;

    /**
     * @param view     el estado tal y como lo conoce el jugador
     * @param fleet    barcas que hacen falta para la guerra
     * @param stranded cuantos civiles hay que solo pueden seguir por mar
     * @param recruits tropas que faltan para cruzar el mar
     */
    Steward(GameState view, int player, Faction faction, BoardMap map, Ambition ambition, Skill skill, int fleet, int stranded, int recruits) {
        this.recruits = recruits;
        this.skill = skill;
        this.fleet = fleet;
        boats = Math.max(fleet, stranded > 0 ? Math.clamp(stranded, 2 * BOATS, 3 * BOATS) : BOATS);
        this.ambition = ambition;
        this.view = view;
        this.player = player;
        this.faction = faction;
        this.map = map;
        cities = view.cities().stream().filter(city -> city.owner() == player).toList();
    }

    // --- Investigacion ---

    /** La tecnologia que mas aporta para lo que cuesta, o {@code null} si no queda ninguna que interese. */
    Technology study() {
        Research research = view.research(player);
        Technology best = null;
        double bestScore = 0;
        for (Technology technology : Technology.of(map.world())) {
            List<Technology> path = research.study().pathTo(technology);
            double worth = path.stream().mapToDouble(this::worth).sum();
            double score = worth / Math.max(1, path.stream().mapToInt(research.study()::remaining).sum());
            if (!path.isEmpty() && worth(technology) > 0 && score > bestScore) {
                best = technology;
                bestScore = score;
            }
        }
        return best;
    }

    private double worth(Technology technology) {
        return switch (technology) {
            case FISHING -> (isCastaway() ? 30 : 1) + 0.7 * landscape(t -> t.isNavigable() && t.food() > 0);
            case POTTERY -> 6;
            case HUSBANDRY -> 1 + 3 * landscape(t -> t.resource().improvement == Improvement.Kind.PASTURE);
            case MINING -> 2 + 1.5 * landscape(t -> Improvement.fitting(t, faction) == Improvement.Kind.MINE);
            case DRILL -> cities.stream().anyMatch(city -> !threats(city).isEmpty()) ? 20 : 5;
            case CARTOGRAPHY -> fleet > 0 ? 20 : cities.size() < CRAMPED ? 30 : 9;
            case CARPENTRY -> (fleet > 0 ? 20 : 3) + landscape(t -> t.feature() == Feature.FOREST && t.isPassable());
            case CAMPFIRES -> 3;
            case ARCHERY -> cities.stream().anyMatch(city -> !threats(city).isEmpty()) ? 20 : 8;
            case HERBALISM -> 10;
            case TRIAL_CHAMBERS, INVOCATION -> ambition == Ambition.CONQUEST ? 50 : 24;
            case SOUL_RITES, END_CRYSTALS -> ambition == Ambition.CONQUEST ? 60 : 16;
            case MILLING -> 4 + 2 * cities.size();
            case GREENHOUSES -> 2 + 3 * cities.size();
            case LIGHTHOUSES -> fleet > 0 ? 16 : 6;
            case DRY_DOCKS -> fleet > 0 ? 16 : 3;
            case FORTIFICATION -> ambition == Ambition.CONQUEST ? 24 : 12;
            case TEACHING, COINAGE -> 4 + 4 * cities.size();
            case ENCHANTING, BANKING -> 6 * cities.size();
            case ASTRONOMY, BAZAARS, BLAST_FURNACES -> 7 * cities.size();
            case AUTOMATION -> 8 * cities.size();
            case TRAILS -> cities.size() < CRAMPED ? 2 : 9;
            case FORESTRY -> 3 + 2 * landscape(t -> Improvement.fitting(t, faction) == Improvement.Kind.SAWMILL);
            case RAILWAYS -> 4 * cities.size();
            case WRITING -> 14;
            case RITES -> ambition == Ambition.FAITH ? 30 : 8;
            case TRADE -> 14;
            case IRRIGATION, BONE_MEAL -> 4 + 2 * works(Improvement.Kind.FARM);
            case BREEDING -> 1 + 4 * works(Improvement.Kind.PASTURE);
            case PRINTING -> 5 * cities.size();
            case ARMOR, DIAMOND, NETHERITE -> (ambition == Ambition.CONQUEST ? 6 : 3) * Math.min(8, troops());
            case FORGING -> 24;
            case MASONRY -> cities.stream().anyMatch(this::isBorder) ? 16 : 7;
            case SMELTING -> ambition == Ambition.CONQUEST ? 30 : 12;
            case MONUMENTS -> view.sources(player, Resource.PRISMARINE, map) > 0 ? fleet > 0 ? 40 : 20 : 12;
            case BREWING -> 12;
            case TAMING -> view.sources(player, Resource.GHAST_TEARS, map) > 0 ? 24 : 12;
            case REDSTONE -> 6 + 3 * cities.size() + 2 * works(Improvement.Kind.MINE);
            case CONDUITS -> fleet > 0 ? 16 : 4;
            case STAR_CHARTS -> 10;
            case ENDER_CHESTS -> 14;
            case RESONANCE -> view.sources(player, Resource.SCULK, map) > 0 ? 24 : 12;
            case STRONGHOLDS, ENDER_EYES, THE_END -> ambition == Ambition.SCIENCE ? 60 : view.turn() >= LAST_RESORT ? 1 : 0;
        };
    }

    /** Si a estas alturas sigue con una sola ciudad y tiene agua a mano: puede que no le quede mas camino que el mar. */
    private boolean isCastaway() {
        return cities.size() == 1 && view.turn() > AGE_OF_DISCOVERY / 4 && count(UnitType.BOAT) == 0 && landscape(Tile::isNavigable) > 0;
    }

    /** Mejoras propias de cierto tipo. */
    private long works(Improvement.Kind kind) {
        return cities.stream().flatMap(city -> city.improvements().stream()).filter(improvement -> improvement.kind() == kind).count();
    }

    /** Casillas propias de cierto tipo. */
    private long landscape(Predicate<Tile> kind) {
        return cities.stream().flatMap(city -> city.territory().stream()).filter(tile -> kind.test(map.tile(tile))).count();
    }

    // --- Cultura ---

    /** La idea que mas aporta para lo que cuesta, o {@code null} si ya las conoce todas. */
    Idea ponder() {
        Study<Idea> study = view.culture(player).study();
        return Stream.of(Idea.values()).filter(idea -> !study.has(idea)).max(Comparator.comparingDouble(idea -> {
            List<Idea> path = study.pathTo(idea);
            return path.stream().mapToDouble(this::worth).sum() / Math.max(1, path.stream().mapToInt(study::remaining).sum());
        })).orElse(null);
    }

    private double worth(Idea idea) {
        boolean conquering = ambition == Ambition.CONQUEST;
        boolean preaching = ambition == Ambition.FAITH;
        return switch (idea) {
            case VILLAGE_CODE, BARTER, GUILDS -> 12;
            case FIRESIDE_TALES -> 10;
            case PATROLS -> hasLairs() ? 10 : 3;
            case FIRST_GOVERNMENTS -> 18;
            case COLONIZATION -> view.turn() < AGE_OF_DISCOVERY ? 14 : 3;
            case LEVIES -> conquering ? 20 : 7;
            case THEOLOGY -> 2 + 2 * cities.size() + (preaching ? 10 : 0);
            case CENSUS -> 2 + 2 * cities.size();
            case MERCENARIES -> conquering ? 14 : 5;
            case FESTIVALS, FAIRS, DRAMA, ENLIGHTENMENT, ARCHAEOLOGY -> 3 + 3 * cities.size();
            case NOBILITY -> 6;
            case LEGACY -> 2 + 6 * view.culture(player).wonders().size();
            case URBANISM -> 10;
            case LOGISTICS -> 6;
            case SECLUSION, LITURGY -> preaching ? 30 : 3;
            case KINGDOMS -> 34;
            case SIEGES, TOTAL_WAR -> conquering ? 26 : 3;
            case ROYAL_GUARD -> 8;
            case BUREAUCRACY -> 26;
            case END_RACE -> ambition == Ambition.SCIENCE ? 40 : 2;
        };
    }

    /** El gobierno que mas le conviene de los que conoce: a cada uno, el que ayuda a ganar como quiere. */
    Government government() {
        Culture culture = view.culture(player);
        List<Government> ranking = switch (ambition) {
            case CONQUEST -> List.of(Government.MONARCHY, Government.OLIGARCHY);
            case SCIENCE -> List.of(Government.MERCHANT_LEAGUE, Government.REPUBLIC);
            case FAITH -> List.of(Government.THEOCRACY, Government.REPUBLIC);
        };
        return ranking.stream().filter(culture::allows).findFirst().orElse(culture.government());
    }

    /** Las cartas que pondria si pudiera cambiarlas todas, antes las mejores. */
    List<Policy> policies() {
        Culture now = view.culture(player);
        Culture best = new Culture(now.study(), now.government(), List.of(), 0, true);
        for (Policy policy : Stream.of(Policy.values()).sorted(Comparator.comparingDouble(policy -> -worth(policy))).toList()) {
            best = best.enacting(policy);
        }
        return best.policies();
    }

    private double worth(Policy policy) {
        boolean conquering = ambition == Ambition.CONQUEST;
        return switch (policy) {
            case NIGHT_WATCH -> hasLairs() ? 5 : 1;
            case DISCIPLINE -> cities.stream().anyMatch(city -> !threats(city).isEmpty()) ? 8 : 4;
            case CONSCRIPTION -> conquering ? 10 : 5;
            case SOLDIERS_PAY -> view.budget(player, faction, map).wages() > 0 ? 6 : 0;
            case SUPPLY_LINES -> 2;
            case SAPPERS -> conquering ? 9 : 1;
            case PALACE_GUARD -> cities.stream().anyMatch(this::isBorder) ? 6 : 2;
            case PLUNDER -> conquering ? 7 : 0;
            case PUBLIC_WORKS -> view.turn() < 2 * AGE_OF_DISCOVERY ? 5 : 2;
            case TRADE_POSTS -> cities.stream().mapToInt(city -> city.goods(map)).sum();
            case HOMESTEADS -> view.turn() < AGE_OF_DISCOVERY ? 7 : 1;
            case TAX_ROLLS -> cities.stream().mapToInt(city -> city.population() / 4).sum();
            case CRAFTSMEN -> 2 + 1.5 * cities.size();
            case CITY_PLANNING -> 1 + cities.size();
            case MARKET_DAYS -> 2 * built(Project.MARKET);
            case SCHOLARS -> 2 * built(Project.CAMPUS);
            case END_FUND -> cities.stream().anyMatch(city -> city.industry().queue().stream()
                    .anyMatch(job -> job.project().theme() == Project.Theme.FEATS)) ? 30 : 0;
            case LEGACY -> 3 * view.culture(player).wonders().size();
        };
    }

    private long built(Project project) {
        return cities.stream().filter(city -> city.industry().has(project)).count();
    }

    // --- Produccion ---

    /** @param site casilla para una zona, o -1 */
    record Commission(Project project, int site) {
    }

    /**
     * Lo proximo que debe hacer una ciudad, o {@code null} si nada compensa.
     *
     * @param settlers con cuantos colonos se conforma
     */
    Commission commission(City city, int settlers) {
        for (Project project : wishes(city, count(UnitType.SETTLER) < settlers)) {
            if (view.problem(city, project, map) != null) {
                continue;
            }
            if (project.kind != Project.Kind.ZONE) {
                return new Commission(project, -1);
            }
            int site = zoneSite(city, project);
            if (site >= 0) {
                return new Commission(project, site);
            }
        }
        return null;
    }

    /** Lo que querria una ciudad, por orden. Puede que aun no sepa o no pueda hacerlo. */
    private List<Project> wishes(City city, boolean settle) {
        List<Project> wishes = new ArrayList<>();
        int threats = threats(city).size();
        if (threats > 0 && guards(city) <= threats) {
            if (needsWitches()) {
                wishes.add(Project.WITCH);
            }
            wishes.addAll(List.of(Project.HEAVY, Project.VANGUARD, Project.MILITIA, Project.CAMP, Project.WALLS));
        }
        if (hasLairs() && troops() < cities.size() + SWEEPERS) {
            wishes.addAll(List.of(Project.HEAVY, Project.VANGUARD, Project.MILITIA, Project.CAMP));
        }
        if (view.launchpad(player) != null) {
            wishes.add(Project.SUPPLIES); // lo unico que falta para ganar
        }
        if (settle) {
            wishes.add(Project.SETTLER);
        }
        if (count(UnitType.BUILDER) < Math.ceilDiv(cities.size(), 2) && worksites() > 2 * count(UnitType.BUILDER)) {
            wishes.add(Project.BUILDER);
        }
        if (view.turn() < AGE_OF_DISCOVERY && count(faction.scout) < SCOUTS) {
            wishes.add(Project.SCOUT);
        }
        if (view.turn() > AGE_OF_DISCOVERY / 4 && cities.stream()
                .noneMatch(other -> GameState.hasWater(other, false, map) || isPlanned(other, Project.HARBOR))) {
            wishes.add(Project.HARBOR); // sin costa en ninguna, por alguna hay que salir al mar
        }
        if (view.turn() > AGE_OF_DISCOVERY / 4 && count(UnitType.BOAT) < boats) {
            wishes.add(Project.BOAT);
        }
        if (view.turn() > AGE_OF_DISCOVERY / 4 && view.turn() < 2 * AGE_OF_DISCOVERY && count(UnitType.DOLPHIN) == 0) {
            wishes.add(Project.DOLPHIN);
        }
        wishes.add(Project.GRANARY);
        if (campsWanted() > camps() && isBusiest(city)) {
            wishes.add(Project.CAMP);
        }
        if (ambition == Ambition.FAITH || isLost(city)) {
            wishes.add(Project.TEMPLE);
        }
        wishes.add(Project.LIBRARY);
        if (ambition == Ambition.FAITH && count(UnitType.CLERIC) < cities.size()) {
            wishes.add(Project.CLERIC);
        }
        wishes.add(Project.JUKEBOX);
        if (troops() < cities.size() + (ambition == Ambition.CONQUEST ? Math.max(1, recruits) : 1)) {
            addTroops(wishes);
        }
        if (city.industry().has(Project.MARKET) && view.ventures(-1, city, map).stream().anyMatch(venture -> view.isQuiet(venture, map))) {
            wishes.add(Project.MERCHANT);
        }
        if (isBusiest(city)) {
            // Lo que piden las ciudades-estado: con que lo haga una basta.
            view.diplomacy().courts().stream().filter(court -> court.errand() != null && court.errand().kind() == Errand.Kind.BUILDING
                    && view.diplomacy().isWelcome(player, court.owner())).map(court -> court.errand().project())
                    .filter(project -> cities.stream().noneMatch(other -> isPlanned(other, project))).forEach(wishes::add);
        }
        wishes.addAll(List.of(Project.MARKET, Project.WORKSHOP, Project.BARRACKS, Project.HARBOR, Project.TEMPLE));
        // El portal, en la ciudad que antes lo termine; las demas, a protegerla.
        boolean chosen = city == spaceport();
        if (ambition == Ambition.SCIENCE && chosen) {
            wishes.addAll(RACE);
        }
        wishes.addAll(districts(city));
        if (count(UnitType.CLERIC) < clericsWanted()) {
            wishes.add(Project.CLERIC);
        }
        if (count(UnitType.ALLAY) < troops() / WARD) {
            wishes.add(Project.ALLAY);
        }
        if (isBorder(city)) {
            wishes.add(Project.WALLS);
        }
        wishes.add(Project.SHIPYARD);
        wishes.addAll(List.of(Project.ENCHANTING_HALL, Project.BANK, Project.BLAST_FURNACE, Project.THEATER));
        if (ambition == Ambition.FAITH) {
            wishes.addAll(List.of(Project.MONASTERY, Project.CATHEDRAL));
        }
        if (threats == 0) {
            wishes.addAll(wonders(city));
        }
        wishes.addAll(List.of(Project.MILL, Project.ARMORY, Project.OBSERVATORY, Project.FACTORY, Project.GRAND_BAZAAR,
                Project.MUSEUM, Project.ACADEMY, Project.GREENHOUSE));
        if (isBorder(city)) {
            wishes.addAll(List.of(Project.REINFORCED_WALLS, Project.OBSIDIAN_WALLS));
        }
        if (fleet > 0) {
            wishes.addAll(List.of(Project.LIGHTHOUSE, Project.DRY_DOCK));
        }
        if (troops() < Math.min(MOST_TROOPS, ambition.troopsPerCity * skill.army * cities.size())) {
            addTroops(wishes);
        }
        if (chosen) {
            wishes.addAll(RACE);
        }
        return wishes;
    }

    /** Los barrios, antes los que mas darian en esa ciudad. A quien va a por El End le interesa sobre todo saber, y a quien predica, tener donde rezar. */
    private List<Project> districts(City city) {
        return Stream.of(Project.CAMPUS, Project.COMMERCIAL_QUARTER, Project.INDUSTRIAL_QUARTER, Project.ARTS_PLAZA, Project.HOLY_SITE)
                .sorted(Comparator.comparingInt(district -> -city.zoneSites(district, map).stream()
                        .mapToInt(site -> city.districtYield(district, site, map)).max().orElse(0)
                        - (district == Project.CAMPUS && ambition == Ambition.SCIENCE || district == Project.HOLY_SITE && ambition == Ambition.FAITH ? 2 : 0))).toList();
    }

    /** Las maravillas que podria terminar pronto. De una en una: mas a la vez, y otro las acabaria antes. */
    private List<Project> wonders(City city) {
        if (cities.stream().flatMap(other -> other.industry().queue().stream()).anyMatch(job -> job.project().isWonder())) {
            return List.of();
        }
        Nation nation = view.nation(player, faction);
        return Stream.of(Project.values()).filter(project -> project.isWonder() && appeals(project)
                && city.turnsFor(city.industry().cost(project, nation.culture()) - city.industry().progress(project), map, nation) <= PATIENCE).toList();
    }

    /** Si una maravilla le sirve de algo, mas alla de la cultura que da. */
    private boolean appeals(Project wonder) {
        return switch (wonder) {
            case JUNGLE_TEMPLE -> landscape(tile -> tile.feature() == Feature.JUNGLE) > 2;
            case OCEAN_MONUMENT -> fleet > 0;
            case ANCIENT_CITY -> view.sources(player, Resource.SCULK, map) > 0;
            default -> true;
        };
    }

    /** La ciudad en la que construir el camino al End: la que ya lo haya empezado o, de las que tienen donde, la que mas produzca. */
    City spaceport() {
        return cities.stream().max(Comparator.<City>comparingInt(city -> city.industry().siteOf(Project.END_PORTAL) >= 0 ? 2 : city.zoneSites(Project.END_PORTAL, map).isEmpty() ? 0 : 1)
                .thenComparingInt(city -> city.production(map, view.nation(player, faction)))
                .thenComparingInt(city -> -city.tile())).orElse(null);
    }

    /** Si sigue la fe de otro. */
    private boolean isLost(City city) {
        return city.religion() >= 0 && city.religion() != player;
    }

    private long clericsWanted() {
        long lost = cities.stream().filter(this::isLost).count();
        return ambition == Ambition.FAITH ? Math.min(12, 3 + 2 * cities.size()) : Math.min(4, lost);
    }

    /** Las que rompen murallas, si las sabe formar y no tiene ya de sobra; si no, las de siempre. */
    private void addTroops(List<Project> wishes) {
        if (fleet > 0 && cities.stream().noneMatch(city -> isPlanned(city, Project.SHIPYARD))) {
            wishes.add(Project.SHIPYARD);
        }
        // De los nidos, con uno basta para todos.
        if (cities.stream().noneMatch(city -> isPlanned(city, Project.ROOST))) {
            if (view.research(player).allows(Project.DRAGON) || view.research(player).allows(Project.WITHER)) {
                wishes.add(Project.ROOST);
            }
        } else {
            wishes.addAll(List.of(Project.DRAGON, Project.WITHER));
        }
        long siege = count(UnitType.WARDEN) + count(UnitType.GHAST) + count(UnitType.ELDER_GUARDIAN);
        if (2 * siege < troops()) {
            // Contra quien esta al otro lado del mar, antes los que lo cruzan solos.
            wishes.addAll(fleet > 0 ? List.of(Project.ELDER_GUARDIAN, Project.GHAST, Project.WARDEN)
                    : List.of(Project.GHAST, Project.WARDEN, Project.ELDER_GUARDIAN));
        }
        if (fleet > 0 && count(UnitType.GUARDIAN) < ESCORTS) {
            wishes.add(Project.GUARDIAN);
        }
        if (4 * (count(UnitType.EVOKER) + count(UnitType.BREEZE)) < troops()) {
            wishes.addAll(count(UnitType.BREEZE) < count(UnitType.EVOKER) ? List.of(Project.BREEZE, Project.EVOKER) : List.of(Project.EVOKER, Project.BREEZE));
        }
        if (needsWitches()) {
            wishes.add(Project.WITCH);
        }
        wishes.addAll(List.of(Project.IRON_GOLEM, Project.HEAVY));
        // De las tempranas, mitad y mitad.
        wishes.addAll(count(faction.vanguard) <= count(UnitType.MILITIA) ? List.of(Project.VANGUARD, Project.MILITIA)
                : List.of(Project.MILITIA, Project.VANGUARD));
    }

    /** Con pocas basta: no pueden tomar ciudades. */
    private boolean needsWitches() {
        return 5 * count(UnitType.WITCH) < troops();
    }

    private static boolean isPlanned(City city, Project zone) {
        return city.industry().siteOf(zone) >= 0;
    }

    /** Unidades de un tipo que tiene o ha encargado. */
    long count(UnitType type) {
        return ownUnits().filter(unit -> unit.type() == type).count()
                + jobs().filter(project -> project.unit(faction) == type).count();
    }

    private Stream<Unit> ownUnits() {
        return view.units().stream().filter(unit -> unit.owner() == player)
                .flatMap(unit -> unit.cargo() == null ? Stream.of(unit) : Stream.of(unit, unit.cargo()));
    }

    private Stream<Project> jobs() {
        return cities.stream().flatMap(city -> city.industry().queue().stream()).map(Industry.Job::project);
    }

    /** Tropas de verdad: los exploradores no cuentan. */
    private long troops() {
        return ownUnits().filter(unit -> unit.type().isTroop()).count()
                + jobs().map(project -> project.unit(faction)).filter(type -> type != null && type.isTroop()).count();
    }

    private long camps() {
        return cities.stream().filter(city -> city.industry().siteOf(Project.CAMP) >= 0).count();
    }

    private int campsWanted() {
        return Math.ceilDiv(cities.size(), 3);
    }

    /** Si es la que mas produce de las que no tienen campamento. */
    private boolean isBusiest(City city) {
        return cities.stream().filter(other -> other.industry().siteOf(Project.CAMP) < 0)
                .max(Comparator.comparingInt(other -> other.production(map, view.nation(player, faction)))).orElse(null) == city;
    }

    private long worksites() {
        return view.worksites(player, map, faction).stream().filter(tile -> map.tile(tile).isPassable()).count();
    }

    /** Casilla para una zona: la que menos da de las que valen, o -1. En los barrios cuenta mas lo que tengan al lado. */
    private int zoneSite(City city, Project zone) {
        Nation nation = view.nation(player, faction);
        return city.zoneSites(zone, map).stream().min(Comparator.<Integer>comparingInt(
                tile -> 2 * city.food(tile, map, nation) + city.production(tile, map, nation.research())
                        - (zone.isDistrict() ? 3 * city.districtYield(zone, tile, map) : 0))
                .thenComparingInt(tile -> tile)).orElse(-1);
    }

    // --- Peligros ---

    /** Tropas enemigas a la vista cerca de una ciudad. Los exploradores van de paso. */
    List<Unit> threats(City city) {
        return view.units().stream().filter(unit -> view.atWar(unit.owner(), player) && !unit.type().isCivilian() && !unit.type().isScout()
                && map.grid().distance(unit.tile(), city.tile()) <= ALARM).toList();
    }

    private long guards(City city) {
        return ownUnits().filter(unit -> !unit.type().isCivilian() && map.grid().distance(unit.tile(), city.tile()) <= 2).count()
                + city.industry().queue().stream().filter(job -> job.project().unit(faction) != null
                && !job.project().unit(faction).isCivilian()).count();
    }

    /** Si hay campamentos de barbaros cerca de casa. */
    private boolean hasLairs() {
        return view.camps().stream().anyMatch(camp -> cities.stream().anyMatch(city -> map.grid().distance(city.tile(), camp.tile()) <= OUTSKIRTS));
    }

    /** Si hay cerca una ciudad de otro pueblo. */
    boolean isBorder(City city) {
        return view.cities().stream().anyMatch(other -> other.owner() != player
                && map.grid().distance(other.tile(), city.tile()) <= BORDER);
    }
}
