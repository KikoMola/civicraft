package io.github.kikomola.civicraft.core;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;

/**
 * Genera tableros. El ruido se muestrea sobre la superficie de un cilindro, por lo que el borde este
 * encaja con el oeste sin costura.
 */
public final class MapGenerator {
    /** Lagos: masas de agua de este tamano o menos. */
    private static final int MAX_LAKE_TILES = 5;
    /** Casillas de la isla mas pequena con portal, las de la primera que tiene dos y cada cuantas hay otro mas. */
    private static final int SMALLEST_LINKED = 8;
    private static final int BIG_ISLAND = 25;
    private static final int LAND_PER_GATEWAY = 250;

    private final World world;
    private final MapShape shape;
    private final HexGrid grid;
    private final long seed;
    private final Random random;

    private MapGenerator(World world, MapSize size, MapShape shape, long seed) {
        this.world = world;
        this.shape = shape;
        this.grid = size.grid();
        this.seed = seed;
        this.random = new Random(Noise.mix(seed ^ shape.ordinal() * 31L));
    }

    static BoardMap generate(MapSize size, MapShape shape, long seed) {
        return generate(World.OVERWORLD, size, shape, seed);
    }

    public static BoardMap generate(World world, MapSize size, MapShape shape, long seed) {
        return new MapGenerator(world, size, shape, seed).run();
    }

    private BoardMap run() {
        int n = grid.tileCount();
        boolean[] land = land();
        Terrain[] terrain = new Terrain[n];
        Relief[] relief = new Relief[n];
        Feature[] feature = new Feature[n];
        Arrays.fill(relief, Relief.FLAT);
        Arrays.fill(feature, Feature.NONE);

        classifyWater(land, terrain);
        raiseRelief(land, relief);
        applyClimate(land, terrain, relief, feature);
        if (!world.hasSeas()) {
            for (int i = 0; i < n; i++) {
                feature[i] = terrain[i].water ? Feature.VOID : feature[i];
            }
        }
        if (world.hasGateways()) {
            openGateways(land, relief, feature);
        }

        Tile[] tiles = new Tile[n];
        for (int i = 0; i < n; i++) {
            tiles[i] = new Tile(terrain[i], relief[i], feature[i]);
        }
        return new BoardMap(grid, ResourcePlacer.place(world, grid, tiles, seed), seed, world);
    }

    private boolean isPole(int index) {
        int row = grid.row(index);
        return row == 0 || row == grid.rows() - 1;
    }

    /** Latitud entre -1 (polo norte) y 1 (polo sur). */
    private double latitude(int index) {
        return 2.0 * grid.row(index) / (grid.rows() - 1) - 1;
    }

    /** Longitud entre 0 y 1. */
    private double longitude(int index) {
        int row = grid.row(index);
        return (grid.col(index) + ((row & 1) == 0 ? 0 : 0.5)) / grid.cols();
    }

    private double[] sampleAll(long salt, double tilesPerFeature, int octaves) {
        Noise noise = new Noise(Noise.mix(seed + salt));
        double radius = grid.cols() / (2 * Math.PI) / tilesPerFeature;
        double[] out = new double[grid.tileCount()];
        for (int i = 0; i < out.length; i++) {
            double angle = 2 * Math.PI * longitude(i);
            out[i] = noise.fbm(StrictMath.cos(angle) * radius + 100, grid.row(i) * 0.866 / tilesPerFeature + 0.37,
                    StrictMath.sin(angle) * radius + 100, octaves);
        }
        return out;
    }

    // --- Tierra y agua ---

    private boolean[] land() {
        double scale = shape == MapShape.ARCHIPELAGO ? 3.6 : Math.max(5, grid.cols() / 8.0);
        double[] height = sampleAll(1, scale, 4);
        double[][] blobs = blobs();
        for (int i = 0; i < height.length; i++) {
            double lat = latitude(i);
            double lon = longitude(i);
            double mask = switch (shape) {
                case CONTINENTS, PANGAEA -> 0.75 * (1 - nearestBlob(blobs, lon, lat));
                case INLAND_SEA -> 0.6 * Math.min(1.2, nearestBlob(blobs, lon, lat));
                case ARCHIPELAGO -> 0;
            };
            double polar = Math.max(0, Math.abs(lat) - 0.78) / 0.22;
            height[i] += mask - polar * polar * 1.3;
        }

        int playable = grid.tileCount() - 2 * grid.cols();
        double[] sorted = new double[playable];
        System.arraycopy(height, grid.cols(), sorted, 0, playable);
        Arrays.sort(sorted);
        double seaLevel = sorted[(int) (playable * (1 - shape.landFraction))];

        boolean[] land = new boolean[height.length];
        for (int i = 0; i < land.length; i++) {
            land[i] = !isPole(i) && height[i] > seaLevel;
        }
        return land;
    }

