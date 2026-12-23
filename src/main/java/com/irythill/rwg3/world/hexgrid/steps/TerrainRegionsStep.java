package com.irythill.rwg3.world.hexgrid.steps;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Queue;

import com.irythill.rwg3.world.hexgrid.Hex;
import com.irythill.rwg3.world.hexgrid.World;

public final class TerrainRegionsStep implements IGenerationStep {

    @Override
    public void apply(long seed, World continent) {
        List<Integer> land = new ArrayList<>();
        for (int cell = 0; cell < continent.height.length; cell++) {
            if (continent.height[cell] > World.SEA_LEVEL) land.add(cell);
        }
        // Rank once per world so the thresholds adapt to the seed's height distribution.
        land.sort(Comparator.comparingDouble((Integer cell) -> continent.height[cell]).thenComparingInt(cell -> cell));
        int plains = (int) Math.round(land.size() * .35);
        int hills = (int) Math.round(land.size() * .70);
        TerrainRegionKind[] terrain = new TerrainRegionKind[continent.height.length];
        for (int rank = 0; rank < land.size(); rank++) {
            terrain[land.get(rank)] = rank < plains ? TerrainRegionKind.PLAIN
                : rank < hills ? TerrainRegionKind.HILL : TerrainRegionKind.MOUNTAIN;
        }
        collectTerrainRegions(continent, terrain);
        writeTerrainRegionFields(continent);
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
