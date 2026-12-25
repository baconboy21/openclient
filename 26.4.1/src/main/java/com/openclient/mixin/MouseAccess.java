package com.openclient.mixin;

import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Where the mouse is. */
@Mixin(MouseHandler.class)
public interface MouseAccess {
    @Accessor("xpos") double oc$x();
    @Accessor("ypos") double oc$y();
}
