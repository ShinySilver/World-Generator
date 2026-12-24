package com.irythill.rwg3.world.biome;

import static com.irythill.rwg3.world.biome.BiomeCatalog.LegacyBiomePool.*;
import static com.irythill.rwg3.world.biome.BiomeCatalog.Placement.*;
import static com.irythill.rwg3.world.biome.BiomeCatalog.Surface.*;
import static com.irythill.rwg3.world.biome.BiomeCatalogEntry.builder;
import static com.irythill.rwg3.world.biome.BiomeTerrain.canyon;
import static com.irythill.rwg3.world.biome.BiomeTerrain.duneValley;
import static com.irythill.rwg3.world.biome.BiomeTerrain.grassland;
import static com.irythill.rwg3.world.biome.BiomeTerrain.hills;
import static com.irythill.rwg3.world.decorations.recipes.DecorationRecipes.surface;
import static com.irythill.rwg3.world.decorations.recipes.DecorationRecipes.vanilla;
import static com.irythill.rwg3.world.decorations.recipes.PointDecorations.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.init.Blocks;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.gen.feature.WorldGenBigMushroom;
import net.minecraftforge.common.BiomeDictionary;

import com.github.bsideup.jabel.Desugar;
import com.irythill.rwg3.world.biome.BiomeCatalogEntry.Binding;
import com.irythill.rwg3.world.biome.BiomeTerrain.Preset;
import com.irythill.rwg3.world.decorations.features.BlobFeature;
import com.irythill.rwg3.world.decorations.features.DetachedFeature;
import com.irythill.rwg3.world.decorations.features.TreeFeatures;
import com.irythill.rwg3.world.decorations.recipes.DecorationRecipe.ChunkDecoration;
import com.irythill.rwg3.world.decorations.recipes.DecorationRecipe.DecorationPass;
import com.irythill.rwg3.world.decorations.recipes.DesertRecipes;
import com.irythill.rwg3.world.decorations.recipes.ForestRecipes;
import com.irythill.rwg3.world.decorations.recipes.JungleRecipes;
import com.irythill.rwg3.world.decorations.recipes.PointDecorations;
import com.irythill.rwg3.world.decorations.recipes.VanillaRecipes;
import com.irythill.rwg3.world.hexgrid.ClimateProfile;
import com.irythill.rwg3.world.hexgrid.steps.TerrainRegionsStep.TerrainRegionKind;
import com.irythill.rwg3.world.support.BOPBiome;
import com.irythill.rwg3.world.support.BopBiomeSource;
import com.irythill.rwg3.world.support.BopDecorators;
import com.irythill.rwg3.world.support.VanillaBiome;
import com.irythill.rwg3.world.terrain.GroundSurface.Material;

/** Land variants from Realistic-World-Gen-2's rwg2-biomes.csv, source revision 852c279. */
public final class BiomeCatalog {

    @Desugar
    public record Affinity(ClimateProfile climate, Tag tag) {

        public boolean matches(ClimateProfile neighbor, Set<Tag> tags) {
            return (climate == null || climate == neighbor) && (tag == null || tags.contains(tag));
        }
    }

    @Desugar
    public record Candidate(Variant variant, Set<Tag> tags, Affinity onlyNear, Affinity preferredNear,
        Affinity poolOnlyNear, Affinity poolPreferredNear) {

        public boolean baseline() {
            return onlyNear == null && poolOnlyNear == null;
        }
    }

    @Desugar
    private record PoolAffinity(Affinity onlyNear, Affinity preferredNear) {}

    private static List<Candidate> resolvePoolAffinities(BiomeFamily family, List<Candidate> candidates) {
        Map<TerrainRegionKind, PoolAffinity> rules = new EnumMap<>(TerrainRegionKind.class);
        for (Candidate candidate : candidates) {
            if (candidate.poolOnlyNear() == null && candidate.poolPreferredNear() == null) continue;
            TerrainRegionKind category = candidate.variant()
                .terrainCategory();
            PoolAffinity rule = new PoolAffinity(candidate.poolOnlyNear(), candidate.poolPreferredNear());
            PoolAffinity previous = rules.putIfAbsent(category, rule);
            if (previous != null && !previous.equals(rule))
                throw new IllegalStateException("Conflicting pool affinities for " + family + "/" + category);
        }
        List<Candidate> resolved = new ArrayList<>();
        for (Candidate candidate : candidates) {
            PoolAffinity rule = rules.get(
                candidate.variant()
                    .terrainCategory());
            resolved.add(
                rule == null ? candidate
                    : new Candidate(
                        candidate.variant(),
                        candidate.tags(),
                        candidate.onlyNear(),
                        candidate.preferredNear(),
                        rule.onlyNear(),
                        rule.preferredNear()));
        }
        return Collections.unmodifiableList(resolved);
    }

    private Map<BiomeFamily, List<Candidate>> familyCandidates;

    public List<Candidate> candidates(BiomeFamily family) {
        return familyCandidates.getOrDefault(family, Collections.emptyList());
    }

    public enum LegacyBiomePool {

        HOT,
        COLD,
        TEMPERATE,
        JUNGLE;

        public static final List<LegacyBiomePool> DISPLAY_ORDER = Collections
            .unmodifiableList(java.util.Arrays.asList(HOT, JUNGLE, TEMPERATE, COLD));
    }

    public enum Tag {
        RED_SAND,
        WHITE_SAND,
        DEAD,
        OASIS
    }

    public enum Placement {
        CORE,
        HOT_BORDER,
        COLD_BORDER,
        SMALL,
        SMALL_ISLAND,
        LARGE_ISLAND
    }

    public enum Surface {

        GRASS,
        SAND,
        RED_SAND,
        ROCKY_SAND,
        ROCKY_RED_SAND,
        OASIS,
        RED_OASIS,
        DUNE_OASIS,
        RED_DUNE_OASIS,
        MESA,
        LUSH_RED_MESA_CANYON,
        CANYON,
        GRASS_CANYON,
        ROCKY,
        BOP,
        BOP_MIX,
        BOP_ROCKY,
        TAIGA_LAKES,
        TAIGA_MOUNTAINS,
        TUNDRA,
        FOREST_FLOOR,
        HIGHLAND_TAIGA;

        int sandMetadata() {
            return switch (this) {
                case SAND, ROCKY_SAND -> 0;
                case RED_SAND, ROCKY_RED_SAND, MESA, LUSH_RED_MESA_CANYON -> 1;
                default -> -1;
            };
        }
    }

    @Desugar
    public record TreeMaterials(Material trunk, Material leaves) {}

