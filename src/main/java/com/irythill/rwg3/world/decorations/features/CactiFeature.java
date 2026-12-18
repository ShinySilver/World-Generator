package com.irythill.rwg3.world.decorations.features;

import java.util.Random;

import net.minecraft.init.Blocks;

import com.cardinalstar.cubicchunks.api.worldgen.DetachedGenerationRegion;

public final class CactiFeature implements StructuralFeature {

    public enum Soil {
        SAND_ONLY,
        CONVERT_GRASS,
        VANILLA
    }

    private final Soil soil;

    public CactiFeature(Soil soil) {
        this.soil = soil;
    }

    @Override
    public boolean generate(DetachedGenerationRegion region, Random random, int x, int y, int z) {
        boolean placed = false;
        for (int attempt = 0; attempt < 10; attempt++) {
            int cactusX = x + random.nextInt(8) - random.nextInt(8);
            int cactusY = y + random.nextInt(4) - random.nextInt(4);
            int cactusZ = z + random.nextInt(8) - random.nextInt(8);
            if (!StructuralFeature.isAir(region, cactusX, cactusY, cactusZ)) continue;
            var support = region.getBlock(cactusX, cactusY - 1, cactusZ);
            boolean convert = soil == Soil.CONVERT_GRASS && (support == Blocks.grass || support == Blocks.dirt);
            if (support != Blocks.sand && !convert && !(soil == Soil.VANILLA && support == Blocks.cactus)) continue;
            int height = 1 + random.nextInt(random.nextInt(3) + 1);
            for (int dy = 0; dy < height; dy++) {
                int blockY = cactusY + dy;
                if (!StructuralFeature.isAir(region, cactusX, blockY, cactusZ)
                    || region.getBlock(cactusX - 1, blockY, cactusZ)
                        .getMaterial()
                        .isSolid()
                    || region.getBlock(cactusX + 1, blockY, cactusZ)
                        .getMaterial()
                        .isSolid()
                    || region.getBlock(cactusX, blockY, cactusZ - 1)
                        .getMaterial()
                        .isSolid()
                    || region.getBlock(cactusX, blockY, cactusZ + 1)
                        .getMaterial()
                        .isSolid())
                    break;
                if (dy == 0 && convert) region.setBlock(cactusX, blockY - 1, cactusZ, Blocks.sand, 0);
                region.setBlock(cactusX, blockY, cactusZ, Blocks.cactus, 0);
                placed = true;
            }
        }
        return placed;
    }
}
