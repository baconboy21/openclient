package com.openclient.mixin;

import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Item Physics: dropped items lie flat and still on the ground. */
@Mixin(ItemEntityRenderer.class)
public abstract class ItemEntityRendererMixin {
    // remember which items are still flying, so they can tumble
    @org.spongepowered.asm.mixin.injection.Inject(method = "extractRenderState(Lnet/minecraft/world/entity/item/ItemEntity;Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;F)V",
            at = @At("TAIL"))
    private void oc$air(net.minecraft.world.entity.item.ItemEntity e, net.minecraft.client.renderer.entity.state.ItemEntityRenderState st, float pt,
                        org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        if (com.openclient.VisualMods.itemPhysics()) com.openclient.VisualMods.AIR.put(st, !e.onGround());
    }

    @org.spongepowered.asm.mixin.injection.Inject(method = "submit(Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V",
            at = @At("HEAD"))
    private void oc$which(net.minecraft.client.renderer.entity.state.ItemEntityRenderState st, com.mojang.blaze3d.vertex.PoseStack ps,
                          net.minecraft.client.renderer.SubmitNodeCollector c, net.minecraft.client.renderer.state.CameraRenderState cam,
                          org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        com.openclient.VisualMods.drawingItem = st;
    }

    // no bobbing up and down
    @Redirect(method = "submit", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Mth;sin(F)F"), require = 0)
    private float oc$bobF(float v) { return com.openclient.VisualMods.itemPhysics() ? -1f : (float) Math.sin(v); }

    @Redirect(method = "submit", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Mth;sin(D)F"), require = 0)
    private float oc$bobD(double v) { return com.openclient.VisualMods.itemPhysics() ? -1f : (float) Math.sin(v); }

    // no spinning: each item keeps its own random angle
    @Redirect(method = "submit", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/item/ItemEntity;getSpin(FF)F"), require = 0)
    private float oc$spin(float age, float bob) {
        return com.openclient.VisualMods.itemPhysics() ? bob : net.minecraft.world.entity.item.ItemEntity.getSpin(age, bob);
    }

    // lie flat
    @Redirect(method = "submit", at = @At(value = "INVOKE", target = "Lcom/mojang/math/Axis;rotation(F)Lorg/joml/Quaternionf;"), require = 0)
    private org.joml.Quaternionf oc$flat(com.mojang.math.Axis axis, float spin) {
        return com.openclient.VisualMods.itemPhysics() ? com.openclient.VisualMods.lying(spin) : axis.rotation(spin);
    }
}
