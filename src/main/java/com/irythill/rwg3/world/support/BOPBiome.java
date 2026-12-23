package com.irythill.rwg3.world.support;

/** Supported Biomes O’ Plenty sources, keyed by their BOP API field names. */
public enum BOPBiome implements BopBiomeSource.Reference {

    BAMBOO_FOREST("bambooForest"),
    BAYOU("bayou"),
    BOG("bog"),
    BRUSHLAND("brushland"),
    CANYON("canyon"),
    CHAPARRAL("chaparral"),
    CHERRY_BLOSSOM_GROVE("cherryBlossomGrove"),
    CONIFEROUS_FOREST("coniferousForest"),
    DEAD_FOREST("deadForest"),
    DEAD_SWAMP("deadSwamp"),
    DECIDUOUS_FOREST("deciduousForest"),
    EUCALYPTUS_FOREST("eucalyptusForest"),
    FEN("fen"),
    FLOWER_FIELD("flowerField"),
    FUNGI_FOREST("fungiForest"),
    GARDEN("garden"),
    GROVE("grove"),
    HEATHLAND("heathland"),
    HIGHLAND("highland"),
    JADE_CLIFFS("jadeCliffs"),
    LAND_OF_LAKES_MARSH("landOfLakesMarsh"),
    LAVENDER_FIELDS("lavenderFields"),
    LUSH_DESERT("lushDesert"),
    LUSH_SWAMP("lushSwamp"),
    MANGROVE("mangrove"),
    MAPLE_WOODS("mapleWoods"),
    MEADOW("meadow"),
    MOUNTAIN("mountain"),
    OASIS("oasis"),
    OUTBACK("outback"),
    PRAIRIE("prairie"),
    QUAGMIRE("quagmire"),
    RAINFOREST("rainforest"),
    REDWOOD_FOREST("redwoodForest"),
    SACRED_SPRINGS("sacredSprings"),
    SEASONAL_FOREST("seasonalForest"),
    SHIELD("shield"),
    SHRUBLAND("shrubland"),
    SLUDGEPIT("sludgepit"),
    TEMPERATE_RAINFOREST("temperateRainforest"),
    TROPICAL_RAINFOREST("tropicalRainforest"),
    TROPICS("tropics"),
    WETLAND("wetland"),
    WOODLAND("woodland");

    private final String field;

    BOPBiome(String field) {
        this.field = field;
    }

    String field() {
        return field;
    }

    String label() {
        return "Biomes O’ Plenty (" + field + ")";
    }

    @Override
    public BopBiomeSource.Source resolve(BopBiomeSource support) {
        return support.resolve(this);
    }
}
