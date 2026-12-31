package com.openclient.mixin;

import com.openclient.QolMods;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.List;

/** Chat Timestamps, Compact Chat and Auto GG see every chat line here, just before it is shown. */
@Mixin(ChatComponent.class)
public abstract class ChatComponentMixin implements com.openclient.OcChat {
    @Shadow @Final private List<GuiMessage> allMessages;

    @Shadow public abstract void rescaleChat();

    @Shadow @Final private List<GuiMessage.Line> trimmedMessages;
    @Shadow private int chatScrollbarPos;
    @Shadow private int getWidth() { return 0; }
    @Shadow private double getScale() { return 1; }
    @Shadow private int getLineHeight() { return 9; }
    @Shadow public abstract int getLinesPerPage();

    /** Chat Settings: text bigger than 100% (Minecraft's own option stops there). */
    @org.spongepowered.asm.mixin.injection.Inject(method = "getScale", at = @At("RETURN"), cancellable = true, require = 0)
    private void oc$bigText(org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Double> ci) {
        double big = QolMods.bigChat();
        if (big > 0) ci.setReturnValue(big);
    }

    /** Glass Everywhere: one glass box behind the chat. */
    @org.spongepowered.asm.mixin.injection.Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;ILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;Z)V", at = @At("HEAD"), require = 0)
    private void oc$glassOn(net.minecraft.client.gui.GuiGraphicsExtractor g, net.minecraft.client.gui.Font f, int ticks, ChatComponent.DisplayMode mode, boolean b, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        try { com.openclient.GlassHud.chat(g, trimmedMessages, chatScrollbarPos, getLinesPerPage(), getWidth(), (float) getScale(), getLineHeight(), ticks, mode.foreground); } catch (Throwable ignored) {}
    }

    @org.spongepowered.asm.mixin.injection.Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;ILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;Z)V", at = @At("RETURN"), require = 0)
    private void oc$glassOff(net.minecraft.client.gui.GuiGraphicsExtractor g, net.minecraft.client.gui.Font f, int ticks, ChatComponent.DisplayMode mode, boolean b, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        com.openclient.GlassHud.chatNow = false;
    }

    @Override
    public List<GuiMessage> oc$all() { return allMessages; }

    @org.spongepowered.asm.mixin.injection.Inject(method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/multiplayer/chat/GuiMessageSource;Lnet/minecraft/client/multiplayer/chat/GuiMessageTag;)V",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void oc$hide(Component msg, net.minecraft.network.chat.MessageSignature sig, net.minecraft.client.multiplayer.chat.GuiMessageSource src, net.minecraft.client.multiplayer.chat.GuiMessageTag tag,
                         org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        if (QolMods.hide(msg) || com.openclient.QolExtra.filtered(msg)) ci.cancel();
    }

    /** Chat Search: while you search, only matching lines are shown. */
    @org.spongepowered.asm.mixin.injection.Inject(method = "addMessageToDisplayQueue", at = @At("HEAD"), cancellable = true, require = 0)
    private void oc$search(GuiMessage m, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        try { if (com.openclient.QolHold.hideWhileSearching(m.content())) ci.cancel(); } catch (Throwable ignored) {}
    }

    @ModifyVariable(method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/multiplayer/chat/GuiMessageSource;Lnet/minecraft/client/multiplayer/chat/GuiMessageTag;)V",
            at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
    private Component oc$chat(Component msg) {
        return com.openclient.DonutMods.decorate(com.openclient.Nick.apply(com.openclient.SelfName.chat(QolMods.onChat(msg, () -> {
            if (!allMessages.isEmpty()) {
                allMessages.remove(0);      // the newest line is first
                rescaleChat();
            }
        }))));
    }
}
