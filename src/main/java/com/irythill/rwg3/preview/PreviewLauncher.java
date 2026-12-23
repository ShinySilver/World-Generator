package com.irythill.rwg3.preview;

import java.awt.GraphicsEnvironment;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import javax.swing.SwingUtilities;

import com.irythill.rwg3.world.hexgrid.ClimateProfile;
import com.irythill.rwg3.world.hexgrid.Hex;
import com.irythill.rwg3.world.hexgrid.World;
import com.irythill.rwg3.world.hexgrid.WorldGenerator;
import com.irythill.rwg3.world.hexgrid.hex.AxialCoordinate;
import com.irythill.rwg3.world.hexgrid.hex.HexGrid;
import com.irythill.rwg3.world.hexgrid.hex.Vec2;
import com.irythill.rwg3.world.hexgrid.steps.ContinentalPlatesStep;

/** Preview entry point; --smoke performs deterministic headless validation. */
public final class PreviewLauncher {

    private PreviewLauncher() {}

    public static void main(String[] args) {
        if (Arrays.asList(args)
            .contains("--smoke")) {
            smoke();
            return;
        }
        if (GraphicsEnvironment.isHeadless()) throw new IllegalStateException("Preview requires a display");
        SwingUtilities.invokeLater(() -> new PreviewWindow().setVisible(true));
    }

    private static void smoke() {
        var catalog = PreviewBiomeCatalog.catalogTree();
        if (catalog.getChildCount() != ClimateProfile.values().length + 1 || catalog.getLeafCount() < 100)
            throw new IllegalStateException("Incomplete biome catalog preview");
        WorldGenerator tracedGenerator = WorldGenerator.traced();
        World first = tracedGenerator.generate(123L);
        List<PreviewStage> stages = PreviewStage.forSteps(tracedGenerator.steps());
        if (first.grid.width != World.WIDTH || first.grid.height != World.WIDTH)
            throw new IllegalStateException("Unexpected fixed world dimensions");
        if (first.previews()
            .size() != stages.size()) throw new IllegalStateException("Preview registration mismatch");

        long firstHash = hash(first);
        World production = new WorldGenerator().generate(123L);
        if (production.hasTrace() || !production.previews()
            .isEmpty()
            || !production.timingsNanos()
                .isEmpty())
            throw new IllegalStateException("Production world retained preview trace data");
        if (hash(production) != firstHash) throw new IllegalStateException("Tracing changed the generated world");
        World different = new WorldGenerator().generate(124L);
        if (hash(different) == firstHash) throw new IllegalStateException("World seed does not affect generation");
        assertClimate(different);

        Set<Integer> seeds = new HashSet<>();
        int categorized = 0;
        for (int blob = 0; blob < ContinentalPlatesStep.BLOB_COUNT; blob++) {
            int seedPlate = first.continentSeedPlateIds[blob];
            if (seedPlate <= 0 || !seeds.add(seedPlate)) throw new IllegalStateException("Duplicate continent seed");
            categorized += first.continentPlateCounts[blob];
        }
        int continental = 0;
        for (WorldGenerator.Plate plate : first.plates) if (!plate.oceanic) continental++;
        if (continental != categorized) throw new IllegalStateException("Continental plate categorization mismatch");
        assertContinentStages(first, stages);
        assertPlateMerging(first, stages);

        assertToroidalPlateField(first);
        assertClimate(first);
        assertTerrainRegions(first);
        PreviewStage movement = stage(stages, "plate-motion");
        PreviewStage temperature = stage(stages, "temperature");
        PreviewStage humidity = stage(stages, "wind-humidity");
        PreviewStage families = stage(stages, "climate-profiles");
        PreviewStage regions = stage(stages, "terrain-regions");
        PreviewStage terrainFamilies = stage(stages, "terrain-climate-profiles");
        if (families.index >= regions.index || regions.index >= terrainFamilies.index)
            throw new IllegalStateException("Unexpected family and terrain preview order");
        if (terrainFamilies.colour == null || terrainFamilies.tooltip == null || terrainFamilies.contourGroup == null)
            throw new IllegalStateException("Terrain and climate profile preview decorations are incomplete");
        for (PreviewStage outlined : new PreviewStage[] { regions, terrainFamilies }) {
            if (PreviewCanvas.buildContours(first, outlined)
                .getCurrentPoint() == null) throw new IllegalStateException("Missing contours for " + outlined.id);
        }
        new PreviewCanvas(); // Verify packaged tree icon resources load in the preview.
        if (movement.colour == null || movement.arrow == null)
            throw new IllegalStateException("Movement preview decorations are incomplete");
        if (regions.colour == null || regions.tooltip == null || regions.contourGroup == null)
            throw new IllegalStateException("Terrain-region preview decorations are incomplete");
        if (temperature.colour == null || temperature.tooltip == null)
            throw new IllegalStateException("Temperature preview decorations are incomplete");
        if (humidity.colour == null || humidity.arrow == null || humidity.tooltip == null)
            throw new IllegalStateException("Humidity preview decorations are incomplete");
        if (families.colour == null || families.tooltip == null)
            throw new IllegalStateException("Climate profile preview decorations are incomplete");
        for (PreviewStage familyView : new PreviewStage[] { families, regions, terrainFamilies }) {
            if (!familyView.slopeShading || !PreviewCanvas.hasTreeIcons(familyView))
                throw new IllegalStateException("Missing family shading or trees for " + familyView.id);
        }
        for (PreviewStage step : stages) {
            BufferedImage rendered = PreviewCanvas.rasterize(first, step);
            if (rendered.getWidth() <= 0 || rendered.getRGB(0, 0) == 0)
                throw new IllegalStateException("Full-world preview rendering failed for " + step.id);
            if (step.slopeShading) assertSlopeShading(first, step, rendered);
        }
        System.out.println("smoke checksum=" + Long.toUnsignedString(firstHash));
    }

