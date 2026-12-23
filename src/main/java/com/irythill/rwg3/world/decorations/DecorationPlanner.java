package com.irythill.rwg3.world.decorations;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Predicate;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.gen.feature.WorldGenerator;

import com.cardinalstar.cubicchunks.api.world.ChunkPreview.BlockOverride;
import com.cardinalstar.cubicchunks.api.worldgen.DetachedAccessException;
import com.cardinalstar.cubicchunks.api.worldgen.DetachedGenerationRegion;
import com.cardinalstar.cubicchunks.api.worldgen.DetachedTerrainView;
import com.github.bsideup.jabel.Desugar;
import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import com.irythill.rwg3.RWG3Mod;
import com.irythill.rwg3.utils.PeriodicNoise;
import com.irythill.rwg3.world.biome.BiomeCatalog.Variant;
import com.irythill.rwg3.world.decorations.features.BlobFeature;
import com.irythill.rwg3.world.decorations.features.DetachedFeature;
import com.irythill.rwg3.world.decorations.features.StructuralFeature;
import com.irythill.rwg3.world.decorations.recipes.DecorationRecipe;
import com.irythill.rwg3.world.decorations.recipes.DecorationRecipe.ChunkDecoration;
import com.irythill.rwg3.world.decorations.recipes.DecorationRecipe.DecorationPass;
import com.irythill.rwg3.world.decorations.recipes.PointDecorations;
import com.irythill.rwg3.world.decorations.recipes.PointDecorations.Channel;
import com.irythill.rwg3.world.hexgrid.HexBiomePlacement.Boundary;
import com.irythill.rwg3.world.hexgrid.World;
import com.irythill.rwg3.world.terrain.DetachedFeatureWorld;
import com.irythill.rwg3.world.terrain.GroundSurface;
import com.irythill.rwg3.world.terrain.SurfaceSampler;
import com.irythill.rwg3.world.terrain.TerrainSurface;

/** Immutable solid feature edits shared by cube generation and detached previews. */
public final class DecorationPlanner {

    private static final int SIZE = 16;
    private static final int HORIZONTAL = 16;
    private static final int VERTICAL = 32;
    private static final int RWG2_TREE_VERTICAL = 52;
    public static final int MIN_DECORATION_Y = TerrainSurface.SEA - 32;
    private static final Set<Class<?>> REPORTED_GENERATORS = ConcurrentHashMap.newKeySet();
    private static final int PERIOD_CHUNKS = (int) World.BLOCK_WIDTH / SIZE;
    private static final Overlay EMPTY = new Overlay(Collections.emptyMap(), new BitSet());
    private final SurfaceSampler surface;
    private final PeriodicNoise rwg2Noise;
    private final long seed;
    private final BiFunction<Integer, Integer, GroundSurface> terrain;
    private final Cache<Long, List<Edit>> sources = CacheBuilder.newBuilder()
        .maximumSize(4096)
        .build();
    private final Cache<Long, Map<Long, List<Edit>>> wideSources = CacheBuilder.newBuilder()
        .maximumSize(256)
        .build();
    private final Cache<Long, Overlay> targets = CacheBuilder.newBuilder()
        .maximumSize(4096)
        .build();

    private final Cache<Long, List<Edit>> floraSources = CacheBuilder.newBuilder()
        .maximumSize(256)
        .build();
    private final Cache<Long, Overlay> detailedTargets = CacheBuilder.newBuilder()
        .maximumSize(256)
        .build();

    public DecorationPlanner(SurfaceSampler surface, BiFunction<Integer, Integer, GroundSurface> terrain) {
        this.surface = surface;
        seed = surface.seed();
        this.terrain = terrain;
        rwg2Noise = new PeriodicNoise(seed ^ 0x7D268B8F2DB69455L);
    }

    public Overlay at(int chunkX, int chunkZ) {
        if (!surface.hasTerrain(chunkX, chunkZ)) return EMPTY;
        try {
            return targets.get(key(chunkX, chunkZ), () -> gather(chunkX, chunkZ));
        } catch (ExecutionException exception) {
            throw new IllegalStateException("Could not assemble RWG3 decorations", exception.getCause());
        }
    }

