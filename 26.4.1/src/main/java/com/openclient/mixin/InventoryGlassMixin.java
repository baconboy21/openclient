package com.openclient.mixin;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Glass Everywhere: the frosted plate behind your inventory and chests (right before their own picture). */
@Mixin(Screen.class)
public abstract class InventoryGlassMixin {
    @Inject(method = "extractBackground", at = @At("TAIL"), require = 0)
    private void oc$glass(GuiGraphicsExtractor g, CallbackInfo ci) {
        if (!((Object) this instanceof AbstractContainerScreen<?> s)) return;
        ContainerScreenAccess a = (ContainerScreenAccess) s;
        com.openclient.GlassHud.plate(g, s, a.oc$left(), a.oc$top(), a.oc$width(), a.oc$height());
    }
}
