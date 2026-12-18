package com.irythill.rwg3.mixin;

import net.minecraft.world.World;
import net.minecraft.world.storage.ISaveHandler;
import net.minecraft.world.storage.MapStorage;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.irythill.rwg3.world.terrain.DetachedFeatureWorld;

/** Keep the Forge map-storage cache exclusively for normal worlds. */
@Mixin(World.class)
public abstract class DetachedFeatureStorageMixin {

    @Inject(method = "getMapStorage", at = @At("HEAD"), cancellable = true, remap = false)
    private void rwg3$privateDetachedStorage(ISaveHandler handler, CallbackInfoReturnable<MapStorage> result) {
        if ((Object) this instanceof DetachedFeatureWorld) result.setReturnValue(new MapStorage(null));
    }
}
