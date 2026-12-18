package com.irythill.rwg3.world.support;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.world.biome.BiomeGenBase;

import com.irythill.rwg3.RWG3Mod;
import com.irythill.rwg3.world.biome.BiomeCatalog.TreeMaterials;
import com.irythill.rwg3.world.terrain.GroundSurface.Material;

import biomesoplenty.api.content.BOPCBiomes;
import biomesoplenty.api.content.BOPCBlocks;
import cpw.mods.fml.common.Loader;

/** Resolves and caches optional BOP sources during catalog registration. */
public final class BopBiomeSource {

    @com.github.bsideup.jabel.Desugar
    public record Source(BiomeGenBase biome, TreeMaterials materials) {}

    private final boolean loaded = Loader.isModLoaded("BiomesOPlenty");
    private final Map<String, Source> sources = new HashMap<>();

    public Source resolve(String field) {
        if (!loaded) return new Source(null, null);
        return sources.computeIfAbsent(field, key -> {
            BiomeGenBase biome = lookup(key);
            if (biome == null) RWG3Mod.LOG.warn("RWG3 cannot find BOP biome {}", key);
            return new Source(biome, biome == null ? null : treeMaterials(key));
        });
    }

    private static BiomeGenBase lookup(String field) {
        try {
            return (BiomeGenBase) BOPCBiomes.class.getField(field)
                .get(null);
        } catch (ReflectiveOperationException | LinkageError unavailable) {
            return null;
        }
    }

    private static TreeMaterials treeMaterials(String field) {
        return switch (field) {
            case "oasis", "tropics" -> palette(BOPCBlocks.logs2, 3, BOPCBlocks.colorizedLeaves1, 2);
            case "cherryBlossomGrove" -> palette(BOPCBlocks.logs1, 1, BOPCBlocks.leaves3, 3);
            case "coniferousForest" -> palette(BOPCBlocks.logs1, 3, BOPCBlocks.leaves2, 1);
            case "mapleWoods" -> palette(Blocks.log, 0, BOPCBlocks.leaves3, 2);
            case "redwoodForest" -> palette(BOPCBlocks.logs3, 0, BOPCBlocks.colorizedLeaves1, 3);
            case "temperateRainforest" -> palette(BOPCBlocks.logs3, 1, BOPCBlocks.colorizedLeaves2, 0);
            case "bambooForest" -> palette(BOPCBlocks.bamboo, 0, BOPCBlocks.leaves1, 1);
            case "bayou" -> palette(BOPCBlocks.logs3, 1, BOPCBlocks.colorizedLeaves2, 0);
            case "mangrove" -> palette(BOPCBlocks.logs2, 2, BOPCBlocks.colorizedLeaves1, 1);
            case "rainforest" -> palette(Blocks.log, 0, BOPCBlocks.colorizedLeaves2, 3);
            case "tropicalRainforest" -> palette(BOPCBlocks.logs4, 3, BOPCBlocks.colorizedLeaves2, 2);
            case "fen" -> palette(Blocks.log2, 1, BOPCBlocks.leaves2, 0);
            case "bog" -> palette(Blocks.log2, 1, Blocks.leaves2, 1);
            default -> null;
        };
    }

    private static TreeMaterials palette(Block log, int logMeta, Block leaves, int leafMeta) {
        return log == null || leaves == null ? null
            : new TreeMaterials(new Material(log, logMeta), new Material(leaves, leafMeta | 4));
    }
}
