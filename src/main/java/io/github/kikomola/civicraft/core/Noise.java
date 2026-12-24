package io.github.kikomola.civicraft.core;

/**
 * Ruido de gradiente 3D determinista. Solo usa aritmetica basica y StrictMath, para que cliente y
 * servidor calculen el mismo mapa aunque corran en maquinas distintas.
 */
final class Noise {
    private final long seed;

    Noise(long seed) {
        this.seed = seed;
    }

    static long mix(long h) {
        h ^= h >>> 33;
        h *= 0xff51afd7ed558ccdL;
        h ^= h >>> 33;
        h *= 0xc4ceb9fe1a85ec53L;
        return h ^ (h >>> 33);
    }

    static long hash(long seed, long x, long y, long z) {
        return mix(mix(mix(seed + x * 0x9E3779B97F4A7C15L) + y * 0xC2B2AE3D27D4EB4FL) + z * 0x165667B19E3779F9L);
    }

    private double grad(int ix, int iy, int iz, double dx, double dy, double dz) {
        return switch ((int) (hash(seed, ix, iy, iz) >>> 60)) {
            case 0, 12 -> dx + dy;
            case 1, 14 -> -dx + dy;
            case 2 -> dx - dy;
            case 3 -> -dx - dy;
            case 4 -> dx + dz;
            case 5 -> -dx + dz;
            case 6 -> dx - dz;
            case 7 -> -dx - dz;
            case 8 -> dy + dz;
            case 9, 13 -> -dy + dz;
            case 10 -> dy - dz;
            default -> -dy - dz;
        };
    }

    private static double fade(double t) {
        return t * t * t * (t * (t * 6 - 15) + 10);
    }

    private static double lerp(double t, double a, double b) {
        return a + t * (b - a);
    }

    double sample(double x, double y, double z) {
        int ix = (int) Math.floor(x);
        int iy = (int) Math.floor(y);
        int iz = (int) Math.floor(z);
        double fx = x - ix;
        double fy = y - iy;
        double fz = z - iz;
        double u = fade(fx);
        double v = fade(fy);
        double w = fade(fz);
        double y0 = lerp(v,
                lerp(u, grad(ix, iy, iz, fx, fy, fz), grad(ix + 1, iy, iz, fx - 1, fy, fz)),
                lerp(u, grad(ix, iy + 1, iz, fx, fy - 1, fz), grad(ix + 1, iy + 1, iz, fx - 1, fy - 1, fz)));
        double y1 = lerp(v,
                lerp(u, grad(ix, iy, iz + 1, fx, fy, fz - 1), grad(ix + 1, iy, iz + 1, fx - 1, fy, fz - 1)),
                lerp(u, grad(ix, iy + 1, iz + 1, fx, fy - 1, fz - 1), grad(ix + 1, iy + 1, iz + 1, fx - 1, fy - 1, fz - 1)));
        return lerp(w, y0, y1);
    }

    double fbm(double x, double y, double z, int octaves) {
        double sum = 0;
        double amplitude = 1;
        double total = 0;
        for (int i = 0; i < octaves; i++) {
            sum += amplitude * sample(x, y, z);
            total += amplitude;
            amplitude *= 0.5;
            x = x * 2 + 17.3;
            y = y * 2 + 5.1;
            z = z * 2 + 9.7;
        }
        return sum / total;
    }
}
