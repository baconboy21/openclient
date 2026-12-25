package com.openclient.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Low Fire: the flames on your screen are lower and see-through (or gone). */
@Mixin(ScreenEffectRenderer.class)
public abstract class ScreenEffectMixin {
    @Inject(method = "submitFire", at = @At("HEAD"), cancellable = true, require = 0)
    private static void oc$fireStart(PoseStack ps, SubmitNodeCollector c, TextureAtlasSprite sp, CallbackInfo ci) {
        if (com.openclient.HandLooks.hideFire()) { ci.cancel(); return; }
        ps.pushPose();
        ps.translate(0f, -com.openclient.HandLooks.fireDrop(), 0f);
    }

    @Inject(method = "submitFire", at = @At("TAIL"), require = 0)
    private static void oc$fireEnd(PoseStack ps, SubmitNodeCollector c, TextureAtlasSprite sp, CallbackInfo ci) {
        ps.popPose();
    }

    @ModifyConstant(method = "buildFireQuad", constant = @Constant(intValue = -436207617), require = 0)
    private static int oc$fireAlpha(int c) {
        return Math.round(com.openclient.HandLooks.fireAlpha((c >>> 24) / 255f) * 255f) << 24 | (c & 0xFFFFFF);
    }
}
