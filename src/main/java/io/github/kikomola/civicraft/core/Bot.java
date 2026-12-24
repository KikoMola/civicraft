package io.github.kikomola.civicraft.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.IntStream;

/**
 * Juega el turno de un jugador que no lleva nadie. No hace trampas: decide con lo que sabe su jugador y da las mismas
 * ordenes que una persona. Tampoco recuerda nada de un turno a otro, asi que cualquiera puede ocupar su sitio o dejarselo
 * a medias. No tiene azar: la misma partida, el mismo turno.
 */
public final class Bot {
    /** Lo mas lejos que se mira para mandar a alguien, en puntos de movimiento. */
    private static final int HORIZON = 24;
    /** Lo que descuenta a un destino cada punto de movimiento que cuesta llegar. Sin ciudad, cada turno cuenta mas. */
    private static final double HASTE = 0.35;
    private static final double FIRST_HASTE = 2.5;
    /** Lo mismo por mar: las travesias son largas. */
    private static final int SEA_HORIZON = 80;
    /** A que distancia de una tropa ajena no se acerca un civil. */
    private static final int DANGER = 2;
    /** Vida por debajo de la cual una tropa se retira a descansar. */
    private static final int WOUNDED = 45;
    /** Dano por debajo del cual no merece la pena hostigar a un explorador que va de paso. */
    private static final int NUISANCE = 40;
    /** A partir de cuantos sitios libres da igual que haya mas. */
    private static final int MANY_SITES = 8;

    private final int player;
    private final Faction faction;
    private final BoardMap map;
    private final HexGrid grid;
    private final List<Deed> deeds = new ArrayList<>();
    private Match match;
    private GameState view;
    /** Lo que vale cada casilla para fundar, o {@code null} si hay que volver a calcularlo. */
    private double[] homesteads;
    /** Sitios a los que ya van colonos este turno. */
    private final List<Integer> claims = new ArrayList<>();

    private Bot(Match match, int player) {
        this.match = match;
        this.player = player;
        faction = match.board().setup().players().get(player);
        map = match.board().map();
        grid = map.grid();
        view = match.view(player);
    }

    /** Todo lo que hace un jugador en su turno, por orden. Vacio si no hace nada. */
    public static List<Deed> play(Match match, int player) {
        Bot bot = new Bot(match, player);
        bot.play();
        return List.copyOf(bot.deeds);
    }

    private void play() {
        fight();
        for (Unit boat : own(unit -> unit.cargo() != null)) {
            ferry(boat);
        }
        for (Unit settler : own(unit -> unit.type() == UnitType.SETTLER)) {
            settle(settler);
        }
        for (Unit boat : emptyBoats()) {
            fetch(boat);
        }
        for (Unit builder : own(unit -> unit.type() == UnitType.BUILDER)) {
            improve(builder);
        }
        for (Unit scout : own(unit -> unit.type().isScout() && unit.order() == Order.NONE && unit.cargo() == null && !isWounded(unit))) {
            act(match.explore(scout.id(), player));
        }
        guard();
        int openSites = openSites();
        for (City city : cities()) {
            if (city.industry().queue().isEmpty()) {
                employ(city, openSites);
            }
        }
        if (view.needsResearch(player)) {
            Technology next = steward().study();
            if (next != null) {
                act(match.state().study(next, false, player));
            }
        }
    }

    // --- Acciones ---

    private void act(GameState next) {
        act(new Match.Roaming(match.with(next), List.of()));
    }

    private boolean act(Match.Roaming next) {
        return record(new Deed(match, next, Table.OBSERVER));
    }

    private boolean record(Deed deed) {
        if (deed.after() == match) {
            return false;
        }
        deeds.add(deed);
        match = deed.after();
        GameState next = match.view(player);
        if (next.cities().size() != view.cities().size()) {
            homesteads = null; // lo que descubra este turno, en cambio, ya lo contara en el siguiente
        }
        view = next;
        return true;
    }

    // --- Lo que tiene ---

    private List<Unit> own(Predicate<Unit> kind) {
        return view.units().stream().filter(unit -> unit.owner() == player && kind.test(unit)).toList();
    }

    private List<City> cities() {
        return view.cities().stream().filter(city -> city.owner() == player).toList();
    }

