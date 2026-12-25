package com.openclient.mixin;

import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Time Changer: your sky shows the time of day you picked (only on your screen). */
@Mixin(net.minecraft.client.ClientClockManager.ClientClockInstance.class)
public abstract class ClientLevelDataMixin {
    @Inject(method = "totalTicks()J", at = @At("RETURN"), cancellable = true, require = 0)
    private void oc$time(CallbackInfoReturnable<Long> cir) {
        long t = com.openclient.ViewMods.dayTime();
        if (t >= 0L) cir.setReturnValue(t);
    }
}
