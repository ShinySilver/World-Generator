package com.irythill.rwg3.mixin;

import net.minecraft.client.entity.EntityPlayerSP;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(EntityPlayerSP.class)
public abstract class VerticalFlightMixin {

    @ModifyConstant(method = "onLivingUpdate", constant = @Constant(doubleValue = 0.15D), require = 2, allow = 2)
    private double rwg3$scaleVerticalFlightInput(double input) {
        EntityPlayerSP player = (EntityPlayerSP) (Object) this;
        return input * (player.capabilities.getFlySpeed() / 0.05F);
    }
}
