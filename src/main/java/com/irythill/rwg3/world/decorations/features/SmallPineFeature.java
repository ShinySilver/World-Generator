package com.irythill.rwg3.world.decorations.features;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;

import com.cardinalstar.cubicchunks.api.worldgen.DetachedGenerationRegion;

public final class SmallPineFeature implements StructuralFeature {

    private final int startHeight;
    private final int treeSize;
    private final int metadata;
    private final boolean large;

    public SmallPineFeature(int startHeight, int treeSize) {
        this(startHeight, treeSize, 1);
    }

    public SmallPineFeature(int startHeight, int treeSize, int metadata) {
        this(startHeight, treeSize, metadata, false);
    }

    private SmallPineFeature(int startHeight, int treeSize, int metadata, boolean large) {
        this.startHeight = startHeight;
        this.treeSize = treeSize;
        this.metadata = metadata;
        this.large = large;
    }

    /** RWG2 DecoLargePine shares the small pine's crown algorithm and adds buttresses. */
    public static SmallPineFeature large(int startHeight, int treeSize, int metadata) {
        return new SmallPineFeature(startHeight, treeSize, metadata, true);
    }

    @Override
    public boolean generate(DetachedGenerationRegion region, Random random, int x, int y, int z) {
        if (!isDry(region.getBlock(x, y - 1, z)) || !isDry(region.getBlock(x, y, z))
            || !isDry(region.getBlock(x, y + 1, z))) return false;
        Block ground = region.getBlock(x, y - 1, z);
        if (ground != Blocks.grass && ground != Blocks.dirt) return false;
        if (large) {
            buttress(region, random, x + 1, y, z);
            buttress(region, random, x - 1, y, z);
            buttress(region, random, x, y, z + 1);
            buttress(region, random, x, y, z - 1);
        }
        for (int i = 0; i < startHeight; i++) {
            region.setBlock(x, y, z, Blocks.log, metadata);
            if (large && i > 5 && random.nextInt(7) == 0) {
                int dx = random.nextInt(3) - 1;
                int dz = random.nextInt(3) - 1;
                if ((dx | dz) == 0) {
                    dx = random.nextInt(3) - 1;
                    dz = random.nextInt(3) - 1;
                }
                buildBranch(region, x, y, z, dx, dz, 1, 1);
            }
            y++;
        }
        int previousX = 0, previousZ = 0;
        for (int i = 0; i < treeSize; i++) {
            if ((!large || random.nextInt(i > 2 && i < treeSize - 12 ? 2 : 1) == 0) && i < treeSize - 2) {
                int dx = -1 + random.nextInt(3), dz = -1 + random.nextInt(3);
                if (dx == 0 && dz == 0) {
                    dx = -1 + random.nextInt(3);
                    dz = -1 + random.nextInt(3);
                }
                if (previousX == dx && random.nextBoolean()) dx = -dx;
                if (previousZ == dz && random.nextBoolean()) dz = -dz;
                previousX = dx;
                previousZ = dz;
                int length = large ? i < treeSize - 12 && i > 3 ? 3 : i < treeSize - 8 ? 2 : 1
                    : i < treeSize - 10 ? 2 : 1;
                if (length == 3 && Math.abs(dx) + Math.abs(dz) == 2) length = 2;
                buildBranch(region, x, y, z, dx, dz, length, i < treeSize - (large ? 5 : 6) ? 2 : 1);
            }
            region.setBlock(x, y, z, Blocks.log, metadata);
            if (i < treeSize - 2) {
                if (random.nextBoolean()) buildLeaves(region, x, y, z + 1);
                if (random.nextBoolean()) buildLeaves(region, x, y, z - 1);
                if (random.nextBoolean()) buildLeaves(region, x + 1, y, z);
                if (random.nextBoolean()) buildLeaves(region, x - 1, y, z);
            }
            y++;
        }
        buildLeaves(region, x, y - 1, z + 1);
        buildLeaves(region, x, y - 1, z - 1);
        buildLeaves(region, x + 1, y - 1, z);
        buildLeaves(region, x - 1, y - 1, z);
        buildLeaves(region, x, y, z);
        return true;
    }

    private void buildBranch(DetachedGenerationRegion region, int x, int y, int z, int dx, int dz, int logLength,
        int leafSize) {
        for (int ox = -1; ox <= 1; ox++) for (int oz = -1; oz <= 1; oz++) for (int oy = 0; oy < 2; oy++) {
            if (Math.abs(ox) + Math.abs(oz) + Math.abs(oy) < leafSize + 1)
                buildLeaves(region, x + ox + dx * logLength, y + oy, z + oz + dz * logLength);
        }
        for (int length = 1; length <= logLength; length++)
            region.setBlock(x + dx * length, y, z + dz * length, Blocks.log, metadata);
    }

    private void buttress(DetachedGenerationRegion region, Random random, int x, int y, int z) {
        int baseHeight = (startHeight + 3) / 4;
        int height = baseHeight + random.nextInt(2 * baseHeight);
        for (int dy = -1; dy < height; dy++) region.setBlock(x, y + dy, z, Blocks.log, metadata | 12);
    }

    private void buildLeaves(DetachedGenerationRegion region, int x, int y, int z) {
        if (region.getBlock(x, y, z)
            .getMaterial() == Material.air) region.setBlock(x, y, z, Blocks.leaves, metadata);
    }

    private static boolean isDry(Block block) {
        Material material = block.getMaterial();
        return material != Material.water && material != Material.ice;
    }
}
