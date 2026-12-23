package com.irythill.rwg3.world.hexgrid;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import com.irythill.rwg3.world.biome.BiomeCatalog;
import com.irythill.rwg3.world.biome.BiomeFamily;
import com.irythill.rwg3.world.hexgrid.steps.TerrainRegionsStep.TerrainRegionKind;

/** Climate profile used to compute biome family affinities on land. */
public enum ClimateProfile {

    HOT_DESERT("Hot desert", 15.0, 29.0, 13.0),
    SAVANNA("Savanna", 10.0, 27.0, 45.0),
    JUNGLE("Jungle", 20.0, 27.0, 82.0),
    COLD_DESERT("Cold desert", 10.0, 7.0, 12.0),
    BOREAL_FOREST("Boreal forest", 15.0, -2.0, 34.0),
    TEMPERATE_FOREST("Temperate forest", 15.0, 12.0, 57.0),
    SNOWY_DESERT("Snowy desert", 5.0, -16.0, 9.0),
    SNOWY_BOREAL_FOREST("Snowy boreal forest", 10.0, -13.0, 44.0);

    static {
        HOT_DESERT.register(BiomeFamily.DESERT);
        HOT_DESERT.register(BiomeFamily.RED_DESERT);
        HOT_DESERT.register(BiomeFamily.RED_DESERT_MESA);
        SAVANNA.register(BiomeFamily.ACACIA_FOREST);
    }

    private final Set<BiomeFamily> families = EnumSet.noneOf(BiomeFamily.class);

    private void register(BiomeFamily family) {
        families.add(family);
    }

    public Set<BiomeFamily> families() {
        return Collections.unmodifiableSet(families);
    }

    public static void validate(BiomeCatalog catalog) {
        List<String> missing = new ArrayList<>();
        if (HOT_DESERT.families.isEmpty()) missing.add(HOT_DESERT.name());
        for (ClimateProfile profile : values()) {
            for (BiomeFamily family : profile.families) {
                for (TerrainRegionKind category : EnumSet
                    .of(TerrainRegionKind.PLAIN, TerrainRegionKind.HILL, TerrainRegionKind.MOUNTAIN)) {
                    if (catalog.candidates(family)
                        .stream()
                        .noneMatch(
                            candidate -> candidate.baseline() && candidate.variant()
                                .terrainCategory() == category)) {
                        missing.add(profile + "/" + family + "/" + category);
                    }
                }
            }
        }
        if (!missing.isEmpty()) throw new IllegalStateException("Missing biome coverage " + String.join(", ", missing));
    }

    public final String label;
    public final double targetPercent;
    public final double idealTemperature;
    public final double idealHumidity;

    ClimateProfile(String label, double targetPercent, double idealTemperature, double idealHumidity) {
        this.label = label;
        this.targetPercent = targetPercent;
        this.idealTemperature = idealTemperature;
        this.idealHumidity = idealHumidity;
    }
}
