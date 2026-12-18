package com.irythill.rwg3.world.decorations.features;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;

import com.cardinalstar.cubicchunks.api.worldgen.DetachedGenerationRegion;

public final class PlantFeatures {

    private PlantFeatures() {}

    public static boolean oakShrub(DetachedGenerationRegion region, Random random, int x, int y, int z) {
        Block ground = region.getBlock(x, y - 1, z);
        if ((ground != Blocks.grass && ground != Blocks.dirt) || !StructuralFeature.isAir(region, x, y, z))
            return false;

        region.setBlock(x, y, z, Blocks.log, 0);
        for (int dy = 0; dy <= 2; dy++) {
            int radius = 2 - dy;
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.abs(dx) == radius && Math.abs(dz) == radius && !random.nextBoolean()) continue;
                    if (StructuralFeature.isAir(region, x + dx, y + dy, z + dz))
                        region.setBlock(x + dx, y + dy, z + dz, Blocks.leaves, 0);
                }
            }
        }
        return true;
    }

    public static boolean pumpkinPatch(DetachedGenerationRegion region, Random random, int x, int y, int z) {
        boolean placed = false;
        for (int i = 0; i < 64; i++) {
            int bx = x + random.nextInt(8) - random.nextInt(8);
            int by = y + random.nextInt(4) - random.nextInt(4);
            int bz = z + random.nextInt(8) - random.nextInt(8);
            if (StructuralFeature.isAir(region, bx, by, bz) && region.getBlock(bx, by - 1, bz) == Blocks.grass) {
                region.setBlock(bx, by, bz, Blocks.pumpkin, random.nextInt(4));
                placed = true;
            }
        }
        return placed;
    }

    public static boolean pumpkin(DetachedGenerationRegion region, Random random, int x, int y, int z) {
        if (region.getBlock(x, y - 1, z) != Blocks.grass) return false;
        region.setBlock(x, y, z, Blocks.pumpkin, random.nextInt(4));
        return true;
    }

}