    private static void assertTerrainRegions(World world) {
        if (world.terrainRegionKinds.isEmpty()) throw new IllegalStateException("Missing terrain regions");
        for (int cell = 0; cell < world.terrainRegionIds.length; cell++) {
            int id = world.terrainRegionIds[cell];
            if ((id != 0) != (world.height[cell] > World.SEA_LEVEL))
                throw new IllegalStateException("Terrain regions do not match the land surface");
            if (id == 0) continue;
            for (int neighbor : world.index.neighbors[cell]) {
                int adjacent = world.terrainRegionIds[neighbor];
                if (adjacent != 0 && adjacent != id
                    && world.terrainRegionKinds.get(id - 1) == world.terrainRegionKinds.get(adjacent - 1))
                    throw new IllegalStateException("Adjacent regions of the same terrain category were not merged");
            }
        }
    }

    private static void assertClimate(World world) {
        int land = 0;
        int[] dominantCounts = new int[ClimateProfile.values().length];
        for (AxialCoordinate coordinate : world.grid.coordinates) {
            Hex hex = world.grid.get(coordinate);
            if (!Double.isFinite(hex.temperatureCelsius) || !Double.isFinite(hex.humidityPercent)
                || hex.humidityPercent < 0.0
                || hex.humidityPercent > 100.0
                || !Double.isFinite(hex.wind.x)
                || !Double.isFinite(hex.wind.y)) throw new IllegalStateException("Invalid climate value");
            if (hex.height <= World.SEA_LEVEL) {
                if (hex.climateProfileWeights != null || hex.dominantClimateProfile != null)
                    throw new IllegalStateException("Ocean received a terrestrial family");
                continue;
            }
            land++;
            if (hex.climateProfileWeights == null || hex.climateProfileWeights.length != ClimateProfile.values().length
                || hex.dominantClimateProfile == null)
                throw new IllegalStateException("Land is missing family weights");
            double total = 0.0;
            for (float weight : hex.climateProfileWeights) {
                if (!Float.isFinite(weight) || weight < 0.0f || weight > 100.0f)
                    throw new IllegalStateException("Invalid family weight");
                total += weight;
            }
            if (Math.abs(total - 100.0) > 0.01)
                throw new IllegalStateException("Climate profile weights do not total 100%");
            dominantCounts[hex.dominantClimateProfile.ordinal()]++;
        }
        if (land == 0) throw new IllegalStateException("Climate profiles generated no land");
        for (ClimateProfile family : ClimateProfile.values()) {
            double actual = dominantCounts[family.ordinal()] * 100.0 / land;
            if (Math.abs(actual - family.targetPercent) > 1.0) throw new IllegalStateException(
                family.label + " share was " + actual + "% instead of " + family.targetPercent + "%");
            if (Math.abs(actual - world.climateProfileShares[family.ordinal()]) > 1.0e-9)
                throw new IllegalStateException("Published family share mismatch");
        }
    }

    private static void assertSlopeShading(World world, PreviewStage families, BufferedImage rendered) {
        int px = rendered.getWidth() / 2;
        int py = rendered.getHeight() / 2;
        double x = (px + 0.5) * World.WIDTH / rendered.getWidth();
        double y = (rendered.getHeight() - py - 0.5) * World.WIDTH / rendered.getHeight();
        Hex sample = world.preview(families.index)
            .getWrapped(AxialCoordinate.fromWorld(new Vec2(x, y)));
        int pixel = rendered.getRGB(px, py) & 0xFFFFFF;
        int unshaded = families.colour.applyAsInt(sample) & 0xFFFFFF;
        if (pixel == unshaded) throw new IllegalStateException("Climate profile slope shading was not applied");
    }

    private static PreviewStage stage(List<PreviewStage> stages, String id) {
        return stages.stream()
            .filter(stage -> stage.id.equals(id))
            .findFirst()
            .orElseThrow(() -> new IllegalStateException("Missing preview stage " + id));
    }

