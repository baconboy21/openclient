package com.openclient.mixin;

import com.openclient.OpenClient;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Zoom: shrinks the field of view while the zoom key is held. */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Inject(method = "render", at = @At("HEAD"), require = 0)
    private void oc$frame(net.minecraft.client.DeltaTracker t, boolean level, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        com.openclient.Fx3D.frame(t.getGameTimeDeltaPartialTick(false));
    }

    /** Our glass menus make their own blurry picture (the sharp one stays). */
    @Inject(method = "processBlurEffect", at = @At("HEAD"), cancellable = true, require = 0)
    private void oc$blur(org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        if (com.openclient.Fx3D.blur()) ci.cancel();
    }

    @org.spongepowered.asm.mixin.Shadow private float fovModifier;
    @org.spongepowered.asm.mixin.Shadow private float oldFovModifier;

    /** FOV Changer: no zooming in and out when you sprint, have speed or draw a bow. */
    @Inject(method = "tickFov", at = @At("TAIL"), require = 0)
    private void oc$steadyFov(org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        com.openclient.Module m = com.openclient.Registry.fov;
        if (m != null && m.isOn() && m.getB("nodyn")) fovModifier = oldFovModifier = 1f;
    }

    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void oc$zoom(CallbackInfoReturnable<Float> cir) {
        cir.setReturnValue(OpenClient.fov(cir.getReturnValue()));
    }
}
