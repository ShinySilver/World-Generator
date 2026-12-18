package com.irythill.rwg3.world.decorations.features;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;

import com.cardinalstar.cubicchunks.api.worldgen.DetachedGenerationRegion;
import com.github.bsideup.jabel.Desugar;

/** The ordinary vanilla oak and birch shapes and RWG2's branched oak. */
public enum BroadleafFeature implements StructuralFeature {

    OAK,
    BIRCH,
    BRANCHED_OAK;

    @Override
    public boolean generate(DetachedGenerationRegion region, Random random, int x, int y, int z) {
        Block soil = region.getBlock(x, y - 1, z);
        if (soil != Blocks.grass && soil != Blocks.dirt) return false;
        if (this == BRANCHED_OAK) return branchedOak(region, new Random(random.nextLong()), x, y, z);

        int wood = this == OAK ? 0 : 2;
        int height = (this == OAK ? 4 : 5) + random.nextInt(3);
        for (int dy = 0; dy <= height + 1; dy++) {
            int radius = dy == 0 ? 0 : dy >= height - 1 ? 2 : 1;
            for (int dx = -radius; dx <= radius; dx++) for (int dz = -radius; dz <= radius; dz++) {
                if (!clear(region, x + dx, y + dy, z + dz)) return false;
            }
        }

        for (int dy = height - 3; dy <= height; dy++) {
            int radius = 1 - (dy - height) / 2;
            for (int dx = -radius; dx <= radius; dx++) for (int dz = -radius; dz <= radius; dz++) {
                if (Math.abs(dx) == radius && Math.abs(dz) == radius && (random.nextInt(2) == 0 || dy == height))
                    continue;
                region.setBlock(x + dx, y + dy, z + dz, Blocks.leaves, wood);
            }
        }
        for (int dy = 0; dy < height; dy++) region.setBlock(x, y + dy, z, Blocks.log, wood);
        return true;
    }

    private static boolean branchedOak(DetachedGenerationRegion region, Random random, int x, int y, int z) {
        int limit = 7 + random.nextInt(7);
        for (int dy = 0; dy < limit; dy++) {
            if (clear(region, x, y + dy, z)) continue;
            if (dy < 6) return false;
            limit = dy;
            break;
        }
        int trunkTop = y + (int) (limit * 0.618);
        int nodesPerLayer = (int) (1.382 + Math.pow(limit / 13.0, 2));
        int crownBase = limit - 5;
        List<Crown> crowns = new ArrayList<>();
        crowns.add(new Crown(x, y + crownBase, z, trunkTop));
        for (int layer = crownBase; layer >= limit * 0.3; layer--) {
            double half = limit / 2.0;
            double radius = Math.sqrt(half * half - (half - layer) * (half - layer)) / 2;
            int leafY = y + layer - 1;
            for (int node = 0; node < nodesPerLayer; node++) {
                double distance = radius * (random.nextFloat() + 0.328);
                double angle = random.nextFloat() * 2 * Math.PI;
                int leafX = x + rounded(Math.sin(angle) * distance);
                int leafZ = z + rounded(Math.cos(angle) * distance);
                int branchY = Math.min(trunkTop, leafY - (int) Math.ceil(Math.hypot(leafX - x, leafZ - z) * 0.381));
                if (line(region, leafX, leafY, leafZ, leafX, leafY + 5, leafZ, false)
                    && line(region, x, branchY, z, leafX, leafY, leafZ, false))
                    crowns.add(new Crown(leafX, leafY, leafZ, branchY));
            }
        }
        for (Crown crown : crowns) makeCrown(region, crown);
        line(region, x, y, z, x, trunkTop, z, true);
        for (Crown crown : crowns) {
            if (crown.branchY - y >= limit * 0.2) line(region, x, crown.branchY, z, crown.x, crown.y, crown.z, true);
        }
        return true;
    }

    private static void makeCrown(DetachedGenerationRegion region, Crown crown) {
        for (int dy = 0; dy < 5; dy++) {
            int radius = dy == 0 || dy == 4 ? 2 : 3;
            for (int dx = -radius; dx <= radius; dx++) for (int dz = -radius; dz <= radius; dz++) {
                if (Math.hypot(Math.abs(dx) + 0.5, Math.abs(dz) + 0.5) <= radius
                    && clear(region, crown.x + dx, crown.y + dy, crown.z + dz))
                    region.setBlock(crown.x + dx, crown.y + dy, crown.z + dz, Blocks.leaves, 0);
            }
        }
    }

    private static boolean line(DetachedGenerationRegion region, int x, int y, int z, int endX, int endY, int endZ,
        boolean place) {
        int dx = endX - x;
        int dy = endY - y;
        int dz = endZ - z;
        int steps = Math.max(Math.abs(dy), Math.max(Math.abs(dx), Math.abs(dz)));
        if (steps == 0) return true;
        for (int step = 0; step <= steps; step++) {
            double progress = (double) step / steps;
            int bx = x + rounded(dx * progress);
            int by = y + rounded(dy * progress);
            int bz = z + rounded(dz * progress);
            if (place) {
                int horizontal = Math.max(Math.abs(bx - x), Math.abs(bz - z));
                int axis = horizontal == 0 ? 0 : Math.abs(bx - x) == horizontal ? 4 : 8;
                region.setBlock(bx, by, bz, Blocks.log, axis);
            } else if (!clear(region, bx, by, bz)) return false;
        }
        return true;
    }

    private static boolean clear(DetachedGenerationRegion region, int x, int y, int z) {
        Material material = region.getBlock(x, y, z)
            .getMaterial();
        return material == Material.air || material == Material.leaves;
    }

    private static int rounded(double offset) {
        return (int) Math.floor(offset + 0.5);
    }

    @Desugar
    private record Crown(int x, int y, int z, int branchY) {}
}
