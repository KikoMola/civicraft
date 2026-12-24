package io.github.kikomola.civicraft.core;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Estado de la partida en un instante. Inmutable: cada accion devuelve un estado nuevo.
 *
 * @param research lo que sabe cada jugador. A quien no aparezca se le supone sin tecnologias
 * @param fog lo que alcanza a ver quien mira este estado. El estado real no tiene niebla; las reglas solo se
 *            aplican sobre el, y los que la tienen sirven para saber que se le permite ordenar a un jugador
 */
public record GameState(int turn, List<Unit> units, List<City> cities, int nextUnit, List<Research> research, Fog fog) {
    /** Distancia minima entre dos ciudades. */
    public static final int CITY_SPACING = 4;
    /** Lo mas lejos de su centro que puede llegar el territorio de una ciudad. */
    public static final int CITY_REACH = 3;
    /** Vida que recupera una unidad al saquear. */
    private static final int PILLAGE_HEALING = 25;

    public GameState {
        units = List.copyOf(units);
        cities = List.copyOf(cities);
        research = List.copyOf(research);
        // Los identificadores no se reutilizan: asi nadie confunde una unidad nueva con una desaparecida.
        nextUnit = Math.max(nextUnit, 1 + units.stream().mapToInt(Unit::id).max().orElse(-1));
    }

    public GameState(int turn, List<Unit> units, List<City> cities, int nextUnit, List<Research> research) {
        this(turn, units, cities, nextUnit, research, Fog.CLEAR);
    }

    public GameState(int turn, List<Unit> units, List<City> cities) {
        this(turn, units, cities, 0, List.of());
    }

    /** Este estado visto a traves de una niebla. */
    public GameState under(Fog fog) {
        return new GameState(turn, units, cities, nextUnit, research, fog);
    }

    private GameState withUnits(List<Unit> newUnits) {
        return new GameState(turn, newUnits, cities, nextUnit, research);
    }

    /** Este estado con una ciudad cambiada por su nueva version. */
    private GameState withCity(City city) {
        return new GameState(turn, units, cities.stream().map(c -> c.tile() == city.tile() ? city : c).toList(), nextUnit,
                research);
    }

    public static GameState start(GameSetup setup, BoardMap map) {
        List<Integer> starts = StartPositions.choose(map, setup.players());
        List<Unit> units = new ArrayList<>();
        for (int player = 0; player < starts.size(); player++) {
            int home = starts.get(player);
            Faction faction = setup.players().get(player);
            units.add(new Unit(units.size(), UnitType.SETTLER, player, home, UnitType.SETTLER.movement));
            for (int d = 0; d < HexGrid.DIRECTIONS; d++) {
                int nb = map.grid().neighbor(home, d);
                if (nb >= 0 && map.tile(nb).isPassable() && units.stream().noneMatch(u -> u.tile() == nb)) {
                    units.add(new Unit(units.size(), faction.uniqueUnit, player, nb, faction.uniqueUnit.movement));
                    break;
                }
            }
        }
        return new GameState(1, units, List.of());
    }

    public Unit unit(int id) {
        for (Unit unit : units) {
            if (unit.id() == id) {
                return unit;
            }
        }
        return null;
    }

    public Unit unitAt(int tile) {
        for (Unit unit : units) {
            if (unit.tile() == tile) {
                return unit;
            }
        }
        return null;
    }

    public City cityAt(int tile) {
        for (City city : cities) {
            if (city.tile() == tile) {
                return city;
            }
        }
        return null;
    }

    /** Casilla tal y como esta ahora: donde hay una ciudad o una zona ya no queda vegetacion. */
    public Tile tile(int index, BoardMap map) {
        boolean cleared = cities.stream().anyMatch(c -> c.tile() == index || c.industry().built().containsValue(index));
        return cleared ? map.tile(index).cleared() : map.tile(index);
    }

    /** Ciudad a la que pertenece una casilla, o {@code null} si es tierra de nadie. */
    public City territoryOf(int tile) {
        for (City city : cities) {
            if (city.territory().contains(tile)) {
                return city;
            }
        }
        return null;
    }

