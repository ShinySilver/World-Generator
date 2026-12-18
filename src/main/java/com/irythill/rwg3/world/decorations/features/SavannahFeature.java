package com.irythill.rwg3.world.decorations.features;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;

import com.cardinalstar.cubicchunks.api.worldgen.DetachedGenerationRegion;

public final class SavannahFeature implements StructuralFeature {

    private final int type;
    private final boolean sand;

    public SavannahFeature(int t) {
        this(t, true);
    }

    public SavannahFeature(int t, boolean s) {
        type = t;
        sand = s;
    }

    @Override
    public boolean generate(DetachedGenerationRegion region, Random random, int x, int y, int z) {
        for (int dy = -1; dy <= 1; dy++) {
            Material material = region.getBlock(x, y + dy, z)
                .getMaterial();
            if (material == Material.water || material == Material.ice) return false;
        }
        return generate(
            region,
            (bx, by, bz) -> region.getBlock(bx, by, bz)
                .getMaterial() == Material.air,
            random,
            x,
            y,
            z);
    }

    private boolean generate(DetachedGenerationRegion world, AirLookup air, Random rand, int x, int y, int z) {
        Block b = world.getBlock(x, y - 1, z);
        if (b != Blocks.grass && b != Blocks.dirt && ((sand && b != Blocks.sand) || !sand)) {
            return false;
        }

        if (type == 0) {
            int h = 10 + rand.nextInt(5);
            int bh = h - 6;

            for (int i = 0; i < h; i++) {
                world.setBlock(x, y + i, z, Blocks.log2, 0);
            }
            genLeaves(world, air, x, y + h, z);

            int sh, eh, dir;
            float xd, yd, c;

            for (int a = 7 - 1 + rand.nextInt(3); a > -1; a--) {
                sh = bh + rand.nextInt(6 - 2);
                eh = h - (int) ((h - sh) * 1f);
                dir = rand.nextInt(360);
                xd = (float) Math.cos(dir * Math.PI / 180f) * 2f;
                yd = (float) Math.sin(dir * Math.PI / 180f) * 2f;
                c = 1;

                while (sh < h) {
                    world.setBlock(x + (int) (xd * c), y + sh, z + (int) (yd * c), Blocks.log2, 0);
                    sh++;
                    c += 0.5f;
                }
                genLeaves(world, air, x + (int) (xd * c), y + sh, z + (int) (yd * c));
            }
        } else if (type == 1) {
            int h = 6 + rand.nextInt(3);
            int bh = h - 3;

            for (int i = 0; i < h; i++) {
                world.setBlock(x, y + i, z, Blocks.log2, 0);
            }
            genLeaves(world, air, x, y + h, z);

            int sh, eh, dir;
            float xd, yd, c;

            for (int a = 1 + rand.nextInt(2); a > -1; a--) {
                sh = bh + rand.nextInt(3 - 1);
                eh = h - (int) ((h - sh) * 0.25f);
                dir = rand.nextInt(360);
                xd = (float) Math.cos(dir * Math.PI / 180f) * 2f;
                yd = (float) Math.sin(dir * Math.PI / 180f) * 2f;
                c = 1;

                while (sh < h) {
                    world.setBlock(x + (int) (xd * c), y + sh, z + (int) (yd * c), Blocks.log2, 0);
                    sh++;
                    c += 0.5f;
                }
                genLeaves(world, air, x + (int) (xd * c), y + sh, z + (int) (yd * c));
            }
        } else if (type == 2) {
            int h = 12 + rand.nextInt(5);
            int bh = h - 3;

            for (int i = 0; i < h; i++) {
                world.setBlock(x, y + i, z, Blocks.log2, 0);
            }
            genLeaves(world, air, x, y + h, z);

            int sh, eh, dir;
            float xd, yd, c;

            for (int a = 1 + rand.nextInt(2); a > -1; a--) {
                sh = bh + rand.nextInt(3 - 1);
                eh = h - (int) ((h - sh) * 0.25f);
                dir = rand.nextInt(360);
                xd = (float) Math.cos(dir * Math.PI / 180f) * 2f;
                yd = (float) Math.sin(dir * Math.PI / 180f) * 2f;
                c = 1;

                while (sh < h) {
                    world.setBlock(x + (int) (xd * c), y + sh, z + (int) (yd * c), Blocks.log2, 0);
                    sh++;
                    c += 0.5f;
                }
                genLeaves(world, air, x + (int) (xd * c), y + sh, z + (int) (yd * c));
            }
        }

        return true;
    }

    private void genLeaves(DetachedGenerationRegion world, AirLookup air, int x, int y, int z) {
        if (type == 0) {
            int i;
            int j;
            for (i = -2; i <= 2; i++) {
                for (j = -2; j <= 2; j++) {
                    if (air.isAir(x + i, y + 1, z + j) && Math.abs(i) + Math.abs(j) < 4) {
                        world.setBlock(x + i, y + 1, z + j, Blocks.leaves2, 0);
                    }
                }
            }

            for (i = -3; i <= 3; i++) {
                for (j = -3; j <= 3; j++) {
                    if (air.isAir(x + i, y, z + j) && Math.abs(i) + Math.abs(j) < 5) {
                        world.setBlock(x + i, y, z + j, Blocks.leaves2, 0);
                    }
                }
            }

            world.setBlock(x, y, z, Blocks.log2, 0);
        } else {
            int i;
            int j;
            for (i = -1; i <= 1; i++) {
                for (j = -1; j <= 1; j++) {
                    if (air.isAir(x + i, y + 1, z + j)) {
                        world.setBlock(x + i, y + 1, z + j, Blocks.leaves2, 0);
                    }
                }
            }

            for (i = -2; i <= 2; i++) {
                for (j = -2; j <= 2; j++) {
                    if (air.isAir(x + i, y, z + j) && Math.abs(i) + Math.abs(j) < 4) {
                        world.setBlock(x + i, y, z + j, Blocks.leaves2, 0);
                    }
                }
            }

            world.setBlock(x, y, z, Blocks.log2, 0);
        }
    }

    @FunctionalInterface
    private interface AirLookup {

        boolean isAir(int x, int y, int z);
    }
}
