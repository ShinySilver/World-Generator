package com.irythill.rwg3.preview;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.image.BufferedImage;
import java.util.Arrays;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLayeredPane;
import javax.swing.JPanel;

import com.irythill.rwg3.world.hexgrid.ClimateProfile;
import com.irythill.rwg3.world.hexgrid.Hex;
import com.irythill.rwg3.world.hexgrid.World;
import com.irythill.rwg3.world.hexgrid.hex.AxialCoordinate;
import com.irythill.rwg3.world.hexgrid.steps.TerrainRegionsStep.TerrainRegionKind;

/** Keeps the menu panels above the canvas without taking space from the map. */
final class PreviewOverlay extends JLayeredPane {

    private static final int CANVAS_MARGIN = 6;

    private static final String[] CLIMATE_LABELS = Arrays.stream(ClimateProfile.values())
        .map(family -> family.label)
        .toArray(String[]::new);
    private static final String[] TERRAIN_LABELS = Arrays.stream(TerrainRegionKind.values())
        .map(kind -> kind.label)
        .toArray(String[]::new);

    private static final BufferedImage DESERT_ICON = PreviewCanvas
        .loadPreviewIcon("/assets/rwg3/preview/stats/desert.png");

    private final PreviewCanvas canvas;
    private final JPanel menus = new JPanel(new GridBagLayout());
    private final JPanel triggers = new JPanel();
    private final PreviewBiomeCatalog biomeCatalog = new PreviewBiomeCatalog();
    private final PreviewStatsTree climateStats = new PreviewStatsTree(
        CLIMATE_LABELS,
        TERRAIN_LABELS,
        index -> PreviewDecorations.biomeFamilyColour(ClimateProfile.values()[index]),
        index -> biomeFamilyStatsIcon(ClimateProfile.values()[index]),
        false);
    private final PreviewStatsTree terrainStats = new PreviewStatsTree(
        TERRAIN_LABELS,
        CLIMATE_LABELS,
        null,
        null,
        true);

    private static BufferedImage biomeFamilyStatsIcon(ClimateProfile family) {
        return switch (family) {
            case HOT_DESERT, COLD_DESERT, SNOWY_DESERT -> DESERT_ICON;
            default -> PreviewCanvas.treeIcon(family);
        };
    }

    PreviewOverlay(PreviewCanvas canvas) {
        this.canvas = canvas;
        menus.setOpaque(false);
        triggers.setLayout(new BoxLayout(triggers, BoxLayout.Y_AXIS));
        triggers.setOpaque(false);

        GridBagConstraints column = new GridBagConstraints();
        column.gridy = 0;
        column.anchor = GridBagConstraints.NORTHWEST;
        column.insets = new Insets(0, 0, 0, 4);
        addMenu(column, "Settings", new JPanel());
        addMenu(column, "Climate Profile Stats", climateStats);
        addMenu(column, "Terrain Stats", terrainStats);
        addMenu(column, "Biome Catalog", biomeCatalog);
        GridBagConstraints triggerColumn = (GridBagConstraints) column.clone();
        triggerColumn.insets = new Insets(0, 0, 0, 0);
        menus.add(triggers, triggerColumn);

        add(canvas, DEFAULT_LAYER);
        add(menus, PALETTE_LAYER);
    }

    void updateStats(World world) {
        int[][] terrainByClimate = new int[CLIMATE_LABELS.length][TERRAIN_LABELS.length];
        int[][] climateByTerrain = new int[TERRAIN_LABELS.length][CLIMATE_LABELS.length];
        int landCount = 0;
        for (AxialCoordinate coordinate : world.grid.coordinates) {
            Hex hex = world.grid.get(coordinate);
            if (hex.dominantClimateProfile == null) continue;
            int climate = hex.dominantClimateProfile.ordinal();
            TerrainRegionKind kind = hex.terrainRegionKind == null ? TerrainRegionKind.UNCLASSIFIED
                : hex.terrainRegionKind;
            int terrain = kind.ordinal();
            terrainByClimate[climate][terrain]++;
            climateByTerrain[terrain][climate]++;
            landCount++;
        }
        climateStats.updateCounts(terrainByClimate, landCount, TerrainRegionKind.UNCLASSIFIED.ordinal());
        terrainStats.updateCounts(climateByTerrain, landCount);
        revalidate();
    }

    @Override
    public void doLayout() {
        canvas.setBounds(0, 0, getWidth(), getHeight());
        int availableHeight = getHeight() - 2 * CANVAS_MARGIN;
        climateStats.fitInWindow(availableHeight);
        terrainStats.fitInWindow(availableHeight);
        biomeCatalog.fitInWindow(availableHeight);
        Dimension size = menus.getPreferredSize();
        menus.setBounds(CANVAS_MARGIN, CANVAS_MARGIN, size.width, size.height);
    }

    private void addMenu(GridBagConstraints column, String name, Component content) {
        JButton open = new JButton(name + " (+)");
        JButton close = new JButton(name + " (-)");
        for (JButton button : new JButton[] { open, close }) {
            button.setHorizontalAlignment(JButton.LEFT);
            button.setMargin(new Insets(1, 5, 1, 5));
        }
        open.setAlignmentX(Component.LEFT_ALIGNMENT);
        JPanel window = new JPanel(new BorderLayout());
        window.setBorder(BorderFactory.createLineBorder(Color.GRAY));
        window.add(close, BorderLayout.NORTH);
        window.add(content, BorderLayout.CENTER);

        open.addActionListener(event -> {
            open.setVisible(false);
            menus.add(window, column, menus.getComponentCount() - 1);
            menus.revalidate();
            menus.repaint();
            close.requestFocusInWindow();
        });
        close.addActionListener(event -> {
            menus.remove(window);
            open.setVisible(true);
            menus.revalidate();
            menus.repaint();
            open.requestFocusInWindow();
        });
        triggers.add(open);
    }
}
