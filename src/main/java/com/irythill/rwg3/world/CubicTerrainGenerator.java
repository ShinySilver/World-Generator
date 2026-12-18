package com.irythill.rwg3.world;

import static com.irythill.rwg3.world.terrain.TerrainSurface.MAX_Y;
import static com.irythill.rwg3.world.terrain.TerrainSurface.MIN_Y;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.block.Block;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.init.Blocks;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.ChunkPosition;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.chunk.Chunk;

import com.cardinalstar.cubicchunks.api.ICube;
import com.cardinalstar.cubicchunks.api.world.ChunkPreview;
import com.cardinalstar.cubicchunks.api.world.ChunkPreview.BlockOverride;
import com.cardinalstar.cubicchunks.api.world.ColumnIntervalManifest;
import com.cardinalstar.cubicchunks.api.world.LodColumnSnapshot;
import com.cardinalstar.cubicchunks.api.worldgen.ChunkPreviewRequest;
import com.cardinalstar.cubicchunks.api.worldgen.DecorationDetail;
import com.cardinalstar.cubicchunks.api.worldgen.GenerationResult;
import com.cardinalstar.cubicchunks.api.worldgen.IChunkPreviewGenerator;
import com.cardinalstar.cubicchunks.api.worldgen.IColumnIntervalGenerator;
import com.cardinalstar.cubicchunks.api.worldgen.ISpeculativeCubeGenerator;
import com.cardinalstar.cubicchunks.api.worldgen.IWorldGenerator;
import com.cardinalstar.cubicchunks.api.worldgen.SpeculativeColumnRequest;
import com.cardinalstar.cubicchunks.server.chunkio.CubeInitLevel;
import com.cardinalstar.cubicchunks.server.chunkio.IPreloadFailureDelegate;
import com.cardinalstar.cubicchunks.util.CubePos;
import com.cardinalstar.cubicchunks.world.core.IColumnInternal;
import com.cardinalstar.cubicchunks.world.cube.Cube;
import com.cardinalstar.cubicchunks.world.cube.blockview.CubeBlockView;
import com.cardinalstar.cubicchunks.world.cube.blockview.UniformBlockView;
import com.falsepattern.endlessids.mixin.helpers.ChunkBiomeHook;
import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import com.gtnewhorizon.gtnhlib.util.data.BlockMeta;
import com.irythill.rwg3.world.biome.BiomeDemoLayout;
import com.irythill.rwg3.world.decorations.DecorationPlanner;
import com.irythill.rwg3.world.decorations.DecorationPlanner.Overlay;
import com.irythill.rwg3.world.terrain.GroundSurface;
import com.irythill.rwg3.world.terrain.SurfaceSampler;
import com.irythill.rwg3.world.terrain.TerrainSurface;

