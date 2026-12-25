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

    @org.spongepowered.asm.mixin.injection.Inject(method = "setup", at = @At("HEAD"), require = 0)
    private void oc$start(org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) { oc$turned = false; }

    @ModifyArgs(method = "setup", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;setRotation(FF)V"), require = 0)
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
    @org.spongepowered.asm.mixin.injection.Inject(method = "setup", at = @At("TAIL"), require = 0)
    private void oc$film(net.minecraft.world.level.Level l, net.minecraft.world.entity.Entity e, boolean detached, boolean mirrored, float pt, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        double[] c = com.openclient.TikTok.camera(pt);
        if (c == null) return;
        setRotation((float) c[3], (float) c[4]);
        setPosition(c[0], c[1], c[2]);
    }
}
