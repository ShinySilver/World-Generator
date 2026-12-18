package com.irythill.rwg3.world.decorations.features;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;

import com.cardinalstar.cubicchunks.api.worldgen.DetachedGenerationRegion;

/** Detached forms of RWG2's DecoSmallSpruce and the height-four DecoPineTree. */
public final class TieredConifers {

    private TieredConifers() {}

    public static boolean spruce(DetachedGenerationRegion region, Random random, int x, int y, int z, int size) {
        if (!canRoot(region, x, y, z)) return false;
        int leaves = random.nextInt(2);
        int start = size == 2 ? 1 + random.nextInt(2) : 1;
        int broadLayers = size == 2 ? 3 : size == 1 ? 2 : 0;
        int narrowLayers = size == 2 ? 3 : 2;
        for (int i = 0; i < start; i++) region.setBlock(x, y++, z, Blocks.log, 0);
        for (int i = 0; i < broadLayers; i++) {
            for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
                int edge = Math.max(Math.abs(dx), Math.abs(dz));
                if (Math.abs(dx) + Math.abs(dz) < 4 && (edge < 2 || random.nextInt(4) != 0))
                    region.setBlock(x + dx, y, z + dz, Blocks.leaves, leaves);
            }
            region.setBlock(x, y++, z, Blocks.log, 0);
        }
        for (int i = 0; i < narrowLayers; i++) {
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                if (Math.abs(dx) + Math.abs(dz) < 2 || random.nextInt(4) != 0)
                    region.setBlock(x + dx, y, z + dz, Blocks.leaves, leaves);
            }
            if (i == 0) cross(region, x, y, z, 2, leaves);
            region.setBlock(x, y++, z, Blocks.log, 0);
        }
        region.setBlock(x, y, z, Blocks.log, 0);
        cross(region, x, y, z, 1, leaves);
        region.setBlock(x, y + 1, z, Blocks.leaves, leaves);
        region.setBlock(x, y + 2, z, Blocks.leaves, leaves);
        return true;
    }

    public static boolean pine(DetachedGenerationRegion region, Random random, int x, int y, int z, int leaves) {
        int height = 8 + random.nextInt(8);
        int crownBase = 4 + random.nextInt(4);
        int maxRadius = 2 + random.nextInt(2);
        if (!canRoot(region, x, y, z)) return false;
        for (int dy = 0; dy <= height + 1; dy++) {
            int radius = dy < crownBase ? 0 : maxRadius;
            for (int dx = -radius; dx <= radius; dx++) for (int dz = -radius; dz <= radius; dz++) {
                Block block = region.getBlock(x + dx, y + dy, z + dz);
                if (block != Blocks.air && block.getMaterial() != Material.leaves && block != Blocks.snow_layer)
                    return false;
            }
        }

        int radius = random.nextInt(2);
        int tier = 1;
        int resetRadius = 0;
        for (int dy = height; dy >= crownBase; dy--) {
            for (int dx = -radius; dx <= radius; dx++) for (int dz = -radius; dz <= radius; dz++) {
                if (radius == 0 || Math.abs(dx) != radius || Math.abs(dz) != radius)
                    region.setBlock(x + dx, y + dy, z + dz, Blocks.leaves, leaves);
            }
            if (radius >= tier) {
                radius = resetRadius;
                resetRadius = 1;
                tier = Math.min(tier + 1, maxRadius);
            } else radius++;
        }
        int trunkHeight = height - random.nextInt(3);
        for (int dy = 0; dy < trunkHeight; dy++) region.setBlock(x, y + dy, z, Blocks.log, 0);
        return true;
    }

    private static boolean canRoot(DetachedGenerationRegion region, int x, int y, int z) {
        Block soil = region.getBlock(x, y - 1, z);
        return (soil == Blocks.grass || soil == Blocks.dirt) && TreePlacement.hasDryTrunkStart(region, x, y, z);
    }

    private static void cross(DetachedGenerationRegion region, int x, int y, int z, int radius, int leaves) {
        region.setBlock(x + radius, y, z, Blocks.leaves, leaves);
        region.setBlock(x - radius, y, z, Blocks.leaves, leaves);
        region.setBlock(x, y, z + radius, Blocks.leaves, leaves);
        region.setBlock(x, y, z - radius, Blocks.leaves, leaves);
    }
}
