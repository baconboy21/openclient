package com.openclient.mixin;

import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Color Saturation and Motion Blur: turn on our screen effect. */
@Mixin(GameRenderer.class)
public interface GameRendererAccess {
    @Invoker("setPostEffect")
    void oc$setPostEffect(Identifier id);
}
