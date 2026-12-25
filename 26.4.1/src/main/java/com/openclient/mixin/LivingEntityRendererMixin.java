package com.openclient.mixin;

import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** TikTok Recorder (spin), Smooth Third Person and Ghost Module. */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
    private static LivingEntityRenderState oc$drawing;

    /** Photo Mode and FPS Boost: no names above players (Minecraft asks here for everything that lives). */
    @Inject(method = "shouldShowName(Lnet/minecraft/world/entity/LivingEntity;D)Z", at = @At("HEAD"), cancellable = true, require = 0)
    private void oc$name(LivingEntity e, double distance, org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> cir) {
        if (com.openclient.TikTok.hides() || com.openclient.GameEvents.hideTags() || com.openclient.FpsBoost.hideName(e, distance)) cir.setReturnValue(false);
    }

    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V",
            at = @At("TAIL"))
    private void oc$extract(LivingEntity e, LivingEntityRenderState st, float pt, CallbackInfo ci) {
        try {
            com.openclient.LooksMods.smoothBody(e, st);
            float d = com.openclient.ViewMods.bodySpin(e);
            if (d != 0f) st.bodyRot += d;
            if (com.openclient.LooksMods.ghostEntity(e)) {        // drawn see-through, like a spectator
                st.isInvisible = true;
                st.isInvisibleToPlayer = false;
            }
        } catch (Throwable ignored) {}
    }

    @Inject(method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at = @At("HEAD"))
    private void oc$which(LivingEntityRenderState st, com.mojang.blaze3d.vertex.PoseStack ps, net.minecraft.client.renderer.SubmitNodeCollector c,
                          net.minecraft.client.renderer.state.level.CameraRenderState cam, CallbackInfo ci) {
        oc$drawing = st;
    }

    /** Custom 3D Model: your own body is replaced by your model (the name tag is still drawn). */
    @Inject(method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at = @At("HEAD"), cancellable = true)
    private void oc$model(LivingEntityRenderState st, com.mojang.blaze3d.vertex.PoseStack ps, net.minecraft.client.renderer.SubmitNodeCollector c,
                          net.minecraft.client.renderer.state.level.CameraRenderState cam, CallbackInfo ci) {
        if (!(st instanceof net.minecraft.client.renderer.entity.state.AvatarRenderState av)) return;
        boolean drawn;
        try { drawn = com.openclient.CustomModel.submitPlayer(av, ps, c); } catch (Throwable t) { drawn = false; }
        if (!drawn) return;
        ci.cancel();
        if (st.nameTag != null) {
            try {
                com.openclient.CustomModel.nameTagHeight(av);
                ((EntityRendererInvoker) this).oc$submitNameDisplay(st, ps, c, cam);
            } catch (Throwable ignored) {}
        }
    }

    /** See-through bodies use this color. For a ghost we use your amount and (rainbow) color. */
    @ModifyConstant(method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            constant = @Constant(intValue = 654311423))
    private int oc$ghostColor(int normal) {
        try { if (com.openclient.LooksMods.ghost(oc$drawing)) return com.openclient.LooksMods.ghostColor(); } catch (Throwable ignored) {}
        return normal;
    }
}
