package com.irythill.rwg3.world.hexgrid.steps;

import com.irythill.rwg3.world.hexgrid.ClimateProfile;
import com.irythill.rwg3.world.hexgrid.Hex;
import com.irythill.rwg3.world.hexgrid.World;

/** Calibrates smooth climate affinities toward fixed world-level family shares. */
public final class ClimateProfileStep implements IGenerationStep {

    private static final double TEMPERATURE_SCALE = 12.0;
    private static final double HUMIDITY_SCALE = 24.0;
    private static final double SOFTMAX_TEMPERATURE = 0.72;
    private static final int CALIBRATION_PASSES = 400;
    private static final double CALIBRATION_RATE = 0.18;

    @Override
    public void apply(long seed, World world) {
        ClimateProfile[] families = ClimateProfile.values();
        int landCount = countLand(world);
        world.dominantClimateProfiles = new ClimateProfile[world.height.length];
        world.climateProfileShares = new double[families.length];
        if (landCount == 0) return;

        double[][] scores = rawScores(world, families);
        double[] bias = calibrate(world, scores, families, landCount);
        int[] counts = new int[families.length];
        for (int cell = 0; cell < world.height.length; cell++) {
            if (world.height[cell] <= World.SEA_LEVEL) continue;
            float[] weights = weights(scores[cell], bias);
            int dominant = dominant(scores[cell], bias);
            world.dominantClimateProfiles[cell] = families[dominant];
            counts[dominant]++;
            Hex hex = world.grid.get(world.index.coordinates.get(cell));
            hex.climateProfileWeights = weights;
            hex.dominantClimateProfile = families[dominant];
        }
        for (int family = 0; family < families.length; family++)
            world.climateProfileShares[family] = counts[family] * 100.0 / landCount;
    }

    private static int countLand(World world) {
        int count = 0;
        for (double height : world.height) if (height > World.SEA_LEVEL) count++;
        return count;
    }

    private static double[][] rawScores(World world, ClimateProfile[] families) {
        double[][] scores = new double[world.height.length][];
        for (int cell = 0; cell < world.height.length; cell++) {
            if (world.height[cell] <= World.SEA_LEVEL) continue;
            scores[cell] = new double[families.length];
            for (int family = 0; family < families.length; family++) {
                double temperature = (world.temperatureCelsius[cell] - families[family].idealTemperature)
                    / TEMPERATURE_SCALE;
                double humidity = (world.humidityPercent[cell] - families[family].idealHumidity) / HUMIDITY_SCALE;
                scores[cell][family] = -(temperature * temperature + humidity * humidity);
            }
        }
        return scores;
    }

    private static double[] calibrate(World world, double[][] scores, ClimateProfile[] families, int landCount) {
        double[] bias = new double[families.length];
        int[] counts = new int[families.length];
        for (int pass = 0; pass < CALIBRATION_PASSES; pass++) {
            for (int family = 0; family < counts.length; family++) counts[family] = 0;
            for (int cell = 0; cell < world.height.length; cell++) {
                if (scores[cell] != null) counts[dominant(scores[cell], bias)]++;
            }
            double maximumError = 0.0;
            for (int family = 0; family < families.length; family++) {
                double target = families[family].targetPercent / 100.0;
                double actual = counts[family] / (double) landCount;
                maximumError = Math.max(maximumError, Math.abs(target - actual));
                bias[family] += CALIBRATION_RATE * Math.log(target / Math.max(1.0 / landCount, actual));
            }
            center(bias);
            if (maximumError < 0.0025) break;
        }
        return bias;
    }

    private static int dominant(double[] scores, double[] bias) {
        int selected = 0;
        double best = scores[0] + bias[0];
        for (int family = 1; family < scores.length; family++) {
            double candidate = scores[family] + bias[family];
            if (candidate > best) {
                selected = family;
                best = candidate;
            }
        }
        return selected;
    }

    private static float[] weights(double[] scores, double[] bias) {
        double maximum = Double.NEGATIVE_INFINITY;
        for (int family = 0; family < scores.length; family++)
            maximum = Math.max(maximum, (scores[family] + bias[family]) / SOFTMAX_TEMPERATURE);
        double total = 0.0;
        double[] values = new double[scores.length];
        for (int family = 0; family < scores.length; family++) {
            values[family] = Math.exp((scores[family] + bias[family]) / SOFTMAX_TEMPERATURE - maximum);
            total += values[family];
        }
        float[] result = new float[scores.length];
        for (int family = 0; family < scores.length; family++)
            result[family] = (float) (values[family] / total * 100.0);
        return result;
    }

    private static void center(double[] values) {
        double mean = 0.0;
        for (double value : values) mean += value;
        mean /= values.length;
        for (int index = 0; index < values.length; index++) values[index] -= mean;
    }
}
