package com.openclient.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Fog Color (and Game Sky's color near the ground). */
@Mixin(net.minecraft.client.renderer.fog.FogRenderer.class)
public abstract class FogRendererMixin {
    @Inject(method = "computeFogColor", at = @At("RETURN"))
    private void oc$fog(CallbackInfoReturnable<org.joml.Vector4f> cir) {
        try { com.openclient.VisualMods.fog(cir.getReturnValue()); } catch (Throwable ignored) {}
    }
}
