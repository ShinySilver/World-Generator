package com.irythill.rwg3.utils;

import com.irythill.rwg3.world.hexgrid.World;

/** Seeded gradient and cellular noise on the same torus as the base terrain. */
public final class PeriodicNoise {

    private static final double PERIOD = World.BLOCK_WIDTH;
    private static final double DIAGONAL = Math.sqrt(0.5);
    private static final double[] GRADIENT_X = { 1, -1, 0, 0, DIAGONAL, -DIAGONAL, DIAGONAL, -DIAGONAL };
    private static final double[] GRADIENT_Z = { 0, 0, 1, -1, DIAGONAL, DIAGONAL, -DIAGONAL, -DIAGONAL };
    private final long seed;

    public PeriodicNoise(long seed) {
        this.seed = seed;
    }

    public double gradient(double x, double z, double wavelength) {
        int cells = (int) Math.round(PERIOD / wavelength);
        double cellX = x * cells / PERIOD;
        double cellZ = z * cells / PERIOD;
        int ix = (int) Math.floor(cellX);
        int iz = (int) Math.floor(cellZ);
        double dx = cellX - ix;
        double dz = cellZ - iz;
        double u = fade(dx);
        double v = fade(dz);
        return 1.4 * mix(
            mix(dot(ix, iz, cells, dx, dz), dot(ix + 1, iz, cells, dx - 1, dz), u),
            mix(dot(ix, iz + 1, cells, dx, dz - 1), dot(ix + 1, iz + 1, cells, dx - 1, dz - 1), u),
            v);
    }

    public double cellular(double x, double z, double wavelength) {
        int cells = (int) Math.round(PERIOD / wavelength);
        double cellX = x * cells / PERIOD;
        double cellZ = z * cells / PERIOD;
        int ix = (int) Math.floor(cellX);
        int iz = (int) Math.floor(cellZ);
        double nearest = Double.POSITIVE_INFINITY;
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                long hash = hash(
                    seed ^ 0xD6E8FEB86659FD93L,
                    Math.floorMod(ix + dx, cells),
                    Math.floorMod(iz + dz, cells));
                double offsetX = ix + dx + 0.15 + 0.7 * unit(hash) - cellX;
                double offsetZ = iz + dz + 0.15 + 0.7 * unit(scramble(hash)) - cellZ;
                double distance = offsetX * offsetX + offsetZ * offsetZ;
                nearest = Math.min(nearest, distance);
            }
        }
        // RWG2's terrain cells use distance mode.
        return Math.sqrt(nearest) * DIAGONAL;
    }

    private double dot(int x, int z, int cells, double dx, double dz) {
        int index = (int) hash(seed, Math.floorMod(x, cells), Math.floorMod(z, cells)) & 7;
        return GRADIENT_X[index] * dx + GRADIENT_Z[index] * dz;
    }

    public static long hash(long seed, int x, int z) {
        return scramble(seed ^ x * 0x9E3779B97F4A7C15L ^ z * 0xC2B2AE3D27D4EB4FL);
    }

    public static long scramble(long value) {
        value = (value ^ value >>> 30) * 0xBF58476D1CE4E5B9L;
        value = (value ^ value >>> 27) * 0x94D049BB133111EBL;
        return value ^ value >>> 31;
    }

    public static double unit(long bits) {
        return (bits >>> 11) * 0x1.0p-53;
    }

    public static double fade(double value) {
        return value * value * (3 - 2 * value);
    }

    private static double mix(double first, double second, double weight) {
        return first + (second - first) * weight;
    }
}
