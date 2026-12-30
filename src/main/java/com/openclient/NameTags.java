package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.scoreboard.Score;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.opengl.GL11;

/** Our own name tags: can show Bedwars star and ping, change size and background. */
public class NameTags {
    private static final java.nio.FloatBuffer MATRIX = org.lwjgl.BufferUtils.createFloatBuffer(16);   // reused (was a new buffer for every tag, every frame)

    private static final float[] VIEW = new float[16];
    private static int viewFrame = -1;

    /** Your own tag for the previews: your real name (or nickname) with your star and rank. tags: with what Name Tags adds. A star or ping that isn't known yet gets an example number. */
    static String previewText(boolean tags) {
        Minecraft mc = Minecraft.getMinecraft();
        Module m = Registry.nametags, g = Registry.nickMod.parent;
        boolean all = !tags || g == null || g.isOnSelf();                // in Name and Rank you also see it while it is off
        String real = mc.getSession().getUsername(), full = mc.thePlayer == null ? real : net.minecraft.scoreboard.ScorePlayerTeam.formatPlayerName(mc.thePlayer.getTeam(), real), nick = all && Registry.nickMod.isOnSelf() ? Registry.nickMod.getS("name").trim().replace('&', '\u00a7') : "";
        String mine = all && Registry.stars.isOnSelf() ? Stars.look() : "", rank = all && Registry.ranks.isOnSelf() ? Ranks.look() : "";
        int at = full.lastIndexOf(real);
        String pre = rank.length() > 0 ? rank + " " + Ranks.nameColor() : at > 0 && (nick.length() == 0 || m.getB("keeprank")) ? full.substring(0, at) : "";
        NetworkPlayerInfo info = mc.thePlayer == null || mc.getNetHandler() == null ? null : mc.getNetHandler().getPlayerInfo(mc.thePlayer.getUniqueID());
        int star = info == null ? -1 : Bedwars.star(mc.thePlayer.getUniqueID(), info, StatsOverlay.apiKey()), ping = info == null ? 0 : info.getResponseTime();
        StringBuilder sb = new StringBuilder();
        if (mine.length() > 0) sb.append(mine).append(' ');
        else if (tags && m.getB("star")) sb.append(Bedwars.format(star >= 0 ? star : 120)).append(' ');
        sb.append(pre).append(nick.length() == 0 ? real : rank.length() > 0 ? nick.replaceAll("\u00a7[0-9a-fr]", "") : nick);
        if (tags && m.getB("ping")) sb.append(' ').append(pingText(ping > 0 ? ping : 45));
        return sb.toString();
    }

    private static String pingText(int ms) {
        String c = ms < 80 ? "§a" : (ms < 160 ? "§e" : "§c");
        return c + ms + "ms§r";
    }

    @SubscribeEvent
    public void onSpecials(RenderLivingEvent.Specials.Pre e) {
        Module m = Registry.nametags;
        if (!m.isOn() || !(e.entity instanceof EntityPlayer)) return;
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayer p = (EntityPlayer) e.entity;
        if (p == mc.thePlayer || mc.getRenderViewEntity() == null) return;
        if (!Render3D.isRealPlayer(p)) return;           // NPCs keep the normal game tag
        if (p.getDistanceSqToEntity(mc.getRenderViewEntity()) > 64.0 * 64.0) return;
        e.setCanceled(true);   // we draw the tag ourselves
        drawTag(p, e.x, e.y, e.z, false);
    }

    /** Minecraft never draws your OWN tag, so we draw it after your model (only in 3rd person). */
    @SubscribeEvent
    public void onSelf(RenderPlayerEvent.Post e) {
        Module m = Registry.nametags;
        Minecraft mc = Minecraft.getMinecraft();
        if (!m.isOn() || !m.getB("self") || e.entityPlayer != mc.thePlayer) return;
        if (mc.gameSettings.thirdPersonView == 0 || mc.currentScreen != null) return;
        drawTag(e.entityPlayer, e.x, e.y, e.z, true);
    }

