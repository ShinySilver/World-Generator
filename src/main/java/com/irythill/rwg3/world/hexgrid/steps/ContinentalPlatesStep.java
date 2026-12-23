package com.irythill.rwg3.world.hexgrid.steps;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Queue;
import java.util.Random;
import java.util.Set;

import com.irythill.rwg3.world.hexgrid.Hex;
import com.irythill.rwg3.world.hexgrid.World;
import com.irythill.rwg3.world.hexgrid.WorldGenerator.Plate;
import com.irythill.rwg3.world.hexgrid.hex.AxialCoordinate;
import com.irythill.rwg3.world.hexgrid.hex.Vec2;

/** Seeds continents and publishes each subsequent classification for the preview. */
public final class ContinentalPlatesStep implements IGenerationStep {

    public static final int GRID_SIZE = 5;
    public static final int BLOB_COUNT = GRID_SIZE * GRID_SIZE;
    private static final int MIN_INTERFACE_PLATES = 4;
    private static final long SEED_SALT = 0x434F4E54424C4F42L;

    @Override
    public void apply(long seed, World world) {
        Random random = new Random(seed ^ SEED_SALT);
        boolean[] claimed = new boolean[world.plates.size() + 1];
        double cellSize = world.grid.width / GRID_SIZE;
        for (int row = 0; row < GRID_SIZE; row++) {
            for (int column = 0; column < GRID_SIZE; column++) {
                int blob = row * GRID_SIZE + column;
                Vec2 target = new Vec2(
                    (column + random.nextDouble()) * cellSize,
                    (row + random.nextDouble()) * cellSize);
                int id = nearestPlate(world, target, claimed);
                claimed[id] = true;
                world.continentSeedPlateIds[blob] = id;
                Plate plate = world.plates.get(id - 1);
                plate.continentSeed = blob;
                plate.oceanic = false;
            }
        }
        publish(world);
    }

    /** Flood from all seed plates in breadth-first order to the nearest whole plate to 60%. */
    public static void grow(long seed, World world) {
        int plateCount = world.plates.size();
        List<Set<Integer>> adjacency = MergePlatesStep.plateAdjacency(world, plateCount);
        Queue<Integer> frontier = new ArrayDeque<>();
        for (int id : world.continentSeedPlateIds) frontier.add(id);
        int continental = frontier.size();
        int target = (int) Math.round(plateCount * 0.60);
        while (continental < target && !frontier.isEmpty()) {
            int id = frontier.remove();
            int continent = world.plates.get(id - 1).continentSeed;
            for (int neighbor : adjacency.get(id)) {
                Plate plate = world.plates.get(neighbor - 1);
                if (!plate.oceanic) continue;
                plate.oceanic = false;
                plate.continentSeed = continent;
                frontier.add(neighbor);
                if (++continental == target) break;
            }
        }
        publish(world);
    }

    /** Join continents across broad interfaces and reconsider all interfaces after each join. */
    public static void mergeContinents(long seed, World world) {
        List<Set<Integer>> adjacency = MergePlatesStep.plateAdjacency(world, world.plates.size());
        for (int continent = 0; continent < BLOB_COUNT;) {
            int neighbor = strongestNeighbor(world, adjacency, continent);
            if (neighbor < 0) {
                continent++;
                continue;
            }

            List<Plate> trapped = trappedOceanicPlates(world, adjacency, continent, neighbor);
            for (Plate plate : world.plates) {
                if (!plate.oceanic && plate.continentSeed == neighbor) plate.continentSeed = continent;
            }
            for (Plate plate : trapped) {
                plate.oceanic = false;
                plate.continentSeed = continent;
            }
            continent = 0;
        }
        publish(world);
    }

    private static List<Plate> trappedOceanicPlates(World world, List<Set<Integer>> adjacency, int continent,
        int merging) {
        List<Plate> trapped = new ArrayList<>();
        for (int id = 1; id <= world.plates.size(); id++) {
            Plate plate = world.plates.get(id - 1);
            if (!plate.oceanic) continue;

            boolean touchesContinent = false;
            boolean touchesMerging = false;
            boolean enclosed = true;
            for (int neighbor : adjacency.get(id)) {
                Plate adjacent = world.plates.get(neighbor - 1);
                if (adjacent.oceanic || (adjacent.continentSeed != continent && adjacent.continentSeed != merging)) {
                    enclosed = false;
                    break;
                }
                touchesContinent |= adjacent.continentSeed == continent;
                touchesMerging |= adjacent.continentSeed == merging;
            }
            if (enclosed && touchesContinent && touchesMerging) trapped.add(plate);
        }
        return trapped;
    }

