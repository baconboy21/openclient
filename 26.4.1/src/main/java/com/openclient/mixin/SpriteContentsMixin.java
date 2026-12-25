package com.openclient.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import com.openclient.FpsMore;

/** FPS Boost settings: every moving picture remembers its name, so it can be told to stand still. */
@Mixin(net.minecraft.client.renderer.texture.SpriteContents.class)
public abstract class SpriteContentsMixin {
    @Shadow @org.spongepowered.asm.mixin.Final net.minecraft.resources.Identifier name;

    @Inject(method = "createAnimationState", at = @At("RETURN"), require = 0)
    private void oc$name(CallbackInfoReturnable<net.minecraft.client.renderer.texture.SpriteContents.AnimationState> cir) {
        if (cir.getReturnValue() != null) ((com.openclient.SpriteName) (Object) cir.getReturnValue()).oc$sprite(name.getPath());
    }
}