    /** Mejora que hay en una casilla, o {@code null}. */
    public Improvement improvementAt(int tile) {
        City city = territoryOf(tile);
        return city == null ? null : city.improvementAt(tile);
    }

    /** Comida que daria una casilla tal y como esta ahora a una ciudad de esa faccion. */
    public int food(int index, BoardMap map, Faction faction) {
        Improvement improvement = improvementAt(index);
        Tile tile = tile(index, map);
        return faction.food(tile) + (improvement == null ? 0 : improvement.food()) + landlord(index).food(tile, improvement);
    }

    public int production(int index, BoardMap map) {
        Improvement improvement = improvementAt(index);
        return tile(index, map).production() + (improvement == null ? 0 : improvement.production())
                + landlord(index).production(improvement);
    }

    /** Lo que sabe el dueno de una casilla, que es quien le saca partido. */
    private Research landlord(int tile) {
        City city = territoryOf(tile);
        return city == null ? Research.NONE : research(city.owner());
    }

    /** Si una unidad de ese jugador no puede entrar en la casilla por quien la ocupa. */
    boolean isTaken(int tile, int player) {
        City city = cityAt(tile);
        return unitAt(tile) != null || city != null && city.owner() != player;
    }

    /** Llegada a una casilla: puntos que quedarian y casilla desde la que se entra. */
    public record Step(int movesLeft, int from) {
    }

    /**
     * Casillas a las que puede llegar la unidad este turno y como. Una unidad
     * que no se ha movido siempre puede avanzar una casilla, por mucho que cueste. Solo se
     * puede ir por terreno explorado.
     */
    public Map<Integer, Step> reachable(Unit unit, BoardMap map, Faction faction) {
        Set<Integer> occupied = units.stream().map(Unit::tile).collect(Collectors.toSet());
        cities.stream().filter(c -> c.owner() != unit.owner()).map(City::tile).forEach(occupied::add);
        Map<Integer, Step> best = new HashMap<>();
        PriorityQueue<int[]> queue = new PriorityQueue<>((a, b) -> b[1] - a[1]);
        best.put(unit.tile(), new Step(unit.movesLeft(), unit.tile()));
        queue.add(new int[] {unit.tile(), unit.movesLeft()});
        while (!queue.isEmpty()) {
            int[] entry = queue.poll();
            int tile = entry[0];
            int left = entry[1];
            if (left <= 0 || best.get(tile).movesLeft() > left) {
                continue;
            }
            boolean fresh = tile == unit.tile() && left == unit.type().movement;
            for (int d = 0; d < HexGrid.DIRECTIONS; d++) {
                int nb = map.grid().neighbor(tile, d);
                if (nb < 0 || !fog.isExplored(nb) || !unit.type().canEnter(map.tile(nb)) || occupied.contains(nb)) {
                    continue;
                }
                int cost = unit.type().flies ? 1 : faction.movementCost(tile(nb, map));
                if (cost > left && !fresh) {
                    continue;
                }
                int remaining = Math.max(0, left - cost);
                Step known = best.get(nb);
                if (known == null || remaining > known.movesLeft()) {
                    best.put(nb, new Step(remaining, tile));
                    queue.add(new int[] {nb, remaining});
                }
            }
        }
        best.remove(unit.tile());
        return best;
    }

    /** Casillas que se recorren hasta {@code destination}, incluidas la de salida y la de llegada. */
    public static List<Integer> path(Map<Integer, Step> reachable, int start, int destination) {
        List<Integer> path = new ArrayList<>();
        int tile = destination;
        path.add(tile);
        while (tile != start) {
            tile = reachable.get(tile).from();
            path.add(0, tile);
        }
        return path;
    }

    /** Mueve la unidad, o devuelve este mismo estado si el movimiento no es legal. */
    public GameState move(int unitId, int destination, int player, GameSetup setup, BoardMap map) {
        Unit unit = unit(unitId);
        if (unit == null || unit.owner() != player) {
            return this;
        }
        Step step = reachable(unit, map, setup.players().get(player)).get(destination);
        if (step == null) {
            return this;
        }
        return placing(unitId, destination, step.movesLeft());
    }

    /** Este estado con una unidad en otra casilla. */
    GameState placing(int unitId, int tile, int movesLeft) {
        return withUnits(units.stream().map(u -> u.id() == unitId ? u.movedTo(tile, movesLeft) : u).toList());
    }

