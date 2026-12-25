package com.openclient.mixin;

import com.mojang.blaze3d.platform.FramerateLimitTracker;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Minecraft holds the menus before a world at 60 FPS; OpenClient's animated screens go as fast as your monitor, so they stay smooth. */
@Mixin(FramerateLimitTracker.class)
public abstract class FramerateMixin {
    @Inject(method = "getFramerateLimit", at = @At("RETURN"), cancellable = true, require = 0)
    private void oc$menuFps(CallbackInfoReturnable<Integer> cir) {
        Minecraft mc = Minecraft.getInstance();
        if (cir.getReturnValue() != 60 || mc.level != null || !(mc.screen instanceof com.openclient.compat.GuiScreen) || !mc.isWindowActive()) return;
        cir.setReturnValue(Math.max(60, Math.min(mc.options.framerateLimit().get(), mc.getWindow().getRefreshRate())));
    }
}
