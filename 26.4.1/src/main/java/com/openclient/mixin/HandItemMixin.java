package com.openclient.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Item Position and PvP Looks: move, turn and resize the item in your hand. */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class HandItemMixin {
    @org.spongepowered.asm.mixin.Shadow
    private void applyItemArmAttackTransform(PoseStack ps, HumanoidArm arm, float swing) {}

    /** Wings and pet in first person, and the Custom Sword instead of your hand. */
    @Inject(method = "submitHandsWithItems", at = @At("HEAD"), require = 0)
    private void oc$hands(float pt, PoseStack ps, net.minecraft.client.renderer.SubmitNodeCollector c, net.minecraft.client.renderer.state.level.PlayerRenderState st,
                          net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState hs, CallbackInfo ci) {
        net.minecraft.client.player.LocalPlayer p = net.minecraft.client.Minecraft.getInstance().player;
        if (p == null || st.avatarRenderState == null) return;
        try { com.openclient.Fx3D.hands(ps, c, p, pt, st.avatarRenderState.lightCoords); } catch (Throwable ignored) {}
    }

    /** Custom 3D Model (Tung Tung Sahur): its own arm and a bat in first person. */
    @Inject(method = "submitArmWithItem", at = @At("HEAD"), cancellable = true, require = 0)
    private void oc$tung(net.minecraft.client.renderer.state.level.PlayerRenderState st, net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState hs, float pt, float pitch,
                         net.minecraft.world.InteractionHand hand, float swing, net.minecraft.world.item.ItemStack stack, float equip, PoseStack ps, net.minecraft.client.renderer.SubmitNodeCollector c, int light, CallbackInfo ci) {
        try {
            net.minecraft.client.player.LocalPlayer p = net.minecraft.client.Minecraft.getInstance().player;
            if (p == null) return;
            if (hand == net.minecraft.world.InteractionHand.MAIN_HAND && com.openclient.Fx3D.swordDrawn()) { ci.cancel(); return; }
            if (com.openclient.CustomModel.firstPerson(p, hand, swing, stack, equip, ps, c, light)) ci.cancel();
        } catch (Throwable ignored) {}
    }

    @Inject(method = "applyItemArmTransform(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/world/entity/HumanoidArm;F)V",
            at = @At("TAIL"), require = 0)
    private void oc$item(PoseStack ps, HumanoidArm arm, float equip, CallbackInfo ci) {
        try {
            // 1.7 Visuals: while you block, eat or pull a bow, the hand still swings when you click
            net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
            net.minecraft.client.player.LocalPlayer p = mc.player;
            if (p != null && p.isUsingItem() && com.openclient.LooksMods.oldAnim() && arm == com.openclient.LooksMods.usingArm(p)) {
                float swing = p.getSwingAnimation(mc.getDeltaTracker().getGameTimeDeltaPartialTick(false));
                if (swing > 0f) applyItemArmAttackTransform(ps, arm, swing);
            } else if (p != null && com.openclient.LooksMods.swordBlocking(p) && arm == com.openclient.MiscMods.arm(p.getMainArm())) {
                // the old sword block: the sword turns across your screen (and still swings when you hit)
                float k = arm == HumanoidArm.RIGHT ? 1f : -1f;
                float swing = p.getSwingAnimation(mc.getDeltaTracker().getGameTimeDeltaPartialTick(false));
                if (swing > 0f) applyItemArmAttackTransform(ps, arm, swing);
                ps.translate(k * -0.14142136F, 0.08F, 0.14142136F);
                ps.rotate(com.mojang.math.Axis.XP.rotationDegrees(-102.25F));
                ps.rotate(com.mojang.math.Axis.YP.rotationDegrees(k * 13.365F));
                ps.rotate(com.mojang.math.Axis.ZP.rotationDegrees(k * 78.05F));
            }
            com.openclient.HandLooks.item(ps, arm);
        } catch (Throwable ignored) {}
    }
}
