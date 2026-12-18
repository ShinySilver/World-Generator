package com.irythill.rwg3;

import com.irythill.rwg3.world.RwgCubicWorldType;

public class CommonProxy {

    public void preInit() {
        RWG3Mod.LOG.info("Loading RWG3 {}", Tags.VERSION);
        new RwgCubicWorldType(false);
        new RwgCubicWorldType(true);
    }

    public void init() {}
}