    private Steward steward() {
        return new Steward(view, player, faction, map);
    }

    private Routes routes(Unit unit) {
        return Routes.of(view, unit, map, faction, unit.type().sails ? SEA_HORIZON : HORIZON);
    }

    private static boolean isWounded(Unit unit) {
        return unit.health() < WOUNDED;
    }

    /** Avanza por un camino lo que de de si el turno. */
    private void advance(Unit unit, List<Integer> path) {
        var reachable = view.reachable(unit, map, faction);
        for (int i = path.size() - 1; i > 0; i--) {
            if (reachable.containsKey(path.get(i)) && view.unitAt(path.get(i)) == null) {
                act(match.march(unit.id(), path.get(i), player));
                return;
            }
        }
    }

    // --- Civiles ---

    private boolean isDangerous(int tile) {
        return view.units().stream().anyMatch(unit -> unit.owner() != player && !unit.type().isCivilian()
                && grid.distance(unit.tile(), tile) <= DANGER);
    }

    /** Si un civil corre peligro, se aleja. @return si ha tenido que hacerlo */
    private boolean flee(Unit unit) {
        City refuge = view.cityAt(unit.tile());
        if (!isDangerous(unit.tile()) || refuge != null && refuge.owner() == player) {
            return false;
        }
        view.reachable(unit, map, faction).keySet().stream().filter(tile -> view.unitAt(tile) == null)
                .filter(tile -> view.cityAt(tile) != null || !isDangerous(tile))
                .min(Comparator.<Integer>comparingInt(tile -> view.cityAt(tile) != null ? 0 : 1)
                        .thenComparingInt(this::distanceHome).thenComparingInt(tile -> tile))
                .ifPresent(tile -> act(match.march(unit.id(), tile, player)));
        return true;
    }

    /** Un civil sin nada que hacer deja libre la ciudad, para que pueda defenderla una tropa. */
    private void stepAside(Unit unit) {
        if (view.cityAt(unit.tile()) != null) {
            view.reachable(unit, map, faction).keySet().stream()
                    .filter(tile -> view.unitAt(tile) == null && view.cityAt(tile) == null && !isDangerous(tile))
                    .min(Comparator.<Integer>comparingInt(this::distanceHome).thenComparingInt(tile -> tile))
                    .ifPresent(tile -> act(match.march(unit.id(), tile, player)));
        }
    }

    private int distanceHome(int tile) {
        return cities().stream().mapToInt(city -> grid.distance(city.tile(), tile)).min().orElse(0);
    }

    private void settle(Unit settler) {
        if (flee(settler)) {
            return;
        }
        Routes routes = routes(settler);
        int site = site(routes, cities().isEmpty() ? 0 : Homestead.MODEST);
        if (site < 0) {
            embark(settler, routes);
            return;
        }
        claims.add(site);
        if (site != settler.tile()) {
            advance(settler, routes.to(site));
        }
        Unit arrived = view.unit(settler.id());
        if (arrived != null && arrived.tile() == site) {
            record(new Deed(match, match.foundCity(settler.id(), player)));
        }
    }

    /**
     * El mejor sitio para un colono contando lo que tarda en llegar, o -1.
     *
     * @param least lo menos que tiene que valer
     */
    private int site(Routes routes, double least) {
        boolean first = cities().isEmpty();
        double[] values = homesteads();
        int best = -1;
        double bestScore = Double.NEGATIVE_INFINITY;
        for (int tile = 0; tile < values.length; tile++) {
            if (values[tile] > 0 && values[tile] >= least && routes.reaches(tile)) {
                double score = values[tile] - (first ? FIRST_HASTE : HASTE) * routes.cost(tile);
                if (score > bestScore && (first || score > 0) && isFree(tile, routes)) {
                    best = tile;
                    bestScore = score;
                }
            }
        }
        return best;
    }

    private double[] homesteads() {
        if (homesteads == null) {
            homesteads = Homestead.survey(view, player, faction, map);
        }
        return homesteads;
    }

