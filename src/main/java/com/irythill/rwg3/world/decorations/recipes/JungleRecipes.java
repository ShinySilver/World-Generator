package com.irythill.rwg3.world.decorations.recipes;

import static com.irythill.rwg3.world.decorations.features.TreeFeatures.SMALL_JUNGLE_TREE;

import java.util.Random;

import net.minecraft.init.Blocks;
import net.minecraft.world.gen.feature.WorldGenMegaJungle;
import net.minecraft.world.gen.feature.WorldGenTrees;

import com.github.bsideup.jabel.Desugar;
import com.irythill.rwg3.utils.PeriodicNoise;
import com.irythill.rwg3.world.decorations.features.BlobFeature;
import com.irythill.rwg3.world.decorations.features.BranchingTreeFeature;
import com.irythill.rwg3.world.decorations.features.PlantFeatures;
import com.irythill.rwg3.world.decorations.features.StructuralFeature;
import com.irythill.rwg3.world.decorations.recipes.DecorationRecipe.Placement;
import com.irythill.rwg3.world.hexgrid.World;
import com.irythill.rwg3.world.terrain.DetachedFeatureWorld;

public final class JungleRecipes {

    private static final int NO_CEILING = Integer.MAX_VALUE;
    private static final int TREE_SPACING = 12;
    private static final int CELLS = (int) Math.round(World.BLOCK_WIDTH / (TREE_SPACING / Math.sqrt(2)));
    private static final double CELL_SIZE = World.BLOCK_WIDTH / CELLS;
    private static final int NEIGHBOR_CELLS = (int) Math.ceil(TREE_SPACING / CELL_SIZE);
    private static final StructuralFeature MOSSY_BOULDER = new BlobFeature(Blocks.mossy_cobblestone);
    private static final StructuralFeature RAINFOREST_TREE = (region, rng, x, y, z) -> BranchingTreeFeature
        .fat(15 + rng.nextInt(15), 4 + rng.nextInt(2), 14, 3, 0.2f, 0.25f)
        .generate(region, rng, x, y, z);
    private static final StructuralFeature LARGE_REDWOOD = (region, rng, x, y, z) -> BranchingTreeFeature
        .fat(20 + rng.nextInt(8), 7 + rng.nextInt(2), 23, 7, 0.22f, 0.2f)
        .generate(region, rng, x, y, z);

    private final long rainforestSeed;
    private final PeriodicNoise noise;

    JungleRecipes(long seed, PeriodicNoise noise) {
        this.rainforestSeed = seed ^ 0x3C6EF372FE94F82BL;
        this.noise = noise;
    }

    public static DecorationRecipe spacedCanopyTrees() {
        return context -> {
            var seed = context.seed();
            var noise = context.noise();
            var x = context.x();
            var z = context.z();
            var placement = context.placement();
            placement.surface(2, NO_CEILING, MOSSY_BOULDER);
            new JungleRecipes(seed, noise).rainforestTrees(x, z, placement);
        };
    }

    public static DecorationRecipe shrubsAndJungleTrees() {
        return context -> {
            var placement = context.placement();
            placement.surface(2, NO_CEILING, (region, rng, bx, y, bz) -> {
                if (y >= 100 && rng.nextInt(3) != 0) return false;
                if (rng.nextInt(5) == 0) return PlantFeatures.oakShrub(region, rng, bx, y, bz);
                var generator = rng.nextInt(3) == 0 ? new WorldGenMegaJungle(false, 5, 10, 3, 3)
                    : new WorldGenTrees(false, 3 + rng.nextInt(5), 3, 3, true);
                return DetachedFeatureWorld.generateVanilla(generator, region, rng, bx, y, bz);
            });
        };
    }

    public static DecorationRecipe branchingTreeGroves() {
        return context -> {
            var seed = context.seed();
            var noise = context.noise();
            var x = context.x();
            var z = context.z();
            var random = context.random();
            var placement = context.placement();
            new JungleRecipes(seed, noise).redwoodJungle(x, z, random, placement);
        };
    }

