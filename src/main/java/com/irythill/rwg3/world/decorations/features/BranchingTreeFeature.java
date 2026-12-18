package com.irythill.rwg3.world.decorations.features;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;

import com.cardinalstar.cubicchunks.api.worldgen.DetachedGenerationRegion;

/** RWG2's small, tall and fat branching tree shapes. */
public final class BranchingTreeFeature implements StructuralFeature {

    private final int wood;
    private final int height;
    private final int rootHeight;
    private final float branchLength;
    private final int branches;
    private final float branchPitch;
    private final float branchPitchRange;
    private final boolean fat;

    public BranchingTreeFeature(int wood, int height, int rootHeight, float branchLength, int branches,
        float branchPitchRange) {
        this(wood, height, rootHeight, branchLength, branches, 0.32f, branchPitchRange, false);
    }

    public static BranchingTreeFeature fat(int height, int rootHeight, float branchLength, int branches,
        float branchPitch, float branchPitchRange) {
        return new BranchingTreeFeature(
            3,
            height,
            rootHeight,
            branchLength,
            branches,
            branchPitch,
            branchPitchRange,
            true);
    }

    private BranchingTreeFeature(int wood, int height, int rootHeight, float branchLength, int branches,
        float branchPitch, float branchPitchRange, boolean fat) {
        this.wood = wood;
        this.height = height;
        this.rootHeight = rootHeight;
        this.branchLength = branchLength;
        this.branches = branches;
        this.branchPitch = branchPitch;
        this.branchPitchRange = branchPitchRange;
        this.fat = fat;
    }

    @Override
    public boolean generate(DetachedGenerationRegion region, Random random, int x, int y, int z) {
        Block ground = region.getBlock(x, y - 1, z);
        if ((ground != Blocks.grass && ground != Blocks.dirt && !(fat && ground == Blocks.sand))
            || !TreePlacement.hasDryTrunkStart(region, x, y, z)) return false;

        float rotation = fat ? random.nextFloat() * 360 : 0;
        if (rootHeight > 0) {
            int spread = fat ? 50 : 80;
            for (int root = 0; root < (fat ? 5 : 3); root++) {
                double angle = Math.toRadians(120 * root - spread / 2 + random.nextInt(spread) + rotation);
                float outward = 1.6f + random.nextFloat() * 0.1f;
                branch(region, x, y + rootHeight, z, angle, 2 - outward, 1 - outward, rootHeight * (fat ? 1.8f : 1.7f));
            }
        }

        for (int dy = rootHeight - (fat ? 2 : 0); dy < height + (fat ? 2 : 0); dy++) {
            region.setBlock(x, y + dy, z, Blocks.log, wood);
            if (fat) region.setBlock(x + 1, y + dy, z + 1, Blocks.log, wood);
        }

        int spread = fat ? 80 : 120;
        for (int limb = 0; limb < branches; limb++) {
            double angle = Math.toRadians(spread * limb - spread / 2 + random.nextInt(spread));
            double outward = branchPitch + random.nextFloat() * branchPitchRange;
            double up = 1 - outward;
            branch(region, x, y + height, z, angle, outward, up, branchLength);
            double endX = Math.cos(angle) * outward * branchLength;
            double endZ = Math.sin(angle) * outward * branchLength;
            double endY = up * branchLength;
            if (fat) {
                int dx = (int) endX;
                int dy = (int) endY;
                int dz = (int) endZ;
                for (int crown = 0; crown < 2; crown++) {
                    crown(
                        region,
                        random,
                        x + dx - 2 + random.nextInt(5),
                        y + height + dy + random.nextInt(2),
                        z + dz - 2 + random.nextInt(5),
                        4);
                }
                crown(region, random, x + (int) (dx * 0.8), y + height + (int) (dy * 0.8), z + (int) (dz * 0.8), 3);
            } else {
                crown(region, random, x + offset(endX), y + height + offset(endY), z + offset(endZ), 4);
            }
        }
        return true;
    }

    private void branch(DetachedGenerationRegion region, int x, int y, int z, double angle, double outward, double up,
        float length) {
        double dx = Math.cos(angle) * outward;
        double dz = Math.sin(angle) * outward;
        for (int step = 0; step < length; step++) {
            region.setBlock(x + offset(dx * step), y + offset(up * step), z + offset(dz * step), Blocks.log, wood);
        }
    }

    private static int offset(double displacement) {
        // Round offsets from the anchor so the shape is independent of its position in the world.
        return (int) Math.floor(displacement + 0.5);
    }

    private void crown(DetachedGenerationRegion region, Random random, int x, int y, int z, int size) {
        int width = (int) ((size - 1) * 1.5);
        for (int dx = -width; dx <= width; dx++) {
            for (int dy = 1 - size + (fat ? 1 : 0); dy < size; dy++) {
                for (int dz = -width; dz <= width; dz++) {
                    double distance = (Math.abs(dx) + Math.abs(dz)) / 1.5 + Math.abs(dy);
                    if (distance > size || (distance > size - 0.5 && !random.nextBoolean())) continue;
                    if (distance < (fat ? 1.3 : 0.6)) region.setBlock(x + dx, y + dy, z + dz, Blocks.log, wood);
                    else if (StructuralFeature.isAir(region, x + dx, y + dy, z + dz))
                        region.setBlock(x + dx, y + dy, z + dz, Blocks.leaves, wood);
                }
            }
        }
    }
}