    /** Si nadie ocupa una casilla, ni la ha elegido otro colono, ni es peligrosa. @param routes las de quien va a ella */
    private boolean isFree(int tile, Routes routes) {
        return (view.unitAt(tile) == null || routes.cost(tile) == 0) && !isDangerous(tile)
                && claims.stream().allMatch(other -> grid.distance(other, tile) >= GameState.CITY_SPACING);
    }

    /** Cuantos colonos puede haber a la vez para que merezca la pena que una ciudad forme otro: por mar, solo uno por barca. */
    private int settlersWanted(City city, int openSites) {
        if (openSites == 0) {
            return 0;
        }
        Unit settler = new Unit(Integer.MAX_VALUE, UnitType.SETTLER, player, city.tile(), UnitType.SETTLER.movement);
        long most = site(routes(settler), Homestead.WORTHWHILE) >= 0 ? Math.ceilDiv(cities().size(), 3)
                : emptyBoats().stream().filter(boat -> shore(routes(boat)) != null).count();
        return (int) Math.min(openSites, most);
    }

    /** Cuantas ciudades mas caben en los buenos sitios que conoce, sin contar con los que ya tienen colono. */
    private int openSites() {
        double[] values = homesteads();
        List<Integer> sites = new ArrayList<>(claims);
        IntStream.range(0, values.length).filter(tile -> values[tile] >= Homestead.WORTHWHILE).boxed()
                .sorted(Comparator.<Integer>comparingDouble(tile -> -values[tile]).thenComparingInt(tile -> tile))
                .filter(tile -> sites.stream().allMatch(other -> grid.distance(other, tile) >= GameState.CITY_SPACING))
                .limit(MANY_SITES).forEach(sites::add);
        return sites.size() - claims.size();
    }

    // --- Travesias ---

    private List<Unit> emptyBoats() {
        return own(unit -> unit.type() == UnitType.BOAT && unit.cargo() == null);
    }

    /** Un desembarco. @param from agua desde la que se baja @param shore tierra a la que se baja */
    private record Landfall(int from, int shore) {
    }

    /** La mejor costa en la que fundar a la que llega una barca, o {@code null}. */
    private Landfall shore(Routes routes) {
        double[] values = homesteads();
        Landfall best = null;
        double bestScore = 0;
        for (int water = 0; water < values.length; water++) {
            if (!routes.reaches(water) || !map.tile(water).isNavigable()) {
                continue;
            }
            for (int d = 0; d < HexGrid.DIRECTIONS; d++) {
                int land = grid.neighbor(water, d);
                if (land >= 0 && values[land] >= Homestead.WORTHWHILE) {
                    double score = values[land] - HASTE * routes.cost(water) / 2;
                    if (score > bestScore && isFree(land, routes)) {
                        best = new Landfall(water, land);
                        bestScore = score;
                    }
                }
            }
        }
        return best;
    }

    /** Lleva a quien va a bordo a donde haga falta y lo deja en tierra. */
    private void ferry(Unit boat) {
        Routes routes = routes(boat);
        Landfall landfall = boat.cargo().type() == UnitType.SETTLER ? shore(routes) : null;
        if (landfall == null) {
            landfall = homeShore(routes);
        } else {
            claims.add(landfall.shore());
        }
        if (landfall == null) {
            return;
        }
        if (landfall.from() != boat.tile()) {
            advance(boat, routes.to(landfall.from()));
        }
        Unit arrived = view.unit(boat.id());
        if (arrived != null && view.landings(arrived, map).contains(landfall.shore())) {
            act(match.march(boat.id(), landfall.shore(), player));
        }
    }

    /** La costa propia mas cercana, para quien ya no tiene a donde ir. */
    private Landfall homeShore(Routes routes) {
        Landfall best = null;
        for (City city : cities()) {
            for (int land : city.territory()) {
                for (int d = 0; d < HexGrid.DIRECTIONS; d++) {
                    int water = grid.neighbor(land, d);
                    if (water >= 0 && map.tile(land).isPassable() && routes.reaches(water) && map.tile(water).isNavigable()
                            && !view.isTaken(land, player) && land != city.tile()
                            && (best == null || routes.cost(water) < routes.cost(best.from()))) {
                        best = new Landfall(water, land);
                    }
                }
            }
        }
        return best;
    }

