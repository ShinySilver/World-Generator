package com.irythill.rwg3.world.hexgrid.steps;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import com.github.bsideup.jabel.Desugar;
import com.irythill.rwg3.world.hexgrid.World;
import com.irythill.rwg3.world.hexgrid.hex.Vec2;

/** Raises small islands where regularly spaced lines cross shallow oceanic plate boundaries. */
final class VolcanicIslands {

    private static final double SHALLOW_HEIGHT = 0.70;
    private static final double RIDGE_SADDLE_HEIGHT = 0.50;
    private static final double RIDGE_CREST_HEIGHT = 0.88;
    private static final int MAX_CHAINS = 3;
    private static final int MIN_CHAIN_ISLANDS = 3;
    // Use planner units so changing the block scale preserves the island chains.
    private static final double MIN_SPACING = 4.8;
    private static final double MAX_SPACING = 7.8;
    private static final int MIN_ISLAND_SIZE = 7;
    private static final int MAX_ISLAND_SIZE = 12;
    private static final double MAX_FOOTPRINT_RADIUS = 3.0;
    private static final double SUMMIT_HEIGHT = 1.55;
    private static final double ISLAND_HEIGHT = 1.28;

    private VolcanicIslands() {}

    static void raise(long seed, World world) {
        Map<PlatePair, RidgeLines> lines = new HashMap<>();
        Map<PlatePair, Ridge> ridges = new HashMap<>();
        for (int cell = 0; cell < world.plateIds.length; cell++) {
            if (!world.oceanic[cell]) continue;
            for (int neighbor : world.index.neighbors[cell]) {
                if (neighbor <= cell || !world.oceanic[neighbor]) continue;
                int firstPlate = world.plateIds[cell];
                int secondPlate = world.plateIds[neighbor];
                if (firstPlate == secondPlate || !isRidgeEdge(world.height[cell], world.height[neighbor])) continue;
                PlatePair pair = new PlatePair(Math.min(firstPlate, secondPlate), Math.max(firstPlate, secondPlate));
                Ridge ridge = ridges.computeIfAbsent(pair, ignored -> new Ridge());
                ridge.connect(cell, neighbor);
                if (!isShallow(world, cell) && !isShallow(world, neighbor)) continue;
                RidgeLines crossings = lines.computeIfAbsent(pair, key -> RidgeLines.create(seed, world, key));
                Vec2 start = world.index.worldPositions[cell];
                Vec2 edge = wrappedDelta(world, world.index.worldPositions[neighbor], start);
                double midpoint = wrappedDelta(world, start.add(edge.multiply(0.5)), crossings.origin)
                    .dot(crossings.normal);
                double halfSpan = edge.dot(crossings.normal) * 0.5;
                double from = midpoint - halfSpan;
                double to = midpoint + halfSpan;
                if (from == to) continue;
                for (double offset : crossings.offsets) {
                    if (offset < Math.min(from, to)) continue;
                    if (offset > Math.max(from, to)) break;
                    Candidate first = candidate(seed, world, pair, cell, Math.abs(from - offset));
                    Candidate second = candidate(seed, world, pair, neighbor, Math.abs(to - offset));
                    Candidate selected = nearer(world, first, second);
                    if (selected != null) {
                        ridge.candidates.merge(selected.cell, selected, (a, b) -> nearer(world, a, b));
                    }
                }
            }
        }

        for (Chain chain : selectChains(world, ridges.values())) {
            for (int cell : chain.crest) {
                world.height[cell] = Math.max(world.height[cell], RIDGE_CREST_HEIGHT);
            }
            for (Candidate site : chain.islands) {
                for (int cell : site.footprint) {
                    world.height[cell] = cell == site.cell ? SUMMIT_HEIGHT : ISLAND_HEIGHT;
                }
            }
        }
    }