    /** Da una orden a la unidad, o devuelve este mismo estado si es ajena. */
    public GameState order(int unitId, Order order, int player) {
        Unit unit = unit(unitId);
        if (unit == null || unit.owner() != player || unit.order() == order) {
            return this;
        }
        return withUnits(units.stream().map(u -> u.id() == unitId ? u.with(order) : u).toList());
    }

    /** Unidades de un jugador que esperan ordenes. */
    public List<Unit> idleUnits(int player) {
        return units.stream().filter(u -> u.owner() == player && u.needsOrders()).toList();
    }

    // --- Ciudades ---

    /** Que impide a este colono fundar en su casilla, o {@code null} si puede. */
    public FoundingProblem foundingProblem(Unit settler, BoardMap map) {
        if (cities.stream().anyMatch(c -> map.grid().distance(c.tile(), settler.tile()) < CITY_SPACING)) {
            return FoundingProblem.TOO_CLOSE;
        }
        City landlord = territoryOf(settler.tile());
        if (landlord != null && landlord.owner() != settler.owner()) {
            return FoundingProblem.FOREIGN_LAND;
        }
        return settler.movesLeft() <= 0 ? FoundingProblem.NO_MOVES : null;
    }

    /** Convierte al colono en una ciudad, o devuelve este mismo estado si no es legal. */
    public GameState foundCity(int unitId, int player, GameSetup setup, BoardMap map) {
        Unit settler = unit(unitId);
        if (settler == null || settler.owner() != player || settler.type() != UnitType.SETTLER
                || foundingProblem(settler, map) != null) {
            return this;
        }
        List<Integer> territory = new ArrayList<>();
        territory.add(settler.tile());
        for (int d = 0; d < HexGrid.DIRECTIONS; d++) {
            int nb = map.grid().neighbor(settler.tile(), d);
            if (canClaim(nb, map)) {
                territory.add(nb);
            }
        }
        Faction faction = setup.players().get(player);
        int name = (int) cities.stream().filter(c -> setup.players().get(c.founder()) == faction).count();
        // CITY_REACH es menor que CITY_SPACING, asi que la casilla nunca es ya de otra ciudad propia.
        List<City> grown = new ArrayList<>(cities);
        grown.add(new City(player, name, settler.tile(), 1, 0, territory));
        return new GameState(turn, units.stream().filter(u -> u.id() != unitId).toList(), grown, nextUnit, research);
    }

    private boolean canClaim(int tile, BoardMap map) {
        return tile >= 0 && map.tile(tile).terrain() != Terrain.POLAR_ICE && territoryOf(tile) == null;
    }

    public GameState endTurn(GameSetup setup, BoardMap map) {
        GameState next = new GameState(turn + 1, units.stream().map(u -> u.refreshed(healing(u))).toList(), cities, nextUnit, research);
        for (City city : cities) {
            // De una en una: dos ciudades no pueden ocupar la misma casilla en el mismo turno.
            next = next.withCity(next.fed(city, setup, map).repaired());
            next = next.produce(next.cityAt(city.tile()), setup.players().get(city.owner()), map);
        }
        // Al final: lo que se aprende este turno se nota a partir del siguiente.
        List<Research> learned = new ArrayList<>();
        for (int player = 0; player < setup.players().size(); player++) {
            learned.add(research(player).advanced(science(player)));
        }
        return next.withResearch(learned);
    }

    /** Vida que recupera al pasar turno: solo si ha descansado, y mas cuanto mejor este a cubierto. */
    private int healing(Unit unit) {
        if (!unit.isRested()) {
            return 0;
        }
        City land = territoryOf(unit.tile());
        boolean home = land != null && land.owner() == unit.owner();
        return (!home ? 10 : land.tile() == unit.tile() ? 20 : 15) + research(unit.owner()).healing();
    }

    // --- Investigacion ---

    /** Lo que sabe un jugador. */
    public Research research(int player) {
        return player >= 0 && player < research.size() ? research.get(player) : Research.NONE;
    }

    private GameState withResearch(List<Research> newResearch) {
        return new GameState(turn, units, cities, nextUnit, newResearch);
    }

