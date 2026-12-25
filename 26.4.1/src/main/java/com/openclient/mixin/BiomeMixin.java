package com.openclient.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import com.openclient.FpsMore;

/** FPS Boost settings: swamps get normal grass. */
@Mixin(net.minecraft.world.level.biome.Biome.class)
public abstract class BiomeMixin {
    @Shadow public abstract net.minecraft.world.level.biome.BiomeSpecialEffects getSpecialEffects();
    @Shadow private int getBaseGrassColor() { return 0; }

    @Inject(method = "getGrassColor", at = @At("HEAD"), cancellable = true, require = 0)
    private void oc$swamp(double x, double z, CallbackInfoReturnable<Integer> cir) {
        if (!FpsMore.swamp && getSpecialEffects().grassColorModifier() == net.minecraft.world.level.biome.BiomeSpecialEffects.GrassColorModifier.SWAMP) cir.setReturnValue(getBaseGrassColor());
    }
}
