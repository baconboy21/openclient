package com.openclient.mixin;

import net.minecraft.client.gui.render.GuiRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Glass Everywhere: the blurry picture of the world is made right before the HUD is drawn. */
@Mixin(GuiRenderer.class)
public abstract class GuiRendererMixin {
    @Inject(method = "render", at = @At("HEAD"), require = 0)
    private void oc$glass(CallbackInfo ci) {
        try { com.openclient.Fx3D.beforeGui(); } catch (Throwable ignored) {}
    }
}
