package com.openclient.mixin;

import com.openclient.OpenClient;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Swaps Minecraft's own screens for OpenClient's (the pause menu now, the title screen later). */
@Mixin(net.minecraft.client.gui.Gui.class)
public abstract class MinecraftMixin {
    @ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
    private Screen oc$swapScreen(Screen screen) {
        return OpenClient.swapScreen(screen);
    }
}
