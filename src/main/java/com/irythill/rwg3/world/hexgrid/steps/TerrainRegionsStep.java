package com.irythill.rwg3.world.hexgrid.steps;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Queue;

import com.irythill.rwg3.world.hexgrid.Hex;
import com.irythill.rwg3.world.hexgrid.World;

public final class TerrainRegionsStep implements IGenerationStep {

    private static final double HILL_MINIMUM_HEIGHT = World.normalizedHeight(120.0);
    private static final double MOUNTAIN_MINIMUM_HEIGHT = World.normalizedHeight(300.0);
    private static final double PLAIN_MAXIMUM_HEIGHT = World.normalizedHeight(90.0);
    private static final double MOUNTAIN_MINIMUM_DROP = World.normalizedHeight(32.0) - World.normalizedHeight(0.0);
    private static final int OCEAN_CLEARANCE = 5;

    @Override
    public void apply(long seed, World continent) {
        TerrainRegionKind[] terrain = new TerrainRegionKind[continent.height.length];
        placeHillsAndPlains(continent, terrain);
        placeMountains(continent, terrain);
        // Land that no terrain seed could reach forms its own island regions.
        for (int cell = 0; cell < terrain.length; cell++) {
            if (terrain[cell] == null && continent.height[cell] > World.SEA_LEVEL) {
                terrain[cell] = TerrainRegionKind.ISLAND;
            }
        }
        collectTerrainRegions(continent, terrain);
        writeTerrainRegionFields(continent);
    }

    private static void placeHillsAndPlains(World state, TerrainRegionKind[] terrain) {
        int size = terrain.length;
        int[] oceanDistance = new int[size];
        Arrays.fill(oceanDistance, Integer.MAX_VALUE);
        Queue<Integer> frontier = new ArrayDeque<>();
        for (int i = 0; i < size; i++) {
            if (state.oceanic[i] || state.height[i] <= World.SEA_LEVEL) {
                oceanDistance[i] = 0;
                frontier.add(i);
            }
        }
        while (!frontier.isEmpty()) {
            int cell = frontier.remove();
            int nextDistance = oceanDistance[cell] + 1;
            for (int neighbor : state.index.neighbors[cell]) {
                if (neighbor != cell && nextDistance < oceanDistance[neighbor]) {
                    oceanDistance[neighbor] = nextDistance;
                    frontier.add(neighbor);
                }
            }
        }

        for (int i = 0; i < size; i++) {
            if (state.oceanic[i]) continue;
            if (state.height[i] > HILL_MINIMUM_HEIGHT) {
                terrain[i] = TerrainRegionKind.HILL;
            } else if (state.height[i] > World.SEA_LEVEL && state.height[i] <= PLAIN_MAXIMUM_HEIGHT
                && oceanDistance[i] >= OCEAN_CLEARANCE) {
                    terrain[i] = TerrainRegionKind.PLAIN;
                }
        }
        dilateHillsAndPlains(state, terrain);
    }

    private static void dilateHillsAndPlains(World state, TerrainRegionKind[] terrain) {
        TerrainRegionKind[] order = { TerrainRegionKind.PLAIN, TerrainRegionKind.HILL, TerrainRegionKind.PLAIN,
            TerrainRegionKind.HILL, TerrainRegionKind.PLAIN, TerrainRegionKind.HILL, TerrainRegionKind.PLAIN,
            TerrainRegionKind.PLAIN };
        Queue<Integer> claims = new ArrayDeque<>();
        boolean changed;
        do {
            changed = false;
            for (TerrainRegionKind kind : order) {
                for (int cell = 0; cell < terrain.length; cell++) {
                    if (terrain[cell] != null || state.height[cell] <= World.SEA_LEVEL) continue;
                    for (int neighbor : state.index.neighbors[cell]) {
                        if (terrain[neighbor] == kind) {
                            claims.add(cell);
                            break;
                        }
                    }
                }
                changed |= !claims.isEmpty();
                while (!claims.isEmpty()) terrain[claims.remove()] = kind;
            }
        } while (changed);
    }

    private static void placeMountains(World state, TerrainRegionKind[] terrain) {
        Queue<Integer> frontier = new ArrayDeque<>();
        for (int cell = 0; cell < terrain.length; cell++) {
            if (!state.oceanic[cell] && state.height[cell] > MOUNTAIN_MINIMUM_HEIGHT) {
                terrain[cell] = TerrainRegionKind.MOUNTAIN;
                frontier.add(cell);
            }
        }
        while (!frontier.isEmpty()) {
            int cell = frontier.remove();
            for (int neighbor : state.index.neighbors[cell]) {
                if (terrain[neighbor] == TerrainRegionKind.MOUNTAIN || state.oceanic[neighbor]
                    || state.height[neighbor] <= World.SEA_LEVEL
                    || state.height[cell] - state.height[neighbor] <= MOUNTAIN_MINIMUM_DROP) continue;
                terrain[neighbor] = TerrainRegionKind.MOUNTAIN;
                frontier.add(neighbor);
            }
        }
    }

    private static void collectTerrainRegions(World state, TerrainRegionKind[] terrain) {
        state.terrainRegionIds = new int[terrain.length];
        state.terrainRegionKinds = new ArrayList<>();
        Queue<Integer> frontier = new ArrayDeque<>();
        for (int start = 0; start < terrain.length; start++) {
            TerrainRegionKind kind = terrain[start];
            if (kind == null || state.terrainRegionIds[start] != 0) continue;
            state.terrainRegionKinds.add(kind);
            int id = state.terrainRegionKinds.size();
            state.terrainRegionIds[start] = id;
            frontier.add(start);
            while (!frontier.isEmpty()) {
                int cell = frontier.remove();
                for (int neighbor : state.index.neighbors[cell]) {
                    if (terrain[neighbor] != kind || state.terrainRegionIds[neighbor] != 0) continue;
                    state.terrainRegionIds[neighbor] = id;
                    frontier.add(neighbor);
                }
            }
        }
    }

    private static void writeTerrainRegionFields(World state) {
        for (int index = 0; index < state.index.coordinates.size(); index++) {
            Hex hex = state.grid.get(state.index.coordinates.get(index));
            hex.terrainRegionId = state.terrainRegionIds[index];
            hex.terrainRegionKind = hex.terrainRegionId > 0 ? state.terrainRegionKinds.get(hex.terrainRegionId - 1)
                : hex.height > World.SEA_LEVEL ? TerrainRegionKind.UNCLASSIFIED : null;
        }
    }

    public enum TerrainRegionKind {

        MOUNTAIN("Mountain"),
        HILL("Hill"),
        PLAIN("Plain"),
        ISLAND("Island"),
        UNCLASSIFIED("Unclassified terrain");

        public final String label;

        TerrainRegionKind(String label) {
            this.label = label;
        }
    }
}
