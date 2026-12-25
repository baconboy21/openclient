package com.openclient.mixin;

import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Headless: your own head (and hat layer) is not drawn. */
@Mixin(PlayerModel.class)
public abstract class PlayerModelMixin {
    private boolean oc$hid = false;

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"), require = 0)
    private void oc$headless(AvatarRenderState st, CallbackInfo ci) {
        PlayerModel m = (PlayerModel) (Object) this;
        if (com.openclient.Registry.emotes != null && com.openclient.Registry.emotes.isOn()) com.openclient.Emotes.apply(m, st);
        if (com.openclient.VisualMods.headless(st)) {
            m.head.visible = false;
            m.hat.visible = false;
            oc$hid = true;
        } else if (oc$hid) {
            m.head.visible = true;
            oc$hid = false;
        }
    }

    /** Emotes with a bent elbow: the item stays in the hand. */
    @org.spongepowered.asm.mixin.injection.Inject(method = "translateToHand(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lnet/minecraft/world/entity/HumanoidArm;Lcom/mojang/blaze3d/vertex/PoseStack;)V",
            at = @org.spongepowered.asm.mixin.injection.At("TAIL"), require = 0)
    private void oc$elbow(net.minecraft.client.renderer.entity.state.AvatarRenderState st, net.minecraft.world.entity.HumanoidArm arm, com.mojang.blaze3d.vertex.PoseStack ps, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        try { com.openclient.Emotes.elbow(st, arm == net.minecraft.world.entity.HumanoidArm.RIGHT, ps); } catch (Throwable ignored) {}
    }
}
