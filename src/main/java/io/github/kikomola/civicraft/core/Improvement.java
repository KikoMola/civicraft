package io.github.kikomola.civicraft.core;

import java.util.Locale;

/**
 * Obra de un constructor en una casilla del territorio de una ciudad.
 *
 * @param pillaged si la ha arrasado un enemigo: no sirve de nada hasta que se repare
 */
public record Improvement(int tile, Kind kind, boolean pillaged) {
    public enum Kind {
        FARM(1, 0),
        MINE(0, 1),
        PASTURE(1, 1),
        /** En el agua: la levanta un constructor desde una barca. */
        PLATFORM(1, 0),
        /** En bosques y selvas, que siguen en pie. */
        SAWMILL(0, 2);

        /** Comida y produccion que anade a la casilla. */
        public final int food;
        public final int production;

        Kind(int food, int production) {
            this.food = food;
            this.production = production;
        }

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** La mejora que admite una casilla, o {@code null}: la de su recurso, aserraderos entre arboles, minas en colinas o granjas en tierra fertil. En el agua, solo los recursos. */
    public static Kind fitting(Tile tile, Faction faction) {
        if (tile.isNavigable()) {
            return tile.resource().improvement;
        }
        if (tile.isPassable() && (tile.feature() == Feature.FOREST || tile.feature() == Feature.JUNGLE)) {
            return Kind.SAWMILL;
        }
        if (!tile.isPassable() || tile.feature() != Feature.NONE) {
            return null;
        }
        if (tile.resource().improvement != null) {
            return tile.resource().improvement;
        }
        if (tile.relief() == Relief.HILLS) {
            return Kind.MINE;
        }
        boolean fertile = tile.terrain() == Terrain.GRASSLAND || tile.terrain() == Terrain.PLAINS;
        return fertile || faction.isHomeland(tile) ? Kind.FARM : null;
    }

    int food() {
        return pillaged ? 0 : kind.food;
    }

    int production() {
        return pillaged ? 0 : kind.production;
    }
}
