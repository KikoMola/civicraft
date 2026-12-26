package io.github.kikomola.civicraft.core;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntPredicate;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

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
    /** Lo que pesan las heridas propias frente a las ajenas al decidir un ataque: en campana se arriesga mas. */
    private static final double CAREFUL = 0.9;
    private static final double BOLD = 0.7;
    /** Dano por debajo del cual no merece la pena hostigar a un explorador que va de paso. */
    private static final int NUISANCE = 40;
    /** A que distancia de una ciudad ajena desembarca un clerigo. */
    private static final int PARISH = 3;
    /** Lo que tira de un clerigo el pueblo que menos le falta por convertir, en sermones. */
    private static final int FOCUS = 5;
    /** Turnos de viaje que vale ahorrarse un sermon. */
    private static final double SERMON_TOIL = 1.5;
    /** Los que tiene que estar mas cerca una ciudad de otro pueblo para distraerse con ella. */
    private static final int STRAY = 6;
    /** Movimiento que se gasta de mas con tal de no desembarcar entre tropas ajenas. */
    private static final int HOSTILE_SHORE = 8;
    /** Ciudades ajenas a las que va a la vez. */
    private static final int MOST_FRONTS = 4;
    /** A partir de cuantos sitios libres da igual que haya mas. */
    private static final int MANY_SITES = 8;
    /** Lo que vale quitar a alguien de donde estaba. */
    private static final double SHOVE = 6;
    /** Lo que vale dejar a alguien envenenado. */
    private static final double SICKNESS = 12;
    /** Y lo que vale dejarlo flotando. */
    private static final double FLOATING = 6;
    /** Lo que pesa para un allay cada punto de vida que le falta a una tropa, frente a tener otra mas al lado. */
    private static final double WOUND = 0.04;
    /** Cuantas casillas mas lejos se va a buscar para una guardia a quien rinde mas en casa. */
    private static final int HOMEBODY = 4;
    /** Cuantas tropas puede haber en una cola para que avance entera. */
    private static final int LONGEST_QUEUE = 4;
    /** Hasta donde va a buscar pareja un explorador que ya no tiene nada que descubrir. */
    private static final int COURTSHIP = 12;
    /** Lo mas que paga por una casilla: a partir de ahi le cunde mas gastarlo en lo que esten haciendo sus ciudades. */
    private static final int DEAR = 50;
    /** Por debajo de cuantos habitantes prefiere mandar comida a una ciudad propia que ganar esmeraldas. */
    private static final int YOUNG_CITY = 8;

    private final int player;
    private final Faction faction;
    private final BoardMap map;
    private final HexGrid grid;
    private final Ambition ambition;
    private final Skill skill;
    /** La campana de este turno al otro lado del mar, o {@code null}. */
    private General.Campaign crossing;
    /** Si hay a donde cruzar pero faltan tropas, porque las que hay estan de guardia. */
    private boolean recruiting;
    /** Tropas que se quedan defendiendo una ciudad. */
    private final Set<Integer> guards = new HashSet<>();
    /** Clerigos que solo pueden seguir por mar. */
    /** Cuantas ciudades-estado corteja a la vez, cuantos turnos ahorra para un regalo y con cuanto favor de menos renuncia a protegerla. */
    private static final int SUITS = 2;
    private static final int PATIENCE = 2;
    private static final int HOPELESS = 30;

    private final Set<Integer> stranded = new HashSet<>();
    private final Map<Unit, Voyage> voyages = new HashMap<>();
    private final List<Deed> deeds = new ArrayList<>();
    private Match match;
    private GameState view;
    /** Lo que vale cada casilla para fundar, o {@code null} si hay que volver a calcularlo. */
    private double[] homesteads;
    /** Sitios a los que ya van colonos este turno. */
    private final List<Integer> claims = new ArrayList<>();

    private Bot(Match match, int player, Skill skill) {
        this.skill = skill;
        this.match = match;
        this.player = player;
        faction = match.board().setup().faction(player);
        map = match.board().map();
        grid = map.grid();
        ambition = Ambition.of(match.board().setup(), player);
        view = match.view(player);
    }

    /** Todo lo que hace un jugador en su turno, por orden. Vacio si no hace nada. */
    public static List<Deed> play(Match match, int player) {
        return play(match, player, match.board().setup().rivals());
    }

    static List<Deed> play(Match match, int player, Skill skill) {
        Bot bot = new Bot(match, player, skill);
        bot.play();
        return List.copyOf(bot.deeds);
    }

    /** Contesta en el momento a lo que le hayan propuesto, sin esperar a su turno. */
    public static List<Deed> answer(Match match, int player) {
        Bot bot = new Bot(match, player, match.board().setup().rivals());
        bot.reply();
        return List.copyOf(bot.deeds);
    }

    private void play() {
        parley();
        shoot();
        wage();
        shoot(); // a quien se haya dejado ver mientras tanto
        for (Unit boat : own(unit -> unit.cargo() != null)) {
            ferry(boat);
        }
        for (Unit settler : own(unit -> unit.type() == UnitType.SETTLER)) {
            settle(settler);
        }
        for (Unit troop : own(this::isBound)) {
            embark(troop, routes(troop));
        }
        for (Unit cleric : own(unit -> unit.type() == UnitType.CLERIC)) {
            preach(cleric);
        }
        for (Unit merchant : own(unit -> unit.type() == UnitType.MERCHANT && unit.order() != Order.TRADE && unit.cargo() == null)) {
            trade(merchant);
        }
        for (Unit allay : own(unit -> unit.type() == UnitType.ALLAY)) {
            tend(allay);
        }
        fetch();
        for (Unit builder : own(unit -> unit.type() == UnitType.BUILDER)) {
            improve(builder);
        }
        for (Unit scout : own(unit -> unit.type().isScout() && unit.order() == Order.NONE && unit.cargo() == null && !isWounded(unit))) {
            if (!raid(scout)) {
                act(match.explore(scout.id(), player));
                if (view.unit(scout.id()).order() == Order.NONE) {
                    pair(view.unit(scout.id()));
                }
            }
        }
        int openSites = openSites();
        for (City city : cities()) {
            if (city.industry().queue().isEmpty() && Math.floorMod(view.turn() + city.tile(), skill.hesitation) == 0) {
                employ(city, openSites);
            }
        }
        shop();
        govern();
        if (view.needsResearch(player)) {
            Technology next = steward().study();
            if (next != null) {
                act(match.state().study(next, false, player));
            }
        }
    }

    /** Manda a un comerciante a donde mas falta haga: a una ciudad propia que aun este creciendo o, si no, a la de otro pueblo. */
    private void trade(Unit merchant) {
        List<Caravan> ventures = view.ventures(merchant, map).stream().filter(venture -> view.isQuiet(venture, map)).toList();
        if (!ventures.isEmpty()) {
            Caravan best = ventures.stream().max(Comparator.comparingInt(this::worth)).orElseThrow();
            act(match.trade(merchant.id(), best.to(), player));
            return;
        }
        City home = cities().stream().filter(city -> view.ventures(merchant.id(), city, map).stream().anyMatch(venture -> view.isQuiet(venture, map)))
                .min(Comparator.comparingInt(city -> map.grid().distance(city.tile(), merchant.tile()))).orElse(null);
        if (home != null && view.depot(merchant, map) != home) {
            act(match.travel(merchant.id(), home.tile(), player));
        }
    }

    private int worth(Caravan venture) {
        City to = view.cityAt(venture.to());
        Errand errand = view.diplomacy().court(to.owner()).errand();
        return to.owner() == player ? Math.max(1, YOUNG_CITY - to.population())
                : Caravan.PROFIT + 1 + (!CityState.is(to.owner()) ? 0 : errand != null && errand.kind() == Errand.Kind.ROUTE ? 4 : 1);
    }

    /** Elige que ideas descubrir, con que gobierno y con que cartas. */
    private void govern() {
        if (view.needsIdea(player)) {
            act(match.state().ponder(steward().ponder(), false, player));
        }
        Government better = steward().government();
        if (better != view.culture(player).government()) {
            act(match.state().adopt(better, player));
        }
        Culture culture = view.culture(player);
        if (!culture.open() && !culture.hasRoom()) {
            return;
        }
        List<Policy> wanted = steward().policies();
        if (culture.open()) {
            culture.policies().stream().filter(policy -> !wanted.contains(policy)).forEach(policy -> act(match.state().decree(policy, false, player)));
        }
        wanted.forEach(policy -> act(match.state().decree(policy, true, player)));
    }

    /** Gasta las esmeraldas: primero en tierra para los habitantes que no la tengan y despues en lo que se este haciendo. */
    private void shop() {
        agree();
        if (woo()) {
            return; // se ahorra para el regalo
        }
        for (City city : cities()) {
            int plot = view.nextClaim(city, faction, map);
            int price = plot < 0 ? 0 : view.landPrice(city, plot, faction, map);
            if (plot >= 0 && price <= DEAR && (isCrowded(city) || map.tile(plot).resource() != Resource.NONE)) {
                if (price > view.emeraldsOf(player)) {
                    return; // se ahorra para ella
                }
                act(match.state().buyLand(city.tile(), plot, player, match.board().setup(), map));
            }
        }
        for (City city : cities()) {
            act(match.state().buy(city.tile(), player, match.board().setup()));
        }
    }

    /** Lleva a su guerra a las ciudades-estado amigas y se queda con las que protege, si puede pagarlo. */
    private void agree() {
        for (City city : suitable()) {
            if (view.problem(Affair.ANNEX, player, city.owner(), -1, map) == null) {
                act(view(Affair.ANNEX, city, -1));
            } else if (view.diplomacy().isFriend(player, city.owner()) && isAtWar() && view.diplomacy().court(city.owner()).hire() == null) {
                view.cities().stream().filter(goal -> view.problem(Affair.HIRE, player, city.owner(), goal.tile(), map) == null)
                        .min(Comparator.<City>comparingInt(goal -> grid.distance(goal.tile(), city.tile())).thenComparingInt(City::tile))
                        .ifPresent(goal -> act(view(Affair.HIRE, city, goal.tile())));
            }
        }
    }

    private GameState view(Affair affair, City city, int target) {
        return match.state().agreed(affair, player, city.owner(), target, map);
    }

    /** Le hace un regalo a una ciudad-estado que merezca la pena. @return si le falta poco para poder y prefiere esperar */
    private boolean woo() {
        int price = Court.price(view.turn());
        int spare = view.emeraldsOf(player);
        City target = suitable().stream().filter(city -> isTouched(view.diplomacy().court(city.owner()))).findFirst().orElse(null);
        if (target == null || isAtWar() && spare < 2 * price) {
            return false;
        }
        if (spare < price) {
            return spare + PATIENCE * view.budget(player, faction, map).income() >= price;
        }
        act(match.parley(Parley.GIFT, player, target.owner()));
        return false;
    }

    /** Las ciudades-estado por las que se interesa: las que ya le tienen mas ley y, si no, las mas cercanas. */
    private List<City> suitable() {
        return view.cities().stream().filter(city -> view.diplomacy().isWelcome(player, city.owner()))
                .sorted(Comparator.<City>comparingInt(city -> distanceHome(city.tile()) - view.diplomacy().court(city.owner()).favor(player) / 4).thenComparingInt(City::tile))
                .limit(SUITS).toList();
    }

    /** Si un regalo cunde: aun lo agradece bien, y falta para ser su amigo o para protegerla sin que otro ande muy por delante. */
    private boolean isTouched(Court court) {
        int favor = court.favor(player);
        int leader = court.patron() >= 0 && court.patron() != player ? court.favor(court.patron()) : Court.PATRON;
        int goal = leader - favor > HOPELESS ? Court.FRIEND : Math.max(leader, Court.PATRON);
        return court.thanks(player) >= Court.GIFT / 2 && favor < goal + Court.GIFT / 2;
    }

    /** Si le sobran habitantes para las casillas que tiene. */
    private boolean isCrowded(City city) {
        return city.worked(map, view.nation(player, faction)).size() < city.population();
    }

    // --- Acciones ---

    private void act(GameState next) {
        act(match.with(next));
    }

    private void act(Match next) {
        act(new Match.Roaming(next, List.of()));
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

    // --- Diplomacia ---

    private Envoy envoy() {
        return new Envoy(view, match.race(player), match.board().setup(), player, map, ambition, skill);
    }

    static Haggler haggler(Match match, int player, int rival) {
        Bot bot = new Bot(match, player, match.board().setup().rivals());
        return new Haggler(match, bot.envoy(), player, rival);
    }

    /** Dice que si o que no a quien le haya ofrecido la paz o un trato. */
    private void reply() {
        for (Relation relation : view.diplomacy().relations()) {
            if (!relation.involves(player)) {
                continue;
            }
            int rival = relation.other(player);
            if (CityState.is(rival)) {
                continue; // con las ciudades-estado se habla de otra manera
            }
            Deal offer = relation.trade().offer();
            if (offer != null && offer.to() == player) {
                act(match.parley(match.appraise(offer) >= 0 ? Parley.ACCEPT_DEAL : Parley.REFUSE_DEAL, player, rival));
                relation = view.diplomacy().between(player, rival);
            }
            if (!relation.war()) {
                act(match.parley(envoy().welcomes(rival) ? Parley.OPEN_BORDERS : Parley.CLOSE_BORDERS, player, rival));
            } else if (relation.isAsking(rival)) {
                act(match.parley(envoy().wantsPeace(rival, false) ? Parley.OFFER_PEACE : Parley.REFUSE_PEACE, player, rival));
            }
        }
    }

    /** Habla con los demas antes de mover a nadie: contesta, pide la paz si le hace falta y, si le conviene, declara una guerra. */
    private void parley() {
        if (!view.diplomacy().hasTalks()) {
            return;
        }
        reply();
        Envoy envoy = envoy();
        for (Relation relation : view.diplomacy().relations()) {
            if (relation.involves(player) && !CityState.is(relation.other(player)) && match.state().isAlive(relation.other(player))) {
                int rival = relation.other(player);
                if (relation.bond() != null && envoy.betrays(rival)) {
                    act(match.parley(Parley.PART, player, rival));
                } else if (relation.war() && view.diplomacy().peaceProblem(player, rival, view.turn()) == null && envoy.wantsPeace(rival, true)) {
                    act(match.parley(Parley.OFFER_PEACE, player, rival));
                } else if (!relation.war() && envoy.loathes(rival)) {
                    act(match.parley(Parley.DENOUNCE, player, rival));
                }
            }
        }
        for (Deal deal : new Broker(match, envoy(), player, ambition).deals()) {
            act(match.offer(deal));
        }
        for (int prey : envoy().prey(healthy(own(unit -> !unit.type().isCivilian() && !unit.type().isScout())))) {
            // Si acaba de denunciarlo, le toca esperar.
            act(match.parley(envoy.warns(prey) ? Parley.DENOUNCE : Parley.DECLARE_WAR, player, prey));
        }
    }

    // --- Lo que tiene ---

    private List<Unit> own(Predicate<Unit> kind) {
        return view.units().stream().filter(unit -> unit.owner() == player && kind.test(unit)).toList();
    }

    private List<City> cities() {
        return view.cities().stream().filter(city -> city.owner() == player).toList();
    }

    private Steward steward() {
        return new Steward(view, player, faction, map, ambition, skill, crossing != null ? General.FLEET : 0, stranded.size(), recruiting ? General.LANDING_FORCE : 0);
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
        return view.units().stream().anyMatch(unit -> view.atWar(unit.owner(), player) && !unit.type().isCivilian()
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

    /** La playa libre mas cercana desde la que atacar la ciudad a la que se va, o {@code null}. */
    private Landfall beach(Routes routes) {
        if (crossing == null) {
            return null;
        }
        Landfall free = nearest(routes, land -> General.isBeach(crossing.steps(), land));
        // Con todas ocupadas, hasta la mas cercana de las que hay que tomar al asalto.
        return free != null ? free : nearest(routes, land -> General.isBeach(crossing.steps(), land), land -> view.unitAt(land) == null || view.unitAt(land).owner() != player);
    }

    /** La costa desde la que ir a predicar a la ciudad que antes se convierta, contando el viaje, o {@code null}. */
    private Landfall mission(Routes routes) {
        int flock = flock();
        Landfall best = null;
        double least = Double.POSITIVE_INFINITY;
        for (City city : view.cities()) {
            if (city.owner() != player && isHeathen(city)) {
                Landfall landfall = nearest(routes, Set.copyOf(ring(city.tile(), 1, PARISH))::contains);
                double toil = landfall == null ? 0 : SERMON_TOIL * sermons(city) + (double) routes.cost(landfall.from()) / UnitType.BOAT.movement + (city.owner() == flock ? 0 : STRAY);
                if (landfall != null && toil < least) {
                    best = landfall;
                    least = toil;
                }
            }
        }
        return best;
    }

    /** Los sermones que hacen falta para que una ciudad siga la fe propia. */
    private int sermons(City city) {
        return Math.ceilDiv(city.population() / 2 + 1 - city.faith().of(player), city.sermon(player, view.isGuarded(city, player)));
    }

    /** El pueblo que antes se convertiria, o -1: mejor terminar con uno que empezar con todos. */
    private int flock() {
        return IntStream.range(0, Barbarians.OWNER).filter(rival -> rival != player && view.cities().stream().anyMatch(city -> city.owner() == rival && isHeathen(city)))
                .boxed().min(Comparator.<Integer>comparingDouble(this::resistance).thenComparingInt(rival -> rival)).orElse(-1);
    }

    /** Lo que cuesta que un pueblo siga la fe propia: los sermones de sus ciudades mas faciles, hasta tener mas de la mitad, y el viaje. */
    private double resistance(int rival) {
        List<City> all = view.cities().stream().filter(city -> city.owner() == rival).toList();
        long missing = all.size() / 2 + 1 - all.stream().filter(city -> city.religion() == player).count();
        int trip = all.stream().mapToInt(city -> distanceHome(city.tile())).min().orElse(0);
        return SERMON_TOIL * all.stream().filter(city -> city.religion() != player).mapToInt(this::sermons).sorted().limit(missing).sum()
                + (double) trip / UnitType.BOAT.movement;
    }

    /** El desembarco mas corto en una casilla libre de las que valen, o {@code null}. */
    private Landfall nearest(Routes routes, IntPredicate wanted) {
        return nearest(routes, wanted, land -> !view.isTaken(land, player));
    }

    private Landfall nearest(Routes routes, IntPredicate wanted, IntPredicate open) {
        Landfall best = null;
        int least = Integer.MAX_VALUE;
        for (int land = 0; land < grid.tileCount(); land++) {
            if (map.tile(land).isPassable() && wanted.test(land) && open.test(land)) {
                int water = quay(land, routes);
                int cost = water < 0 ? Integer.MAX_VALUE : routes.cost(water) + (isDangerous(land) ? HOSTILE_SHORE : 0);
                if (cost < least) {
                    best = new Landfall(water, land);
                    least = cost;
                }
            }
        }
        return best;
    }

    /** A donde llevaria una barca a una unidad, o {@code null}. */
    private Landfall destination(Unit passenger, Routes voyage) {
        return switch (passenger.type()) {
            case SETTLER -> shore(voyage);
            case CLERIC -> mission(voyage);
            case BUILDER -> null;
            default -> beach(voyage);
        };
    }

    /** Lleva a quien va a bordo a donde haga falta y lo deja en tierra. */
    private void ferry(Unit boat) {
        Routes routes = routes(boat);
        if (crossing != null && crossing.stage() == General.Stage.MUSTER && !boat.cargo().type().isCivilian()) {
            // Quien va llegando espera cerca de casa, donde no corra peligro ni tape los muelles.
            if (distanceHome(boat.tile()) > General.HARBOUR || isDangerous(boat.tile()) || isMoored(boat.tile())) {
                cities().stream().flatMap(city -> grid.within(city.tile(), General.HARBOUR).stream())
                        .filter(tile -> routes.reaches(tile) && view.unitAt(tile) == null && !isDangerous(tile) && !isMoored(tile))
                        .min(Comparator.<Integer>comparingInt(routes::cost)).ifPresent(tile -> advance(boat, routes.to(tile)));
            }
            return;
        }
        Landfall landfall = destination(boat.cargo(), routes);
        if (landfall == null) {
            landfall = homeShore(routes);
        } else if (boat.cargo().type() == UnitType.SETTLER) {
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

    /** Si desde ese agua se sube y se baja a tierra. */
    private boolean isMoored(int water) {
        return IntStream.range(0, HexGrid.DIRECTIONS).map(d -> grid.neighbor(water, d)).anyMatch(nb -> nb >= 0 && map.tile(nb).isPassable());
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

    /** Quien tiene que cruzar el mar sube a una barca, o la espera en una orilla a la que pueda ir a buscarlo. */
    private void embark(Unit passenger, Routes routes) {
        var reachable = view.reachable(passenger, map, faction);
        Set<Integer> quays = new HashSet<>();
        boolean waits = false;
        for (Unit boat : emptyBoats()) {
            Voyage voyage = voyage(boat);
            if (isWorthwhile(passenger, voyage)) {
                if (reachable.containsKey(boat.tile())) {
                    act(match.march(passenger.id(), boat.tile(), player));
                    return;
                }
                if (voyage.quays().contains(passenger.tile())) {
                    waits = true;
                }
                voyage.quays().stream().filter(routes::reaches).forEach(quays::add);
            }
        }
        if (waits) {
            return;
        }
        if (quays.isEmpty()) {
            stepAside(passenger);
        } else {
            goTo(passenger, quays);
        }
    }

    /**
     * A donde llega una barca vacia. Se calcula una vez mientras la barca no cambie.
     *
     * @param quays casillas de tierra en las que puede recoger a alguien
     * @param leads si tiene a donde llevar a cada clase de unidad; se va rellenando
     */
    private record Voyage(Routes routes, Set<Integer> quays, Map<UnitType, Boolean> leads) {
    }

    private Voyage voyage(Unit boat) {
        return voyages.computeIfAbsent(boat, key -> {
            Routes routes = routes(boat);
            Set<Integer> quays = IntStream.range(0, grid.tileCount()).filter(tile -> map.tile(tile).isPassable() && quay(tile, routes) >= 0)
                    .boxed().collect(Collectors.toCollection(LinkedHashSet::new));
            return new Voyage(routes, quays, new EnumMap<>(UnitType.class));
        });
    }

    /** Si la barca tiene a donde llevar a esa unidad. Para los colonos cambia segun se reparten los sitios. */
    private boolean isWorthwhile(Unit passenger, Voyage voyage) {
        return passenger.type() == UnitType.SETTLER ? destination(passenger, voyage.routes()) != null
                : voyage.leads().computeIfAbsent(passenger.type(), type -> destination(passenger, voyage.routes()) != null);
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

    /** Las barcas vacias van a buscar a quienes las esperen, cada una al suyo: antes a los colonos. */
    private void fetch() {
        List<Unit> free = new ArrayList<>();
        for (Unit boat : emptyBoats()) {
            if (!flee(boat)) {
                free.add(boat);
            }
        }
        List<Unit> waiting = new ArrayList<>(own(unit -> unit.type() == UnitType.SETTLER && site(routes(unit), Homestead.MODEST) < 0));
        List<Unit> preachers = own(unit -> stranded.contains(unit.id()));
        if (ambition == Ambition.FAITH) {
            waiting.addAll(preachers); // predicar es lo suyo: la tropa, en las barcas que sobren
        }
        own(this::isBound).stream().limit(General.LANDING_FORCE).forEach(waiting::add);
        if (ambition != Ambition.FAITH) {
            waiting.addAll(preachers);
        }
        for (Unit passenger : waiting) {
            free.stream().filter(boat -> voyage(boat).quays().contains(passenger.tile()) && isWorthwhile(passenger, voyage(boat)))
                    .min(Comparator.comparingInt(boat -> voyage(boat).routes().cost(quay(passenger.tile(), voyage(boat).routes()))))
                    .ifPresent(boat -> {
                        free.remove(boat);
                        for (int distance = 1; distance <= General.HARBOUR && !goTo(boat, grid.within(passenger.tile(), distance)); distance++) {
                            // El muelle esta ocupado: espera lo mas cerca que pueda.
                        }
                        if (view.unit(boat.id()).order() == Order.NONE) {
                            act(match.state().order(boat.id(), Order.SKIP, player)); // que no se vaya a explorar
                        }
                    });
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
        boolean worked = city.worked(map, view.nation(player, faction)).contains(tile);
        Improvement ruined = city.improvementAt(tile);
        return (resource.strategic && view.sources(player, resource, map) == 0 ? 8 : resource != Resource.NONE ? 3 : 0)
                + (worked ? 4 : 0) + (ruined != null ? 3 : 0) + view.food(tile, map, faction) * 0.5 + view.production(tile, map) * 0.5;
    }

    /** Un allay va con las tropas, antes con las heridas, sin ponerse al alcance de la mano de nadie. */
    private void tend(Unit allay) {
        List<Unit> troops = own(unit -> unit.type().isTroop());
        Set<Integer> spots = new HashSet<>(view.reachable(allay, map, faction).keySet());
        spots.removeIf(tile -> view.unitAt(tile) != null);
        spots.add(allay.tile());
        int best = spots.stream().filter(tile -> view.units().stream().noneMatch(unit -> view.atWar(unit.owner(), player)
                        && !unit.type().isCivilian() && grid.distance(unit.tile(), tile) <= 1))
                .max(Comparator.<Integer>comparingDouble(tile -> comfort(tile, troops)).thenComparingInt(tile -> tile == allay.tile() ? 1 : 0)
                        .thenComparingInt(tile -> -tile)).orElse(allay.tile());
        if (comfort(best, troops) > 0) {
            if (best != allay.tile()) {
                act(match.march(allay.id(), best, player));
            }
        } else {
            troops.stream().min(Comparator.<Unit>comparingInt(unit -> grid.distance(unit.tile(), allay.tile())).thenComparingInt(Unit::id))
                    .ifPresent(unit -> goTo(allay, ring(unit.tile(), 1, 1)));
        }
    }

    /** Cuanto alivio da un allay desde una casilla. */
    private double comfort(int tile, List<Unit> troops) {
        return troops.stream().filter(unit -> grid.distance(unit.tile(), tile) == 1)
                .mapToDouble(unit -> 1 + WOUND * (Unit.MAX_HEALTH - unit.health())).sum();
    }

    // --- Saqueos ---

    /** Quien le saca provecho, por su oficio o por su faccion, saquea lo que tenga a su alcance y sin vigilar. @return si ha ido a algo */
    private boolean raid(Unit thief) {
        if (thief.type().trait != UnitType.Trait.THIEF && faction.spoils() == 0 || !isAtWar()) {
            return false;
        }
        var reachable = view.reachable(thief, map, faction);
        Set<Integer> spots = new HashSet<>(reachable.keySet());
        spots.add(thief.tile());
        int prey = spots.stream().filter(tile -> {
            City land = view.territoryOf(tile);
            Improvement loot = land == null || !view.atWar(land.owner(), player) ? null : land.improvementAt(tile);
            return loot != null && !loot.pillaged() && !isDangerous(tile) && (tile == thief.tile() || view.unitAt(tile) == null)
                    && (tile == thief.tile() ? thief.movesLeft() : reachable.get(tile).movesLeft()) > 0;
        }).min(Comparator.<Integer>comparingInt(tile -> grid.distance(tile, thief.tile())).thenComparingInt(tile -> tile)).orElse(-1);
        if (prey < 0) {
            return false;
        }
        if (prey != thief.tile()) {
            act(match.march(thief.id(), prey, player));
        }
        act(match.state().work(thief.id(), player, match.board().setup(), map));
        return true;
    }

    // --- Uniones ---

    /** Quien ya no tiene nada que descubrir busca a alguien con quien formar una montura. */
    private void pair(Unit scout) {
        UnitType rider = Fusion.rider(scout.type());
        if (rider == null || !view.research(player).has(Fusion.RIDING)) {
            return;
        }
        List<Unit> riders = own(unit -> unit.type() == rider && !unit.herd() && grid.distance(unit.tile(), scout.tile()) <= COURTSHIP);
        if (!riders.isEmpty()) {
            goTo(scout, riders.stream().flatMap(unit -> ring(unit.tile(), 1, 1).stream()).collect(Collectors.toSet()));
            Unit arrived = view.unit(scout.id());
            join(arrived, fusion -> true);
        }
    }

    /** Une una unidad a la primera vecina que valga. @return si ha encontrado con quien */
    private boolean join(Unit unit, Predicate<Fusion> wanted) {
        return view.fusions(unit, map).stream().filter(fusion -> fusion.missing() == null && wanted.test(fusion))
                .min(Comparator.comparingInt(fusion -> fusion.partner().id()))
                .map(fusion -> record(new Deed(match, match.merge(unit.id(), fusion.partner().id(), player)))).orElse(false);
    }

    /** Una tropa que no cabe en un asedio se une a otra, si hay al lado una con la que pegue. */
    private void huddle(Unit unit, int city) {
        Unit now = view.unit(unit.id());
        int range = unit.type().range;
        if (now != null && now.movesLeft() > 0 && grid.distance(now.tile(), city) > range && grid.distance(now.tile(), city) <= General.CAMP_FAR
                && ring(city, range, range).stream().noneMatch(tile -> view.unitAt(tile) == null && view.canEnter(now, tile, map))) {
            join(now, fusion -> !guards.contains(fusion.partner().id()));
        }
    }

    // --- Clerigos ---

    /**
     * Va a predicar a la ciudad que menos cueste convertir, antes a las propias, y no huye mientras tenga adonde ir: junto
     * a una ciudad ajena siempre hay peligro.
     */
    private void preach(Unit cleric) {
        Routes routes = routes(cleric);
        int flock = flock();
        int best = -1;
        double bestScore = Double.NEGATIVE_INFINITY;
        for (City city : view.cities()) {
            if (!isHeathen(city)) {
                continue;
            }
            int sermons = sermons(city);
            for (int tile : grid.within(city.tile(), Faith.EARSHOT)) {
                if (routes.reaches(tile) && (view.unitAt(tile) == null || tile == cleric.tile())) {
                    double score = (city.owner() == player ? 10 : city.owner() == flock ? FOCUS : 0) - sermons - 2.0 * routes.cost(tile) / cleric.type().movement;
                    if (score > bestScore) {
                        best = tile;
                        bestScore = score;
                    }
                }
            }
        }
        if (best < 0) {
            if (!flee(cleric)) {
                stranded.add(cleric.id());
                embark(cleric, routes);
            }
            return;
        }
        if (best != cleric.tile()) {
            advance(cleric, routes.to(best));
        }
        Unit arrived = view.unit(cleric.id());
        City audience = arrived == null ? null : view.audience(arrived, map);
        if (audience != null && isHeathen(audience)) {
            act(match.state().work(cleric.id(), player, match.board().setup(), map));
        }
    }

    /**
     * Si merece un sermon: las propias que siguen otra fe y, si es lo que ambiciona, las de los pueblos que aun no siguen
     * la suya. A los demas basta con la mitad de sus ciudades.
     */
    private boolean isHeathen(City city) {
        return city.religion() != player && (city.owner() == player || ambition == Ambition.FAITH && (CityState.is(city.owner())
                ? view.diplomacy().court(city.owner()).errand() != null && view.diplomacy().court(city.owner()).errand().kind() == Errand.Kind.FAITH
                : view.turn() > skill.truce && view.religionOf(city.owner()) != player));
    }

    // --- Tropas ---

    /**
     * Ataca mientras compense.
     *
     * @param sieges casillas de las ciudades que se quieren tomar
     * @param afield si se ataca a cualquiera; si no, solo a quien se meta donde no debe
     */
    private void fight(Set<Integer> sieges, boolean afield) {
        while (true) {
            Strike best = null;
            double bestScore = 0;
            for (Unit fighter : own(u -> (!u.type().isCivilian() || u.cargo() != null && u.cargo().type().isTroop()) && u.movesLeft() > 0)) {
                boolean aboard = fighter.cargo() != null;
                Unit unit = aboard ? fighter.cargo() : fighter;
                boolean based = unit.type().isAircraft();
                if (based && isWounded(unit)) {
                    continue; // que se reponga en su nido
                }
                int reach = based ? unit.type().range : aboard ? fighter.movesLeft() + 1 : unit.type().movement + unit.type().range;
                boolean raiding = afield || based && isAtWar(); // no le hace falta que nadie salga de casa
                for (Unit rival : view.units()) {
                    if ((view.atWar(rival.owner(), player) || isMissionary(rival)) && view.cityAt(rival.tile()) == null
                            && grid.distance(unit.tile(), rival.tile()) <= reach && (raiding && !unit.type().isScout() || isIntruder(unit, rival)
                            || rival.owner() == Barbarians.OWNER && !unit.type().isScout())) {
                        Strike strike = match.strike(fighter.id(), rival.tile(), player);
                        double score = strike == null ? 0 : merit(strike, unit, rival, raiding || rival.owner() == Barbarians.OWNER ? BOLD : CAREFUL);
                        if (score > bestScore) {
                            best = strike;
                            bestScore = score;
                        }
                    }
                }
                for (City city : view.cities()) {
                    if (view.atWar(city.owner(), player) && grid.distance(unit.tile(), city.tile()) <= reach && (raiding || !based)) {
                        Strike strike = match.strike(fighter.id(), city.tile(), player);
                        double score = strike == null ? 0 : merit(strike, unit, sieges.contains(city.tile()));
                        if (score > bestScore) {
                            best = strike;
                            bestScore = score;
                        }
                    }
                }
            }
            if (best == null || !record(new Deed(match, match.attack(best.attacker(), best.target(), player), best, List.of(), Table.OBSERVER))) {
                return;
            }
        }
    }

    /** Las ciudades y los cuarteles disparan: antes a quien puedan rematar y, si no, a quien mas dano le hagan. */
    private void shoot() {
        for (City city : cities()) {
            Strike shot;
            do {
                shot = view.volleys(view.cityAt(city.tile()), match.board().setup(), map).values().stream().filter(this::isWorthShooting)
                        .max(Comparator.<Strike>comparingInt(strike -> strike.targetFalls() ? 1000 + view.unitAt(strike.target()).type().strength : strike.dealt())
                                .thenComparingInt(Strike::target)).orElse(null);
            } while (shot != null && record(new Deed(match, match.fire(city.tile(), shot.target(), player), shot, List.of(), Table.OBSERVER)));
        }
    }

    /** Si quien esta a tiro es un enemigo y no alguien que va de paso. */
    private boolean isWorthShooting(Strike shot) {
        Unit rival = view.unitAt(shot.target());
        City land = view.territoryOf(rival.tile());
        return rival.owner() == Barbarians.OWNER || !rival.type().isScout() && (land != null && land.owner() == player || isAtWar());
    }

    /** Quien pisa las tierras propias, quien se planta al lado de una tropa y los civiles, que se dejan capturar. */
    private boolean isIntruder(Unit unit, Unit rival) {
        City land = view.territoryOf(rival.tile());
        return land != null && land.owner() == player || rival.type().isCivilian() && rival.type() != UnitType.CLERIC
                || !unit.type().isScout() && grid.distance(unit.tile(), rival.tile()) <= 1;
    }

    /** Si es un clerigo ajeno en tierra propia: a esos se los echa hasta en tiempo de paz. */
    private boolean isMissionary(Unit rival) {
        City land = rival.type() == UnitType.CLERIC && rival.owner() != player ? view.territoryOf(rival.tile()) : null;
        return land != null && land.owner() == player;
    }

    /** Lo que se gana con un ataque a otra unidad frente a lo que cuesta; si no es positivo, no compensa. */
    private double merit(Strike strike, Unit unit, Unit rival, double caution) {
        if (rival.type().isScout() && !strike.targetFalls() && strike.dealt() < NUISANCE) {
            return 0;
        }
        if (rival.type() == UnitType.CLERIC && strike.pushedTo() >= 0 && !isIntruder(unit, rival)) {
            return 0; // que predique lejos de aqui
        }
        double gain = strike.captured() ? 60 : strike.targetFalls() ? 50 + rival.type().strength : strike.dealt();
        double loss = strike.attackerFalls() ? 100 : strike.taken() * (unit.health() - strike.taken() < WOUNDED / 2 ? 1.6 : caution);
        City left = view.cityAt(unit.tile());
        boolean exposed = left != null && (strike.advances() || strike.from() != unit.tile());
        return gain - loss - (exposed ? 25 : 0) + strike.splash() + (strike.pushedTo() >= 0 ? SHOVE : 0)
                + switch (unit.type().trait) {
                    case VENOM -> !strike.targetFalls() && rival.poison() == 0 ? SICKNESS : 0;
                    case LEVITATION -> !strike.targetFalls() && !rival.adrift() && rival.type().movement > 1 ? FLOATING : 0;
                    case LEECH -> Math.min(strike.dealt() / GameState.LEECHED, Unit.MAX_HEALTH - unit.health());
                    default -> 0;
                };
    }

    /** Lo mismo contra una ciudad: tomarla siempre compensa, y desgastarla, solo si se ha decidido asediarla. */
    private static double merit(Strike strike, Unit unit, boolean siege) {
        if (strike.captured()) {
            return 500;
        }
        if (!siege) {
            return strike.taken() == 0 ? strike.dealt() / 2.0 : 0; // desde lejos no cuesta nada
        }
        // Antes los que no reciben respuesta, y al final los mas castigados.
        return strike.attackerFalls() ? unit.type().isAircraft() ? 0 : 1 : strike.taken() == 0 ? 200 + strike.dealt() : 100 + strike.dealt() + unit.health() / 10.0;
    }

    /** Unas tropas y lo que van a hacer juntas. @param campaign {@code null} si nada */
    private record Front(General.Campaign campaign, List<Unit> troops) {
        boolean isAway() {
            return campaign != null && campaign.stage() != General.Stage.MUSTER;
        }

        /** La ciudad que se asalta, o {@code null}. */
        City siege() {
            return campaign != null && campaign.stage() == General.Stage.STORM ? campaign.target() : null;
        }
    }

    /** Reparte las tropas entre las ciudades que hay que cubrir y, con las que sobran, hace la guerra. */
    private void wage() {
        List<Unit> free = new ArrayList<>(own(unit -> !unit.type().isCivilian() && !unit.type().isScout()));
        garrison(free);
        List<Unit> based = free.stream().filter(unit -> unit.type().isAircraft()).toList();
        free.removeAll(based);
        free.sort(Comparator.comparing(unit -> unit.type().isRanged()));
        List<Front> fronts = fronts(free);
        Set<Integer> sieges = new HashSet<>();
        for (Front front : fronts) {
            City siege = front.siege();
            if (siege != null) {
                sieges.add(siege.tile());
                // Quienes tienen que pegarse a la ciudad, antes de que les tapen el paso quienes disparan.
                front.troops().stream().filter(unit -> !unit.type().isRanged()).forEach(unit -> close(unit, siege.tile()));
            }
        }
        boolean away = fronts.stream().anyMatch(Front::isAway);
        fight(sieges, away);
        fronts.forEach(this::deploy);
        fight(sieges, away);
        based.forEach(this::rebase);
        for (Unit unit : free) {
            Unit now = view.unit(unit.id());
            if (now == null || raid(now)) {
                continue;
            }
            Task loot = view.task(now, map, faction);
            if (loot != null && loot.action() == Task.Action.PILLAGE && loot.problem() == null) {
                act(match.state().work(now.id(), player, match.board().setup(), map));
            }
        }
    }

    /** Lleva a un dragon o un wither que no haya encontrado a quien atacar al nido mas cercano a las ciudades de los demas. */
    private void rebase(Unit unit) {
        Unit now = view.unit(unit.id());
        if (now == null || now.movesLeft() <= 0 || isWounded(now) || !isAtWar()) {
            return;
        }
        ToIntFunction<Integer> gap = tile -> view.cities().stream().filter(city -> view.atWar(city.owner(), player))
                .mapToInt(city -> grid.distance(tile, city.tile())).min().orElse(0);
        int here = gap.applyAsInt(now.tile());
        // Al lado del enemigo no pinta nada: basta con tenerlo a tiro.
        view.reachable(now, map, faction).keySet().stream().filter(tile -> here > now.type().range && gap.applyAsInt(tile) < here)
                .min(Comparator.<Integer>comparingInt(gap).thenComparingInt(tile -> tile))
                .ifPresent(tile -> act(match.march(now.id(), tile, player)));
    }

    /** Un frente por cada ciudad a la que se puede ir a pie, empezando por la mejor, y si no hay ninguna, al otro lado del mar. */
    private List<Front> fronts(List<Unit> free) {
        List<Front> fronts = new ArrayList<>();
        List<Unit> rest = new ArrayList<>(free);
        if (isAtWar()) {
            General general = new General(view, match.race(player), match.board().setup().players(), player, map);
            Set<Integer> targets = new HashSet<>();
            while (fronts.size() < MOST_FRONTS) {
                General.Campaign next = general.march(healthy(rest), targets);
                if (next == null) {
                    break;
                }
                targets.add(next.target().tile());
                List<Unit> host = general.host(healthy(rest), next);
                fronts.add(new Front(next, host));
                rest.removeAll(host);
            }
            crossing = general.invasion(healthy(rest), own(unit -> unit.cargo() != null && !unit.cargo().type().isCivilian()), targets);
            recruiting = fronts.isEmpty() && (crossing == null || crossing.stage() == General.Stage.MUSTER)
                    && general.invasion(healthy(own(unit -> unit.type().isTroop())), List.of(), targets) != null;
            if (!fronts.isEmpty() && (crossing == null || crossing.stage() == General.Stage.MUSTER)) {
                // Pudiendo ir a pie no se arma una flota: quienes sobran, con el primero.
                crossing = null;
                Front first = fronts.removeFirst();
                fronts.addFirst(new Front(first.campaign(), Stream.concat(first.troops().stream(), rest.stream()).toList()));
                return fronts;
            }
        }
        fronts.add(new Front(crossing, rest));
        return fronts;
    }

    private static List<Unit> healthy(List<Unit> troops) {
        return troops.stream().filter(unit -> !isWounded(unit)).toList();
    }

    /** Lleva a su sitio a las tropas de un frente que aun pueden moverse. */
    private void deploy(Front front) {
        General.Campaign plan = front.campaign();
        for (Unit unit : front.troops()) {
            Unit now = view.unit(unit.id());
            if (now == null || now.movesLeft() <= 0 || isBound(now)) {
                continue;
            }
            if (plan == null || isWounded(now) || plan.isOverseas() && !front.isAway()) {
                if (isWounded(now) || !purge(now)) {
                    rest(now);
                }
            } else if (front.siege() != null && now.struck()) {
                goTo(now, ring(plan.target().tile(), General.CAMP_NEAR, General.CAMP_FAR)); // ya ha golpeado: que ocupe otra su sitio
            } else if (front.siege() != null) {
                close(now, plan.target().tile());
                huddle(now, plan.target().tile());
            } else {
                int back = now.type().isRanged() ? 1 : 0;
                goTo(now, front.isAway() ? ring(plan.target().tile(), General.CAMP_NEAR + back, General.CAMP_FAR)
                        : ring(plan.base().tile(), 0, General.MUSTER));
            }
        }
    }

    /** Va a por un campamento de los barbaros que tenga cerca de casa. @return si hay alguno al que pueda llegar */
    private boolean purge(Unit unit) {
        if (!unit.type().medium.equals(UnitType.Medium.LAND)) {
            return false;
        }
        Camp camp = view.camps().stream().filter(den -> distanceHome(den.tile()) <= Steward.OUTSKIRTS && grid.distance(den.tile(), unit.tile()) <= Steward.OUTSKIRTS)
                .min(Comparator.<Camp>comparingInt(den -> grid.distance(den.tile(), unit.tile())).thenComparingInt(Camp::tile)).orElse(null);
        if (camp == null) {
            return false;
        }
        return goTo(unit, view.unitAt(camp.tile()) == null ? Set.of(camp.tile()) : ring(camp.tile(), 1, unit.type().range));
    }

    /** Si ya va a por ciudades ajenas: esta en guerra con alguien y le ha llegado la hora, o han empezado los demas. */
    private boolean isAtWar() {
        Diplomacy diplomacy = view.diplomacy();
        if (diplomacy.hasTalks() && diplomacy.enemies(player).stream().noneMatch(foe -> !CityState.is(foe) && match.state().isAlive(foe))) {
            return false;
        }
        return diplomacy.footing() == Diplomacy.Footing.PEACE || view.turn() > skill.truce || view.cities().stream().anyMatch(city -> city.owner() == player ? city.health() < City.MAX_HEALTH
                : city.founder() == player);
    }

    /** Se pone a tiro de una ciudad o, si no queda sitio, lo mas cerca que puede. */
    private void close(Unit unit, int city) {
        for (int distance = unit.type().range; distance < grid.distance(unit.tile(), city); distance++) {
            if (goTo(unit, ring(city, distance, distance))) {
                return;
            }
        }
    }

    /** Si es una tropa que tiene que cruzar el mar para llegar a la guerra. */
    private boolean isBound(Unit unit) {
        return crossing != null && !unit.type().isCivilian() && !unit.type().isScout() && !isWounded(unit) && crossing.needsBoat(unit)
                && !guards.contains(unit.id());
    }

    /** Casillas a una distancia de otra comprendida entre dos. */
    private Set<Integer> ring(int center, int near, int far) {
        Set<Integer> tiles = new HashSet<>(grid.within(center, far));
        tiles.removeIf(tile -> grid.distance(center, tile) < near);
        return tiles;
    }

    /** Manda una tropa a cada ciudad expuesta, antes a las amenazadas, y quita de la lista a las que se quedan de guardia. */
    private void garrison(List<Unit> free) {
        Steward steward = steward();
        List<City> posts = new ArrayList<>(cities());
        posts.removeIf(city -> steward.threats(city).isEmpty() && !steward.isBorder(city) && !match.race(player).isCapital(city.tile()));
        posts.sort(Comparator.<City>comparingInt(city -> -steward.threats(city).size()).thenComparingInt(City::tile));
        for (City city : posts) {
            Unit inside = view.unitAt(city.tile());
            if (inside != null && free.removeIf(unit -> unit.id() == inside.id())) {
                guards.add(inside.id());
                continue;
            }
            free.stream().filter(unit -> unit.type().medium == UnitType.Medium.LAND && unit.type() != UnitType.WARDEN)
                    .min(Comparator.<Unit>comparingInt(unit -> grid.distance(unit.tile(), city.tile()) - (unit.type().trait.isDomestic() ? HOMEBODY : 0))
                            .thenComparingInt(Unit::id))
                    .ifPresent(unit -> {
                        free.remove(unit);
                        guards.add(unit.id());
                        goTo(unit, Set.of(city.tile()));
                    });
        }
    }

    /** Espera cerca de una ciudad propia: la mas amenazada o, si no hay ninguna, la mas proxima. */
    private void rest(Unit unit) {
        Steward steward = steward();
        City post = cities().stream().min(Comparator.<City>comparingInt(city -> steward.threats(city).isEmpty() || isWounded(unit) ? 1 : 0)
                .thenComparingInt(city -> grid.distance(unit.tile(), city.tile()))).orElse(null);
        if (post != null && grid.distance(unit.tile(), post.tile()) > 2) {
            goTo(unit, ring(post.tile(), 0, 2));
        }
    }

    /** Va hacia la mas cercana de unas casillas. @return si alguna estaba libre y se puede llegar, o ya estaba en una */
    private boolean goTo(Unit unit, Collection<Integer> goals) {
        if (unit.movesLeft() <= 0 || goals.contains(unit.tile())) {
            return true;
        }
        Routes routes = Routes.of(view, unit, map, faction, SEA_HORIZON);
        int goal = goals.stream().filter(tile -> routes.reaches(tile) && view.unitAt(tile) == null)
                .min(Comparator.<Integer>comparingInt(routes::cost).thenComparingInt(tile -> tile)).orElse(-1);
        if (goal < 0) {
            return false;
        }
        List<Integer> path = routes.to(goal);
        advance(unit, path);
        if (view.unit(unit.id()) == unit) {
            jostle(unit, path, LONGEST_QUEUE);
        }
        if (view.unit(unit.id()) == unit) {
            // Hay cola en el camino: se adelanta por donde pueda.
            view.reachable(unit, map, faction).keySet().stream()
                    .filter(tile -> view.unitAt(tile) == null && grid.distance(tile, goal) < grid.distance(unit.tile(), goal))
                    .min(Comparator.<Integer>comparingInt(tile -> grid.distance(tile, goal)).thenComparingInt(tile -> tile))
                    .ifPresent(tile -> act(match.march(unit.id(), tile, player)));
        }
        return true;
    }

    /**
     * Quien va delante y tapa el paso se adelanta para dejar sitio, aunque sea la guardia de una ciudad: la releva quien
     * viene detras.
     *
     * @param deep cuantos puede haber en la cola
     */
    private void jostle(Unit unit, List<Integer> path, int deep) {
        Unit plug = path.size() < 3 ? null : view.unitAt(path.get(1));
        if (plug == null || plug.owner() != player || plug.movesLeft() <= 0) {
            return;
        }
        List<Integer> rest = path.subList(1, path.size());
        advance(plug, rest);
        if (view.unit(plug.id()) == plug && deep > 1) {
            jostle(plug, rest, deep - 1);
        }
        if (view.unit(plug.id()) != plug) {
            advance(unit, path);
        }
    }

    // --- Ciudades ---

    private void employ(City city, int openSites) {
        Steward.Commission next = steward().commission(city, settlersWanted(city, openSites));
        if (next != null) {
            act(match.state().enqueue(city.tile(), next.project(), next.site(), player, map));
        }
    }
}
