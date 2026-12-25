package com.openclient.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import com.openclient.FpsMore;

/** FPS Boost settings: blocks are not turned in random ways. */
@Mixin(net.minecraft.world.level.block.state.BlockBehaviour.BlockStateBase.class)
public abstract class BlockSeedMixin {
    @Inject(method = "getSeed", at = @At("HEAD"), cancellable = true, require = 0)
    private void oc$same(net.minecraft.core.BlockPos pos, CallbackInfoReturnable<Long> cir) {
        if (!FpsMore.alternate) cir.setReturnValue(42L);
    }
}
