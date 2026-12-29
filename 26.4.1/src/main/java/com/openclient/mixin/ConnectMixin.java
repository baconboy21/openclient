package com.openclient.mixin;

import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.TransferState;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Rejoin button: remembers which server you are joining. */
@Mixin(ConnectScreen.class)
public abstract class ConnectMixin {
    @Inject(method = "startConnecting", at = @At("HEAD"), require = 0)
    private static void oc$remember(Screen parent, net.minecraft.client.Minecraft mc, ServerAddress address, ServerData data, boolean quick, TransferState state, CallbackInfo ci) {
        com.openclient.Rejoin.joining(data);
    }
}