    /** Ciencia que reune un jugador por turno. */
    public int science(int player) {
        return cities.stream().filter(c -> c.owner() == player).mapToInt(City::science).sum();
    }

    /** Si un jugador reune ciencia y no ha decidido en que emplearla. */
    public boolean needsResearch(int player) {
        return science(player) > 0 && research(player).isIdle();
    }

    /**
     * Planea investigar una tecnologia y lo que haga falta para llegar a ella, o devuelve este mismo estado si no
     * cambia nada.
     *
     * @param append dejarla para despues de lo ya planeado
     */
    public GameState study(Technology technology, boolean append, int player) {
        Research before = research(player);
        Research after = before.planning(technology, append);
        if (player < 0 || after == before) {
            return this;
        }
        List<Research> all = new ArrayList<>();
        for (int i = 0; i < Math.max(research.size(), player + 1); i++) {
            all.add(i == player ? after : research(i));
        }
        return withResearch(all);
    }

    /** Para partidas anteriores a las tecnologias: cada jugador conoce las que hacen falta para tener lo que ya tiene. */
    public GameState inheritingResearch(GameSetup setup) {
        List<Research> inherited = new ArrayList<>();
        for (int player = 0; player < setup.players().size(); player++) {
            Set<Project> projects = new HashSet<>();
            Set<Improvement.Kind> kinds = new HashSet<>();
            for (City city : cities) {
                if (city.owner() == player) {
                    projects.addAll(city.industry().built().keySet());
                    projects.addAll(city.industry().shelved().keySet());
                    city.industry().queue().forEach(job -> projects.add(job.project()));
                    city.improvements().forEach(improvement -> kinds.add(improvement.kind()));
                }
            }
            for (Unit unit : units) {
                for (Project project : Project.values()) {
                    if (unit.owner() == player && project.unit(setup.players().get(player)) == unit.type()) {
                        projects.add(project);
                    }
                }
            }
            inherited.add(Research.knowing(Research.behind(projects, kinds)));
        }
        return withResearch(inherited);
    }

    // --- Combate ---

    /** Si al jugador le queda alguna unidad o ciudad. */
    public boolean isAlive(int player) {
        return units.stream().anyMatch(u -> u.owner() == player) || cities.stream().anyMatch(c -> c.owner() == player);
    }

    /**
     * Que pasaria si la unidad atacase una casilla, o {@code null} si no puede. Si el objetivo no esta a su
     * alcance pero puede acercarse y aun le queda movimiento, se acerca. Hay que ver el objetivo.
     */
    public Strike strike(Unit unit, int target, GameSetup setup, BoardMap map) {
        City city = cityAt(target);
        Unit victim = unitAt(target);
        int rival = city != null ? city.owner() : victim != null ? victim.owner() : unit.owner();
        if (rival == unit.owner() || unit.type().isCivilian() || unit.movesLeft() <= 0 || !fog.isVisible(target)) {
            return null;
        }
        boolean civilian = city == null && victim.type().isCivilian() && !unit.type().flies;
        boolean ranged = unit.type().isRanged() && !civilian;
        boolean walled = city != null && city.walls() > 0;
        if (ranged && city != null && !walled && city.health() == 0) {
            return null; // ya no quedan defensas que derribar: hay que entrar
        }
        int from = approach(unit, target, ranged ? unit.type().range : 1, map, setup.players().get(unit.owner()));
        if (from < 0) {
            return null;
        }
        if (civilian) {
            return new Strike(unit.id(), from, target, 0, 0, false, false, true, false);
        }
        int attack = Strike.strength(unit);
        int defense = city != null ? city.strength(victim) : Strike.strength(victim) + Strike.cover(tile(target, map));
        int health = walled ? city.walls() : city != null ? city.health() : victim.health();
        double weight = walled ? unit.type().siege : 1;
        int dealt = Math.min(health, Math.max(1, (int) Math.round(Strike.damage(attack, defense) * weight)));
        boolean falls = dealt >= health && !walled; // tras la muralla quedan las defensas de la ciudad
        int taken = ranged ? 0 : Math.min(unit.health(), Strike.damage(defense, attack));
        if (falls && taken >= unit.health()) {
            taken = unit.health() - 1; // quien gana el combate sale vivo de el
        }
        boolean captured = falls && city != null && !ranged;
        return new Strike(unit.id(), from, target, dealt, taken, falls, taken >= unit.health(), captured,
                falls && !ranged && unit.type().canEnter(map.tile(target)));
    }

