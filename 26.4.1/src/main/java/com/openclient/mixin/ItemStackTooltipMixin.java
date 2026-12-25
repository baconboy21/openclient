package com.openclient.mixin;

import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

/** Shulker Preview: a shulker box's tooltip shows what is inside. */
@Mixin(ItemStack.class)
public abstract class ItemStackTooltipMixin {
    @Inject(method = "getTooltipImage", at = @At("HEAD"), cancellable = true, require = 0)
    private void oc$shulker(CallbackInfoReturnable<Optional<TooltipComponent>> cir) {
        try {
            com.openclient.QolExtra.ShulkerTip t = com.openclient.QolExtra.shulkerTip((ItemStack) (Object) this);
            if (t != null) cir.setReturnValue(Optional.of(t));
        } catch (Throwable ignored) {}
    }
}
