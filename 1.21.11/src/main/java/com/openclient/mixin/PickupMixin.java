package com.openclient.mixin;

import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundTakeItemEntityPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Item Pickup Feed: the server tells us when you pick up an item. */
@Mixin(ClientPacketListener.class)
public abstract class PickupMixin {
    @Inject(method = "handleTakeItemEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/network/PacketProcessor;)V", shift = At.Shift.AFTER), require = 0)
    private void oc$picked(ClientboundTakeItemEntityPacket p, CallbackInfo ci) {
        try {
            net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
            if (mc.player == null || mc.level == null || p.getPlayerId() != mc.player.getId()) return;
            com.openclient.QolHold.picked(mc.level.getEntity(p.getItemId()), p.getAmount());
        } catch (Throwable ignored) {}
    }
}
