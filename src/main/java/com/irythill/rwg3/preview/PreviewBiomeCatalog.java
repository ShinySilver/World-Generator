package com.irythill.rwg3.preview;

import java.awt.Dimension;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

import javax.swing.JScrollPane;
import javax.swing.JTree;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.TreePath;

final class PreviewBiomeCatalog extends JScrollPane {

    private static final int PANEL_WIDTH = 340;
    private int availableHeight;

    PreviewBiomeCatalog() {
        DefaultMutableTreeNode root = catalogTree();
        JTree tree = new JTree(root);
        tree.setRootVisible(false);
        tree.setShowsRootHandles(true);
        tree.setToggleClickCount(1);
        for (int i = 0; i < root.getChildCount(); i++) {
            var climate = (DefaultMutableTreeNode) root.getChildAt(i);
            for (int j = 0; j < climate.getChildCount(); j++) {
                var family = (DefaultMutableTreeNode) climate.getChildAt(j);
                tree.expandPath(new TreePath(family.getPath()));
            }
            tree.collapsePath(new TreePath(climate.getPath()));
        }
        setBorder(null);
        setViewportView(tree);
    }

    void fitInWindow(int windowHeight) {
        int windowChromeHeight = getParent().getPreferredSize().height - getPreferredSize().height;
        availableHeight = Math.max(0, windowHeight - windowChromeHeight);
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(PANEL_WIDTH, availableHeight);
    }

    static DefaultMutableTreeNode catalogTree() {
        InputStream resource = PreviewBiomeCatalog.class.getResourceAsStream("/rwg3-preview-biome-catalog.txt");
        if (resource == null) throw new IllegalStateException("Missing preview biome catalog resource");
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(resource, StandardCharsets.UTF_8))) {
            var root = new DefaultMutableTreeNode(reader.readLine());
            var parent = root;
            for (String line; (line = reader.readLine()) != null;) {
                int depth = 0;
                while (line.charAt(depth) == '\t') depth++;
                while (parent.getLevel() >= depth) parent = (DefaultMutableTreeNode) parent.getParent();
                var child = new DefaultMutableTreeNode(line.substring(depth));
                parent.add(child);
                parent = child;
            }
            return root;
        } catch (IOException exception) {
            throw new UncheckedIOException("Could not read the preview biome catalog", exception);
        }
    }
}
