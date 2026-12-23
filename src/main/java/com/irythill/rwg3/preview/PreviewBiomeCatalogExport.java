package com.irythill.rwg3.preview;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

import javax.swing.tree.DefaultMutableTreeNode;

import com.irythill.rwg3.world.biome.BiomeCatalog;
import com.irythill.rwg3.world.biome.BiomeCatalog.CatalogBiome;
import com.irythill.rwg3.world.biome.BiomeCatalog.LegacyBiomePool;
import com.irythill.rwg3.world.biome.BiomeCatalog.Placement;
import com.irythill.rwg3.world.biome.BiomeFamily;
import com.irythill.rwg3.world.hexgrid.ClimateProfile;

/** Exports the catalog tree for the standalone preview at build time. */
public final class PreviewBiomeCatalogExport {

    private PreviewBiomeCatalogExport() {}

    public static void main(String[] args) throws IOException {
        if (args.length == 1 && args[0].equals("--audit")) {
            for (ClimateProfile profile : ClimateProfile.values()) {
                System.out.printf("profile\t%s\t%s%n", profile.label, profile.families());
            }
            for (CatalogBiome biome : BiomeCatalog.catalogBiomes()) {
                System.out.printf(
                    "biome\t%d\t%s\t%s\t%s\t%s\t%s\t%s\t%s\t%s%n",
                    biome.relativeBiomeId(),
                    biome.name(),
                    biome.family(),
                    biome.terrainCategory(),
                    biome.tags(),
                    biome.source(),
                    biome.bopSource() ? "BOP" : "Vanilla",
                    biome.baseline(),
                    biome.placements());
            }
            return;
        }
        Path output = Paths.get(args[0])
            .toAbsolutePath();
        Files.createDirectories(output.getParent());
        try (BufferedWriter writer = Files.newBufferedWriter(output)) {
            writeNode(writer, catalogTree(), "");
        }
    }

    private static void writeNode(BufferedWriter writer, DefaultMutableTreeNode node, String indent)
        throws IOException {
        writer.write(indent + node);
        writer.newLine();
        for (int i = 0; i < node.getChildCount(); i++) {
            writeNode(writer, (DefaultMutableTreeNode) node.getChildAt(i), indent + "\t");
        }
    }

    private static DefaultMutableTreeNode catalogTree() {
        List<CatalogBiome> biomes = BiomeCatalog.catalogBiomes();
        var root = new DefaultMutableTreeNode("Biome Catalog");
        for (ClimateProfile profile : ClimateProfile.values()) {
            var profileNode = new DefaultMutableTreeNode(profile.label);
            if (profile.families()
                .isEmpty()) profileNode.add(new DefaultMutableTreeNode("Hot Desert fallback"));
            for (BiomeFamily family : profile.families()) {
                var familyNode = new DefaultMutableTreeNode(label(family));
                biomes.stream()
                    .filter(biome -> biome.family() == family)
                    .forEach(
                        biome -> familyNode.add(
                            biomeNode(
                                biome,
                                java.util.Collections.singleton(
                                    family.defaultPlacement() == null ? Placement.CORE : family.defaultPlacement()))));
                profileNode.add(familyNode);
            }
            root.add(profileNode);
        }
        var migration = new DefaultMutableTreeNode("Migration pools");
        List<CatalogBiome> legacy = biomes.stream()
            .filter(
                biome -> java.util.Arrays.stream(ClimateProfile.values())
                    .noneMatch(
                        profile -> profile.families()
                            .contains(biome.family())))
            .collect(Collectors.toList());
        for (LegacyBiomePool climate : LegacyBiomePool.DISPLAY_ORDER) addClimate(migration, legacy, climate);
        root.add(migration);
        addClimate(migration, legacy, null);
        return root;
    }

    private static void addClimate(DefaultMutableTreeNode root, List<CatalogBiome> biomes, LegacyBiomePool climate) {
        var climateNode = new DefaultMutableTreeNode(climate == null ? "Unassigned climate" : label(climate));

        Map<BiomeFamily, DefaultMutableTreeNode> families = new EnumMap<>(BiomeFamily.class);
        var ungrouped = new DefaultMutableTreeNode("No primary family");
        for (CatalogBiome biome : biomes) {
            var placements = climate == null ? biome.placements()
                .isEmpty()
                    ? java.util.Collections.singleton(
                        biome.family() == null ? Placement.CORE
                            : biome.family()
                                .defaultPlacement())
                    : null
                : biome.placements()
                    .get(climate);
            if (placements == null) continue;
            var family = biome.family() == null ? ungrouped
                : families.computeIfAbsent(biome.family(), key -> new DefaultMutableTreeNode(label(key)));
            family.add(biomeNode(biome, placements));
        }
        families.values()
            .stream()
            .sorted(
                (a, b) -> a.toString()
                    .compareToIgnoreCase(b.toString()))
            .forEach(climateNode::add);
        if (ungrouped.getChildCount() != 0) climateNode.add(ungrouped);
        if (climateNode.getChildCount() != 0) root.add(climateNode);
    }

    private static DefaultMutableTreeNode biomeNode(CatalogBiome biome, Iterable<Placement> placements) {
        var node = new DefaultMutableTreeNode(biome.name());
        node.add(new DefaultMutableTreeNode("Generator: " + biome.generatorName()));
        node.add(new DefaultMutableTreeNode("Terrain category: " + biome.terrainCategory().label));
        String secondary = biome.secondaryFamilies()
            .stream()
            .map(PreviewBiomeCatalogExport::label)
            .collect(Collectors.joining(", "));
        node.add(new DefaultMutableTreeNode("Secondary families: " + (secondary.isEmpty() ? "None" : secondary)));
        if (!biome.tags()
            .isEmpty()) {
            String tags = biome.tags()
                .stream()
                .map(Enum::name)
                .collect(Collectors.joining(", "));
            node.add(new DefaultMutableTreeNode("Tags: " + tags));
        }
        node.add(new DefaultMutableTreeNode("Surface: " + label(biome.surface())));
        node.add(new DefaultMutableTreeNode("Source biome: " + biome.source()));
        node.add(new DefaultMutableTreeNode("Relative biome ID: " + biome.relativeBiomeId()));

        var placement = new DefaultMutableTreeNode("Placements");
        for (Placement value : placements) placement.add(new DefaultMutableTreeNode(label(value)));
        node.add(placement);
        return node;
    }

    private static String label(Enum<?> value) {
        String name = value.name()
            .toLowerCase(Locale.ROOT)
            .replace('_', ' ');
        return Character.toUpperCase(name.charAt(0)) + name.substring(1);
    }
}
