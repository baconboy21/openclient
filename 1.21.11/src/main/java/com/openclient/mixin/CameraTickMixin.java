package com.openclient.mixin;

import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Smooth Sneak, the 1.8.9 way: crouching only lowers your eyes a little (like 1.8.9, not the big 1.21 drop),
 * and the camera glides there at the speed you pick.
 */
@Mixin(Camera.class)
public abstract class CameraTickMixin {
    @Redirect(method = "tick()V", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getEyeHeight()F"))
    private float oc$eye(Entity e) {
        return com.openclient.VisualMods.sneakEye(e);
    }

    @ModifyConstant(method = "tick()V", constant = @Constant(floatValue = 0.5F))
    private float oc$sneak(float normal) {
        return com.openclient.VisualMods.sneakStep(normal);
    }
}
