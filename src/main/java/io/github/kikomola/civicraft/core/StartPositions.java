package io.github.kikomola.civicraft.core;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Reparte las salidas: lejos unas de otras, con sitio y recursos alrededor y en el terreno de cada faccion. */
public final class StartPositions {
    /** Recursos basicos que se procura dejar cerca de cada salida. */
    static final int START_BONUSES = 2;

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
        return chosen;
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
            score += faction.hasHomeland() ? homeland(tile, faction) * 2 : tile.food();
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