    /** Casilla desde la que atacar: la propia o, si no llega, la que deja mas movimiento de las que alcanza. */
    private int approach(Unit unit, int target, int range, BoardMap map, Faction faction) {
        if (map.grid().distance(unit.tile(), target) <= range) {
            return unit.tile();
        }
        int best = -1;
        int bestLeft = 0;
        for (Map.Entry<Integer, Step> entry : reachable(unit, map, faction).entrySet()) {
            int tile = entry.getKey();
            int left = entry.getValue().movesLeft();
            if (map.grid().distance(tile, target) <= range && (left > bestLeft || left == bestLeft && left > 0 && tile < best)) {
                best = tile;
                bestLeft = left;
            }
        }
        return best;
    }

    /** Ejecuta un ataque ya calculado por {@link #strike}. Atacar gasta todo el movimiento. */
    public GameState apply(Strike strike) {
        Unit attacker = unit(strike.attacker());
        City city = cityAt(strike.target());
        Unit victim = unitAt(strike.target());
        List<Unit> after = new ArrayList<>();
        for (Unit unit : units) {
            if (unit == attacker) {
                if (!strike.attackerFalls()) {
                    after.add(unit.hurt(strike.taken()).movedTo(strike.advances() ? strike.target() : strike.from(), 0));
                }
            } else if (unit != victim) {
                after.add(unit);
            } else if (city != null) {
                if (!strike.captured()) {
                    after.add(unit); // la guarnicion resiste mientras resista la ciudad
                }
            } else if (strike.captured()) {
                after.add(unit.capturedBy(attacker.owner()));
            } else if (!strike.targetFalls()) {
                after.add(unit.hurt(strike.dealt()));
            }
        }
        GameState next = withUnits(after);
        if (city == null) {
            return next;
        }
        return next.withCity(strike.captured() ? city.capturedBy(attacker.owner())
                : city.walls() > 0 ? city.battered(strike.dealt()) : city.hurt(strike.dealt()));
    }

    // --- Mejoras y recursos ---

    /**
     * Lo que puede hacer una unidad con la casilla que pisa: los constructores, mejorarla o repararla; las tropas de
     * tierra, saquear la mejora de un rival. {@code null} si no hay nada que plantearse.
     */
    public Task task(Unit unit, BoardMap map, Faction faction) {
        City land = territoryOf(unit.tile());
        Improvement there = land == null ? null : land.improvementAt(unit.tile());
        Task.Problem tired = unit.movesLeft() <= 0 ? Task.Problem.NO_MOVES : null;
        if (unit.type() != UnitType.BUILDER) {
            boolean loot = there != null && !there.pillaged() && land.owner() != unit.owner();
            return loot && !unit.type().isCivilian() && !unit.type().flies
                    ? new Task(Task.Action.PILLAGE, there.kind(), tired) : null;
        }
        Improvement.Kind kind = Improvement.fitting(map.tile(unit.tile()), faction);
        if (land == null || land.owner() != unit.owner()) {
            return new Task(Task.Action.BUILD, kind, Task.Problem.NOT_OUR_LAND);
        }
        if (there != null) {
            return there.pillaged() ? new Task(Task.Action.REPAIR, there.kind(), tired)
                    : new Task(Task.Action.BUILD, there.kind(), Task.Problem.ALREADY_THERE);
        }
        return new Task(Task.Action.BUILD, kind, !isImprovable(unit.tile(), land, map, faction) ? Task.Problem.UNSUITABLE
                : !research(unit.owner()).allows(kind) ? Task.Problem.MISSING_TECHNOLOGY : tired);
    }

    private static boolean isImprovable(int tile, City land, BoardMap map, Faction faction) {
        return tile != land.tile() && tile != land.industry().campSite() && Improvement.fitting(map.tile(tile), faction) != null;
    }

