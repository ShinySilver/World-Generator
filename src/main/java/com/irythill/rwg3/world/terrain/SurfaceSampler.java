package com.irythill.rwg3.world.terrain;

import static com.irythill.rwg3.utils.PeriodicNoise.fade;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.function.Predicate;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.world.biome.BiomeGenBase;

import com.github.bsideup.jabel.Desugar;
import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import com.irythill.rwg3.utils.PeriodicNoise;
import com.irythill.rwg3.world.biome.BiomeCatalog;
import com.irythill.rwg3.world.biome.BiomeCatalog.Surface;
import com.irythill.rwg3.world.biome.BiomeCatalog.Variant;
import com.irythill.rwg3.world.biome.BiomeDemoLayout;
import com.irythill.rwg3.world.biome.BiomeDemoLayout.Mode;
import com.irythill.rwg3.world.biome.BiomeFamily;
import com.irythill.rwg3.world.hexgrid.HeightField;
import com.irythill.rwg3.world.hexgrid.HexBiomePlacement;
import com.irythill.rwg3.world.hexgrid.HexBiomePlacement.Boundary;
import com.irythill.rwg3.world.hexgrid.HexBiomePlacement.Contribution;
import com.irythill.rwg3.world.hexgrid.steps.TerrainRegionsStep.TerrainRegionKind;
import com.irythill.rwg3.world.terrain.GroundSurface.Material;

import biomesoplenty.api.content.BOPCBlocks;
import cpw.mods.fml.common.Loader;

public final class SurfaceSampler {

    private static final int SEA = TerrainSurface.SEA;
    private static final int CLIFF_SURFACE_DEPTH = 32;
    private static final Variant FALLBACK = new Variant(
        0,
        BiomeGenBase.plains,
        (noise, x, z, border) -> 0,
        BiomeCatalog.Surface.GRASS,
        null,
        null);
    private static final Material RED_SAND = new Material(Blocks.sand, 1);
    private static final Material SAND = new Material(Blocks.sand, 0);
    private static final Material CLAY = new Material(Blocks.hardened_clay, 0);
    private static final Material WHITE_CLAY = new Material(Blocks.stained_hardened_clay, 0);
    private static final Material ORANGE_CLAY = new Material(Blocks.stained_hardened_clay, 1);
    private static final Material RED_CLAY = new Material(Blocks.stained_hardened_clay, 14);
    private static final Material GRASS = new Material(Blocks.grass, 0);
    private static final Material SNOW = new Material(Blocks.snow, 0);
    private static final Material DIRT = new Material(Blocks.dirt, 0);
    private static final Material GRAVEL = new Material(Blocks.gravel, 0);
    private static final Material LAKE_CLAY = new Material(Blocks.clay, 0);
    private static final Material PODZOL = new Material(Blocks.dirt, 2);
    private static final Material STONE = new Material(Blocks.stone, 0);

    private static final Material SILTSTONE = Loader.isModLoaded("BiomesOPlenty") && BOPCBlocks.rocks != null
        ? new Material(BOPCBlocks.rocks, 2)
        : STONE;
    private static final Material HARDENED_SAND = Loader.isModLoaded("BiomesOPlenty") && BOPCBlocks.hardSand != null
        ? new Material(BOPCBlocks.hardSand, 0)
        : SILTSTONE;

    private static final GroundSurface DEMO_RING = GroundSurface.sample(BiomeDemoLayout.ELEVATION);

    private final HeightField base;
    private final BiomeDemoLayout demo;
    private final long seed;
    private final BiomeCatalog catalog;
    private final PeriodicNoise noise;
    private final HexBiomePlacement placement;
    private final Cache<Long, List<Variant>> chunkVariants = CacheBuilder.newBuilder()
        .maximumSize(4096)
        .build();

    public SurfaceSampler(HeightField base) {
        this.base = base;
        demo = null;
        seed = base.seed();
        catalog = BiomeCatalog.active();
        noise = new PeriodicNoise(seed);
        placement = base.placeBiomes(catalog);
    }

    public SurfaceSampler(long seed, Mode mode) {
        this.seed = seed;
        base = null;
        catalog = BiomeCatalog.active();
        demo = new BiomeDemoLayout(catalog, mode);
        placement = null;
        noise = new PeriodicNoise(seed);
    }

