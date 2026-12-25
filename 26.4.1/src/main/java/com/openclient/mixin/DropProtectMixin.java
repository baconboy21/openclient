package com.openclient.mixin;

import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Drop Protection: pressing Q on a valuable item asks first. */
@Mixin(net.minecraft.client.multiplayer.MultiPlayerGameMode.class)
public abstract class DropProtectMixin {
    @Inject(method = "dropItem", at = @At("HEAD"), cancellable = true, require = 0)
    private void oc$ask(LocalPlayer p, boolean all, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        try {
            if (com.openclient.QolHold.blockDrop(p.getMainHandItem())) ci.cancel();
        } catch (Throwable ignored) {}
    }
}
