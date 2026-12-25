package com.openclient.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import com.openclient.FpsMore;

/** FPS Boost settings: water, lava, fire and other moving pictures stand still. */
@Mixin(net.minecraft.client.renderer.texture.SpriteContents.AnimationState.class)
public abstract class AnimationStateMixin implements com.openclient.SpriteName {
    @Shadow private boolean isDirty;
    private String oc$name;
    @Override public void oc$sprite(String n) { oc$name = n; }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true, require = 0)
    private void oc$still(CallbackInfo ci) {
        if (FpsMore.still(oc$name)) { isDirty = false; ci.cancel(); }
    }
}
