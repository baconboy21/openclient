package com.openclient.mixin;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Loading Screen: ours instead of Minecraft's. */
@Mixin(Screen.class)
public abstract class ScreenMixin {
    @Inject(method = "extractRenderStateWithTooltipAndSubtitles", at = @At("HEAD"), cancellable = true, require = 0)
    private void oc$loading(GuiGraphicsExtractor g, CallbackInfo ci) {
        if (com.openclient.Loading.draw((Screen) (Object) this, g, g.mouseX(), g.mouseY())) ci.cancel();
    }

    @Inject(method = "extractRenderStateWithTooltipAndSubtitles", at = @At("TAIL"), require = 0)
    private void oc$fade(GuiGraphicsExtractor g, CallbackInfo ci) {
        com.openclient.Fx3D.afterScreen((Screen) (Object) this, g);
    }
}
