package com.openclient.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Fog Color (and Game Sky's color near the ground). */
@Mixin(net.minecraft.client.renderer.fog.FogRenderer.class)
public abstract class FogRendererMixin {
    @org.spongepowered.asm.mixin.injection.ModifyVariable(method = "getBuffer", at = @At("HEAD"), argsOnly = true, require = 0)
    private net.minecraft.client.renderer.fog.FogRenderer.FogMode oc$noFog(net.minecraft.client.renderer.fog.FogRenderer.FogMode m) {
        return com.openclient.FpsMore.noFog ? net.minecraft.client.renderer.fog.FogRenderer.FogMode.NONE : m;
    }

    @Inject(method = "computeFogColor", at = @At("TAIL"))
    private void oc$fog(net.minecraft.client.Camera cam, float pt, net.minecraft.client.multiplayer.ClientLevel lv, int far, float dark, org.joml.Vector4f out, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        try { com.openclient.VisualMods.fog(out); } catch (Throwable ignored) {}
    }
}
