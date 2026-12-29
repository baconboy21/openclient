package com.openclient.mixin;

import com.mojang.realmsclient.RealmsMainScreen;
import com.mojang.realmsclient.dto.RealmsServer;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Rejoin button: remembers which Realm you are joining. */
@Mixin(RealmsMainScreen.class)
public abstract class RealmPlayMixin {
    @Inject(method = "play(Lcom/mojang/realmsclient/dto/RealmsServer;Lnet/minecraft/client/gui/screens/Screen;Z)V", at = @At("HEAD"), require = 0)
    private static void oc$remember(RealmsServer server, Screen back, boolean skip, CallbackInfo ci) {
        com.openclient.Rejoin.joining(server);
    }
}
