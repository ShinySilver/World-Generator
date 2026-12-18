package com.irythill.rwg3.world.support;

import java.util.Random;

import net.minecraft.init.Blocks;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.gen.feature.WorldGenShrub;
import net.minecraft.world.gen.feature.WorldGenTallGrass;
import net.minecraft.world.gen.feature.WorldGenTrees;
import net.minecraft.world.gen.feature.WorldGenWaterlily;
import net.minecraft.world.gen.feature.WorldGenerator;

import biomesoplenty.api.content.BOPCBlocks;
import biomesoplenty.common.world.features.WorldGenBOPCoral;
import biomesoplenty.common.world.features.WorldGenBOPDoubleFlora;
import biomesoplenty.common.world.features.WorldGenBOPFlora;
import biomesoplenty.common.world.features.WorldGenBOPLily;
import biomesoplenty.common.world.features.trees.WorldGenMangrove;
import biomesoplenty.common.world.features.trees.WorldGenPalmTree1;
import biomesoplenty.common.world.features.trees.WorldGenSacredOak;

/** Optional linkage. Each actual BOP generator is owned by a single invocation. */
final class BopFeatureGenerators {

    enum SacredSurface {

        GRASS(4),
        FLOWER(2),
        LEAF_PILE(10),
        VANILLA_LILY(5),
        BOP_LILY(5),
        SEAWEED(15);

        final int attempts;

        SacredSurface(int attempts) {
            this.attempts = attempts;
        }

        int attempts() {
            return attempts;
        }

        boolean aquatic() {
            return this == VANILLA_LILY || this == BOP_LILY || this == SEAWEED;
        }
    }

    static WorldGenerator tree(boolean mangrove) {
        return mangrove ? new WorldGenMangrove() : new WorldGenPalmTree1();
    }

    static WorldGenerator selectTree(BiomeGenBase source, Random random) {
        WorldGenerator tree = source.func_150567_a(random);
        // Some BOP oak branches return the biome's shared WorldGenTrees instance.
        if (tree.getClass() == WorldGenTrees.class) tree = new WorldGenTrees(false);
        tree.setScale(1, 1, 1);
        return tree;
    }

    static WorldGenerator sacredTree(boolean oak) {
        return oak ? new WorldGenSacredOak(false) : new WorldGenShrub(0, 0);
    }

    static WorldGenerator sacredSurface(SacredSurface feature, Random random) {
        return switch (feature) {
            case GRASS -> sacredGrass(random);
            case FLOWER -> sacredFlower(random);
            case LEAF_PILE -> BOPCBlocks.foliage == null ? null : new WorldGenBOPFlora(BOPCBlocks.foliage, 14, 256);
            case VANILLA_LILY -> new WorldGenWaterlily();
            case BOP_LILY -> BOPCBlocks.lilyBop == null ? null : new WorldGenBOPLily(BOPCBlocks.lilyBop, 0, 128);
            case SEAWEED -> BOPCBlocks.coral2 == null ? null : new WorldGenBOPCoral(BOPCBlocks.coral2, 8, 256);
        };
        // TODO: BOP forced springs run immediate fluid ticks; support a live fluid scheduling phase first.
        // new WorldGenLiquids(Blocks.flowing_water);
        // new WorldGenLiquids(Blocks.flowing_lava);
        // TODO: Add a shared basin-carving phase before enabling the inherited BOP lake generator.
        // new WorldGenLakes(Blocks.water);
    }

    private static WorldGenerator sacredGrass(Random random) {
        if (BOPCBlocks.foliage != null) {
            if (random.nextInt(2) == 0) return new WorldGenTallGrass(BOPCBlocks.foliage, 10);
            if (random.nextInt(4) == 0) return new WorldGenTallGrass(BOPCBlocks.foliage, 11);
        }
        return new WorldGenTallGrass(Blocks.tallgrass, 1);
    }

    private static WorldGenerator sacredFlower(Random random) {
        int kind = random.nextInt(21);
        if (kind < 10 && BOPCBlocks.flowers != null) return new WorldGenBOPFlora(BOPCBlocks.flowers, 6);
        if (kind >= 16) return new WorldGenBOPDoubleFlora(5, 5);
        return new WorldGenBOPFlora(Blocks.red_flower, 1);
    }

}