    @Desugar
    public record Variant(int decorationSalt, BiomeGenBase biome, BiomeTerrain.Relief terrain, Surface surface,
        PointDecorations points, TreeMaterials treeMaterials, List<ChunkDecoration> structures,
        List<DecorationPass> extraStructures, List<DecorationPass> surfaceDetail, DetachedFeature detachedTree,
        Material top, Material filler, BiomeFamily family, Set<BiomeFamily> secondaryFamilies,
        TerrainRegionKind terrainCategory) {

        public Variant(int decorationSalt, BiomeGenBase biome, BiomeTerrain.Relief terrain, Surface surface,
            PointDecorations points, TreeMaterials treeMaterials) {
            this(
                decorationSalt,
                biome,
                terrain,
                surface,
                points,
                treeMaterials,
                Collections.emptyList(),
                Collections.emptyList(),
                Collections.emptyList(),
                null,
                null,
                Collections.emptySet(),
                TerrainRegionKind.UNCLASSIFIED);
        }

        Variant(int decorationSalt, BiomeGenBase biome, BiomeTerrain.Relief terrain, Surface surface,
            PointDecorations points, TreeMaterials treeMaterials, List<ChunkDecoration> structures,
            List<DecorationPass> extraStructures, List<DecorationPass> surfaceDetail, DetachedFeature detachedTree,
            BiomeFamily family, Set<BiomeFamily> secondaryFamilies, TerrainRegionKind terrainCategory) {
            this(
                decorationSalt,
                biome,
                terrain,
                surface,
                points,
                treeMaterials,
                structures,
                extraStructures,
                surfaceDetail,
                detachedTree,
                new Material(biome.topBlock, biome.field_150604_aj),
                new Material(biome.fillerBlock, Math.max(0, surface.sandMetadata())),
                family,
                secondaryFamilies,
                terrainCategory);
        }

        public boolean usesSlope() {
            return surface == ROCKY_SAND || surface == ROCKY_RED_SAND
                || surface == MESA
                || surface == LUSH_RED_MESA_CANYON
                || surface == CANYON
                || surface == OASIS
                || surface == RED_OASIS
                || surface == GRASS_CANYON
                || surface == ROCKY
                || surface == BOP_ROCKY
                || surface == TAIGA_LAKES
                || surface == TAIGA_MOUNTAINS
                || surface == HIGHLAND_TAIGA
                || surface == TUNDRA
                || surface == FOREST_FLOOR;
        }
    }

    private static volatile BiomeCatalog active;
    private final Map<LegacyBiomePool, Map<Placement, List<Variant>>> pools;
    private final List<Variant> unassignedVariants;
    private final int structureReach;

    private BiomeCatalog(Map<LegacyBiomePool, Map<Placement, List<Variant>>> pools, List<Variant> unassignedVariants) {
        this.unassignedVariants = Collections.unmodifiableList(unassignedVariants);
        pools.values()
            .forEach(
                placements -> placements.replaceAll((placement, variants) -> Collections.unmodifiableList(variants)));
        pools.replaceAll((climate, placements) -> Collections.unmodifiableMap(placements));
        this.pools = Collections.unmodifiableMap(pools);

        var registeredVariants = new ArrayList<>(unassignedVariants);
        pools.values()
            .forEach(
                placements -> placements.values()
                    .forEach(registeredVariants::addAll));
        structureReach = registeredVariants.stream()
            .flatMap(
                variant -> variant.extraStructures()
                    .stream())
            .mapToInt(DecorationPass::reach)
            .max()
            .orElse(0);
    }

    public int structureReach() {
        return structureReach;
    }

    public static Set<ClimateProfile> profilesFor(BiomeGenBase biome) {
        BiomeCatalog catalog = active;
        if (catalog == null) return Collections.emptySet();
        Set<ClimateProfile> profiles = EnumSet.noneOf(ClimateProfile.class);
        for (ClimateProfile profile : ClimateProfile.values()) {
            for (BiomeFamily family : profile.families()) {
                if (catalog.candidates(family)
                    .stream()
                    .anyMatch(
                        candidate -> candidate.variant()
                            .biome() == biome))
                    profiles.add(profile);
            }
        }
        return profiles;
    }

    public static BiomeCatalog active() {
        BiomeCatalog catalog = active;
        if (catalog == null) throw new IllegalStateException("biomes have not been registered");
        return catalog;
    }

    @Desugar
    public record CatalogBiome(String name, String generatorName, BiomeFamily family,
        Set<BiomeFamily> secondaryFamilies, Surface surface, String source, int relativeBiomeId,
        Map<LegacyBiomePool, Set<Placement>> placements, Set<Tag> tags, TerrainRegionKind terrainCategory,
        boolean bopSource, boolean baseline) {}

    /** Includes optional biome definitions for the standalone planner. */
    public static List<CatalogBiome> catalogBiomes() {
        List<CatalogBiome> biomes = new ArrayList<>();
        for (BiomeCatalogEntry entry : entries(new BopBiomeSource(false))) {
            Map<LegacyBiomePool, Set<Placement>> placements = new EnumMap<>(LegacyBiomePool.class);
            for (Binding binding : entry.bindings()) {
                for (LegacyBiomePool climate : binding.climates()) {
                    placements.computeIfAbsent(climate, key -> EnumSet.noneOf(Placement.class))
                        .add(binding.placement());
                }
            }
            placements.replaceAll((climate, values) -> Collections.unmodifiableSet(values));
            biomes.add(
                new CatalogBiome(
                    entry.name(),
                    entry.generatorName(),
                    entry.family(),
                    entry.secondaryFamilies(),
                    entry.surface(),
                    entry.source()
                        .name(),
                    entry.relativeBiomeId(),
                    Collections.unmodifiableMap(placements),
                    entry.tags(),
                    entry.terrainCategory(),
                    entry.source()
                        .bop(),
                    entry.onlyNear() == null && entry.poolOnlyNear() == null));
        }
        biomes.sort(Comparator.comparing(CatalogBiome::name, String.CASE_INSENSITIVE_ORDER));
        return Collections.unmodifiableList(biomes);
    }

    private static List<BiomeCatalogEntry> entries(BopBiomeSource support) {
        List<BiomeCatalogEntry> entries = new ArrayList<>();
        entries.addAll(hotEntries(support));
        entries.addAll(coldEntries(support));
        entries.addAll(wetEntries(support));
        entries.add(tropics(support));
        Set<Integer> ids = new HashSet<>();
        for (BiomeCatalogEntry entry : entries) {
            if (!ids.add(entry.relativeBiomeId()))
                throw new IllegalStateException("Duplicate biome ID " + entry.relativeBiomeId());
        }
        return entries;
    }

