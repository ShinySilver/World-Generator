package com.irythill.rwg3.world.biome;

import static com.irythill.rwg3.world.biome.BiomeCatalog.Climate.*;
import static com.irythill.rwg3.world.biome.BiomeCatalog.Placement.*;
import static com.irythill.rwg3.world.biome.BiomeCatalog.Surface.*;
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
import java.util.HashMap;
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
import com.irythill.rwg3.world.support.BopBiomeSource;
import com.irythill.rwg3.world.support.BopDecorators;
import com.irythill.rwg3.world.terrain.GroundSurface.Material;

/** Land variants from Realistic-World-Gen-2's rwg2-biomes.csv, source revision 852c279. */
public final class BiomeCatalog {

    public enum Climate {

        HOT(0),
        COLD(128),
        TEMPERATE(256),
        JUNGLE(384);

        public static final List<Climate> DISPLAY_ORDER = Collections
            .unmodifiableList(java.util.Arrays.asList(HOT, JUNGLE, TEMPERATE, COLD));

        // Keep the existing climate-specific terrain selection streams.
        private final int selectionSalt;

        Climate(int selectionSalt) {
            this.selectionSalt = selectionSalt;
        }

        public int selectionSalt() {
            return selectionSalt;
        }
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
        OASIS,
        RED_OASIS,
        DUNE_FOREST,
        MESA,
        CANYON,
        GRASS_CANYON,
        ROCKY,
        BOP,
        BOP_MIX,
        BOP_ROCKY,
        TUNDRA,
        FOREST_FLOOR
    }

    @Desugar
    public record TreeMaterials(Material trunk, Material leaves) {}

