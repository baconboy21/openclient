package com.openclient.mixin;

import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

/** Free Look: the camera turns, your character does not. */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @ModifyArgs(method = "setup", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;setRotation(FF)V"), require = 0)
    private void oc$freeLook(Args a) {
        float[] off = com.openclient.ViewMods.camOffset();
        if (off == null) return;
        boolean front = net.minecraft.client.Minecraft.getInstance().options.getCameraType() == net.minecraft.client.CameraType.THIRD_PERSON_FRONT;
        a.set(0, (Float) a.get(0) + off[0]);
        a.set(1, (Float) a.get(1) + (front ? -off[1] : off[1]));
    }
}
