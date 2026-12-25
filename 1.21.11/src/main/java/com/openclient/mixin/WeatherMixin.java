package com.openclient.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import com.openclient.FpsMore;

/** FPS Boost settings: no rain and snow on your screen. */
@Mixin(net.minecraft.client.renderer.WeatherEffectRenderer.class)
public abstract class WeatherMixin {
    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true, require = 0)
    private void oc$rain(CallbackInfo ci) { if (!FpsMore.rain) ci.cancel(); }

    @Inject(method = "tickRainParticles", at = @At("HEAD"), cancellable = true, require = 0)
    private void oc$drops(CallbackInfo ci) { if (!FpsMore.rain) ci.cancel(); }
}
