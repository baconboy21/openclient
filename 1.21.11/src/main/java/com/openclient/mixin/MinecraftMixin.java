package com.openclient.mixin;

import com.openclient.OpenClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Swaps Minecraft's own screens for OpenClient's (the pause menu now, the title screen later). */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
    private Screen oc$swapScreen(Screen screen) {
        return OpenClient.swapScreen(screen);
    }

    /** TikTok Recorder: no name tags while you film. */
    @org.spongepowered.asm.mixin.injection.Inject(method = "renderNames", at = @org.spongepowered.asm.mixin.injection.At("HEAD"), cancellable = true, require = 0)
    private static void oc$names(org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> cir) {
        if (com.openclient.TikTok.hides()) cir.setReturnValue(false);
    }
}
