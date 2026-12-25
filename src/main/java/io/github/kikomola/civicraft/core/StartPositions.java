package io.github.kikomola.civicraft.core;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

/**
 * Reparte las salidas: lejos unas de otras, con sitio y recursos alrededor y en el terreno de cada faccion. Primero elige cada uno por
 * turno; despues, como los primeros se quedan con el centro y los demas con las orillas, se mueven hasta que el peor parado no puede
 * estar mejor.
 */
public final class StartPositions {
    /** Recursos basicos que se procura dejar cerca de cada salida. */
    static final int START_BONUSES = 2;
    /** Hasta donde se mira cuanta tierra tiene cada uno para crecer. */
    private static final int REACH = 7;
    /** Cuanto vale cada casilla de esas, frente a lo que hay al lado de la capital. */
    private static final double ROOM = 0.5;
    /** Los sitios que se tantea para cada jugador: los mejores para su faccion, con uno de cada zona. */
    private static final int OPTIONS = 24;
    private static final int OPTION_GAP = 2;
    /** Lo que se resiste una faccion a salir fuera de su terreno. */
    private static final int HOMESICKNESS = 8;
    /** Lo que suele sumar salir en terreno propio, entre la casilla y las de al lado. */
    private static final int AT_HOME = 22;
    private static final int ROUNDS = 6;

    private StartPositions() {
    }

    /** Una casilla por jugador, en el mismo orden que {@code players}. */
    public static List<Integer> choose(BoardMap map, List<Faction> players) {
        HexGrid grid = map.grid();
        int[] region = passableRegionSizes(map);
        int largest = 0;
        for (int size : region) {
            largest = Math.max(largest, size);
        }
        // En mapas de islas se aceptan masas pequenas; nunca un islote sin sitio para mover.
        int minRegion = Math.min(largest, 8);

        double idealGap = Math.sqrt((double) grid.tileCount() / players.size());
        List<Integer> chosen = new ArrayList<>();
        for (Faction faction : players) {
            int best = -1;
            double bestScore = Double.NEGATIVE_INFINITY;
            for (int i = 0; i < grid.tileCount(); i++) {
                if (region[i] < minRegion || map.isGateway(i) || chosen.contains(i)) {
                    continue;
                }
                double score = siteScore(map, i, faction);
                for (int other : chosen) {
                    double closeness = 1 - Math.min(1, grid.distance(i, other) / idealGap);
                    score -= 60 * closeness * closeness;
                }
                score += (Noise.hash(map.seed(), i, chosen.size(), 77) >>> 54) / 1024.0;
                if (score > bestScore) {
                    bestScore = score;
                    best = i;
                }
            }
            if (best < 0) {
                throw new IllegalStateException("El mapa no tiene sitio para " + players.size() + " jugadores");
            }
            chosen.add(best);
        }
        return balanced(map, players, chosen, region, minRegion, idealGap);
    }

    /** Mueve las salidas mientras mejore la peor de todas. */
    private static List<Integer> balanced(BoardMap map, List<Faction> players, List<Integer> chosen, int[] region, int minRegion, double idealGap) {
        if (players.size() < 2) {
            return chosen;
        }
        List<Integer> starts = new ArrayList<>(chosen);
        List<List<Integer>> options = players.stream().map(faction -> options(map, faction, region, minRegion)).toList();
        double fairness = fairness(map, players, starts, idealGap);
        for (int round = 0; round < ROUNDS; round++) {
            double before = fairness;
            for (int player = 0; player < starts.size(); player++) {
                int best = starts.get(player);
                for (int option : options.get(player)) {
                    if (starts.contains(option)) {
                        continue;
                    }
                    starts.set(player, option);
                    double now = fairness(map, players, starts, idealGap);
                    if (now > fairness + 1e-9) {
                        fairness = now;
                        best = option;
                    }
                    starts.set(player, best);
                }
            }
            if (fairness == before) {
                break;
            }
        }
        return starts;
    }

    /** Buenos sitios para una faccion, con recursos cerca y repartidos por todo el mapa. */
    private static List<Integer> options(BoardMap map, Faction faction, int[] region, int minRegion) {
        double[] scores = new double[region.length];
        for (int i = 0; i < scores.length; i++) {
            scores[i] = region[i] < minRegion || map.isGateway(i) ? Double.NEGATIVE_INFINITY : siteScore(map, i, faction);
        }
        List<Integer> options = new ArrayList<>();
        for (int i : IntStream.range(0, scores.length).filter(i -> scores[i] > 0 && bonusesNear(map, i) >= START_BONUSES).boxed().sorted(Comparator.comparingDouble(i -> -scores[i])).toList()) {
            if (options.size() == OPTIONS) {
                break;
            }
            if (options.stream().noneMatch(other -> map.grid().distance(i, other) <= OPTION_GAP)) {
                options.add(i);
            }
        }
        return options;
    }

