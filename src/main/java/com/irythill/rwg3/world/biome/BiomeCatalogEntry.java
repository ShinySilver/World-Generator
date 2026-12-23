package com.irythill.rwg3.world.biome;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

import com.github.bsideup.jabel.Desugar;
import com.irythill.rwg3.world.biome.BiomeCatalog.Affinity;
import com.irythill.rwg3.world.biome.BiomeCatalog.LegacyBiomePool;
import com.irythill.rwg3.world.biome.BiomeCatalog.Placement;
import com.irythill.rwg3.world.biome.BiomeCatalog.Surface;
import com.irythill.rwg3.world.biome.BiomeCatalog.Tag;
import com.irythill.rwg3.world.decorations.features.DetachedFeature;
import com.irythill.rwg3.world.decorations.recipes.DecorationRecipe;
import com.irythill.rwg3.world.decorations.recipes.DecorationRecipe.ChunkDecoration;
import com.irythill.rwg3.world.decorations.recipes.DecorationRecipe.DecorationPass;
import com.irythill.rwg3.world.decorations.recipes.DecorationRecipes;
import com.irythill.rwg3.world.decorations.recipes.PointDecorations;
import com.irythill.rwg3.world.hexgrid.steps.TerrainRegionsStep.TerrainRegionKind;
import com.irythill.rwg3.world.support.BopBiomeSource;
import com.irythill.rwg3.world.support.BopDecorators;