    public static void register(int baseId) {
        List<BiomeCatalogEntry> entries = entries(new BopBiomeSource(true));
        entries.removeIf(
            entry -> entry.source()
                .biome() == null);

        validateIds(baseId, entries);
        Map<LegacyBiomePool, Map<Placement, List<Variant>>> pools = new EnumMap<>(LegacyBiomePool.class);
        List<Variant> unassignedVariants = new ArrayList<>();
        Map<BiomeFamily, List<Candidate>> candidates = new EnumMap<>(BiomeFamily.class);
        for (BiomeCatalogEntry entry : entries) {
            BiomeGenBase source = entry.source()
                .biome();
            BiomeGenBase biome = new RegisteredBiome(
                baseId + entry.relativeBiomeId(),
                entry.name(),
                source,
                entry.surface());
            BiomeDictionary.registerBiomeType(biome, BiomeDictionary.getTypesForBiome(source));
            if (entry.family() != null) entry.family()
                .register(biome);
            boolean firstBinding = true;
            for (Binding binding : entry.bindings()) {
                Variant variant = new Variant(
                    binding.decorationSalt(),
                    biome,
                    entry.terrain(),
                    entry.surface(),
                    entry.points(),
                    entry.source()
                        .materials(),
                    entry.structures(),
                    entry.extraStructures(),
                    entry.surfaceDetail(),
                    entry.detachedTree(),
                    entry.family(),
                    entry.secondaryFamilies(),
                    entry.terrainCategory());
                if (firstBinding && entry.family() != null) {
                    candidates.computeIfAbsent(entry.family(), ignored -> new ArrayList<>())
                        .add(
                            new Candidate(
                                variant,
                                entry.tags(),
                                entry.onlyNear(),
                                entry.preferredNear(),
                                entry.poolOnlyNear(),
                                entry.poolPreferredNear()));
                    firstBinding = false;
                }
                if (binding.climates()
                    .isEmpty()) unassignedVariants.add(variant);
                for (LegacyBiomePool climate : binding.climates()) {
                    pools.computeIfAbsent(climate, ignored -> new EnumMap<>(Placement.class))
                        .computeIfAbsent(binding.placement(), ignored -> new ArrayList<>())
                        .add(variant);
                }
            }
        }
        candidates.replaceAll(BiomeCatalog::resolvePoolAffinities);
        BiomeCatalog catalog = new BiomeCatalog(pools, unassignedVariants);
        catalog.familyCandidates = Collections.unmodifiableMap(candidates);
        ClimateProfile.validate(catalog);
        active = catalog;
    }

    private static void validateIds(int baseId, List<BiomeCatalogEntry> entries) {
        var slots = BiomeGenBase.getBiomeGenArray();
        Set<Integer> ids = new HashSet<>();
        for (BiomeCatalogEntry entry : entries) {
            long id = (long) baseId + entry.relativeBiomeId();
            if (baseId < 0 || id < 0 || id >= slots.length || id >= 0xffff)
                throw new IllegalStateException(entry.name() + " has an invalid ID " + id);
            if (!ids.add((int) id)) throw new IllegalStateException(entry.name() + " has a duplicate ID " + id);
            if (slots[(int) id] != null) {
                throw new IllegalStateException(
                    entry.name() + " needs ID "
                        + id
                        + ", occupied by "
                        + slots[(int) id].biomeName
                        + ". Change biomes.baseId before creating a world.");
            }
        }
    }

    private static BiomeCatalogEntry tropics(BopBiomeSource support) {
        return BiomeCatalogEntry.builder(118, "Tropics", BOPBiome.TROPICS)
            .terrain(Preset.MARSH, BOP)
            .decorate(builder -> builder.bopTrees(12, 0))
            .at(SMALL_ISLAND, HOT)
            .atWithDecorationSalt(119, SMALL, HOT)
            // TODO: Give this Tropics variant its littoral placement.
            .atWithDecorationSalt(116, CORE, JUNGLE)
            .atWithDecorationSalt(117, SMALL_ISLAND, JUNGLE)
            .build(support);
    }

    private static final Comparator<Variant> DEMO_ORDER = Comparator
        .comparing(Variant::family, Comparator.nullsLast(Comparator.naturalOrder()))
        .thenComparing(variant -> variant.biome().biomeName, String.CASE_INSENSITIVE_ORDER)
        .thenComparingInt(variant -> variant.biome().biomeID);

    List<Variant> unassignedDemoVariants() {
        List<Variant> variants = new ArrayList<>();
        unassignedVariants.stream()
            .sorted(DEMO_ORDER)
            .forEach(variants::add);
        return variants;
    }

    public List<Variant> demoVariants(List<LegacyBiomePool> climates) {
        Set<Integer> seen = new HashSet<>();
        List<Variant> variants = new ArrayList<>();
        for (LegacyBiomePool climate : climates) {
            pools.getOrDefault(climate, Collections.emptyMap())
                .values()
                .stream()
                .flatMap(List::stream)
                .sorted(DEMO_ORDER)
                .filter(variant -> variant.biome() != BiomeGenBase.plains && seen.add(variant.biome().biomeID))
                .forEach(variants::add);
        }
        return variants;
    }

    List<BiomeGenBase> spawnBiomes() {
        Set<BiomeGenBase> biomes = new LinkedHashSet<>();
        biomes.add(BiomeGenBase.plains);
        for (ClimateProfile profile : ClimateProfile.values()) {
            for (BiomeFamily family : profile.families()) {
                for (Candidate candidate : candidates(family)) biomes.add(
                    candidate.variant()
                        .biome());
            }
        }
        for (Map<Placement, List<Variant>> placements : pools.values()) {
            for (List<Variant> pool : placements.values()) {
                for (Variant variant : pool) biomes.add(variant.biome);
            }
        }
        return new ArrayList<>(biomes);
    }

