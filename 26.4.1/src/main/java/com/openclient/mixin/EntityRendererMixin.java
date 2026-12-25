package com.openclient.mixin;

import net.minecraft.client.renderer.entity.EntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Photo Mode: hides the names above players. */
@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin {
    @Inject(method = "shouldShowName", at = @At("HEAD"), cancellable = true, require = 0)
    private void oc$hideTags(net.minecraft.world.entity.Entity e, double distance, CallbackInfoReturnable<Boolean> cir) {
        if (com.openclient.GameEvents.hideTags() || com.openclient.FpsBoost.hideName(e, distance)) cir.setReturnValue(false);
    }
}
