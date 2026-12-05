package com.openclient.mixin;

import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Sound Mixer: some kinds of sounds get quieter. */
@Mixin(SoundEngine.class)
public abstract class SoundEngineMixin {
    @Inject(method = "calculateVolume(Lnet/minecraft/client/resources/sounds/SoundInstance;)F", at = @At("RETURN"), cancellable = true, require = 0)
    private void oc$mixer(SoundInstance sound, CallbackInfoReturnable<Float> cir) {
        try {
            float k = com.openclient.Extras.soundVolume(sound.getIdentifier().getPath());
            if (k < 0.999f) cir.setReturnValue(cir.getReturnValue() * k);
        } catch (Throwable ignored) {}
    }
}