    /** Elipses (longitud, latitud, radio longitud, radio latitud) que dan forma a las masas de tierra. */
    private double[][] blobs() {
        double start = random.nextDouble();
        switch (shape) {
            case PANGAEA -> {
                return new double[][] {{start, 0, 0.30, 0.85}};
            }
            case INLAND_SEA -> {
                return new double[][] {{start, 0, 0.26, 0.62}};
            }
            case CONTINENTS -> {
                int count = grid.cols() >= 78 ? 3 : 2;
                double[][] blobs = new double[count][];
                for (int i = 0; i < count; i++) {
                    double lon = start + (i + (random.nextDouble() - 0.5) * 0.15) / count;
                    double lat = (random.nextDouble() - 0.5) * 0.3;
                    blobs[i] = new double[] {lon, lat, 0.36 / count, 0.8};
                }
                return blobs;
            }
            default -> {
                return new double[0][];
            }
        }
    }

    private static double nearestBlob(double[][] blobs, double lon, double lat) {
        double best = Double.MAX_VALUE;
        for (double[] b : blobs) {
            double dLon = lon - b[0];
            dLon -= Math.rint(dLon);
            double x = dLon / b[2];
            double y = (lat - b[1]) / b[3];
            best = Math.min(best, Math.sqrt(x * x + y * y));
        }
        return best;
    }

    private void classifyWater(boolean[] land, Terrain[] terrain) {
        double[] shelf = sampleAll(2, 4, 2);
        boolean[] seen = new boolean[land.length];
        for (int i = 0; i < land.length; i++) {
            if (isPole(i)) {
                terrain[i] = Terrain.POLAR_ICE;
            } else if (!land[i] && !seen[i]) {
                List<Integer> body = flood(i, land, seen);
                boolean lake = body.size() <= MAX_LAKE_TILES;
                for (int t : body) {
                    terrain[t] = lake ? Terrain.LAKE : Terrain.OCEAN;
                }
            }
        }
        // Plataforma costera: siempre junto a tierra y a veces una casilla mas alla.
        for (int i = 0; i < land.length; i++) {
            if (terrain[i] == Terrain.OCEAN
                    && (touchesLand(i, land) || shelf[i] > 0.08 && secondRingHasLand(i, land))) {
                terrain[i] = Terrain.COAST;
            }
        }
    }

    private List<Integer> flood(int start, boolean[] land, boolean[] seen) {
        List<Integer> body = new ArrayList<>();
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        queue.add(start);
        seen[start] = true;
        while (!queue.isEmpty()) {
            int t = queue.poll();
            body.add(t);
            for (int d = 0; d < HexGrid.DIRECTIONS; d++) {
                int nb = grid.neighbor(t, d);
                if (nb >= 0 && !seen[nb] && !isPole(nb) && land[nb] == land[start]) {
                    seen[nb] = true;
                    queue.add(nb);
                }
            }
        }
        return body;
    }

    private boolean touchesLand(int index, boolean[] land) {
        for (int d = 0; d < HexGrid.DIRECTIONS; d++) {
            int nb = grid.neighbor(index, d);
            if (nb >= 0 && land[nb]) {
                return true;
            }
        }
        return false;
    }

    private boolean secondRingHasLand(int index, boolean[] land) {
        for (int d = 0; d < HexGrid.DIRECTIONS; d++) {
            int nb = grid.neighbor(index, d);
            if (nb >= 0 && touchesLand(nb, land)) {
                return true;
            }
        }
        return false;
    }

    // --- Relieve ---

    private void raiseRelief(boolean[] land, Relief[] relief) {
        double[] ridges = sampleAll(3, 8, 2);
        double[] rolling = sampleAll(4, 3, 2);
        for (int i = 0; i < ridges.length; i++) {
            ridges[i] = -Math.abs(ridges[i]); // las crestas estan donde el ruido cruza el cero
        }
        double mountain = landQuantile(ridges, land, 0.90);
        double hills = landQuantile(rolling, land, 0.70);
        for (int i = 0; i < land.length; i++) {
            if (land[i]) {
                relief[i] = ridges[i] > mountain ? Relief.MOUNTAIN : rolling[i] > hills ? Relief.HILLS : Relief.FLAT;
            }
        }
    }

    private static double landQuantile(double[] values, boolean[] land, double q) {
        double[] only = new double[values.length];
        int n = 0;
        for (int i = 0; i < values.length; i++) {
            if (land[i]) {
                only[n++] = values[i];
            }
        }
        Arrays.sort(only, 0, n);
        return n == 0 ? 0 : only[Math.min(n - 1, (int) (n * q))];
    }

