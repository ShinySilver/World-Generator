package com.irythill.rwg3.world.hexgrid.steps;

import com.irythill.rwg3.world.hexgrid.BiomeFamily;
import com.irythill.rwg3.world.hexgrid.Hex;
import com.irythill.rwg3.world.hexgrid.World;
import com.irythill.rwg3.world.hexgrid.hex.AxialCoordinate;
import com.irythill.rwg3.world.hexgrid.steps.TerrainRegionsStep.TerrainRegionKind;

/** Groups land by terrain category and dominant biome family. Zero denotes water. */
public final class TerrainBiomeFamilyStep implements IGenerationStep {

    @Override
    public void apply(long seed, World world) {
        int familyCount = BiomeFamily.values().length;
        for (AxialCoordinate coordinate : world.grid.coordinates) {
            Hex hex = world.grid.get(coordinate);
            TerrainRegionKind kind = hex.terrainRegionKind == null ? TerrainRegionKind.UNCLASSIFIED
                : hex.terrainRegionKind;
            hex.terrainBiomeFamilyGroup = hex.dominantBiomeFamily == null ? 0
                : 1 + kind.ordinal() * familyCount + hex.dominantBiomeFamily.ordinal();
        }
    }
}
