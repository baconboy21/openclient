package com.openclient.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Inventory Search: while you type in the search box, keys go to the box (E does not close the chest). */
@Mixin(AbstractContainerScreen.class)
public abstract class ContainerKeyMixin {
    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true, require = 0)
    private void oc$typing(net.minecraft.client.input.KeyEvent e, CallbackInfoReturnable<Boolean> cir) {
        try {
            if (com.openclient.QolExtra.typing((net.minecraft.client.gui.screens.Screen) (Object) this, e)) cir.setReturnValue(true);
        } catch (Throwable ignored) {}
    }
}
