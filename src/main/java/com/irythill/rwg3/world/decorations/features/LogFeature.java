package com.irythill.rwg3.world.decorations.features;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;

import com.cardinalstar.cubicchunks.api.worldgen.DetachedGenerationRegion;

public final class LogFeature implements StructuralFeature {

    private int logMeta;
    private int leavesMeta;
    private Block logBlock;
    private Block leavesBlock;
    private int logLength;

    public LogFeature(int meta, int length, boolean leaves) {
        logBlock = meta > 2 ? Blocks.log2 : Blocks.log;
        leavesBlock = meta > 2 ? Blocks.leaves2 : Blocks.leaves;
        meta = meta > 2 ? meta - 2 : meta;

        logMeta = meta;
        leavesMeta = leaves ? meta : -1;
        logLength = length < 2 ? 2 : length;
    }

    @Override
    public boolean generate(DetachedGenerationRegion world, Random rand, int x, int y, int z) {
        Block g = world.getBlock(x, y - 1, z);
        if (g.getMaterial() != Material.ground && g.getMaterial() != Material.grass
            && g.getMaterial() != Material.sand
            && g.getMaterial() != Material.rock) {
            return false;
        }

        int dir = rand.nextInt(2);
        int dirMeta = 4 + (dir * 4) + logMeta;
        Block b;
        int air = 0;
        for (int i = 0; i < logLength; i++) {
            b = world.getBlock(x - (dir == 0 ? 1 : 0), y, z - (dir == 1 ? 1 : 0));
            if (b.getMaterial() != Material.air && b.getMaterial() != Material.vine
                && b.getMaterial() != Material.plants) {
                break;
            }

            x -= dir == 0 ? 1 : 0;
            z -= dir == 1 ? 1 : 0;

            if (airCheck(world, x, y, z) > 0) {
                return false;
            }
        }

        int dx = dir == 0 ? 1 : 0;
        int dz = dir == 1 ? 1 : 0;
        int length = 0;
        // Check the whole log first so unsupported attempts leave no partial writes.
        for (; length < logLength * 2; length++) {
            b = world.getBlock(x + dx * (length + 1), y, z + dz * (length + 1));
            if (b.getMaterial() != Material.air && b.getMaterial() != Material.vine
                && b.getMaterial() != Material.plants) {
                break;
            }

            air += airCheck(world, x + dx * length, y, z + dz * length);
            if (air > 2) {
                return false;
            }

        }

        for (int i = 0; i < length; i++) {
            world.setBlock(x, y, z, logBlock, dirMeta);
            if (leavesMeta > -1) {
                addLeaves(world, rand, dir, x, y, z);
            }

            x += dx;
            z += dz;
        }

        return true;
    }

    private int airCheck(DetachedGenerationRegion world, int x, int y, int z) {
        Block b = world.getBlock(x, y - 1, z);
        if (b.getMaterial() == Material.air || b.getMaterial() == Material.vine
            || b.getMaterial() == Material.water
            || b.getMaterial() == Material.plants) {
            b = world.getBlock(x, y - 2, z);
            if (b.getMaterial() == Material.air || b.getMaterial() == Material.vine
                || b.getMaterial() == Material.water
                || b.getMaterial() == Material.plants) {
                return 99;
            }
            return 1;
        }

        return 0;
    }

    private void addLeaves(DetachedGenerationRegion world, Random rand, int dir, int x, int y, int z) {
        Block b;
        if (dir == 0) {
            b = world.getBlock(x, y, z - 1);
            if ((b.getMaterial() == Material.air || b.getMaterial() == Material.vine
                || b.getMaterial() == Material.plants) && rand.nextInt(3) == 0) {
                world.setBlock(x, y, z - 1, leavesBlock, leavesMeta);
            }
            b = world.getBlock(x, y, z + 1);
            if ((b.getMaterial() == Material.air || b.getMaterial() == Material.vine
                || b.getMaterial() == Material.plants) && rand.nextInt(3) == 0) {
                world.setBlock(x, y, z + 1, leavesBlock, leavesMeta);
            }
        } else {
            b = world.getBlock(x - 1, y, z);
            if ((b.getMaterial() == Material.air || b.getMaterial() == Material.vine
                || b.getMaterial() == Material.plants) && rand.nextInt(3) == 0) {
                world.setBlock(x - 1, y, z, leavesBlock, leavesMeta);
            }
            b = world.getBlock(x + 1, y, z);
            if ((b.getMaterial() == Material.air || b.getMaterial() == Material.vine
                || b.getMaterial() == Material.plants) && rand.nextInt(3) == 0) {
                world.setBlock(x + 1, y, z, leavesBlock, leavesMeta);
            }
        }

        b = world.getBlock(x, y + 1, z);
        if ((b.getMaterial() == Material.air || b.getMaterial() == Material.vine || b.getMaterial() == Material.plants)
            && rand.nextInt(3) == 0) {
            world.setBlock(x, y + 1, z, leavesBlock, leavesMeta);
        }
    }
}
