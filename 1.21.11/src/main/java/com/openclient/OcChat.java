package com.openclient;

/** Lets our code read the chat's full messages (the chat mixin adds this to Minecraft's chat). */
public interface OcChat {
    java.util.List<net.minecraft.client.GuiMessage> oc$all();
}
