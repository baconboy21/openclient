package com.openclient.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import com.openclient.FpsMore;

/** FPS Boost settings: a dropped stack is drawn as one item. */
@Mixin(net.minecraft.client.renderer.entity.state.ItemClusterRenderState.class)
public abstract class ItemClusterMixin {
    @Shadow public int count;

    @Inject(method = "extractItemGroupRenderState", at = @At("TAIL"), require = 0)
    private void oc$one(CallbackInfo ci) { if (!FpsMore.itemStacks && count > 1) count = 1; }
}
