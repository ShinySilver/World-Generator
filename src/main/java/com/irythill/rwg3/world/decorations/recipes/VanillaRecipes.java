package com.irythill.rwg3.world.decorations.recipes;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;

import com.cardinalstar.cubicchunks.api.worldgen.DetachedGenerationRegion;
import com.irythill.rwg3.utils.PeriodicNoise;
import com.irythill.rwg3.world.decorations.features.PlantFeatures;
import com.irythill.rwg3.world.decorations.features.StructuralFeature;
import com.irythill.rwg3.world.decorations.recipes.DecorationRecipe.DecorationPass;
import com.irythill.rwg3.world.decorations.recipes.DecorationRecipe.Placement;
import com.irythill.rwg3.world.terrain.TerrainSurface;

/** Surface-detail version of the vanilla Sunflower Plains plant recipes. */
public final class VanillaRecipes {

    private static final int NO_CEILING = Integer.MAX_VALUE;
    private static final int[] MEADOW_FLOWERS = { 0, 3, 8 };

    private VanillaRecipes() {}

    public static DecorationRecipe rarePumpkinPatches() {
        return DecorationRecipes.chance(
            32,
            DecorationRecipes.surface(
                1,
                NO_CEILING,
                (region, random, x, y, z) -> PlantFeatures.pumpkinPatch(region, random, x, random.nextInt(y * 2), z)));
    }

    public static DecorationPass flowerAndGrassPatches() {
        return new DecorationPass(0xC557CD3DBA9A1B11L, 16, 1, context -> {
            var noise = context.noise();
            var x = context.x();
            var z = context.z();
            var placement = context.placement();
            decorate(noise, x, z, placement);
        });
    }

    static void decorate(PeriodicNoise noise, int x, int z, Placement placement) {
        boolean flowerField = noise.gradient(x + 8, z + 8, 200) < -0.8;
        if (!flowerField) placement.surface(7, NO_CEILING, doublePlant(2));
        placement.surface(10, NO_CEILING, doublePlant(0));
        placement.surface(flowerField ? 15 : 4, NO_CEILING, (region, rng, bx, y, bz) -> {
            boolean tulips = noise.gradient(bx, bz, 200) < -0.8;
            boolean yellow = !tulips && rng.nextInt(3) == 0;
            Block block = yellow ? Blocks.yellow_flower : Blocks.red_flower;
            int metadata = tulips ? 4 + rng.nextInt(4) : yellow ? 0 : MEADOW_FLOWERS[rng.nextInt(3)];
            return patch(region, rng, bx, rng.nextInt(y + 32), bz, block, metadata, 64);
        });
        placement.surface(
            flowerField ? 5 : 10,
            NO_CEILING,
            (region, rng, bx, y,
                bz) -> patch(region, rng, bx, Math.min(y - 1, rng.nextInt(y * 2)), bz, Blocks.tallgrass, 1, 128));
    }

    private static StructuralFeature doublePlant(int metadata) {
        return (region, rng, x, y,
            z) -> patch(region, rng, x, rng.nextInt(y + 32), z, Blocks.double_plant, metadata, 64);
    }

    private static boolean patch(DetachedGenerationRegion region, Random rng, int x, int y, int z, Block plant,
        int metadata, int attempts) {
        boolean doubled = plant == Blocks.double_plant;
        var biome = region.getBiome(x, z);
        boolean placed = false;
        for (int attempt = 0; attempt < attempts; attempt++) {
            int bx = x + rng.nextInt(8) - rng.nextInt(8);
            int by = y + rng.nextInt(4) - rng.nextInt(4);
            int bz = z + rng.nextInt(8) - rng.nextInt(8);
            if (by < TerrainSurface.SEA || by >= TerrainSurface.MAX_Y - (doubled ? 1 : 0)
                || region.getSurfaceY(bx, bz) != by
                || region.getBiome(bx, bz) != biome
                || !StructuralFeature.isAir(region, bx, by, bz)
                || region.getBlock(bx, by - 1, bz) != Blocks.grass
                || (doubled && !StructuralFeature.isAir(region, bx, by + 1, bz))) continue;
            region.setBlock(bx, by, bz, plant, metadata);
            if (doubled) region.setBlock(bx, by + 1, bz, plant, 8);
            placed = true;
        }
        return placed;
    }
}
