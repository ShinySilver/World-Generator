package com.irythill.rwg3.world.hexgrid;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.irythill.rwg3.world.hexgrid.hex.Vec2;
import com.irythill.rwg3.world.hexgrid.steps.BaseHeightStep;
import com.irythill.rwg3.world.hexgrid.steps.ClimateProfileStep;
import com.irythill.rwg3.world.hexgrid.steps.ContinentalPlatesStep;
import com.irythill.rwg3.world.hexgrid.steps.IGenerationStep;
import com.irythill.rwg3.world.hexgrid.steps.MergePlatesStep;
import com.irythill.rwg3.world.hexgrid.steps.PlateMotionStep;
import com.irythill.rwg3.world.hexgrid.steps.PlatePlacementStep;
import com.irythill.rwg3.world.hexgrid.steps.TemperatureStep;
import com.irythill.rwg3.world.hexgrid.steps.TerrainClimateProfileStep;
import com.irythill.rwg3.world.hexgrid.steps.TerrainRegionsStep;
import com.irythill.rwg3.world.hexgrid.steps.WindHumidityStep;

/** Deterministic generator for the complete fixed-size world. */
public final class WorldGenerator {

    public static final double WORLD_WIDTH = World.WIDTH;
    public static final double WORLD_BLOCK_WIDTH = World.BLOCK_WIDTH;
    public static final double BLOCKS_PER_WORLD_UNIT = World.BLOCKS_PER_WORLD_UNIT;
    public static final double WATER_LEVEL = 63.0;

    private final List<StepDefinition> steps = new ArrayList<>();
    private final boolean traced;

    public WorldGenerator() {
        this(false);
    }

    private WorldGenerator(boolean traced) {
        this.traced = traced;
        register("plates", "Plates", new PlatePlacementStep());
        register("continent-seeds", "Continent seeds", new ContinentalPlatesStep());
        register("continent-growth", "Continent growth to 60%", ContinentalPlatesStep::grow);
        register("continent-merging", "Merge continents across broad borders", ContinentalPlatesStep::mergeContinents);
        register("continent-separation", "Ocean between continents", ContinentalPlatesStep::separate);
        register(
            "continental-plates",
            "Submerge coastal plates with over 85% land contact",
            ContinentalPlatesStep::erodeCoasts);
        register("merged-plates", "Merged plates", new MergePlatesStep());
        register("plate-motion", "Plate motion", new PlateMotionStep());
        register("base-height", "Base height", new BaseHeightStep());
        register("temperature", "Temperature", new TemperatureStep());
        register("wind-humidity", "Wind and humidity", new WindHumidityStep());
        register("climate-profiles", "Climate profiles", new ClimateProfileStep());
        register("terrain-regions", "Terrain regions", new TerrainRegionsStep());
        register("terrain-climate-profiles", "Terrain category × climate profile", new TerrainClimateProfileStep());
    }

    public static WorldGenerator traced() {
        return new WorldGenerator(true);
    }

    public static HeightField generateHeightField(long seed) {
        return new HeightField(new WorldGenerator().generate(seed));
    }

    public World generate(long seed) {
        List<IGenerationStep> pipeline = new ArrayList<>(steps.size());
        for (StepDefinition definition : steps) pipeline.add(definition.step);
        return generate(seed, pipeline);
    }

    public World generate(long seed, List<IGenerationStep> pipeline) {
        World world = new World(seed, traced);
        for (int index = 0; index < pipeline.size(); index++) {
            long started = traced ? System.nanoTime() : 0L;
            pipeline.get(index)
                .apply(seed, world);
            if (traced) world.record(index, System.nanoTime() - started);
        }
        return world;
    }

    private void register(String id, String label, IGenerationStep step) {
        steps.add(new StepDefinition(id, label, steps.size(), step));
    }

    public List<StepDefinition> steps() {
        return Collections.unmodifiableList(steps);
    }

    public static final class StepDefinition {

        public final String id;
        public final String label;
        public final int index;
        public final IGenerationStep step;

        StepDefinition(String id, String label, int index, IGenerationStep step) {
            this.id = id;
            this.label = label;
            this.index = index;
            this.step = step;
        }
    }

    public static final class Plate {

        public Vec2 center;
        public final Vec2 drift;
        public final double spin;
        public boolean oceanic = true;
        public int continentSeed = -1;

        public Plate(Vec2 drift, double spin) {
            this.drift = drift;
            this.spin = spin;
        }

        public Vec2 velocityAt(World state, Vec2 point) {
            double dx = wrappedDelta(point.x - center.x, state.grid.width);
            double dy = wrappedDelta(point.y - center.y, state.grid.height);
            return drift.add(new Vec2(-spin * dy, spin * dx));
        }

        private static double wrappedDelta(double delta, double period) {
            double result = (delta + period * 0.5) % period;
            if (result < 0.0) result += period;
            return result - period * 0.5;
        }
    }
}
