package com.irythill.rwg3.world.decorations.features;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;

import com.cardinalstar.cubicchunks.api.worldgen.DetachedGenerationRegion;

public final class PalmFeature implements StructuralFeature {

    private static final int[] LEAVES = new int[] { 1, 0, 0, 2, 0, 0, 3, -1, 0, 3, -2, 0, -1, 0, 0, -2, 0, 0, -3, -1, 0,
        -3, -2, 0, 0, 0, 1, 0, 0, 2, 0, -1, 3, 0, -2, 3, 0, 0, -1, 0, 0, -2, 0, -1, -3, 0, -2, -3, 0, 1, 0, 1, 1, 1, -1,
        1, -1, -1, 1, 1, 1, 1, -1, 1, 2, 0, -1, 2, 0, 0, 2, 1, 0, 2, -1, 2, 3, 0, 3, 3, 0, 4, 2, 0, -2, 3, 0, -3, 3, 0,
        -4, 2, 0, 0, 3, 2, 0, 3, 3, 0, 2, 4, 0, 3, -2, 0, 3, -3, 0, 2, -4, 2, 2, -2, -2, 2, 2, -2, 2, -2, 2, 2, 2, 3, 2,
        -3, -3, 2, 3, -3, 2, -3, 3, 2, 3 };

    private static final int[] COCOAS = new int[] { 2, 0, -2, 1, 1, 1, -2, 0, 0, 0, -2, -1, 3, -1, -2, 0 };

    public PalmFeature() {}

    @Override
    public boolean generate(DetachedGenerationRegion world, Random rand, int x, int y, int z) {
        return generate(world, rand, x, y, z, Blocks.log, 15, Blocks.leaves, 7);
    }

    public boolean generate(DetachedGenerationRegion world, Random rand, int x, int y, int z, Block trunk,
        int trunkMeta, Block foliage, int foliageMeta) {
        if (!TreePlacement.hasDryTrunkStart(world, x, y, z)) return false;
        Block b = world.getBlock(x, y - 1, z);
        if (b != Blocks.grass && b != Blocks.dirt && b != Blocks.sand) {
            return false;
        }

        double horDir = rand.nextInt(4) * 90 - 180;
        float verDir = 0.3f + rand.nextFloat() * 0.4f, length = 15f, posX = 0, posY = 0, posZ = 0, c = 0f, loss = 0f;

        float velY = 1f - verDir;

        float velX = (float) Math.cos(horDir * Math.PI / 180D) * verDir;
        float velZ = (float) Math.sin(horDir * Math.PI / 180D) * verDir;

        while (c < length) {
            world.setBlock(x + (int) posX, y + (int) posY, z + (int) posZ, trunk, trunkMeta);

            if (c < length - 3) {
                loss = Math.abs(velX) + Math.abs(velZ);
                posX += velX *= 0.9f;
                posZ += velZ *= 0.9f;
                loss = loss - (Math.abs(velX) + Math.abs(velZ));
                posY += velY += loss;
            } else {
                posY += velY;
            }

            c += 1f;
        }

        x += (int) posX;
        y += (int) posY - 1;
        z += (int) posZ;

        for (int j = 0; j < LEAVES.length; j += 3) {
            world.setBlock(x + LEAVES[j], y + LEAVES[j + 1], z + LEAVES[j + 2], foliage, foliageMeta);
        }

        for (int k = 0; k < COCOAS.length; k += 4) {
            if (trunk == Blocks.log && rand.nextInt(20) == 0) {
                world
                    .setBlock(x + COCOAS[k + 1], y + COCOAS[k + 2], z + COCOAS[k + 3], Blocks.cocoa, COCOAS[k + 0] + 8);
            }
        }

        return true;
    }

}
