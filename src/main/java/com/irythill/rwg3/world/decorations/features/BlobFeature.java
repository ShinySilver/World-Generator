package com.irythill.rwg3.world.decorations.features;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;

import com.cardinalstar.cubicchunks.api.worldgen.DetachedGenerationRegion;
import com.irythill.rwg3.world.biome.BiomeCatalog.Variant;
import com.irythill.rwg3.world.terrain.GroundSurface.Material;
import com.irythill.rwg3.world.terrain.SurfaceSampler;

public final class BlobFeature implements StructuralFeature {

    private static final int PLACEMENT_CHANCE = 16;
    private static final int EXTENT = 4;
    private final Material material;
    private final boolean grassOnly;

    public BlobFeature(Block material) {
        this(material, false);
    }

    public BlobFeature(Block material, boolean grassOnly) {
        this.material = new Material(material, 0);
        this.grassOnly = grassOnly;
    }

    @Override
    public boolean generate(DetachedGenerationRegion region, Random random, int x, int y, int z) {
        return generate(region, random, x, y, z, null);
    }

    public boolean generate(DetachedGenerationRegion region, Random random, int x, int y, int z, Variant variant) {
        long roll = random.nextLong();
        if (Math.floorMod(roll, PLACEMENT_CHANCE) != 0) return false;
        Block ground = region.getBlock(x, y - 1, z);
        if (grassOnly ? ground != Blocks.grass : !isNaturalGround(ground)) return false;

        Random shape = new Random(roll >>> 4);
        double length = 2.2 + shape.nextDouble() * 1.1;
        double width = 1.5 + shape.nextDouble() * .8;
        double height = 1.4 + shape.nextDouble() * .8;
        double angle = shape.nextDouble() * 2 * Math.PI;
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        double lean = .34 * (shape.nextBoolean() ? 1 : -1);
        Material rock = SurfaceSampler.boulderMaterial(variant, material);
        boolean placed = false;

        for (int dz = -EXTENT; dz <= EXTENT; dz++) {
            for (int dx = -EXTENT; dx <= EXTENT; dx++) {
                double across = (dz * cos - dx * sin) / width;
                for (int dy = -2; dy <= 2; dy++) {
                    double up = (dy + .25) / height;
                    double along = (dx * cos + dz * sin) / length - lean * up;
                    double outline = 1 + .26 * along + .18 * across * up + .12 * Math.sin(4 * along + 3 * across);
                    if (along * along + across * across + up * up > outline) continue;
                    Block block = region.getBlock(x + dx, y + dy, z + dz);
                    if (block != Blocks.air && !isNaturalGround(block)) continue;
                    region.setBlock(x + dx, y + dy, z + dz, rock.block, rock.metadata);
                    placed = true;
                }
            }
        }
        return placed;
    }

    private static boolean isNaturalGround(Block block) {
        return block == Blocks.grass || block == Blocks.dirt
            || block == Blocks.sand
            || block == Blocks.gravel
            || block == Blocks.stone
            || block == Blocks.hardened_clay
            || block == Blocks.stained_hardened_clay
            || SurfaceSampler.isSiltstone(block);
    }
}
