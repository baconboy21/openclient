package com.openclient.mixin;

import net.minecraft.client.gui.Gui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** TikTok Recorder: no HUD, chat or name tags while you film. */
@Mixin(Gui.class)
public abstract class GuiMixin {
    /** FPS Boost settings: no item name above the hotbar. */
    @Inject(method = "renderSelectedItemName", at = @At("HEAD"), cancellable = true, require = 0)
    private void oc$heldName(net.minecraft.client.gui.GuiGraphics g, CallbackInfo ci) { if (!com.openclient.FpsMore.heldName) ci.cancel(); }

    /** The slanted pause menu has no chat behind it. */
    @Inject(method = "renderChat", at = @At("HEAD"), cancellable = true, require = 0)
    private void oc$chat(net.minecraft.client.gui.GuiGraphics g, net.minecraft.client.DeltaTracker t, CallbackInfo ci) {
        if (com.openclient.PauseScreen.hidesChat()) ci.cancel();
    }

    @Inject(method = "render", at = @At("HEAD"), cancellable = true, require = 0)
    private void oc$film(net.minecraft.client.gui.GuiGraphics g, net.minecraft.client.DeltaTracker t, CallbackInfo ci) {
        if (!com.openclient.TikTok.hides()) return;
        com.openclient.TikTok.only(g);
        ci.cancel();
    }
}