    /** Lo bien que le va a quien peor le va. A igualdad, cuenta un poco lo de los demas. */
    private static double fairness(BoardMap map, List<Faction> players, List<Integer> starts, double idealGap) {
        double worst = Double.POSITIVE_INFINITY;
        double sum = 0;
        for (int player = 0; player < starts.size(); player++) {
            double prospects = prospects(map, players.get(player), starts, player, idealGap);
            worst = Math.min(worst, prospects);
            sum += prospects;
        }
        return worst + 0.05 * sum / starts.size();
    }

    /** Lo que le espera a un jugador en su salida: lo que hay al lado y la tierra que le queda mas cerca que a nadie. */
    private static double prospects(BoardMap map, Faction faction, List<Integer> starts, int player, double idealGap) {
        HexGrid grid = map.grid();
        int home = starts.get(player);
        double score = siteScore(map, home, faction);
        for (int other : starts) {
            double closeness = 1 - Math.min(1, grid.distance(home, other) / idealGap);
            score -= other == home ? 0 : 60 * closeness * closeness;
        }
        // Quien no tiene terreno propio no lo echa de menos: si no, para compensar se llevaria mas tierra que nadie.
        score += faction.hasHomeland() ? HOMESICKNESS * homeland(map.tile(home), faction) : AT_HOME;
        return score + ROOM * room(map, starts, home);
    }

    /** Las casillas transitables que quedan cerca de una salida y mas lejos de todas las demas. */
    static int room(BoardMap map, List<Integer> starts, int home) {
        int room = 0;
        for (int tile : map.grid().within(home, REACH)) {
            if (map.tile(tile).isPassable() && nearest(map.grid(), starts, tile, map.grid().distance(tile, home), home)) {
                room++;
            }
        }
        return room;
    }

    private static boolean nearest(HexGrid grid, List<Integer> starts, int tile, int distance, int home) {
        for (int other : starts) {
            if (other != home && grid.distance(tile, other) < distance) {
                return false;
            }
        }
        return true;
    }

    private static double siteScore(BoardMap map, int index, Faction faction) {
        HexGrid grid = map.grid();
        double score = map.tile(index).relief() == Relief.FLAT ? 1 : 0;
        score += homeland(map.tile(index), faction) * 6;
        for (int d = 0; d < HexGrid.DIRECTIONS; d++) {
            int nb = grid.neighbor(index, d);
            if (nb < 0) {
                continue;
            }
            Tile tile = map.tile(nb);
            score += homeland(tile, faction) * 2;
            score += tile.isPassable() ? 1.5 : 0;
            score += tile.terrain() == Terrain.COAST || tile.terrain() == Terrain.LAKE ? 0.5 : 0;
        }
        return score + 15 * Math.min(START_BONUSES, bonusesNear(map, index));
    }

    /** Recursos basicos a dos casillas o menos: los que tendra al alcance la primera ciudad. */
    static int bonusesNear(BoardMap map, int index) {
        Set<Integer> near = new HashSet<>(Set.of(index));
        for (int ring = 0; ring < 2; ring++) {
            for (int tile : List.copyOf(near)) {
                for (int d = 0; d < HexGrid.DIRECTIONS; d++) {
                    near.add(map.grid().neighbor(tile, d));
                }
            }
            near.remove(-1);
        }
        return (int) near.stream().map(t -> map.tile(t).resource()).filter(r -> r != Resource.NONE && !r.strategic).count();
    }

    private static int homeland(Tile tile, Faction faction) {
        return tile.isPassable() && faction.isHomeland(tile) ? 1 : 0;
    }

    /** Para cada casilla transitable, cuantas casillas se alcanzan andando desde ella. */
    static int[] passableRegionSizes(BoardMap map) {
        HexGrid grid = map.grid();
        int[] sizes = new int[grid.tileCount()];
        boolean[] seen = new boolean[sizes.length];
        for (int i = 0; i < sizes.length; i++) {
            if (seen[i] || !map.tile(i).isPassable()) {
                continue;
            }
            List<Integer> body = new ArrayList<>();
            ArrayDeque<Integer> queue = new ArrayDeque<>(List.of(i));
            seen[i] = true;
            while (!queue.isEmpty()) {
                int t = queue.poll();
                body.add(t);
                for (int d = 0; d < HexGrid.DIRECTIONS; d++) {
                    int nb = grid.neighbor(t, d);
                    if (nb >= 0 && !seen[nb] && map.tile(nb).isPassable()) {
                        seen[nb] = true;
                        queue.add(nb);
                    }
                }
            }
            for (int t : body) {
                sizes[t] = body.size();
            }
        }
        return sizes;
    }
}
