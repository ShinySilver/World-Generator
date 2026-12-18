package com.irythill.rwg3.preview;

import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.Locale;
import java.util.function.IntFunction;

import javax.swing.JScrollPane;
import javax.swing.JTree;
import javax.swing.event.TreeExpansionEvent;
import javax.swing.event.TreeExpansionListener;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeCellRenderer;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreePath;

/** A two-level view of land share and the breakdown within each category. */
final class PreviewStatsTree extends JScrollPane {

    private static final int ICON_LINES = 4;
    private static final double ICON_SCALE = 0.7;
    private static final int ICON_PADDING = 6;
    private static final int ICON_PANEL_EXTRA_WIDTH = 64;
    private static final Color HEX_OUTLINE = new Color(155, 172, 150);
    private static final Color TRANSPARENT = new Color(0, 0, 0, 0);

    private final String[] groupLabels;
    private final String[] detailLabels;
    private final boolean hideZeroPercent;
    private final DefaultMutableTreeNode root = new DefaultMutableTreeNode();
    private final DefaultTreeModel model = new DefaultTreeModel(root);
    private final JTree tree = new JTree(model) {

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            paintGroups((Graphics2D) graphics);
            super.paintComponent(graphics);
        }
    };
    private final IntFunction<Color> groupColour;
    private final BufferedImage[] groupIcons;
    private final boolean[] expanded;
    private boolean updating;
    private int availableHeight = Integer.MAX_VALUE;

    PreviewStatsTree(String[] groupLabels, String[] detailLabels, IntFunction<Color> groupColour,
        IntFunction<BufferedImage> groupIcon, boolean hideZeroPercent) {
        this.groupLabels = groupLabels;
        this.detailLabels = detailLabels;
        this.hideZeroPercent = hideZeroPercent;
        this.groupColour = groupColour;
        groupIcons = new BufferedImage[groupLabels.length];
        if (groupIcon != null) {
            for (int i = 0; i < groupIcons.length; i++) {
                groupIcons[i] = trimIcon(groupIcon.apply(i));
            }
        }
        expanded = new boolean[groupLabels.length];
        Arrays.fill(expanded, true);
        if (groupIcon != null) tree.setRowHeight(0);
        tree.setOpaque(false);
        tree.setRootVisible(false);
        tree.setShowsRootHandles(true);
        tree.setToggleClickCount(1);
        tree.addTreeExpansionListener(new TreeExpansionListener() {

            @Override
            public void treeExpanded(TreeExpansionEvent event) {
                recordExpansion(event, true);
            }

            @Override
            public void treeCollapsed(TreeExpansionEvent event) {
                recordExpansion(event, false);
            }
        });
        tree.setToolTipText(
            "Top-level percentages are shares of land. Nested percentages are shares of their category.");
        DefaultTreeCellRenderer renderer = new DefaultTreeCellRenderer() {

            private int visibleLines;

            @Override
            public Dimension getPreferredSize() {
                Dimension size = super.getPreferredSize();
                if (visibleLines > 0) {
                    int minimum = (int) Math.ceil(2 * hexHalfHeight()) + 2;
                    size.height = Math.max(size.height, minimum - (visibleLines - 1) * size.height);
                }
                return size;
            }

            @Override
            public Component getTreeCellRendererComponent(JTree source, Object value, boolean selected, boolean open,
                boolean leaf, int row, boolean focus) {
                super.getTreeCellRendererComponent(source, value, false, open, leaf, row, focus);
                visibleLines = 0;
                if (value instanceof Row entry && entry.getParent() == root && groupIcons[entry.group] != null) {
                    visibleLines = 1 + (open ? entry.getChildCount() : 0);
                }
                if (value instanceof Row entry && groupColour != null) {
                    Color background = groupColour.apply(entry.group);
                    setForeground(contrast(background));
                }
                return this;
            }
        };
        renderer.setOpenIcon(null);
        renderer.setClosedIcon(null);
        renderer.setLeafIcon(null);
        renderer.setOpaque(false);
        renderer.setBackgroundNonSelectionColor(TRANSPARENT);
        tree.setCellRenderer(renderer);
        setBorder(null);
        setViewportView(tree);
        setHorizontalScrollBarPolicy(HORIZONTAL_SCROLLBAR_NEVER);
    }

    private void recordExpansion(TreeExpansionEvent event, boolean open) {
        if (event.getPath()
            .getLastPathComponent() instanceof Row row) {
            if (!updating) expanded[row.group] = open;
            if (groupIcons[row.group] != null) model.nodeChanged(row);
            revalidate();
            tree.repaint();
        }
    }

    private int iconHeight() {
        return (int) Math.round(
            ICON_SCALE * ICON_LINES
                * tree.getFontMetrics(tree.getFont())
                    .getHeight());
    }

    private int hexWidth() {
        return (int) Math.ceil(iconHeight() * 1.65 + 2 * ICON_SCALE * ICON_PADDING);
    }

    private double hexHalfHeight() {
        return hexWidth() * Math.sqrt(3.0) / 4.0;
    }

    private void paintBiomeFamilyIcon(Graphics2D g, BufferedImage icon, int centerY) {
        double radius = hexWidth() / 2.0;
        double halfHeight = hexHalfHeight();
        int centerX = tree.getWidth() - (int) Math.ceil(radius) - ICON_PADDING;
        Path2D hex = new Path2D.Double();
        hex.moveTo(centerX - radius, centerY);
        hex.lineTo(centerX - radius / 2, centerY - halfHeight);
        hex.lineTo(centerX + radius / 2, centerY - halfHeight);
        hex.lineTo(centerX + radius, centerY);
        hex.lineTo(centerX + radius / 2, centerY + halfHeight);
        hex.lineTo(centerX - radius / 2, centerY + halfHeight);
        hex.closePath();
        g.setColor(HEX_OUTLINE);
        g.draw(hex);
        double scale = Math.min(
            (double) iconHeight() / icon.getHeight(),
            (hexWidth() - 2 * ICON_SCALE * ICON_PADDING) / icon.getWidth());
        int width = (int) Math.round(icon.getWidth() * scale);
        int height = (int) Math.round(icon.getHeight() * scale);
        g.drawImage(icon, centerX - width / 2, centerY - height / 2, width, height, null);
    }

    private void paintGroups(Graphics2D graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        for (int i = 0; i < root.getChildCount(); i++) {
            Row group = (Row) root.getChildAt(i);
            TreePath path = new TreePath(group.getPath());
            Rectangle first = tree.getPathBounds(path);
            if (first == null) continue;
            Rectangle last = tree.isExpanded(path) && group.getChildCount() > 0
                ? tree.getPathBounds(new TreePath(((Row) group.getLastChild()).getPath()))
                : first;
            int height = last.y + last.height - first.y;
            if (groupColour != null) {
                g.setColor(groupColour.apply(group.group));
                g.fillRect(0, first.y, tree.getWidth(), height);
            }
            BufferedImage icon = groupIcons[group.group];
            if (icon != null) paintBiomeFamilyIcon(g, icon, first.y + height / 2);
        }
        g.dispose();
    }

    private static BufferedImage trimIcon(BufferedImage icon) {
        if (icon == null) return null;
        int left = icon.getWidth();
        int right = -1;
        int top = icon.getHeight();
        int bottom = -1;
        for (int y = 0; y < icon.getHeight(); y++) {
            for (int x = 0; x < icon.getWidth(); x++) {
                if ((icon.getRGB(x, y) >>> 24) == 0) continue;
                left = Math.min(left, x);
                right = Math.max(right, x);
                top = Math.min(top, y);
                bottom = Math.max(bottom, y);
            }
        }
        return right < left ? null : icon.getSubimage(left, top, right - left + 1, bottom - top + 1);
    }

    private static Color contrast(Color background) {
        double luminance = .2126 * linear(background.getRed()) + .7152 * linear(background.getGreen())
            + .0722 * linear(background.getBlue());
        return luminance > .179 ? Color.BLACK : Color.WHITE;
    }

    private static double linear(int component) {
        double channel = component / 255.0;
        return channel <= .04045 ? channel / 12.92 : Math.pow((channel + .055) / 1.055, 2.4);
    }

    void fitInWindow(int windowHeight) {
        int windowChromeHeight = getParent().getPreferredSize().height - getPreferredSize().height;
        availableHeight = Math.max(0, windowHeight - windowChromeHeight);
    }

    void updateCounts(int[][] counts, int landCount) {
        updateCounts(counts, landCount, -1);
    }

    void updateCounts(int[][] counts, int landCount, int fallbackDetailIndex) {
        updating = true;
        try {
            root.removeAllChildren();
            for (int groupIndex = 0; groupIndex < groupLabels.length; groupIndex++) {
                int groupCount = Arrays.stream(counts[groupIndex])
                    .sum();
                if (hideZeroPercent && roundsToZero(groupCount, landCount)) continue;
                Row group = new Row(groupIndex, percentageLabel(groupLabels[groupIndex], groupCount, landCount));
                root.add(group);
                for (int detailIndex = 0; detailIndex < detailLabels.length; detailIndex++) {
                    int count = counts[groupIndex][detailIndex];
                    if (detailIndex == fallbackDetailIndex && count == 0) continue;
                    if (hideZeroPercent && roundsToZero(count, groupCount)) continue;
                    group.add(new Row(groupIndex, percentageLabel(detailLabels[detailIndex], count, groupCount)));
                }
            }
            model.reload();
            for (int i = 0; i < root.getChildCount(); i++) {
                Row group = (Row) root.getChildAt(i);
                if (expanded[group.group]) tree.expandPath(new TreePath(group.getPath()));
            }
        } finally {
            updating = false;
        }
    }

    private static final class Row extends DefaultMutableTreeNode {

        private final int group;

        Row(int group, String label) {
            super(label);
            this.group = group;
        }
    }

    @Override
    public Dimension getPreferredSize() {
        Dimension size = tree.getPreferredSize();
        if (Arrays.stream(groupIcons)
            .anyMatch(icon -> icon != null)) {
            size.width = Math.max(size.width + ICON_PANEL_EXTRA_WIDTH, hexWidth() + 2 * ICON_PADDING);
        }
        if (size.height <= availableHeight) return size;
        return new Dimension(size.width + getVerticalScrollBar().getPreferredSize().width, availableHeight);
    }

    @Override
    public boolean isValidateRoot() {
        // Expanding a branch changes the preferred size of the enclosing overlay.
        return false;
    }

    private static boolean roundsToZero(int count, int total) {
        return total == 0 || count * 2_000L < total;
    }

    private static String percentageLabel(String label, int count, int total) {
        return String.format(Locale.ROOT, "%s  %.1f%%", label, total == 0 ? 0.0 : count * 100.0 / total);
    }
}
