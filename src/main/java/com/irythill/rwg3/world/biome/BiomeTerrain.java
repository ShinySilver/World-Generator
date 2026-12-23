package com.irythill.rwg3.world.biome;

import com.irythill.rwg3.utils.PeriodicNoise;

/** Local RWG2 terrain shapes expressed relative to RWG3's already-eroded base. */
public final class BiomeTerrain {

    @FunctionalInterface
    public interface Relief {

        double relief(PeriodicNoise noise, double x, double z, double border);
    }

    interface NamedRelief extends Relief {

        String label();
    }

    private static final class ConfiguredRelief implements NamedRelief {

        private final String label;
        private final Relief terrain;

        private ConfiguredRelief(String label, Relief terrain) {
            this.label = label;
            this.terrain = terrain;
        }

        @Override
        public String label() {
            return label;
        }

        @Override
        public double relief(PeriodicNoise noise, double x, double z, double border) {
            return terrain.relief(noise, x, z, border);
        }
    }

    enum Preset implements NamedRelief {

        DESERT_PLAINS("Desert Plains", BiomeTerrain::desertPlains),
        ACACIA_PLAINS("Acacia Plains", desertPlainsShape(2.25, 0.35)),
        DRY_MOUNTAIN("Dry Mountain", BiomeTerrain::dryMountain),
        DUNES("Dunes", BiomeTerrain::dunes),
        OASIS_DUNES("Oasis Dunes", (noise, x, z, border) -> 1.15 * dunes(noise, x, z, border)),
        FLAT_LAKES("Flat Lakes", BiomeTerrain::flatLakes),
        ACACIA_MOUNTAINS("Acacia Mountains", BiomeTerrain::acaciaMountains),
        DRY_ACACIA_MOUNTAINS("Dry Acacia Mountains", hills(230, 120, 0, 260, 0, 2.5, 2)),
        HIGHLAND("Highland", BiomeTerrain::highland),
        MARSH("Marsh", BiomeTerrain::marsh),
        MESA("Mesa", BiomeTerrain::mesa),
        LUSH_RED_MESA_CANYON("Lush Red Mesa Canyon", BiomeTerrain::lushRedMesaCanyon),
        MESA_PLAINS("Mesa Plains", BiomeTerrain::mesaPlains),
        MOUNTAIN("Mountain", BiomeTerrain::mountain),
        MOUNTAIN_SPIKES("Mountain Spikes", BiomeTerrain::mountainSpikes),
        SWAMP_RIVER("Swamp River", BiomeTerrain::swampRiver),
        DESERT_MOUNTAINS("Desert Mountains", hills(230, 120, 0, 260, 0, 2.5, 2.5)),
        OASIS_MOUNTAINS("Oasis Mountains", hills(230, 120, 20, 60, -5, 2.5, 2.5)),
        HIGHLAND_ISLAND("Highland Island",
            (noise, x, z, border) -> Math.max(0, highlandRelief(noise, x, z, 6, 120, 200, 1)));

        private final String label;
        private final Relief terrain;

        Preset(String label, Relief terrain) {
            this.label = label;
            this.terrain = terrain;
        }

        @Override
        public String label() {
            return label;
        }

        @Override
        public double relief(PeriodicNoise noise, double x, double z, double border) {
            return terrain.relief(noise, x, z, border);
        }
    }

    static NamedRelief hills(double width, double strength, double lakeDepth) {
        return hills(width, strength, lakeDepth, 260, 0);
    }

    static NamedRelief hills(double width, double strength, double lakeDepth, double lakeWidth, double levelOffset) {
        return hills(width, strength, lakeDepth, lakeWidth, levelOffset, 1, 1);
    }

    static NamedRelief hills(double width, double strength, double lakeDepth, double lakeWidth, double levelOffset,
        double wavelengthScale, double reliefScale) {
        return new ConfiguredRelief("Hills", (noise, x, z, border) -> {
            double mound = mound(noise.gradient(x, z, width * wavelengthScale) * strength);
            double fine = 8 * noise.gradient(x, z, 30 * wavelengthScale) + noise.gradient(x, z, 8 * wavelengthScale);
            return reliefScale * (levelOffset + noise.gradient(x, z, 20 * wavelengthScale) * 2
                + noise.gradient(x, z, 7 * wavelengthScale) * .8
                + mound
                + fine * Math.min(2.5, (mound + 10) / 20)
                + noise.cellular(x, z, 30 * wavelengthScale) * (5 + Math.min(20, mound * .7))
                - square(noise.gradient(x, z, lakeWidth * wavelengthScale) * lakeDepth) / 25);
        });
    }

