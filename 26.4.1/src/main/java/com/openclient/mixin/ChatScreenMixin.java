package com.openclient.mixin;

import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.input.MouseButtonEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Media Player: its buttons can be clicked while the chat is open. */
@Mixin(ChatScreen.class)
public abstract class ChatScreenMixin {
    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true, require = 0)
    private void oc$mediaClick(MouseButtonEvent e, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
        if (com.openclient.ChatCopy.menuClick((int) e.x(), (int) e.y(), com.openclient.compat.Mouse.old(e.button()))) { cir.setReturnValue(true); return; }     // Name Menu goes first
        if (e.button() == 1 && com.openclient.MediaHud.click((int) e.x(), (int) e.y())) cir.setReturnValue(true);
        else if (e.button() == 3) {                             // Copy Chat: right-click a message
            Object chat = net.minecraft.client.Minecraft.getInstance().gui.hud.getChat();
            if (chat instanceof com.openclient.OcChat && com.openclient.ChatCopy.click(e.x(), e.y(), ((com.openclient.OcChat) chat).oc$all()))
                cir.setReturnValue(true);
        }
    }

    @Inject(method = "extractRenderState", at = @At("TAIL"), require = 0)
    private void oc$nameDraw(net.minecraft.client.gui.GuiGraphicsExtractor g, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        int mx = g.mouseX(), my = g.mouseY();
        com.openclient.ChatCopy.drawMenu(g, mx, my);
    }

    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true, require = 0)
    private void oc$nameKey(net.minecraft.client.input.KeyEvent e, CallbackInfoReturnable<Boolean> cir) {
        if (com.openclient.compat.Keyboard.fromGlfw(e.key()) == com.openclient.compat.Keyboard.KEY_ESCAPE && com.openclient.ChatCopy.menuEscape()) cir.setReturnValue(true);
    }
}