    private static List<Chain> selectChains(World world, Iterable<Ridge> ridges) {
        List<Chain> chains = new ArrayList<>();
        Comparator<Candidate> byDepth = Comparator.<Candidate>comparingDouble(site -> -world.height[site.cell])
            .thenComparingInt(site -> site.cell);
        for (Ridge ridge : ridges) {
            Map<Integer, List<Candidate>> components = new HashMap<>();
            for (Candidate site : ridge.candidates.values()) {
                components.computeIfAbsent(ridge.root(site.cell), ignored -> new ArrayList<>())
                    .add(site);
            }
            for (List<Candidate> component : components.values()) {
                component.sort(byDepth);
                List<Candidate> spaced = new ArrayList<>();
                for (Candidate site : component) {
                    if (spaced.stream()
                        .noneMatch(previous -> conflicts(world, site, previous))) {
                        spaced.add(site);
                    }
                }
                // A long gap separates chains even when the underlying shelf is continuous.
                while (!spaced.isEmpty()) {
                    List<Candidate> chain = new ArrayList<>();
                    Set<Integer> crest = new LinkedHashSet<>();
                    chain.add(spaced.remove(0));
                    for (int i = 0; i < chain.size(); i++) {
                        Candidate site = chain.get(i);
                        for (int j = spaced.size() - 1; j >= 0; j--) {
                            Candidate next = spaced.get(j);
                            if (!within(world, site, next, MAX_SPACING * 1.5)) continue;
                            List<Integer> path = ridge.path(site.cell, next.cell);
                            if (path.size() > 32) continue;
                            crest.addAll(path);
                            chain.add(spaced.remove(j));
                        }
                    }
                    if (chain.size() >= MIN_CHAIN_ISLANDS) chains.add(new Chain(chain, crest));
                }
            }
        }
        chains.sort(
            Comparator.<Chain>comparingInt(chain -> -chain.islands.size())
                .thenComparing(chain -> chain.islands.get(0), byDepth));
        List<Candidate> accepted = new ArrayList<>();
        List<Chain> selected = new ArrayList<>();
        for (Chain chain : chains) {
            if (chain.islands.stream()
                .anyMatch(
                    site -> accepted.stream()
                        .anyMatch(previous -> conflicts(world, site, previous))))
                continue;
            accepted.addAll(chain.islands);
            selected.add(chain);
            if (selected.size() == MAX_CHAINS) break;
        }
        return selected;
    }

    private static boolean conflicts(World world, Candidate first, Candidate second) {
        if (within(world, first, second, MIN_SPACING)) return true;
        for (int cell : first.footprint) {
            if (second.footprint.contains(cell)) return true;
            for (int neighbor : world.index.neighbors[cell]) {
                if (second.footprint.contains(neighbor)) return true;
            }
        }
        return false;
    }

    private static boolean within(World world, Candidate first, Candidate second, double distance) {
        Vec2 delta = wrappedDelta(
            world,
            world.index.worldPositions[first.cell],
            world.index.worldPositions[second.cell]);
        return delta.dot(delta) < distance * distance;
    }

    private static boolean isRidgeEdge(double first, double second) {
        return first <= World.SEA_LEVEL && second <= World.SEA_LEVEL && Math.max(first, second) >= RIDGE_SADDLE_HEIGHT;
    }

    private static final class Ridge {

        private final Map<Integer, Set<Integer>> edges = new HashMap<>();
        private final Map<Integer, Integer> parents = new HashMap<>();
        private final Map<Integer, Candidate> candidates = new HashMap<>();

        void connect(int first, int second) {
            parents.put(root(second), root(first));
            edges.computeIfAbsent(first, ignored -> new LinkedHashSet<>())
                .add(second);
            edges.computeIfAbsent(second, ignored -> new LinkedHashSet<>())
                .add(first);
        }

        List<Integer> path(int from, int to) {
            Map<Integer, Integer> previous = new HashMap<>();
            ArrayDeque<Integer> queue = new ArrayDeque<>();
            previous.put(from, from);
            queue.add(from);
            while (!previous.containsKey(to)) {
                int cell = queue.remove();
                for (int neighbor : edges.get(cell)) {
                    if (previous.putIfAbsent(neighbor, cell) == null) queue.add(neighbor);
                }
            }
            List<Integer> path = new ArrayList<>();
            for (int cell = to; cell != from; cell = previous.get(cell)) path.add(cell);
            path.add(from);
            return path;
        }

        int root(int cell) {
            int parent = parents.getOrDefault(cell, cell);
            while (parent != cell) {
                int next = parents.getOrDefault(parent, parent);
                parents.put(cell, next);
                cell = parent;
                parent = next;
            }
            return cell;
        }
    }

    private static boolean isShallow(World world, int cell) {
        return world.height[cell] >= SHALLOW_HEIGHT && world.height[cell] <= World.SEA_LEVEL;
    }

