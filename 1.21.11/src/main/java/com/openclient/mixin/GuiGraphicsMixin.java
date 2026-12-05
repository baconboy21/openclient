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

    @Override
    public GuiRenderState oc$state() { return guiRenderState; }
}
