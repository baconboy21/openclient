package com.openclient.mixin;

import com.openclient.Capes;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Custom Cape and Skin Changer: your own player gets your cape and skin (only on your screen). */
@Mixin(AbstractClientPlayer.class)
public abstract class AbstractClientPlayerMixin {
    @Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
    private void oc$cape(CallbackInfoReturnable<PlayerSkin> cir) {
        if ((Object) this != net.minecraft.client.Minecraft.getInstance().player) return;
        PlayerSkin s = Capes.withCape(com.openclient.Skins.withSkin(cir.getReturnValue()));
        if (s != cir.getReturnValue()) cir.setReturnValue(s);
    }
}
