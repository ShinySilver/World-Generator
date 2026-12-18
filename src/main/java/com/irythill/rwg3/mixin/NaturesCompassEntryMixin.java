package com.irythill.rwg3.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.world.biome.BiomeGenBase;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import com.chaosthedude.naturescompass.util.BiomeUtils;

@Pseudo
@Mixin(targets = "com.chaosthedude.naturescompass.gui.GuiListBiomesEntry", remap = false)
public abstract class NaturesCompassEntryMixin {

    @Redirect(
        method = { "drawEntry", "func_148279_a" },
        at = @At(
            value = "INVOKE",
            target = "Lcom/chaosthedude/naturescompass/util/BiomeUtils;getBiomeName(Lnet/minecraft/world/biome/BiomeGenBase;)Ljava/lang/String;"),
        require = 1)
    private String rwg3$showClimate(BiomeGenBase biome, int index, int x, int y, int width, int height,
        Tessellator tessellator, int mouseX, int mouseY, boolean selected) {
        String name = BiomeUtils.getBiomeName(biome);
        Minecraft minecraft = Minecraft.getMinecraft();
        if (!NaturesCompassSortMixin.CompassClimate.isRwgDimension(minecraft.theWorld)) return name;
        String climate = NaturesCompassSortMixin.CompassClimate.label(biome);
        if (climate.isEmpty()) return name;
        String suffix = " - " + climate;
        FontRenderer font = minecraft.fontRenderer;
        int available = Math.min(width - 2, minecraft.currentScreen.width - x - 2);
        if (font.getStringWidth(name + suffix) <= available) return name + suffix;

        String ellipsis = "...";
        int nameWidth = available - font.getStringWidth(ellipsis + suffix);
        if (nameWidth <= 0) return name;
        return font.trimStringToWidth(name, nameWidth) + ellipsis + suffix;
    }

    @Redirect(
        method = { "drawEntry", "func_148279_a" },
        at = @At(
            value = "INVOKE",
            target = "Lcom/chaosthedude/naturescompass/util/BiomeUtils;getBiomeClimate(Lnet/minecraft/world/biome/BiomeGenBase;)Ljava/lang/String;"),
        require = 1)
    private String rwg3$showClimateDetail(BiomeGenBase biome) {
        if (NaturesCompassSortMixin.CompassClimate.isRwgDimension(Minecraft.getMinecraft().theWorld))
            return NaturesCompassSortMixin.CompassClimate.label(biome);
        return BiomeUtils.getBiomeClimate(biome);
    }
}