    /** Un colono sin sitio en su costa sube a una barca, o la espera en una orilla a la que pueda ir a buscarlo. */
    private void embark(Unit settler, Routes routes) {
        var reachable = view.reachable(settler, map, faction);
        Set<Integer> quays = new HashSet<>();
        for (Unit boat : emptyBoats()) {
            Routes voyage = routes(boat);
            if (shore(voyage) == null) {
                continue;
            }
            if (reachable.containsKey(boat.tile())) {
                act(match.march(settler.id(), boat.tile(), player));
                return;
            }
            if (quay(settler.tile(), voyage) >= 0) {
                return;
            }
            IntStream.range(0, grid.tileCount()).filter(tile -> routes.reaches(tile) && quay(tile, voyage) >= 0).forEach(quays::add);
        }
        if (quays.isEmpty()) {
            stepAside(settler);
        } else {
            goTo(settler, quays);
        }
    }

    /** El agua pegada a una casilla a la que antes llega una barca, o -1. */
    private int quay(int tile, Routes voyage) {
        int best = -1;
        for (int d = 0; d < HexGrid.DIRECTIONS; d++) {
            int nb = grid.neighbor(tile, d);
            if (nb >= 0 && map.tile(nb).isNavigable() && voyage.reaches(nb) && (best < 0 || voyage.cost(nb) < voyage.cost(best))) {
                best = nb;
            }
        }
        return best;
    }

    /** Una barca vacia va a buscar al colono que la espere. */
    private void fetch(Unit boat) {
        List<Unit> waiting = own(unit -> unit.type() == UnitType.SETTLER);
        Routes voyage = waiting.isEmpty() ? null : routes(boat);
        if (voyage == null || shore(voyage) == null) {
            return;
        }
        for (Unit settler : waiting) {
            int quay = quay(settler.tile(), voyage);
            if (quay >= 0 && site(routes(settler), Homestead.MODEST) < 0) {
                goTo(boat, Set.of(quay));
                if (view.unit(boat.id()).order() == Order.NONE) {
                    act(match.state().order(boat.id(), Order.SKIP, player)); // que no se vaya a explorar
                }
                return;
            }
        }
    }

    // --- Obras ---

    private void improve(Unit builder) {
        if (flee(builder)) {
            return;
        }
        Routes routes = routes(builder);
        int best = -1;
        double bestScore = Double.NEGATIVE_INFINITY;
        for (int tile : view.worksites(player, map, faction)) {
            Unit there = view.unitAt(tile);
            if (map.tile(tile).isPassable() && routes.reaches(tile) && (there == null || there.id() == builder.id()) && !isDangerous(tile)) {
                double score = worth(tile) - HASTE * 3 * routes.cost(tile);
                if (score > bestScore) {
                    best = tile;
                    bestScore = score;
                }
            }
        }
        if (best < 0) {
            stepAside(builder);
            return;
        }
        if (best != builder.tile()) {
            advance(builder, routes.to(best));
        }
        Unit arrived = view.unit(builder.id());
        if (arrived != null && arrived.tile() == best) {
            act(match.state().work(builder.id(), player, match.board().setup(), map));
        }
    }

    /** Lo que se gana con una obra: antes los recursos que faltan y las casillas en las que ya trabaja alguien. */
    private double worth(int tile) {
        City city = view.territoryOf(tile);
        Resource resource = map.tile(tile).resource();
        boolean worked = city.worked(map, faction, view.research(player)).contains(tile);
        Improvement ruined = city.improvementAt(tile);
        return (resource.strategic && view.sources(player, resource, map) == 0 ? 8 : resource != Resource.NONE ? 3 : 0)
                + (worked ? 4 : 0) + (ruined != null ? 3 : 0) + view.food(tile, map, faction) * 0.5 + view.production(tile, map) * 0.5;
    }

    // --- Tropas ---

    private List<Unit> troops() {
        return own(unit -> !unit.type().isCivilian() && !unit.type().sails);
    }

