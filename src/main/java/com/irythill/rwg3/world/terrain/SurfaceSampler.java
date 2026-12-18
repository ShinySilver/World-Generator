package com.irythill.rwg3.world.terrain;

import static com.irythill.rwg3.utils.PeriodicNoise.fade;
import static com.irythill.rwg3.world.biome.BiomeCatalog.Placement.*;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.function.Predicate;

import net.minecraft.init.Blocks;
import net.minecraft.world.biome.BiomeGenBase;

import com.github.bsideup.jabel.Desugar;
import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import com.irythill.rwg3.utils.PeriodicNoise;
import com.irythill.rwg3.world.biome.BiomeCatalog;
import com.irythill.rwg3.world.biome.BiomeCatalog.Climate;
import com.irythill.rwg3.world.biome.BiomeCatalog.Placement;
import com.irythill.rwg3.world.biome.BiomeCatalog.Variant;
import com.irythill.rwg3.world.biome.BiomeDemoLayout;
import com.irythill.rwg3.world.hexgrid.BiomeFamily;
import com.irythill.rwg3.world.hexgrid.HeightField;
import com.irythill.rwg3.world.hexgrid.Hex;
import com.irythill.rwg3.world.hexgrid.World;
import com.irythill.rwg3.world.terrain.GroundSurface.Material;

public final class SurfaceSampler {

    private static final int SEA = TerrainSurface.SEA;
    private static final int NODES = (int) Math.round(World.BLOCK_WIDTH / 64);
    private static final int REGIONS = (int) Math.round(World.BLOCK_WIDTH / 384);
    private static final int SMALL_REGIONS = (int) Math.round(World.BLOCK_WIDTH / 128);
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
    private static final Material DIRT = new Material(Blocks.dirt, 0);
    private static final Material PODZOL = new Material(Blocks.dirt, 2);
    private static final Material STONE = new Material(Blocks.stone, 0);

    private static final GroundSurface DEMO_RING = GroundSurface.sample(BiomeDemoLayout.ELEVATION);

    private final HeightField base;
    private final BiomeDemoLayout demo;
    private final long seed;
    private final BiomeCatalog catalog;
    private final PeriodicNoise noise;
    private final Cache<Integer, Variant> nodes = CacheBuilder.newBuilder()
        .maximumSize(32_768)
        .build();

    public SurfaceSampler(HeightField base) {
        this.base = base;
        demo = null;
        seed = base.seed();
        catalog = BiomeCatalog.active();
        noise = new PeriodicNoise(seed);
    }

    public SurfaceSampler(long seed) {
        this.seed = seed;
        base = null;
        catalog = BiomeCatalog.active();
        demo = new BiomeDemoLayout(catalog.demoVariants());
        noise = new PeriodicNoise(seed);
    }

    public long seed() {
        return seed;
    }