    // --- Clima ---

    private void applyClimate(boolean[] land, Terrain[] terrain, Relief[] relief, Feature[] feature) {
        double[] heat = sampleAll(5, 6, 2);
        double[] moisture = sampleAll(6, 5, 3);
        double dry = landQuantile(moisture, land, 0.42);
        double humid = landQuantile(moisture, land, 0.55);
        double wet = landQuantile(moisture, land, 0.74);

        for (int i = 0; i < land.length; i++) {
            double lat = Math.abs(latitude(i));
            if (!land[i]) {
                if (terrain[i] != Terrain.POLAR_ICE && lat > 0.8 && random.nextDouble() < (lat - 0.8) * 4) {
                    feature[i] = Feature.SEA_ICE;
                }
                continue;
            }
            double temperature = world.hasClimate() ? 1 - lat + heat[i] * 0.35 : 0.56 + heat[i] * 1.3;
            double m = moisture[i];
            if (temperature < 0.2) {
                terrain[i] = Terrain.SNOW;
            } else if (temperature < 0.34) {
                terrain[i] = Terrain.TUNDRA;
            } else if (temperature > 0.5 && m < dry) {
                terrain[i] = Terrain.DESERT;
            } else {
                terrain[i] = m > humid ? Terrain.GRASSLAND : Terrain.PLAINS;
            }
            if (relief[i] != Relief.MOUNTAIN) {
                feature[i] = vegetation(terrain[i], relief[i], temperature, m > wet, m > dry);
            }
        }
        for (int i = 0; i < land.length; i++) {
            if (feature[i] == Feature.OASIS && !surroundedByDesert(i, terrain)) {
                feature[i] = Feature.NONE;
            }
        }
    }

    private Feature vegetation(Terrain terrain, Relief relief, double temperature, boolean wet, boolean moist) {
        double roll = random.nextDouble();
        return switch (terrain) {
            case DESERT -> relief == Relief.FLAT && roll < 0.12 ? Feature.OASIS : Feature.NONE;
            case TUNDRA -> moist && roll < 0.5 ? Feature.FOREST : Feature.NONE;
            case GRASSLAND, PLAINS -> {
                if (temperature > 0.78 && wet) {
                    yield roll < 0.8 ? Feature.JUNGLE : Feature.NONE;
                }
                if (wet && relief == Relief.FLAT && roll < 0.12) {
                    yield Feature.MARSH;
                }
                yield roll < (wet ? 0.6 : moist ? 0.3 : 0.1) ? Feature.FOREST : Feature.NONE;
            }
            default -> Feature.NONE;
        };
    }

    // --- Portales ---

    /** Deja en cada isla en la que quepa alguien al menos un portal, y en las grandes varios bien separados. */
    private void openGateways(boolean[] land, Relief[] relief, Feature[] feature) {
        boolean[] ground = new boolean[land.length];
        for (int i = 0; i < land.length; i++) {
            ground[i] = land[i] && relief[i] != Relief.MOUNTAIN;
        }
        boolean[] seen = new boolean[land.length];
        for (int i = 0; i < land.length; i++) {
            List<Integer> island = ground[i] && !seen[i] ? flood(i, ground, seen) : List.of();
            if (island.size() < SMALLEST_LINKED) {
                continue;
            }
            List<Integer> inner = island.stream().filter(tile -> relief[tile] == Relief.FLAT && IntStream.range(0, HexGrid.DIRECTIONS)
                    .map(d -> grid.neighbor(tile, d)).allMatch(nb -> nb >= 0 && ground[nb])).toList();
            List<Integer> open = new ArrayList<>();
            for (int left = island.size() < BIG_ISLAND ? 1 : 2 + island.size() / LAND_PER_GATEWAY; left > 0; left--) {
                (inner.size() > open.size() ? inner : island).stream().filter(tile -> !open.contains(tile))
                        .max(Comparator.<Integer>comparingInt(tile -> open.stream().mapToInt(other -> grid.distance(other, tile)).min().orElse(0))
                                .thenComparingLong(tile -> Noise.hash(seed, tile, 11, 53))).ifPresent(open::add);
            }
            open.forEach(tile -> feature[tile] = Feature.GATEWAY);
        }
    }

    private boolean surroundedByDesert(int index, Terrain[] terrain) {
        for (int d = 0; d < HexGrid.DIRECTIONS; d++) {
            int nb = grid.neighbor(index, d);
            if (nb < 0 || terrain[nb] != Terrain.DESERT) {
                return false;
            }
        }
        return true;
    }
}