@Desugar
record BiomeCatalogEntry(int relativeBiomeId, String name, BopBiomeSource.Source source, BiomeTerrain.Relief terrain,
    String generatorName, Surface surface, BiomeFamily family, Set<BiomeFamily> secondaryFamilies,
    PointDecorations points, List<ChunkDecoration> structures, List<DecorationPass> extraStructures,
    List<DecorationPass> surfaceDetail, DetachedFeature detachedTree, List<Binding> bindings, Set<Tag> tags,
    TerrainRegionKind terrainCategory, Affinity onlyNear, Affinity preferredNear, Affinity poolOnlyNear,
    Affinity poolPreferredNear) {

    @Desugar
    record Binding(int decorationSalt, Placement placement, List<LegacyBiomePool> climates) {}

    static Builder builder(int relativeBiomeId, String name, BopBiomeSource.Reference source) {
        return new Builder(relativeBiomeId, name, source);
    }

    static final class Builder {

        static final String RWG3_BIOME_NAME_PREFIX = "RWG3 ";

        private final int relativeBiomeId;
        private final String name;
        private BopBiomeSource.Reference source;
        private BopBiomeSource.Source resolvedSource;
        private final EnumSet<Tag> tags = EnumSet.noneOf(Tag.class);
        private final List<Consumer<Builder>> decorations = new ArrayList<>();
        private final List<Builder> variants = new ArrayList<>();
        private final List<Binding> bindings = new ArrayList<>();
        private BiomeTerrain.NamedRelief terrain;
        private Surface surface;
        private TerrainRegionKind terrainCategory = TerrainRegionKind.UNCLASSIFIED;
        private BiomeFamily family;
        private final EnumSet<BiomeFamily> secondaryFamilies = EnumSet.noneOf(BiomeFamily.class);
        private PointDecorations points;
        private final List<ChunkDecoration> structures = new ArrayList<>();
        private final List<DecorationPass> extraStructures = new ArrayList<>();
        private final List<DecorationPass> surfaceDetail = new ArrayList<>();
        private DetachedFeature detachedTree;

        private Builder(int relativeBiomeId, String name, BopBiomeSource.Reference source) {
            if (relativeBiomeId < 0) throw new IllegalArgumentException("Negative biome ID " + relativeBiomeId);
            this.relativeBiomeId = relativeBiomeId;
            this.name = name;
            this.source = source;
        }

        Builder terrain(BiomeTerrain.NamedRelief terrain, Surface surface) {
            this.terrain = terrain;
            this.surface = surface;
            return this;
        }

        Builder terrainCategory(TerrainRegionKind terrainCategory) {
            this.terrainCategory = terrainCategory;
            return this;
        }

        Builder family(BiomeFamily family) {
            this.family = family;
            return this;
        }

        Builder secondaryFamilies(BiomeFamily... families) {
            Collections.addAll(secondaryFamilies, families);
            return this;
        }

        Builder source(BopBiomeSource.Reference source) {
            this.source = source;
            return this;
        }

        boolean hasTag(Tag tag) {
            return tags.contains(tag);
        }

        Builder tags(Tag... values) {
            for (Tag tag : values) {
                if (tag == Tag.RED_SAND) tags.remove(Tag.WHITE_SAND);
                if (tag == Tag.WHITE_SAND) tags.remove(Tag.RED_SAND);
                tags.add(tag);
            }
            return this;
        }

        private Affinity onlyNear;
        private Affinity preferredNear;
        private Affinity poolOnlyNear;
        private Affinity poolPreferredNear;

        Builder affinity(Affinity onlyNear, Affinity preferredNear) {
            this.onlyNear = onlyNear;
            this.preferredNear = preferredNear;
            return this;
        }

        Builder poolAffinity(Affinity onlyNear, Affinity preferredNear) {
            this.poolOnlyNear = onlyNear;
            this.poolPreferredNear = preferredNear;
            return this;
        }

        private Builder copy(int id, String name) {
            Builder copy = new Builder(id, name, source);
            copy.terrain(terrain, surface)
                .family(family)
                .terrainCategory(terrainCategory);
            copy.secondaryFamilies.addAll(secondaryFamilies);
            copy.tags.addAll(tags);
            copy.decorations.addAll(decorations);
            copy.affinity(onlyNear, preferredNear)
                .poolAffinity(poolOnlyNear, poolPreferredNear);
            return copy;
        }

        Builder withVariant(int id, String name, Consumer<Builder> configure) {
            if (id == relativeBiomeId || variants.stream()
                .anyMatch(variant -> variant.relativeBiomeId == id))
                throw new IllegalArgumentException("Duplicate biome ID " + id);
            Builder variant = copy(id, name);
            configure.accept(variant);
            if (!variant.variants.isEmpty()) throw new IllegalArgumentException("Declare variants on the base builder");
            variants.add(variant);
            return this;
        }

        Builder decorate(Consumer<Builder> configure) {
            decorations.add(configure);
            return this;
        }

        Builder replaceDecorations(Consumer<Builder> configure) {
            decorations.clear();
            return decorate(configure);
        }

        Builder points(PointDecorations points) {
            this.points = points;
            return this;
        }

        Builder structures(DecorationRecipe first, DecorationRecipe... rest) {
            List<DecorationRecipe> recipes = new ArrayList<>();
            recipes.add(first);
            Collections.addAll(recipes, rest);
            structures.add(
                new ChunkDecoration(
                    0,
                    0xEF6BA68F329D4A67L,
                    DecorationRecipes.sequence(recipes.toArray(new DecorationRecipe[0]))));
            return this;
        }

        Builder structures(DecorationPass recipe) {
            extraStructures.add(recipe);
            return this;
        }

        Builder surfaceDetail(DecorationPass recipe) {
            surfaceDetail.add(recipe);
            return this;
        }

        Builder detachedTree(DetachedFeature tree) {
            detachedTree = tree;
            return this;
        }

        Builder bopTrees(int attempts, int cactusAttempts) {
            structures.add(
                new ChunkDecoration(
                    1,
                    0x86A3C5F6397AAA6BL,
                    BopDecorators.trees(resolvedSource.biome(), attempts, cactusAttempts)));
            return this;
        }

        /** @deprecated Define the default placement and climate on the biome family. */
        @Deprecated
        Builder at(Placement placement, LegacyBiomePool... climates) {
            return atWithDecorationSalt(relativeBiomeId, placement, climates);
        }

        Builder atWithDecorationSalt(int decorationSalt, Placement placement, LegacyBiomePool... climates) {
            if (climates.length == 0) throw new IllegalArgumentException("Missing climate for " + name);
            bindings.add(
                new Binding(decorationSalt, placement, Collections.unmodifiableList(Arrays.asList(climates.clone()))));
            return this;
        }

        List<BiomeCatalogEntry> buildEntries(BopBiomeSource support) {
            List<BiomeCatalogEntry> entries = new ArrayList<>();
            entries.add(buildEntry(support));
            for (Builder variant : variants) entries.add(variant.buildEntry(support));
            return Collections.unmodifiableList(entries);
        }

        BiomeCatalogEntry build(BopBiomeSource support) {
            if (!variants.isEmpty()) throw new IllegalStateException("Use buildEntries for " + name);
            return buildEntry(support);
        }

        private BiomeCatalogEntry buildEntry(BopBiomeSource support) {
            Builder resolved = copy(relativeBiomeId, name);
            resolved.bindings.addAll(bindings);
            if (bindings.isEmpty() && family != null && family.placement != null)
                resolved.bindings.add(new Binding(relativeBiomeId, family.placement, Collections.emptyList()));
            resolved.resolvedSource = source.resolve(support);
            if (resolved.resolvedSource.biome() != null) decorations.forEach(configure -> configure.accept(resolved));
            return resolved.finish();
        }

        private BiomeCatalogEntry finish() {
            if (terrain == null || surface == null || bindings.isEmpty())
                throw new IllegalStateException("Incomplete biome entry " + name);
            EnumSet<BiomeFamily> secondary = secondaryFamilies.clone();
            if (family != null) secondary.remove(family);
            return new BiomeCatalogEntry(
                relativeBiomeId,
                RWG3_BIOME_NAME_PREFIX + name,
                resolvedSource,
                terrain,
                terrain.label(),
                surface,
                family,
                Collections.unmodifiableSet(secondary),
                points,
                Collections.unmodifiableList(new ArrayList<>(structures)),
                Collections.unmodifiableList(new ArrayList<>(extraStructures)),
                Collections.unmodifiableList(new ArrayList<>(surfaceDetail)),
                detachedTree,
                Collections.unmodifiableList(new ArrayList<>(bindings)),
                Collections.unmodifiableSet(tags.clone()),
                terrainCategory,
                onlyNear,
                preferredNear,
                poolOnlyNear,
                poolPreferredNear);
        }
    }
}