    private static void assertContinentStages(World world, List<PreviewStage> stages) {
        HexGrid<Hex> seeded = world.preview(stage(stages, "continent-seeds").index);
        HexGrid<Hex> grown = world.preview(stage(stages, "continent-growth").index);
        HexGrid<Hex> joined = world.preview(stage(stages, "continent-merging").index);
        HexGrid<Hex> separated = world.preview(stage(stages, "continent-separation").index);
        HexGrid<Hex> eroded = world.preview(stage(stages, "continental-plates").index);
        Set<Integer> plates = new HashSet<>(), seeds = new HashSet<>(), grownLand = new HashSet<>();
        for (AxialCoordinate coordinate : world.grid.coordinates) {
            Hex seed = seeded.get(coordinate);
            Hex land = grown.get(coordinate);
            Hex mergedLand = joined.get(coordinate);
            Hex channel = separated.get(coordinate);
            Hex coast = eroded.get(coordinate);
            plates.add(seed.plateId);
            if (!seed.oceanic) seeds.add(seed.plateId);
            if (!land.oceanic) grownLand.add(land.plateId);
            if (!land.oceanic && mergedLand.oceanic)
                throw new IllegalStateException("Continent merging submerged an existing land plate");
            if (mergedLand.oceanic && !channel.oceanic || channel.oceanic && !coast.oceanic)
                throw new IllegalStateException("Continent stages changed land in the wrong direction");
            if (channel.oceanic) continue;
            for (int direction = 0; direction < 6; direction++) {
                Hex neighbor = separated.getWrapped(coordinate.neighbor(direction));
                if (!neighbor.oceanic && neighbor.continentSeed != channel.continentSeed)
                    throw new IllegalStateException("Different continents still touch after separation");
            }
        }
        if (seeds.size() != ContinentalPlatesStep.BLOB_COUNT || grownLand.size() != Math.round(plates.size() * 0.60))
            throw new IllegalStateException("Unexpected continent seeding or growth coverage");
    }

    private static void assertPlateMerging(World world, List<PreviewStage> stages) {
        HexGrid<Hex> beforeGrid = world.preview(stage(stages, "continental-plates").index);
        HexGrid<Hex> afterGrid = world.preview(stage(stages, "merged-plates").index);
        Set<Integer> classified = new HashSet<>(), merged = new HashSet<>();
        for (AxialCoordinate coordinate : world.grid.coordinates) {
            Hex before = beforeGrid.get(coordinate);
            Hex after = afterGrid.get(coordinate);
            classified.add(before.plateId);
            merged.add(after.plateId);
            if (before.oceanic != after.oceanic)
                throw new IllegalStateException("Plate merging changed the land/ocean classification");
        }
        if (merged.size() >= classified.size()) throw new IllegalStateException("Plate merging did not reduce plates");
    }

    private static void assertToroidalPlateField(World world) {
        Set<Integer> left = new HashSet<>(), right = new HashSet<>(), bottom = new HashSet<>(), top = new HashSet<>();
        int[] cellsPerPlate = new int[world.plates.size() + 1];
        for (AxialCoordinate coordinate : world.grid.coordinates) {
            Hex hex = world.grid.get(coordinate);
            if (hex.plateId <= 0 || hex.plateId > world.plates.size())
                throw new IllegalStateException("Plate flood fill left an invalid hex");
            cellsPerPlate[hex.plateId]++;
            double x = coordinate.toWorld().x;
            double y = coordinate.toWorld().y;
            if (x < 2.0) left.add(hex.plateId);
            if (x > World.WIDTH - 2.0) right.add(hex.plateId);
            if (y < 2.0) bottom.add(hex.plateId);
            if (y > World.WIDTH - 2.0) top.add(hex.plateId);
        }
        for (int id = 1; id < cellsPerPlate.length; id++)
            if (cellsPerPlate[id] == 0) throw new IllegalStateException("Plate smoothing erased plate " + id);
        left.retainAll(right);
        bottom.retainAll(top);
        if (left.isEmpty() || bottom.isEmpty()) throw new IllegalStateException("No plates cross the world seams");
    }

    private static long hash(World world) {
        long hash = 0xcbf29ce484222325L;
        for (AxialCoordinate coordinate : world.grid.coordinates) {
            Hex hex = world.grid.get(coordinate);
            hash = (hash ^ hex.plateId) * 0x100000001b3L;
            hash = (hash ^ (hex.oceanic ? 1L : 0L)) * 0x100000001b3L;
            hash = (hash ^ Double.doubleToLongBits(hex.height)) * 0x100000001b3L;
            hash = (hash ^ Double.doubleToLongBits(hex.temperatureCelsius)) * 0x100000001b3L;
            hash = (hash ^ Double.doubleToLongBits(hex.humidityPercent)) * 0x100000001b3L;
            hash = (hash ^ (hex.dominantClimateProfile == null ? 0L : hex.dominantClimateProfile.ordinal() + 1L))
                * 0x100000001b3L;
        }
        return hash;
    }
}
