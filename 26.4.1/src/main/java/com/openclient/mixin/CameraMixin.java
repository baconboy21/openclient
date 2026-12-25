package com.openclient.mixin;

import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

/** Free Look: the camera turns, your character does not. */
@Mixin(Camera.class)
public abstract class CameraMixin {
    private boolean oc$turned = false;

    @org.spongepowered.asm.mixin.injection.Inject(method = "alignWithEntity", at = @At("HEAD"), require = 0)
    private void oc$start(float pt, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) { oc$turned = false; }

    @ModifyArgs(method = "alignWithEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;setRotation(FF)V"), require = 0)
    private void oc$freeLook(Args a) {
        float[] off = com.openclient.ViewMods.camOffset();
        if (off == null || oc$turned) return;           // the front view turns the camera a second time, from here: do not add it twice
        oc$turned = true;
        a.set(0, (Float) a.get(0) + off[0]);
        a.set(1, (Float) a.get(1) + off[1]);
    }

    @org.spongepowered.asm.mixin.Shadow protected abstract void setRotation(float yaw, float pitch);
    @org.spongepowered.asm.mixin.Shadow protected abstract void setPosition(double x, double y, double z);

    /** TikTok Recorder: the camera flies by itself. */
    @org.spongepowered.asm.mixin.injection.Inject(method = "alignWithEntity", at = @At("TAIL"), require = 0)
    private void oc$film(float pt, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        double[] c = com.openclient.TikTok.camera(pt);
        if (c == null) return;
        setRotation((float) c[3], (float) c[4]);
        setPosition(c[0], c[1], c[2]);
    }

    // ---- how far you see (since 26.1 the camera works this out itself)
    @org.spongepowered.asm.mixin.Shadow private float fovModifier;
    @org.spongepowered.asm.mixin.Shadow private float oldFovModifier;

    /** FOV Changer: no zooming in and out when you sprint, have speed or draw a bow. */
    @org.spongepowered.asm.mixin.injection.Inject(method = "tickFov", at = @At("TAIL"), require = 0)
    private void oc$steadyFov(org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        com.openclient.Module m = com.openclient.Registry.fov;
        if (m != null && m.isOn() && m.getB("nodyn")) fovModifier = oldFovModifier = 1f;
    }

    /** Zoom: shrinks the field of view while the zoom key is held. */
    @org.spongepowered.asm.mixin.injection.Inject(method = {"calculateFov", "calculateHudFov"}, at = @At("RETURN"), cancellable = true)
    private void oc$zoom(float pt, org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Float> cir) {
        cir.setReturnValue(com.openclient.OpenClient.fov(cir.getReturnValue()));
    }
}
