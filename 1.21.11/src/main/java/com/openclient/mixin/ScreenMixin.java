package com.openclient.mixin;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Loading Screen: ours instead of Minecraft's. */
@Mixin(Screen.class)
public abstract class ScreenMixin {
    @Inject(method = "renderWithTooltipAndSubtitles", at = @At("HEAD"), cancellable = true, require = 0)
    private void oc$loading(GuiGraphics g, int mx, int my, float pt, CallbackInfo ci) {
        if (com.openclient.Loading.draw((Screen) (Object) this, g, mx, my)) ci.cancel();
    }

    @Inject(method = "renderWithTooltipAndSubtitles", at = @At("TAIL"), require = 0)
    private void oc$fade(GuiGraphics g, int mx, int my, float pt, CallbackInfo ci) {
        com.openclient.Fx3D.afterScreen((Screen) (Object) this, g);
    }
}