    @Desugar
    public record Variant(int decorationSalt, BiomeGenBase biome, BiomeTerrain.Relief terrain, Surface surface,
        PointDecorations points, TreeMaterials treeMaterials, List<ChunkDecoration> structures,
        List<DecorationPass> extraStructures, List<DecorationPass> surfaceDetail, DetachedFeature detachedTree,
        Material top, Material filler, BiomeFamilies family, Set<BiomeFamilies> secondaryFamilies) {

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
                Collections.emptySet());
        }

        Variant(int decorationSalt, BiomeGenBase biome, BiomeTerrain.Relief terrain, Surface surface,
            PointDecorations points, TreeMaterials treeMaterials, List<ChunkDecoration> structures,
            List<DecorationPass> extraStructures, List<DecorationPass> surfaceDetail, DetachedFeature detachedTree,
            BiomeFamilies family, Set<BiomeFamilies> secondaryFamilies) {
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
                new Material(biome.fillerBlock, surface == RED_SAND || surface == MESA ? 1 : 0),
                family,
                secondaryFamilies);
        }

        public boolean usesSlope() {
            return surface == MESA || surface == CANYON
                || surface == OASIS
                || surface == RED_OASIS
                || surface == GRASS_CANYON
                || surface == ROCKY
                || surface == BOP_ROCKY
                || surface == TUNDRA
                || surface == FOREST_FLOOR;
        }
    }

    private static volatile BiomeCatalog active;
    private final Map<Climate, Map<Placement, List<Variant>>> pools;
    private final int structureReach;
    private final Map<BiomeGenBase, Set<Climate>> biomeClimates;
    private final Map<BiomeFamilies, Set<BiomeGenBase>> familyMembers;

    private BiomeCatalog(Map<Climate, Map<Placement, List<Variant>>> pools) {
        pools.values()
            .forEach(
                placements -> placements.replaceAll((placement, variants) -> Collections.unmodifiableList(variants)));
        pools.replaceAll((climate, placements) -> Collections.unmodifiableMap(placements));
        this.pools = Collections.unmodifiableMap(pools);

        Map<BiomeGenBase, Set<Climate>> climates = new HashMap<>();
        Map<BiomeFamilies, Set<BiomeGenBase>> families = new EnumMap<>(BiomeFamilies.class);
        pools.forEach(
            (climate, placements) -> placements.values()
                .forEach(pool -> {
                    for (Variant variant : pool) {
                        climates.computeIfAbsent(variant.biome(), ignored -> EnumSet.noneOf(Climate.class))
                            .add(climate);
                        if (variant.family() != null) {
                            families.computeIfAbsent(variant.family(), ignored -> new LinkedHashSet<>())
                                .add(variant.biome());
                        }
                    }
                }));
        climates.replaceAll((biome, membership) -> Collections.unmodifiableSet(membership));
        biomeClimates = Collections.unmodifiableMap(climates);
        families.replaceAll((family, members) -> Collections.unmodifiableSet(members));
        familyMembers = Collections.unmodifiableMap(families);
        structureReach = pools.values()
            .stream()
            .flatMap(
                placements -> placements.values()
                    .stream())
            .flatMap(List::stream)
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

    public static Set<Climate> climatesFor(BiomeGenBase biome) {
        BiomeCatalog catalog = active;
        return catalog == null ? Collections.emptySet()
            : catalog.biomeClimates.getOrDefault(biome, Collections.emptySet());
    }

    public Set<BiomeGenBase> familyMembers(BiomeFamilies family) {
        return familyMembers.getOrDefault(family, Collections.emptySet());
    }

    public static BiomeCatalog active() {
        BiomeCatalog catalog = active;
        if (catalog == null) throw new IllegalStateException("RWG3 biomes have not been registered");
        return catalog;
    }

    public static void register(int baseId) {
        var bop = new BopBiomeSource();
        List<BiomeCatalogEntry> entries = new ArrayList<>();
        entries.addAll(hotEntries(bop));
        entries.addAll(coldEntries(bop));
        entries.addAll(wetEntries(bop));
        entries.add(tropics(bop));
        entries.removeIf(
            entry -> entry.source()
                .biome() == null);

        validateIds(baseId, entries);
        Map<Climate, Map<Placement, List<Variant>>> pools = new EnumMap<>(Climate.class);
        for (BiomeCatalogEntry entry : entries) {
            BiomeGenBase source = entry.source()
                .biome();
            BiomeGenBase biome = new RegisteredBiome(
                baseId + entry.relativeBiomeId(),
                entry.name(),
                source,
                entry.surface());
            BiomeDictionary.registerBiomeType(biome, BiomeDictionary.getTypesForBiome(source));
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
                    entry.secondaryFamilies());
                for (Climate climate : binding.climates()) {
                    pools.computeIfAbsent(climate, ignored -> new EnumMap<>(Placement.class))
                        .computeIfAbsent(binding.placement(), ignored -> new ArrayList<>())
                        .add(variant);
                }
            }
        }
        active = new BiomeCatalog(pools);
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

    private static BiomeCatalogEntry tropics(BopBiomeSource bop) {
        return BiomeCatalogEntry.bop(118, "RWG3 Tropics", bop.resolve("tropics"))
            .terrain(BiomeTerrain::marsh, BOP)
            .bopTrees(12, 0)
            .at(118, SMALL_ISLAND, HOT)
            .at(119, SMALL, HOT)
            // TODO: Give this Tropics variant its littoral placement.
            .at(116, CORE, JUNGLE)
            .at(117, SMALL_ISLAND, JUNGLE)
            .build();
    }

    public List<Variant> demoVariants() {
        Set<Integer> seen = new HashSet<>();
        List<Variant> variants = new ArrayList<>();
        for (Climate climate : Climate.DISPLAY_ORDER) {
            pools.getOrDefault(climate, Collections.emptyMap())
                .values()
                .stream()
                .flatMap(List::stream)
                .sorted(
                    Comparator.comparing(Variant::family, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(variant -> variant.biome().biomeName, String.CASE_INSENSITIVE_ORDER)
                        .thenComparingInt(variant -> variant.biome().biomeID))
                .filter(variant -> variant.biome() != BiomeGenBase.plains && seen.add(variant.biome().biomeID))
                .forEach(variants::add);
        }
        return variants;
    }

    List<BiomeGenBase> spawnBiomes() {
        Set<BiomeGenBase> biomes = new LinkedHashSet<>();
        biomes.add(BiomeGenBase.plains);
        for (Map<Placement, List<Variant>> placements : pools.values()) {
            for (List<Variant> pool : placements.values()) {
                for (Variant variant : pool) biomes.add(variant.biome);
            }
        }
        return new ArrayList<>(biomes);
    }

    public Variant choose(Climate climate, Placement placement, long hash) {
        Map<Placement, List<Variant>> placements = pools.get(climate);
        List<Variant> pool = placements.getOrDefault(placement, placements.get(CORE));
        return pool.get((int) Long.remainderUnsigned(hash, pool.size()));
    }

    private static List<BiomeCatalogEntry> hotEntries(BopBiomeSource bop) {
        BiomeTerrain.Relief flats = grassland(70, 180, 7, 100, 38, 260, false);
        BiomeTerrain.Relief brushland = grassland(90, 180, 13, 100, 38, 260, true);
        BiomeTerrain.Relief highHills = hills(230, 120, 0);
        BiomeTerrain.Relief dryCanyon = canyon(35);
        BiomeTerrain.Relief largeDunes = duneValley(300);
        BiomeTerrain.Relief oasisHills = hills(230, 120, 20, 60, -5);
        return Arrays.asList(
            BiomeCatalogEntry.builder(28, "RWG3 Hot Plains 1", BiomeGenBase.savanna)
                .family(BiomeFamilies.HOT_PLAINS)
                .terrain(flats, GRASS)
                .structures(DesertRecipes.acaciaGroves(DesertRecipes.GrovePattern.NOISE_PEAKS))
                .at(28, CORE, HOT)
                .build(),
            BiomeCatalogEntry.builder(29, "RWG3 Hot Plains 2", BiomeGenBase.savanna)
                .family(BiomeFamilies.HOT_PLAINS)
                .terrain(BiomeTerrain::grasslandMountains, ROCKY)
                .structures(DesertRecipes.acaciaGroves(DesertRecipes.GrovePattern.OFFSET_NOISE_BANDS))
                .at(29, CORE, HOT)
                .build(),
            BiomeCatalogEntry.builder(30, "RWG3 Hot Plains 3", BiomeGenBase.savanna)
                .family(BiomeFamilies.HOT_PLAINS)
                .secondaryFamilies(BiomeFamilies.WEIRD)
                .terrain(largeDunes, GRASS)
                .structures(DesertRecipes.sparseAcaciaAndCacti(2, 22, 30, 36, 0, 160, 90))
                .at(30, CORE, HOT)
                .build(),
            BiomeCatalogEntry.builder(31, "RWG3 Hot Plains 4", BiomeGenBase.savanna)
                .family(BiomeFamilies.HOT_PLAINS)
                .terrain(highHills, ROCKY)
                .structures(DesertRecipes.noiseGatedShrubsAndCacti(10, 0, 160))
                .at(31, CORE, HOT)
                .build(),
            BiomeCatalogEntry.builder(32, "RWG3 Hot Plains 5", BiomeGenBase.savanna)
                .family(BiomeFamilies.HOT_PLAINS)
                .terrain(highHills, ROCKY)
                .structures(DesertRecipes.noiseGatedShrubsAndCacti(70, 64, 64))
                .at(32, CORE, HOT)
                .build(),
            BiomeCatalogEntry.builder(33, "RWG3 Hot Plains (Canyon)", BiomeGenBase.savanna)
                .terrain(dryCanyon, CANYON)
                .structures(DesertRecipes.mossyRocksShrubsAndCacti())
                .at(33, CORE, HOT)
                .at(34, LARGE_ISLAND, HOT)
                .build(),
            BiomeCatalogEntry.builder(35, "RWG3 Hot Forest 1", BiomeGenBase.forest)
                .terrain(duneValley(220), Surface.DUNE_FOREST)
                .structures(DesertRecipes.patchyBranchingTreesAndCacti())
                .at(35, CORE, HOT)
                .build(),
            BiomeCatalogEntry.builder(36, "RWG3 Hot Forest 2", BiomeGenBase.forest)
                .terrain(flats, GRASS)
                .structures(ForestRecipes.mixedPineAndBroadleaf())
                .at(36, CORE, HOT)
                .build(),
            BiomeCatalogEntry.builder(37, "RWG3 Hot Forest 3", BiomeGenBase.forest)
                .terrain(flats, GRASS)
                .structures(ForestRecipes.mixedPineAndBroadleaf())
                .at(37, CORE, HOT)
                .build(),
            BiomeCatalogEntry.builder(38, "RWG3 Hot Forest 4", BiomeGenBase.forest)
                .terrain(dryCanyon, CANYON)
                .structures(DesertRecipes.heightBandedAcaciasAndCacti())
                .at(38, CORE, HOT)
                .build(),
            BiomeCatalogEntry.builder(39, "RWG3 Hot Desert 1", BiomeGenBase.mesa)
                .family(BiomeFamilies.RED_DESERT)
                .terrain(BiomeTerrain::mesa, MESA)
                .structures(DesertRecipes.sporadicWideAcaciasAndCacti())
                .at(39, CORE, HOT)
                .build(),
            BiomeCatalogEntry.builder(40, "RWG3 Hot Desert 2", BiomeGenBase.desert)
                .family(BiomeFamilies.DESERT)
                .terrain(hills(150, 50, 0), SAND)
                .structures(DesertRecipes.sparseAcaciaAndCacti(4, 28, 4, 5, 64, 64, 120))
                .at(40, CORE, HOT)
                .build(),
            BiomeCatalogEntry.builder(41, "RWG3 Hot Desert 3", BiomeGenBase.desert)
                .family(BiomeFamilies.DESERT)
                .terrain(highHills, SAND)
                .structures(DesertRecipes.sparseAcaciaAndCacti(2, 28, 4, 12, 0, 160, 120))
                .at(41, CORE, HOT)
                .build(),
            BiomeCatalogEntry.builder(42, "RWG3 Hot Desert 4", BiomeGenBase.desert)
                .family(BiomeFamilies.DESERT)
                .terrain(BiomeTerrain::dunes, SAND)
                .structures(DesertRecipes.sparseAcaciaAndCacti(2, 28, 4, 12, 0, 160, 160))
                .at(42, CORE, HOT)
                .build(),
            BiomeCatalogEntry.builder(43, "RWG3 Hot Desert 5", BiomeGenBase.mesa)
                .family(BiomeFamilies.RED_DESERT)
                .terrain(highHills, RED_SAND)
                .structures(DesertRecipes.sparseAcaciaAndCacti(2, 28, 4, 12, 0, 160, 120))
                .at(43, CORE, HOT)
                .build(),
            BiomeCatalogEntry.builder(44, "RWG3 Hot Desert 6", BiomeGenBase.mesa)
                .family(BiomeFamilies.RED_DESERT)
                .terrain(BiomeTerrain::mesa, MESA)
                .structures(DesertRecipes.shrubsAndMixedCacti())
                .at(44, CORE, HOT)
                .build(),
            BiomeCatalogEntry.builder(45, "RWG3 Oasis 1", BiomeGenBase.jungle)
                .family(BiomeFamilies.DESERT)
                .terrain(oasisHills, Surface.OASIS)
                .structures(DesertRecipes.shrubsAndCacti(4, 71, 6))
                .at(45, SMALL, HOT)
                .build(),
            BiomeCatalogEntry.builder(46, "RWG3 Oasis 2", BiomeGenBase.jungle)
                .family(BiomeFamilies.RED_DESERT)
                .terrain(oasisHills, Surface.RED_OASIS)
                .structures(DesertRecipes.shrubsAndCacti(3, 120, 0))
                .at(46, SMALL, HOT)
                .build(),
            BiomeCatalogEntry.bop(61, "RWG3 Bog", bop.resolve("bog"))
                .terrain(BiomeTerrain::marsh, BOP)
                .bopTrees(12, 0)
                .at(61, CORE, HOT)
                .build(),
            BiomeCatalogEntry.bop(64, "RWG3 Brushland 1", bop.resolve("brushland"))
                .family(BiomeFamilies.BRUSHLAND)
                .terrain(brushland, BOP_MIX)
                .bopTrees(10, 0)
                .at(64, CORE, HOT)
                .build(),
            BiomeCatalogEntry.bop(65, "RWG3 Brushland 2", bop.resolve("brushland"))
                .family(BiomeFamilies.BRUSHLAND)
                .terrain(largeDunes, BOP_MIX)
                .bopTrees(10, 0)
                .at(65, CORE, HOT)
                .build(),
            BiomeCatalogEntry.bop(66, "RWG3 Canyon", bop.resolve("canyon"))
                .terrain(dryCanyon, CANYON)
                .bopTrees(3, 0)
                .at(66, CORE, HOT)
                .build(),
            BiomeCatalogEntry.bop(67, "RWG3 Chaparral", bop.resolve("chaparral"))
                .terrain(brushland, BOP_MIX)
                .bopTrees(8, 0)
                .at(67, COLD_BORDER, HOT)
                .build(),
            BiomeCatalogEntry.bop(74, "RWG3 Deciduous Forest", bop.resolve("deciduousForest"))
                .terrain(BiomeTerrain::highland, BOP_ROCKY)
                .bopTrees(18, 0)
                .at(74, CORE, HOT)
                .build(),
            BiomeCatalogEntry.bop(76, "RWG3 Fen", bop.resolve("fen"))
                .terrain(BiomeTerrain::highland, BOP)
                .bopTrees(10, 0)
                .at(76, CORE, HOT)
                .build(),
            BiomeCatalogEntry.bop(83, "RWG3 Heathland", bop.resolve("heathland"))
                .terrain(largeDunes, BOP_MIX)
                .bopTrees(3, 0)
                .at(83, CORE, HOT)
                .build(),
            // TODO: Restore BOP's taiga and broadleaf tree mix for the marsh.
            BiomeCatalogEntry.bop(89, "RWG3 Land of Lakes Marsh", bop.resolve("landOfLakesMarsh"))
                .terrain(brushland, BOP)
                .points(WETLAND)
                .at(89, HOT_BORDER, HOT)
                .build(),
            BiomeCatalogEntry.bop(91, "RWG3 Lush Desert", bop.resolve("lushDesert"))
                .terrain(brushland, BOP_MIX)
                .bopTrees(6, 20)
                .at(91, CORE, HOT)
                .build(),
            BiomeCatalogEntry.bop(96, "RWG3 Mountain", bop.resolve("mountain"))
                .terrain(BiomeTerrain::mountain, BOP_ROCKY)
                .bopTrees(2, 0)
                .at(96, CORE, HOT)
                .build(),
            // TODO: Match BOP's palm attempt count and restore the Oasis understory.
            BiomeCatalogEntry.bop(97, "RWG3 Oasis 3", bop.resolve("oasis"))
                .terrain(BiomeTerrain::marsh, BOP)
                .points(PALMS)
                .detachedTree(BopDecorators.palm())
                .at(97, SMALL, HOT)
                .build(),
            BiomeCatalogEntry.bop(99, "RWG3 Outback", bop.resolve("outback"))
                .terrain(largeDunes, BOP_MIX)
                .bopTrees(3, 4)
                .at(99, CORE, HOT)
                .build(),
            BiomeCatalogEntry.bop(101, "RWG3 Prairie", bop.resolve("prairie"))
                .terrain(brushland, BOP_MIX)
                .bopTrees(1, 0)
                .at(101, CORE, HOT)
                .build(),
            BiomeCatalogEntry.bop(109, "RWG3 Shrubland", bop.resolve("shrubland"))
                .terrain(brushland, BOP)
                .bopTrees(1, 0)
                .at(109, CORE, HOT)
                .build());
    }

    private static List<BiomeCatalogEntry> coldEntries(BopBiomeSource bop) {
        BiomeTerrain.Relief hilly = hills(230, 120, 0);
        BiomeTerrain.Relief flatLakes = BiomeTerrain::flatLakes;
        BiomeTerrain.Relief mountainRiver = BiomeTerrain::mountain;
        BiomeTerrain.Relief spikes = BiomeTerrain::mountainSpikes;
        BiomeTerrain.Relief highland = BiomeTerrain::highland;
        return Arrays.asList(
            BiomeCatalogEntry.builder(149, "RWG3 Cold Plains 1", BiomeGenBase.extremeHills)
                .terrain(BiomeTerrain::dryMountain, TUNDRA)
                .structures(ForestRecipes.sparseConifers(ForestRecipes.ConiferLayout.HEIGHT_LIMITED, 20))
                .at(21, CORE, COLD, TEMPERATE)
                .build(),
            BiomeCatalogEntry.builder(150, "RWG3 Cold Plains 2", BiomeGenBase.extremeHills)
                .terrain(flatLakes, TUNDRA)
                .structures(ForestRecipes.sparseConifers(ForestRecipes.ConiferLayout.OPEN, 25))
                .at(22, CORE, COLD, TEMPERATE)
                .build(),
            BiomeCatalogEntry.builder(151, "RWG3 Cold Forest 1", BiomeGenBase.taiga)
                .family(BiomeFamilies.TAIGA)
                .terrain(mountainRiver, FOREST_FLOOR)
                .structures(ForestRecipes.pineAndSpruce(ForestRecipes.ConiferLayout.HEIGHT_LIMITED, 100))
                .at(23, CORE, COLD, TEMPERATE)
                .build(),
            BiomeCatalogEntry.builder(152, "RWG3 Cold Forest 2", BiomeGenBase.taiga)
                .family(BiomeFamilies.TAIGA)
                .terrain(flatLakes, TUNDRA)
                .structures(ForestRecipes.pineAndSpruce(ForestRecipes.ConiferLayout.OPEN, 128))
                .at(24, CORE, COLD, TEMPERATE)
                .build(),
            BiomeCatalogEntry.builder(153, "RWG3 Cold Forest 3", BiomeGenBase.taiga)
                .family(BiomeFamilies.TAIGA)
                .terrain(hills(230, 120, 90), FOREST_FLOOR)
                .structures(ForestRecipes.tallPineGroves(ForestRecipes.RedwoodDensity.LIGHT))
                .at(25, CORE, COLD, TEMPERATE)
                .build(),
            BiomeCatalogEntry.builder(154, "RWG3 Cold Forest 4", BiomeGenBase.taiga)
                .family(BiomeFamilies.TAIGA)
                .terrain(hilly, FOREST_FLOOR)
                .structures(ForestRecipes.tallPineGroves(ForestRecipes.RedwoodDensity.DENSE))
                .at(26, CORE, COLD, TEMPERATE)
                .build(),
            BiomeCatalogEntry.builder(155, "RWG3 Cold Forest 5", BiomeGenBase.taiga)
                .family(BiomeFamilies.TAIGA)
                .terrain(grassland(70, 180, 7, 100, 38, 260, false), FOREST_FLOOR)
                .structures(ForestRecipes.tallPineGroves(ForestRecipes.RedwoodDensity.LOW_DENSITY))
                .at(27, CORE, COLD, TEMPERATE)
                .build(),
            BiomeCatalogEntry.builder(175, "RWG3 Temperate Forest 1", BiomeGenBase.forest)
                .terrain(hilly, ROCKY)
                .structures(ForestRecipes.broadleafPatches())
                .at(47, CORE, COLD, TEMPERATE)
                .build(),
            BiomeCatalogEntry.builder(176, "RWG3 Temperate Forest 2", BiomeGenBase.forest)
                .terrain(mountainRiver, ROCKY)
                .structures(ForestRecipes.broadleafPatches())
                .at(48, CORE, COLD, TEMPERATE)
                .build(),
            BiomeCatalogEntry.builder(185, "RWG3 Sunflower Plains", BiomeGenBase.getBiome(129))
                .terrain(BiomeTerrain::marsh, GRASS)
                .structures(VanillaRecipes.rarePumpkinPatches())
                .surfaceDetail(VanillaRecipes.flowerAndGrassPatches())
                .at(57, SMALL, COLD, TEMPERATE)
                .build(),
            BiomeCatalogEntry.bop(197, "RWG3 Cherry Blossom Grove", bop.resolve("cherryBlossomGrove"))
                .terrain(BiomeTerrain.highland(6, 120, 200, 1), BOP_ROCKY)
                .bopTrees(3, 0)
                .at(69, CORE, COLD, TEMPERATE)
                .build(),
            BiomeCatalogEntry.bop(198, "RWG3 Coniferous Forest", bop.resolve("coniferousForest"))
                .family(BiomeFamilies.TAIGA)
                .terrain(mountainRiver, BOP_ROCKY)
                .bopTrees(8, 0)
                .at(70, CORE, COLD, TEMPERATE)
                .build(),
            BiomeCatalogEntry.bop(200, "RWG3 Dead Forest", bop.resolve("deadForest"))
                .terrain(grassland(50, 180, 13, 100, 28, 260, true), BOP)
                .bopTrees(3, 0)
                .at(72, CORE, COLD, TEMPERATE)
                .build(),
            // TODO: Match BOP's sparse solids and move its flower-field recipe to surface detail.
            BiomeCatalogEntry.bop(205, "RWG3 Flower Field", bop.resolve("flowerField"))
                .terrain(BiomeTerrain::marsh, BOP)
                .points(MEADOW)
                .at(77, SMALL, COLD, TEMPERATE)
                .build(),
            // TODO: Port BOP's giant flower and shrub generators for the Garden island.
            BiomeCatalogEntry.bop(209, "RWG3 Garden", bop.resolve("garden"))
                .terrain(spikes, BOP)
                .points(TEMPERATE_WOODS)
                .at(81, SMALL_ISLAND, COLD, TEMPERATE)
                .build(),
            BiomeCatalogEntry.bop(210, "RWG3 Grove", bop.resolve("grove"))
                .terrain(BiomeTerrain.highland(0, 140, 200, .3), BOP)
                .bopTrees(3, 0)
                .at(82, CORE, COLD, TEMPERATE)
                .build(),
            // TODO: Match BOP's Highland tree and shrub attempts and their terrain checks.
            BiomeCatalogEntry.bop(212, "RWG3 Highland", bop.resolve("highland"))
                .terrain(BiomeTerrain.highland(0, 140, 150, 1), BOP_ROCKY)
                .points(MEADOW)
                .at(84, CORE, COLD, TEMPERATE)
                .build(),
            // TODO: Match BOP's Jade Cliffs decorator selection and cliff placement.
            BiomeCatalogEntry.bop(213, "RWG3 Jade Cliffs", bop.resolve("jadeCliffs"))
                .terrain(hilly, BOP_ROCKY)
                .points(TAIGA)
                .at(85, CORE, COLD, TEMPERATE)
                .at(86, HOT_BORDER, COLD, TEMPERATE)
                .build(),
            // TODO: Match BOP's Lavender Fields solid points and put lavender in surface detail.
            BiomeCatalogEntry.bop(218, "RWG3 Lavender Fields", bop.resolve("lavenderFields"))
                .terrain(spikes, BOP)
                .points(MEADOW)
                .at(90, CORE, COLD, TEMPERATE)
                .build(),
            BiomeCatalogEntry.bop(222, "RWG3 Maple Woods", bop.resolve("mapleWoods"))
                .terrain(highland, BOP)
                .bopTrees(9, 0)
                .at(94, CORE, COLD, TEMPERATE)
                .build(),
            BiomeCatalogEntry.bop(223, "RWG3 Meadow", bop.resolve("meadow"))
                .terrain(spikes, BOP)
                .bopTrees(2, 0)
                .at(95, COLD_BORDER, COLD, TEMPERATE)
                .build(),
            // TODO: Run BOP's three redwood generators with their original height and trunk variants.
            BiomeCatalogEntry.bop(233, "RWG3 Redwood Forest", bop.resolve("redwoodForest"))
                .family(BiomeFamilies.TAIGA)
                .terrain(grassland(80, 180, 13, 100, 38, 260, true), BOP_ROCKY)
                .points(GIANT_CONIFERS)
                .at(105, CORE, COLD, TEMPERATE)
                .build(),
            // TODO: Run BOP's seasonal tree generators and restore the original foliage variety.
            BiomeCatalogEntry.bop(235, "RWG3 Seasonal Forest", bop.resolve("seasonalForest"))
                .terrain(highland, BOP)
                .points(TEMPERATE_WOODS)
                .at(107, CORE, COLD, TEMPERATE)
                .build(),
            BiomeCatalogEntry.bop(236, "RWG3 Shield", bop.resolve("shield"))
                .terrain(grassland(90, 180, 13, 100, 38, 260, true), BOP_ROCKY)
                .bopTrees(7, 0)
                .at(108, CORE, COLD, TEMPERATE)
                .build(),
            // TODO: Run BOP's temperate rainforest tree generators and restore their wetland checks.
            BiomeCatalogEntry.bop(240, "RWG3 Temperate Rainforest", bop.resolve("temperateRainforest"))
                .terrain(mountainRiver, BOP_ROCKY)
                .points(TEMPERATE_WOODS)
                .at(112, HOT_BORDER, COLD, TEMPERATE)
                .build(),
            // TODO: Restore BOP's swamp-tree and taiga generator mix in Wetland.
            BiomeCatalogEntry.bop(251, "RWG3 Wetland", bop.resolve("wetland"))
                .terrain(BiomeTerrain::marsh, BOP)
                .points(WETLAND)
                .at(123, CORE, COLD, TEMPERATE)
                .build(),
            // TODO: Run BOP's woodland broadleaf and large-tree generators with their original mix.
            BiomeCatalogEntry.bop(252, "RWG3 Woodland", bop.resolve("woodland"))
                .terrain(highland, BOP)
                .points(TEMPERATE_WOODS)
                .at(124, CORE, COLD, TEMPERATE)
                .build());
    }

    private static List<BiomeCatalogEntry> wetEntries(BopBiomeSource bop) {
        BiomeTerrain.Relief canyon = canyon(35);
        BiomeTerrain.Relief marsh = BiomeTerrain::marsh;
        BiomeTerrain.Relief swampRiver = BiomeTerrain::swampRiver;
        BiomeTerrain.Relief swampMountain = BiomeTerrain.swampMountain(135, 300);
        BiomeTerrain.Relief islandHills = BiomeTerrain.highland(6, 120, 200, 1);
        BiomeTerrain.Relief island = (noise, x, z, border) -> Math.max(0, islandHills.relief(noise, x, z, border));
        return Arrays.asList(
            // TODO: Port the island variant's BOP Marsh and Fungi Forest decorator mix.
            BiomeCatalogEntry.builder(433, "RWG3 Jungle Mesa (Jungle)", BiomeGenBase.jungle)
                .family(BiomeFamilies.JUNGLE)
                .terrain(canyon, ROCKY)
                .points(JUNGLE_GROVE)
                .at(49, LARGE_ISLAND, JUNGLE)
                .at(50, CORE, JUNGLE)
                .build(),
            BiomeCatalogEntry.builder(435, "RWG3 High Rainforest (Jungle)", BiomeGenBase.jungle)
                .terrain(BiomeTerrain::highland, ROCKY)
                .structures(JungleRecipes.spacedCanopyTrees())
                .at(51, CORE, JUNGLE)
                .build(),
            BiomeCatalogEntry.builder(436, "RWG3 Jungle Hills (Jungle)", BiomeGenBase.jungle)
                .family(BiomeFamilies.JUNGLE)
                .terrain(hills(230, 120, 50), ROCKY)
                .structures(JungleRecipes.shrubsAndJungleTrees())
                .at(52, CORE, JUNGLE)
                .build(),
            BiomeCatalogEntry.builder(437, "RWG3 Jungle Canyon (Jungle)", BiomeGenBase.jungle)
                .family(BiomeFamilies.JUNGLE)
                .terrain(canyon, GRASS_CANYON)
                .structures(
                    surface(1, 70, new BlobFeature(Blocks.mossy_cobblestone)),
                    surface(5, Integer.MAX_VALUE, TreeFeatures.SMALL_JUNGLE_TREE))
                .at(53, CORE, JUNGLE)
                .build(),
            BiomeCatalogEntry.builder(438, "RWG3 Redwood Jungle (Jungle)", BiomeGenBase.jungle)
                .family(BiomeFamilies.JUNGLE)
                .terrain(hills(230, 100, 0), ROCKY)
                .structures(JungleRecipes.branchingTreeGroves())
                .at(54, CORE, JUNGLE)
                .build(),
            BiomeCatalogEntry.builder(439, "RWG3 MushroomIsland (Jungle)", BiomeGenBase.mushroomIsland)
                .terrain(island, GRASS)
                .structures(surface(1, Integer.MAX_VALUE, vanilla(WorldGenBigMushroom::new)))
                .at(55, SMALL_ISLAND, JUNGLE)
                .build(),
            BiomeCatalogEntry.bop(443, "RWG3 Bamboo Forest (Jungle)", bop.resolve("bambooForest"))
                .terrain(swampMountain, BOP_ROCKY)
                .bopTrees(30, 0)
                .at(59, CORE, JUNGLE)
                .build(),
            // TODO: Give Bayou its littoral placement.
            // TODO: Run BOP's three Bayou tree generators and match their selection and density.
            BiomeCatalogEntry.bop(444, "RWG3 Bayou (Jungle)", bop.resolve("bayou"))
                .terrain(swampRiver, BOP)
                .points(WETLAND)
                .at(60, CORE, JUNGLE)
                .build(),
            // TODO: Give Dead Swamp its littoral placement.
            BiomeCatalogEntry.bop(457, "RWG3 Dead Swamp (Jungle)", bop.resolve("deadSwamp"))
                .terrain(marsh, BOP)
                .bopTrees(1, 0)
                .at(73, CORE, JUNGLE)
                .build(),
            BiomeCatalogEntry.bop(459, "RWG3 Eucalyptus Forest (Jungle)", bop.resolve("eucalyptusForest"))
                .family(BiomeFamilies.JUNGLE)
                .terrain(swampMountain, BOP_ROCKY)
                .bopTrees(5, 0)
                .at(75, CORE, JUNGLE)
                .build(),
            // TODO: Run WorldGenBOPJungle and BOP shrubs and verify the Fungi Forest mushroom mix.
            BiomeCatalogEntry.bop(463, "RWG3 Fungi Forest (Jungle)", bop.resolve("fungiForest"))
                .terrain(swampMountain, BOP_ROCKY)
                .points(FUNGI)
                .at(79, CORE, JUNGLE)
                .build(),
            // TODO: Port BOP's giant flower and shrub generators for the mainland Garden.
            BiomeCatalogEntry.bop(464, "RWG3 Garden (Jungle)", bop.resolve("garden"))
                .terrain(BiomeTerrain::mountain, BOP)
                .points(TEMPERATE_WOODS)
                .at(80, CORE, JUNGLE)
                .build(),
            // TODO: Give Lush Swamp its littoral placement.
            // TODO: Run WorldGenBOPSwampTree and restore BOP's wet-ground placement.
            BiomeCatalogEntry.bop(476, "RWG3 Lush Swamp (Jungle)", bop.resolve("lushSwamp"))
                .terrain(swampRiver, BOP)
                .points(WETLAND)
                .at(92, CORE, JUNGLE)
                .build(),
            // TODO: Give Mangrove its littoral placement.
            // TODO: Match BOP's mangrove and shrub selection and restore its water reeds in surface detail.
            BiomeCatalogEntry.bop(477, "RWG3 Mangrove (Jungle)", bop.resolve("mangrove"))
                .terrain(swampRiver, BOP)
                .points(MANGROVE)
                .detachedTree(BopDecorators.mangrove())
                .at(93, CORE, JUNGLE)
                .build(),
            // TODO: Give Quagmire its small wetland placement.
            // TODO: Run BOP's dead-tree generator and restore Quagmire's wetland decorator mix.
            BiomeCatalogEntry.bop(486, "RWG3 Quagmire (Jungle)", bop.resolve("quagmire"))
                .terrain(marsh, BOP)
                .points(WETLAND)
                .at(102, CORE, JUNGLE)
                .build(),
            // TODO: Run BOP's mixed rainforest tree generator and restore its canopy selection.
            BiomeCatalogEntry.bop(487, "RWG3 Rainforest (Jungle)", bop.resolve("rainforest"))
                .terrain(BiomeTerrain.swampMountain(120, 300), BOP_ROCKY)
                .points(JUNGLE_GROVE)
                .at(103, COLD_BORDER, JUNGLE)
                .build(),
            // TODO: Finish Sacred Springs' forced fluid points and compare attempt placement with BOP.
            BiomeCatalogEntry.bop(490, "RWG3 Sacred Springs (Jungle)", bop.resolve("sacredSprings"))
                .terrain(BiomeTerrain.highland(0, 120, 200, 1), BOP_ROCKY)
                .structures(BopDecorators.sacredShrubs())
                .structures(BopDecorators.sacredOaks())
                .surfaceDetail(BopDecorators.sacredFlora())
                .at(106, CORE, JUNGLE)
                .build(),
            // TODO: Give Sludgepit its littoral placement.
            // TODO: Run BOP's two bog-tree generators and restore the Sludgepit mix.
            BiomeCatalogEntry.bop(494, "RWG3 Sludgepit (Jungle)", bop.resolve("sludgepit"))
                .terrain(marsh, BOP)
                .points(DEAD_WOODS)
                .at(110, CORE, JUNGLE)
                .build(),
            // TODO: Run BOP's tropical rainforest tree generators with their original shape mix.
            BiomeCatalogEntry.bop(498, "RWG3 Tropical Rainforest (Jungle)", bop.resolve("tropicalRainforest"))
                .terrain(BiomeTerrain::highland, BOP_ROCKY)
                .points(JUNGLE_GROVE)
                .at(114, COLD_BORDER, JUNGLE)
                .build());
    }

}