    public static boolean isSiltstone(Block block) {
        return SILTSTONE != STONE && block == SILTSTONE.block;
    }

    public static Material boulderMaterial(Variant variant, Material fallback) {
        if (variant != null) {
            var surface = variant.surface();
            if (SILTSTONE != STONE
                && (surface == BiomeCatalog.Surface.MESA || surface == BiomeCatalog.Surface.ROCKY_SAND
                    || surface == BiomeCatalog.Surface.OASIS))
                return SILTSTONE;
            if (variant.family() == BiomeFamily.RED_DESERT || variant.family() == BiomeFamily.RED_DESERT_MESA)
                return RED_CLAY;
        }
        return SILTSTONE != STONE && fallback.block == Blocks.cobblestone ? SILTSTONE : fallback;
    }

    public long seed() {
        return seed;
    }

    public boolean isDemo() {
        return demo != null;
    }

    public int demoTileCenter() {
        return demo.tileBlocks() / 2;
    }

    public boolean hasTerrain(int chunkX, int chunkZ) {
        return demo == null || demo.hasTerrain(chunkX, chunkZ);
    }

    public BiomeGenBase biomeAt(int x, int z) {
        if (demo != null) {
            Variant variant = demo.variantAt(x >> 4, z >> 4);
            return variant == null ? BiomeGenBase.plains : variant.biome();
        }
        if (base.sample(x, z) < SEA) return BiomeGenBase.plains;
        return blend(x, z).dominant()
            .biome();
    }

