package com.irythill.rwg3.world.biome;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import net.minecraft.world.ChunkPosition;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.biome.WorldChunkManager;

import com.irythill.rwg3.RWG3Mod;
import com.irythill.rwg3.world.biome.BiomeDemoLayout.Mode;
import com.irythill.rwg3.world.hexgrid.WorldGenerator;
import com.irythill.rwg3.world.terrain.SurfaceSampler;

/** The server's biome queries for coordinates without an existing column. */
public final class RwgBiomeManager extends WorldChunkManager {

    private static final boolean PROFILE = Boolean.getBoolean("rwg3.profileGeneration");

    private final long seed;
    private final Mode demo;
    private volatile SurfaceSampler sampler;

    public RwgBiomeManager(long seed, Mode demo) {
        this.seed = seed;
        this.demo = demo;
    }

    public SurfaceSampler surface() {
        SurfaceSampler existing = sampler;
        if (existing != null) return existing;
        synchronized (this) {
            if (sampler == null) {
                long started = PROFILE ? System.nanoTime() : 0;
                sampler = demo != null ? new SurfaceSampler(seed, demo)
                    : new SurfaceSampler(WorldGenerator.generateHeightField(seed));
                if (PROFILE && demo == null)
                    RWG3Mod.LOG.info("RWG3 world field built in {} ms", (System.nanoTime() - started) / 1_000_000);
            }
            return sampler;
        }
    }

    @Override
    public BiomeGenBase getBiomeGenAt(int x, int z) {
        return surface().biomeAt(x, z);
    }

    @Override
    public List<BiomeGenBase> getBiomesToSpawnIn() {
        return new ArrayList<>(
            BiomeCatalog.active()
                .spawnBiomes());
    }

    @Override
    public BiomeGenBase[] getBiomesForGeneration(BiomeGenBase[] result, int x, int z, int width, int depth) {
        return sample(result, x, z, width, depth, 4);
    }

    @Override
    public BiomeGenBase[] getBiomeGenAt(BiomeGenBase[] result, int x, int z, int width, int depth, boolean cache) {
        return sample(result, x, z, width, depth, 1);
    }

    private BiomeGenBase[] sample(BiomeGenBase[] result, int x, int z, int width, int depth, int stride) {
        if (result == null || result.length < width * depth) result = new BiomeGenBase[width * depth];
        SurfaceSampler surface = surface();
        for (int dz = 0; dz < depth; dz++) {
            for (int dx = 0; dx < width; dx++) {
                result[dz * width + dx] = surface.biomeAt((x + dx) * stride, (z + dz) * stride);
            }
        }
        return result;
    }

    @Override
    public float[] getRainfall(float[] result, int x, int z, int width, int depth) {
        if (result == null || result.length < width * depth) result = new float[width * depth];
        SurfaceSampler surface = surface();
        for (int dz = 0; dz < depth; dz++) {
            for (int dx = 0; dx < width; dx++) {
                result[dz * width + dx] = Math.min(1, surface.biomeAt(x + dx, z + dz).rainfall);
            }
        }
        return result;
    }

    @Override
    public boolean areBiomesViable(int x, int z, int radius, List allowed) {
        SurfaceSampler surface = surface();
        for (int qz = (z - radius) >> 2; qz <= (z + radius) >> 2; qz++) {
            for (int qx = (x - radius) >> 2; qx <= (x + radius) >> 2; qx++) {
                if (!allowed.contains(surface.biomeAt(qx << 2, qz << 2))) return false;
            }
        }
        return true;
    }

    @Override
    public ChunkPosition findBiomePosition(int x, int z, int radius, List allowed, Random random) {
        SurfaceSampler surface = surface();
        ChunkPosition found = null;
        int matches = 0;
        for (int qz = (z - radius) >> 2; qz <= (z + radius) >> 2; qz++) {
            for (int qx = (x - radius) >> 2; qx <= (x + radius) >> 2; qx++) {
                if (allowed.contains(surface.biomeAt(qx << 2, qz << 2)) && random.nextInt(++matches) == 0) {
                    found = new ChunkPosition(qx << 2, 0, qz << 2);
                }
            }
        }
        return found;
    }
}
