package com.openclient;

import com.openclient.compat.Minecraft;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityAttachment;
import net.minecraft.world.entity.player.Player;

/** Our name tags: Bedwars star and ping on players, your own tag in third person (with your star and rank), size and score line. */
public final class NameTags {
    private NameTags() {}

    /** Your own tag for the previews: your real name (or nickname) with your star and rank. tags: with what Name Tags adds. A star or ping that isn't known yet gets an example number. */
    static String previewText(boolean tags) {
        Minecraft mc = Minecraft.getMinecraft();
        Module m = Registry.nametags, g = Registry.nickMod.parent;
        boolean all = !tags || g == null || g.isOnSelf();                // in Name and Rank you also see it while it is off
        String real = mc.getSession().getUsername(), full = Minecraft.real().player == null ? real : G.legacy(Minecraft.real().player.getDisplayName()), nick = all && Registry.nickMod.isOnSelf() ? Registry.nickMod.getS("name").trim().replace('&', '\u00a7') : "";
        String mine = all && Registry.stars.isOnSelf() ? Stars.look() : "", rank = all && Registry.ranks.isOnSelf() ? Ranks.look() : "";
        int at = full.lastIndexOf(real);
        String pre = rank.length() > 0 ? rank + " " + Ranks.nameColor() : at > 0 && (nick.length() == 0 || m.getB("keeprank")) ? full.substring(0, at) : "";
        net.minecraft.client.Minecraft now = Minecraft.real();
        net.minecraft.client.multiplayer.PlayerInfo info = now.player == null || now.getConnection() == null ? null : now.getConnection().getPlayerInfo(now.player.getUUID());
        int star = info == null ? -1 : Bedwars.star(now.player.getUUID(), info, key()), ping = info == null ? 0 : info.getLatency();
        StringBuilder sb = new StringBuilder();
        if (mine.length() > 0) sb.append(mine).append(' ');
        else if (tags && m.getB("star")) sb.append(Bedwars.format(star >= 0 ? star : 120)).append(' ');
        sb.append(pre).append(nick.length() == 0 ? real : rank.length() > 0 ? nick.replaceAll("\u00a7[0-9a-fr]", "") : nick);
        if (tags && m.getB("ping")) sb.append(' ').append(pingText(ping > 0 ? ping : 45));
        return sb.toString();
    }

    private static String pingText(int ms) {
        String c = ms < 80 ? "§a" : (ms < 160 ? "§e" : "§c");
        if (Registry.colorblind != null && Registry.colorblind.isOn()) c = ms < 80 ? "§b" : (ms < 160 ? "§e" : "§d");
        return c + ms + "ms§r";
    }

    private static boolean on() { return Registry.nametags != null && Registry.nametags.isOn(); }

    /** Called after Minecraft fills in a player's render state: we change the text of the tag. */
    public static void extract(Entity e, AvatarRenderState st) {
        if (!(e instanceof Player p)) return;
        net.minecraft.client.Minecraft mc = Minecraft.real();
        if (mc.player == null) return;
        Module m = Registry.nametags;
        boolean self = p == mc.player;
        if (self) {
            boolean want = (on() && m.getB("self")) || SelfName.active();
            if (!want || mc.options.getCameraType().isFirstPerson() || mc.gui.screen() != null || p.isInvisible()) return;
            String real = p.getGameProfile().name();
            String full = G.legacy(p.getDisplayName());
            String name = SelfName.apply(full, real, real, Registry.nick() == null || m.getB("keeprank"));
            StringBuilder sb = new StringBuilder();
            boolean mineStar = Stars.text().length() > 0;
            if (on() && m.getB("star") && !mineStar) {
                int star = Bedwars.star(p.getUUID(), mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(p.getUUID()), key());
                if (star >= 0) sb.append(Bedwars.format(star)).append(' ');
            }
            sb.append(name);
            appendPing(sb, p);
            st.nameTag = Nick.apply(Component.literal(sb.toString()));
            if (st.nameTagAttachment == null) st.nameTagAttachment = p.getAttachments().getNullable(EntityAttachment.NAME_TAG, 0, p.getYRot(0f));
            if (on() && !m.getB("under")) st.scoreText = null;
            return;
        }
        if (!on() || st.nameTag == null || !VisualMods.realPlayer(p)) return;
        if (p.distanceToSqr(mc.player) > 64.0 * 64.0) return;
        StringBuilder sb = new StringBuilder();
        if (m.getB("star")) {
            int star = Bedwars.star(p.getUUID(), mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(p.getUUID()), key());
            if (star >= 0) sb.append(Bedwars.format(star)).append(' ');
        }
        boolean ping = m.getB("ping") && mc.getConnection() != null && mc.getConnection().getPlayerInfo(p.getUUID()) != null
                && mc.getConnection().getPlayerInfo(p.getUUID()).getLatency() > 0;
        if (sb.length() > 0 || ping) {
            sb.append(G.legacy(st.nameTag));
            appendPing(sb, p);
            st.nameTag = Component.literal(sb.toString());
        }
        if (!m.getB("under")) st.scoreText = null;
    }

    private static void appendPing(StringBuilder sb, Player p) {
        Module m = Registry.nametags;
        net.minecraft.client.Minecraft mc = Minecraft.real();
        if (!on() || !m.getB("ping") || mc.getConnection() == null) return;
        net.minecraft.client.multiplayer.PlayerInfo info = mc.getConnection().getPlayerInfo(p.getUUID());
        if (info != null && info.getLatency() > 0) sb.append(' ').append(pingText(info.getLatency()));
    }

    private static String key() {
        return StatsOverlay.apiKey();
    }

    /** Size: tags are scaled around the point above the head. */
    public static float scale() { return on() ? Registry.nametags.getF("scale") : 1f; }
}
