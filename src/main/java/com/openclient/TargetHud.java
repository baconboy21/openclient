package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.util.MovingObjectPosition;

/** Panel with the name, health and distance of whoever you are looking at (or just looked at). */
public class TargetHud extends HudElement {
    private EntityLivingBase target;
    private long lastSeen = 0L;
    private float shownHp = -1f;

    public TargetHud() {
        super("targethud", "Target HUD", false, 0.42f, 0.58f);
        cat("Visual");
        bool("dist", "Show distance", true);
        bool("bar", "Show health bar", true);
        cycle("gmode", "Game type", new String[]{"Solos (show everyone but me)", "Teams 2v2 / 3v3 / 4v4 (hide my teammates)"}, 0);
        bool("realonly", "Only real players (hide NPCs / shopkeepers / mobs)", true);
        cycle("hpmode", "Health scale", new String[]{"20 (default, HP)", "10 (hearts)"}, 0);
        num("hold", "Keep showing after you look away (seconds)", 0f, 5f, 0.5f, 2f);
        section("GENERAL");
        bool("rainbow", "Rainbow text", false);
        section("SETTINGS");
        textOptions();
        bgOptions();
    }

    public void draw(Minecraft mc, boolean preview) {
        String name;
        float hp, max, dist;
        if (preview || mc.thePlayer == null) {
            name = "SomePlayer"; hp = 14f; max = 20f; dist = 3.4f; shownHp = hp;
        } else {
            long now = System.currentTimeMillis();
            MovingObjectPosition mop = mc.objectMouseOver;
            if (mop != null && mop.typeOfHit == MovingObjectPosition.MovingObjectType.ENTITY) {
                Entity en = mop.entityHit;
                if (en instanceof EntityLivingBase && en != mc.thePlayer && accept(mc, (EntityLivingBase) en)) {
                    if (en != target) shownHp = -1f;
                    target = (EntityLivingBase) en;
                    lastSeen = now;
                }
            }
            if (target != null && !accept(mc, target)) target = null;
            if (target == null || target.isDead || now - lastSeen > (long) (getF("hold") * 1000f)) {
                target = null; w = 0; h = 0; return;
            }
            name = target.getDisplayName().getUnformattedText();
            max = Math.max(1f, target.getMaxHealth());
            hp = Math.min(readHealth(mc, target), 1000f);
            if (hp > max) max = hp;
            dist = mc.thePlayer.getDistanceToEntity(target);
            if (shownHp < 0f) shownHp = hp;
            shownHp += (hp - shownHp) * 0.15f;
        }
        HF f = font();
        boolean sh = getB("shadow");
        boolean hearts = getI("hpmode") == 1;
        String line2 = hearts
            ? String.format("%.1f / %.0f hearts", hp / 2f, max / 2f)
            : String.format("%.1f / %.0f HP", hp, max);
        if (hearts) line2 += String.format("  (-%.1f)", Math.max(0f, (max - hp) / 2f));
        if (getB("dist")) line2 += String.format("   %.1fm", dist);
        float fh = f.height();
        w = (int) Math.max(100f, Math.max(f.width(name), f.width(line2)) + 16f);
        h = (int) (6 + fh + 3 + fh + 5 + (getB("bar") ? 7 : 0));
        if (getB("bg")) drawBox(0, 0, w, h, bgColor());
        int tc = color();
        f.draw(name, 8, 6, tc, sh);
        f.draw(line2, 8, 6 + fh + 3, (getB("rainbow") || tuRainbow()) ? tc : 0xFFB8B0D0, sh);
        if (getB("bar")) {
            float frac = Math.min(1f, Math.max(0f, shownHp / max));
            int bw = w - 16, by = h - 8;
            Gui.drawRect(8, by, 8 + bw, by + 3, 0xFF2A1F40);
            int col = frac > 0.6f ? 0xFF2ECC71 : frac > 0.3f ? 0xFFE0A030 : 0xFFE04040;
            Gui.drawRect(8, by, 8 + (int) (bw * frac), by + 3, col);
        }
    }

    private boolean accept(Minecraft mc, EntityLivingBase e) {
        if (getB("realonly")) {
            if (!(e instanceof EntityPlayer)) return false;
            // NPCs are not in the tab list, and their fake UUID is not version 4
            if (mc.getNetHandler() == null || mc.getNetHandler().getPlayerInfo(e.getUniqueID()) == null) return false;
            if (e.getUniqueID().version() != 4) return false;
        }
        if (getI("gmode") == 1 && e instanceof EntityPlayer) {
            if (e.isOnSameTeam(mc.thePlayer)) return false;
            // backup: same name color (team color) as me
            String a = teamColor(e.getDisplayName().getFormattedText());
            String b = teamColor(mc.thePlayer.getDisplayName().getFormattedText());
            if (a != null && a.equals(b)) return false;
        }
        return true;
    }

    private static String teamColor(String f) {
        int i = f.indexOf('\u00a7');
        while (i >= 0 && i + 1 < f.length()) {
            char c = Character.toLowerCase(f.charAt(i + 1));
            if ("0123456789abcdef".indexOf(c) >= 0) return String.valueOf(c);
            i = f.indexOf('\u00a7', i + 1);
        }
        return null;
    }

    /** Health the server shows under the name (most exact on Hypixel); falls back to the entity health. */
    private float readHealth(Minecraft mc, EntityLivingBase e) {
        try {
            if (e instanceof EntityPlayer && mc.theWorld != null) {
                Scoreboard sb = mc.theWorld.getScoreboard();
                ScoreObjective o = sb.getObjectiveInDisplaySlot(2);
                if (o != null && sb.getObjectivesForEntity(e.getName()).containsKey(o)) {
                    int v = sb.getValueFromObjective(e.getName(), o).getScorePoints();
                    if (v > 0 && v <= 1000) return (float) v;
                }
            }
        } catch (Throwable ignored) {}
        float h = e.getHealth();
        return h;
    }
}
