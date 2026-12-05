package com.openclient.mixin;

import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Drop Protection: pressing Q on a valuable item asks first. */
@Mixin(LocalPlayer.class)
public abstract class DropProtectMixin {
    @Inject(method = "drop(Z)Z", at = @At("HEAD"), cancellable = true, require = 0)
    private void oc$ask(boolean all, CallbackInfoReturnable<Boolean> cir) {
        try {
            if (com.openclient.QolHold.blockDrop(((LocalPlayer) (Object) this).getMainHandItem())) cir.setReturnValue(false);
        } catch (Throwable ignored) {}
    }
}
