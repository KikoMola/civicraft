package io.github.kikomola.civicraft.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Reparte los recursos sobre un terreno ya generado. Lleva su propio azar: el terreno de una semilla no depende de ellos. */
final class ResourcePlacer {
    /** Casillas de tierra por cada yacimiento de cada recurso estrategico. */
    private static final int LAND_PER_IRON = 40;
    private static final int LAND_PER_RARE = 60;
    /** Lo separados que se intenta dejar los yacimientos de un mismo recurso estrategico. */
    private static final int DEPOSIT_SPACING = 7;
    private static final int LAND_PER_BONUS = 9;
    private static final int SHORE_PER_FISH = 14;
    private static final int COAST_PER_PRISMARINE = 60;

    private final World world;
    private final HexGrid grid;
    private final Tile[] tiles;
    private final Resource[] placed;
    /** Todas las casillas, barajadas. */
    private final int[] order;
    private final long seed;
    private final Random random;

    private ResourcePlacer(World world, HexGrid grid, Tile[] tiles, long seed) {
        this.world = world;
        this.grid = grid;
        this.tiles = tiles;
        this.placed = new Resource[tiles.length];
        this.seed = seed;
        this.random = new Random(Noise.mix(seed + 7));
        this.order = new int[tiles.length];
        for (int i = 0; i < order.length; i++) {
            int j = (int) (random.nextDouble() * (i + 1));
            order[i] = order[j];
            order[j] = i;
        }
        java.util.Arrays.fill(placed, Resource.NONE);
    }

    static Tile[] place(World world, HexGrid grid, Tile[] tiles, long seed) {
        return new ResourcePlacer(world, grid, tiles, seed).run();
    }

    private Tile[] run() {
        int land = 0;
        int shore = 0;
        int coast = 0;
        for (Tile tile : tiles) {
            land += tile.isPassable() ? 1 : 0;
            shore += isFishable(tile) ? 1 : 0;
            coast += isFishable(tile) && tile.terrain() == Terrain.COAST ? 1 : 0;
        }
        deposits(Resource.IRON, Math.max(2, land / LAND_PER_IRON));
        deposits(Resource.SCULK, Math.max(2, land / LAND_PER_RARE));
        deposits(Resource.GHAST_TEARS, Math.max(2, land / LAND_PER_RARE));
        int crops = land / LAND_PER_BONUS;
        int fish = shore / SHORE_PER_FISH;
        for (int tile : order) {
            if (isCrowded(tile)) {
                continue;
            }
            if (isFishable(tiles[tile])) {
                if (fish > 0) {
                    placed[tile] = Resource.FISH;
                    fish--;
                }
            } else if (crops > 0 && tiles[tile].isPassable() && tiles[tile].feature() == Feature.NONE) {
                List<Resource> options = crops(tiles[tile]);
                if (!options.isEmpty()) {
                    placed[tile] = options.get((int) (random.nextDouble() * options.size()));
                    crops--;
                }
            }
        }
        // La ultima: los mapas de partidas anteriores a los barcos conservan todo lo demas en su sitio.
        deposits(Resource.PRISMARINE, Math.max(2, coast / COAST_PER_PRISMARINE));
        Tile[] out = new Tile[tiles.length];
        for (int i = 0; i < out.length; i++) {
            out[i] = tiles[i].with(placed[i] == Resource.PIGS ? livestock(i) : placed[i]);
        }
        return out;
    }

    private static boolean isFishable(Tile tile) {
        return (tile.terrain() == Terrain.COAST || tile.terrain() == Terrain.LAKE) && tile.feature() == Feature.NONE;
    }

    /** Que animales pastan en una casilla. Se decide aparte: los mapas de siempre conservan sus pastos donde estaban. */
    private Resource livestock(int tile) {
        if (world == World.NETHER) {
            return Resource.PIGS; // alli solo hay hoglins
        }
        if (world == World.END) {
            return Resource.COWS; // y aqui, vacas seta
        }
        List<Resource> herds = tiles[tile].relief() == Relief.HILLS ? List.of(Resource.SHEEP, Resource.PIGS)
                : tiles[tile].terrain() == Terrain.GRASSLAND ? List.of(Resource.COWS, Resource.PIGS, Resource.CHICKENS)
                : List.of(Resource.COWS, Resource.SHEEP, Resource.CHICKENS);
        return herds.get(Math.floorMod(Noise.hash(seed, tile, 5, 91), herds.size()));
    }

    private static List<Resource> crops(Tile tile) {
        List<Resource> options = new ArrayList<>();
        switch (tile.terrain()) {
            case GRASSLAND -> {
                options.add(Resource.PIGS);
                if (tile.relief() == Relief.FLAT) {
                    options.add(Resource.WHEAT);
                }
            }
            case PLAINS -> {
                options.add(Resource.PIGS);
                if (tile.relief() == Relief.FLAT) {
                    options.add(Resource.WHEAT);
                    options.add(Resource.PUMPKINS);
                }
            }
            case DESERT -> {
                if (tile.relief() == Relief.FLAT) {
                    options.add(Resource.WHEAT);
                }
            }
            case TUNDRA, SNOW -> {
                if (tile.relief() == Relief.FLAT) {
                    options.add(Resource.PUMPKINS);
                }
            }
            default -> {
            }
        }
        return options;
    }

    /** Coloca yacimientos en su terreno propio, lo mas separados que se pueda; si no hay bastante, donde quepan. */
    private void deposits(Resource resource, int count) {
        for (boolean strict : new boolean[] {true, false}) {
            for (int spacing = DEPOSIT_SPACING; spacing > 1; spacing -= 2) {
                for (int tile : order) {
                    if (count > 0 && !isCrowded(tile) && suits(resource, tile, strict) && isApart(resource, tile, spacing)) {
                        placed[tile] = resource;
                        count--;
                    }
                }
            }
        }
    }

    private boolean suits(Resource resource, int index, boolean strict) {
        Tile tile = tiles[index];
        if (resource == Resource.PRISMARINE) {
            return isFishable(tile) && tile.terrain() == Terrain.COAST;
        }
        if (!tile.isPassable() || tile.feature() != Feature.NONE) {
            return false;
        }
        return !strict || switch (resource) {
            case IRON -> tile.relief() == Relief.HILLS;
            case SCULK -> touchesMountain(index); // sale de las profundidades
            // Grietas del Nether, en tierras yermas.
            default -> tile.relief() == Relief.FLAT && (tile.terrain() == Terrain.DESERT
                    || tile.terrain() == Terrain.TUNDRA || tile.terrain() == Terrain.SNOW);
        };
    }

    private boolean touchesMountain(int index) {
        for (int d = 0; d < HexGrid.DIRECTIONS; d++) {
            int nb = grid.neighbor(index, d);
            if (nb >= 0 && tiles[nb].relief() == Relief.MOUNTAIN) {
                return true;
            }
        }
        return false;
    }

    /** Si la casilla o alguna vecina ya tiene un recurso. */
    private boolean isCrowded(int index) {
        if (placed[index] != Resource.NONE) {
            return true;
        }
        for (int d = 0; d < HexGrid.DIRECTIONS; d++) {
            int nb = grid.neighbor(index, d);
            if (nb >= 0 && placed[nb] != Resource.NONE) {
                return true;
            }
        }
        return false;
    }

    private boolean isApart(Resource resource, int index, int spacing) {
        for (int i = 0; i < placed.length; i++) {
            if (placed[i] == resource && grid.distance(i, index) < spacing) {
                return false;
            }
        }
        return true;
    }
}
