package com.irythill.rwg3.world.biome;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import net.minecraft.world.biome.BiomeGenBase;

import com.github.bsideup.jabel.Desugar;
import com.irythill.rwg3.world.biome.BiomeCatalog.Climate;
import com.irythill.rwg3.world.biome.BiomeCatalog.Placement;
import com.irythill.rwg3.world.biome.BiomeCatalog.Surface;
import com.irythill.rwg3.world.decorations.features.DetachedFeature;
import com.irythill.rwg3.world.decorations.recipes.DecorationRecipe;
import com.irythill.rwg3.world.decorations.recipes.DecorationRecipe.ChunkDecoration;
import com.irythill.rwg3.world.decorations.recipes.DecorationRecipe.DecorationPass;
import com.irythill.rwg3.world.decorations.recipes.DecorationRecipes;
import com.irythill.rwg3.world.decorations.recipes.PointDecorations;
import com.irythill.rwg3.world.support.BopBiomeSource;
import com.irythill.rwg3.world.support.BopDecorators;

@Desugar
record BiomeCatalogEntry(int relativeBiomeId, String name, BopBiomeSource.Source source, BiomeTerrain.Relief terrain,
    Surface surface, BiomeFamilies family, Set<BiomeFamilies> secondaryFamilies, PointDecorations points,
    List<ChunkDecoration> structures, List<DecorationPass> extraStructures, List<DecorationPass> surfaceDetail,
    DetachedFeature detachedTree, List<Binding> bindings) {

    @Desugar
    record Binding(int decorationSalt, Placement placement, List<Climate> climates) {}

    static Builder builder(int relativeBiomeId, String name, BiomeGenBase source) {
        return new Builder(relativeBiomeId, name, new BopBiomeSource.Source(source, null));
    }

    static Builder bop(int relativeBiomeId, String name, BopBiomeSource.Source source) {
        return new Builder(relativeBiomeId, name, source);
    }

    static final class Builder {

        private final int relativeBiomeId;
        private final String name;
        private final BopBiomeSource.Source source;
        private final List<Binding> bindings = new ArrayList<>();
        private BiomeTerrain.Relief terrain;
        private Surface surface;
        private BiomeFamilies family;
        private final EnumSet<BiomeFamilies> secondaryFamilies = EnumSet.noneOf(BiomeFamilies.class);
        private PointDecorations points;
        private final List<ChunkDecoration> structures = new ArrayList<>();
        private final List<DecorationPass> extraStructures = new ArrayList<>();
        private final List<DecorationPass> surfaceDetail = new ArrayList<>();
        private DetachedFeature detachedTree;

        private Builder(int relativeBiomeId, String name, BopBiomeSource.Source source) {
            this.relativeBiomeId = relativeBiomeId;
            this.name = name;
            this.source = source;
        }

        Builder terrain(BiomeTerrain.Relief terrain, Surface surface) {
            this.terrain = terrain;
            this.surface = surface;
            return this;
        }

        Builder family(BiomeFamilies family) {
            this.family = family;
            return this;
        }

        Builder secondaryFamilies(BiomeFamilies... families) {
            Collections.addAll(secondaryFamilies, families);
            return this;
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
                    BopDecorators.trees(source.biome(), attempts, cactusAttempts)));
            return this;
        }

        Builder at(int decorationSalt, Placement placement, Climate... climates) {
            if (climates.length == 0) throw new IllegalArgumentException("Missing climate for " + name);
            bindings.add(
                new Binding(decorationSalt, placement, Collections.unmodifiableList(Arrays.asList(climates.clone()))));
            return this;
        }

        BiomeCatalogEntry build() {
            if (terrain == null || surface == null || bindings.isEmpty())
                throw new IllegalStateException("Incomplete biome entry " + name);
            EnumSet<BiomeFamilies> secondary = secondaryFamilies.clone();
            if (family != null) secondary.remove(family);
            return new BiomeCatalogEntry(
                relativeBiomeId,
                name,
                source,
                terrain,
                surface,
                family,
                Collections.unmodifiableSet(secondary),
                points,
                Collections.unmodifiableList(new ArrayList<>(structures)),
                Collections.unmodifiableList(new ArrayList<>(extraStructures)),
                Collections.unmodifiableList(new ArrayList<>(surfaceDetail)),
                detachedTree,
                Collections.unmodifiableList(new ArrayList<>(bindings)));
        }
    }
}
