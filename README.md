# Unnamed World Generator

This is a Minecraft 1.7.10/GTNH world generator in development.

## Continent generation preview

Run `./gradlew runPreview` and select these stages in order.

1. **Plates** places tectonic plate seeds on a jittered grid with 20 world units between seed positions.
2. **Continent seeds** picks 25 distinct plates using the existing jittered 5 × 5 grid.
3. **Continent growth to 60%** flood-fills across shared plate borders from all seeds until roughly 60% of the plates are continental.
4. **Merge continents across broad borders** checks each continent for the neighbor with the most distinct plates touching it. It joins them when that neighbor has at least four touching plates. Any oceanic plate that touches both continents and is surrounded entirely by their plates becomes part of the merged continent. The scan then restarts to account for the new borders.
5. **Ocean between continents** submerges both sides of each border between different continents in one pass.
6. **Submerge coastal plates with over 85% land contact** turns a continental plate into ocean if it touches an oceanic plate and more than 85% of its boundary edges touch continental plates. This pass evaluates every plate against the same snapshot.
7. **Merged plates** shows the subsequent tectonic plate merge.
