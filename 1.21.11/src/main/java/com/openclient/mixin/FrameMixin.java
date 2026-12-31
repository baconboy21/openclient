package com.openclient.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Every frame: Smooth Score times it, Auto-Tune turns the camera, Fresh Aim puts its marker behind the finished picture. */
@Mixin(Minecraft.class)
public abstract class FrameMixin {
    @Inject(method = "runTick", at = @At("HEAD"))
    private void oc$frameStart(boolean renderLevel, CallbackInfo ci) {
        try { com.openclient.SmoothScore.frame(); com.openclient.AutoTune.frame(); } catch (Throwable ignored) {}
    }

    /** The picture is finished and about to be shown. */
    @Inject(method = "runTick", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/Window;updateDisplay(Lcom/mojang/blaze3d/TracyFrameCapture;)V"), require = 0)
    private void oc$beforeShow(boolean renderLevel, CallbackInfo ci) { com.openclient.FreshAim.frameDrawn(); }

    /** Shown, and Windows was asked for new input. */
    @Inject(method = "runTick", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/Window;updateDisplay(Lcom/mojang/blaze3d/TracyFrameCapture;)V", shift = At.Shift.AFTER), require = 0)
    private void oc$afterShow(boolean renderLevel, CallbackInfo ci) { com.openclient.FreshAim.polled(); }
}
