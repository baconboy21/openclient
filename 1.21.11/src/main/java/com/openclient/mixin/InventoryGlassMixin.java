package com.openclient.mixin;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Glass Everywhere: frosted glass behind inventories and chests. */
@Mixin(AbstractContainerScreen.class)
public abstract class InventoryGlassMixin {
    @Shadow protected int leftPos;
    @Shadow protected int topPos;
    @Shadow protected int imageWidth;
    @Shadow protected int imageHeight;

    @Inject(method = "renderBackground", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;renderBg(Lnet/minecraft/client/gui/GuiGraphics;FII)V"), require = 0)
    private void oc$glass(GuiGraphics g, int mx, int my, float pt, CallbackInfo ci) {
        com.openclient.GlassHud.plate(g, (AbstractContainerScreen<?>) (Object) this, leftPos, topPos, imageWidth, imageHeight);
    }
}
