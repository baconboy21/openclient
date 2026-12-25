package com.openclient.compat;

import net.minecraft.client.renderer.state.gui.GuiRenderState;

/** Added to GuiGraphicsExtractor by a mixin so we can hand it our own shapes (rounded boxes, circles...). */
public interface GuiGraphicsAccess {
    GuiRenderState oc$state();
}
