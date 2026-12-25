package com.openclient.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Custom 3D Model: lets us still draw the name tag when the normal body is replaced. */
@Mixin(EntityRenderer.class)
public interface EntityRendererInvoker {
    @Invoker("submitNameDisplay")
    void oc$submitNameDisplay(EntityRenderState st, PoseStack ps, SubmitNodeCollector c, CameraRenderState cam);
}
