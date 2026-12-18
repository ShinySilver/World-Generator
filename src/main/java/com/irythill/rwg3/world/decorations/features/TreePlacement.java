package com.irythill.rwg3.world.decorations.features;

import net.minecraft.block.material.Material;

import com.cardinalstar.cubicchunks.api.worldgen.DetachedGenerationRegion;

/** Shared placement checks for ordinary trees; aquatic tree features intentionally opt out. */
final class TreePlacement {

    private TreePlacement() {}

    static boolean hasDryTrunkStart(DetachedGenerationRegion region, int x, int y, int z) {
        return isDry(
            region.getBlock(x, y - 1, z)
                .getMaterial())
            && isDry(
                region.getBlock(x, y, z)
                    .getMaterial())
            && isDry(
                region.getBlock(x, y + 1, z)
                    .getMaterial());
    }

    private static boolean isDry(Material material) {
        return material != Material.water && material != Material.ice;
    }
}
