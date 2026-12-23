package com.irythill.rwg3.world.decorations.recipes;

import static com.irythill.rwg3.world.decorations.features.PlantFeatures.pumpkin;
import static com.irythill.rwg3.world.decorations.features.TreeFeatures.*;

import java.util.Random;

import net.minecraft.init.Blocks;

import com.cardinalstar.cubicchunks.api.worldgen.DetachedGenerationRegion;
import com.irythill.rwg3.world.biome.BiomeCatalog.TreeMaterials;
import com.irythill.rwg3.world.biome.BiomeCatalog.Variant;
import com.irythill.rwg3.world.decorations.features.BirchFeature;
import com.irythill.rwg3.world.decorations.features.BlobFeature;
import com.irythill.rwg3.world.decorations.features.CactiFeature;
import com.irythill.rwg3.world.decorations.features.CactiFeature.Soil;
import com.irythill.rwg3.world.decorations.features.LogFeature;
import com.irythill.rwg3.world.decorations.features.PalmFeature;
import com.irythill.rwg3.world.decorations.features.SavannahFeature;
import com.irythill.rwg3.world.decorations.features.ShrubFeature;
import com.irythill.rwg3.world.decorations.features.SmallPineFeature;
import com.irythill.rwg3.world.decorations.features.StructuralFeature;

public enum PointDecorations {

    PALMS(0.38, 0.27, 0.22, 0, 0),
    SCRUB(0.08, 0.53, 0, 0, 0),
    WETLAND(0.44, 0.53, 0, 0.15, 0),
    TAIGA(0.56, 0.38, 0, 0.15, 0.04),
    GIANT_CONIFERS(0.68, 0.38, 0, 0.15, 0.04),
    TEMPERATE_WOODS(0.68, 0.27, 0, 0.15, 0.04),
    MEADOW(0.045, 0.18, 0, 0, 0.04),
    DEAD_WOODS(0.28, 0.18, 0, 0.15, 0),
    JUNGLE_GROVE(0.68, 0.27, 0, 0, 0),
    MANGROVE(0.5, 0.27, 0, 0, 0),
    FUNGI(0.5, 0.27, 0, 0, 0);

    public enum Channel {
        TREE,
        SHRUB,
        CACTUS,
        BOULDER,
        LOG,
        PUMPKIN
    }

    private static final StructuralFeature ACACIA = new SavannahFeature(1);
    private static final StructuralFeature BIG_ACACIA = new SavannahFeature(0);
    private static final StructuralFeature SHRUB = new ShrubFeature(2, 0, 0, true);
    private static final StructuralFeature CACTUS = new CactiFeature(Soil.SAND_ONLY);
    private static final PalmFeature PALM = new PalmFeature();
    private static final BlobFeature ROCK = new BlobFeature(Blocks.cobblestone);
    private static final StructuralFeature BIRCH = new BirchFeature(4, 6);
    private static final StructuralFeature PINE = new SmallPineFeature(5, 6);
    private static final StructuralFeature FALLEN_LOG = new LogFeature(0, 4, false);
    private static final StructuralFeature PINE_LOG = new LogFeature(1, 5, false);

    private final double trees;
    private final double shrubs;
    private final double cacti;
    private final double logs;
    private final double pumpkins;

    PointDecorations(double trees, double shrubs, double cacti, double logs, double pumpkins) {
        this.trees = trees;
        this.shrubs = shrubs;
        this.cacti = cacti;
        this.logs = logs;
        this.pumpkins = pumpkins;
    }

    public double density(Channel channel) {
        return switch (channel) {
            case TREE -> trees;
            case SHRUB -> shrubs;
            case CACTUS -> cacti;
            case BOULDER -> .09;
            case LOG -> logs;
            case PUMPKIN -> pumpkins;
        };
    }

    public boolean generate(Channel channel, DetachedGenerationRegion region, Random random, int x, int y, int z,
        Variant variant) {
        return switch (channel) {
            case TREE -> tree(region, random, x, y, z, variant.treeMaterials());
            case SHRUB -> SHRUB.generate(region, random, x, y, z);
            case CACTUS -> CACTUS.generate(region, random, x, y, z);
            case BOULDER -> ROCK.generate(region, random, x, y, z, variant);
            case LOG -> (this == TAIGA || this == GIANT_CONIFERS ? PINE_LOG : FALLEN_LOG)
                .generate(region, random, x, y, z);
            case PUMPKIN -> pumpkin(region, random, x, y, z);
        };
    }

    private boolean tree(DetachedGenerationRegion region, Random random, int x, int y, int z, TreeMaterials materials) {
        return switch (this) {
            case PALMS -> materials == null ? PALM.generate(region, random, x, y, z)
                : PALM.generate(
                    region,
                    random,
                    x,
                    y,
                    z,
                    materials.trunk().block,
                    materials.trunk().metadata,
                    materials.leaves().block,
                    materials.leaves().metadata);
            case SCRUB -> (random.nextInt(5) == 0 ? BIG_ACACIA : ACACIA).generate(region, random, x, y, z);
            case TAIGA -> PINE.generate(region, random, x, y, z);
            case GIANT_CONIFERS -> conifer(region, random, x, y, z, 17 + random.nextInt(10), materials);
            case TEMPERATE_WOODS -> materials == null && random.nextInt(4) == 0
                ? BIRCH.generate(region, random, x, y, z)
                : canopy(region, random, x, y, z, 7 + random.nextInt(7), 3, 0, materials);
            case MEADOW -> canopy(region, random, x, y, z, 4 + random.nextInt(3), 2, 0);
            case DEAD_WOODS -> deadTree(region, random, x, y, z);
            case JUNGLE_GROVE -> canopy(region, random, x, y, z, 9 + random.nextInt(8), 3, 3, materials);
            case MANGROVE -> mangrove(region, random, x, y, z, materials);
            case FUNGI -> random.nextBoolean() ? mushroom(region, random, x, y, z)
                : canopy(region, random, x, y, z, 5 + random.nextInt(4), 3, 3, materials);
            case WETLAND -> canopy(region, random, x, y, z, 5 + random.nextInt(4), 3, 0, materials);
        };
    }

}
