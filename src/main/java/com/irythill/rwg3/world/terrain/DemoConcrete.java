package com.irythill.rwg3.world.terrain;

import net.minecraft.block.Block;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;

import com.irythill.rwg3.RWG3Mod;
import com.irythill.rwg3.world.biome.BiomeDemoLayout.Marker;

import cpw.mods.fml.common.registry.GameRegistry;

/** Concrete marker blocks for the Minecraft 1.7.10 demo grid. */
public final class DemoConcrete extends Block {

    private static GroundSurface.Material yellow;
    private static GroundSurface.Material black;
    private final MapColor color;

    private DemoConcrete(String name, MapColor color) {
        super(Material.rock);
        this.color = color;
        setBlockName(RWG3Mod.MODID + "." + name);
        setBlockTextureName(RWG3Mod.MODID + ":" + name);
        setCreativeTab(CreativeTabs.tabBlock);
        setHardness(1.8f);
        setResistance(1.8f);
        setStepSound(soundTypePiston);
        setHarvestLevel("pickaxe", 0);
    }

    public static void register() {
        // TODO: Replace with Et Futurum concrete.
        yellow = register("yellow_concrete", MapColor.yellowColor);
        black = register("black_concrete", MapColor.blackColor);
    }

    private static GroundSurface.Material register(String name, MapColor color) {
        Block block = new DemoConcrete(name, color);
        GameRegistry.registerBlock(block, name);
        return new GroundSurface.Material(block, 0);
    }

    static GroundSurface.Material material(Marker marker) {
        return switch (marker) {
            case YELLOW -> yellow;
            case BLACK -> black;
            default -> null;
        };
    }

    @Override
    public MapColor getMapColor(int metadata) {
        return color;
    }
}
