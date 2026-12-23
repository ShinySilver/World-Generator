package com.irythill.rwg3.world.hexgrid;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.github.bsideup.jabel.Desugar;
import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import com.irythill.rwg3.utils.PeriodicNoise;
import com.irythill.rwg3.world.biome.BiomeCatalog;
import com.irythill.rwg3.world.biome.BiomeCatalog.Affinity;
import com.irythill.rwg3.world.biome.BiomeCatalog.Candidate;
import com.irythill.rwg3.world.biome.BiomeCatalog.Variant;
import com.irythill.rwg3.world.biome.BiomeFamily;
import com.irythill.rwg3.world.hexgrid.hex.AxialCoordinate;
import com.irythill.rwg3.world.hexgrid.hex.Vec2;
import com.irythill.rwg3.world.hexgrid.steps.TerrainRegionsStep.TerrainRegionKind;

public final class HexBiomePlacement {

    private static final double ROW_SPACING = Math.sqrt(3) / 3;
    private static final double SCALE_X = World.BLOCK_WIDTH / World.WIDTH;
    private static final double SCALE_Z = World.BLOCK_WIDTH / (Math.ceil(World.WIDTH / ROW_SPACING) * ROW_SPACING);
    // One center-to-center hex step on each side of a biome boundary.
    public static final double TRANSITION_WIDTH = SCALE_X * 2 / Math.sqrt(3);
    private static final double EDGE_HALF_LENGTH = 1 / (2 * Math.sqrt(3));

    @Desugar
    private record Edge(Variant here, Variant there, double x, double z, double dx, double dz) {}

    @Desugar
    public record Contribution(Variant variant, double distance, double weight) {}

    @Desugar
    public record Boundary(Variant owner, List<Contribution> contributors, double width) {

        public double distance(Variant variant) {
            for (Contribution sample : contributors) {
                if (sample.variant() == variant) return sample.distance();
            }
            return -width;
        }
    }

    private final World world;
    private final PeriodicNoise boundaryNoise;
    private final Map<Hex, Candidate> selected;
    private final Cache<AxialCoordinate, List<Edge>> edges =
        CacheBuilder.newBuilder().maximumSize(4096).build();
    private final Map<AxialCoordinate, Hex> wrappedCells = new java.util.concurrent.ConcurrentHashMap<>();
    private final Map<Variant, PeriodicNoise> scores = new IdentityHashMap<>();

