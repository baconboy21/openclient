package com.openclient.mixin;

import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** With Minecraft's "Improved Transparency" on, our glowing parts are drawn right after its see-through things. */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
    @Inject(method = "executeOutline", at = @At("HEAD"), require = 0)
    private void oc$glows(CallbackInfo ci) { com.openclient.gl.GlFeature.afterOit(); }
}
