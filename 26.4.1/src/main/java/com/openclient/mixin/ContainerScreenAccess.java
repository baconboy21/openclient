package com.openclient.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Inventory Search: where the chest window sits on the screen. */
@Mixin(AbstractContainerScreen.class)
public interface ContainerScreenAccess {
    @Accessor("leftPos") int oc$left();
    @Accessor("topPos") int oc$top();
    @Accessor("imageWidth") int oc$width();
    @Accessor("imageHeight") int oc$height();
}
