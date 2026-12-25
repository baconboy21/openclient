package com.openclient.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Custom Sword: in F5 your hand holds it. */
@Mixin(ItemInHandLayer.class)
public abstract class ItemInHandLayerMixin {
    @Inject(method = "submitArmWithItem", at = @At("HEAD"), cancellable = true, require = 0)
    private void oc$sword(ArmedEntityRenderState st, net.minecraft.client.renderer.item.ItemStackRenderState item, net.minecraft.world.item.ItemStack stack,
                          net.minecraft.world.entity.HumanoidArm arm, PoseStack ps, SubmitNodeCollector c, int light, CallbackInfo ci) {
        if (!(st instanceof net.minecraft.client.renderer.entity.state.AvatarRenderState a)) return;
        Object m = ((net.minecraft.client.renderer.entity.layers.RenderLayer<?, ?>) (Object) this).getParentModel();
        if (m instanceof net.minecraft.client.model.player.PlayerModel p && com.openclient.Worn.held(p, a, arm, ps, c, light)) ci.cancel();
    }
}
