package com.irythill.rwg3.world.biome;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

import com.github.bsideup.jabel.Desugar;
import com.irythill.rwg3.utils.PeriodicNoise;
import com.irythill.rwg3.world.biome.BiomeCatalog.LegacyBiomePool;
import com.irythill.rwg3.world.biome.BiomeCatalog.Variant;
import com.irythill.rwg3.world.hexgrid.HexBiomePlacement.Boundary;
import com.irythill.rwg3.world.hexgrid.HexBiomePlacement.Contribution;

public final class BiomeDemoLayout {

    public static final int ELEVATION = 70;
    public static final int TRANSITION_RADIUS = 64;

    public enum Mode {

        ALL(LegacyBiomePool.DISPLAY_ORDER, 24),
        HOT(Collections.singletonList(LegacyBiomePool.HOT), 72),
        UPDATED_HOT(Collections.singletonList(LegacyBiomePool.HOT), 72);

        private final List<LegacyBiomePool> climates;
        private final int tileChunks;

        Mode(List<LegacyBiomePool> climates, int tileChunks) {
            this.climates = climates;
            this.tileChunks = tileChunks;
        }
    }

    public enum Marker {
        NONE,
        YELLOW,
        BLACK
    }

    private final Mode mode;
    private final int tileChunks;
    private final int strideChunks;
    private final int strideBlocks;
    private final Variant[][] tiles;

    public BiomeDemoLayout(BiomeCatalog catalog, Mode mode) {
        this.mode = mode;
        tileChunks = mode.tileChunks;
        strideChunks = tileChunks + 1;
        strideBlocks = strideChunks * 16;
        List<Variant> variants = catalog.demoVariants(mode.climates);
        switch (mode) {
            case ALL -> variants.addAll(catalog.unassignedDemoVariants());
            case HOT -> variants.removeIf(BiomeDemoLayout::isUpdatedHot);
            case UPDATED_HOT -> {
                variants.addAll(0, catalog.unassignedDemoVariants());
                variants.removeIf(variant -> !isUpdatedHot(variant));
            }
        }
        int columns = Math.max(1, (int) Math.ceil(Math.sqrt(variants.size())));
        int rows = (variants.size() + columns - 1) / columns;
        tiles = new Variant[rows][columns];
        List<Slot> slots = new ArrayList<>();
        for (int z = 0; z < rows; z++) {
            for (int x = 0; x < columns; x++) slots.add(new Slot(x, z));
        }
        slots.sort(Comparator.comparingInt(Slot::morton));
        for (int index = 0; index < variants.size(); index++) {
            Slot slot = slots.get(index);
            tiles[slot.z][slot.x] = variants.get(index);
        }
    }

    public Boundary boundary(int x, int z) {
        Variant owner = variantAt(x >> 4, z >> 4);
        if (owner == null) return new Boundary(null, Collections.emptyList(), TRANSITION_RADIUS);
        Transition transition = transitionAt(x, z, owner);
        List<Contribution> contributors = new ArrayList<>();
        addContribution(contributors, transition.nw(), transition.a(), x, z);
        addContribution(contributors, transition.ne(), transition.b(), x, z);
        addContribution(contributors, transition.sw(), transition.c(), x, z);
        addContribution(contributors, transition.se(), transition.d(), x, z);
        return new Boundary(owner, Collections.unmodifiableList(contributors), TRANSITION_RADIUS);
    }

    private void addContribution(List<Contribution> contributions, Variant variant, double weight, int x, int z) {
        if (variant == null || weight == 0) return;
        for (int i = 0; i < contributions.size(); i++) {
            Contribution existing = contributions.get(i);
            if (existing.variant() == variant) {
                contributions.set(i, new Contribution(variant, existing.distance(), existing.weight() + weight));
                return;
            }
        }
        contributions.add(new Contribution(variant, borderDistance(x, z, variant), weight));
    }