    public GroundSurface sample(int x, int z) {
        double baseHeight;
        double noiseX;
        double noiseZ;
        double height;
        Variant variant;
        Variant surfaceVariant;
        Material marker = null;
        if (demo != null) {
            variant = demo.variantAt(x >> 4, z >> 4);
            if (variant == null && !hasTerrain(x >> 4, z >> 4)) return GroundSurface.VOID;
            marker = DemoConcrete.material(demo.markerAt(x, z));
            if (variant == null) {
                return marker == null ? DEMO_RING : new GroundSurface(BiomeDemoLayout.ELEVATION, marker, DIRT, null);
            }
            baseHeight = BiomeDemoLayout.ELEVATION;
            noiseX = HeightField.periodicCoordinate(x);
            noiseZ = HeightField.periodicCoordinate(z);
            var transition = demo.transitionAt(x, z, variant);
            height = clampHeight(baseHeight + transition.relief(noise, noiseX, noiseZ), TerrainSurface.MIN_Y);
            double choice = PeriodicNoise.unit(PeriodicNoise.hash(seed ^ 0x18202B7EE3D17AD1L, x, z));
            surfaceVariant = transition.surfaceVariant(choice, variant);
            Variant oasis = nearbyDuneOasis(
                variant,
                x,
                z,
                transition.nw(),
                transition.ne(),
                transition.sw(),
                transition.se());
            if (oasis != null) surfaceVariant = oasis;
        } else {
            baseHeight = base.sample(x, z);
            if (baseHeight < SEA) return GroundSurface.sample(baseHeight);
            Blend blend = blend(x, z);
            height = finalHeight(baseHeight, blend);
            variant = blend.dominant();
            if (variant == FALLBACK) return GroundSurface.sample(height);
            noiseX = blend.x;
            noiseZ = blend.z;
            surfaceVariant = blend
                .surfaceVariant(PeriodicNoise.unit(PeriodicNoise.hash(seed ^ 0x18202B7EE3D17AD1L, x, z)));
            if (isDune(variant)) {
                for (Contribution contribution : blend.boundary()
                    .contributors()) {
                    Variant neighbor = contribution.variant();
                    if (isDuneOasis(neighbor) && neighbor.family() == variant.family()) {
                        surfaceVariant = neighbor;
                        break;
                    }
                }
            }
        }

        if (variant.surface() == Surface.HIGHLAND_TAIGA && surfaceVariant.surface() == Surface.FOREST_FLOOR)
            surfaceVariant = variant;
        int surfaceDepth = 0;
        Material top = surfaceVariant.top();
        Material filler = surfaceVariant.filler();
        double slope = surfaceVariant.usesSlope() ? Math.hypot(
            heightAt((double) x + 1, z) - heightAt((double) x - 1, z),
            heightAt(x, (double) z + 1) - heightAt(x, (double) z - 1)) * .5 : 0;
        switch (surfaceVariant.surface()) {
            case DUNE_OASIS:
            case RED_DUNE_OASIS:
                // Use the oasis relief so sand follows the crests.
                double distance = borderDistance(x, z, surfaceVariant);
                double width = demo == null ? HexBiomePlacement.TRANSITION_WIDTH : BiomeDemoLayout.TRANSITION_RADIUS;
                double sandLine = -2 + 12 * fade(Math.max(0, Math.min(1, (distance + width) / (2 * width))));
                if (surfaceVariant.terrain()
                    .relief(noise, noiseX, noiseZ, 1) > sandLine)
                    top = filler = surfaceVariant.surface() == BiomeCatalog.Surface.RED_DUNE_OASIS ? RED_SAND : SAND;
                break;
            case ROCKY_SAND:
                if (slope > 1.3) {
                    top = filler = slope > 2.7 ? HARDENED_SAND : SILTSTONE;
                    surfaceDepth = CLIFF_SURFACE_DEPTH;
                }
                break;
            case ROCKY_RED_SAND:
                if (slope > 1.3) {
                    top = filler = RED_CLAY;
                    surfaceDepth = CLIFF_SURFACE_DEPTH;
                }
                break;
            case OASIS:
            case RED_OASIS:
                boolean red = surfaceVariant.surface() == BiomeCatalog.Surface.RED_OASIS;
                if (slope > 1.3) {
                    top = filler = red ? RED_CLAY : SILTSTONE;
                    surfaceDepth = CLIFF_SURFACE_DEPTH;
                } else if (noise.gradient(noiseX, noiseZ, 12) > -0.3 + (Math.floor(height) - 61) / 15) {
                    top = GRASS;
                    filler = DIRT;
                } else top = filler = red ? RED_SAND : SAND;
                break;
            case LUSH_RED_MESA_CANYON:
            case MESA:
                surfaceDepth = CLIFF_SURFACE_DEPTH;
                if (slope >= .7) {
                    int band = Math.floorMod((int) Math.floor(height), 12);
                    top = filler = band < 3 ? ORANGE_CLAY : CLAY;
                } else if (surfaceVariant.surface() == BiomeCatalog.Surface.LUSH_RED_MESA_CANYON && height >= SEA - 1
                    && height <= SEA + 6
                    && (nearShore(x, z) || noise.gradient(noiseX, noiseZ, 22) > (height - SEA) * 0.10 - 0.25)) {
                        top = GRASS;
                        filler = DIRT;
                    } else {
                        top = RED_SAND;
                        filler = ORANGE_CLAY;
                    }
                break;
            case GRASS_CANYON:
                if (slope >= .85) top = filler = WHITE_CLAY;
                break;
            case CANYON:
                if (slope >= .7) top = filler = ORANGE_CLAY;
                break;
            case ROCKY:
            case BOP_ROCKY:
                if (slope >= .8) top = filler = STONE;
                break;
            case TAIGA_MOUNTAINS:
            case HIGHLAND_TAIGA:
            case TAIGA_LAKES:
                boolean mountains = surfaceVariant.surface() == Surface.TAIGA_MOUNTAINS;
                boolean highland = surfaceVariant.surface() == Surface.HIGHLAND_TAIGA;
                if (!mountains && height < SEA + 4) {
                    int distanceToWater = height < SEA - 1 ? 0 : lakeShoreDistance(x, z);
                    if (distanceToWater <= 3) {
                        double sediment = noise.gradient(noiseX, noiseZ, 17) + .25 * noise.gradient(noiseX, noiseZ, 5);
                        int shoreWidth = 2 + (int) Math.round(2 * noise.gradient(noiseX, noiseZ, 32));
                        if (slope >= .85) top = filler = STONE;
                        else if (height < SEA - 5) top = filler = sediment > .25 ? LAKE_CLAY : GRAVEL;
                        else if (height < SEA || distanceToWater <= Math.max(1, shoreWidth)) {
                            if (slope > .5 && sediment < -.15) top = filler = STONE;
                            else top = filler = sediment > slope - .25 ? SAND : GRAVEL;
                        } else top = GRASS;
                        break;
                    }
                }
                if (mountains || highland) {
                    double grassSlope = highland ? 1.85 : 1.35 + Math.max(0, Math.min(30, 150 - height)) * .01;
                    if (slope >= 2.7) {
                        top = filler = STONE;
                    } else
                        if (height >= 180 || height >= 150 && height >= 160 + 20 * noise.gradient(noiseX, noiseZ, 48)) {
                            top = filler = SNOW;
                            surfaceDepth = height >= 180 && slope < 1.35 ? 3 : 2;
                        } else if (slope >= grassSlope || height >= 165 || height >= 150 && slope >= .85) {
                            top = filler = STONE;
                        } else top = GRASS;
                } else if (slope >= .85) top = filler = STONE;
                else top = GRASS;
                break;
            case TUNDRA:
            case FOREST_FLOOR:
                if (slope >= .85) top = filler = STONE;
                else if (noise.gradient(noiseX, noiseZ, 50) + .3 * noise.gradient(noiseX, noiseZ, 8) > .21)
                    top = PODZOL;
                break;
            case BOP_MIX:
                if (noise.gradient(noiseX, noiseZ, 26) > .27) top = filler = SAND;
                break;
            default:
        }
        return new GroundSurface(height, marker == null ? top : marker, filler, variant, surfaceDepth);
    }

