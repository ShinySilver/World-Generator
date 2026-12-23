package com.irythill.rwg3.world.decorations.recipes;

import java.util.Random;

import com.github.bsideup.jabel.Desugar;
import com.irythill.rwg3.utils.PeriodicNoise;
import com.irythill.rwg3.world.decorations.features.DetachedFeature;
import com.irythill.rwg3.world.decorations.features.StructuralFeature;
import com.irythill.rwg3.world.hexgrid.HexBiomePlacement.Boundary;

@FunctionalInterface
public interface DecorationRecipe {

    void decorate(Context context);

    @Desugar
    record Context(long seed, PeriodicNoise noise, int x, int z, Random random, Placement placement) {}

    @Desugar
    record ChunkDecoration(int order, long saltMultiplier, DecorationRecipe recipe) {}

    /** A recipe with its own random stream and a bounded horizontal footprint. */
    @Desugar
    record DecorationPass(long salt, int reach, int order, DecorationRecipe recipe) {}

    interface Placement {

        default void surface(int attempts, int ceiling, StructuralFeature feature) {
            surface(attempts, 0, ceiling, feature);
        }

        void surface(int attempts, int margin, int ceiling, StructuralFeature feature);

        int elevationAt(int x, int z);

        double borderDistance(int x, int z);

        Boundary boundaryAt(int x, int z);

        void detachedAt(int x, int y, int z, Random random, DetachedFeature feature);

        void surfaceAt(int x, int z, int ceiling, StructuralFeature feature);

        void scatter(int attempts, int minY, int rangeY, int ceiling, StructuralFeature feature);
    }
}
