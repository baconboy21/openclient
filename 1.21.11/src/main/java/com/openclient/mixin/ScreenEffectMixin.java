package com.openclient.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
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
    private static final String FIRE = "renderFire(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;)V";

    @Inject(method = FIRE, at = @At("HEAD"), cancellable = true, require = 0)
    private static void oc$fireStart(PoseStack ps, MultiBufferSource buf, TextureAtlasSprite sp, CallbackInfo ci) {
        if (com.openclient.HandLooks.hideFire()) { ci.cancel(); return; }
        ps.pushPose();
        ps.translate(0f, -com.openclient.HandLooks.fireDrop(), 0f);
    }

    @Inject(method = FIRE, at = @At("TAIL"), require = 0)
    private static void oc$fireEnd(PoseStack ps, MultiBufferSource buf, TextureAtlasSprite sp, CallbackInfo ci) {
        ps.popPose();
    }

    @ModifyConstant(method = FIRE, constant = @Constant(floatValue = 0.9F), require = 0)
    private static float oc$fireAlpha(float a) {
        return com.openclient.HandLooks.fireAlpha(a);
    }
}
