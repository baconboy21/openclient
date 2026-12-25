package com.openclient.mixin;

import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Stats Overlay: in Hypixel lobbies each player's Bed Wars star goes in front of their name in the tab list. */
@Mixin(PlayerTabOverlay.class)
public abstract class PlayerTabOverlayMixin {
    @Inject(method = "getNameForDisplay", at = @At("RETURN"), cancellable = true, require = 0)
    private void oc$star(PlayerInfo info, CallbackInfoReturnable<Component> cir) {
        try {
            Component name = com.openclient.Nick.apply(com.openclient.SelfName.tab(info, cir.getReturnValue()));
            cir.setReturnValue(name);
            String star = com.openclient.StatsOverlay.lobbyStar(com.openclient.compat.Minecraft.getMinecraft(), info, com.openclient.G.legacy(name));
            if (!star.isEmpty()) cir.setReturnValue(Component.literal(star).append(name));
        } catch (Throwable ignored) {}
    }

    /** Tab Ping Numbers: the ping in ms instead of the bars. */
    @Inject(method = "extractPingIcon(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIILnet/minecraft/client/multiplayer/PlayerInfo;)V",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void oc$ping(net.minecraft.client.gui.GuiGraphicsExtractor g, int width, int x, int y, PlayerInfo info,
                         org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        try { if (com.openclient.MiscMods.tabPing(g, width, x, y, info.getLatency())) ci.cancel(); } catch (Throwable ignored) {}
    }
}
