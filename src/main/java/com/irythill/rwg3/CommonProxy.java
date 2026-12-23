package com.irythill.rwg3;

import com.irythill.rwg3.world.RwgCubicWorldType;
import com.irythill.rwg3.world.biome.BiomeDemoLayout.Mode;
import com.irythill.rwg3.world.terrain.DemoConcrete;

public class CommonProxy {

    public void preInit() {
        RWG3Mod.LOG.info("Loading RWG3 {}", Tags.VERSION);
        DemoConcrete.register();
        new RwgCubicWorldType("RWG3", null);
        new RwgCubicWorldType("RWG3BiomeDemo", Mode.ALL);
        new RwgCubicWorldType("RWG3HotBiomeDemo", Mode.HOT);
        // Keep the registry name used by existing showcase saves.
        new RwgCubicWorldType("RWG3DeserticPool", Mode.UPDATED_HOT);
    }

    public void init() {}
}
