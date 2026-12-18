package com.irythill.rwg3.mixin;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.I18n;
import net.minecraft.world.World;
import net.minecraft.world.WorldType;
import net.minecraft.world.biome.BiomeGenBase;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.chaosthedude.naturescompass.sorting.CategoryName;
import com.chaosthedude.naturescompass.sorting.ISortingCategory;
import com.chaosthedude.naturescompass.util.BiomeUtils;
import com.irythill.rwg3.world.RwgCubicWorldType;
import com.irythill.rwg3.world.biome.BiomeCatalog;

@Pseudo
@Mixin(targets = "com.chaosthedude.naturescompass.sorting.CategoryTags", remap = false)
public abstract class NaturesCompassSortMixin {

    /** Nature's Compass menu helpers, loaded only by its client mixins. */
    public static final class CompassClimate implements ISortingCategory {

        public static boolean isRwgDimension(World world) {
            if (world == null) return false;
            WorldType type = world.getWorldInfo()
                .getTerrainType();
            return type instanceof RwgCubicWorldType && ((RwgCubicWorldType) type).hasCubicGeneratorForWorld(world);
        }

        public static List<BiomeGenBase> rwgBiomes(List<BiomeGenBase> biomes) {
            return biomes.stream()
                .filter(
                    biome -> !BiomeCatalog.climatesFor(biome)
                        .isEmpty())
                .collect(Collectors.toList());
        }

        public static String label(BiomeGenBase biome) {
            Set<BiomeCatalog.Climate> climates = BiomeCatalog.climatesFor(biome);
            if (climates.isEmpty()) return "";
            String names = "";
            for (BiomeCatalog.Climate climate : BiomeCatalog.Climate.DISPLAY_ORDER) {
                if (!climates.contains(climate)) continue;
                String name = I18n.format(
                    "rwg3.compass.climate." + climate.name()
                        .toLowerCase(Locale.ROOT));
                names = names.isEmpty() ? name : I18n.format("rwg3.compass.climate.join", names, name);
            }
            return I18n
                .format(climates.size() == 1 ? "rwg3.compass.climate.single" : "rwg3.compass.climate.multiple", names);
        }

        @Override
        public int compare(BiomeGenBase first, BiomeGenBase second) {
            int comparison = getValue(first).compareToIgnoreCase(getValue(second));
            return comparison != 0 ? comparison
                : BiomeUtils.getBiomeName(first)
                    .compareToIgnoreCase(BiomeUtils.getBiomeName(second));
        }

        @Override
        public String getValue(BiomeGenBase biome) {
            return label(biome);
        }

        @Override
        public ISortingCategory next() {
            return new CategoryName();
        }

        @Override
        public String getLocalizedName() {
            return I18n.format("string.naturescompass.climate");
        }
    }

    @Inject(method = "next", at = @At("RETURN"), cancellable = true, require = 1)
    private void rwg3$nextCategory(CallbackInfoReturnable<ISortingCategory> cir) {
        if (CompassClimate.isRwgDimension(Minecraft.getMinecraft().theWorld)) cir.setReturnValue(new CompassClimate());
    }
}
