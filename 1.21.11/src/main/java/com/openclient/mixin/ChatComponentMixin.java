package com.openclient.mixin;

import com.openclient.QolMods;
import net.minecraft.client.GuiMessage;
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

    @Override
    public List<GuiMessage> oc$all() { return allMessages; }

    @org.spongepowered.asm.mixin.injection.Inject(method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/GuiMessageTag;)V",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void oc$hide(Component msg, net.minecraft.network.chat.MessageSignature sig, net.minecraft.client.GuiMessageTag tag,
                         org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        if (QolMods.hide(msg) || com.openclient.QolExtra.filtered(msg)) ci.cancel();
    }

    /** Chat Search: while you search, only matching lines are shown. */
    @org.spongepowered.asm.mixin.injection.Inject(method = "addMessageToDisplayQueue", at = @At("HEAD"), cancellable = true, require = 0)
    private void oc$search(GuiMessage m, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        try { if (com.openclient.QolHold.hideWhileSearching(m.content())) ci.cancel(); } catch (Throwable ignored) {}
    }

    @ModifyVariable(method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/GuiMessageTag;)V",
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
