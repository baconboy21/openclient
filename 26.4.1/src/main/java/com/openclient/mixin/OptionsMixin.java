package com.openclient.mixin;

import com.openclient.OpenClient;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps Fullbright's extra brightness out of options.txt. */
@Mixin(Options.class)
public abstract class OptionsMixin {
    /** No block clouds in front of a painted Game Sky. */
    @Inject(method = "getCloudStatus", at = @At("HEAD"), cancellable = true, require = 0)
    private void oc$clouds(org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<net.minecraft.client.CloudStatus> cir) {
        try { if (com.openclient.SkyPic.noClouds()) cir.setReturnValue(net.minecraft.client.CloudStatus.OFF); } catch (Throwable ignored) {}
    }

    @Inject(method = "save", at = @At("HEAD"))
    private void oc$beforeSave(CallbackInfo ci) { OpenClient.beforeOptionsSave(); }

    @Inject(method = "save", at = @At("RETURN"))
    private void oc$afterSave(CallbackInfo ci) { OpenClient.afterOptionsSave(); }
}
