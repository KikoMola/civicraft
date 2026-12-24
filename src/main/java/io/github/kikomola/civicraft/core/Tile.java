package io.github.kikomola.civicraft.core;

public record Tile(Terrain terrain, Relief relief, Feature feature, Resource resource) {
    public Tile(Terrain terrain, Relief relief, Feature feature) {
        this(terrain, relief, feature, Resource.NONE);
    }

    Tile with(Resource newResource) {
        return new Tile(terrain, relief, feature, newResource);
    }

    public boolean isLand() {
        return !terrain.water && terrain != Terrain.POLAR_ICE;
    }

    /** Transitable por unidades terrestres. */
    public boolean isPassable() {
        return isLand() && relief != Relief.MOUNTAIN;
    }

    /** Agua abierta, por la que pasan los barcos. */
    public boolean isNavigable() {
        return terrain.water && feature != Feature.SEA_ICE;
    }

    /** La misma casilla con la vegetacion despejada, como queda al fundar una ciudad en ella. */
    public Tile cleared() {
        return new Tile(terrain, relief, Feature.NONE, resource);
    }

    public int movementCost() {
        return 1 + (relief == Relief.HILLS ? 1 : 0) + (feature.rough ? 1 : 0);
    }

    /** Comida que da por turno a la ciudad que la trabaja. */
    public int food() {
        return soil() + resource.food;
    }

    /** Comida que da la tierra, sin contar el recurso. */
    int soil() {
        if (relief == Relief.MOUNTAIN || feature == Feature.SEA_ICE) {
            return 0;
        }
        int soil = switch (terrain) {
            case GRASSLAND, LAKE -> 2;
            case PLAINS, TUNDRA, COAST, OCEAN -> 1;
            case DESERT, SNOW, POLAR_ICE -> 0;
        };
        return soil + switch (feature) {
            case OASIS -> 3;
            case JUNGLE, MARSH -> 1;
            default -> 0;
        };
    }

    /** Produccion que da por turno a la ciudad que la trabaja. */
    public int production() {
        return resource.production + (!isPassable() ? 0 : (terrain == Terrain.PLAINS ? 1 : 0)
                + (relief == Relief.HILLS ? 1 : 0) + (feature == Feature.FOREST ? 1 : 0));
    }

    /** Color de minimapa con el relieve y la vegetacion aplicados. */
    public int mapColor() {
        if (relief == Relief.MOUNTAIN) {
            return terrain == Terrain.SNOW || terrain == Terrain.TUNDRA ? 0xA9B2B8 : 0x7C7A78;
        }
        int color = switch (feature) {
            case FOREST -> blend(terrain.color, 0x2F5E2B, 0.55);
            case JUNGLE -> blend(terrain.color, 0x1E7A1E, 0.7);
            case MARSH -> blend(terrain.color, 0x4B6B4A, 0.6);
            case OASIS -> 0x3FB39B;
            case SEA_ICE -> 0xC3DDF0;
            case NONE -> terrain.color;
        };
        return relief == Relief.HILLS ? blend(color, 0x4A3B22, 0.2) : color;
    }

    private static int blend(int a, int b, double t) {
        int out = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int ca = a >> shift & 0xFF;
            int cb = b >> shift & 0xFF;
            out |= (int) Math.round(ca + (cb - ca) * t) << shift;
        }
        return out;
    }
}
