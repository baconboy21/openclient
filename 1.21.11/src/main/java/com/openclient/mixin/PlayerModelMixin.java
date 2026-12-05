package com.openclient.mixin;

import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Headless: your own head (and hat layer) is not drawn. */
@Mixin(PlayerModel.class)
public abstract class PlayerModelMixin {
    private boolean oc$hid = false;

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"), require = 0)
    private void oc$headless(AvatarRenderState st, CallbackInfo ci) {
        PlayerModel m = (PlayerModel) (Object) this;
        if (com.openclient.Registry.emotes != null && com.openclient.Registry.emotes.isOn()) com.openclient.Emotes.apply(m, st);
        if (com.openclient.VisualMods.headless(st)) {
            m.head.visible = false;
            m.hat.visible = false;
            oc$hid = true;
        } else if (oc$hid) {
            m.head.visible = true;
            oc$hid = false;
        }
    }
}
