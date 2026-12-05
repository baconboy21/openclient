package com.openclient.mixin;

import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Block Outline: when it is on, our outline is drawn instead of Minecraft's black one. */
@Mixin(GameRenderer.class)
public abstract class GameRendererOutlineMixin {
    @Inject(method = "shouldRenderBlockOutline()Z", at = @At("HEAD"), cancellable = true)
    private void oc$outline(CallbackInfoReturnable<Boolean> cir) {
        if (com.openclient.VisualMods.ownOutline()) cir.setReturnValue(false);
    }
}