    HexBiomePlacement(World world, BiomeCatalog catalog) {
        this.world = world;
        boundaryNoise = new PeriodicNoise(world.seed ^ 0xC528625832CA35A9L);
        Map<Hex, Candidate> baseline = new IdentityHashMap<>();
        Map<Hex, List<Candidate>> eligible = new IdentityHashMap<>();
        for (AxialCoordinate coordinate : world.grid.coordinates) {
            Hex hex = world.grid.get(coordinate);
            ClimateProfile profile = hex.dominantClimateProfile;
            if (profile == null) continue;
            Set<BiomeFamily> families = profile.families()
                .isEmpty() ? ClimateProfile.HOT_DESERT.families() : profile.families();
            long hash = PeriodicNoise.hash(world.seed, hex.plateId, profile.ordinal());
            BiomeFamily family = families.stream()
                .skip(Long.remainderUnsigned(hash, families.size()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("No biome families for " + profile));
            TerrainRegionKind kind = hex.terrainRegionKind;
            if (kind != TerrainRegionKind.HILL && kind != TerrainRegionKind.MOUNTAIN) kind = TerrainRegionKind.PLAIN;
            List<Candidate> pool = new ArrayList<>();
            for (Candidate candidate : catalog.candidates(family)) {
                if (candidate.variant()
                    .terrainCategory() == kind) pool.add(candidate);
            }
            baseline.put(hex, choose(coordinate, pool, null));
            if (pool.stream()
                .anyMatch(
                    candidate -> !candidate.baseline() || candidate.preferredNear() != null
                        || candidate.poolPreferredNear() != null))
                eligible.put(hex, pool);
        }
        Map<Hex, Candidate> resolved = new IdentityHashMap<>(baseline);
        if (!eligible.isEmpty()) {
            for (AxialCoordinate coordinate : world.grid.coordinates) {
                Hex hex = world.grid.get(coordinate);
                List<Candidate> pool = eligible.get(hex);
                if (pool != null) resolved.put(hex, choose(coordinate, pool, baseline));
            }
        }
        selected = Collections.unmodifiableMap(resolved);
    }

    private Candidate choose(AxialCoordinate coordinate, List<Candidate> pool, Map<Hex, Candidate> baseline) {
        Vec2 center = coordinate.toWorld();
        Candidate best = null;
        double highest = Double.NEGATIVE_INFINITY;
        for (Candidate candidate : pool) {
            if (baseline == null ? !candidate.baseline()
                : !allows(candidate.onlyNear(), coordinate, baseline)
                    || !allows(candidate.poolOnlyNear(), coordinate, baseline))
                continue;
            Variant variant = candidate.variant();
            int id = variant.decorationSalt();
            double score = pool.size() == 1 ? 0
                : scores
                    .computeIfAbsent(variant, ignored -> new PeriodicNoise(PeriodicNoise.hash(world.seed, id, 0x7ec3)))
                    .gradient(center.x * SCALE_X, center.y * SCALE_Z, 1024);
            if (baseline != null
                && ((candidate.preferredNear() != null && allows(candidate.preferredNear(), coordinate, baseline))
                    || (candidate.poolPreferredNear() != null
                        && allows(candidate.poolPreferredNear(), coordinate, baseline))))
                score += 0.25;
            if (score > highest || score == highest && id < best.variant()
                .decorationSalt()) {
                highest = score;
                best = candidate;
            }
        }
        return best;
    }

    private boolean allows(Affinity affinity, AxialCoordinate coordinate, Map<Hex, Candidate> baseline) {
        if (affinity == null) return true;
        for (int i = 0; i < 6; i++) {
            Hex neighbor = cell(coordinate.neighbor(i));
            Candidate candidate = baseline.get(neighbor);
            if (affinity.matches(
                neighbor.dominantClimateProfile,
                candidate == null ? Collections.emptySet() : candidate.tags())) return true;
        }
        return false;
    }

    private Hex cell(AxialCoordinate coordinate) {
        Hex hex = world.grid.get(coordinate);
        return hex == null ? wrappedCells.computeIfAbsent(coordinate, world.grid::getWrapped) : hex;
    }

    public Variant variant(AxialCoordinate coordinate) {
        Candidate candidate = selected.get(cell(coordinate));
        return candidate == null ? null : candidate.variant();
    }

    public Boundary boundary(double x, double z) {
        double warpedX = x + boundaryOffset(x, z);
        double warpedZ = z + boundaryOffset(x + 919, z - 467);
        double localX = HeightField.periodicCoordinate(warpedX) / SCALE_X;
        double localZ = HeightField.periodicCoordinate(-warpedZ) / SCALE_Z;
        long packed = AxialCoordinate.packedFromWorld(localX, localZ);
        AxialCoordinate coordinate = new AxialCoordinate((int) packed, (int) (packed >>> 32));
        Variant owner = variant(coordinate);
        List<Edge> nearby = edges.getIfPresent(coordinate);
        if (nearby == null) {
            nearby = nearbyEdges(coordinate);
            edges.put(coordinate, nearby);
        }
        Map<Variant, Double> distances = new IdentityHashMap<>();
        for (Edge edge : nearby) {
            double px = localX - edge.x();
            double pz = localZ - edge.z();
            double side = Math.max(-EDGE_HALF_LENGTH, Math.min(EDGE_HALF_LENGTH,
                (-edge.dz() * px + edge.dx() * pz) / (edge.dx() * edge.dx() + edge.dz() * edge.dz())));
            double distance = Math.hypot((px + edge.dz() * side) * SCALE_X, (pz - edge.dx() * side) * SCALE_Z);
            if (distance > TRANSITION_WIDTH) continue;
            distances.merge(edge.here(), distance, Math::min);
            distances.merge(edge.there(), distance, Math::min);
        }
        if (distances.isEmpty()) {
            return new Boundary(
                owner,
                Collections.singletonList(new Contribution(owner, TRANSITION_WIDTH, 1)),
                TRANSITION_WIDTH);
        }
        distances.putIfAbsent(owner, TRANSITION_WIDTH);
        List<Contribution> result = new ArrayList<>();
        distances.forEach((variant, distance) -> {
            double signed = variant == owner ? distance : -distance;
            double weight = PeriodicNoise.fade((signed + TRANSITION_WIDTH) / (2 * TRANSITION_WIDTH));
            if (variant == owner || weight > 0) result.add(new Contribution(variant, signed, weight));
        });
        result.sort(
            java.util.Comparator.comparingInt(
                value -> value.variant() == null ? -1
                    : value.variant()
                        .decorationSalt()));
        return new Boundary(owner, Collections.unmodifiableList(result), TRANSITION_WIDTH);
    }

    private double boundaryOffset(double x, double z) {
        return 24 * boundaryNoise.gradient(x, z, 160)
            + 14 * boundaryNoise.gradient(x, z, 48)
            + 3 * boundaryNoise.gradient(x, z, 12);
    }

    private List<Edge> nearbyEdges(AxialCoordinate coordinate) {
        List<Edge> result = new ArrayList<>();
        addEdges(coordinate, result);
        for (int ring = 1; ring <= 2; ring++) {
            for (AxialCoordinate neighbor : AxialCoordinate.ring(coordinate, ring)) addEdges(neighbor, result);
        }
        return Collections.unmodifiableList(result);
    }

    private void addEdges(AxialCoordinate coordinate, List<Edge> result) {
        Variant here = variant(coordinate);
        Vec2 center = coordinate.toWorld();
        for (int i = 0; i < 3; i++) {
            AxialCoordinate adjacent = coordinate.neighbor(i);
            Variant there = variant(adjacent);
            if (here == there) continue;
            Vec2 other = adjacent.toWorld();
            result.add(new Edge(here, there, (center.x + other.x) * .5, (center.y + other.y) * .5,
                other.x - center.x, other.y - center.y));
        }
    }
}
