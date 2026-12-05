package com.openclient.compat;

import net.minecraft.client.gui.render.state.GuiRenderState;

/** Added to GuiGraphics by a mixin so we can hand it our own shapes (rounded boxes, circles...). */
public interface GuiGraphicsAccess {
    GuiRenderState oc$state();
}
