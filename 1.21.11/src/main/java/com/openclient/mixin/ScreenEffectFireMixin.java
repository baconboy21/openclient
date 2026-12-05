package com.openclient.mixin;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Low Fire preview: the fire shows on your screen while the preview is open, even if you are not burning. */
@Mixin(ScreenEffectRenderer.class)
public abstract class ScreenEffectFireMixin {
    @Redirect(method = "renderScreenEffect", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;isOnFire()Z"))
    private boolean oc$fire(LocalPlayer p) {
        return com.openclient.HandLooks.onFire(p);
    }
}
