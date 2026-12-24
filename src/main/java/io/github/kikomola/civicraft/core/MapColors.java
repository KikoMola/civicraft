package io.github.kikomola.civicraft.core;

/** Colores de las casillas en los minimapas, con el relieve y la vegetacion aplicados. */
public final class MapColors {
    private MapColors() {
    }

    public static int of(World world, Tile tile) {
        return switch (world) {
            case OVERWORLD -> overworld(tile);
            case NETHER -> nether(tile);
            case END -> end(tile);
        };
    }

    private static int overworld(Tile tile) {
        Terrain terrain = tile.terrain();
        if (tile.relief() == Relief.MOUNTAIN) {
            return terrain == Terrain.SNOW || terrain == Terrain.TUNDRA ? 0xA9B2B8 : 0x7C7A78;
        }
        int ground = switch (terrain) {
            case OCEAN -> 0x2B4C9B;
            case COAST -> 0x4C8FD0;
            case LAKE -> 0x5AA3DC;
            case POLAR_ICE -> 0xE4F1FA;
            case GRASSLAND -> 0x6FA63C;
            case PLAINS -> 0xB9B04C;
            case DESERT -> 0xE3D29A;
            case TUNDRA -> 0x8A8468;
            case SNOW -> 0xF4F8FA;
        };
        int color = switch (tile.feature()) {
            case FOREST -> blend(ground, 0x2F5E2B, 0.55);
            case JUNGLE -> blend(ground, 0x1E7A1E, 0.7);
            case MARSH -> blend(ground, 0x4B6B4A, 0.6);
            case OASIS -> 0x3FB39B;
            case SEA_ICE -> 0xC3DDF0;
            default -> ground;
        };
        return tile.relief() == Relief.HILLS ? blend(color, 0x4A3B22, 0.2) : color;
    }

    private static int nether(Tile tile) {
        Terrain terrain = tile.terrain();
        if (tile.relief() == Relief.MOUNTAIN) {
            return terrain == Terrain.SNOW || terrain == Terrain.TUNDRA ? 0x25232B : 0x3F1D20;
        }
        int ground = switch (terrain) {
            case OCEAN -> 0xC9500F;
            case COAST -> 0xEB8A22;
            case LAKE -> 0xF3A23C;
            case POLAR_ICE -> 0x55555A;
            case GRASSLAND -> 0x9A2A2A;
            case PLAINS -> 0x743C3A;
            case DESERT -> 0x5E4A3A;
            case TUNDRA -> 0x393340;
            case SNOW -> 0x5F5F6B;
        };
        int color = switch (tile.feature()) {
            case FOREST -> blend(ground, 0x178A82, 0.75);
            case JUNGLE -> blend(ground, 0xD0152F, 0.65);
            case MARSH -> blend(ground, 0xD2691E, 0.5);
            case OASIS -> 0xF0D080;
            case SEA_ICE -> 0x6B4A40;
            default -> ground;
        };
        return tile.relief() == Relief.HILLS ? blend(color, 0x140A0A, 0.25) : color;
    }

    private static int end(Tile tile) {
        Terrain terrain = tile.terrain();
        if (tile.relief() == Relief.MOUNTAIN) {
            return terrain == Terrain.SNOW || terrain == Terrain.TUNDRA ? 0x3B2A57 : 0x1C1526;
        }
        int ground = switch (terrain) {
            case OCEAN -> 0x0B0813;
            case COAST, LAKE -> 0x171126;
            case POLAR_ICE -> 0x05040A;
            case GRASSLAND -> 0x8B7A8C;
            case PLAINS -> 0xDDE0A6;
            case DESERT -> 0xEDEBE4;
            case TUNDRA -> 0x5A4A78;
            case SNOW -> 0x9D78D8;
        };
        int color = switch (tile.feature()) {
            case FOREST -> blend(ground, 0x9A5F9C, 0.7);
            case JUNGLE -> blend(ground, 0xD04FC0, 0.7);
            case MARSH -> blend(ground, 0x1E6F6A, 0.6);
            case OASIS -> 0xFFF3C8;
            case GATEWAY -> 0x35E0C0;
            default -> ground;
        };
        return tile.relief() == Relief.HILLS ? blend(color, 0x1A1024, 0.25) : color;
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
