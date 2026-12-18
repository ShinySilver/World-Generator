package com.irythill.rwg3.world.terrain;

import com.irythill.rwg3.world.hexgrid.WorldGenerator;

/** The block layers shared by cube generation and the terrain LOD. */
public final class TerrainSurface {

    public static final int MIN_Y = -1024;
    public static final int MAX_Y = 2048;
    public static final int SEA = (int) WorldGenerator.WATER_LEVEL;
    private static final int DIRT_DEPTH = 3;
    private static final int GRAVEL_DEPTH = 3;

    private TerrainSurface() {}

    public static int stoneTop(int surface) {
        return surface - (surface < SEA ? GRAVEL_DEPTH : DIRT_DEPTH + 1);
    }
}
