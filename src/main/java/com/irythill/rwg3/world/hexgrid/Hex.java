package com.irythill.rwg3.world.hexgrid;

import com.irythill.rwg3.world.hexgrid.hex.Vec2;
import com.irythill.rwg3.world.hexgrid.steps.TerrainRegionsStep.TerrainRegionKind;

/** Mutable data carried by one finite world hex. */
public final class Hex {

    // Core information
    public double height;
    public int terrainRegionId;
    public TerrainRegionKind terrainRegionKind;

    // Tectonic simulation
    public int plateId;
    public int continentSeed = -1;
    public boolean oceanic;
    public Vec2 velocity = Vec2.ZERO;
    public double convergence;
    public double divergence;

    // Climate
    public double temperatureCelsius;
    public Vec2 wind = Vec2.ZERO;
    public double humidityPercent;

    // Biome family placement
    public ClimateProfile dominantClimateProfile;
    public float[] climateProfileWeights;
    public int terrainClimateProfileGroup;

    public Hex copy() {
        Hex copy = new Hex();
        copy.height = height;
        copy.terrainRegionId = terrainRegionId;
        copy.terrainRegionKind = terrainRegionKind;
        copy.plateId = plateId;
        copy.continentSeed = continentSeed;
        copy.oceanic = oceanic;
        copy.velocity = velocity;
        copy.convergence = convergence;
        copy.divergence = divergence;
        copy.temperatureCelsius = temperatureCelsius;
        copy.wind = wind;
        copy.humidityPercent = humidityPercent;
        copy.dominantClimateProfile = dominantClimateProfile;
        copy.climateProfileWeights = climateProfileWeights == null ? null : climateProfileWeights.clone();
        copy.terrainClimateProfileGroup = terrainClimateProfileGroup;
        return copy;
    }
}
