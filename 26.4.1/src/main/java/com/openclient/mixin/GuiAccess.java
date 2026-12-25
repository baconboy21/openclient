package com.openclient.mixin;

import net.minecraft.client.gui.Hud;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Reads the big title on screen (Session Stats counts VICTORY! / GAME OVER!). */
@Mixin(Hud.class)
public interface GuiAccess {
    @Accessor("title")
    Component oc$title();
}
