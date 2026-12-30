package com.openclient.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Name Tags, Ranks and Change Hypixel Stars: the text and size of player name tags. */
@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMixin {
    private boolean oc$scaled = false;

    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",
            at = @At("TAIL"), require = 0)
    private void oc$tag(net.minecraft.world.entity.Avatar e, AvatarRenderState st, float pt, CallbackInfo ci) {
        try { com.openclient.NameTags.extract(e, st); } catch (Throwable ignored) {}
        try { com.openclient.Worn.calmCape(e, st); } catch (Throwable ignored) {}
    }

    @Inject(method = "submitNameDisplay(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at = @At("HEAD"), require = 0)
    private void oc$sizeOn(AvatarRenderState st, PoseStack ps, SubmitNodeCollector c, CameraRenderState cam, CallbackInfo ci) {
        float s = com.openclient.NameTags.scale();
        oc$scaled = Math.abs(s - 1f) > 0.01f && st.nameTagAttachment != null;
        if (!oc$scaled) return;
        ps.pushPose();
        ps.translate(st.nameTagAttachment.x, st.nameTagAttachment.y, st.nameTagAttachment.z);
        ps.scale(s, s, s);
        ps.translate(-st.nameTagAttachment.x, -st.nameTagAttachment.y, -st.nameTagAttachment.z);
    }

    @Inject(method = "submitNameDisplay(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at = @At("TAIL"), require = 0)
    private void oc$sizeOff(AvatarRenderState st, PoseStack ps, SubmitNodeCollector c, CameraRenderState cam, CallbackInfo ci) {
        if (oc$scaled) { ps.popPose(); oc$scaled = false; }
    }
}
