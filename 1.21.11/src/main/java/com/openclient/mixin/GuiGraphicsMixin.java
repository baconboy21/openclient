package com.openclient.mixin;

import com.openclient.compat.GuiGraphicsAccess;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.render.state.GuiRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(GuiGraphics.class)
public abstract class GuiGraphicsMixin implements GuiGraphicsAccess {
    @Shadow @Final GuiRenderState guiRenderState;

    /** Glass Everywhere: the hotbar. */
    @org.spongepowered.asm.mixin.injection.Inject(method = "blitSprite(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V",
            at = @org.spongepowered.asm.mixin.injection.At("HEAD"), cancellable = true, require = 0)
    private void oc$bar(com.mojang.blaze3d.pipeline.RenderPipeline p, net.minecraft.resources.Identifier id, int x, int y, int w, int h, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        if (com.openclient.GlassHud.sprite((GuiGraphics) (Object) this, id.getPath(), x, y, w, h)) ci.cancel();
    }

    /** Glass Everywhere: no dark lines behind the chat, there is glass already. */
    @org.spongepowered.asm.mixin.injection.Inject(method = "fill(IIIII)V", at = @org.spongepowered.asm.mixin.injection.At("HEAD"), cancellable = true, require = 0)
    private void oc$chat(int a, int b, int c, int d, int color, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        if (com.openclient.GlassHud.chatNow && (color & 0xFFFFFF) == 0) ci.cancel();
    }

    @Override
    public GuiRenderState oc$state() { return guiRenderState; }
}