final class CubicTerrainGenerator implements IWorldGenerator, IPreloadFailureDelegate, ISpeculativeCubeGenerator,
    IColumnIntervalGenerator, IChunkPreviewGenerator {

    private static final int SIZE = Cube.SIZE;
    private static final int SEA = TerrainSurface.SEA;
    private static final UniformBlockView STONE = new UniformBlockView(new BlockMeta(Blocks.stone, 0));
    private static final UniformBlockView WATER = new UniformBlockView(new BlockMeta(Blocks.water, 0));

    private final World world;
    private final SurfaceSampler surface;
    private final DecorationPlanner decorations;
    private final Cache<Long, ColumnPlan> columns = CacheBuilder.newBuilder()
        .maximumSize(8192)
        .build();
    private final ConcurrentHashMap<Long, CompletableFuture<ColumnPlan>> pending = new ConcurrentHashMap<>();

    CubicTerrainGenerator(World world, SurfaceSampler surface) {
        this.world = world;
        this.surface = surface;
        decorations = new DecorationPlanner(surface, this::groundAt);
    }

    // Search the periodic height field without generating cubes. The clearance
    // keeps the initial spawn away from shorelines and the usual spawn fuzz.
    boolean chooseSpawn() {
        if (surface.isDemo()) {
            int center = BiomeDemoLayout.TILE_BLOCKS / 2;
            for (int radius = 0; radius < center; radius++) {
                for (int offset = -radius; offset <= radius; offset++) {
                    if (trySpawn(center + offset, center - radius) || trySpawn(center + offset, center + radius)
                        || trySpawn(center - radius, center + offset)
                        || trySpawn(center + radius, center + offset)) return true;
                }
            }
            return false;
        }

        int step = 64;
        int limit = (int) (com.irythill.rwg3.world.hexgrid.World.BLOCK_WIDTH / 2);
        for (int radius = 0; radius <= limit; radius += step) {
            for (int z = -radius; z <= radius; z += step) {
                for (int x = -radius; x <= radius; x += step) {
                    if (Math.max(Math.abs(x), Math.abs(z)) != radius) continue;
                    if (trySpawn(x, z)) return true;
                }
            }
        }
        return false;
    }

    private boolean trySpawn(int x, int z) {
        int surfaceY = surface.sample(x, z).elevation;
        if (surfaceY < (surface.isDemo() ? SEA : SEA + 8) || surfaceY >= MAX_Y - 2 || !clearSpawn(x, surfaceY + 1, z))
            return false;
        world.getWorldInfo()
            .setSpawnPosition(x, surfaceY + 1, z);
        return true;
    }

    private boolean clearSpawn(int x, int feetY, int z) {
        Overlay overlay = surface.isDemo() ? decorations.detailedAt(Math.floorDiv(x, SIZE), Math.floorDiv(z, SIZE))
            : decorations.at(Math.floorDiv(x, SIZE), Math.floorDiv(z, SIZE));
        for (BlockOverride edit : overlay.at((z & (SIZE - 1)) * SIZE + (x & (SIZE - 1)))) {
            if (edit.y() == feetY || edit.y() == feetY + 1) return false;
        }
        return true;
    }

    private ColumnPlan plan(int x, int z) {
        long key = ((long) z << 32) | (x & 0xffffffffL);
        ColumnPlan cached = columns.getIfPresent(key);
        if (cached != null) return cached;
        CompletableFuture<ColumnPlan> created = new CompletableFuture<>();
        CompletableFuture<ColumnPlan> existing = pending.putIfAbsent(key, created);
        if (existing != null) return existing.join();
        try {
            // A previous owner may have published between our lookup and claim.
            ColumnPlan result = columns.getIfPresent(key);
            if (result == null) {
                result = new ColumnPlan(surface, x, z);
                columns.put(key, result);
            }
            created.complete(result);
            return result;
        } catch (RuntimeException | Error failure) {
            created.completeExceptionally(failure);
            throw failure;
        } finally {
            pending.remove(key, created);
        }
    }

    private GroundSurface groundAt(int blockX, int blockZ) {
        ColumnPlan plan = plan(Math.floorDiv(blockX, SIZE), Math.floorDiv(blockZ, SIZE));
        return plan.ground[(blockZ & (SIZE - 1)) * SIZE + (blockX & (SIZE - 1))];
    }

    private Chunk createColumn(int x, int z) {
        Chunk column = new Chunk(world, x, z);
        ((IColumnInternal) column).setColumn(true);
        short[] biomes = ((ChunkBiomeHook) column).getBiomeShortArray();
        ColumnPlan plan = plan(x, z);
        for (int index = 0; index < biomes.length; index++) biomes[index] = (short) plan.ground[index].biome.biomeID;
        return column;
    }

    @Override
    public GenerationResult<Chunk> provideColumn(World requestedWorld, int x, int z) {
        if (requestedWorld != world) throw new IllegalArgumentException("Column requested for another world");
        return new GenerationResult<>(createColumn(x, z));
    }

    @Override
    public GenerationResult<Cube> provideCube(Chunk column, int x, int y, int z) {
        boolean create = column == null;
        if (create) column = createColumn(x, z);
        if (column.xPosition != x || column.zPosition != z) {
            throw new IllegalArgumentException("Cube does not match supplied column");
        }
        ColumnPlan plan = plan(x, z);
        Kind kind = plan.classify(y);
        Overlay overlay = needsDecorationCheck(kind, y) ? decorations.detailedAt(x, z) : null;
        if (overlay != null && !overlay.intersectsCube(y)) overlay = null;
        if (overlay != null) kind = Kind.MIXED;
        Cube cube;
        short[] opacity = new short[SIZE * SIZE];
        int sealed = 0;
        switch (kind) {
            case STONE:
                cube = new Cube(column, y, STONE);
                Arrays.fill(opacity, (short) 0xffff);
                sealed = Cube.ALL_FACES;
                break;
            case WATER:
                cube = new Cube(column, y, WATER);
                if (Blocks.water.getLightOpacity() > 0) Arrays.fill(opacity, (short) 0xffff);
                break;
            case MIXED:
                cube = new Cube(column, y);
                sealed = fill(cube, plan, opacity, overlay);
                break;
            default:
                cube = new Cube(column, y);
        }
        if (create) {
            return new GenerationResult<>(cube, Collections.singletonList(column), null, opacity, (byte) sealed);
        }
        return new GenerationResult<>(cube, opacity, (byte) sealed);
    }

    private static int fill(Cube cube, ColumnPlan plan, short[] opacity, Overlay overlay) {
        CubeBlockView blocks = new CubeBlockView(cube);
        int sealed = Cube.ALL_FACES;
        int baseY = cube.getY() * SIZE;
        for (int z = 0; z < SIZE; z++) {
            for (int x = 0; x < SIZE; x++) {
                int index = z * SIZE + x;
                List<BlockOverride> edits = overlay == null ? Collections.emptyList() : overlay.at(index);
                int editIndex = 0;
                while (editIndex < edits.size() && edits.get(editIndex)
                    .y() < baseY) editIndex++;
                int mask = 0;
                for (int y = 0; y < SIZE; y++) {
                    Block block;
                    int metadata;
                    int worldY = baseY + y;
                    if (editIndex < edits.size() && edits.get(editIndex)
                        .y() == worldY) {
                        BlockOverride edit = edits.get(editIndex++);
                        block = edit.block();
                        metadata = edit.metadata();
                    } else {
                        var material = plan.ground[index].at(worldY);
                        block = material.block;
                        metadata = material.metadata;
                    }
                    if (block != Blocks.air) blocks.setBlock(x, y, z, block, metadata);
                    int lightOpacity = block.getLightOpacity();
                    if (lightOpacity > 0) mask |= 1 << y;
                    if (lightOpacity < 255) {
                        if (x == 0) sealed &= ~Cube.FACE_NEG_X;
                        if (x == SIZE - 1) sealed &= ~Cube.FACE_POS_X;
                        if (y == 0) sealed &= ~Cube.FACE_NEG_Y;
                        if (y == SIZE - 1) sealed &= ~Cube.FACE_POS_Y;
                        if (z == 0) sealed &= ~Cube.FACE_NEG_Z;
                        if (z == SIZE - 1) sealed &= ~Cube.FACE_POS_Z;
                    }
                }
                opacity[index] = (short) mask;
            }
        }
        return sealed;
    }

    @Override
    public void onColumnPreloadFailed(ChunkCoordIntPair pos) {
        plan(pos.chunkXPos, pos.chunkZPos);
    }

    @Override
    public void onCubePreloadFailed(CubePos pos, CubeInitLevel actual, CubeInitLevel wanted) {
        if (actual.ordinal() < CubeInitLevel.Generated.ordinal()
            && wanted.ordinal() >= CubeInitLevel.Generated.ordinal()) {
            plan(pos.getX(), pos.getZ());
        }
    }

    @Override
    public SpeculativeCubeHint classifyCube(int x, int y, int z) {
        ColumnPlan plan = plan(x, z);
        Kind kind = plan.classify(y);
        if (kind == Kind.AIR) {
            return needsDecorationCheck(kind, y) && decorations.detailedAt(x, z)
                .intersectsCube(y) ? SpeculativeCubeHint.GENERATE : SpeculativeCubeHint.VIRTUAL_AIR;
        }
        if (kind == Kind.STONE) return SpeculativeCubeHint.SEALED;
        return SpeculativeCubeHint.GENERATE;
    }

    @Override
    public ColumnIntervalManifest describeColumn(int x, int z, int minY, int maxY) {
        if (minY > maxY) throw new IllegalArgumentException("Reversed cube interval");
        ColumnPlan plan = plan(x, z);
        ColumnIntervalManifest.Builder result = ColumnIntervalManifest.builder(1);
        int start = minY;
        Overlay overlay = maxY >= Math.floorDiv(DecorationPlanner.MIN_DECORATION_Y, SIZE) && minY < MAX_Y / SIZE
            ? decorations.detailedAt(x, z)
            : null;
        ColumnIntervalManifest.State state = intervalState(plan, overlay, minY);
        for (long y = (long) minY + 1; y <= maxY; y++) {
            ColumnIntervalManifest.State next = intervalState(plan, overlay, (int) y);
            if (state == next) continue;
            result.add(start, (int) (y - 1), state);
            start = (int) y;
            state = next;
        }
        return result.add(start, maxY, state)
            .build();
    }

    @Override
    public LodColumnSnapshot generateSpeculativeColumn(SpeculativeColumnRequest request) {
        int minimum = request.getMinimumBlockY();
        int maximum = request.getMaximumBlockY();
        if (minimum > maximum) throw new IllegalArgumentException("Invalid speculative Y interval");
        ChunkPreview<?, ?> preview = previewChunk(
            new ChunkPreviewRequest(
                request.getColumnX(),
                request.getColumnZ(),
                minimum,
                maximum,
                0,
                SIZE,
                0,
                SIZE,
                1,
                request.getDetail()));
        var columns = new LodColumnSnapshot.Column[SIZE * SIZE];
        var biomes = new BiomeGenBase[columns.length];
        for (int x = 0; x < SIZE; x++) {
            for (int z = 0; z < SIZE; z++) {
                int index = x * SIZE + z;
                columns[index] = new LodColumnSnapshot.Column(preview.combinedRunsAt(x, z));
                biomes[index] = preview.terrain()
                    .biomeAt(x, z);
            }
        }
        return new LodColumnSnapshot(columns, biomes, minimum, maximum, 1);
    }

    @Override
    public ChunkPreview<?, ?> previewChunk(ChunkPreviewRequest request) {
        ColumnPlan plan = plan(request.chunkX(), request.chunkZ());
        var terrain = new ChunkPreview.TerrainColumns() {

            @Override
            public BiomeGenBase biomeAt(int x, int z) {
                return plan.ground[z * SIZE + x].biome;
            }

            @Override
            public LodColumnSnapshot.Run[] runsAt(int x, int z) {
                var runs = new java.util.ArrayList<LodColumnSnapshot.Run>(4);
                visitRuns(
                    x,
                    z,
                    (minY, maxY, block, metadata) -> runs.add(new LodColumnSnapshot.Run(minY, maxY, block, metadata)));
                return runs.toArray(new LodColumnSnapshot.Run[0]);
            }

            @Override
            public void visitRuns(int x, int z, ChunkPreview.RunVisitor visitor) {
                visitTerrainRuns(plan.ground[z * SIZE + x], request.minY(), request.maxY(), visitor);
            }
        };
        if (request.detail() == DecorationDetail.TERRAIN) {
            return new ChunkPreview<>(terrain, (x, z) -> Collections.emptyList(), DecorationDetail.TERRAIN);
        }
        boolean fullSurface = surface.isDemo() || request.detail()
            .ordinal() >= DecorationDetail.SURFACE.ordinal();
        DecorationDetail achievedDetail = fullSurface ? DecorationDetail.SURFACE : DecorationDetail.STRUCTURAL;
        if (plan.empty || request.maxY() < MIN_Y
            || request.minY() >= MAX_Y
            || plan.classify(Math.floorDiv(request.maxY(), SIZE)) == Kind.STONE) {
            return new ChunkPreview<>(terrain, (x, z) -> Collections.emptyList(), achievedDetail);
        }
        Overlay overlay = fullSurface ? decorations.detailedAt(request.chunkX(), request.chunkZ())
            : decorations.at(request.chunkX(), request.chunkZ());
        return new ChunkPreview<>(terrain, (x, z) -> {
            if (x < request.minX() || x >= request.maxX() || z < request.minZ() || z >= request.maxZ()) {
                return Collections.emptyList();
            }
            int index = z * SIZE + x;
            return editsInRange(overlay.at(index), request.minY(), request.maxY());
        }, achievedDetail);
    }

    private static List<BlockOverride> editsInRange(List<BlockOverride> edits, int minY, int maxY) {
        int start = 0;
        while (start < edits.size() && edits.get(start)
            .y() < minY) start++;
        int end = start;
        while (end < edits.size() && edits.get(end)
            .y() <= maxY) end++;
        return edits.subList(start, end);
    }

    private static void visitTerrainRuns(GroundSurface ground, int minimum, int maximum,
        ChunkPreview.RunVisitor visitor) {
        if (ground == GroundSurface.VOID) return;
        int start = Math.max(minimum, MIN_Y);
        int end = Math.min(maximum, MAX_Y - 1);
        if (start > end) return;
        int surface = ground.elevation;
        int stoneTop = TerrainSurface.stoneTop(surface);
        visitRun(visitor, start, Math.min(end, stoneTop), Blocks.stone, 0);
        if (end <= stoneTop) return;
        var filler = ground.at(surface - 1);
        visitRun(visitor, Math.max(start, stoneTop + 1), Math.min(end, surface - 1), filler.block, filler.metadata);
        var top = ground.at(surface);
        visitRun(visitor, Math.max(start, surface), Math.min(end, surface), top.block, top.metadata);
        visitRun(visitor, Math.max(start, surface + 1), Math.min(end, SEA - 1), Blocks.water, 0);
    }

    private static void visitRun(ChunkPreview.RunVisitor visitor, int start, int end, net.minecraft.block.Block block,
        int metadata) {
        if (start <= end) visitor.visit(start, end, block, metadata);
    }

    private static boolean needsDecorationCheck(Kind kind, int cubeY) {
        return kind != Kind.STONE && cubeY >= Math.floorDiv(DecorationPlanner.MIN_DECORATION_Y, SIZE)
            && cubeY < MAX_Y / SIZE;
    }

    private static ColumnIntervalManifest.State intervalState(ColumnPlan plan, Overlay overlay, int cubeY) {
        Kind kind = plan.classify(cubeY);
        if (kind == Kind.AIR && (overlay == null || !overlay.intersectsCube(cubeY)))
            return ColumnIntervalManifest.State.PROVEN_EMPTY;
        if (kind == Kind.STONE) return ColumnIntervalManifest.State.STRUCTURALLY_CULLED;
        return ColumnIntervalManifest.State.READY;
    }

    @Override
    public void populate(Cube cube) {
        cube.markPopulated(Cube.POP_ALL);
    }

    @Override
    public void recreateStructures(ICube cube) {}

    @Override
    public void recreateStructures(Chunk column) {}

    @Override
    @SuppressWarnings("unchecked")
    public List<BiomeGenBase.SpawnListEntry> getPossibleCreatures(EnumCreatureType type, int x, int y, int z) {
        return world.getBiomeGenForCoords(x, z)
            .getSpawnableList(type);
    }

    @Override
    public ChunkPosition getNearestStructure(String name, int x, int y, int z) {
        return null;
    }

    private enum Kind {
        AIR,
        STONE,
        WATER,
        MIXED
    }

    private static final class ColumnPlan {

        private final GroundSurface[] ground = new GroundSurface[SIZE * SIZE];
        private final boolean empty;
        private final int maxSurface;
        private final int minStoneTop;

        ColumnPlan(SurfaceSampler sampler, int x, int z) {
            empty = !sampler.hasTerrain(x, z);
            if (empty) {
                Arrays.fill(ground, GroundSurface.VOID);
                maxSurface = GroundSurface.VOID.elevation;
                minStoneTop = maxSurface;
                return;
            }
            int highest = Integer.MIN_VALUE;
            int stoneTop = Integer.MAX_VALUE;
            for (int index = 0; index < ground.length; index++) {
                GroundSurface surface = sampler.sample(x * SIZE + index % SIZE, z * SIZE + index / SIZE);
                ground[index] = surface;
                highest = Math.max(highest, surface.elevation);
                stoneTop = Math.min(stoneTop, TerrainSurface.stoneTop(surface.elevation));
            }
            maxSurface = highest;
            minStoneTop = stoneTop;
        }

        Kind classify(int cubeY) {
            if (empty || cubeY < MIN_Y / SIZE || cubeY >= MAX_Y / SIZE) return Kind.AIR;
            int bottom = cubeY * SIZE;
            int top = bottom + SIZE - 1;
            if (top <= minStoneTop) return Kind.STONE;
            if (bottom > maxSurface && bottom >= SEA) return Kind.AIR;
            if (bottom > maxSurface && top < SEA) return Kind.WATER;
            return Kind.MIXED;
        }
    }
}
