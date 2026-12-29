package com.openclient.mixin;

import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.GuiRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Glass Everywhere: the blurry picture of the world is made right before the HUD is drawn. */
@Mixin(GuiRenderer.class)
public abstract class GuiRendererMixin {
    @Inject(method = "render", at = @At("HEAD"), require = 0)
    private void oc$glass(CallbackInfo ci) {
        try { com.openclient.Fx3D.beforeGui(); } catch (Throwable ignored) {}
    }

    /** Safety net: 26.4 crashes when a clip box starts above or left of the window. Minecraft only cuts the other two sides. */
    @ModifyVariable(method = "tryEnableScissor", at = @At("HEAD"), argsOnly = true, require = 0)
    private ScreenRectangle oc$inWindow(ScreenRectangle r) {
        if (r == null || (r.left() >= 0 && r.top() >= 0)) return r;
        int x = Math.max(0, r.left()), y = Math.max(0, r.top());
        return new ScreenRectangle(x, y, Math.max(0, r.right() - x), Math.max(0, r.bottom() - y));
    }
}