    private static List<BiomeCatalogEntry> hotEntries(BopBiomeSource support) {
        BiomeTerrain.NamedRelief flats = grassland(70, 180, 7, 100, 38, 260, false);
        BiomeTerrain.NamedRelief brushland = grassland(90, 180, 13, 100, 38, 260, true);

        BiomeTerrain.NamedRelief dryCanyon = canyon(35);
        BiomeTerrain.NamedRelief largeDunes = duneValley(300);
        List<BiomeCatalogEntry> entries = new ArrayList<>(
            Arrays.asList(
                BiomeCatalogEntry.builder(33, "Hot Plains (Canyon)", VanillaBiome.SAVANNA)
                    .terrain(dryCanyon, CANYON)
                    .decorate(builder -> builder.structures(DesertRecipes.mossyRocksShrubsAndCacti()))
                    .at(CORE, HOT)
                    .atWithDecorationSalt(34, LARGE_ISLAND, HOT)
                    .build(support),
                BiomeCatalogEntry.builder(36, "Hot Forest 2", VanillaBiome.FOREST)
                    .terrain(flats, GRASS)
                    .decorate(builder -> builder.structures(ForestRecipes.mixedPineAndBroadleaf()))
                    .at(CORE, HOT)
                    .build(support),
                BiomeCatalogEntry.builder(37, "Hot Forest 3", VanillaBiome.FOREST)
                    .terrain(flats, GRASS)
                    .decorate(builder -> builder.structures(ForestRecipes.mixedPineAndBroadleaf()))
                    .at(CORE, HOT)
                    .build(support),
                BiomeCatalogEntry.builder(38, "Hot Forest 4", VanillaBiome.FOREST)
                    .terrain(dryCanyon, CANYON)
                    .decorate(builder -> builder.structures(DesertRecipes.heightBandedAcaciasAndCacti()))
                    .at(CORE, HOT)
                    .build(support),
                BiomeCatalogEntry.builder(61, "Bog", BOPBiome.BOG)
                    .terrain(Preset.MARSH, BOP)
                    .decorate(builder -> builder.bopTrees(12, 0))
                    .at(CORE, HOT)
                    .build(support),
                BiomeCatalogEntry.builder(64, "Brushland 1", BOPBiome.BRUSHLAND)
                    .family(BiomeFamily.BRUSHLAND)
                    .terrain(brushland, BOP_MIX)
                    .decorate(builder -> builder.bopTrees(10, 0))
                    .at(CORE, HOT)
                    .build(support),
                BiomeCatalogEntry.builder(65, "Brushland 2", BOPBiome.BRUSHLAND)
                    .family(BiomeFamily.BRUSHLAND)
                    .terrain(largeDunes, BOP_MIX)
                    .decorate(builder -> builder.bopTrees(10, 0))
                    .at(CORE, HOT)
                    .build(support),
                BiomeCatalogEntry.builder(66, "Canyon", BOPBiome.CANYON)
                    .terrain(dryCanyon, CANYON)
                    .decorate(builder -> builder.bopTrees(3, 0))
                    .at(CORE, HOT)
                    .build(support),
                BiomeCatalogEntry.builder(67, "Chaparral", BOPBiome.CHAPARRAL)
                    .terrain(brushland, BOP_MIX)
                    .decorate(builder -> builder.bopTrees(8, 0))
                    .at(COLD_BORDER, HOT)
                    .build(support),
                BiomeCatalogEntry.builder(74, "Deciduous Forest", BOPBiome.DECIDUOUS_FOREST)
                    .terrain(Preset.HIGHLAND, BOP_ROCKY)
                    .decorate(builder -> builder.bopTrees(18, 0))
                    .at(CORE, HOT)
                    .build(support),
                BiomeCatalogEntry.builder(76, "Fen", BOPBiome.FEN)
                    .terrain(Preset.HIGHLAND, BOP)
                    .decorate(builder -> builder.bopTrees(10, 0))
                    .at(CORE, HOT)
                    .build(support),
                BiomeCatalogEntry.builder(83, "Heathland", BOPBiome.HEATHLAND)
                    .terrain(largeDunes, BOP_MIX)
                    .decorate(builder -> builder.bopTrees(3, 0))
                    .at(CORE, HOT)
                    .build(support),
                // TODO: Restore BOP's taiga and broadleaf tree mix for the marsh.
                BiomeCatalogEntry.builder(89, "Land of Lakes Marsh", BOPBiome.LAND_OF_LAKES_MARSH)
                    .terrain(brushland, BOP)
                    .decorate(builder -> builder.points(WETLAND))
                    .at(HOT_BORDER, HOT)
                    .build(support),
                BiomeCatalogEntry.builder(91, "Lush Desert", BOPBiome.LUSH_DESERT)
                    .terrain(brushland, BOP_MIX)
                    .decorate(builder -> builder.bopTrees(6, 20))
                    .at(CORE, HOT)
                    .build(support),
                BiomeCatalogEntry.builder(96, "Mountain", BOPBiome.MOUNTAIN)
                    .terrain(Preset.MOUNTAIN, BOP_ROCKY)
                    .decorate(builder -> builder.bopTrees(2, 0))
                    .at(CORE, HOT)
                    .build(support),
                // TODO: Match BOP's palm attempt count and restore the Oasis understory.
                BiomeCatalogEntry.builder(97, "Oasis 3", BOPBiome.OASIS)
                    .terrain(Preset.MARSH, BOP)
                    .decorate(builder -> builder.points(PALMS))
                    .decorate(builder -> builder.detachedTree(BopDecorators.palm()))
                    .at(SMALL, HOT)
                    .build(support),
                BiomeCatalogEntry.builder(99, "Outback", BOPBiome.OUTBACK)
                    .terrain(largeDunes, BOP_MIX)
                    .decorate(builder -> builder.bopTrees(3, 4))
                    .at(CORE, HOT)
                    .build(support),
                BiomeCatalogEntry.builder(101, "Prairie", BOPBiome.PRAIRIE)
                    .terrain(brushland, BOP_MIX)
                    .decorate(builder -> builder.bopTrees(1, 0))
                    .at(CORE, HOT)
                    .build(support),
                BiomeCatalogEntry.builder(109, "Shrubland", BOPBiome.SHRUBLAND)
                    .terrain(brushland, BOP)
                    .decorate(builder -> builder.bopTrees(1, 0))
                    .at(CORE, HOT)
                    .build(support)));
        entries.addAll(updatedHotEntries(support));
        entries.sort(Comparator.comparingInt(BiomeCatalogEntry::relativeBiomeId));
        return entries;
    }

