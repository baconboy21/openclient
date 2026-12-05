package com.openclient.mixin;

import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.debug.DebugRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Show Hitboxes (white box around real players) and Block Outline (your own outline). */
@Mixin(DebugRenderer.class)
public abstract class DebugRendererMixin {
    @Inject(method = "emitGizmos(Lnet/minecraft/client/renderer/culling/Frustum;DDDF)V", at = @At("TAIL"))
    private void oc$boxes(Frustum f, double x, double y, double z, float pt, CallbackInfo ci) {
        try { com.openclient.VisualMods.hitboxes(f, pt); } catch (Throwable ignored) {}
        try { com.openclient.VisualMods.outline(pt); } catch (Throwable ignored) {}
    }
}
