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
        return terrain.water && feature != Feature.SEA_ICE && feature != Feature.VOID;
    }

    /** La misma casilla con la vegetacion despejada, como queda al fundar una ciudad en ella. */
    public Tile cleared() {
        return feature == Feature.GATEWAY ? this : new Tile(terrain, relief, Feature.NONE, resource);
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
}
