package com.irythill.rwg3.mixin;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.chaosthedude.naturescompass.sorting.ISortingCategory;
import com.chaosthedude.naturescompass.util.BiomeUtils;

@Pseudo
@Mixin(targets = "com.chaosthedude.naturescompass.gui.GuiNaturesCompass", remap = false)
public abstract class NaturesCompassGuiMixin {

    @Shadow
    private World world;

    @Shadow
    private List<BiomeGenBase> allowedBiomes;

    @Shadow
    private List<BiomeGenBase> baseBiomeList;

    @Shadow
    private List<BiomeGenBase> biomesMatchingSearch;

    @Shadow
    private ISortingCategory sortingCategory;

    @Inject(method = "<init>", at = @At("RETURN"), require = 1)
    private void rwg3$initializeBiomeList(CallbackInfo ci) {
        if (!NaturesCompassSortMixin.CompassClimate.isRwgDimension(world)) return;
        allowedBiomes = NaturesCompassSortMixin.CompassClimate.rwgBiomes(allowedBiomes);
        baseBiomeList = allowedBiomes;
        biomesMatchingSearch = new ArrayList<>(allowedBiomes);
        sortingCategory = new NaturesCompassSortMixin.CompassClimate();
    }

    @Inject(
        method = "updateListState",
        at = @At(
            value = "INVOKE",
            target = "Lcom/chaosthedude/naturescompass/gui/GuiNaturesCompass;processSearchTerm()V"),
        require = 1)
    private void rwg3$filterUpdatedBiomes(CallbackInfo ci) {
        if (!NaturesCompassSortMixin.CompassClimate.isRwgDimension(world) || baseBiomeList == allowedBiomes) return;
        baseBiomeList = new ArrayList<>(baseBiomeList);
        baseBiomeList.retainAll(allowedBiomes);
    }

    @Redirect(
        method = "findMatchedBiomes",
        at = @At(
            value = "INVOKE",
            target = "Lcom/chaosthedude/naturescompass/util/BiomeUtils;getBiomeClimate(Lnet/minecraft/world/biome/BiomeGenBase;)Ljava/lang/String;"),
        require = 1)
    private String rwg3$searchClimate(BiomeGenBase biome) {
        return NaturesCompassSortMixin.CompassClimate.isRwgDimension(world)
            ? NaturesCompassSortMixin.CompassClimate.label(biome)
            : BiomeUtils.getBiomeClimate(biome);
    }

    @Redirect(
        method = "findMatchedBiomes",
        at = @At(
            value = "INVOKE",
            target = "Lcom/chaosthedude/naturescompass/util/BiomeUtils;getBiomeName(Lnet/minecraft/world/biome/BiomeGenBase;)Ljava/lang/String;"),
        require = 1)
    private String rwg3$searchName(BiomeGenBase biome) {
        String name = BiomeUtils.getBiomeName(biome);
        return NaturesCompassSortMixin.CompassClimate.isRwgDimension(world)
            ? name + " - " + NaturesCompassSortMixin.CompassClimate.label(biome)
            : name;
    }
}
