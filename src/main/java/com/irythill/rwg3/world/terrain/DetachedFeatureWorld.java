package com.irythill.rwg3.world.terrain;

import java.io.File;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.profiler.Profiler;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import net.minecraft.world.WorldProvider;
import net.minecraft.world.WorldProviderSurface;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.biome.WorldChunkManager;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.chunk.storage.IChunkLoader;
import net.minecraft.world.gen.feature.WorldGenerator;
import net.minecraft.world.storage.IPlayerFileData;
import net.minecraft.world.storage.ISaveHandler;
import net.minecraft.world.storage.WorldInfo;

import com.cardinalstar.cubicchunks.api.worldgen.BoundedDetachedGenerationRegion;
import com.cardinalstar.cubicchunks.api.worldgen.DetachedAccessException;
import com.cardinalstar.cubicchunks.api.worldgen.DetachedGenerationRegion;
import com.cardinalstar.cubicchunks.api.worldgen.DetachedTerrainView;
import com.irythill.rwg3.utils.PeriodicNoise;

/** A worker-local World argument for block-only feature generators. */
public final class DetachedFeatureWorld extends World {

    private static final ThreadLocal<DetachedFeatureWorld> WORLDS = ThreadLocal.withInitial(DetachedFeatureWorld::new);

    private DetachedGenerationRegion region;
    private int yOffset;

    private DetachedFeatureWorld() {
        super(
            new NoStorage(),
            "RWG3 feature preview",
            new WorldSettings(0, WorldSettings.GameType.SURVIVAL, false, false, WorldType.DEFAULT),
            new DetachedProvider(),
            new Profiler());
    }

    public static boolean generate(WorldGenerator generator, DetachedGenerationRegion region, Random random, int x,
        int y, int z) {
        DetachedFeatureWorld world = WORLDS.get();
        if (world.region != null) throw new IllegalStateException("Recursive detached feature generation");
        world.region = region;
        // Older tree and flora generators still compare Y against the vanilla 0–255 range.
        world.yOffset = y < 64 || y > 160 ? y - 96 : 0;
        world.rand.setSeed(PeriodicNoise.hash(y, x, z));
        try {
            return generator.generate(world, random, x, y - world.yOffset, z);
        } finally {
            world.region = null;
        }
    }

    private static BoundedDetachedGenerationRegion buffer(DetachedTerrainView region, int x, int y, int z,
        int horizontal, int vertical) {
        return new BoundedDetachedGenerationRegion(
            region,
            x - horizontal,
            Math.max(TerrainSurface.MIN_Y, y - vertical),
            z - horizontal,
            x + horizontal,
            Math.min(TerrainSurface.MAX_Y - 1, y + vertical),
            z + horizontal);
    }

    public static boolean generateVanilla(WorldGenerator generator, DetachedGenerationRegion region, Random random,
        int x, int y, int z) {
        // The jungle and mushroom generators fit within these bounds, including their clearance reads.
        int vertical = 32;
        if (y >= TerrainSurface.MAX_Y - vertical) return false;
        DetachedTerrainView terrain = region instanceof DetachedTerrainView view ? view : new DetachedTerrainView() {

            @Override
            public Block getBlock(int x, int y, int z) {
                return region.getBlock(x, y, z);
            }

            @Override
            public int getMetadata(int x, int y, int z) {
                return region.getMetadata(x, y, z);
            }

            @Override
            public int getSurfaceY(int x, int z) {
                return region.getSurfaceY(x, z);
            }

            @Override
            public BiomeGenBase getBiome(int x, int z) {
                return region.getBiome(x, z);
            }
        };
        var buffer = buffer(terrain, x, y, z, 8, vertical);
        if (!generate(generator, buffer, random, x, y, z)) return false;
        for (var write : buffer.snapshotWrites())
            region.setBlock(write.getX(), write.getY(), write.getZ(), write.getBlock(), write.getMetadata());
        return true;
    }

    @Override
    public Block getBlock(int x, int y, int z) {
        return region.getBlock(x, y + yOffset, z);
    }

    @Override
    public int getBlockMetadata(int x, int y, int z) {
        return region.getMetadata(x, y + yOffset, z);
    }

    @Override
    public boolean setBlock(int x, int y, int z, Block block, int metadata, int flags) {
        int worldY = y + yOffset;
        if (block == region.getBlock(x, worldY, z) && metadata == region.getMetadata(x, worldY, z)) return false;
        region.setBlock(x, worldY, z, block, metadata);
        return true;
    }

