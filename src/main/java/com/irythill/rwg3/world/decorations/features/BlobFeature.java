package com.irythill.rwg3.world.decorations.features;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;

import com.cardinalstar.cubicchunks.api.worldgen.DetachedGenerationRegion;

public final class BlobFeature implements StructuralFeature {

    private final Block material;

    public BlobFeature(Block material) {
        this.material = material;
    }

    @Override
    public boolean generate(DetachedGenerationRegion region, Random random, int x, int y, int z) {
        Block ground = region.getBlock(x, y - 1, z);
        if (ground != Blocks.grass && ground != Blocks.dirt
            && ground != Blocks.stone
            && ground != Blocks.gravel
            && ground != Blocks.sand) return false;

        for (int lobe = 0; lobe < 3; lobe++) {
            int radiusX = random.nextInt(2);
            int radiusY = random.nextInt(2);
            int radiusZ = random.nextInt(2);
            double radius = (radiusX + radiusY + radiusZ) / 3.0 + .5;
            for (int dz = -radiusZ; dz <= radiusZ; dz++) {
                for (int dy = -radiusY; dy <= radiusY; dy++) {
                    for (int dx = -radiusX; dx <= radiusX; dx++) {
                        if (dx * dx + dy * dy + dz * dz <= radius * radius) {
                            region.setBlock(x + dx, y + dy, z + dz, material, 0);
                        }
                    }
                }
            }
            x += random.nextInt(2) - 1;
            z += random.nextInt(2) - 1;
            y -= random.nextInt(2);
        }
        return true;
    }
}