    public boolean isDemo() {
        return demo != null;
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
        if (demo != null) {
            variant = demo.variantAt(x >> 4, z >> 4);
            if (variant == null) return hasTerrain(x >> 4, z >> 4) ? DEMO_RING : GroundSurface.VOID;
            baseHeight = BiomeDemoLayout.ELEVATION;
            noiseX = HeightField.periodicCoordinate(x);
            noiseZ = HeightField.periodicCoordinate(z);
            var transition = demo.transitionAt(x, z, variant);
            height = clampHeight(baseHeight + transition.relief(noise, noiseX, noiseZ));
            double choice = PeriodicNoise.unit(PeriodicNoise.hash(seed ^ 0x18202B7EE3D17AD1L, x, z));
            surfaceVariant = transition.surfaceVariant(choice, variant);
        } else {
            baseHeight = base.sample(x, z);
            if (baseHeight < SEA) return GroundSurface.sample(baseHeight);
            Blend blend = blend(x, z);
            height = finalHeight(baseHeight, blend);
            variant = blend.dominant();
            if (variant == FALLBACK) return GroundSurface.sample(height);
            noiseX = blend.x;
            noiseZ = blend.z;
            surfaceVariant = variant;
        }

        Material top = surfaceVariant.top();
        Material filler = surfaceVariant.filler();
        double slope = surfaceVariant.usesSlope() ? Math.hypot(
            heightAt((double) x + 1, z) - heightAt((double) x - 1, z),
            heightAt(x, (double) z + 1) - heightAt(x, (double) z - 1)) * .5 : 0;
        switch (surfaceVariant.surface()) {
            case DUNE_FOREST:
                // RWG2 SurfaceDuneValley exposes sand at higher elevations and in smaller patches.
                double duneHeight = Math.max(1, (noise.gradient(noiseX, noiseZ, 220) + 0.25) * 65);
                double sandLine = 90 + noise.gradient(noiseX, noiseZ, 24) * 10 - duneHeight;
                // Measure the dunes above RWG3’s base terrain so high plateaus can still support forest.
                double duneElevation = SEA + height - baseHeight;
                if (Math.floor(duneElevation) > sandLine || noise.gradient(noiseX, noiseZ, 12) < -0.28)
                    top = filler = SAND;
                break;
            case OASIS:
            case RED_OASIS:
                boolean red = surfaceVariant.surface() == BiomeCatalog.Surface.RED_OASIS;
                if (slope > 1.3) top = filler = red ? RED_CLAY : STONE;
                else if (noise.gradient(noiseX, noiseZ, 12) > -0.3 + (Math.floor(height) - 61) / 15) {
                    top = GRASS;
                    filler = DIRT;
                } else top = filler = red ? RED_SAND : SAND;
                break;
            case MESA:
                if (slope >= .7) {
                    int band = Math.floorMod((int) Math.floor(height), 12);
                    top = filler = band < 3 ? ORANGE_CLAY : CLAY;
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
        return new GroundSurface(height, top, filler, variant);
    }

    private double demoHeight(double x, double z, Variant variant) {
        if (variant == null) return BiomeDemoLayout.ELEVATION;
        double relief = demo.transitionAt(x, z, variant)
            .relief(noise, HeightField.periodicCoordinate(x), HeightField.periodicCoordinate(z));
        return clampHeight(BiomeDemoLayout.ELEVATION + relief);
    }

    private double heightAt(double x, double z) {
        if (demo != null) return demoHeight(x, z, demo.variantAt((int) Math.floor(x) >> 4, (int) Math.floor(z) >> 4));
        double height = base.sample(x, z);
        return height < SEA ? height : finalHeight(height, blend(x, z));
    }

    private double finalHeight(double baseHeight, Blend blend) {
        double fadeAtShore = fade(Math.min(1, (baseHeight - SEA) / 8));
        return clampHeight(baseHeight + fadeAtShore * blend.relief(noise));
    }

    private static double clampHeight(double height) {
        return Math.max(SEA, Math.min(Math.nextDown((double) TerrainSurface.MAX_Y), height));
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
        double x = HeightField.periodicCoordinate(((double) chunkX - reach) * 16);
        double z = HeightField.periodicCoordinate(((double) chunkZ - reach) * 16);
        double scale = NODES / World.BLOCK_WIDTH;
        int span = reach * 32 + 15;
        for (int iz = (int) (z * scale); iz <= (int) ((z + span) * scale) + 1; iz++) {
            for (int ix = (int) (x * scale); ix <= (int) ((x + span) * scale) + 1; ix++) {
                Variant variant = node(ix, iz);
                if (variant == FALLBACK) continue;
                if (filter.test(variant)) return variant;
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
        double x = HeightField.periodicCoordinate(chunkX * 16.0);
        double z = HeightField.periodicCoordinate(chunkZ * 16.0);
        double scale = NODES / World.BLOCK_WIDTH;
        var seen = Collections.newSetFromMap(new IdentityHashMap<Variant, Boolean>());
        var variants = new ArrayList<Variant>();
        for (int iz = (int) (z * scale); iz <= (int) ((z + 15) * scale) + 1; iz++) {
            for (int ix = (int) (x * scale); ix <= (int) ((x + 15) * scale) + 1; ix++) {
                Variant variant = node(ix, iz);
                if (variant != FALLBACK && filter.test(variant) && seen.add(variant)) variants.add(variant);
            }
        }
        variants.sort(Comparator.comparingInt(Variant::decorationSalt));
        return variants;
    }

    private Blend blend(double blockX, double blockZ) {
        double x = HeightField.periodicCoordinate(blockX);
        double z = HeightField.periodicCoordinate(blockZ);
        double nodeX = x * NODES / World.BLOCK_WIDTH;
        double nodeZ = z * NODES / World.BLOCK_WIDTH;
        int ix = (int) nodeX;
        int iz = (int) nodeZ;
        double u = fade(nodeX - ix);
        double v = fade(nodeZ - iz);
        return new Blend(
            x,
            z,
            node(ix, iz),
            node(ix + 1, iz),
            node(ix, iz + 1),
            node(ix + 1, iz + 1),
            (1 - u) * (1 - v),
            u * (1 - v),
            (1 - u) * v,
            u * v);
    }

    private Variant node(int ix, int iz) {
        if (ix >= NODES) ix -= NODES;
        if (iz >= NODES) iz -= NODES;
        int key = iz * NODES + ix;
        Variant variant = nodes.getIfPresent(key);
        if (variant != null) return variant;

        double x = ix * World.BLOCK_WIDTH / NODES;
        double z = iz * World.BLOCK_WIDTH / NODES;
        Hex hex = base.biomeContext(x - World.BLOCK_WIDTH / 2, z - World.BLOCK_WIDTH / 2);
        Climate climate = climate(hex.dominantBiomeFamily);
        variant = climate == null ? FALLBACK : select(hex, climate, x, z);
        nodes.put(key, variant);
        return variant;
    }

    static Climate climate(BiomeFamily family) {
        if (family == null) return null;
        return switch (family) {
            case HOT_DESERT -> Climate.HOT;
            case JUNGLE -> Climate.JUNGLE;
            case COLD_DESERT, BOREAL_FOREST -> Climate.COLD;
            case TEMPERATE_FOREST -> Climate.TEMPERATE;
            default -> null;
        };
    }

    private Variant select(Hex hex, Climate climate, double x, double z) {
        int island = base.islandSize(hex);
        Placement placement = island > 0 ? (island <= 16 ? SMALL_ISLAND : LARGE_ISLAND)
            : border(hex.dominantBiomeFamily, hex.biomeFamilyWeights);
        if (placement == CORE && (regionHash(x, z, SMALL_REGIONS, 0x5297DB4E15B3C421L) & 15) == 0) {
            placement = SMALL;
        }
        int regions = placement == SMALL ? SMALL_REGIONS : REGIONS;
        return catalog
            .choose(climate, placement, regionHash(x, z, regions, 0xBA28A34E81A61165L ^ climate.selectionSalt()));
    }

    private static final BiomeFamily[] FAMILIES = BiomeFamily.values();

    static Placement border(BiomeFamily dominant, float[] weights) {
        if (weights == null) return CORE;
        double hot = 0;
        double cold = 0;
        for (BiomeFamily family : FAMILIES) {
            if (family == dominant) continue;
            // Keep the existing HOT split. The cooler pools compare against the local RWG3 family.
            boolean warmer = dominant == BiomeFamily.HOT_DESERT
                ? family == BiomeFamily.SAVANNA || family == BiomeFamily.JUNGLE
                : family.idealTemperature > dominant.idealTemperature;
            if (warmer) hot = Math.max(hot, weights[family.ordinal()]);
            else if (dominant == BiomeFamily.HOT_DESERT || family.idealTemperature < dominant.idealTemperature)
                cold = Math.max(cold, weights[family.ordinal()]);
        }
        double minimum = Math.max(.25, weights[dominant.ordinal()] * .5);
        if (hot > cold && hot >= minimum) return HOT_BORDER;
        if (cold > hot && cold >= minimum) return COLD_BORDER;
        return CORE;
    }

    private long regionHash(double x, double z, int cells, long salt) {
        return PeriodicNoise
            .hash(base.seed() ^ salt, (int) (x * cells / World.BLOCK_WIDTH), (int) (z * cells / World.BLOCK_WIDTH));
    }

    @Desugar
    private record Blend(double x, double z, Variant nw, Variant ne, Variant sw, Variant se, double a, double b,
        double c, double d) {

        Variant dominant() {
            double wnw = weight(nw);
            double wne = weight(ne);
            double wsw = weight(sw);
            double wse = weight(se);
            Variant north = wnw >= wne ? nw : ne;
            Variant south = wsw >= wse ? sw : se;
            return Math.max(wnw, wne) >= Math.max(wsw, wse) ? north : south;
        }

        double relief(PeriodicNoise noise) {
            if (nw == ne && nw == sw && nw == se) return nw.terrain()
                .relief(noise, x, z, 1);
            double result = contribution(noise, nw);
            if (ne != nw) result += contribution(noise, ne);
            if (sw != nw && sw != ne) result += contribution(noise, sw);
            if (se != nw && se != ne && se != sw) result += contribution(noise, se);
            return result;
        }

        private double contribution(PeriodicNoise noise, Variant variant) {
            double weight = weight(variant);
            return variant == FALLBACK || weight == 0 ? 0
                : weight * variant.terrain()
                    .relief(noise, x, z, weight);
        }

        private double weight(Variant variant) {
            return (nw == variant ? a : 0) + (ne == variant ? b : 0)
                + (sw == variant ? c : 0)
                + (se == variant ? d : 0);
        }
    }
}
