package com.openclient.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Streamer Mode: F3 hides your coordinates (Minecraft's own "reduced debug info"). */
@Mixin(Minecraft.class)
public abstract class ReducedInfoMixin {
    @Inject(method = "showOnlyReducedInfo", at = @At("HEAD"), cancellable = true, require = 0)
    private void oc$streamer(CallbackInfoReturnable<Boolean> cir) {
        if (com.openclient.QolExtra.hideCoords()) cir.setReturnValue(true);
    }
}