    public Overlay detailedAt(int chunkX, int chunkZ) {
        if (!surface.hasTerrain(chunkX, chunkZ)) return EMPTY;
        if (!hasFlora(chunkX, chunkZ, 1)) return at(chunkX, chunkZ);
        try {
            return detailedTargets.get(key(chunkX, chunkZ), () -> gatherDetail(chunkX, chunkZ));
        } catch (ExecutionException exception) {
            throw new IllegalStateException("Could not assemble RWG3 surface flora", exception.getCause());
        }
    }

    private boolean hasFlora(int chunkX, int chunkZ, int reach) {
        return surface.findVariant(
            chunkX,
            chunkZ,
            reach,
            variant -> !variant.surfaceDetail()
                .isEmpty())
            != null;
    }

    private Overlay gatherDetail(int chunkX, int chunkZ) throws ExecutionException {
        Map<Integer, TreeMap<Integer, BlockOverride>> columns = new HashMap<>();
        BitSet occupiedCubes = new BitSet();
        for (int z = chunkZ - 1; z <= chunkZ + 1; z++) {
            for (int x = chunkX - 1; x <= chunkX + 1; x++) {
                if (!hasFlora(x, z, 0)) continue;
                int sourceX = x;
                int sourceZ = z;
                addTargetEdits(
                    columns,
                    occupiedCubes,
                    floraSources.get(key(x, z), () -> flora(sourceX, sourceZ)),
                    chunkX,
                    chunkZ);
            }
        }
        Overlay solid = at(chunkX, chunkZ);
        if (columns.isEmpty()) return solid;
        solid.columns.forEach((column, edits) -> {
            var combined = columns.computeIfAbsent(column, ignored -> new TreeMap<>());
            for (BlockOverride edit : edits) combined.put(edit.y(), edit);
        });
        occupiedCubes.or(solid.occupiedCubes);
        return freeze(columns, occupiedCubes);
    }

