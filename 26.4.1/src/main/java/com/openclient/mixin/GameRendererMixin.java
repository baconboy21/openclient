package com.openclient.mixin;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The moments of a picture: it starts, the world is finished, the menus want their blur. */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Inject(method = "extract", at = @At("HEAD"), require = 0)
    private void oc$frame(DeltaTracker t, boolean advance, CallbackInfo ci) {
        com.openclient.gl.Gl.newFrame();
        com.openclient.Fx3D.frame(t.getGameTimeDeltaPartialTick(false));
    }

    /** Color Saturation and Motion Blur: our screen effect goes on the list. */
    @Inject(method = "update", at = @At("TAIL"), require = 0)
    private void oc$effect(DeltaTracker t, CallbackInfo ci) {
        net.minecraft.resources.Identifier e = com.openclient.LooksMods.effect();
        if (e != null) ((GameRenderer) (Object) this).getRequestedPostEffects().add(e);
    }

    /** The world is drawn, your hands are not: our own effects in the world. */
    @Inject(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;render3dHud(Lnet/minecraft/client/renderer/state/level/CameraRenderState;Lnet/minecraft/client/renderer/state/level/PlayerRenderState;Lnet/minecraft/client/renderer/state/OptionsRenderState;Z)V"), require = 0)
    private void oc$world(CallbackInfo ci) { com.openclient.Fx3D.world(); }

    /** Our glass menus make their own blurry picture (the sharp one stays). */
    @Inject(method = "processBlurEffect", at = @At("HEAD"), cancellable = true, require = 0)
    private void oc$blur(CallbackInfo ci) {
        if (com.openclient.Fx3D.blur()) ci.cancel();
    }
}