    private void redwoodJungle(int x, int z, Random random, Placement placement) {
        placement.surface(2, NO_CEILING, MOSSY_BOULDER);
        if (random.nextInt(50) == 0) placement.surface(1, 5, 110, LARGE_REDWOOD);

        int attempts = (int) Math.ceil(noise.gradient(x, z, 80) * 34 + 10);
        placement.surface(attempts, 2, NO_CEILING, (region, rng, bx, y, bz) -> {
            if (rng.nextInt(3) != 0) return false;
            BranchingTreeFeature tree = rng.nextInt(24) == 0
                ? BranchingTreeFeature.fat(14 + rng.nextInt(8), 5 + rng.nextInt(2), 16, 5, 0.32f, 0.1f)
                : new BranchingTreeFeature(3, 3 + rng.nextInt(7), 3 + rng.nextInt(2), 9, 3, 0.1f);
            return tree.generate(region, rng, bx, y, bz);
        });
        placement.surface(
            3,
            NO_CEILING,
            (region, rng, bx, y, bz) -> rng.nextInt(10) == 0 ? SMALL_JUNGLE_TREE.generate(region, rng, bx, y, bz)
                : PlantFeatures.oakShrub(region, rng, bx, y, bz));
    }

    private void rainforestTrees(int x, int z, Placement placement) {
        // Each candidate belongs to the source column containing its trunk.
        int endCellZ = (int) Math.ceil((z + 16) / CELL_SIZE);
        int endCellX = (int) Math.ceil((x + 16) / CELL_SIZE);
        for (int cz = cell(z); cz < endCellZ; cz++) {
            for (int cx = cell(x); cx < endCellX; cx++) {
                for (int round = 0; round < 2; round++) {
                    Candidate tree = candidate(cx, cz, round);
                    if (tree.x >= x && tree.x < x + 16
                        && tree.z >= z
                        && tree.z < z + 16
                        && accepted(tree, cx, cz, round))
                        placement.surfaceAt(tree.x, tree.z, NO_CEILING, RAINFOREST_TREE);
                }
            }
        }
    }

    private boolean accepted(Candidate tree, int cx, int cz, int round) {
        if (round == 1 && !clearOfFirstRound(tree, cx, cz)) return false;
        // Only a higher-priority eligible candidate in this round can suppress this one.
        for (int nz = cz - NEIGHBOR_CELLS; nz <= cz + NEIGHBOR_CELLS; nz++) {
            for (int nx = cx - NEIGHBOR_CELLS; nx <= cx + NEIGHBOR_CELLS; nx++) {
                if (nx == cx && nz == cz) continue;
                Candidate neighbor = candidate(nx, nz, round);
                int priority = Long.compareUnsigned(neighbor.priority, tree.priority);
                boolean precedes = priority < 0 || priority == 0 && (nz < cz || nz == cz && nx < cx);
                if (precedes && tree.overlaps(neighbor) && (round == 0 || clearOfFirstRound(neighbor, nx, nz)))
                    return false;
            }
        }
        return true;
    }

    private boolean clearOfFirstRound(Candidate tree, int cx, int cz) {
        for (int nz = cz - NEIGHBOR_CELLS; nz <= cz + NEIGHBOR_CELLS; nz++) {
            for (int nx = cx - NEIGHBOR_CELLS; nx <= cx + NEIGHBOR_CELLS; nx++) {
                Candidate earlier = candidate(nx, nz, 0);
                if (tree.overlaps(earlier) && accepted(earlier, nx, nz, 0)) return false;
            }
        }
        return true;
    }

    private Candidate candidate(int cx, int cz, int round) {
        long hash = PeriodicNoise
            .hash(rainforestSeed ^ (round * 0x9E3779B97F4A7C15L), Math.floorMod(cx, CELLS), Math.floorMod(cz, CELLS));
        int x = (int) Math.floor((cx + PeriodicNoise.unit(hash)) * CELL_SIZE);
        long zHash = PeriodicNoise.scramble(hash);
        int z = (int) Math.floor((cz + PeriodicNoise.unit(zHash)) * CELL_SIZE);
        return new Candidate(x, z, PeriodicNoise.scramble(zHash));
    }

    private static int cell(int block) {
        return (int) Math.floor(block / CELL_SIZE);
    }

    @Desugar
    private record Candidate(int x, int z, long priority) {

        boolean overlaps(Candidate other) {
            int dx = x - other.x;
            int dz = z - other.z;
            return dx * dx + dz * dz < TREE_SPACING * TREE_SPACING;
        }
    }
}