    private List<Edit> flora(int chunkX, int chunkZ) {
        Map<Long, Overlay> structures = new HashMap<>();
        // Resolve structural dependencies before borrowing the thread's detached World.
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                int x = chunkX + dx;
                int z = chunkZ + dz;
                structures.put(key(x, z), at(x, z));
            }
        }
        return runPasses(chunkX, chunkZ, structures, Variant::surfaceDetail, pass -> true).stream()
            .filter(edit -> edit.position.y >= MIN_DECORATION_Y)
            .collect(java.util.stream.Collectors.toList());
    }

    private List<Edit> runPasses(int chunkX, int chunkZ, Map<Long, Overlay> structures,
        Function<Variant, List<DecorationPass>> recipes, Predicate<DecorationPass> filter) {
        List<Edit> result = new ArrayList<>();
        var variants = surface.decorationVariants(
            chunkX,
            chunkZ,
            variant -> recipes.apply(variant)
                .stream()
                .anyMatch(filter));
        var passes = new ArrayList<BoundPass>();
        for (Variant variant : variants) {
            for (DecorationPass pass : recipes.apply(variant)) {
                if (filter.test(pass)) passes.add(new BoundPass(variant, pass));
            }
        }
        passes.sort(Comparator.comparingInt(bound -> bound.pass.order()));
        int x = chunkX * SIZE;
        int z = chunkZ * SIZE;
        for (BoundPass bound : passes) {
            var edits = new HashMap<Position, BlockOverride>();
            Random random = decorationRandom(chunkX, chunkZ, bound.pass.salt());
            bound.pass.recipe()
                .decorate(
                    new DecorationRecipe.Context(
                        seed,
                        rwg2Noise,
                        x,
                        z,
                        random,
                        new RecipePlacement(bound.variant, x, z, random, edits, structures)));
            edits.forEach((position, block) -> result.add(new Edit(position, block)));
        }
        return result;
    }

    @Desugar
    private record BoundPass(Variant variant, DecorationPass pass) {}

    private Random decorationRandom(int chunkX, int chunkZ, long salt) {
        return new Random(
            PeriodicNoise
                .hash(seed ^ salt, Math.floorMod(chunkX, PERIOD_CHUNKS), Math.floorMod(chunkZ, PERIOD_CHUNKS)));
    }

    private Overlay gather(int chunkX, int chunkZ) throws ExecutionException {
        Map<Integer, TreeMap<Integer, BlockOverride>> columns = new HashMap<>();
        BitSet occupiedCubes = new BitSet();
        int reach = (HORIZONTAL + SIZE - 1) / SIZE;
        for (int z = chunkZ - reach; z <= chunkZ + reach; z++) {
            for (int x = chunkX - reach; x <= chunkX + reach; x++) {
                int sourceX = x;
                int sourceZ = z;
                addTargetEdits(
                    columns,
                    occupiedCubes,
                    sources.get(key(x, z), () -> plan(sourceX, sourceZ)),
                    chunkX,
                    chunkZ);
            }
        }
        int wideReach = (surface.structureReach() + SIZE - 1) / SIZE;
        if (wideReach > reach
            && surface.findVariant(chunkX, chunkZ, wideReach, DecorationPlanner::hasWideStructures) != null) {
            for (int z = chunkZ - wideReach; z <= chunkZ + wideReach; z++) {
                for (int x = chunkX - wideReach; x <= chunkX + wideReach; x++) {
                    if (surface.findVariant(x, z, 0, DecorationPlanner::hasWideStructures) == null) continue;
                    int sourceX = x;
                    int sourceZ = z;
                    var writes = wideSources.get(key(x, z), () -> indexWideEdits(sourceX, sourceZ));
                    addTargetEdits(
                        columns,
                        occupiedCubes,
                        writes.getOrDefault(key(chunkX, chunkZ), Collections.emptyList()),
                        chunkX,
                        chunkZ);
                }
            }
        }
        return freeze(columns, occupiedCubes);
    }

    private static boolean hasWideStructures(Variant variant) {
        return variant.extraStructures()
            .stream()
            .anyMatch(pass -> pass.reach() > HORIZONTAL);
    }

    private Map<Long, List<Edit>> indexWideEdits(int chunkX, int chunkZ) {
        Map<Long, List<Edit>> byTarget = new HashMap<>();
        for (Edit edit : runPasses(
            chunkX,
            chunkZ,
            Collections.emptyMap(),
            Variant::extraStructures,
            pass -> pass.reach() > HORIZONTAL)) {
            long key = key(Math.floorDiv(edit.position.x, SIZE), Math.floorDiv(edit.position.z, SIZE));
            byTarget.computeIfAbsent(key, ignored -> new ArrayList<>())
                .add(edit);
        }
        byTarget.replaceAll((key, edits) -> Collections.unmodifiableList(edits));
        return Collections.unmodifiableMap(byTarget);
    }

    private static Overlay freeze(Map<Integer, TreeMap<Integer, BlockOverride>> columns, BitSet occupiedCubes) {
        if (columns.isEmpty()) return EMPTY;
        Map<Integer, List<BlockOverride>> result = new HashMap<>();
        columns.forEach(
            (index, edits) -> result.put(index, Collections.unmodifiableList(new ArrayList<>(edits.values()))));
        return new Overlay(Collections.unmodifiableMap(result), occupiedCubes);
    }

    private static void addTargetEdits(Map<Integer, TreeMap<Integer, BlockOverride>> columns, BitSet occupiedCubes,
        List<Edit> source, int chunkX, int chunkZ) {
        for (Edit edit : source) {
            Position pos = edit.position;
            if (Math.floorDiv(pos.x, SIZE) != chunkX || Math.floorDiv(pos.z, SIZE) != chunkZ) continue;
            int index = (pos.z & 15) * SIZE + (pos.x & 15);
            columns.computeIfAbsent(index, ignored -> new TreeMap<>())
                .merge(pos.y, edit.block, DecorationPlanner::overlap);
            occupiedCubes.set(Math.floorDiv(pos.y - TerrainSurface.MIN_Y, SIZE));
        }
    }

    // One means placed, zero means unsuitable terrain, and minus one means the generator needs more capabilities.
    private static int runDetached(WorldGenerator generator, RecipeRegion region, Random random, int x, int y, int z,
        int horizontal, int vertical) {
        region.detachedHorizontal = horizontal;
        region.detachedVertical = vertical;
        try {
            return DetachedFeatureWorld.generate(generator, region, random, x, y, z) ? 1 : 0;
        } catch (DetachedAccessException failure) {
            if (REPORTED_GENERATORS.add(generator.getClass())) {
                RWG3Mod.LOG.error(
                    "Detached generator " + generator.getClass()
                        .getName() + " failed at (" + x + ", " + y + ", " + z + ")",
                    failure);
            }
            return -1;
        } finally {
            region.detachedHorizontal = 0;
        }
    }

    private static BlockOverride overlap(BlockOverride existing, BlockOverride incoming) {
        // Keep trunks and other solids when they intersect a neighboring leaf canopy.
        if (existing.block()
            .getMaterial() == Material.leaves) return incoming;
        if ((existing.block() == Blocks.vine || existing.block() == Blocks.cocoa) && incoming.block()
            .getMaterial()
            .blocksMovement()) return incoming;
        // A single plant from a neighboring source must not displace the bottom of a double plant.
        if (incoming.block() == Blocks.double_plant
            && (existing.block() == Blocks.tallgrass || existing.block() == Blocks.red_flower
                || existing.block() == Blocks.yellow_flower))
            return incoming;
        return existing;
    }

    private List<Edit> plan(int chunkX, int chunkZ) {
        if (!surface.hasDecoratedTerrain(chunkX, chunkZ)) return Collections.emptyList();
        int baseX = chunkX * SIZE;
        int baseZ = chunkZ * SIZE;
        int wrappedX = Math.floorMod(chunkX, PERIOD_CHUNKS);
        int wrappedZ = Math.floorMod(chunkZ, PERIOD_CHUNKS);
        List<Edit> result = new ArrayList<>();
        var chunkDecorators = surface.decorationVariants(
            chunkX,
            chunkZ,
            variant -> !variant.structures()
                .isEmpty());
        if (!chunkDecorators.isEmpty()) {
            Map<Position, BlockOverride> recipeEdits = new HashMap<>();
            var components = new ArrayList<BoundChunk>();
            for (Variant variant : chunkDecorators) {
                for (ChunkDecoration recipe : variant.structures()) components.add(new BoundChunk(variant, recipe));
            }
            components.sort(Comparator.comparingInt(bound -> bound.recipe.order()));
            for (BoundChunk bound : components) {
                Random random = decorationRandom(
                    chunkX,
                    chunkZ,
                    bound.recipe.saltMultiplier() * bound.variant.decorationSalt());
                bound.recipe.recipe()
                    .decorate(
                        new DecorationRecipe.Context(
                            seed,
                            rwg2Noise,
                            baseX,
                            baseZ,
                            random,
                            new RecipePlacement(
                                bound.variant,
                                baseX,
                                baseZ,
                                random,
                                recipeEdits,
                                Collections.emptyMap())));
            }
            recipeEdits.forEach((position, block) -> result.add(new Edit(position, block)));
        }
        Map<Position, BlockOverride> sharedTreeEdits = null;
        for (Channel feature : Channel.values()) {
            int trials = feature == Channel.TREE ? 5 : feature == Channel.SHRUB ? 3 : 2;
            long channel = seed ^ (0xC6BC279692B5CC83L * (feature.ordinal() + 1));
            Random anchors = new Random(PeriodicNoise.hash(channel, wrappedX, wrappedZ));
            for (int attempt = 0; attempt < trials; attempt++) {
                int x = baseX + anchors.nextInt(SIZE);
                int z = baseZ + anchors.nextInt(SIZE);
                GroundSurface ground = terrain.apply(x, z);
                if (ground.variant == null) continue;
                PointDecorations points = ground.variant.points();
                if (points == null) continue;
                long pointSeed = PeriodicNoise
                    .hash(channel ^ attempt, wrappedX * SIZE + (x & 15), wrappedZ * SIZE + (z & 15));
                Random random = new Random(pointSeed);
                if (random.nextDouble() >= points.density(feature)) continue;
                int y = ground.elevation + 1;
                if (y <= TerrainSurface.SEA || y >= TerrainSurface.MAX_Y) continue;
                if (feature == Channel.TREE && ground.variant.detachedTree() != null) {
                    if (sharedTreeEdits == null) sharedTreeEdits = new HashMap<>();
                    place(
                        ground.variant,
                        feature,
                        new RecipeRegion(x, y, z, Collections.emptyMap(), sharedTreeEdits, VERTICAL),
                        random,
                        x,
                        y,
                        z);
                    continue;
                }
                RecipeRegion region = new RecipeRegion(x, y, z);
                if (!place(ground.variant, feature, region, random, x, y, z)) continue;
                region.edits.forEach((position, block) -> result.add(new Edit(position, block)));
            }
        }
        if (sharedTreeEdits != null)
            sharedTreeEdits.forEach((position, block) -> result.add(new Edit(position, block)));
        result.addAll(
            runPasses(
                chunkX,
                chunkZ,
                Collections.emptyMap(),
                Variant::extraStructures,
                pass -> pass.reach() <= HORIZONTAL));
        return Collections.unmodifiableList(result);
    }

    @Desugar
    private record BoundChunk(Variant variant, ChunkDecoration recipe) {}

    private final class RecipePlacement implements DecorationRecipe.Placement {

        private final Variant variant;
        private final int baseX;
        private final int baseZ;
        private final Random random;
        private final Map<Position, BlockOverride> edits;
        private final Map<Long, Overlay> structures;

        private RecipePlacement(Variant variant, int baseX, int baseZ, Random random,
            Map<Position, BlockOverride> edits, Map<Long, Overlay> structures) {
            this.variant = variant;
            this.baseX = baseX;
            this.baseZ = baseZ;
            this.random = random;
            this.edits = edits;
            this.structures = structures;
        }

        @Override
        public Boundary boundaryAt(int x, int z) {
            return surface.boundaryAt(x, z);
        }

        @Override
        public double borderDistance(int x, int z) {
            return surface.borderDistance(x, z, variant);
        }

        @Override
        public int elevationAt(int x, int z) {
            GroundSurface ground = terrain.apply(x, z);
            return matches(ground) ? ground.elevation : Integer.MIN_VALUE;
        }

        @Override
        public void detachedAt(int x, int y, int z, Random random, DetachedFeature feature) {
            WorldGenerator generator = feature.generator()
                .apply(random);
            if (generator == null) return;
            var region = new RecipeRegion(x, y, z, structures, edits, feature.vertical());
            runDetached(generator, region, random, x, y, z, feature.horizontal(), feature.vertical());
        }

        @Override
        public void surface(int attempts, int margin, int ceiling, StructuralFeature feature) {
            for (int attempt = 0; attempt < attempts; attempt++) {
                int x = baseX + margin + random.nextInt(SIZE - 2 * margin);
                int z = baseZ + margin + random.nextInt(SIZE - 2 * margin);
                surfaceAt(x, z, ceiling, feature);
            }
        }

        @Override
        public void surfaceAt(int x, int z, int ceiling, StructuralFeature feature) {
            GroundSurface ground = terrain.apply(x, z);
            int y = ground.elevation + 1;
            if (matches(ground) && y < ceiling && y < TerrainSurface.MAX_Y) place(feature, x, y, z);
        }

        @Override
        public void scatter(int attempts, int minY, int rangeY, int ceiling, StructuralFeature feature) {
            for (int attempt = 0; attempt < attempts; attempt++) {
                int x = baseX + random.nextInt(SIZE);
                int y = minY + random.nextInt(rangeY);
                int z = baseZ + random.nextInt(SIZE);
                if (y < TerrainSurface.SEA - 3 || y >= ceiling || y >= TerrainSurface.MAX_Y) continue;
                if (matches(terrain.apply(x, z))) place(feature, x, y, z);
            }
        }

        private boolean matches(GroundSurface ground) {
            return ground.variant == variant;
        }

        private void place(StructuralFeature feature, int x, int y, int z) {
            var region = new RecipeRegion(x, y, z, structures, edits, RWG2_TREE_VERTICAL);
            if (feature instanceof BlobFeature boulder) boulder.generate(region, random, x, y, z, variant);
            else feature.generate(region, random, x, y, z);
        }
    }

    private static boolean place(Variant variant, Channel channel, RecipeRegion region, Random random, int x, int y,
        int z) {
        DetachedFeature feature = channel == Channel.TREE ? variant.detachedTree() : null;
        if (feature != null) {
            WorldGenerator generator = feature.generator()
                .apply(random);
            int placed = runDetached(generator, region, random, x, y, z, feature.horizontal(), feature.vertical());
            if (placed >= 0) return placed == 1;
        }
        return variant.points()
            .generate(channel, region, random, x, y, z, variant);
    }

    private static long key(int x, int z) {
        return ((long) z << 32) | (x & 0xffffffffL);
    }

    @Desugar
    private record Position(int x, int y, int z) {}

    @Desugar
    private record Edit(Position position, BlockOverride block) {}

    public static final class Overlay {

        private final Map<Integer, List<BlockOverride>> columns;
        private final BitSet occupiedCubes;

        private Overlay(Map<Integer, List<BlockOverride>> columns, BitSet occupiedCubes) {
            this.columns = columns;
            this.occupiedCubes = occupiedCubes;
        }

        public boolean intersectsCube(int cubeY) {
            int index = cubeY - TerrainSurface.MIN_Y / SIZE;
            return index >= 0 && occupiedCubes.get(index);
        }

        public List<BlockOverride> at(int index) {
            return columns.getOrDefault(index, Collections.emptyList());
        }
    }

    private final class RecipeRegion implements DetachedGenerationRegion, DetachedTerrainView {

        private final int anchorX;
        private final int anchorY;
        private final int anchorZ;
        private final int vertical;
        private int detachedHorizontal;
        private int detachedVertical;
        private final Map<Long, Overlay> structures;
        private final Map<Position, BlockOverride> edits;

        private RecipeRegion(int x, int y, int z) {
            this(x, y, z, Collections.emptyMap());
        }

        private RecipeRegion(int x, int y, int z, Map<Long, Overlay> structures) {
            this(x, y, z, structures, new HashMap<>(), VERTICAL);
        }

        private RecipeRegion(int x, int y, int z, Map<Long, Overlay> structures, Map<Position, BlockOverride> edits,
            int vertical) {
            this.vertical = vertical;
            this.structures = structures;
            this.edits = edits;
            anchorX = x;
            anchorY = y;
            anchorZ = z;
        }

        @Override
        public Block getBlock(int x, int y, int z) {
            BlockOverride edit = overrideAt(x, y, z);
            return edit == null ? terrain.apply(x, z)
                .at(y).block : edit.block();
        }

        @Override
        public int getMetadata(int x, int y, int z) {
            BlockOverride edit = overrideAt(x, y, z);
            return edit == null ? terrain.apply(x, z)
                .at(y).metadata : edit.metadata();
        }

        private BlockOverride overrideAt(int x, int y, int z) {
            checkDetachedBounds(x, y, z);
            BlockOverride local = edits.get(new Position(x, y, z));
            if (local != null || structures.isEmpty()) return local;
            Overlay structure = structures.get(key(Math.floorDiv(x, SIZE), Math.floorDiv(z, SIZE)));
            if (structure == null) return null;
            for (BlockOverride edit : structure.at((z & 15) * SIZE + (x & 15))) {
                if (edit.y() == y) return edit;
                if (edit.y() > y) break;
            }
            return null;
        }

        @Override
        public void setBlock(int x, int y, int z, Block block, int metadata) {
            if (detachedHorizontal != 0) {
                checkDetachedBounds(x, y, z);
                if (block == null || metadata < 0 || metadata > 15) throw new IllegalArgumentException("block state");
                edits.put(new Position(x, y, z), new BlockOverride(y, block, metadata));
                return;
            }
            if (Math.abs(x - anchorX) > HORIZONTAL || Math.abs(z - anchorZ) > HORIZONTAL
                || Math.abs(y - anchorY) > vertical
                || y < TerrainSurface.MIN_Y
                || y >= TerrainSurface.MAX_Y) return;
            GroundSurface ground = terrain.apply(x, z);
            Block original = ground.at(y).block;
            // RWG2 cacti and vanilla tree soil hooks can replace the exposed soil.
            if (original != Blocks.air && !(y == ground.elevation
                && (original == Blocks.grass && (block == Blocks.dirt || block == Blocks.sand)
                    || original == Blocks.dirt && block == Blocks.sand)))
                return;
            var position = new Position(x, y, z);
            edits.merge(position, new BlockOverride(y, block, metadata), DecorationPlanner::overlap);
        }

        @Override
        public int getSurfaceY(int x, int z) {
            checkDetachedBounds(x, anchorY, z);
            return terrain.apply(x, z).elevation + 1;
        }

        @Override
        public BiomeGenBase getBiome(int x, int z) {
            checkDetachedBounds(x, anchorY, z);
            return terrain.apply(x, z).biome;
        }

        private void checkDetachedBounds(int x, int y, int z) {
            if (detachedHorizontal == 0) return;
            if (Math.abs(x - anchorX) > detachedHorizontal || Math.abs(z - anchorZ) > detachedHorizontal
                || Math.abs(y - anchorY) > detachedVertical
                || y < TerrainSurface.MIN_Y
                || y >= TerrainSurface.MAX_Y)
                throw new DetachedAccessException("Detached access outside bounds at " + x + "," + y + "," + z);
        }
    }
}