    static NamedRelief grassland(double hillHeight, double hillWidth, double detail, double detailWidth,
        double lakeDepth, double lakeWidth, boolean cellular) {
        return new ConfiguredRelief("Grassland", (noise, x, z, border) -> {
            double height = noise.gradient(x, z, detailWidth) * detail + noise.gradient(x, z, 20) * 2;
            double hill = square(noise.gradient(x, z, hillWidth) * hillHeight) / 40;
            hill += noise.gradient(x, z, 30) * 8 * Math.min(3.75, hill / 20);
            double lake = square(noise.gradient(x, z, lakeWidth) * lakeDepth) / 25;
            if (cellular) {
                hill += noise.cellular(x, z, 25) * 12 * Math.min(3.75, hill / 20);
                height += noise.gradient(x, z, 12) * 3 + noise.gradient(x, z, 5) * 1.5;
                lake = Math.max(8, lake);
            }
            return height + hill - lake;
        });
    }

    private static double acaciaMountains(PeriodicNoise noise, double x, double z, double border) {
        double wavelengthScale = 2.5;
        double hill = mound(noise.gradient(x, z, 230 * wavelengthScale) * 120);
        double detail = (noise.gradient(x, z, 30 * wavelengthScale) * 8 + noise.gradient(x, z, 8 * wavelengthScale))
            * Math.min(2.5, hill / 20);
        return 2 * (noise.gradient(x, z, 100 * wavelengthScale) * 7 + noise.gradient(x, z, 20 * wavelengthScale) * 2
            + hill
            + detail
            + noise.cellular(x, z, 30 * wavelengthScale) * hill * .3
            - square(noise.gradient(x, z, 260 * wavelengthScale) * 38) / 25);
    }

    static NamedRelief duneValley(double width) {
        return new ConfiguredRelief("Dune Valley", (noise, x, z, border) -> {
            double dune = Math.max(1, (noise.gradient(x, z, width) + .25) * 65);
            return dune * (1 + 2 * noise.cellular(x, z, 50)) + noise.gradient(x, z, 40) * 8
                + noise.gradient(x, z, 14) * 2;
        });
    }

    static double dunes(PeriodicNoise noise, double x, double z, double border) {
        double strength = Math.max(.2, (noise.gradient(x, z, 160) + .38) * 35);
        double dune = strength - Math.abs(noise.gradient(x, z, 60)) * strength * 2;
        dune = square(dune) / 50 + strength;
        if (dune < 10) {
            double detail = (dune - 10) / 2;
            dune += detail * (noise.cellular(x, z, 25) + noise.gradient(x, z, 30) + noise.gradient(x, z, 14) * .5);
        }
        return dune;
    }

    static NamedRelief canyon(double cliffStrength) {
        return new ConfiguredRelief("Canyon", (noise, x, z, border) -> {
            double height = 17 + clamp(noise.gradient(x, z, 100) * 50, -7.4, 7.4);
            double detail = noise.gradient(x, z, 12) * .5;
            height += detail * Math.min(7, height);
            return height + cliffStrength * (shelf(height, border, detail, 5) + shelf(height, border, detail, 12.5)
                + shelf(height, border, detail, 18));
        });
    }

    private static final Relief DESERT_PLAINS = desertPlainsShape(2.5, 0.4);

    private static Relief desertPlainsShape(double wavelengthScale, double reliefScale) {
        return hills(230, 120, 0, 260, 0, wavelengthScale, reliefScale);
    }

    static double desertPlains(PeriodicNoise noise, double x, double z, double border) {
        return DESERT_PLAINS.relief(noise, x, z, border);
    }

