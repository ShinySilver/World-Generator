package com.irythill.rwg3.world.decorations.features;

import java.util.Random;
import java.util.function.Function;

import net.minecraft.world.gen.feature.WorldGenerator;

import com.github.bsideup.jabel.Desugar;

@Desugar
public record DetachedFeature(int horizontal, int vertical, Function<Random, WorldGenerator> generator) {}
