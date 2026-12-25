package com.openclient.mixin;

import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** FPS Boost: things that are too far away to matter are not drawn. */
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherMixin {
    @Inject(method = "shouldRender(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/culling/Frustum;DDDF)Z", at = @At("HEAD"), cancellable = true, require = 0)
    private void oc$far(Entity e, Frustum f, double x, double y, double z, float pt, CallbackInfoReturnable<Boolean> cir) {
        try { if (com.openclient.Fx3D.hides(e) || com.openclient.FpsBoost.hide(e, x, y, z)) cir.setReturnValue(false); } catch (Throwable ignored) {}
    }
}