    private static List<BiomeCatalogEntry> updatedHotEntries(BopBiomeSource support) {
        return new Entries(support).register(
            builder(28, "Acacia Hills", VanillaBiome.SAVANNA).family(BiomeFamily.ACACIA_FOREST)
                .terrainCategory(TerrainRegionKind.HILL)
                .terrain(grassland(70, 180, 7, 100, 38, 260, false), GRASS)
                .decorate(
                    builder -> builder.structures(DesertRecipes.acaciaGroves(DesertRecipes.GrovePattern.NOISE_PEAKS)))
                .decorate(builder -> builder.surfaceDetail(DesertRecipes.savannaGroundCover(false, 4, false)))
                .at(CORE, HOT))
            .register(
                builder(29, "Acacia Mountains", VanillaBiome.SAVANNA).family(BiomeFamily.ACACIA_FOREST)
                    .terrainCategory(TerrainRegionKind.MOUNTAIN)
                    .terrain(Preset.ACACIA_MOUNTAINS, ROCKY)
                    .decorate(
                        builder -> builder
                            .structures(DesertRecipes.acaciaGroves(DesertRecipes.GrovePattern.OFFSET_NOISE_BANDS)))
                    .decorate(builder -> builder.surfaceDetail(DesertRecipes.savannaGroundCover(false, 4, true)))
                    .at(CORE, HOT))
            .register(
                builder(31, "Dry Acacia Mountains", VanillaBiome.SAVANNA).family(BiomeFamily.ACACIA_FOREST)
                    .terrainCategory(TerrainRegionKind.MOUNTAIN)
                    .terrain(Preset.DRY_ACACIA_MOUNTAINS, ROCKY)
                    .decorate(builder -> builder.structures(DesertRecipes.noiseGatedShrubsAndCacti(5, 0, 160)))
                    .decorate(builder -> builder.surfaceDetail(DesertRecipes.savannaGroundCover(true, 1, false)))
                    .at(CORE, HOT))
            .register(
                builder(32, "Acacia Plains", VanillaBiome.SAVANNA).family(BiomeFamily.ACACIA_FOREST)
                    .terrainCategory(TerrainRegionKind.PLAIN)
                    .terrain(Preset.ACACIA_PLAINS, GRASS)
                    .decorate(
                        builder -> builder
                            .structures(DesertRecipes.acaciaGroves(DesertRecipes.GrovePattern.NOISE_PEAKS, 4 / 1.3)))
                    .decorate(builder -> builder.surfaceDetail(DesertRecipes.savannaGroundCover(false, 16, false)))
                    .at(CORE, HOT))
            .register(
                builder(50, "Desertic Plains", VanillaBiome.DESERT).tags(Tag.WHITE_SAND)
                    .terrainCategory(TerrainRegionKind.PLAIN)
                    .family(BiomeFamily.DESERT)
                    .terrain(Preset.DESERT_PLAINS, SAND)
                    .decorate(base -> base.structures(DesertRecipes.sparsePlainsCacti()))
                    .withVariant(
                        51,
                        "Desertic Red Plains",
                        base -> base.tags(Tag.RED_SAND)
                            .source(VanillaBiome.MESA)
                            .family(BiomeFamily.RED_DESERT)
                            .terrain(Preset.DESERT_PLAINS, RED_SAND))
                    .withVariant(
                        52,
                        "Desertic Mesa Plains",
                        base -> base.tags(Tag.RED_SAND)
                            .source(VanillaBiome.MESA)
                            .family(BiomeFamily.RED_DESERT)
                            .family(BiomeFamily.RED_DESERT_MESA)
                            .terrain(Preset.MESA_PLAINS, MESA)))
            .register(
                builder(35, "Desertic Dune Oasis", VanillaBiome.FOREST).tags(Tag.WHITE_SAND, Tag.OASIS)
                    .terrainCategory(TerrainRegionKind.HILL)
                    .family(BiomeFamily.DESERT)
                    .terrain(Preset.OASIS_DUNES, DUNE_OASIS)
                    .decorate(
                        base -> base
                            .structures(
                                DesertRecipes.sparseAcaciaAndCacti(2, 0, 4, 0, 0, 160, 160),
                                DesertRecipes.sparsePlainsCacti())
                            .surfaceDetail(DesertRecipes.oasisGroundCover(!base.hasTag(Tag.RED_SAND))))
                    .withVariant(
                        49,
                        "Desertic Red Dune Oasis",
                        base -> base.tags(Tag.RED_SAND)
                            .family(BiomeFamily.RED_DESERT)
                            .terrain(Preset.OASIS_DUNES, RED_DUNE_OASIS)))
            .register(
                builder(42, "Desertic Dunes", VanillaBiome.DESERT).tags(Tag.WHITE_SAND)
                    .terrainCategory(TerrainRegionKind.HILL)
                    .family(BiomeFamily.DESERT)
                    .terrain(Preset.DUNES, SAND)
                    .decorate(
                        builder -> builder.structures(DesertRecipes.sparseAcaciaAndCacti(0, 28, 4, 12, 0, 160, 160)))
                    .withVariant(
                        48,
                        "Desertic Red Dunes",
                        base -> base.tags(Tag.RED_SAND)
                            .source(VanillaBiome.MESA)
                            .family(BiomeFamily.RED_DESERT)
                            .terrain(Preset.DUNES, RED_SAND)
                            .replaceDecorations(
                                config -> config
                                    .structures(DesertRecipes.sparseAcaciaAndCacti(2, 28, 4, 12, 0, 160, 160)))))
            .register(
                builder(39, "Desertic Red Mesa", VanillaBiome.MESA).tags(Tag.RED_SAND)
                    .terrainCategory(TerrainRegionKind.HILL)
                    .family(BiomeFamily.RED_DESERT_MESA)
                    .terrain(Preset.MESA, MESA)
                    .decorate(builder -> builder.structures(DesertRecipes.sporadicWideAcaciasAndCacti()))
                    .withVariant(
                        40,
                        "Lush Red Mesa Canyon",
                        base -> base.source(VanillaBiome.JUNGLE)
                            .tags(Tag.OASIS)
                            .terrainCategory(TerrainRegionKind.MOUNTAIN)
                            .terrain(Preset.LUSH_RED_MESA_CANYON, Surface.LUSH_RED_MESA_CANYON)
                            .decorate(config -> config.surfaceDetail(DesertRecipes.oasisGroundCover(false)))))
            .register(
                builder(41, "Desertic Mountain", VanillaBiome.DESERT).tags(Tag.WHITE_SAND)
                    .terrainCategory(TerrainRegionKind.MOUNTAIN)
                    .family(BiomeFamily.DESERT)
                    .terrain(Preset.DESERT_MOUNTAINS, ROCKY_SAND)
                    .decorate(
                        builder -> builder.structures(DesertRecipes.sparseAcaciaAndCacti(2, 28, 4, 12, 0, 160, 120)))
                    .withVariant(
                        43,
                        "Desertic Red Mountains",
                        base -> base.tags(Tag.RED_SAND)
                            .source(VanillaBiome.MESA)
                            .family(BiomeFamily.RED_DESERT)
                            .terrain(Preset.DESERT_MOUNTAINS, ROCKY_RED_SAND))
                    .withVariant(
                        45,
                        "Desertic Mountain Oasis",
                        base -> base.tags(Tag.OASIS)
                            .source(VanillaBiome.JUNGLE)
                            .family(BiomeFamily.DESERT)
                            .terrain(Preset.OASIS_MOUNTAINS, Surface.OASIS)
                            .replaceDecorations(
                                config -> config.structures(DesertRecipes.shrubsAndCacti(4, 71, 6))
                                    .surfaceDetail(DesertRecipes.oasisGroundCover(true))))
                    .withVariant(
                        46,
                        "Desertic Red Mountain Oasis",
                        base -> base.tags(Tag.RED_SAND, Tag.OASIS)
                            .source(VanillaBiome.JUNGLE)
                            .family(BiomeFamily.RED_DESERT)
                            .terrain(Preset.OASIS_MOUNTAINS, Surface.RED_OASIS)
                            .replaceDecorations(
                                config -> config.structures(DesertRecipes.shrubsAndCacti(3, 120, 0))
                                    .surfaceDetail(DesertRecipes.oasisGroundCover(false)))))
            .build();
    }

    private static final class Entries {

        private final List<BiomeCatalogEntry> entries = new ArrayList<>();

        private final BopBiomeSource support;

        Entries(BopBiomeSource support) {
            this.support = support;
        }

        Entries register(BiomeCatalogEntry.Builder entry) {
            entries.addAll(entry.buildEntries(support));
            return this;
        }

        List<BiomeCatalogEntry> build() {
            return Collections.unmodifiableList(new ArrayList<>(entries));
        }
    }

