package com.openclient.mixin;

import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Lets OpenClient read how far the block you are breaking is (Break Block Progress). */
@Mixin(MultiPlayerGameMode.class)
public interface GameModeAccess {
    @Accessor("destroyProgress")
    float oc$destroyProgress();
}