    private static Candidate candidate(long seed, World world, PlatePair pair, int cell, double distance) {
        Vec2 center = world.index.worldPositions[cell];
        if (!isShallow(world, cell) || !canGrow(world, pair, center, cell)) return null;
        Random random = new Random(seed ^ 0x49534c414e444649L ^ cell);
        int target = MIN_ISLAND_SIZE + random.nextInt(MAX_ISLAND_SIZE - MIN_ISLAND_SIZE + 1);
        Set<Integer> footprint = new LinkedHashSet<>();
        Set<Integer> frontier = new LinkedHashSet<>();
        frontier.add(cell);
        while (footprint.size() < target && !frontier.isEmpty()) {
            int selected = new ArrayList<>(frontier).get(random.nextInt(frontier.size()));
            frontier.remove(selected);
            footprint.add(selected);
            for (int neighbor : world.index.neighbors[selected]) {
                if (!footprint.contains(neighbor) && canGrow(world, pair, center, neighbor)) {
                    frontier.add(neighbor);
                }
            }
        }
        return footprint.size() >= MIN_ISLAND_SIZE ? new Candidate(cell, distance, footprint) : null;
    }

    private static boolean canGrow(World world, PlatePair pair, Vec2 center, int cell) {
        if (!pair.contains(world.plateIds[cell]) || world.height[cell] > World.SEA_LEVEL) return false;
        Vec2 delta = wrappedDelta(world, world.index.worldPositions[cell], center);
        if (delta.dot(delta) > MAX_FOOTPRINT_RADIUS * MAX_FOOTPRINT_RADIUS) return false;
        for (int neighbor : world.index.neighbors[cell]) {
            if (world.height[neighbor] > World.SEA_LEVEL) return false;
            for (int around : world.index.neighbors[neighbor]) {
                if (world.height[around] > World.SEA_LEVEL) return false;
            }
        }
        return true;
    }

    private static Candidate nearer(World world, Candidate first, Candidate second) {
        if (first == null) return second;
        if (second == null) return first;
        int distance = Double.compare(first.distance, second.distance);
        if (distance != 0) return distance < 0 ? first : second;
        int height = Double.compare(world.height[first.cell], world.height[second.cell]);
        if (height != 0) return height > 0 ? first : second;
        return first.cell <= second.cell ? first : second;
    }

    private static Vec2 wrappedDelta(World world, Vec2 point, Vec2 origin) {
        double x = point.x - origin.x;
        double y = point.y - origin.y;
        return new Vec2(
            x - world.grid.width * Math.floor(x / world.grid.width + 0.5),
            y - world.grid.height * Math.floor(y / world.grid.height + 0.5));
    }

    @Desugar
    private record Chain(List<Candidate> islands, Set<Integer> crest) {}

    @Desugar
    private record Candidate(int cell, double distance, Set<Integer> footprint) {}

    @Desugar
    private record PlatePair(int first, int second) {

        boolean contains(int plate) {
            return plate == first || plate == second;
        }
    }

    @Desugar
    private record RidgeLines(Vec2 origin, Vec2 normal, List<Double> offsets) {

        static RidgeLines create(long seed, World world, PlatePair pair) {
            Vec2 first = world.plates.get(pair.first - 1).center;
            Vec2 second = world.plates.get(pair.second - 1).center;
            Vec2 axis = wrappedDelta(world, second, first);
            Vec2 origin = world.grid.wrap(first.add(axis.multiply(0.5)));
            Vec2 normal = axis.dot(axis) == 0 ? new Vec2(0, 1) : new Vec2(-axis.y, axis.x).normalized();
            Random random = new Random(seed ^ 0x564f4c43414e4943L ^ ((long) pair.first << 32) ^ pair.second);
            double maximum = Math.hypot(world.grid.width, world.grid.height) * 0.5 + 2.0;
            List<Double> offsets = new ArrayList<>();
            offsets.add(0.0);
            for (int sign : new int[] { -1, 1 }) {
                for (double offset = gap(random); offset <= maximum; offset += gap(random)) {
                    offsets.add(sign * offset);
                }
            }
            offsets.sort(Double::compare);
            return new RidgeLines(origin, normal, offsets);
        }

        private static double gap(Random random) {
            return MIN_SPACING + random.nextDouble() * (MAX_SPACING - MIN_SPACING);
        }
    }
}
