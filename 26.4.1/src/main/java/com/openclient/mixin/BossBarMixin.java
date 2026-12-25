package com.openclient.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hide Boss Bar: no big text and bar at the top of the screen. */
@Mixin(net.minecraft.client.gui.components.BossHealthOverlay.class)
public abstract class BossBarMixin {
    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void oc$hide(CallbackInfo ci) { if (com.openclient.ViewMods.hideBossBar()) ci.cancel(); }
}