    private static List<BiomeCatalogEntry> coldEntries(BopBiomeSource support) {
        BiomeTerrain.NamedRelief hilly = hills(230, 120, 0);
        return Arrays.asList(
            BiomeCatalogEntry.builder(149, "Cold Plains 1", VanillaBiome.EXTREME_HILLS)
                .terrain(Preset.DRY_MOUNTAIN, TUNDRA)
                .decorate(
                    builder -> builder
                        .structures(ForestRecipes.sparseConifers(ForestRecipes.ConiferLayout.HEIGHT_LIMITED, 20)))
                .atWithDecorationSalt(21, CORE, COLD, TEMPERATE)
                .build(support),
            BiomeCatalogEntry.builder(150, "Cold Plains 2", VanillaBiome.EXTREME_HILLS)
                .terrain(Preset.FLAT_LAKES, TUNDRA)
                .decorate(
                    builder -> builder.structures(ForestRecipes.sparseConifers(ForestRecipes.ConiferLayout.OPEN, 25)))
                .atWithDecorationSalt(22, CORE, COLD, TEMPERATE)
                .build(support),
            BiomeCatalogEntry.builder(151, "Taiga Mountains", VanillaBiome.TAIGA)
                .family(BiomeFamily.TAIGA)
                .terrainCategory(TerrainRegionKind.MOUNTAIN)
                .terrain(Preset.MOUNTAIN, TAIGA_MOUNTAINS)
                .decorate(
                    builder -> builder
                        .structures(ForestRecipes.pineAndSpruce(ForestRecipes.ConiferLayout.HEIGHT_LIMITED, 100)))
                .atWithDecorationSalt(23, CORE, COLD, TEMPERATE)
                .build(support),
            BiomeCatalogEntry.builder(152, "Taiga Lakes", VanillaBiome.TAIGA)
                .family(BiomeFamily.TAIGA)
                .terrainCategory(TerrainRegionKind.PLAIN)
                .terrain(Preset.FLAT_LAKES, TAIGA_LAKES)
                .decorate(
                    builder -> builder.structures(ForestRecipes.pineAndSpruce(ForestRecipes.ConiferLayout.OPEN, 128))
                        .surfaceDetail(ForestRecipes.lakesideGroundCover(false)))
                .atWithDecorationSalt(24, CORE, COLD, TEMPERATE)
                .build(support),
            BiomeCatalogEntry.builder(153, "Dense Taiga", VanillaBiome.TAIGA)
                .family(BiomeFamily.TAIGA)
                .terrainCategory(TerrainRegionKind.PLAIN)
                .terrain(hills(230, 120, 0, 260, 0, 2.25, 0.35), FOREST_FLOOR)
                .decorate(
                    builder -> builder.structures(ForestRecipes.denseTaiga())
                        .surfaceDetail(ForestRecipes.taigaGroundCover()))
                .atWithDecorationSalt(25, CORE, COLD, TEMPERATE)
                .build(support),
            BiomeCatalogEntry.builder(154, "Highland Taiga", VanillaBiome.TAIGA)
                .family(BiomeFamily.TAIGA)
                .terrainCategory(TerrainRegionKind.MOUNTAIN)
                .terrain(hilly, HIGHLAND_TAIGA)
                .decorate(
                    builder -> builder.structures(ForestRecipes.tallPineGroves(ForestRecipes.RedwoodDensity.DENSE))
                        .surfaceDetail(ForestRecipes.lakesideGroundCover(true)))
                .atWithDecorationSalt(26, CORE, COLD, TEMPERATE)
                .build(support),
            BiomeCatalogEntry.builder(155, "Taiga Hills", VanillaBiome.TAIGA)
                .family(BiomeFamily.TAIGA)
                .terrainCategory(TerrainRegionKind.HILL)
                .terrain(grassland(70, 180, 7, 100, 38, 260, false), TAIGA_LAKES)
                .decorate(
                    builder -> builder
                        .structures(ForestRecipes.tallPineGroves(ForestRecipes.RedwoodDensity.LOW_DENSITY))
                        .surfaceDetail(ForestRecipes.lakesideGroundCover(true)))
                .atWithDecorationSalt(27, CORE, COLD, TEMPERATE)
                .build(support),
            BiomeCatalogEntry.builder(175, "Temperate Forest 1", VanillaBiome.FOREST)
                .terrain(hilly, ROCKY)
                .decorate(builder -> builder.structures(ForestRecipes.broadleafPatches()))
                .atWithDecorationSalt(47, CORE, COLD, TEMPERATE)
                .build(support),
            BiomeCatalogEntry.builder(176, "Temperate Forest 2", VanillaBiome.FOREST)
                .terrain(Preset.MOUNTAIN, ROCKY)
                .decorate(builder -> builder.structures(ForestRecipes.broadleafPatches()))
                .atWithDecorationSalt(48, CORE, COLD, TEMPERATE)
                .build(support),
            BiomeCatalogEntry.builder(185, "Sunflower Plains", VanillaBiome.SUNFLOWER_PLAINS)
                .terrain(Preset.MARSH, GRASS)
                .decorate(builder -> builder.structures(VanillaRecipes.rarePumpkinPatches()))
                .decorate(builder -> builder.surfaceDetail(VanillaRecipes.flowerAndGrassPatches()))
                .atWithDecorationSalt(57, SMALL, COLD, TEMPERATE)
                .build(support),
            BiomeCatalogEntry.builder(197, "Cherry Blossom Grove", BOPBiome.CHERRY_BLOSSOM_GROVE)
                .terrain(BiomeTerrain.highland(6, 120, 200, 1), BOP_ROCKY)
                .decorate(builder -> builder.bopTrees(3, 0))
                .atWithDecorationSalt(69, CORE, COLD, TEMPERATE)
                .build(support),
            BiomeCatalogEntry.builder(198, "Coniferous Forest", BOPBiome.CONIFEROUS_FOREST)
                .family(BiomeFamily.TAIGA)
                .terrain(Preset.MOUNTAIN, BOP_ROCKY)
                .decorate(builder -> builder.bopTrees(8, 0))
                .atWithDecorationSalt(70, CORE, COLD, TEMPERATE)
                .build(support),
            BiomeCatalogEntry.builder(200, "Dead Forest", BOPBiome.DEAD_FOREST)
                .terrain(grassland(50, 180, 13, 100, 28, 260, true), BOP)
                .decorate(builder -> builder.bopTrees(3, 0))
                .atWithDecorationSalt(72, CORE, COLD, TEMPERATE)
                .build(support),
            // TODO: Match BOP's sparse solids and move its flower-field recipe to surface detail.
            BiomeCatalogEntry.builder(205, "Flower Field", BOPBiome.FLOWER_FIELD)
                .terrain(Preset.MARSH, BOP)
                .decorate(builder -> builder.points(MEADOW))
                .atWithDecorationSalt(77, SMALL, COLD, TEMPERATE)
                .build(support),
            // TODO: Port BOP's giant flower and shrub generators for the Garden island.
            BiomeCatalogEntry.builder(209, "Garden", BOPBiome.GARDEN)
                .terrain(Preset.MOUNTAIN_SPIKES, BOP)
                .decorate(builder -> builder.points(TEMPERATE_WOODS))
                .atWithDecorationSalt(81, SMALL_ISLAND, COLD, TEMPERATE)
                .build(support),
            BiomeCatalogEntry.builder(210, "Grove", BOPBiome.GROVE)
                .terrain(BiomeTerrain.highland(0, 140, 200, .3), BOP)
                .decorate(builder -> builder.bopTrees(3, 0))
                .atWithDecorationSalt(82, CORE, COLD, TEMPERATE)
                .build(support),
            // TODO: Match BOP's Highland tree and shrub attempts and their terrain checks.
            BiomeCatalogEntry.builder(212, "Highland", BOPBiome.HIGHLAND)
                .terrain(BiomeTerrain.highland(0, 140, 150, 1), BOP_ROCKY)
                .decorate(builder -> builder.points(MEADOW))
                .atWithDecorationSalt(84, CORE, COLD, TEMPERATE)
                .build(support),
            // TODO: Match BOP's Jade Cliffs decorator selection and cliff placement.
            BiomeCatalogEntry.builder(213, "Jade Cliffs", BOPBiome.JADE_CLIFFS)
                .terrain(hilly, BOP_ROCKY)
                .decorate(builder -> builder.points(TAIGA))
                .atWithDecorationSalt(85, CORE, COLD, TEMPERATE)
                .atWithDecorationSalt(86, HOT_BORDER, COLD, TEMPERATE)
                .build(support),
            // TODO: Match BOP's Lavender Fields solid points and put lavender in surface detail.
            BiomeCatalogEntry.builder(218, "Lavender Fields", BOPBiome.LAVENDER_FIELDS)
                .terrain(Preset.MOUNTAIN_SPIKES, BOP)
                .decorate(builder -> builder.points(MEADOW))
                .atWithDecorationSalt(90, CORE, COLD, TEMPERATE)
                .build(support),
            BiomeCatalogEntry.builder(222, "Maple Woods", BOPBiome.MAPLE_WOODS)
                .terrain(Preset.HIGHLAND, BOP)
                .decorate(builder -> builder.bopTrees(9, 0))
                .atWithDecorationSalt(94, CORE, COLD, TEMPERATE)
                .build(support),
            BiomeCatalogEntry.builder(223, "Meadow", BOPBiome.MEADOW)
                .terrain(Preset.MOUNTAIN_SPIKES, BOP)
                .decorate(builder -> builder.bopTrees(2, 0))
                .atWithDecorationSalt(95, COLD_BORDER, COLD, TEMPERATE)
                .build(support),
            // TODO: Run BOP's three redwood generators with their original height and trunk variants.
            BiomeCatalogEntry.builder(233, "Redwood Forest", BOPBiome.REDWOOD_FOREST)
                .family(BiomeFamily.TAIGA)
                .terrain(grassland(80, 180, 13, 100, 38, 260, true), BOP_ROCKY)
                .decorate(builder -> builder.points(GIANT_CONIFERS))
                .atWithDecorationSalt(105, CORE, COLD, TEMPERATE)
                .build(support),
            // TODO: Run BOP's seasonal tree generators and restore the original foliage variety.
            BiomeCatalogEntry.builder(235, "Seasonal Forest", BOPBiome.SEASONAL_FOREST)
                .terrain(Preset.HIGHLAND, BOP)
                .decorate(builder -> builder.points(TEMPERATE_WOODS))
                .atWithDecorationSalt(107, CORE, COLD, TEMPERATE)
                .build(support),
            BiomeCatalogEntry.builder(236, "Shield", BOPBiome.SHIELD)
                .terrain(grassland(90, 180, 13, 100, 38, 260, true), BOP_ROCKY)
                .decorate(builder -> builder.bopTrees(7, 0))
                .atWithDecorationSalt(108, CORE, COLD, TEMPERATE)
                .build(support),
            // TODO: Run BOP's temperate rainforest tree generators and restore their wetland checks.
            BiomeCatalogEntry.builder(240, "Temperate Rainforest", BOPBiome.TEMPERATE_RAINFOREST)
                .terrain(Preset.MOUNTAIN, BOP_ROCKY)
                .decorate(builder -> builder.points(TEMPERATE_WOODS))
                .atWithDecorationSalt(112, HOT_BORDER, COLD, TEMPERATE)
                .build(support),
            // TODO: Restore BOP's swamp-tree and taiga generator mix in Wetland.
            BiomeCatalogEntry.builder(251, "Wetland", BOPBiome.WETLAND)
                .terrain(Preset.MARSH, BOP)
                .decorate(builder -> builder.points(WETLAND))
                .atWithDecorationSalt(123, CORE, COLD, TEMPERATE)
                .build(support),
            // TODO: Run BOP's woodland broadleaf and large-tree generators with their original mix.
            BiomeCatalogEntry.builder(252, "Woodland", BOPBiome.WOODLAND)
                .terrain(Preset.HIGHLAND, BOP)
                .decorate(builder -> builder.points(TEMPERATE_WOODS))
                .atWithDecorationSalt(124, CORE, COLD, TEMPERATE)
                .build(support));
    }

