package com.irythill.rwg3.world.support;

import java.util.Random;

import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.gen.feature.WorldGenCactus;

import com.irythill.rwg3.world.decorations.features.DetachedFeature;
import com.irythill.rwg3.world.decorations.recipes.DecorationRecipe;
import com.irythill.rwg3.world.decorations.recipes.DecorationRecipe.DecorationPass;
import com.irythill.rwg3.world.terrain.DetachedFeatureWorld;
import com.irythill.rwg3.world.terrain.TerrainSurface;

public final class BopDecorators {

    public static DecorationRecipe trees(BiomeGenBase source, int attempts, int cactusAttempts) {
        var feature = new DetachedFeature(16, 48, random -> BopFeatureGenerators.selectTree(source, random));
        return context -> {
            var random = context.random();
            var placement = context.placement();
            int count = attempts + (random.nextInt(10) == 0 ? 1 : 0);
            for (int attempt = 0; attempt < count; attempt++) {
                int x = context.x() + random.nextInt(16);
                int z = context.z() + random.nextInt(16);
                int elevation = placement.elevationAt(x, z);
                if (elevation != Integer.MIN_VALUE && elevation + 1 < TerrainSurface.MAX_Y)
                    placement.detachedAt(x, elevation + 1, z, random, feature);
            }
            if (cactusAttempts > 0) placement.surface(
                cactusAttempts,
                Integer.MAX_VALUE,
                (region, rng, bx, y, bz) -> DetachedFeatureWorld
                    .generateVanilla(new WorldGenCactus(), region, rng, bx, rng.nextInt(y * 2), bz));
        };
    }

    public static DetachedFeature palm() {
        return new DetachedFeature(16, 32, random -> BopFeatureGenerators.tree(false));
    }

    public static DetachedFeature mangrove() {
        return new DetachedFeature(16, 32, random -> BopFeatureGenerators.tree(true));
    }

    public static DecorationPass sacredShrubs() {
        return sacredTrees(false);
    }

    public static DecorationPass sacredOaks() {
        return sacredTrees(true);
    }

    private static DecorationPass sacredTrees(boolean oak) {
        int reach = oak ? 48 : 16;
        var feature = new DetachedFeature(reach, oak ? 64 : 32, random -> BopFeatureGenerators.sacredTree(oak));
        return new DecorationPass(0xC5ACC4F2983C6C4BL, reach, 0, context -> {
            var x = context.x();
            var z = context.z();
            var random = context.random();
            var placement = context.placement();
            for (int attempt = 0; attempt < 30; attempt++) {
                int bx = x + random.nextInt(16);
                int bz = z + random.nextInt(16);
                boolean giant = random.nextInt(450) == 0;
                long featureSeed = random.nextLong();
                if (giant != oak) continue;
                int elevation = placement.elevationAt(bx, bz);
                if (elevation != Integer.MIN_VALUE)
                    placement.detachedAt(bx, elevation + 1, bz, new Random(featureSeed), feature);
            }
        });
    }

    public static DecorationPass sacredFlora() {
        return new DecorationPass(0xD43B2C765CEA925FL, 16, 0, context -> {
            var x = context.x();
            var z = context.z();
            var random = context.random();
            var placement = context.placement();
            for (var plant : BopFeatureGenerators.SacredSurface.values()) {
                var feature = new DetachedFeature(16, 48, rng -> BopFeatureGenerators.sacredSurface(plant, rng));
                for (int attempt = 0; attempt < plant.attempts(); attempt++) {
                    int bx = x + random.nextInt(16);
                    int bz = z + random.nextInt(16);
                    int elevation = placement.elevationAt(bx, bz);
                    if (elevation == Integer.MIN_VALUE || plant.aquatic() && elevation >= TerrainSurface.SEA + 8)
                        continue;
                    int y = plant.aquatic() ? TerrainSurface.SEA : elevation + 1;
                    placement.detachedAt(bx, y, bz, new Random(random.nextLong()), feature);
                }
            }
        });
    }

    private BopDecorators() {}
}
