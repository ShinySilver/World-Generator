package com.irythill.rwg3.world;

import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldType;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.biome.WorldChunkManager;
import net.minecraft.world.biome.WorldChunkManagerHell;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.WorldEvent;

import com.cardinalstar.cubicchunks.api.IntRange;
import com.cardinalstar.cubicchunks.api.world.ICubicWorldType;
import com.cardinalstar.cubicchunks.api.worldgen.IWorldGenerator;
import com.cardinalstar.cubicchunks.server.CubeProviderServer;
import com.irythill.rwg3.world.biome.BiomeDemoLayout.Mode;
import com.irythill.rwg3.world.biome.RwgBiomeManager;
import com.irythill.rwg3.world.terrain.TerrainSurface;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;

public final class RwgCubicWorldType extends WorldType implements ICubicWorldType {

    private final Mode demo;

    public RwgCubicWorldType(String name, Mode demo) {
        super(name);
        this.demo = demo;
        MinecraftForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent
    public void chooseSpawn(WorldEvent.CreateSpawnPosition event) {
        World world = event.world;
        if (world.getWorldInfo()
            .getTerrainType() != this || world.provider.dimensionId != 0) return;
        if (demo != null) {
            world.getGameRules()
                .setOrCreateGameRule("doDaylightCycle", "false");
            world.setWorldTime(3000L);
        }
        if (!(world.getChunkProvider() instanceof CubeProviderServer)) return;
        IWorldGenerator generator = ((CubeProviderServer) world.getChunkProvider()).getWorldGenerator();
        if (generator instanceof CubicTerrainGenerator && ((CubicTerrainGenerator) generator).chooseSpawn())
            event.setCanceled(true);
    }

    @Override
    public WorldChunkManager getChunkManager(World world) {
        if (world.provider.dimensionId != 0) return super.getChunkManager(world);
        return world.isRemote ? new WorldChunkManagerHell(BiomeGenBase.plains, 0.4f)
            : new RwgBiomeManager(world.getSeed(), demo);
    }

    @Override
    public IChunkProvider getChunkGenerator(World world, String options) {
        return world.provider.dimensionId == 0 ? new CubicBootstrapChunkProvider(world)
            : super.getChunkGenerator(world, options);
    }

    @Override
    public IWorldGenerator createCubeGenerator(WorldServer world, IChunkProvider bootstrap) {
        return new CubicTerrainGenerator(world, ((RwgBiomeManager) world.getWorldChunkManager()).surface());
    }

    @Override
    public IntRange getGenerationRange(World world) {
        return new IntRange(TerrainSurface.MIN_Y, TerrainSurface.MAX_Y);
    }

    @Override
    public boolean hasCubicGeneratorForWorld(World world) {
        return world.provider.dimensionId == 0;
    }
}
