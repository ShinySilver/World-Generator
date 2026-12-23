package com.irythill.rwg3.world.support;

import java.util.function.Supplier;

import net.minecraft.world.biome.BiomeGenBase;

/** Vanilla sources with labels available before the Minecraft registry is initialized. */
public enum VanillaBiome implements BopBiomeSource.Reference {

    DESERT("Desert", () -> BiomeGenBase.desert),
    EXTREME_HILLS("Extreme Hills", () -> BiomeGenBase.extremeHills),
    FOREST("Forest", () -> BiomeGenBase.forest),
    JUNGLE("Jungle", () -> BiomeGenBase.jungle),
    MESA("Mesa", () -> BiomeGenBase.mesa),
    MUSHROOM_ISLAND("Mushroom Island", () -> BiomeGenBase.mushroomIsland),
    SAVANNA("Savanna", () -> BiomeGenBase.savanna),
    SUNFLOWER_PLAINS("Sunflower Plains", () -> BiomeGenBase.getBiome(129)),
    TAIGA("Taiga", () -> BiomeGenBase.taiga);

    private final String label;
    private final Supplier<BiomeGenBase> lookup;

    VanillaBiome(String label, Supplier<BiomeGenBase> lookup) {
        this.label = label;
        this.lookup = lookup;
    }

    String label() {
        return label;
    }

    BiomeGenBase biome() {
        return lookup.get();
    }

    @Override
    public BopBiomeSource.Source resolve(BopBiomeSource support) {
        return support.vanilla(this);
    }
}
