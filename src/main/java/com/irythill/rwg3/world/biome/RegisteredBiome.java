package com.irythill.rwg3.world.biome;

import static com.irythill.rwg3.world.biome.BiomeCatalog.Surface.*;

import java.util.List;

import net.minecraft.entity.EnumCreatureType;
import net.minecraft.init.Blocks;
import net.minecraft.world.biome.BiomeGenBase;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

final class RegisteredBiome extends BiomeGenBase {

    private final BiomeGenBase source;

    RegisteredBiome(int id, String name, BiomeGenBase source, BiomeCatalog.Surface surface) {
        super(id);
        this.source = source;
        setBiomeName(name);
        color = source.color;
        waterColorMultiplier = source.waterColorMultiplier;
        temperature = source.temperature;
        rainfall = source.rainfall;
        rootHeight = source.rootHeight;
        heightVariation = source.heightVariation;
        if (!source.canSpawnLightningBolt()) setDisableRain();
        if (source.getEnableSnow()) setEnableSnow();
        topBlock = source.topBlock;
        fillerBlock = source.fillerBlock;
        field_150604_aj = source.field_150604_aj;
        if (surface == SAND || surface == RED_SAND || surface == MESA) {
            topBlock = fillerBlock = Blocks.sand;
            field_150604_aj = surface == SAND ? 0 : 1;
        }
    }

    @Override
    public List<SpawnListEntry> getSpawnableList(EnumCreatureType type) {
        return source.getSpawnableList(type);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public int getBiomeGrassColor(int x, int y, int z) {
        return source.getBiomeGrassColor(x, y, z);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public int getBiomeFoliageColor(int x, int y, int z) {
        return source.getBiomeFoliageColor(x, y, z);
    }
}
