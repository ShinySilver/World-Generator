package com.irythill.rwg3.world.decorations.recipes;

import java.util.Random;

import net.minecraft.init.Blocks;

import com.irythill.rwg3.utils.PeriodicNoise;
import com.irythill.rwg3.world.decorations.features.BlobFeature;
import com.irythill.rwg3.world.decorations.features.BranchingTreeFeature;
import com.irythill.rwg3.world.decorations.features.CactiFeature;
import com.irythill.rwg3.world.decorations.features.CactiFeature.Soil;
import com.irythill.rwg3.world.decorations.features.PalmFeature;
import com.irythill.rwg3.world.decorations.features.PlantFeatures;
import com.irythill.rwg3.world.decorations.features.SavannahFeature;
import com.irythill.rwg3.world.decorations.features.StructuralFeature;
import com.irythill.rwg3.world.decorations.recipes.DecorationRecipe.Placement;

/** RWG2 solid recipes using RWG3's periodic decoration noise. */
public final class DesertRecipes {

    private static final StructuralFeature ACACIA = new SavannahFeature(1);
    private static final StructuralFeature WIDE_ACACIA = new SavannahFeature(0);
    private static final StructuralFeature TALL_ACACIA = new SavannahFeature(2);
    private static final StructuralFeature GRASS_ACACIA = new SavannahFeature(1, false);
    private static final StructuralFeature TALL_GRASS_ACACIA = new SavannahFeature(2, false);
    private static final StructuralFeature PALM = new PalmFeature();
    private static final StructuralFeature SHRUB = PlantFeatures::oakShrub;
    private static final StructuralFeature CACTUS = new CactiFeature(Soil.CONVERT_GRASS);
    private static final StructuralFeature SAND_CACTUS = new CactiFeature(Soil.SAND_ONLY);
    private static final StructuralFeature VANILLA_CACTUS = new CactiFeature(Soil.VANILLA);
    private static final StructuralFeature BOULDER = new BlobFeature(Blocks.cobblestone);
    private static final StructuralFeature MOSSY_BOULDER = new BlobFeature(Blocks.mossy_cobblestone);
    private static final int NO_CEILING = Integer.MAX_VALUE;

    private static DecorationRecipe dry(int boulderCeiling, int boulderChance, boolean mossy, int pumpkinChance,
        DecorationRecipe recipe) {
        return context -> {
            var random = context.random();
            var placement = context.placement();
            if (random.nextInt(boulderChance) == 0)
                placement.surface(1, boulderCeiling, mossy ? MOSSY_BOULDER : BOULDER);
            recipe.decorate(context);
            if (pumpkinChance > 0 && random.nextInt(pumpkinChance) == 0)
                placement.scatter(1, 0, 128, 128, PlantFeatures::pumpkinPatch);
        };
    }

    public enum GrovePattern {
        NOISE_PEAKS,
        OFFSET_NOISE_BANDS
    }

    public static DecorationRecipe acaciaGroves(GrovePattern pattern) {
        return dry(
            NO_CEILING,
            1,
            false,
            28,
            context -> acaciaGroves(
                context.noise(),
                pattern == GrovePattern.OFFSET_NOISE_BANDS,
                context.x(),
                context.z(),
                context.random(),
                context.placement()));
    }

    public static DecorationRecipe sparseAcaciaAndCacti(int boulderChance, int pumpkinChance, int acaciaChance,
        int cactusAttempts, int cactusMinY, int cactusRange, int cactusCeiling) {
        var acacia = DecorationRecipes.chance(acaciaChance, DecorationRecipes.surface(1, 85, ACACIA));
        var cacti = DecorationRecipes.scatter(cactusAttempts, cactusMinY, cactusRange, cactusCeiling, CACTUS);
        return dry(85, boulderChance, false, pumpkinChance, DecorationRecipes.sequence(acacia, cacti));
    }

    public static DecorationRecipe noiseGatedShrubsAndCacti(int cactusAttempts, int cactusMinY, int cactusRange) {
        return dry(80, 1, false, 28, context -> {
            var random = context.random();
            var placement = context.placement();
            if (sparseTree(context.noise(), context.x(), context.z(), random)) {
                placement.surface(
                    1,
                    120,
                    (region, rng, bx, y, bz) -> (y < 100 || rng.nextInt(10) == 0)
                        && (rng.nextInt(14) == 0 ? ACACIA : SHRUB).generate(region, rng, bx, y, bz));
            }
            placement.scatter(cactusAttempts, cactusMinY, cactusRange, 120, CACTUS);
        });
    }

    public static DecorationRecipe mossyRocksShrubsAndCacti() {
        return dry(70, 1, true, 28, context -> {
            var placement = context.placement();
            placement.surface(5, NO_CEILING, SHRUB);
            placement.scatter(25, 0, 160, 160, SAND_CACTUS);
        });
    }

