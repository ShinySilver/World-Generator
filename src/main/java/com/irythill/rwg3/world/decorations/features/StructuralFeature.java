package com.irythill.rwg3.world.decorations.features;

import java.util.Random;

import net.minecraft.block.material.Material;

import com.cardinalstar.cubicchunks.api.worldgen.DetachedGenerationRegion;

/** A block recipe usable against either live or detached terrain. */
public interface StructuralFeature {

    boolean generate(DetachedGenerationRegion region, Random random, int x, int y, int z);

    static boolean isAir(DetachedGenerationRegion region, int x, int y, int z) {
        return region.getBlock(x, y, z)
            .getMaterial() == Material.air;
    }
}
