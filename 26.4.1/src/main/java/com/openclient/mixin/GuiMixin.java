package com.openclient.mixin;

import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** TikTok Recorder: no HUD, chat or name tags while you film. */
@Mixin(Hud.class)
public abstract class GuiMixin {
    /** FPS Boost settings: no item name above the hotbar. */
    @Inject(method = "extractSelectedItemName", at = @At("HEAD"), cancellable = true, require = 0)
    private void oc$heldName(net.minecraft.client.gui.GuiGraphicsExtractor g, CallbackInfo ci) { if (!com.openclient.FpsMore.heldName) ci.cancel(); }

    /** The slanted pause menu has no chat behind it. */
    @Inject(method = "extractChat", at = @At("HEAD"), cancellable = true, require = 0)
    private void oc$chat(net.minecraft.client.gui.GuiGraphicsExtractor g, CallbackInfo ci) {
        if (com.openclient.PauseScreen.hidesChat()) ci.cancel();
    }

    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true, require = 0)
    private void oc$film(net.minecraft.client.gui.GuiGraphicsExtractor g, CallbackInfo ci) {
        if (!com.openclient.TikTok.hides()) return;
        com.openclient.TikTok.only(g);
        ci.cancel();
    }
}
