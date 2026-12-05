package com.openclient.mixin;

import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** Block Outline: the box around the block you look at gets your color. */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
    @ModifyConstant(method = "*", constant = @Constant(intValue = 0x66000000), require = 0)
    private int oc$outline(int normal) {
        return com.openclient.VisualMods.outline(normal);
    }
}
