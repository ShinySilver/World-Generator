package com.irythill.rwg3.world.hexgrid;

/**
 * Slope-aligned gully carving adapted from Realistic-World-Gen's TerrainErosionFilter
 * and Rune Skovbo Johansen's Advanced Terrain Erosion Filter and Phacelle Noise.
 * Copyright (c) 2025 Rune Skovbo Johansen. This Source Code Form is subject to
 * the terms of the Mozilla Public License, v. 2.0. See https://mozilla.org/MPL/2.0/.
 */
final class TerrainErosion {

    private static final double MIN_SLOPE = 0.15;
    private static final double FULL_SLOPE = 0.45;
    private static final double LOW_CUT_HEIGHT = 180;
    private static final double HIGH_CUT_HEIGHT = 360;
    private static final double LOW_MAX_CUT = 32;
    private static final double HIGH_MAX_CUT = 96;
    private static final double MOUNTAIN_START = 300;
    private static final double MOUNTAIN_FULL = 380;
    private static final double FLAT_MOUNTAIN_STRENGTH = 0.25;
    private static final int OCTAVES = 3;
    private static final double OCTAVE_STEERING = 0.5;
    private static final double OCTAVE_WEIGHT = 2 - Math.scalb(1.0, 1 - OCTAVES);
    private static final double TAU = 2 * Math.PI;
    private static final int BASE_CELLS = (int) Math.round(World.BLOCK_WIDTH / 180);
    private final long seed;
    private final double headingPhase;
    private final ThreadLocal<CellWindow[]> windows = ThreadLocal
        .withInitial(() -> new CellWindow[] { new CellWindow(), new CellWindow(), new CellWindow() });

    TerrainErosion(long seed) {
        this.seed = seed ^ 0xA54FF53A5F1D36F1L;
        headingPhase = TAU * unit(mix(this.seed));
    }

    double apply(double x, double z, double height, double slopeX, double slopeZ) {
        double slopeSquared = slopeX * slopeX + slopeZ * slopeZ;
        if (height <= World.BLOCK_SEA_LEVEL || (height <= MOUNTAIN_START && slopeSquared <= MIN_SLOPE * MIN_SLOPE))
            return height;

        double slope = Math.sqrt(slopeSquared);
        double clearance = height - World.BLOCK_SEA_LEVEL;
        double slopeStrength = smooth((slope - MIN_SLOPE) / (FULL_SLOPE - MIN_SLOPE));
        double mountainStrength = smooth((height - MOUNTAIN_START) / (MOUNTAIN_FULL - MOUNTAIN_START));
        double strength = (slopeStrength + mountainStrength * FLAT_MOUNTAIN_STRENGTH * (1 - slopeStrength))
            * smooth(clearance / 32);
        double sideX = -TAU * slopeZ / Math.max(slope, MIN_SLOPE);
        double sideZ = TAU * slopeX / Math.max(slope, MIN_SLOPE);
        if (mountainStrength > 0) {
            // Periodic low-frequency heading stays coherent across crests and world wraps.
            double angle = headingPhase + Math.PI * Math.sin(TAU * (37 * x + 19 * z) + headingPhase)
                + Math.PI * Math.sin(TAU * (11 * x - 31 * z) - headingPhase);
            double slopeDirection = (1 - mountainStrength) * smooth(slope / MIN_SLOPE);
            sideX = sideX * slopeDirection - TAU * Math.sin(angle) * (1 - slopeDirection);
            sideZ = sideZ * slopeDirection + TAU * Math.cos(angle) * (1 - slopeDirection);
        }
        double carve = 0;
        double amplitude = 1;
        int cells = BASE_CELLS;
        CellWindow[] cache = windows.get();
        for (int octave = 0; octave < cache.length; octave++) {
            CellWindow window = cache[octave];
            boolean steerNext = octave + 1 < cache.length;
            double wave = wave(x * cells, z * cells, cells, sideX, sideZ, window, steerNext);
            double crease = (1 - wave) * 0.5;
            carve += amplitude * crease * crease;
            amplitude *= 0.5;
            cells *= 2;
            if (steerNext) {
                // Add a perpendicular correction from the wave derivative, preserving wavelength.
                double turn = -OCTAVE_STEERING * window.sine;
                double scale = 1 / Math.sqrt(1 + turn * turn);
                double nextX = (sideX - turn * sideZ) * scale;
                sideZ = (sideZ + turn * sideX) * scale;
                sideX = nextX;
            }
        }
        double elevation = clamp01((height - LOW_CUT_HEIGHT) / (HIGH_CUT_HEIGHT - LOW_CUT_HEIGHT));
        double maxCut = LOW_MAX_CUT + elevation * (HIGH_MAX_CUT - LOW_MAX_CUT);
        return height - Math.min(clearance, maxCut * strength * carve / OCTAVE_WEIGHT);
    }

    private double wave(double x, double z, int cells, double sideX, double sideZ, CellWindow window,
        boolean steerNext) {
        int baseX = (int) Math.floor(x);
        int baseZ = (int) Math.floor(z);
        if (window.x != baseX || window.z != baseZ) fillWindow(window, baseX, baseZ, cells);
        double sum = 0;
        double sine = 0;
        double weights = 0;
        for (int dz = -1; dz <= 2; dz++) {
            for (int dx = -1; dx <= 2; dx++) {
                int index = (dz + 1) * 4 + dx + 1;
                double fromX = x - (baseX + dx) - window.offsetX[index];
                double fromZ = z - (baseZ + dz) - window.offsetZ[index];
                // Compact support keeps changes to the contributing cells continuous.
                double support = 1 - (fromX * fromX + fromZ * fromZ) / (1.25 * 1.25);
                if (support <= 0) continue;
                double weight = support * support * support;
                double phase = fromX * sideX + fromZ * sideZ + TAU * 0.25;
                sum += weight * Math.cos(phase);
                if (steerNext) sine += weight * Math.sin(phase);
                weights += weight;
            }
        }
        if (steerNext) window.sine = sine / weights;
        return Math.max(-1, Math.min(1, sum / weights));
    }

    private void fillWindow(CellWindow window, int baseX, int baseZ, int cells) {
        window.x = baseX;
        window.z = baseZ;
        int index = 0;
        for (int dz = -1; dz <= 2; dz++) {
            int cellZ = Math.floorMod(baseZ + dz, cells);
            for (int dx = -1; dx <= 2; dx++) {
                int cellX = Math.floorMod(baseX + dx, cells);
                long hash = mix(seed ^ (cellX * 0x9E3779B97F4A7C15L) ^ (cellZ * 0xC2B2AE3D27D4EB4FL) ^ cells);
                window.offsetX[index] = 0.5 * (unit(hash) - 0.5);
                window.offsetZ[index] = 0.5 * (unit(mix(hash)) - 0.5);
                index++;
            }
        }
    }

    private static final class CellWindow {

        int x = Integer.MIN_VALUE;
        int z = Integer.MIN_VALUE;
        double sine;
        final double[] offsetX = new double[16];
        final double[] offsetZ = new double[16];
    }

    private static double smooth(double value) {
        double t = clamp01(value);
        return t * t * (3 - 2 * t);
    }

    private static double clamp01(double value) {
        return Math.max(0, Math.min(1, value));
    }

    private static long mix(long value) {
        value = (value ^ (value >>> 30)) * 0xBF58476D1CE4E5B9L;
        value = (value ^ (value >>> 27)) * 0x94D049BB133111EBL;
        return value ^ (value >>> 31);
    }

    private static double unit(long value) {
        return (value >>> 40) * 0x1.0p-24;
    }
}
