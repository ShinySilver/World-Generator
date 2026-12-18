package com.irythill.rwg3.world.hexgrid;

import com.irythill.rwg3.world.hexgrid.hex.AxialCoordinate;
import com.irythill.rwg3.world.hexgrid.steps.TerrainRegionsStep.TerrainRegionKind;

/** Immutable, periodic height samples in Minecraft block coordinates. */
public final class HeightField {

    private static final double ROW_SPACING = Math.sqrt(3.0) / 3.0;
    private static final int COLUMNS = (int) World.WIDTH;
    private static final int ROWS = (int) Math.ceil(World.WIDTH / ROW_SPACING);
    private final double[] heights = new double[COLUMNS * ROWS];

    private final TerrainErosion erosion;
    private final World world;
    private final int[] islandSizes;

    HeightField(World world) {
        this.world = world;
        erosion = new TerrainErosion(world.seed);
        islandSizes = new int[world.terrainRegionKinds.size() + 1];
        for (AxialCoordinate coordinate : world.grid.coordinates) {
            int column = coordinate.q + coordinate.r;
            int row = coordinate.q - coordinate.r;
            Hex hex = world.grid.get(coordinate);
            heights[row * COLUMNS + column] = hex.height;
            if (hex.terrainRegionKind == TerrainRegionKind.ISLAND) islandSizes[hex.terrainRegionId]++;
        }
    }

    public double sample(double blockX, double blockZ) {
        double x = wrap(blockX) * COLUMNS / World.BLOCK_WIDTH;
        double row = wrap(-blockZ) * ROWS / World.BLOCK_WIDTH;
        double q = (x + row) * 0.5;
        double r = (x - row) * 0.5;
        int q0 = (int) Math.floor(q);
        int r0 = (int) Math.floor(r);
        double height = 0.0;
        double total = 0.0;
        double heightQ = 0.0, heightR = 0.0;
        double totalQ = 0.0, totalR = 0.0;
        // The three lattice axes share the same compact cubic basis.
        for (int sq = q0 - 1; sq <= q0 + 2; sq++) {
            double qWeight = spline(q - sq);
            double qDerivative = splineDerivative(q - sq);
            for (int sr = r0 - 1; sr <= r0 + 2; sr++) {
                double rWeight = spline(r - sr);
                double diagonal = q + r - sq - sr;
                double diagonalWeight = spline(diagonal);
                double weight = qWeight * rWeight * diagonalWeight;
                double diagonalDerivative = qWeight * rWeight * splineDerivative(diagonal);
                double weightQ = qDerivative * rWeight * diagonalWeight + diagonalDerivative;
                double weightR = qWeight * splineDerivative(r - sr) * diagonalWeight + diagonalDerivative;
                int index = Math.floorMod(sq - sr, ROWS) * COLUMNS + Math.floorMod(sq + sr, COLUMNS);
                double sample = heights[index];
                height += weight * sample;
                heightQ += weightQ * sample;
                heightR += weightR * sample;
                totalQ += weightQ;
                totalR += weightR;
                total += weight;
            }
        }
        double normalized = height / total;
        double base = World.blockHeight(normalized);
        if (base <= World.BLOCK_SEA_LEVEL) return base;
        double heightScale = (World.BLOCK_PEAK_TARGET_HEIGHT - World.BLOCK_SEA_LEVEL)
            / (World.MAXIMUM_HEIGHT - World.SEA_LEVEL);
        double slopeQ = (heightQ - normalized * totalQ) * heightScale / total;
        double slopeR = (heightR - normalized * totalR) * heightScale / total;
        double slopeX = (slopeQ + slopeR) * COLUMNS / (2 * World.BLOCK_WIDTH);
        double slopeZ = (slopeR - slopeQ) * ROWS / (2 * World.BLOCK_WIDTH);
        return erosion.apply(x / COLUMNS, row / ROWS, base, slopeX, -slopeZ);
    }

    /** Fills a row-major grid, with X varying fastest. */
    public void sampleGrid(double x, double z, double spacing, int width, int depth, double[] target) {
        for (int row = 0; row < depth; row++) {
            for (int column = 0; column < width; column++) {
                target[row * width + column] = sample(x + column * spacing, z + row * spacing);
            }
        }
    }

    public long seed() {
        return world.seed;
    }

    public Hex biomeContext(double blockX, double blockZ) {
        double x = wrap(blockX) * COLUMNS / World.BLOCK_WIDTH;
        double row = wrap(-blockZ) * ROWS / World.BLOCK_WIDTH;
        long packed = AxialCoordinate.packedFromWorld(x, row * ROW_SPACING);
        return world.grid.getWrapped(new AxialCoordinate((int) packed, (int) (packed >>> 32)));
    }

    public int islandSize(Hex hex) {
        return islandSizes[hex.terrainRegionId];
    }

    public static double periodicCoordinate(double coordinate) {
        return wrap(coordinate);
    }

    private static double wrap(double block) {
        double shifted = (block + World.BLOCK_WIDTH * 0.5) % World.BLOCK_WIDTH;
        return shifted < 0.0 ? shifted + World.BLOCK_WIDTH : shifted;
    }

    private static double splineDerivative(double offset) {
        double distance = Math.abs(offset);
        double magnitude;
        if (distance < 1.0) magnitude = distance * (2.0 - 1.5 * distance);
        else if (distance < 2.0) magnitude = 0.5 * (2.0 - distance) * (2.0 - distance);
        else return 0.0;
        return -Math.copySign(magnitude, offset);
    }

    private static double spline(double offset) {
        double distance = Math.abs(offset);
        if (distance < 1.0) return 2.0 / 3.0 - distance * distance * (1.0 - 0.5 * distance);
        if (distance >= 2.0) return 0.0;
        double remainder = 2.0 - distance;
        return remainder * remainder * remainder / 6.0;
    }
}
