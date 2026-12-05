package com.openclient.mixin;

import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Sound Mixer: each kind of sound gets its own volume (footsteps, hits, explosions...). */
@Mixin(AbstractSoundInstance.class)
public abstract class AbstractSoundInstanceMixin {
    @Inject(method = "getVolume()F", at = @At("RETURN"), cancellable = true, require = 0)
    private void oc$mixer(CallbackInfoReturnable<Float> cir) {
        try {
            float k = com.openclient.Extras.soundVolume(((SoundInstance) (Object) this).getIdentifier().getPath());
            if (k < 0.999f) cir.setReturnValue(cir.getReturnValue() * k);
        } catch (Throwable ignored) {}
    }
}
