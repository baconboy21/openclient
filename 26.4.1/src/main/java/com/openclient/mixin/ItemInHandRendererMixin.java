package com.openclient.mixin;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Hand Switch: your first person hand and item go on the other side of the screen. */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class ItemInHandRendererMixin {
    @Redirect(method = "submitArmWithItem", at = @At(value = "FIELD", opcode = org.objectweb.asm.Opcodes.GETFIELD,
            target = "Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;mainArm:Lnet/minecraft/world/entity/HumanoidArm;"), require = 0)
    private HumanoidArm oc$switch(net.minecraft.client.renderer.entity.state.AvatarRenderState st) {
        return com.openclient.MiscMods.arm(st.mainArm);
    }
}
