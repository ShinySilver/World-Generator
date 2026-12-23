package com.irythill.rwg3.world.decorations.recipes;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;

import com.cardinalstar.cubicchunks.api.worldgen.DetachedGenerationRegion;
import com.irythill.rwg3.utils.PeriodicNoise;
import com.irythill.rwg3.world.decorations.features.BlobFeature;
import com.irythill.rwg3.world.decorations.features.BranchingTreeFeature;
import com.irythill.rwg3.world.decorations.features.CactiFeature;
import com.irythill.rwg3.world.decorations.features.CactiFeature.Soil;
import com.irythill.rwg3.world.decorations.features.PalmFeature;
import com.irythill.rwg3.world.decorations.features.PlantFeatures;
import com.irythill.rwg3.world.decorations.features.SavannahFeature;
import com.irythill.rwg3.world.decorations.features.StructuralFeature;
import com.irythill.rwg3.world.decorations.recipes.DecorationRecipe.DecorationPass;
import com.irythill.rwg3.world.decorations.recipes.DecorationRecipe.Placement;
import com.irythill.rwg3.world.terrain.GroundSurface;
import com.irythill.rwg3.world.terrain.TerrainSurface;

import biomesoplenty.api.content.BOPCBlocks;
import cpw.mods.fml.common.Loader;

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
    private static final StructuralFeature GRASS_BOULDER = new BlobFeature(Blocks.cobblestone, true);
    private static final StructuralFeature MOSSY_BOULDER = new BlobFeature(Blocks.mossy_cobblestone);
    private static final int NO_CEILING = Integer.MAX_VALUE;
    private static final int[] SAVANNA_FLOWERS = { 9, 9, 9, 9, 3, 3, 3, 3, 3, 2, 2, 2, 11, 11, 11 };

    private static DecorationRecipe dry(int boulderCeiling, int boulderChance, boolean mossy, int pumpkinChance,
        DecorationRecipe recipe) {
        return dry(boulderCeiling, boulderChance, mossy ? MOSSY_BOULDER : BOULDER, pumpkinChance, recipe);
    }

    private static DecorationRecipe dry(int boulderCeiling, int boulderChance, StructuralFeature boulder,
        int pumpkinChance, DecorationRecipe recipe) {
        return context -> {
            var random = context.random();
            var placement = context.placement();
            if (boulderChance > 0 && random.nextInt(boulderChance) == 0) placement.surface(1, boulderCeiling, boulder);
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
        return acaciaGroves(pattern, 1);
    }

    public static DecorationRecipe acaciaGroves(GrovePattern pattern, double wavelengthScale) {
        boolean mountain = pattern == GrovePattern.OFFSET_NOISE_BANDS;
        return dry(
            mountain ? 130 : NO_CEILING, // Exclusive limit on the block above grass at y=128.
            1,
            mountain ? GRASS_BOULDER : BOULDER,
            28,
            context -> acaciaGroves(
                context.noise(),
                mountain,
                wavelengthScale,
                context.x(),
                context.z(),
                context.random(),
                context.placement()));
    }

    public static DecorationPass savannaGroundCover(boolean dry, int flowerDivisor, boolean uplandGrass) {
        boolean bop = Loader.isModLoaded("BiomesOPlenty");
        Block foliage = bop ? BOPCBlocks.foliage : null;
        Block plants = bop ? BOPCBlocks.plants : null;
        return new DecorationPass(0xE67B106BD490E329L, 7, 0, context -> {
            var placement = context.placement();
            placement.surface(3, NO_CEILING, (region, rng, x, y, z) -> {
                if (flowerDivisor > 1 && rng.nextInt(flowerDivisor) != 0) return false;
                int flower = SAVANNA_FLOWERS[rng.nextInt(SAVANNA_FLOWERS.length)];
                Block block = flower == 9 ? Blocks.yellow_flower
                    : flower == 11 ? Blocks.double_plant : Blocks.red_flower;
                int metadata = flower == 9 ? 0 : flower == 11 ? 1 : flower;
                return VanillaRecipes.patch(region, rng, x, Math.min(y, rng.nextInt(128)), z, block, metadata, 64);
            });
            placement.surface(15, NO_CEILING, (region, rng, x, y, z) -> {
                boolean tall = rng.nextInt(6) == 0;
                Block grass = tall ? Blocks.double_plant : Blocks.tallgrass;
                int metadata = tall ? 2 : 1;
                if (!tall && foliage != null && rng.nextInt(dry ? 3 : 2) == 0) {
                    grass = foliage;
                    boolean damp = y == TerrainSurface.SEA && nextToWater(region, x, y - 1, z);
                    metadata = damp ? 11 : 10; // Dampgrass at the shore, wheatgrass inland.
                }
                return VanillaRecipes
                    .patch(region, rng, x, Math.min(y, rng.nextInt(128)), z, grass, metadata, tall ? 64 : 128);
            });
            if (uplandGrass) {
                placement.surface(4, NO_CEILING, (region, rng, x, y, z) -> {
                    if (y <= 128 || !StructuralFeature.isAir(region, x, y, z)
                        || region.getBlock(x, y - 1, z) != Blocks.grass) return false;
                    boolean wheatgrass = foliage != null && rng.nextBoolean();
                    region.setBlock(x, y, z, wheatgrass ? foliage : Blocks.tallgrass, wheatgrass ? 10 : 1);
                    return true;
                });
            }
            if (context.random()
                .nextInt(3) == 0) {
                placement.surface(
                    4,
                    TerrainSurface.SEA + 1,
                    (region, rng, x, y, z) -> y == TerrainSurface.SEA && StructuralFeature.isAir(region, x, y, z)
                        && nextToWater(region, x, y - 1, z)
                        && placeSugarCane(region, x, y, z, region.getBlock(x, y - 1, z)));
            }
            if (plants != null) {
                placement.surface(
                    8,
                    TerrainSurface.SEA,
                    (region, rng, x, y, z) -> y == TerrainSurface.SEA - 1 && placeWaterReed(region, x, y, z, plants));
            }
        });
    }

    private static GroundSurface.Material oasisGrassPlant(Random random, Block foliage, Block flowers) {
        int choice = random.nextInt(16);
        if (choice == 0) return new GroundSurface.Material(Blocks.yellow_flower, 0);
        if (choice == 1 && flowers != null) return new GroundSurface.Material(flowers, 12);
        if (choice < 6 && foliage != null) return new GroundSurface.Material(foliage, 10);
        return new GroundSurface.Material(Blocks.tallgrass, 1);
    }

    public static DecorationPass oasisGroundCover(boolean desertSprouts) {
        boolean bop = Loader.isModLoaded("BiomesOPlenty");
        Block foliage = bop ? BOPCBlocks.foliage : null;
        Block flowers = bop ? BOPCBlocks.flowers : null;
        Block plants = bop ? BOPCBlocks.plants : null;
        return new DecorationPass(0x31B502A1F4D683C9L, 1, 0, context -> {
            var placement = context.placement();
            boolean dense = context.noise()
                .gradient(context.x() + 8, context.z() + 8, 70) > 0;
            placement.surface(dense ? 28 : 8, NO_CEILING, (region, rng, x, y, z) -> {
                if (!StructuralFeature.isAir(region, x, y, z) || region.getBlock(x, y - 1, z) != Blocks.grass)
                    return false;
                GroundSurface.Material plant = oasisGrassPlant(rng, foliage, flowers);
                region.setBlock(x, y, z, plant.block, plant.metadata);
                return true;
            });
            if (plants != null) placement.surface(dense ? 5 : 2, NO_CEILING, (region, rng, x, y, z) -> {
                if (!StructuralFeature.isAir(region, x, y, z) || region.getBlock(x, y - 1, z) != Blocks.sand)
                    return false;
                boolean tinyCactus = rng.nextInt(4) == 0;
                if (!tinyCactus && !desertSprouts) return false;
                region.setBlock(x, y, z, plants, tinyCactus ? 12 : 2); // Tiny Cactus or Desert Sprouts
                return true;
            });

            for (int attempt = 0; attempt < 20; attempt++) {
                int x = context.x() + context.random()
                    .nextInt(16);
                int z = context.z() + context.random()
                    .nextInt(16);
                int elevation = placement.elevationAt(x, z);
                if (plants != null && elevation == TerrainSurface.SEA - 2) {
                    placement.surfaceAt(
                        x,
                        z,
                        NO_CEILING,
                        (region, rng, bx, y, bz) -> placeWaterReed(region, bx, y, bz, plants));
                }
                if (elevation != TerrainSurface.SEA - 1) continue;
                placement.surfaceAt(x, z, NO_CEILING, (region, rng, bx, y, bz) -> {
                    if (!StructuralFeature.isAir(region, bx, y, bz) || !nextToWater(region, bx, y - 1, bz))
                        return false;
                    Block soil = region.getBlock(bx, y - 1, bz);
                    if (soil == Blocks.grass && foliage != null && rng.nextBoolean()) {
                        region.setBlock(bx, y, bz, foliage, 11); // Dampgrass
                        return true;
                    }
                    return placeSugarCane(region, bx, y, bz, soil);
                });
            }
        });
    }

    private static boolean placeWaterReed(DetachedGenerationRegion region, int x, int waterY, int z, Block plants) {
        if (region.getBlock(x, waterY, z) != Blocks.water || !StructuralFeature.isAir(region, x, waterY + 1, z))
            return false;
        region.setBlock(x, waterY + 1, z, plants, 14); // BOP Water Reeds
        return true;
    }

    private static boolean placeSugarCane(DetachedGenerationRegion region, int x, int y, int z, Block soil) {
        if (soil != Blocks.grass && soil != Blocks.dirt && soil != Blocks.sand) return false;
        region.setBlock(x, y, z, Blocks.reeds, 0);
        if (StructuralFeature.isAir(region, x, y + 1, z)) region.setBlock(x, y + 1, z, Blocks.reeds, 0);
        return true;
    }

    private static boolean nextToWater(DetachedGenerationRegion region, int x, int y, int z) {
        return region.getBlock(x - 1, y, z)
            .getMaterial() == Material.water
            || region.getBlock(x + 1, y, z)
                .getMaterial() == Material.water
            || region.getBlock(x, y, z - 1)
                .getMaterial() == Material.water
            || region.getBlock(x, y, z + 1)
                .getMaterial() == Material.water;
    }

    public static DecorationRecipe sparsePlainsCacti() {
        return DecorationRecipes.scatter(6, 0, 160, 95, SAND_CACTUS);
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

    private static void acaciaGroves(PeriodicNoise noise, boolean forest, double wavelengthScale, int x, int z,
        Random random, Placement placement) {
        double patch = forest ? noise.gradient(x + 1000, z, 150 * wavelengthScale)
            : noise.gradient(x, z, 180 * wavelengthScale);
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
        if (!forest || grove) placement.scatter(6, 0, 160, forest ? 120 : 160, CACTUS);
        else if (patch > 0.25) placement.surface(6 + random.nextInt(2), 120, CACTUS);
    }

    private static boolean sparseTree(PeriodicNoise noise, int x, int z, Random random) {
        int denominator = 3 - (int) (noise.gradient(x, z, 100) * 7);
        return denominator < 1 || random.nextInt(denominator) == 0;
    }

}
