package com.openclient.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Every frame: Smooth Score times it and Auto-Tune turns the camera. */
@Mixin(Minecraft.class)
public abstract class FrameMixin {
    @Inject(method = "runTick", at = @At("HEAD"))
    private void oc$frameStart(boolean renderLevel, CallbackInfo ci) {
        try { com.openclient.SmoothScore.frame(); com.openclient.AutoTune.frame(); } catch (Throwable ignored) {}
    }
}
