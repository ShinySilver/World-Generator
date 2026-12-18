package com.irythill.rwg3.world.decorations.recipes;

import java.util.function.Supplier;

import net.minecraft.world.gen.feature.WorldGenerator;

import com.irythill.rwg3.world.decorations.features.StructuralFeature;
import com.irythill.rwg3.world.terrain.DetachedFeatureWorld;

public final class DecorationRecipes {

    private DecorationRecipes() {}

    public static DecorationRecipe sequence(DecorationRecipe... recipes) {
        var ordered = recipes.clone();
        return context -> { for (DecorationRecipe recipe : ordered) recipe.decorate(context); };
    }

    public static DecorationRecipe surface(int attempts, int ceiling, StructuralFeature feature) {
        return context -> context.placement()
            .surface(attempts, ceiling, feature);
    }

    public static DecorationRecipe scatter(int attempts, int minY, int rangeY, int ceiling, StructuralFeature feature) {
        return context -> context.placement()
            .scatter(attempts, minY, rangeY, ceiling, feature);
    }

    public static DecorationRecipe chance(int denominator, DecorationRecipe recipe) {
        return context -> {
            if (context.random()
                .nextInt(denominator) == 0) recipe.decorate(context);
        };
    }

    public static StructuralFeature vanilla(Supplier<? extends WorldGenerator> generator) {
        return (region, random, x, y, z) -> DetachedFeatureWorld
            .generateVanilla(generator.get(), region, random, x, y, z);
    }
}