    static double mesaPlains(PeriodicNoise noise, double x, double z, double border) {
        double plains = desertPlains(noise, x, z, border);
        // Warp the jittered centers and their outlines so the mesas have irregular footprints.
        double warpedX = x + 170 * noise.gradient(x, z, 310) + 35 * noise.gradient(x, z, 92);
        double warpedZ = z + 170 * noise.gradient(x + 190, z + 470, 340) + 35 * noise.gradient(x - 125, z + 80, 105);
        double distance = noise.cellular(warpedX, warpedZ, 510) + .09 * noise.gradient(x, z, 190)
            + .025 * noise.gradient(x, z, 42);
        double skirt = PeriodicNoise.fade(clamp((.24 - distance) / .12, 0, 1));
        double ledge = PeriodicNoise.fade(clamp((.165 - distance) / .045, 0, 1));
        double bluff = PeriodicNoise.fade(clamp((.115 - distance) / .025, 0, 1));
        double capHeight = 32 + mesaCapNoise(noise, x, z);
        return plains + 8 * skirt + 10 * ledge + capHeight * bluff;
    }

    private static double mesaCapNoise(PeriodicNoise noise, double x, double z) {
        return 22 * noise.gradient(x, z, 280) + 4 * noise.gradient(x, z, 48);
    }

    static double mesa(PeriodicNoise noise, double x, double z, double border) {
        return mesa(noise, x, z, border, 130, 1);
    }

    private static double mesa(PeriodicNoise noise, double x, double z, double border, double wavelength,
        double reliefScale) {
        double height = square(noise.gradient(x, z, wavelength) * 50) / 40;
        double detail = noise.gradient(x, z, 12);
        height = Math.max(.1, height + detail * clamp((height - 2) / 2, 0, 5.5));
        double ledges = clamp(height - 1, 0, 4.5) * 3;
        if (border > .95 + detail * .09) ledges += clamp(height - 5.5, 0, .5) * 35;
        double foothills = height < 7 ? (5 - height) * (noise.gradient(x, z, 70) * .4 + noise.gradient(x, z, 20) * .3)
            : 0;
        return (height + ledges) * reliefScale + foothills - square(noise.gradient(x, z, 80) * 25) / 25;
    }

    private static double lushRedMesaCanyon(PeriodicNoise noise, double x, double z, double border) {
        // Round the cap outline in X/Z while retaining the mesa's steep vertical profile.
        double rimX = x + 5 * noise.gradient(x, z, 46);
        double rimZ = z + 5 * noise.gradient(x + 97, z - 73, 46);
        double formation = canyonMesaFormation(noise, rimX, rimZ);
        double cap = PeriodicNoise.fade(clamp((formation - 5.5) / 0.5, 0, 1));
        double capHeight = 111 + mesaCapNoise(noise, x, z);
        double relief = mesa(noise, rimX, rimZ, border, 325, 3);
        // Favor broad gaps over narrow seams between adjacent cliffs.
        double nearbyFormation = Math.max(
            Math.max(canyonMesaFormation(noise, rimX - 40, rimZ), canyonMesaFormation(noise, rimX + 40, rimZ)),
            Math.max(canyonMesaFormation(noise, rimX, rimZ - 40), canyonMesaFormation(noise, rimX, rimZ + 40)));
        if (formation < 0.8 && nearbyFormation < 2) {
            double basin = PeriodicNoise.fade(1 - formation / 0.8) * PeriodicNoise.fade(1 - nearbyFormation / 2);
            relief -= 12 * basin;
        }
        return relief + (capHeight - relief) * cap;
    }

    private static double canyonMesaFormation(PeriodicNoise noise, double x, double z) {
        return square(noise.gradient(x, z, 325) * 50) / 40;
    }

    static double marsh(PeriodicNoise noise, double x, double z, double border) {
        double height = noise.gradient(x, z, 130) * 30 + noise.gradient(x, z, 12) * 2
            + noise.gradient(x, z, 18) * 4
            - 4;
        return height > 0 ? height : noise.gradient(x, z, 20) + noise.gradient(x, z, 5);
    }

    static double highland(PeriodicNoise noise, double x, double z, double border) {
        return highlandRelief(noise, x, z, 0, 140, 200, 1);
    }

    static NamedRelief highland(double start, double amplitude, double width, double flatDetail) {
        return new ConfiguredRelief(
            "Highland",
            (noise, x, z, border) -> highlandRelief(noise, x, z, start, amplitude, width, flatDetail));
    }