    private void drawTag(EntityPlayer p, double px, double py, double pz, boolean self) {
        Module m = Registry.nametags;
        Minecraft mc = Minecraft.getMinecraft();
        String nick = self ? Registry.nick() : null;
        String full = p.getDisplayName().getFormattedText();
        String name = full;
        boolean mineStar = false;
        if (self) {                                                   // your own name: [star] [rank] name (or nickname)
            full = net.minecraft.scoreboard.ScorePlayerTeam.formatPlayerName(p.getTeam(), p.getName());   // team look, without our nickname
            name = SelfName.apply(full, p.getName(), nick != null ? nick : p.getName(), nick == null || m.getB("keeprank"));
            mineStar = Stars.text().length() > 0;
        }
        if (nick != null && !self) {
            String prefix = "";
            if (m.getB("keeprank")) {
                int idx = full.lastIndexOf(p.getName());
                if (idx > 0) prefix = full.substring(0, idx);
            }
            name = prefix + nick;
        }
        boolean logo = false;   // OpenClient has no logo badge
        int lw = logo ? 15 : 0;
        NetworkPlayerInfo info = mc.getNetHandler() == null ? null : mc.getNetHandler().getPlayerInfo(p.getUniqueID());
        StringBuilder sb = new StringBuilder();
        if (m.getB("star") && !mineStar) {
            int star = Bedwars.star(p.getUniqueID(), info, StatsOverlay.apiKey());
            if (star >= 0) sb.append(Bedwars.format(star)).append(' ');
        }
        sb.append(name);
        if (m.getB("ping") && info != null && info.getResponseTime() > 0) {
            sb.append(' ').append(pingText(info.getResponseTime()));
        }
        String text = sb.toString();

        String under = null;
        if (m.getB("under") && p.getDistanceSqToEntity(mc.getRenderViewEntity()) < 100.0) {
            Scoreboard sc = p.getWorldScoreboard();
            ScoreObjective o = sc.getObjectiveInDisplaySlot(2);
            if (o != null) {
                Score s = sc.getValueFromObjective(p.getName(), o);
                under = s.getScorePoints() + " " + o.getDisplayName();
            }
        }

        FontRenderer fr = mc.fontRendererObj;
        float scale = 0.016666668F * 1.6F * m.getF("scale");
        boolean sneak = p.isSneaking();
        GlStateManager.pushMatrix();
        float ty = (float) py + CustomModel.topBlocks(p, p.height) + 0.5F - (sneak ? 0.25F : 0F);
        java.nio.FloatBuffer fb = MATRIX;
        ((java.nio.Buffer) fb).clear();
        if (!self && mc.currentScreen == null) {
            // other players: read the camera matrix ONCE per frame (asking the graphics card for it for every tag was very slow in busy lobbies)
            if (viewFrame != OpenClient.frameNo) {
                GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, fb);
                fb.get(VIEW);
                ((java.nio.Buffer) fb).clear();
                viewFrame = OpenClient.frameNo;
            }
            float X = (float) px, Z = (float) pz;
            for (int i = 0; i < 16; i++) fb.put(i, (i % 5 == 0) ? 1f : 0f);       // identity: always face the screen
            fb.put(12, VIEW[0] * X + VIEW[4] * ty + VIEW[8] * Z + VIEW[12]);
            fb.put(13, VIEW[1] * X + VIEW[5] * ty + VIEW[9] * Z + VIEW[13]);
            fb.put(14, VIEW[2] * X + VIEW[6] * ty + VIEW[10] * Z + VIEW[14]);
            fb.put(15, VIEW[3] * X + VIEW[7] * ty + VIEW[11] * Z + VIEW[15]);
        } else {
            GlStateManager.translate((float) px, ty, (float) pz);
            GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, fb);
            fb.put(0, 1f); fb.put(1, 0f); fb.put(2, 0f);
            fb.put(4, 0f); fb.put(5, 1f); fb.put(6, 0f);
            fb.put(8, 0f); fb.put(9, 0f); fb.put(10, 1f);
        }
        GL11.glNormal3f(0.0F, 1.0F, 0.0F);
        ((java.nio.Buffer) fb).rewind();
        GL11.glLoadMatrix(fb);
        GlStateManager.scale(scale, -scale, scale);
        GlStateManager.disableLighting();
        GlStateManager.depthMask(false);
        if (!sneak) GlStateManager.disableDepth();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);

        int w = (fr.getStringWidth(text) + lw) / 2;
        int tx = -w + lw;
        if (m.getB("bg")) {
            GlStateManager.disableTexture2D();
            Tessellator t = Tessellator.getInstance();
            WorldRenderer wr = t.getWorldRenderer();
            wr.begin(7, DefaultVertexFormats.POSITION_COLOR);
            wr.pos(-w - 2, -1, 0).color(0f, 0f, 0f, 0.3f).endVertex();
            wr.pos(-w - 2, 9, 0).color(0f, 0f, 0f, 0.3f).endVertex();
            wr.pos(w + 2, 9, 0).color(0f, 0f, 0f, 0.3f).endVertex();
            wr.pos(w + 2, -1, 0).color(0f, 0f, 0f, 0.3f).endVertex();
            t.draw();
            GlStateManager.enableTexture2D();
        }
        boolean shadow = m.getB("shadow");
        if (!sneak) fr.drawString(text, tx, 0, 0x20FFFFFF, shadow);
        GlStateManager.depthMask(true);
        fr.drawString(text, tx, 0, sneak ? 0x20FFFFFF : 0xFFFFFFFF, shadow);
        if (under != null) {
            int uw = fr.getStringWidth(under) / 2;
            fr.drawString(under, -uw, 10, 0xFFFFFFFF, shadow);
        }
        GlStateManager.enableDepth();
        GlStateManager.enableLighting();
        GlStateManager.disableBlend();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.popMatrix();
    }
}
