package com.openclient.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Drop Protection: throwing a valuable item out of your inventory (Q over it, or clicking outside the window) asks first. */
@Mixin(AbstractContainerScreen.class)
public abstract class ContainerDropMixin {
    @Inject(method = "slotClicked", at = @At("HEAD"), cancellable = true, require = 0)
    private void oc$ask(Slot slot, int slotId, int button, ClickType type, CallbackInfo ci) {
        try {
            net.minecraft.world.item.ItemStack s = net.minecraft.world.item.ItemStack.EMPTY;
            AbstractContainerScreen<?> me = (AbstractContainerScreen<?>) (Object) this;
            if (type == ClickType.THROW && slot != null) s = slot.getItem();
            else if (slotId == -999 && (type == ClickType.PICKUP || type == ClickType.THROW)) s = me.getMenu().getCarried();
            if (!s.isEmpty() && com.openclient.QolHold.blockDrop(s)) ci.cancel();
        } catch (Throwable ignored) {}
    }
}