    public static DecorationRecipe patchyBranchingTreesAndCacti() {
        return dry(85, 2, false, 28, context -> {
            var noise = context.noise();
            var x = context.x();
            var z = context.z();
            var random = context.random();
            var placement = context.placement();
            double patch = Math.min(4, noise.gradient(x, z, 30) * 8);
            if (patch > 0 && random.nextInt((int) (10 - patch)) == 0) {
                placement.surface(
                    1,
                    82,
                    (region, rng, bx, y,
                        bz) -> new BranchingTreeFeature(
                            2,
                            6 + rng.nextInt(4),
                            3 + rng.nextInt(2),
                            9 + rng.nextFloat() * 4,
                            3,
                            0.10f).generate(region, rng, bx, y, bz));
            }
            placement.surface(
                (int) Math.ceil(1 + patch),
                82,
                (region, rng, bx, y, bz) -> (rng.nextInt(6) == 0 ? GRASS_ACACIA : SHRUB)
                    .generate(region, rng, bx, y, bz));
            placement.scatter(26, 66, 20, 86, CACTUS);
        });
    }

    public static DecorationRecipe heightBandedAcaciasAndCacti() {
        return dry(70, 1, true, 0, context -> {
            var placement = context.placement();
            placement.surface(6, NO_CEILING, (region, rng, bx, y, bz) -> {
                if (y == 127) return false;
                StructuralFeature feature = y > 127 || rng.nextInt(3) != 0 ? SHRUB
                    : y < 80 ? TALL_GRASS_ACACIA : GRASS_ACACIA;
                return feature.generate(region, rng, bx, y, bz);
            });
            placement.scatter(25, 64, 100, 164, SAND_CACTUS);
        });
    }

    public static DecorationRecipe sporadicWideAcaciasAndCacti() {
        return dry(83, 1, false, 0, context -> {
            var random = context.random();
            var placement = context.placement();
            if (random.nextBoolean()) {
                placement.surface(
                    1,
                    90,
                    (region, rng, bx, y,
                        bz) -> (rng.nextInt(4) != 0 ? SHRUB : rng.nextInt(12) == 0 ? WIDE_ACACIA : ACACIA)
                            .generate(region, rng, bx, y, bz));
            }
            placement.scatter(15, 64, 80, 144, CACTUS);
        });
    }

    public static DecorationRecipe shrubsAndMixedCacti() {
        return dry(83, 1, false, 28, context -> {
            var placement = context.placement();
            placement.surface(3, 90, SHRUB);
            placement.scatter(12, 0, 160, 120, CACTUS);
            placement.scatter(18, 60, 40, 100, VANILLA_CACTUS);
        });
    }

    public static DecorationRecipe shrubsAndCacti(int shrubAttempts, int shrubCeiling, int palmChance) {
        return dry(
            85,
            2,
            false,
            28,
            DecorationRecipes
                .sequence(DecorationRecipes.surface(shrubAttempts, shrubCeiling, (region, rng, x, y, z) -> {
                    if (y >= 100 && rng.nextInt(10) != 0) return false;
                    StructuralFeature feature = rng.nextInt(4) != 0 ? SHRUB
                        : palmChance > 0 && rng.nextInt(palmChance) == 0 ? PALM : GRASS_ACACIA;
                    return feature.generate(region, rng, x, y, z);
                }), DecorationRecipes.scatter(24, 0, 160, 120, CACTUS)));
    }

    private static void acaciaGroves(PeriodicNoise noise, boolean forest, int x, int z, Random random,
        Placement placement) {
        double patch = forest ? noise.gradient(x + 1000, z, 150) : noise.gradient(x, z, 180);
        boolean grove = forest ? Math.abs(patch) < 0.25 : patch > 0.20;
        if (grove || sparseTree(noise, x, z, random)) {
            placement.surface(grove ? 7 : 1, forest ? 120 : NO_CEILING, (region, rng, bx, y, bz) -> {
                if (forest && y >= 100 && rng.nextInt(10) != 0) return false;
                StructuralFeature feature = grove
                    ? rng.nextInt(9) == 0 ? SHRUB : rng.nextInt(7) == 0 ? ACACIA : TALL_ACACIA
                    : rng.nextBoolean() ? SHRUB : rng.nextInt(5) == 0 ? WIDE_ACACIA : ACACIA;
                return feature.generate(region, rng, bx, y, bz);
            });
        }
        if (!forest || grove) placement.scatter(12, 0, 160, forest ? 120 : 160, CACTUS);
        else if (patch > 0.25) placement.surface(13, 120, CACTUS);
    }

    private static boolean sparseTree(PeriodicNoise noise, int x, int z, Random random) {
        int denominator = 3 - (int) (noise.gradient(x, z, 100) * 7);
        return denominator < 1 || random.nextInt(denominator) == 0;
    }

}