    /** Casillas de un jugador en las que un constructor tiene algo que hacer. */
    public List<Integer> worksites(int player, BoardMap map, Faction faction) {
        List<Integer> sites = new ArrayList<>();
        for (City city : cities) {
            for (int tile : city.owner() == player ? city.territory() : List.<Integer>of()) {
                Improvement there = city.improvementAt(tile);
                if (there == null ? isImprovable(tile, city, map, faction)
                        && research(player).allows(Improvement.fitting(map.tile(tile), faction)) : there.pillaged()) {
                    sites.add(tile);
                }
            }
        }
        return sites;
    }

    /** Hace lo que diga {@link #task}, que ocupa todo el turno, o devuelve este mismo estado si no es legal. */
    public GameState work(int unitId, int player, GameSetup setup, BoardMap map) {
        Unit unit = unit(unitId);
        if (unit == null || unit.owner() != player) {
            return this;
        }
        Task task = task(unit, map, setup.players().get(player));
        if (task == null || task.problem() != null) {
            return this;
        }
        // Reparar no gasta al constructor.
        int charges = unit.charges() - (task.action() == Task.Action.BUILD ? 1 : 0);
        Unit after = task.action() == Task.Action.PILLAGE ? unit.fed(PILLAGE_HEALING) : unit.worked(charges);
        boolean spent = task.action() == Task.Action.BUILD && charges <= 0;
        List<Unit> next = new ArrayList<>();
        for (Unit u : units) {
            if (u != unit) {
                next.add(u);
            } else if (!spent) {
                next.add(after);
            }
        }
        return withCity(territoryOf(unit.tile())
                .with(new Improvement(unit.tile(), task.kind(), task.action() == Task.Action.PILLAGE))).withUnits(next);
    }

    /** Cuantos yacimientos de un recurso explota un jugador. */
    public int sources(int player, Resource resource, BoardMap map) {
        int count = 0;
        for (City city : cities) {
            for (int tile : city.owner() == player ? city.territory() : List.<Integer>of()) {
                count += map.tile(tile).resource() == resource && city.exploits(tile) ? 1 : 0;
            }
        }
        return count;
    }

    private boolean lacksResource(Project project, int player, BoardMap map) {
        return project.resource != Resource.NONE && sources(player, project.resource, map) == 0;
    }

    // --- Produccion ---

    /** Que impide a una ciudad encargar un proyecto, o {@code null} si puede. */
    public ProjectProblem problem(City city, Project project, BoardMap map) {
        if (!research(city.owner()).allows(project)) {
            return ProjectProblem.MISSING_TECHNOLOGY;
        }
        ProjectProblem problem = city.problem(project);
        boolean lacking = lacksResource(project, city.owner(), map);
        return (problem == null || problem == ProjectProblem.QUEUE_FULL) && lacking ? ProjectProblem.MISSING_RESOURCE : problem;
    }

    /** Ciudades de un jugador sin nada que hacer. */
    public List<City> idleCities(int player) {
        return cities.stream().filter(c -> c.owner() == player && c.industry().queue().isEmpty()).toList();
    }

    /**
     * Pone un proyecto al final de la cola, o devuelve este mismo estado si no es legal.
     *
     * @param site casilla para una zona; en los demas proyectos se ignora
     */
    public GameState enqueue(int cityTile, Project project, int site, int player, BoardMap map) {
        City city = cityAt(cityTile);
        if (city == null || city.owner() != player || problem(city, project, map) != null) {
            return this;
        }
        boolean zone = project.kind == Project.Kind.ZONE;
        if (zone && !city.zoneSites(map).contains(site)) {
            return this;
        }
        return withCity(city.with(city.industry().add(project, zone ? site : -1)));
    }

    /** Retira un trabajo. Lo avanzado se recupera si se vuelve a encargar. */
    public GameState cancelJob(int cityTile, int index, int player) {
        City city = cityAt(cityTile);
        if (city == null || city.owner() != player || index < 0 || index >= city.industry().queue().size()) {
            return this;
        }
        return withCity(city.with(city.industry().remove(index)));
    }

    public GameState promoteJob(int cityTile, int index, int player) {
        City city = cityAt(cityTile);
        if (city == null || city.owner() != player || index < 1 || index >= city.industry().queue().size()) {
            return this;
        }
        return withCity(city.with(city.industry().promote(index)));
    }

