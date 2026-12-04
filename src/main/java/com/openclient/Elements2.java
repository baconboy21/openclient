package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraftforge.fml.relauncher.ReflectionHelper;

import java.lang.management.ManagementFactory;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/** The newer HUD elements: break progress, jump reset, clock, CPU. */
public final class Elements2 {
    private Elements2() {}

    // shared state, filled in by OpenClient's tick
    public static float breakProgress = 0f;
    public static String jumpResult = "-";
    public static int jumpHits = 0, jumpTotal = 0;
    private static float cpu = 0f;
    private static long cpuAt = 0;

    public static float readBreak(Minecraft mc) {
        try {
            Object v = ReflectionHelper.getPrivateValue(net.minecraft.client.multiplayer.PlayerControllerMP.class,
                    mc.playerController, "curBlockDamageMP", "field_78770_f");
            return ((Float) v).floatValue();
        } catch (Throwable t) {
            return 0f;
        }
    }

    // ---- block break tracking (for the in-world display) ----
    public static net.minecraft.util.BlockPos breakPos = null;
    public static float breakRate = 0f;          // progress per second
    private static float lastP = 0f;
    private static long lastT = 0;
    private static long lastActive = 0;

    public static void trackBreak(Minecraft mc) {
        long now = System.currentTimeMillis();
        float p = breakProgress;
        if (p > 0.001f && mc.objectMouseOver != null
                && mc.objectMouseOver.typeOfHit == net.minecraft.util.MovingObjectPosition.MovingObjectType.BLOCK) {
            net.minecraft.util.BlockPos bp = mc.objectMouseOver.getBlockPos();
            if (breakPos == null || !breakPos.equals(bp)) { breakPos = bp; breakRate = 0f; lastP = p; lastT = now; }
            else if (now - lastT >= 150 && p > lastP) {
                float inst = (p - lastP) / ((now - lastT) / 1000f);
                breakRate = breakRate <= 0f ? inst : breakRate * 0.6f + inst * 0.4f;
                lastP = p; lastT = now;
            } else if (p < lastP) { lastP = p; lastT = now; }
            lastActive = now;
        } else if (now - lastActive > 200) {
            breakPos = null; breakRate = 0f;
        }
    }

    public static class BreakProgress extends HudElement {
        public BreakProgress() {
            super("breakprogress", "Break Block Progress", false, 0.42f, 0.56f);
            cat("Mechanic");
            bool("world", "Show inside the block", true);
            bool("hud", "Show bar on screen", false);
            bool("percent", "Show percent / time left", true);
            bool("outline", "Show colored outline", false);
            col("ocolor", "Outline color", 0x3D5AFE);
        }
        public void draw(Minecraft mc, boolean preview) {
            float p = preview ? 0.6f : breakProgress;
            if (!preview && (p <= 0.001f || !getB("hud"))) { w = 0; h = 0; return; }
            w = 80; h = 14;
            if (getB("bg")) Gui.drawRect(0, 0, w, h, 0x90000000);
            Gui.drawRect(2, 2, 2 + (int) ((w - 4) * Math.min(1f, p)), h - 2, color() & 0xCCFFFFFF);
            if (getB("percent")) {
                String s = (int) (p * 100) + "%";
                FontRenderer fr = mc.fontRendererObj;
                fr.drawStringWithShadow(s, (w - fr.getStringWidth(s)) / 2, 3, 0xFFFFFFFF);
            }
        }
    }

    public static class JumpReset extends TextHud {
        public JumpReset() {
            super("jumpreset", "Jump Reset Counter", false, 0.01f, 0.46f);
            cat("Mechanic");
            bool("stats", "Show hit count", true);
        }
        protected List<String> lines(Minecraft mc, boolean preview) {
            List<String> l = new ArrayList<String>();
            l.add("Jump Reset: " + (preview ? "§aHit" : jumpResult));
            if (getB("stats")) l.add((preview ? 7 : jumpHits) + "/" + (preview ? 10 : jumpTotal) + " reset");
            return l;
        }
    }

    public static class Clock extends TextHud {
        public Clock() {
            super("clock", "Clock", false, 0.01f, 0.51f);
            cat("HUD");
            bool("h24", "24-hour time", false);
            bool("sec", "Show seconds", false);
        }
        protected List<String> lines(Minecraft mc, boolean p) {
            String f = getB("h24") ? "HH:mm" : "h:mm";
            if (getB("sec")) f += ":ss";
            if (!getB("h24")) f += " a";
            return list(new SimpleDateFormat(f).format(new Date()));
        }
    }

    public static class Cpu extends TextHud {
        public Cpu() {
            super("cpu", "CPU Usage", false, 0.01f, 0.56f);
            cat("HUD");
        }
        protected List<String> lines(Minecraft mc, boolean p) {
            long now = System.currentTimeMillis();
            if (now - cpuAt > 1000L) {
                cpuAt = now;
                try {
                    java.lang.management.OperatingSystemMXBean b = ManagementFactory.getOperatingSystemMXBean();
                    if (b instanceof com.sun.management.OperatingSystemMXBean) {
                        double v = ((com.sun.management.OperatingSystemMXBean) b).getSystemCpuLoad();
                        if (v >= 0) cpu = (float) (v * 100.0);
                    }
                } catch (Throwable t) { /* leave old value */ }
            }
            return list("CPU: " + Math.round(cpu) + "%");
        }
    }

    /** Just the number: how many blocks you are below the Height Limit module's limit. Move it anywhere in the HUD editor. */
    public static class HeightLeft extends TextHud {
        public HeightLeft() {
            super("heightleft", "Height Limit Number", true, 0.47f, 0.56f);
            cat("HUD");
            note = "Shows only the number of blocks you are from the height limit (set the limit in the Height Limit module). Drag it anywhere in HUD Layout; the usual text options (color, size, shadow, background) work too.";
        }
        protected List<String> lines(Minecraft mc, boolean preview) {
            Module hl = Registry.heightLimit;
            if (mc.thePlayer == null || hl == null) return preview ? list("15") : null;
            if (!hl.isOn()) return preview ? list("15") : null;
            return list(String.valueOf((int) Math.floor(hl.getF("limit") - mc.thePlayer.posY)));
        }
    }
}