    @Override
    public boolean setBlockMetadataWithNotify(int x, int y, int z, int metadata, int flags) {
        return setBlock(x, y, z, getBlock(x, y, z), metadata, flags);
    }

    @Override
    public int getHeightValue(int x, int z) {
        return Math.max(TerrainSurface.SEA, region.getSurfaceY(x, z)) - yOffset;
    }

    @Override
    public int getTopSolidOrLiquidBlock(int x, int z) {
        return getHeightValue(x, z);
    }

    @Override
    public int getPrecipitationHeight(int x, int z) {
        return getHeightValue(x, z);
    }

    @Override
    public BiomeGenBase getBiomeGenForCoords(int x, int z) {
        return region.getBiome(x, z);
    }

    @Override
    public int getHeight() {
        return 256;
    }

    @Override
    public int getActualHeight() {
        return getHeight();
    }

    @Override
    protected IChunkProvider createChunkProvider() {
        return null;
    }

    @Override
    public IChunkProvider getChunkProvider() {
        throw unsupported("chunk provider");
    }

    @Override
    public Chunk getChunkFromChunkCoords(int x, int z) {
        throw unsupported("chunk access");
    }

    @Override
    public boolean blockExists(int x, int y, int z) {
        region.getBlock(x, y + yOffset, z);
        return true;
    }

    @Override
    public int getSavedLightValue(EnumSkyBlock type, int x, int y, int z) {
        throw unsupported("saved light");
    }

    @Override
    public int getFullBlockLightValue(int x, int y, int z) {
        throw unsupported("light query");
    }

    @Override
    public int getBlockLightValue(int x, int y, int z) {
        throw unsupported("light query");
    }

    @Override
    public boolean canBlockSeeTheSky(int x, int y, int z) {
        throw unsupported("sky visibility query");
    }

    @Override
    public WorldChunkManager getWorldChunkManager() {
        throw unsupported("live biome manager");
    }

    @Override
    public long getSeed() {
        throw unsupported("world seed");
    }

    @Override
    public void scheduleBlockUpdate(int x, int y, int z, Block block, int delay) {
        throw unsupported("scheduled block update");
    }

    @Override
    public void scheduleBlockUpdateWithPriority(int x, int y, int z, Block block, int delay, int priority) {
        throw unsupported("scheduled block update with priority");
    }

    @Override
    public void notifyBlocksOfNeighborChange(int x, int y, int z, Block block, int exceptSide) {
        throw unsupported("block neighbor notification");
    }

    @Override
    public TileEntity getTileEntity(int x, int y, int z) {
        throw unsupported("tile entity read");
    }

    @Override
    public void setTileEntity(int x, int y, int z, TileEntity entity) {
        throw unsupported("tile entity write");
    }

    @Override
    public boolean spawnEntityInWorld(Entity entity) {
        throw unsupported("entity spawn");
    }

    @Override
    public Entity getEntityByID(int id) {
        throw unsupported("entity lookup");
    }

    @Override
    protected int func_152379_p() {
        return 0;
    }

    @Override
    public void calculateInitialSkylight() {}

    private static DetachedAccessException unsupported(String operation) {
        return new DetachedAccessException("Detached generator requested " + operation);
    }

    private static final class DetachedProvider extends WorldProviderSurface {

        @Override
        protected void registerWorldChunkManager() {}

        @Override
        public void calculateInitialWeather() {}
    }

    private static final class NoStorage implements ISaveHandler {

        @Override
        public WorldInfo loadWorldInfo() {
            return null;
        }

        @Override
        public void checkSessionLock() {
            throw unsupported("save lock");
        }

        @Override
        public IChunkLoader getChunkLoader(WorldProvider provider) {
            throw unsupported("chunk loading");
        }

        @Override
        public void saveWorldInfoWithPlayer(WorldInfo info, NBTTagCompound player) {
            throw unsupported("saving");
        }

        @Override
        public void saveWorldInfo(WorldInfo info) {
            throw unsupported("saving");
        }

        @Override
        public IPlayerFileData getSaveHandler() {
            throw unsupported("player storage");
        }

        @Override
        public void flush() {
            throw unsupported("flushing");
        }

        @Override
        public File getWorldDirectory() {
            throw unsupported("world directory");
        }

        @Override
        public File getMapFileFromName(String name) {
            return null;
        }

        @Override
        public String getWorldDirectoryName() {
            return "RWG3 detached";
        }
    }
}
