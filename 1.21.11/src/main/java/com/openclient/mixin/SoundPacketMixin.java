package com.openclient.mixin;

import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Bed Break Sounds: Hypixel's bed sounds at your Master volume. */
@Mixin(ClientPacketListener.class)
public abstract class SoundPacketMixin {
    @Inject(method = "handleSoundEvent", at = @At("HEAD"), cancellable = true, require = 0)
    private void oc$bed(ClientboundSoundPacket p, CallbackInfo ci) {
        if (!net.minecraft.client.Minecraft.getInstance().isSameThread()) return;
        try { if (com.openclient.GameEvents.onSound(p.getSound().value().location().getPath(), p.getPitch())) ci.cancel(); } catch (Throwable ignored) {}
    }
}
