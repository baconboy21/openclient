package com.openclient.mixin;

import net.minecraft.client.renderer.ScreenEffectRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Low Fire preview: the fire shows on your screen while the preview is open, even if you are not burning. */
@Mixin(ScreenEffectRenderer.class)
public abstract class ScreenEffectFireMixin {
    @Redirect(method = "submit", at = @At(value = "FIELD", opcode = org.objectweb.asm.Opcodes.GETFIELD, target = "Lnet/minecraft/client/renderer/state/level/PlayerRenderState;isOnFire:Z"))
    private boolean oc$fire(net.minecraft.client.renderer.state.level.PlayerRenderState p) {
        return p.isOnFire || com.openclient.HandLooks.previewFire;
    }
}
