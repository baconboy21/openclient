package com.openclient.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** FPS Boost settings: no rain, no drops on the ground either. */
@Mixin(net.minecraft.client.multiplayer.ClientLevel.class)
public abstract class RainDropsMixin {
    @Inject(method = "tickWeatherEffects", at = @At("HEAD"), cancellable = true, require = 0)
    private void oc$drops(CallbackInfo ci) { if (!com.openclient.FpsMore.rain) ci.cancel(); }
}
