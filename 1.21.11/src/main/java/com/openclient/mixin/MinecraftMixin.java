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
    /** Minecraft keeps menus at 60 FPS; OpenClient's animated screens get your normal FPS limit so they stay smooth. */
    @org.spongepowered.asm.mixin.injection.Inject(method = "getFramerateLimit", at = @At("RETURN"), cancellable = true, require = 0)
    private void oc$menuFps(org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Integer> cir) {
        Minecraft mc = (Minecraft) (Object) this;
        if (mc.screen instanceof com.openclient.compat.GuiScreen && mc.isWindowActive()) {
            int lim = mc.options.framerateLimit().get();
            cir.setReturnValue(lim >= 260 ? 1000 : Math.max(lim, 60));
        }
    }

    @ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
    private Screen oc$swapScreen(Screen screen) {
        return OpenClient.swapScreen(screen);
    }
}
