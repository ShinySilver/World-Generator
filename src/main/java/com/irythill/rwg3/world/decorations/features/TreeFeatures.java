package com.irythill.rwg3.world.decorations.features;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;

import com.cardinalstar.cubicchunks.api.worldgen.DetachedGenerationRegion;
import com.irythill.rwg3.world.biome.BiomeCatalog.TreeMaterials;

public final class TreeFeatures {

    public static final StructuralFeature SMALL_JUNGLE_TREE = (region, rng, x, y,
        z) -> new BranchingTreeFeature(3, 1 + rng.nextInt(4), 0, 5, 2, 0.14f).generate(region, rng, x, y, z);

    private TreeFeatures() {}

    public static boolean canopy(DetachedGenerationRegion region, Random random, int x, int y, int z, int height,
        int radius, int wood) {
        return canopy(region, random, x, y, z, height, radius, wood, null);
    }

    public static boolean canopy(DetachedGenerationRegion region, Random random, int x, int y, int z, int height,
        int radius, int wood, TreeMaterials palette) {
        Block trunk = palette == null ? Blocks.log : palette.trunk().block;
        int trunkMeta = palette == null ? wood : palette.trunk().metadata;
        Block leaves = palette == null ? Blocks.leaves : palette.leaves().block;
        int leafMeta = palette == null ? wood | 4 : palette.leaves().metadata;
        if (region.getBlock(x, y - 1, z)
            .getMaterial() == Material.rock) return false;
        for (int dy = 0; dy < height; dy++) {
            if (region.getBlock(x, y + dy, z) != Blocks.air) return false;
            region.setBlock(x, y + dy, z, trunk, trunkMeta);
        }
        for (int dy = -2; dy <= 1; dy++) {
            int width = dy == 1 ? radius - 1 : radius;
            for (int dz = -width; dz <= width; dz++) {
                for (int dx = -width; dx <= width; dx++) {
                    if (dx * dx + dz * dz > width * width + random.nextInt(3)) continue;
                    int leafY = y + height + dy;
                    if (region.getBlock(x + dx, leafY, z + dz) == Blocks.air) {
                        region.setBlock(x + dx, leafY, z + dz, leaves, leafMeta);
                    }
                }
            }
        }
        return true;
    }

    public static boolean mangrove(DetachedGenerationRegion region, Random random, int x, int y, int z,
        TreeMaterials palette) {
        if (!canopy(region, random, x, y, z, 6 + random.nextInt(4), 3, 3, palette)) return false;
        Block trunk = palette == null ? Blocks.log : palette.trunk().block;
        int meta = palette == null ? 3 : palette.trunk().metadata;
        for (int direction = 0; direction < 4; direction++) {
            int dx = direction < 2 ? 1 - direction * 2 : 0;
            int dz = direction >= 2 ? 5 - direction * 2 : 0;
            if (!region.getBlock(x + 2 * dx, y - 1, z + 2 * dz)
                .getMaterial()
                .blocksMovement()) continue;
            region.setBlock(x + dx, y + 1, z + dz, trunk, meta);
            region.setBlock(x + dx, y, z + dz, trunk, meta);
            region.setBlock(x + 2 * dx, y, z + 2 * dz, trunk, meta);
        }
        return true;
    }

    public static boolean mushroom(DetachedGenerationRegion region, Random random, int x, int y, int z) {
        Block soil = region.getBlock(x, y - 1, z);
        if (soil != Blocks.mycelium && soil.getMaterial() != Material.grass && soil.getMaterial() != Material.ground)
            return false;
        boolean red = random.nextBoolean();
        Block block = red ? Blocks.red_mushroom_block : Blocks.brown_mushroom_block;
        int height = 4 + random.nextInt(4);
        for (int dy = 0; dy < height; dy++) {
            if (region.getBlock(x, y + dy, z) != Blocks.air) return false;
            region.setBlock(x, y + dy, z, block, 10);
        }
        for (int dy = red ? -2 : 0; dy <= 0; dy++) {
            int radius = red ? (dy == 0 ? 1 : 2) : 3;
            for (int dz = -radius; dz <= radius; dz++) {
                for (int dx = -radius; dx <= radius; dx++) {
                    boolean edgeX = Math.abs(dx) == radius;
                    boolean edgeZ = Math.abs(dz) == radius;
                    if ((edgeX && edgeZ) || (dy < 0 && !edgeX && !edgeZ)) continue;
                    int meta = 5 + (edgeX ? Integer.signum(dx) : 0) + (edgeZ ? 3 * Integer.signum(dz) : 0);
                    region.setBlock(x + dx, y + height + dy, z + dz, block, meta);
                }
            }
        }
        return true;
    }

    public static boolean conifer(DetachedGenerationRegion region, Random random, int x, int y, int z, int height,
        TreeMaterials palette) {
        Block trunk = palette == null ? Blocks.log : palette.trunk().block;
        int trunkMeta = palette == null ? 1 : palette.trunk().metadata;
        Block leaves = palette == null ? Blocks.leaves : palette.leaves().block;
        int leafMeta = palette == null ? 5 : palette.leaves().metadata;
        int crownStart = height / 3;
        for (int dy = 0; dy < height; dy++) {
            if (region.getBlock(x, y + dy, z) != Blocks.air) return false;
            region.setBlock(x, y + dy, z, trunk, trunkMeta);
        }
        for (int dy = crownStart; dy <= height; dy++) {
            int radius = Math.max(0, Math.min(4, (height - dy) / 4) + (dy % 3 == 0 ? 0 : -1));
            for (int dz = -radius; dz <= radius; dz++) {
                for (int dx = -radius; dx <= radius; dx++) {
                    if (Math.abs(dx) + Math.abs(dz) <= radius + random.nextInt(2)
                        && region.getBlock(x + dx, y + dy, z + dz) == Blocks.air) {
                        region.setBlock(x + dx, y + dy, z + dz, leaves, leafMeta);
                    }
                }
            }
        }
        return true;
    }

    public static boolean deadTree(DetachedGenerationRegion region, Random random, int x, int y, int z) {
        int height = 4 + random.nextInt(5);
        for (int dy = 0; dy < height; dy++) {
            if (region.getBlock(x, y + dy, z) != Blocks.air) return false;
            region.setBlock(x, y + dy, z, Blocks.log, 1);
        }
        int side = random.nextBoolean() ? 1 : -1;
        region.setBlock(x + side, y + height - 3, z, Blocks.log, 5);
        region.setBlock(x - side, y + height - 2, z, Blocks.log, 5);
        return true;
    }

}
