package com.openclient.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Which key a game control is set to (for toggle sprint/sneak and the menu key). */
@Mixin(KeyMapping.class)
public interface KeyMappingAccess {
    @Accessor("key")
    InputConstants.Key oc$key();
}
