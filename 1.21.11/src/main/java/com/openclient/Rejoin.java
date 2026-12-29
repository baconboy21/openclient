package com.openclient;

import com.mojang.realmsclient.dto.RealmsServer;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;

/**
 * Two small buttons on Minecraft's own screens: "Realms" in the top right corner of the Multiplayer screen, and
 * "Rejoin" when you got kicked or lost the connection. Rejoin only does something when you click it.
 */
public final class Rejoin {
    private Rejoin() {}

    /** Where you were last: a server or a Realm (never both). */
    private static ServerData server;
    private static RealmsServer realm;
    private static Button button;
    private static Screen on;

    public static void joining(ServerData d) { server = d; realm = null; }
    public static void joining(RealmsServer r) { if (r != null) { realm = r; server = null; } }

    /** Your own world: nothing to rejoin. */
    public static void tick(net.minecraft.client.Minecraft mc) {
        if (mc.level != null && mc.isLocalServer()) { server = null; realm = null; }
    }

    public static void afterInit(Screen s) {
        boolean multi = s.getClass() == JoinMultiplayerScreen.class;
        if (!multi && !(s instanceof DisconnectedScreen && (server != null || realm != null))) return;
        java.util.List<AbstractWidget> all = net.fabricmc.fabric.api.client.screen.v1.Screens.getButtons(s);
        if (button == null || on != s || !all.contains(button)) {
            button = multi
                    ? Button.builder(Component.literal("Realms"), b -> G.openRealms(s)).width(70).build()
                    : Button.builder(Component.literal(realm != null ? "Rejoin Realm" : "Rejoin"), b -> again()).width(200).build();
            on = s;
            all.add(button);
        }
        place(s);
    }

    /** Keeps the button in its place, also when the window changes size. */
    public static void place(Screen s) {
        if (button == null || on != s) return;
        if (!(s instanceof DisconnectedScreen)) { button.setPosition(s.width - 78, 6); return; }
        int low = 0;
        for (AbstractWidget w : net.fabricmc.fabric.api.client.screen.v1.Screens.getButtons(s))
            if (w != button && w instanceof Button) low = Math.max(low, w.getY() + w.getHeight());
        button.setPosition(s.width / 2 - 100, Math.min(low + 4, s.height - 22));
    }

    private static void again() {
        net.minecraft.client.Minecraft mc = com.openclient.compat.Minecraft.real();
        Screen back = new JoinMultiplayerScreen(new TitleScreen());
        if (realm != null) com.mojang.realmsclient.RealmsMainScreen.play(realm, new com.mojang.realmsclient.RealmsMainScreen(back));
        else if (server != null) net.minecraft.client.gui.screens.ConnectScreen.startConnecting(back, mc,
                net.minecraft.client.multiplayer.resolver.ServerAddress.parseString(server.ip), server, false, null);
    }
}