    private static List<BiomeCatalogEntry> wetEntries(BopBiomeSource support) {
        BiomeTerrain.NamedRelief canyon = canyon(35);
        BiomeTerrain.NamedRelief swampMountain = BiomeTerrain.swampMountain(135, 300);
        return Arrays.asList(
            // TODO: Port the island variant's BOP Marsh and Fungi Forest decorator mix.
            BiomeCatalogEntry.builder(433, "Jungle Mesa (Jungle)", VanillaBiome.JUNGLE)
                .family(BiomeFamily.JUNGLE)
                .terrain(canyon, ROCKY)
                .decorate(builder -> builder.points(JUNGLE_GROVE))
                .atWithDecorationSalt(49, LARGE_ISLAND, JUNGLE)
                .atWithDecorationSalt(50, CORE, JUNGLE)
                .build(support),
            BiomeCatalogEntry.builder(435, "High Rainforest (Jungle)", VanillaBiome.JUNGLE)
                .terrain(Preset.HIGHLAND, ROCKY)
                .decorate(builder -> builder.structures(JungleRecipes.spacedCanopyTrees()))
                .atWithDecorationSalt(51, CORE, JUNGLE)
                .build(support),
            BiomeCatalogEntry.builder(436, "Jungle Hills (Jungle)", VanillaBiome.JUNGLE)
                .family(BiomeFamily.JUNGLE)
                .terrain(hills(230, 120, 50), ROCKY)
                .decorate(builder -> builder.structures(JungleRecipes.shrubsAndJungleTrees()))
                .atWithDecorationSalt(52, CORE, JUNGLE)
                .build(support),
            BiomeCatalogEntry.builder(437, "Jungle Canyon (Jungle)", VanillaBiome.JUNGLE)
                .family(BiomeFamily.JUNGLE)
                .terrain(canyon, GRASS_CANYON)
                .decorate(
                    builder -> builder.structures(
                        surface(1, 70, new BlobFeature(Blocks.mossy_cobblestone)),
                        surface(5, Integer.MAX_VALUE, TreeFeatures.SMALL_JUNGLE_TREE)))
                .atWithDecorationSalt(53, CORE, JUNGLE)
                .build(support),
            BiomeCatalogEntry.builder(438, "Redwood Jungle (Jungle)", VanillaBiome.JUNGLE)
                .family(BiomeFamily.JUNGLE)
                .terrain(hills(230, 100, 0), ROCKY)
                .decorate(builder -> builder.structures(JungleRecipes.branchingTreeGroves()))
                .atWithDecorationSalt(54, CORE, JUNGLE)
                .build(support),
            BiomeCatalogEntry.builder(439, "MushroomIsland (Jungle)", VanillaBiome.MUSHROOM_ISLAND)
                .terrain(Preset.HIGHLAND_ISLAND, GRASS)
                .decorate(
                    builder -> builder.structures(surface(1, Integer.MAX_VALUE, vanilla(WorldGenBigMushroom::new))))
                .atWithDecorationSalt(55, SMALL_ISLAND, JUNGLE)
                .build(support),
            BiomeCatalogEntry.builder(443, "Bamboo Forest (Jungle)", BOPBiome.BAMBOO_FOREST)
                .terrain(swampMountain, BOP_ROCKY)
                .decorate(builder -> builder.bopTrees(30, 0))
                .atWithDecorationSalt(59, CORE, JUNGLE)
                .build(support),
            // TODO: Give Bayou its littoral placement.
            // TODO: Run BOP's three Bayou tree generators and match their selection and density.
            BiomeCatalogEntry.builder(444, "Bayou (Jungle)", BOPBiome.BAYOU)
                .terrain(Preset.SWAMP_RIVER, BOP)
                .decorate(builder -> builder.points(WETLAND))
                .atWithDecorationSalt(60, CORE, JUNGLE)
                .build(support),
            // TODO: Give Dead Swamp its littoral placement.
            BiomeCatalogEntry.builder(457, "Dead Swamp (Jungle)", BOPBiome.DEAD_SWAMP)
                .terrain(Preset.MARSH, BOP)
                .decorate(builder -> builder.bopTrees(1, 0))
                .atWithDecorationSalt(73, CORE, JUNGLE)
                .build(support),
            BiomeCatalogEntry.builder(459, "Eucalyptus Forest (Jungle)", BOPBiome.EUCALYPTUS_FOREST)
                .family(BiomeFamily.JUNGLE)
                .terrain(swampMountain, BOP_ROCKY)
                .decorate(builder -> builder.bopTrees(5, 0))
                .atWithDecorationSalt(75, CORE, JUNGLE)
                .build(support),
            // TODO: Run WorldGenBOPJungle and BOP shrubs and verify the Fungi Forest mushroom mix.
            BiomeCatalogEntry.builder(463, "Fungi Forest (Jungle)", BOPBiome.FUNGI_FOREST)
                .terrain(swampMountain, BOP_ROCKY)
                .decorate(builder -> builder.points(FUNGI))
                .atWithDecorationSalt(79, CORE, JUNGLE)
                .build(support),
            // TODO: Port BOP's giant flower and shrub generators for the mainland Garden.
            BiomeCatalogEntry.builder(464, "Garden (Jungle)", BOPBiome.GARDEN)
                .terrain(Preset.MOUNTAIN, BOP)
                .decorate(builder -> builder.points(TEMPERATE_WOODS))
                .atWithDecorationSalt(80, CORE, JUNGLE)
                .build(support),
            // TODO: Give Lush Swamp its littoral placement.
            // TODO: Run WorldGenBOPSwampTree and restore BOP's wet-ground placement.
            BiomeCatalogEntry.builder(476, "Lush Swamp (Jungle)", BOPBiome.LUSH_SWAMP)
                .terrain(Preset.SWAMP_RIVER, BOP)
                .decorate(builder -> builder.points(WETLAND))
                .atWithDecorationSalt(92, CORE, JUNGLE)
                .build(support),
            // TODO: Give Mangrove its littoral placement.
            // TODO: Match BOP's mangrove and shrub selection and restore its water reeds in surface detail.
            BiomeCatalogEntry.builder(477, "Mangrove (Jungle)", BOPBiome.MANGROVE)
                .terrain(Preset.SWAMP_RIVER, BOP)
                .decorate(builder -> builder.points(MANGROVE))
                .decorate(builder -> builder.detachedTree(BopDecorators.mangrove()))
                .atWithDecorationSalt(93, CORE, JUNGLE)
                .build(support),
            // TODO: Give Quagmire its small wetland placement.
            // TODO: Run BOP's dead-tree generator and restore Quagmire's wetland decorator mix.
            BiomeCatalogEntry.builder(486, "Quagmire (Jungle)", BOPBiome.QUAGMIRE)
                .terrain(Preset.MARSH, BOP)
                .decorate(builder -> builder.points(WETLAND))
                .atWithDecorationSalt(102, CORE, JUNGLE)
                .build(support),
            // TODO: Run BOP's mixed rainforest tree generator and restore its canopy selection.
            BiomeCatalogEntry.builder(487, "Rainforest (Jungle)", BOPBiome.RAINFOREST)
                .terrain(BiomeTerrain.swampMountain(120, 300), BOP_ROCKY)
                .decorate(builder -> builder.points(JUNGLE_GROVE))
                .atWithDecorationSalt(103, COLD_BORDER, JUNGLE)
                .build(support),
            // TODO: Finish Sacred Springs' forced fluid points and compare attempt placement with BOP.
            BiomeCatalogEntry.builder(490, "Sacred Springs (Jungle)", BOPBiome.SACRED_SPRINGS)
                .terrain(BiomeTerrain.highland(0, 120, 200, 1), BOP_ROCKY)
                .decorate(builder -> builder.structures(BopDecorators.sacredShrubs()))
                .decorate(builder -> builder.structures(BopDecorators.sacredOaks()))
                .decorate(builder -> builder.surfaceDetail(BopDecorators.sacredFlora()))
                .atWithDecorationSalt(106, CORE, JUNGLE)
                .build(support),
            // TODO: Give Sludgepit its littoral placement.
            // TODO: Run BOP's two bog-tree generators and restore the Sludgepit mix.
            BiomeCatalogEntry.builder(494, "Sludgepit (Jungle)", BOPBiome.SLUDGEPIT)
                .terrain(Preset.MARSH, BOP)
                .decorate(builder -> builder.points(DEAD_WOODS))
                .atWithDecorationSalt(110, CORE, JUNGLE)
                .build(support),
            // TODO: Run BOP's tropical rainforest tree generators with their original shape mix.
            BiomeCatalogEntry.builder(498, "Tropical Rainforest (Jungle)", BOPBiome.TROPICAL_RAINFOREST)
                .terrain(Preset.HIGHLAND, BOP_ROCKY)
                .decorate(builder -> builder.points(JUNGLE_GROVE))
                .atWithDecorationSalt(114, COLD_BORDER, JUNGLE)
                .build(support));
    }

}
