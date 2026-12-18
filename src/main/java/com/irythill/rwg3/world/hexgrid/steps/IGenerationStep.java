package com.irythill.rwg3.world.hexgrid.steps;

import com.irythill.rwg3.world.hexgrid.World;

/** One deterministic world generation pass. */
public interface IGenerationStep {

    void apply(long seed, World world);
}
