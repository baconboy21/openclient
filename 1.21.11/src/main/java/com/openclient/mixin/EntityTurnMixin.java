package com.openclient.mixin;

import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Free Look: while the key is held, the mouse turns the camera instead of you. */
@Mixin(Entity.class)
public abstract class EntityTurnMixin {
    @Inject(method = "turn(DD)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void oc$turn(double dx, double dy, CallbackInfo ci) {
        if (com.openclient.ViewMods.turn((Entity) (Object) this, dx, dy)) ci.cancel();
    }
}
