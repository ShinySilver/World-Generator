package com.irythill.rwg3.world.terrain;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.world.biome.BiomeGenBase;

import com.irythill.rwg3.world.biome.BiomeCatalog;

/** Terrain material lookup shared by cubes and blocky LOD previews. */
public final class GroundSurface {

    private static final BiomeGenBase FALLBACK_BIOME = BiomeGenBase.plains;
    private static final Material GRASS = new Material(Blocks.grass, 0);
    private static final Material DIRT = new Material(Blocks.dirt, 0);
    private static final Material STONE = new Material(Blocks.stone, 0);
    private static final Material GRAVEL = new Material(Blocks.gravel, 0);
    private static final Material AIR = new Material(Blocks.air, 0);
    private static final Material WATER = new Material(Blocks.water, 0);

    public static final GroundSurface VOID = new GroundSurface(TerrainSurface.MIN_Y - 1, AIR, AIR, null);

    public static final class Material {

        public final Block block;
        public final int metadata;

        public Material(Block block, int metadata) {
            this.block = block;
            this.metadata = metadata;
        }
    }

    public final int elevation;
    public final int stoneTop;
    public final BiomeGenBase biome;
    public final BiomeCatalog.Variant variant;
    private final Material top;
    private final Material filler;

    GroundSurface(double height, Material top, Material filler, BiomeCatalog.Variant variant) {
        this(height, top, filler, variant, 0);
    }

    GroundSurface(double height, Material top, Material filler, BiomeCatalog.Variant variant, int surfaceDepth) {
        elevation = (int) Math.floor(height);
        stoneTop = elevation - (surfaceDepth > 0 ? surfaceDepth : TerrainSurface.defaultSurfaceDepth(elevation));
        this.variant = variant;
        biome = variant == null ? FALLBACK_BIOME : variant.biome();
        this.top = top;
        this.filler = filler;
    }

    public static GroundSurface sample(double height) {
        int elevation = (int) Math.floor(height);
        return elevation < TerrainSurface.SEA ? new GroundSurface(height, GRAVEL, GRAVEL, null)
            : new GroundSurface(height, GRASS, DIRT, null);
    }

    public Material at(int y) {
        if (this == VOID) return AIR;
        int depth = elevation - y;
        if (depth < 0) return y < TerrainSurface.SEA ? WATER : AIR;
        if (depth == 0) return top;
        return y > stoneTop ? filler : STONE;
    }
}
