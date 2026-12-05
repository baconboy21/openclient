package com.openclient.mixin;

import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Hit Color: lets us repaint the hit flash picture. */
@Mixin(OverlayTexture.class)
public interface OverlayTextureAccess {
    @Accessor("texture")
    DynamicTexture oc$texture();
}
