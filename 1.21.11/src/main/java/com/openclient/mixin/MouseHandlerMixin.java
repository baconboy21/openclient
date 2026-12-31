package com.openclient.mixin;

import com.openclient.OpenClient;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** While zooming, the mouse wheel zooms instead of changing your hotbar slot. */
@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
    @Inject(method = "onButton", at = @At("HEAD"), require = 0)
    private void oc$click(long window, net.minecraft.client.input.MouseButtonInfo b, int action, CallbackInfo ci) {
        if (action == 1 && window == net.minecraft.client.Minecraft.getInstance().getWindow().handle()) com.openclient.Elements.mouse(b.button());
    }

    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
    private void oc$zoomScroll(long window, double horizontal, double vertical, CallbackInfo ci) {
        if (net.minecraft.client.Minecraft.getInstance().screen != null) return;
        if (OpenClient.zoomScrolled(vertical) || com.openclient.MiscMods.scrolled(vertical)) ci.cancel();
    }

    /** Fresh Aim: right before the camera turns from the mouse. */
    @Inject(method = "handleAccumulatedMovement", at = @At("HEAD"), require = 0)
    private void oc$freshAim(CallbackInfo ci) { com.openclient.FreshAim.beforeTurn(); }
}
