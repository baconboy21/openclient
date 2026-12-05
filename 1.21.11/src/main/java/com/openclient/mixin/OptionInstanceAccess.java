package com.openclient.mixin;

import net.minecraft.client.OptionInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Fullbright needs brightness above the normal 100% limit, so it sets the value directly. */
@Mixin(OptionInstance.class)
public interface OptionInstanceAccess {
    @Accessor("value")
    void oc$setValue(Object v);
}
