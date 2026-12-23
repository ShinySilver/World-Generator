package com.irythill.rwg3.world.support;

import java.util.EnumMap;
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

    public interface Reference {

        Source resolve(BopBiomeSource support);
    }

    @com.github.bsideup.jabel.Desugar
    public record Source(BiomeGenBase biome, TreeMaterials materials, String name, boolean bop) {}

    private final boolean resolveInstalledBiomes;
    private final boolean loaded;
    private final Map<BOPBiome, Source> sources = new EnumMap<>(BOPBiome.class);

    public BopBiomeSource(boolean resolveInstalledBiomes) {
        this.resolveInstalledBiomes = resolveInstalledBiomes;
        loaded = resolveInstalledBiomes && Loader.isModLoaded("BiomesOPlenty");
    }

    public Source vanilla(VanillaBiome source) {
        return new Source(resolveInstalledBiomes ? source.biome() : null, null, source.label(), false);
    }

    public Source resolve(BOPBiome source) {
        if (!loaded) return new Source(null, null, source.label(), true);
        return sources.computeIfAbsent(source, key -> {
            BiomeGenBase biome = lookup(key.field());
            if (biome == null) RWG3Mod.LOG.warn("RWG3 cannot find BOP biome {}", key.field());
            return new Source(biome, biome == null ? null : treeMaterials(key), key.label(), true);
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

    private static TreeMaterials treeMaterials(BOPBiome source) {
        return switch (source) {
            case OASIS, TROPICS -> palette(BOPCBlocks.logs2, 3, BOPCBlocks.colorizedLeaves1, 2);
            case CHERRY_BLOSSOM_GROVE -> palette(BOPCBlocks.logs1, 1, BOPCBlocks.leaves3, 3);
            case CONIFEROUS_FOREST -> palette(BOPCBlocks.logs1, 3, BOPCBlocks.leaves2, 1);
            case MAPLE_WOODS -> palette(Blocks.log, 0, BOPCBlocks.leaves3, 2);
            case REDWOOD_FOREST -> palette(BOPCBlocks.logs3, 0, BOPCBlocks.colorizedLeaves1, 3);
            case TEMPERATE_RAINFOREST -> palette(BOPCBlocks.logs3, 1, BOPCBlocks.colorizedLeaves2, 0);
            case BAMBOO_FOREST -> palette(BOPCBlocks.bamboo, 0, BOPCBlocks.leaves1, 1);
            case BAYOU -> palette(BOPCBlocks.logs3, 1, BOPCBlocks.colorizedLeaves2, 0);
            case MANGROVE -> palette(BOPCBlocks.logs2, 2, BOPCBlocks.colorizedLeaves1, 1);
            case RAINFOREST -> palette(Blocks.log, 0, BOPCBlocks.colorizedLeaves2, 3);
            case TROPICAL_RAINFOREST -> palette(BOPCBlocks.logs4, 3, BOPCBlocks.colorizedLeaves2, 2);
            case FEN -> palette(Blocks.log2, 1, BOPCBlocks.leaves2, 0);
            case BOG -> palette(Blocks.log2, 1, Blocks.leaves2, 1);
            default -> null;
        };
    }

    private static TreeMaterials palette(Block log, int logMeta, Block leaves, int leafMeta) {
        return log == null || leaves == null ? null
            : new TreeMaterials(new Material(log, logMeta), new Material(leaves, leafMeta | 4));
    }
}