    private static int strongestNeighbor(World world, List<Set<Integer>> adjacency, int continent) {
        int[] interfacePlates = new int[BLOB_COUNT];
        for (int id = 1; id <= world.plates.size(); id++) {
            Plate plate = world.plates.get(id - 1);
            if (plate.oceanic || plate.continentSeed == continent) continue;
            for (int neighbor : adjacency.get(id)) {
                Plate adjacent = world.plates.get(neighbor - 1);
                if (!adjacent.oceanic && adjacent.continentSeed == continent) {
                    interfacePlates[plate.continentSeed]++;
                    break;
                }
            }
        }

        int strongest = -1;
        int mostPlates = MIN_INTERFACE_PLATES - 1;
        for (int candidate = 0; candidate < BLOB_COUNT; candidate++) {
            if (interfacePlates[candidate] > mostPlates) {
                strongest = candidate;
                mostPlates = interfacePlates[candidate];
            }
        }
        return strongest;
    }

    /** Open ocean between competing continents using the same classification for both sides. */
    public static void separate(long seed, World world) {
        int plateCount = world.plates.size();
        List<Set<Integer>> adjacency = MergePlatesStep.plateAdjacency(world, plateCount);
        boolean[] submerged = new boolean[plateCount + 1];
        for (int id = 1; id <= plateCount; id++) {
            Plate plate = world.plates.get(id - 1);
            if (plate.oceanic) continue;
            for (int neighbor : adjacency.get(id)) {
                Plate adjacent = world.plates.get(neighbor - 1);
                if (!adjacent.oceanic && adjacent.continentSeed != plate.continentSeed) {
                    submerged[id] = true;
                    break;
                }
            }
        }
        for (int id = 1; id <= plateCount; id++) if (submerged[id]) world.plates.get(id - 1).oceanic = true;
        publish(world);
    }

    /** Submerge coastal continental plates with more than 85% of their boundary on land. */
    public static void erodeCoasts(long seed, World world) {
        int plateCount = world.plates.size();
        int[] oceanEdges = new int[plateCount + 1];
        int[] landEdges = new int[plateCount + 1];
        for (AxialCoordinate coordinate : world.grid.coordinates) {
            int id = world.grid.get(coordinate).plateId;
            if (world.plates.get(id - 1).oceanic) continue;
            for (int direction = 0; direction < 6; direction++) {
                int neighbor = world.grid.getWrapped(coordinate.neighbor(direction)).plateId;
                if (neighbor == id) continue;
                if (world.plates.get(neighbor - 1).oceanic) oceanEdges[id]++;
                else landEdges[id]++;
            }
        }
        for (int id = 1; id <= plateCount; id++) {
            if (oceanEdges[id] > 0 && 3 * landEdges[id] > 17 * oceanEdges[id]) world.plates.get(id - 1).oceanic = true;
        }
        publish(world);
    }

    static void publish(World world) {
        Arrays.fill(world.continentPlateCounts, 0);
        for (Plate plate : world.plates) {
            if (!plate.oceanic) world.continentPlateCounts[plate.continentSeed]++;
        }
        for (AxialCoordinate coordinate : world.grid.coordinates) {
            Hex hex = world.grid.get(coordinate);
            Plate plate = world.plates.get(hex.plateId - 1);
            hex.oceanic = plate.oceanic;
            hex.continentSeed = plate.continentSeed;
        }
    }

    private static int nearestPlate(World world, Vec2 target, boolean[] claimed) {
        int selected = 0;
        double best = Double.POSITIVE_INFINITY;
        for (int id = 1; id <= world.plates.size(); id++) {
            if (claimed[id]) continue;
            double distance = toroidalDistanceSquared(world, world.plates.get(id - 1).center, target);
            if (distance < best) {
                selected = id;
                best = distance;
            }
        }
        if (selected == 0) throw new IllegalStateException("Not enough plates for continent seeds");
        return selected;
    }

    private static double toroidalDistanceSquared(World world, Vec2 left, Vec2 right) {
        double dx = wrappedDelta(left.x - right.x, world.grid.width);
        double dy = wrappedDelta(left.y - right.y, world.grid.height);
        return dx * dx + dy * dy;
    }

    private static double wrappedDelta(double delta, double period) {
        double result = (delta + period * 0.5) % period;
        if (result < 0.0) result += period;
        return result - period * 0.5;
    }
}