    /** Ataca a los intrusos mientras compense. */
    private void fight() {
        while (true) {
            Strike best = null;
            double bestScore = 0;
            for (Unit unit : own(u -> !u.type().isCivilian() && u.movesLeft() > 0)) {
                for (Unit rival : view.units()) {
                    if (rival.owner() == player || view.cityAt(rival.tile()) != null
                            || grid.distance(unit.tile(), rival.tile()) > unit.type().movement + unit.type().range || !isIntruder(rival)) {
                        continue;
                    }
                    Strike strike = match.strike(unit.id(), rival.tile(), player);
                    double score = strike == null ? 0 : merit(strike, unit, rival);
                    if (score > bestScore) {
                        best = strike;
                        bestScore = score;
                    }
                }
            }
            if (best == null) {
                return;
            }
            record(new Deed(match, match.attack(best.attacker(), best.target(), player), best, List.of(), Table.OBSERVER));
        }
    }

    /** Solo se persigue a quien entra en sus tierras o se planta al lado de los suyos. */
    private boolean isIntruder(Unit rival) {
        City land = view.territoryOf(rival.tile());
        return land != null && land.owner() == player
                || cities().stream().anyMatch(city -> grid.distance(city.tile(), rival.tile()) <= GameState.CITY_REACH)
                || !rival.type().isCivilian() && !own(unit -> grid.distance(unit.tile(), rival.tile()) <= 1).isEmpty();
    }

    /** Lo que se gana con un ataque frente a lo que cuesta; si no es positivo, no compensa. */
    private double merit(Strike strike, Unit unit, Unit rival) {
        if (rival.type().isScout() && !strike.targetFalls() && strike.dealt() < NUISANCE) {
            return 0;
        }
        double gain = strike.captured() ? 60 : strike.targetFalls() ? 50 + rival.type().strength : strike.dealt();
        double loss = strike.attackerFalls() ? 100 : strike.taken() * (unit.health() - strike.taken() < WOUNDED / 2 ? 1.6 : 0.9);
        City left = view.cityAt(unit.tile());
        boolean exposed = left != null && (strike.advances() || strike.from() != unit.tile());
        return gain - loss - (exposed ? 25 : 0);
    }

    /** Reparte las tropas: una en cada ciudad, antes en las amenazadas, y las heridas a descansar. */
    private void guard() {
        Steward steward = steward();
        List<City> posts = new ArrayList<>(cities());
        posts.sort(Comparator.<City>comparingInt(city -> -steward.threats(city).size()).thenComparingInt(City::tile));
        List<Unit> free = new ArrayList<>(troops());
        free.removeIf(unit -> unit.order() == Order.EXPLORE);
        for (City city : posts) {
            Unit garrison = view.unitAt(city.tile());
            if (garrison != null && free.removeIf(unit -> unit.id() == garrison.id())) {
                continue;
            }
            free.stream().min(Comparator.<Unit>comparingInt(unit -> grid.distance(unit.tile(), city.tile())).thenComparingInt(Unit::id))
                    .ifPresent(unit -> {
                        free.remove(unit);
                        goTo(unit, Set.of(city.tile()));
                    });
        }
        // A las que sobran les basta con estar cerca de alguna ciudad: la mas amenazada, o la mas proxima.
        for (Unit unit : free) {
            City post = posts.stream().filter(city -> !steward.threats(city).isEmpty()).findFirst().orElse(posts.stream()
                    .min(Comparator.comparingInt(city -> grid.distance(unit.tile(), city.tile()))).orElse(null));
            if (post != null && grid.distance(unit.tile(), post.tile()) > 1) {
                goTo(unit, Set.copyOf(grid.within(post.tile(), 1)));
            }
        }
    }

    /** Va hacia la mas cercana de unas casillas, si alguna esta libre y se puede llegar. */
    private void goTo(Unit unit, Set<Integer> goals) {
        if (unit.movesLeft() <= 0 || goals.contains(unit.tile())) {
            return;
        }
        Routes routes = routes(unit);
        goals.stream().filter(tile -> routes.reaches(tile) && view.unitAt(tile) == null)
                .min(Comparator.<Integer>comparingInt(routes::cost).thenComparingInt(tile -> tile))
                .ifPresent(tile -> advance(unit, routes.to(tile)));
    }

    // --- Ciudades ---

    private void employ(City city, int openSites) {
        Steward.Commission next = steward().commission(city, settlersWanted(city, openSites));
        if (next != null) {
            act(match.state().enqueue(city.tile(), next.project(), next.site(), player, map));
        }
    }
}
