package com.irythill.rwg3.world.biome;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

import net.minecraft.world.biome.BiomeGenBase;

import com.irythill.rwg3.world.biome.BiomeCatalog.Placement;
import com.irythill.rwg3.world.hexgrid.ClimateProfile;

public enum BiomeFamily {

    DESERT(Placement.CORE),
    RED_DESERT(Placement.CORE),
    RED_DESERT_MESA(Placement.CORE),
    TAIGA,
    ACACIA_FOREST,
    JUNGLE,
    BRUSHLAND,
    WEIRD;

    final Placement placement;
    private volatile Set<BiomeGenBase> biomes = Collections.emptySet();

    BiomeFamily() {
        this(null);
    }

    BiomeFamily(Placement placement) {
        this.placement = placement;
    }

    public Placement defaultPlacement() {
        return placement;
    }

    synchronized void register(BiomeGenBase biome) {
        Set<BiomeGenBase> members = new LinkedHashSet<>(biomes);
        members.add(biome);
        biomes = Collections.unmodifiableSet(members);
    }

    public Set<BiomeGenBase> biomes() {
        return biomes;
    }

    boolean isUpdatedHot() {
        return ClimateProfile.HOT_DESERT.families()
            .contains(this)
            || ClimateProfile.SAVANNA.families()
                .contains(this);
    }
}