    private Variant nearbyDuneOasis(Variant owner, int x, int z, Variant... neighbors) {
        if (!isDune(owner)) return null;
        for (Variant neighbor : neighbors) {
            if (isDuneOasis(neighbor) && neighbor.family() == owner.family()
                && borderDistance(x, z, neighbor) > -BiomeDemoLayout.TRANSITION_RADIUS) return neighbor;
        }
        return null;
    }

    private static boolean isDune(Variant variant) {
        return isDuneOasis(variant) || variant.family() != null && variant.terrainCategory() == TerrainRegionKind.HILL
            && (variant.surface() == BiomeCatalog.Surface.SAND || variant.surface() == BiomeCatalog.Surface.RED_SAND);
    }

    private static boolean isDuneOasis(Variant variant) {
        return variant != null && (variant.surface() == BiomeCatalog.Surface.DUNE_OASIS
            || variant.surface() == BiomeCatalog.Surface.RED_DUNE_OASIS);
    }

    private int lakeShoreDistance(int x, int z) {
        for (int d = 1; d <= 3; d++) {
            if (wetColumn(x - d, z) || wetColumn(x + d, z) || wetColumn(x, z - d) || wetColumn(x, z + d)) return d;
        }
        return 4;
    }

    private boolean nearShore(int x, int z) {
        return wetColumn(x - 2, z) || wetColumn(x + 2, z) || wetColumn(x, z - 2) || wetColumn(x, z + 2);
    }

    private boolean wetColumn(int x, int z) {
        return hasTerrain(x >> 4, z >> 4) && heightAt(x, z) < SEA - 1;
    }

    private double demoHeight(double x, double z, Variant variant) {
        if (variant == null) return BiomeDemoLayout.ELEVATION;
        double relief = demo.transitionAt(x, z, variant)
            .relief(noise, HeightField.periodicCoordinate(x), HeightField.periodicCoordinate(z));
        return clampHeight(BiomeDemoLayout.ELEVATION + relief, TerrainSurface.MIN_Y);
    }

    private double heightAt(double x, double z) {
        if (demo != null) return demoHeight(x, z, demo.variantAt((int) Math.floor(x) >> 4, (int) Math.floor(z) >> 4));
        double height = base.sample(x, z);
        return height < SEA ? height : finalHeight(height, blend(x, z));
    }

    private double finalHeight(double baseHeight, Blend blend) {
        double fadeAtShore = fade(Math.min(1, (baseHeight - SEA) / 8));
        return clampHeight(baseHeight + fadeAtShore * blend.relief(noise), TerrainSurface.MIN_Y);
    }

    private static double clampHeight(double height, int minY) {
        return Math.max(minY, Math.min(Math.nextDown((double) TerrainSurface.MAX_Y), height));
    }

    public int structureReach() {
        return catalog.structureReach();
    }