    private static double highlandRelief(PeriodicNoise noise, double x, double z, double start, double amplitude,
        double width, double flatDetail) {
        double height = noise.gradient(x, z, width) * amplitude;
        if (height < start) height = start + (height - start) / 4.5;
        if (height > 0) height += noise.cellular(x, z, 70) * Math.min(15, height * 1.5);
        double detail = flatDetail + (1 - flatDetail) * clamp((height - start) / 15, 0, 1);
        return height
            + detail * (noise.gradient(x, z, 20) * 5 + noise.gradient(x, z, 12) * 3 + noise.gradient(x, z, 5) * 1.5);
    }

    static double flatLakes(PeriodicNoise noise, double x, double z, double border) {
        double height = Math.min(3, noise.gradient(x, z, 300) * 40);
        height += noise.gradient(x, z, 50) * (12 - height) * .4;
        return height + noise.gradient(x, z, 15) * (12 - height) * .15;
    }

    static double mountainSpikes(PeriodicNoise noise, double x, double z, double border) {
        double ridge = 12 + noise.gradient(x, z, 300) * 6;
        double height = Math.min(155, 1.5 * square(noise.cellular(x, z, 200) * ridge));
        if (height > 2) {
            double detail = clamp((height - 2) / 2, 0, 8);
            height += (noise.gradient(x, z, 30) + noise.gradient(x, z, 50) * .5) * detail;
            if (height > 35) height += noise.cellular(x, z, 25) * Math.min(30, (height - 35) / 1.5);
        }
        return height + ridge * 2 + noise.gradient(x, z, 18) * 3 + noise.gradient(x, z, 8) * 2;
    }

    static double dryMountain(PeriodicNoise noise, double x, double z, double border) {
        double height = mountainMass(noise, x, z, Math.min(150, square(noise.gradient(x, z, 300) * 135) / 32));
        return height + noise.gradient(x, z, 28) * 4 + noise.gradient(x, z, 18) * 2 + noise.gradient(x, z, 8) * 2;
    }

    static double mountain(PeriodicNoise noise, double x, double z, double border) {
        double height = Math.min(150, square(noise.gradient(x, z, 300) * 135) / 32);
        if (height < 10) height += noise.gradient(x, z, 14) * (10 - height) * .2;
        return mountainDetail(noise, x, z, mountainMass(noise, x, z, height));
    }

    private static double mountainDetail(PeriodicNoise noise, double x, double z, double height) {
        if (height > 2) {
            double detail = Math.min(4, (height - 2) / 2);
            height += (noise.gradient(x, z, 28) + (noise.gradient(x, z, 18) + noise.gradient(x, z, 8)) * .5) * detail;
        }
        return height;
    }

    static NamedRelief swampMountain(double amplitude, double width) {
        return new ConfiguredRelief("Swamp Mountain", (noise, x, z, border) -> {
            double height = Math.min(150, square(noise.gradient(x, z, width) * amplitude) / 32);
            if (height < 14) height += noise.gradient(x, z, 25) * (14 - height) * .8;
            if (height < 6) height = 6 - (6 - height) * .07 + noise.gradient(x, z, 20) + noise.gradient(x, z, 5);
            return mountainDetail(noise, x, z, mountainMass(noise, x, z, height));
        });
    }

    static double swampRiver(PeriodicNoise noise, double x, double z, double border) {
        double height = Math.max(1, square(noise.gradient(x, z, 180) * 40) / 35);
        if (height < 4) height += (noise.gradient(x, z, 50) + noise.gradient(x, z, 15)) * (4 - height);
        return height;
    }

    private static double mountainMass(PeriodicNoise noise, double x, double z, double height) {
        if (height > 10) {
            double detail = Math.min(8, (height - 10) / 2);
            height += (noise.gradient(x, z, 35) + noise.gradient(x, z, 60) * .5) * detail;
            if (height > 35) height += noise.cellular(x, z, 25) * Math.min(30, (height - 35) / 1.5);
        }
        return height;
    }

    private static double shelf(double height, double border, double detail, double start) {
        return border > .6 + start * .015 + detail * .2 ? clamp(height - start, 0, .5) : 0;
    }

    private static double mound(double value) {
        double mound = square(value) / 35;
        return mound > 70 ? 70 + (mound - 70) / 2.5 : mound;
    }

    private static double square(double value) {
        return value * value;
    }

    private static double clamp(double value, double minimum, double maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }
}