    public double borderDistance(int x, int z, Variant variant) {
        double gridX = (x + .5) / strideBlocks;
        double gridZ = (z + .5) / strideBlocks;
        int tileX = (int) Math.floor(gridX);
        int tileZ = (int) Math.floor(gridZ);
        boolean inside = variantAt(x >> 4, z >> 4) == variant;
        double distance = TRANSITION_RADIUS;
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                Variant neighbor = tile(tileX + dx, tileZ + dz);
                if (inside == (neighbor == variant)) continue;
                double horizontal = Math.max(0, Math.abs(gridX - tileX - dx - .5) - .5);
                double vertical = Math.max(0, Math.abs(gridZ - tileZ - dz - .5) - .5);
                distance = Math.min(distance, Math.hypot(horizontal, vertical) * strideBlocks);
            }
        }
        return inside ? distance : -distance;
    }

    public int tileBlocks() {
        return tileChunks * 16;
    }

    private static boolean isUpdatedHot(Variant variant) {
        return variant.family() != null && variant.family()
            .isUpdatedHot();
    }

    public Marker markerAt(int x, int z) {
        if (mode == Mode.ALL) return Marker.NONE;
        if (onRoadCenter(x)) return stripeAt(z);
        if (onRoadCenter(z)) return stripeAt(x);
        return Marker.NONE;
    }

    private boolean onRoadCenter(int coordinate) {
        int roadOffset = Math.floorMod(coordinate, strideBlocks) - tileBlocks();
        return roadOffset == 7 || roadOffset == 8;
    }

    private static Marker stripeAt(int coordinate) {
        return Math.floorMod(coordinate, 16) < 8 ? Marker.YELLOW : Marker.BLACK;
    }

    public Variant variantAt(int chunkX, int chunkZ) {
        int x = Math.floorDiv(chunkX, strideChunks);
        int z = Math.floorDiv(chunkZ, strideChunks);
        Variant owner = tile(x, z);
        boolean east = Math.floorMod(chunkX, strideChunks) == tileChunks;
        boolean south = Math.floorMod(chunkZ, strideChunks) == tileChunks;
        // A joined road chunk belongs to the tile on its west or north, keeping joins chunk-aligned.
        if (east && !sameFamily(owner, tile(x + 1, z))) return null;
        if (south && !sameFamily(owner, tile(x, z + 1))) return null;
        if (east && south && !sameFamily(owner, tile(x + 1, z + 1))) return null;
        return owner;
    }

    public boolean hasTerrain(int chunkX, int chunkZ) {
        int minX = Math.floorDiv(chunkX, strideChunks);
        int minZ = Math.floorDiv(chunkZ, strideChunks);
        int maxX = minX + (Math.floorMod(chunkX, strideChunks) == tileChunks ? 1 : 0);
        int maxZ = minZ + (Math.floorMod(chunkZ, strideChunks) == tileChunks ? 1 : 0);
        for (int z = minZ; z <= maxZ; z++) {
            for (int x = minX; x <= maxX; x++) {
                if (tile(x, z) != null) return true;
            }
        }
        return false;
    }

    public Transition transitionAt(double x, double z, Variant owner) {
        // Sample at block centers. The tile boundaries lie on chunk edges at multiples of the stride.
        double gridX = (x + .5) / strideBlocks;
        double gridZ = (z + .5) / strideBlocks;
        int seamX = (int) Math.round(gridX);
        int seamZ = (int) Math.round(gridZ);
        double radius = (double) TRANSITION_RADIUS / strideBlocks;
        double u = smoothstep((gridX - seamX + radius) / (2 * radius));
        double v = smoothstep((gridZ - seamZ + radius) / (2 * radius));
        return new Transition(
            familyTile(owner, seamX - 1, seamZ - 1),
            familyTile(owner, seamX, seamZ - 1),
            familyTile(owner, seamX - 1, seamZ),
            familyTile(owner, seamX, seamZ),
            (1 - u) * (1 - v),
            u * (1 - v),
            (1 - u) * v,
            u * v,
            reliefWeight(x, z));
    }

    private Variant familyTile(Variant owner, int x, int z) {
        Variant neighbor = tile(x, z);
        return neighbor == owner || sameFamily(owner, neighbor) ? neighbor : null;
    }

    private static boolean sameFamily(Variant a, Variant b) {
        return a != null && b != null && a.family() != null && a.family() == b.family();
    }

    private Variant tile(int x, int z) {
        return z >= 0 && z < tiles.length && x >= 0 && x < tiles[z].length ? tiles[z][x] : null;
    }

    private double reliefWeight(double x, double z) {
        int chunkX = (int) Math.floor((x + .5) / 16);
        int chunkZ = (int) Math.floor((z + .5) / 16);
        double localX = x + .5 - chunkX * 16.0;
        double localZ = z + .5 - chunkZ * 16.0;
        int tileX = Math.floorMod(chunkX, strideChunks);
        int tileZ = Math.floorMod(chunkZ, strideChunks);
        if (tileX > 0 && tileX < tileChunks - 1 && tileZ > 0 && tileZ < tileChunks - 1) return 1;

        double distance = 16;
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                if (variantAt(chunkX + dx, chunkZ + dz) == null) {
                    double distanceX = Math.max(0, Math.abs(localX - (8 + 16 * dx)) - 8);
                    double distanceZ = Math.max(0, Math.abs(localZ - (8 + 16 * dz)) - 8);
                    distance = Math.min(distance, Math.hypot(distanceX, distanceZ));
                }
            }
        }
        return smoothstep(distance / 16);
    }

    private static double smoothstep(double value) {
        return PeriodicNoise.fade(Math.max(0, Math.min(1, value)));
    }

    @Desugar
    private record Slot(int x, int z) {

        int morton() {
            int code = 0;
            for (int bit = 0; bit < 16; bit++) {
                code |= ((x >>> bit) & 1) << (bit * 2);
                code |= ((z >>> bit) & 1) << (bit * 2 + 1);
            }
            return code;
        }
    }

    @Desugar
    public record Transition(Variant nw, Variant ne, Variant sw, Variant se, double a, double b, double c, double d,
        double roadFade) {

        public double relief(PeriodicNoise noise, double x, double z) {
            double total = totalWeight();
            double relief = contribution(nw, a, noise, x, z) + contribution(ne, b, noise, x, z)
                + contribution(sw, c, noise, x, z)
                + contribution(se, d, noise, x, z);
            return roadFade * relief / total;
        }

        public Variant surfaceVariant(double fraction, Variant owner) {
            double target = fraction * totalWeight();
            if (nw != null && (target -= a) < 0) return nw;
            if (ne != null && (target -= b) < 0) return ne;
            if (sw != null && (target -= c) < 0) return sw;
            return se != null && d > 0 ? se : owner;
        }

        private double totalWeight() {
            return (nw == null ? 0 : a) + (ne == null ? 0 : b) + (sw == null ? 0 : c) + (se == null ? 0 : d);
        }

        private static double contribution(Variant variant, double weight, PeriodicNoise noise, double x, double z) {
            return variant == null || weight == 0 ? 0
                : weight * variant.terrain()
                    .relief(noise, x, z, 1);
        }
    }
}