    public boolean hasDecoratedTerrain(int chunkX, int chunkZ) {
        return findVariant(chunkX, chunkZ, 0, variant -> true) != null;
    }

    public Variant findVariant(int chunkX, int chunkZ, int reach, Predicate<Variant> filter) {
        if (demo != null) {
            for (int z = chunkZ - reach; z <= chunkZ + reach; z++) {
                for (int x = chunkX - reach; x <= chunkX + reach; x++) {
                    Variant variant = demo.variantAt(x, z);
                    if (variant == null) continue;
                    if (filter.test(variant)) return variant;
                }
            }
            return null;
        }
        for (int z = chunkZ - reach; z <= chunkZ + reach; z++) {
            for (int x = chunkX - reach; x <= chunkX + reach; x++) {
                for (Variant variant : decorationVariants(x, z, filter)) return variant;
            }
        }
        return null;
    }

    public Collection<Variant> decorationVariants(int chunkX, int chunkZ, Predicate<Variant> filter) {
        if (demo != null) {
            Variant variant = demo.variantAt(chunkX, chunkZ);
            return variant == null || !filter.test(variant) ? Collections.emptyList()
                : Collections.singletonList(variant);
        }
        long key = ((long) chunkX << 32) | (chunkZ & 0xffffffffL);
        List<Variant> variants = chunkVariants.getIfPresent(key);
        if (variants == null) {
            variants = sampleChunkVariants(chunkX, chunkZ);
            chunkVariants.put(key, variants);
        }
        var matched = new ArrayList<Variant>();
        for (Variant variant : variants) if (filter.test(variant)) matched.add(variant);
        return matched;
    }

    private List<Variant> sampleChunkVariants(int chunkX, int chunkZ) {
        var seen = Collections.newSetFromMap(new IdentityHashMap<Variant, Boolean>());
        var variants = new ArrayList<Variant>();
        for (int dz = 0; dz <= 16; dz += 8) {
            for (int dx = 0; dx <= 16; dx += 8) {
                for (Contribution contribution : placement.boundary(chunkX * 16.0 + dx, chunkZ * 16.0 + dz)
                    .contributors()) {
                    Variant variant = contribution.variant();
                    if (variant != null && seen.add(variant)) variants.add(variant);
                }
            }
        }
        variants.sort(Comparator.comparingInt(Variant::decorationSalt));
        return Collections.unmodifiableList(variants);
    }

    public Boundary boundaryAt(int x, int z) {
        return demo == null ? placement.boundary(x, z) : demo.boundary(x, z);
    }

    public double borderDistance(int x, int z, Variant variant) {
        return demo == null ? placement.boundary(x, z)
            .distance(variant) : demo.borderDistance(x, z, variant);
    }

    private Blend blend(double blockX, double blockZ) {
        return new Blend(
            HeightField.periodicCoordinate(blockX),
            HeightField.periodicCoordinate(blockZ),
            placement.boundary(blockX, blockZ));
    }

    @Desugar
    private record Blend(double x, double z, Boundary boundary) {

        Variant dominant() {
            if (boundary.owner() != null) return boundary.owner();
            Variant nearestLand = FALLBACK;
            double bestWeight = 0;
            for (Contribution contribution : boundary.contributors()) {
                if (contribution.variant() != null && contribution.weight() > bestWeight) {
                    nearestLand = contribution.variant();
                    bestWeight = contribution.weight();
                }
            }
            return nearestLand;
        }

        Variant surfaceVariant(double fraction) {
            double remaining = fraction * totalWeight();
            for (Contribution contribution : boundary.contributors()) {
                if ((remaining -= contribution.weight()) < 0 && contribution.variant() != null)
                    return contribution.variant();
            }
            return dominant();
        }

        double relief(PeriodicNoise noise) {
            double total = totalWeight();
            double relief = 0;
            for (Contribution contribution : boundary.contributors()) {
                Variant variant = contribution.variant();
                if (variant == null) continue;
                double weight = contribution.weight() / total;
                relief += weight * variant.terrain()
                    .relief(noise, x, z, weight);
            }
            return relief;
        }

        private double totalWeight() {
            double total = 0;
            for (Contribution contribution : boundary.contributors()) total += contribution.weight();
            return total;
        }
    }
}