    /** Un turno de trabajo en el primer puesto de la cola. Lo que se queda sin su recurso se aparta, con lo avanzado. */
    private GameState produce(City city, Faction faction, BoardMap map) {
        if (!city.industry().queue().isEmpty() && lacksResource(city.industry().queue().getFirst().project(), city.owner(), map)) {
            City shelved = city.with(city.industry().remove(0));
            return withCity(shelved).produce(shelved, faction, map);
        }
        if (city.industry().queue().isEmpty()) {
            return this;
        }
        int points = city.production(map, faction, research(city.owner()));
        Industry.Job job = city.industry().queue().getFirst();
        int leftover = points - job.remaining();
        List<Industry.Job> queue = new ArrayList<>(city.industry().queue());
        queue.set(0, job.advanced(points));
        GameState waiting = withCity(city.with(city.industry().with(queue)));
        if (leftover < 0) {
            return waiting;
        }
        Industry rest = city.industry().finishFirst(leftover);
        Project project = job.project();
        if (project.kind != Project.Kind.UNIT) {
            int place = project.kind == Project.Kind.ZONE ? job.tile()
                    : project.requires == null ? city.tile() : city.industry().built().get(Project.CAMP);
            City built = city.with(rest.build(project, place));
            return withCity(project == Project.WALLS ? built.walled() : built);
        }
        int exit = freeTileNear(city.tile(), map);
        boolean settler = project == Project.SETTLER;
        if (exit < 0 || settler && city.population() < 2) {
            return waiting; // terminado, pero espera sitio o un habitante que se marche
        }
        City after = city.with(rest);
        if (settler) {
            // Con menos bocas hace falta menos comida para crecer: que no se recupere en el acto.
            int left = city.population() - 1;
            after = after.grown(left, Math.min(city.food(), City.foodToGrow(left) - 1), city.territory());
        }
        UnitType type = project.unit(faction);
        List<Unit> more = new ArrayList<>(units);
        more.add(new Unit(nextUnit, type, city.owner(), exit, type.movement));
        return withCity(after).withUnits(more);
    }

    /** Casilla libre en la ciudad o, si no, pegada a ella; -1 si esta rodeada. */
    private int freeTileNear(int center, BoardMap map) {
        if (unitAt(center) == null) {
            return center;
        }
        for (int d = 0; d < HexGrid.DIRECTIONS; d++) {
            int nb = map.grid().neighbor(center, d);
            if (nb >= 0 && map.tile(nb).isPassable() && unitAt(nb) == null && cityAt(nb) == null) {
                return nb;
            }
        }
        return -1;
    }

    /** La ciudad tras comer un turno. Al crecer suma un habitante y una casilla. */
    private City fed(City city, GameSetup setup, BoardMap map) {
        Faction faction = setup.players().get(city.owner());
        int food = city.food() + city.surplus(map, faction, research(city.owner()));
        if (food < city.foodToGrow()) {
            return city.grown(city.population(), food, city.territory());
        }
        List<Integer> territory = new ArrayList<>(city.territory());
        int claim = nextClaim(city, faction, map);
        if (claim >= 0) {
            territory.add(claim);
        }
        return city.grown(city.population() + 1, food - city.foodToGrow(), territory);
    }

    /** Mejor casilla libre pegada al territorio: antes las cercanas y, entre ellas, las que tienen recursos o mas comida. */
    private int nextClaim(City city, Faction faction, BoardMap map) {
        int best = -1;
        int bestScore = Integer.MIN_VALUE;
        for (int owned : city.territory()) {
            for (int d = 0; d < HexGrid.DIRECTIONS; d++) {
                int nb = map.grid().neighbor(owned, d);
                if (!canClaim(nb, map)) {
                    continue;
                }
                int distance = map.grid().distance(city.tile(), nb);
                int score = faction.food(map.tile(nb)) + (map.tile(nb).resource() == Resource.NONE ? 0 : 3) - 100 * distance;
                if (distance <= CITY_REACH && (score > bestScore || score == bestScore && nb < best)) {
                    best = nb;
                    bestScore = score;
                }
            }
        }
        return best;
    }
}
