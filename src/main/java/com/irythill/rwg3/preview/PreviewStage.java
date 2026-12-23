package com.irythill.rwg3.preview;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.ToIntFunction;

import com.irythill.rwg3.world.hexgrid.Hex;
import com.irythill.rwg3.world.hexgrid.WorldGenerator.StepDefinition;
import com.irythill.rwg3.world.hexgrid.hex.Vec2;

/** Rendering options for a snapshot of a generation step. */
final class PreviewStage {

    final String id;
    final String label;
    final int index;
    final ToIntFunction<Hex> colour;
    final Function<Hex, Vec2> arrow;
    final Function<Hex, String> tooltip;
    final ToIntFunction<Hex> contourGroup;
    final boolean slopeShading;

    private PreviewStage(StepDefinition step, ToIntFunction<Hex> colour, Function<Hex, Vec2> arrow,
        Function<Hex, String> tooltip, ToIntFunction<Hex> contourGroup, boolean slopeShading) {
        id = step.id;
        label = step.label;
        index = step.index;
        this.colour = colour;
        this.arrow = arrow;
        this.tooltip = tooltip;
        this.contourGroup = contourGroup;
        this.slopeShading = slopeShading;
    }

    static List<PreviewStage> forSteps(List<StepDefinition> steps) {
        List<PreviewStage> stages = new ArrayList<>(steps.size());
        for (StepDefinition step : steps) {
            PreviewStage stage = switch (step.id) {
                case "plates" -> new PreviewStage(step, PreviewDecorations::plates, null, null, null, false);
                case "continent-seeds", "continent-growth", "continent-merging", "continent-separation", "continental-plates" -> new PreviewStage(
                    step,
                    PreviewDecorations::continents,
                    null,
                    null,
                    null,
                    false);
                case "merged-plates" -> new PreviewStage(
                    step,
                    PreviewDecorations::oceanicPlates,
                    null,
                    null,
                    null,
                    false);
                case "plate-motion" -> new PreviewStage(
                    step,
                    PreviewDecorations::movement,
                    PreviewDecorations::movementArrow,
                    null,
                    null,
                    false);
                case "base-height" -> new PreviewStage(
                    step,
                    PreviewDecorations::hexHeight,
                    null,
                    null,
                    null,
                    false);
                case "temperature" -> new PreviewStage(
                    step,
                    PreviewDecorations::temperature,
                    null,
                    PreviewDecorations::temperatureTooltip,
                    null,
                    false);
                case "wind-humidity" -> new PreviewStage(
                    step,
                    PreviewDecorations::humidity,
                    PreviewDecorations::windArrow,
                    PreviewDecorations::climateTooltip,
                    null,
                    false);
                case "climate-profiles" -> new PreviewStage(
                    step,
                    PreviewDecorations::biomeFamily,
                    null,
                    PreviewDecorations::biomeFamilyTooltip,
                    null,
                    true);
                case "terrain-regions" -> new PreviewStage(
                    step,
                    PreviewDecorations::biomeFamily,
                    null,
                    PreviewDecorations::terrainBiomeFamilyTooltip,
                    hex -> hex.terrainRegionId,
                    true);
                case "terrain-climate-profiles" -> new PreviewStage(
                    step,
                    PreviewDecorations::biomeFamily,
                    null,
                    PreviewDecorations::terrainBiomeFamilyTooltip,
                    hex -> hex.terrainClimateProfileGroup,
                    true);
                default -> throw new IllegalArgumentException("Unknown preview stage " + step.id);
            };
            stages.add(stage);
        }
        return stages;
    }
}
