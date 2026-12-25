package com.openclient.mixin;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.DebugScreenOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Simple F3: a short, clean F3 screen instead of the wall of text. */
@Mixin(DebugScreenOverlay.class)
public abstract class DebugScreenMixin {
    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true, require = 0)
    private void oc$simple(GuiGraphicsExtractor g, CallbackInfo ci) {
        if (com.openclient.GameEvents.simpleF3(g)) ci.cancel();
    }
}
