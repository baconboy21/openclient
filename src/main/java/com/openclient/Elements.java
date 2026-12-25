package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.resources.ResourcePackRepository;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.scoreboard.Score;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.util.EnumChatFormatting;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.List;

/** Every HUD element lives here. */
public class Elements {
    // ---------- shared click tracking ----------
    private static final Deque<Long> L = new ArrayDeque<Long>();
    private static final Deque<Long> R = new ArrayDeque<Long>();
    private static boolean lw = false, rw = false;

    public static void poll() {
        // clicks are counted by CpsEvents (every mouse event, so very fast clicks are not missed)
    }

    /** Called for every click the game receives. */
    public static void click(int button) {
        long now = System.currentTimeMillis();
        if (button == 0) L.add(now);
        else if (button == 1) R.add(now);
    }

    /** Left clicks in the last second (used by the line above the tab list). */
    public static int leftCps() { return cps(L); }

    private static int cps(Deque<Long> q) {
        long cut = System.currentTimeMillis() - 1000;
        while (!q.isEmpty() && q.peekFirst() < cut) q.pollFirst();
        return q.size();
    }

    // ---------- shared combo / reach info (filled in by OpenClient) ----------
    public static int combo = 0;
    public static long lastHit = 0;
    public static double reach = -1;

    // ================= simple text elements =================
    public static class Fps extends TextHud {
        public Fps() { super("fps", "FPS", true, 0.01f, 0.01f); }
        protected List<String> lines(Minecraft mc, boolean p) { return list("FPS: " + Minecraft.getDebugFPS()); }
    }

    public static class Cps extends TextHud {
        public Cps() {
            super("cps", "CPS", true, 0.01f, 0.06f);
            bool("right", "Show right click too", true);
        }
        protected List<String> lines(Minecraft mc, boolean p) {
            String s = "CPS: " + cps(L);
            if (getB("right")) s += " | " + cps(R);
            return list(s);
        }
    }

    public static class Coords extends TextHud {
        public Coords() {
            super("coords", "Coordinates", true, 0.01f, 0.11f);
            bool("dir", "Show direction", false);
        }
        protected List<String> lines(Minecraft mc, boolean p) {
            if (mc.thePlayer == null) return list("XYZ: 0 64 0");
            String s = String.format("XYZ: %.0f %.0f %.0f", mc.thePlayer.posX, mc.thePlayer.posY, mc.thePlayer.posZ);
            if (getB("dir")) s += " (" + mc.thePlayer.getHorizontalFacing().getName() + ")";
            return list(s);
        }
    }

    public static class Ping extends TextHud {
        public Ping() { super("ping", "Ping", false, 0.01f, 0.16f); }
        protected List<String> lines(Minecraft mc, boolean p) {
            int ping = 0;
            if (mc.thePlayer != null && mc.getNetHandler() != null) {
                NetworkPlayerInfo info = mc.getNetHandler().getPlayerInfo(mc.thePlayer.getUniqueID());
                if (info != null) ping = info.getResponseTime();
            }
            return list("Ping: " + ping + " ms");
        }
    }

    public static class Mem extends TextHud {
        public Mem() { super("mem", "Memory Usage", false, 0.01f, 0.21f); }
        protected List<String> lines(Minecraft mc, boolean p) {
            Runtime rt = Runtime.getRuntime();
            long max = rt.maxMemory() / 1048576L;
            long used = (rt.totalMemory() - rt.freeMemory()) / 1048576L;
            return list("Mem: " + used + "/" + max + " MB (" + (used * 100 / Math.max(1, max)) + "%)");
        }
    }

    public static class Playtime extends TextHud {
        public Playtime() { super("playtime", "Playtime", false, 0.01f, 0.26f); }
        protected List<String> lines(Minecraft mc, boolean p) {
            long s = (System.currentTimeMillis() - OpenClient.sessionStart) / 1000L;
            return list(String.format("Playtime: %02d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60));
        }
    }

    public static class Day extends TextHud {
        public Day() { super("day", "Day Counter", false, 0.01f, 0.31f); }
        protected List<String> lines(Minecraft mc, boolean p) {
            long day = mc.theWorld == null ? 1 : mc.theWorld.getWorldTime() / 24000L + 1;
            return list("Day " + day);
        }
    }

    public static class ComboHud extends TextHud {
        public ComboHud() { super("combo", "Combo Counter", false, 0.01f, 0.36f); }
        protected List<String> lines(Minecraft mc, boolean preview) {
            return list("Combo: " + (preview ? 3 : combo));
        }
    }

    public static class ReachHud extends TextHud {
        public ReachHud() {
            super("reach", "Reach Display", false, 0.01f, 0.41f);
            bool("colors", "Color the number by distance (green close, yellow far, red very far)", false);
        }
        private String col(double r) {
            if (!getB("colors")) return "";
            return r < 2.5 ? Palette.goodCode() : r < 2.9 ? Palette.okayCode() : Palette.badCode();
        }
        protected List<String> lines(Minecraft mc, boolean preview) {
            if (preview) return list("Reach: " + col(2.91) + "2.91" + (getB("colors") ? "\u00a7r" : "") + " blocks");
            if (reach < 0) return list("Reach: -");
            return list("Reach: " + col(reach) + String.format("%.2f", reach) + (getB("colors") ? "\u00a7r" : "") + " blocks");
        }
    }

    public static class Saturation extends TextHud {
        public Saturation() {
            super("saturation", "Saturation", false, 0.01f, 0.46f);
            bool("colorize", "Color by level", true);
        }
        protected List<String> lines(Minecraft mc, boolean preview) {
            float s = (mc.thePlayer == null || preview) ? 12.4f : mc.thePlayer.getFoodStats().getSaturationLevel();
            String c = "";
            if (getB("colorize")) c = s >= 10f ? "\u00a7a" : (s >= 4f ? "\u00a7e" : "\u00a7c");
            return list("Saturation: " + c + String.format("%.1f", s));
        }
    }

    public static class PackHud extends HudElement {
        private net.minecraft.util.ResourceLocation defaultIcon;
        private boolean triedDefault = false;

        public PackHud() {
            super("pack", "Pack Display", false, 0.995f, 0.93f);
            rightAnchor = true;
            textOptions();
            bgOptions();
        }

        private boolean bindDefaultIcon(Minecraft mc) {
            if (!triedDefault) {
                triedDefault = true;
                try {
                    java.awt.image.BufferedImage img = mc.mcDefaultResourcePack.getPackImage();
                    if (img != null) {
                        defaultIcon = mc.getTextureManager().getDynamicTextureLocation("ocdefaultpack",
                                new net.minecraft.client.renderer.texture.DynamicTexture(img));
                    }
                } catch (Throwable t) { /* no icon, just text */ }
            }
            if (defaultIcon == null) return false;
            mc.getTextureManager().bindTexture(defaultIcon);
            return true;
        }

        public void draw(Minecraft mc, boolean preview) {
            List<ResourcePackRepository.Entry> es = mc.getResourcePackRepository().getRepositoryEntries();
            ResourcePackRepository.Entry top = es.isEmpty() ? null : es.get(es.size() - 1);
            String nm = top == null ? "Default" : top.getResourcePackName();
            if (nm.toLowerCase().endsWith(".zip")) nm = nm.substring(0, nm.length() - 4);
            HF f = font();
            int icon = 20;
            w = icon + 16 + (int) f.width(nm);
            h = icon + 8;
            if (getB("bg")) drawBox(0, 0, w, h, bgColor());
            boolean ok;
            if (top != null) {
                top.bindTexturePackIcon(mc.getTextureManager());
                ok = true;
            } else {
                ok = bindDefaultIcon(mc);
            }
            if (ok) {
                GlStateManager.enableBlend();
                GlStateManager.color(1f, 1f, 1f, 1f);
                Gui.drawModalRectWithCustomSizedTexture(5, 4, 0f, 0f, icon, icon, (float) icon, (float) icon);
            }
            f.draw(nm, icon + 11, (h - f.height()) / 2f, color(), getB("shadow"));
        }
    }

    public static class ToggleState extends TextHud {
        public ToggleState() {
            super("togglestate", "Sprint/Sneak Status", false, 0.01f, 0.56f);
            opt("brackets").defBool = true;
        }
        protected List<String> lines(Minecraft mc, boolean preview) {
            if (preview) return list("Sprinting (Toggled)");
            if (OpenClient.sneakToggled) return list("Sneaking (Toggled)");
            if (Registry.toggleSprint.isOn()) return list("Sprinting (Toggled)");
            return null;
        }
    }

    public static class Potions extends TextHud {
        private static final net.minecraft.client.gui.Gui GUI = new net.minecraft.client.gui.Gui();
        private static final net.minecraft.util.ResourceLocation INV = new net.minecraft.util.ResourceLocation("textures/gui/container/inventory.png");

        public Potions() {
            super("potions", "Potion Effects", true, 0.01f, 0.45f);
            bool("icons", "Show the effect icons (Minecraft's own)", true);
        }

        /** [MC] look: icon on the left, name and time next to it, one gray box. */
        @Override
        public void draw(Minecraft mc, boolean preview) {
            if (!mcStyle() && !getB("icons")) { super.draw(mc, preview); return; }
            List<String> top = new ArrayList<String>(), bot = new ArrayList<String>();
            List<Integer> icon = new ArrayList<Integer>();
            if (preview) {
                top.add("Speed II"); bot.add("0:42"); icon.add(0);
                top.add("Strength"); bot.add("1:10"); icon.add(4);
            } else if (mc.thePlayer != null) {
                for (Object o : mc.thePlayer.getActivePotionEffects()) {
                    PotionEffect pe = (PotionEffect) o;
                    String name = I18n.format(pe.getEffectName());
                    if (pe.getAmplifier() > 0) name += " " + (pe.getAmplifier() + 1);
                    top.add(name);
                    bot.add(Potion.getDurationString(pe));
                    Potion p = Potion.potionTypes[pe.getPotionID()];
                    icon.add(p != null && p.hasStatusIcon() ? p.getStatusIconIndex() : -1);
                }
            }
            if (top.isEmpty()) { w = 0; h = 0; return; }
            HF f = font();
            float mw = 0;
            for (int i = 0; i < top.size(); i++) mw = Math.max(mw, Math.max(f.width(top.get(i)), f.width(bot.get(i))));
            w = (int) Math.ceil(mw) + 30;
            h = top.size() * 22 + 2;
            if (mcStyle()) net.minecraft.client.gui.Gui.drawRect(0, 0, w, h, 0x90606068); else drawBox(0, 0, w, h, bgColor());
            int col = color();
            for (int i = 0; i < top.size(); i++) {
                int y = 2 + i * 22;
                int ic = icon.get(i);
                if (ic >= 0) {
                    GlStateManager.color(1f, 1f, 1f, 1f);
                    mc.getTextureManager().bindTexture(INV);
                    GUI.drawTexturedModalRect(3, y, ic % 8 * 18, 198 + ic / 8 * 18, 18, 18);
                }
                f.draw(top.get(i), 25, y + 1, col, true);
                f.draw(bot.get(i), 25, y + 10, col, true);
            }
        }
        protected List<String> lines(Minecraft mc, boolean preview) {
            if (preview) return list("Speed II 0:42", "Strength 1:10");
            if (mc.thePlayer == null) return null;
            List<String> out = new ArrayList<String>();
            for (Object o : mc.thePlayer.getActivePotionEffects()) {
                PotionEffect e = (PotionEffect) o;
                String name = I18n.format(e.getEffectName());
                if (e.getAmplifier() > 0) name += " " + (e.getAmplifier() + 1);
                out.add(name + " " + Potion.getDurationString(e));
            }
            return out;
        }
    }

    public static class ItemCounter extends TextHud {
        public ItemCounter() {
            super("itemcounter", "Item Counter (resources + TNT)", false, 0.01f, 0.62f);
            bool("hideZero", "Hide items you have 0 of", false);
        }
        private int count(Minecraft mc, Item item) {
            int n = 0;
            for (ItemStack st : mc.thePlayer.inventory.mainInventory) {
                if (st != null && st.getItem() == item) n += st.stackSize;
            }
            return n;
        }
        private void add(List<String> out, String label, int n) {
            if (n == 0 && getB("hideZero")) return;
            out.add(label + n);
        }
        protected List<String> lines(Minecraft mc, boolean preview) {
            List<String> out = new ArrayList<String>();
            if (mc.thePlayer == null) return list("Iron: 0");
            add(out, "\u00a7fIron: ", count(mc, Items.iron_ingot));
            add(out, "\u00a76Gold: ", count(mc, Items.gold_ingot));
            add(out, "\u00a7bDiamond: ", count(mc, Items.diamond));
            add(out, "\u00a7aEmerald: ", count(mc, Items.emerald));
            add(out, "\u00a7cTNT: ", count(mc, Item.getItemFromBlock(Blocks.tnt)));
            return out;
        }
    }

    // ================= Armor status =================
    public static class Armor extends HudElement {
        public Armor() {
            super("armor", "Armor Status", true, 0.93f, 0.40f);
            bool("dura", "Show durability numbers", true);
            section("ALMOST BROKEN");
            bool("warn", "Flash red when a piece is almost broken", true);
            num("warnpct", "Flash when this much is left (%)", 5f, 50f, 5f, 15f);
            bool("warnsound", "Play a warning sound once", true);
            section("SETTINGS");
        }
        private final boolean[] warned = new boolean[4];
        public void draw(Minecraft mc, boolean preview) {
            ItemStack[] st;
            if (preview || mc.thePlayer == null) {
                st = new ItemStack[]{
                    new ItemStack(Items.diamond_boots), new ItemStack(Items.diamond_leggings),
                    new ItemStack(Items.diamond_chestplate), new ItemStack(Items.diamond_helmet)};
            } else {
                st = mc.thePlayer.inventory.armorInventory;
            }
            int y = 0;
            for (int i = 3; i >= 0; i--) {
                ItemStack s = st[i];
                if (s == null) { warned[i] = false; continue; }
                boolean low = false;
                if (!preview && getB("warn") && s.isItemStackDamageable() && s.getMaxDamage() > 0) {
                    float left = (s.getMaxDamage() - s.getItemDamage()) / (float) s.getMaxDamage();
                    low = left * 100f <= getF("warnpct");
                    if (low && !warned[i] && getB("warnsound") && mc.thePlayer != null) mc.thePlayer.playSound("random.anvil_land", 0.35f, 1.6f);
                    warned[i] = low;
                }
                if (preview && i == 3 && getB("warn")) low = true;     // show what it looks like in the HUD editor
                if (low && (System.currentTimeMillis() / 250L) % 2L == 0L) Gui.drawRect(-1, y - 1, 17, y + 17, 0x99000000 | (Palette.bad() & 0xFFFFFF));
                GlStateManager.enableRescaleNormal();
                RenderHelper.enableGUIStandardItemLighting();
                mc.getRenderItem().renderItemAndEffectIntoGUI(s, 0, y);
                RenderHelper.disableStandardItemLighting();
                GlStateManager.disableLighting();
                if (getB("dura") && s.isItemStackDamageable()) {
                    String d = String.valueOf(s.getMaxDamage() - s.getItemDamage());
                    mc.fontRendererObj.drawStringWithShadow(d, 20, y + 4, low ? Palette.bad() : color());
                }
                y += 18;
            }
            w = 44;
            h = Math.max(y, 0);
        }
    }

    // ================= Keystrokes =================
    public static class Keystrokes extends HudElement {
        public Keystrokes() {
            super("keystrokes", "Keystrokes", true, 0.01f, 0.72f);
            textOptions();
            bgOptions();
            bool("mouse", "Show mouse buttons", true);
            bool("mouselabel", "Show the LMB / RMB text", true);
            bool("cps", "Show CPS counter", true);
            bool("space", "Show space bar", true);
            section("COLOR");
            col("pressedcol", "Pressed key color", 0xFFFFFF);
            col("pressedtext", "Pressed text color", 0x000000);
            section("SETTINGS");
        }

        private void box(String label, boolean down, int x, int y, int bw, int bh) {
            if (mcStyle()) {                                   // [MC]: gray boxes, darker when pressed
                net.minecraft.client.gui.Gui.drawRect(x, y, x + bw, y + bh, down ? 0xB0303440 : 0x90707078);
                if (label.equals("___")) {
                    net.minecraft.client.gui.Gui.drawRect(x + bw / 2 - 8, y + bh / 2, x + bw / 2 + 8, y + bh / 2 + 1, 0xFFFFFFFF);
                    return;
                }
                HF mf = font();
                mf.draw(label, x + (bw - mf.width(label)) / 2f, y + (bh - mf.height()) / 2f, 0xFFFFFFFF, true);
                return;
            }
            int pc = color("pressedcol");
            int bg = down ? (0xC8000000 | (pc & 0xFFFFFF)) : bgColor();
            if (!getB("bg") && !down) bg = 0;
            drawBox(x, y, bw, bh, bg);
            HF f = font();
            int tc = down ? color("pressedtext") : color();
            if (label.equals("___")) {
                Gui.drawRect(x + bw / 2 - 8, y + bh / 2, x + bw / 2 + 8, y + bh / 2 + 1, tc);
                return;
            }
            f.draw(label, x + (bw - f.width(label)) / 2f, y + (bh - f.height()) / 2f, tc, !down && getB("shadow"));
        }

        public void draw(Minecraft mc, boolean preview) {
            net.minecraft.client.settings.GameSettings gs = mc.gameSettings;
            boolean mcs = mcStyle();
            int s = mcs ? 24 : 22, g = mcs ? 1 : 2;
            w = 3 * s + 2 * g;
            box("W", gs.keyBindForward.isKeyDown(), s + g, 0, s, s);
            box("A", gs.keyBindLeft.isKeyDown(), 0, s + g, s, s);
            box("S", gs.keyBindBack.isKeyDown(), s + g, s + g, s, s);
            box("D", gs.keyBindRight.isKeyDown(), 2 * (s + g), s + g, s, s);
            int y = 2 * (s + g);
            if (getB("mouse")) {
                int bw = (w - g) / 2;
                boolean c = getB("cps");
                box(getB("mouselabel") ? (c ? "LMB " + cps(L) : "LMB") : (c ? "" + cps(L) : ""), Mouse.isButtonDown(0), 0, y, bw, 18);
                box(getB("mouselabel") ? (c ? "RMB " + cps(R) : "RMB") : (c ? "" + cps(R) : ""), Mouse.isButtonDown(1), bw + g, y, bw, 18);
                y += 18 + g;
            }
            if (getB("space")) {
                box("___", gs.keyBindJump.isKeyDown(), 0, y, w, 12);
                y += 12 + g;
            }
            h = y - g;
        }
    }

    // ================= Scoreboard =================
    public static class ScoreboardHud extends HudElement {
        public ScoreboardHud() {
            super("scoreboard", "Scoreboard", true, 0.995f, 0.30f);
            rightAnchor = true;
            cycle("align", "Line alignment", new String[]{"Left", "Center", "Right"}, 1);
            num("spacing", "Space between lines", 0f, 6f, 1f, 0f);
            bool("numbers", "Show red numbers", false);
            bool("hideId", "Hide server ID (like L33B)", true);
            bool("hideDate", "Hide the date line", false);
            bool("shadow", "Text shadow", true);
            num("bgAlpha", "Background opacity", 0f, 1f, 0.1f, 0.3f);
            text("title", "Custom title", "");
            text("ip", "Replace server IP line", "");
            action("resetlines", "Reset moved lines", "Reset", new Runnable() {
                public void run() { resetLines(); }
            });
            note = "Open HUD Layout to change single lines: drag a line to move it, right-click a line to change its alignment, red X (or Backspace) hides it, Ctrl + drag moves the whole scoreboard.";
        }

        private ScoreObjective objective(Minecraft mc) {
            Scoreboard sb = mc.theWorld.getScoreboard();
            ScoreObjective o = null;
            ScorePlayerTeam t = sb.getPlayersTeam(mc.thePlayer.getName());
            if (t != null) {
                int slot = t.getChatFormat().getColorIndex();
                if (slot >= 0) o = sb.getObjectiveInDisplaySlot(3 + slot);
            }
            return o != null ? o : sb.getObjectiveInDisplaySlot(1);
        }

        /** Returns null to drop the line. */
        private String transform(String line) {
            String nick = Registry.nick();
            if (nick != null) {
                String real = Minecraft.getMinecraft().getSession().getUsername();
                if (real != null && real.length() > 0) line = line.replace(real, nick);
            }
            String plain = EnumChatFormatting.getTextWithoutFormattingCodes(line);
            if (plain == null) return line;
            // Hypixel hides little emoji "names" inside every line (like www.hypixel.ne\uD83C\uDF82t): drop anything that is not normal text
            String t = plain.replaceAll("[^\\x20-\\x7E]", "").trim();
            if (t.matches("\\d{2}/\\d{2}/\\d{2}(\\s+\\S+)?")) {
                if (getB("hideDate")) return null;
                if (getB("hideId")) return "\u00a77" + t.split("\\s+")[0];
                return line;
            }
            String ip = getS("ip");
            String tl = t.toLowerCase().replace(" ", "");
            if (ip.length() > 0 && (tl.contains("hypixel.net") || tl.equals(lastServerAddress()))) {
                return ip.replace('&', '\u00a7');
            }
            return line;
        }

        /** The address of the server you are on (lower case), so "Replace server IP line" works on any server. */
        private static String lastServerAddress() {
            net.minecraft.client.multiplayer.ServerData d = Minecraft.getMinecraft().getCurrentServerData();
            if (d == null || d.serverIP == null) return "\u0000";
            String a = d.serverIP.toLowerCase().trim();
            int colon = a.indexOf(':');
            return colon > 0 ? a.substring(0, colon) : a;
        }

        // ---- per-line layout (edited in the HUD editor) ----
        /** Where each line was drawn last time: {index, x, y, w, h} in the element's own units. index -1 = title. */
        public final List<float[]> lineBox = new ArrayList<float[]>();

        private String lk(int idx, String what) { return id + ".l" + idx + "." + what; }
        public float lineDx(int idx) { return Settings.getFloat(lk(idx, "dx"), 0f); }
        public float lineDy(int idx) { return Settings.getFloat(lk(idx, "dy"), 0f); }
        public boolean lineHidden(int idx) { return Settings.getBool(lk(idx, "hide"), false); }
        /** 0 = use the module setting, 1 left, 2 center, 3 right. */
        public int lineAlign(int idx) { return (int) Settings.getFloat(lk(idx, "al"), 0f); }

        public void moveLine(int idx, float ddx, float ddy) {
            Settings.set(lk(idx, "dx"), lineDx(idx) + ddx);
            Settings.set(lk(idx, "dy"), lineDy(idx) + ddy);
        }
        public void hideLine(int idx, boolean hide) { Settings.set(lk(idx, "hide"), hide); }
        public void cycleAlign(int idx) { Settings.set(lk(idx, "al"), (float) ((lineAlign(idx) + 1) % 4)); }

        public void resetLines() {
            for (int i = -1; i < 40; i++) {
                Settings.set(lk(i, "dx"), 0f);
                Settings.set(lk(i, "dy"), 0f);
                Settings.set(lk(i, "hide"), false);
                Settings.set(lk(i, "al"), 0f);
            }
        }

        /** Which line is at this point (element units), or -2. */
        public int lineAt(float lx, float ly) {
            for (int i = lineBox.size() - 1; i >= 0; i--) {
                float[] b = lineBox.get(i);
                if (lx >= b[1] - 1 && lx <= b[1] + b[3] + 1 && ly >= b[2] && ly <= b[2] + b[4]) return (int) b[0];
            }
            return -2;
        }

        public void draw(Minecraft mc, boolean preview) {
            FontRenderer fr = mc.fontRendererObj;
            String title = null;
            List<String> rows = new ArrayList<String>();
            List<String> nums = new ArrayList<String>();

            if (mc.theWorld != null && mc.thePlayer != null) {
                ScoreObjective obj = objective(mc);
                if (obj != null) {
                    Scoreboard sb = mc.theWorld.getScoreboard();
                    Collection<Score> all = sb.getSortedScores(obj);
                    List<Score> list = new ArrayList<Score>();
                    for (Score sc : all) {
                        String n = sc.getPlayerName();
                        if (n != null && !n.startsWith("#")) list.add(sc);
                    }
                    if (list.size() > 15) list = new ArrayList<Score>(list.subList(list.size() - 15, list.size()));
                    title = obj.getDisplayName();
                    for (int i = list.size() - 1; i >= 0; i--) {
                        Score sc = list.get(i);
                        ScorePlayerTeam team = sb.getPlayersTeam(sc.getPlayerName());
                        String line = transform(ScorePlayerTeam.formatPlayerName(team, sc.getPlayerName()));
                        if (line == null) continue;
                        line = Stars.scoreboard(line);
                        rows.add(line);
                        nums.add(String.valueOf(sc.getScorePoints()));
                    }
                }
            }
            if (title == null) {
                if (!preview) { w = 0; h = 0; lineBox.clear(); return; }
                title = "\u00a7e\u00a7lBED WARS";
                String[] sample = {"\u00a77" + "11/08/26", "", Stars.scoreboard("Level: \u00a7a12"), "", "Progress: \u00a7b3.8k\u00a77/\u00a7a5k", "",
                        "Tokens: \u00a7a183,408", "Slumber Tickets: \u00a7a99/99", "", "Total Kills: \u00a7a183", "Total Wins: \u00a7a23", "",
                        "\u00a7ewww.hypixel.net"};
                for (int i = 0; i < sample.length; i++) {
                    String line = transform(sample[i]);            // the preview shows your changes too (new IP, hidden date...)
                    if (line == null) continue;
                    rows.add(line);
                    nums.add(String.valueOf(sample.length - i));
                }
            }
            String custom = getS("title");
            if (custom.length() > 0) title = custom.replace('&', '\u00a7');

            boolean showNums = getB("numbers");
            boolean shadow = getB("shadow");
            int fh = fr.FONT_HEIGHT;
            int gap = (int) getF("spacing");
            int step = fh + gap;
            int titleW = fr.getStringWidth(title);
            int maxW = titleW;
            for (int i = 0; i < rows.size(); i++) {
                if (!preview && lineHidden(i)) continue;
                int rw = fr.getStringWidth(rows.get(i));
                if (showNums) rw += 6 + fr.getStringWidth(nums.get(i));
                maxW = Math.max(maxW, rw);
            }
            w = maxW + 8;
            h = rows.size() * step + fh + 3;
            int baseAlign = getI("align") + 1;     // 1 left, 2 center, 3 right

            if (getB("bg")) {
                int a = (int) (getF("bgAlpha") * 255f);
                if (GlassHud.on("hud")) { GlassHud.box(0, 0, w, h, 5f); a = -40; }
                else Gui.drawRect(0, 0, w, h, a << 24);
                if (a >= 0) Gui.drawRect(0, 0, w, fh + 2, Math.min(255, a + 40) << 24);
            }

            lineBox.clear();
            for (int i = -1; i < rows.size(); i++) {
                boolean hidden = lineHidden(i);
                if (hidden && !preview) continue;
                String text = i < 0 ? title : rows.get(i);
                int lw = fr.getStringWidth(text);
                String num = null;
                if (i >= 0 && showNums) { num = nums.get(i); lw += 6 + fr.getStringWidth(num); }
                int al = lineAlign(i);
                if (al == 0) al = i < 0 ? 2 : baseAlign;     // the title is always centered unless you change it
                float x = al == 1 ? 3 : (al == 2 ? (w - lw) / 2f : w - 3 - lw);
                float y = i < 0 ? 2 : fh + 3 + i * step;
                x += lineDx(i);
                y += lineDy(i);
                GlStateManager.pushMatrix();
                GlStateManager.translate(x, y, 0f);
                if (hidden) GlStateManager.color(1f, 1f, 1f, 0.3f);
                int col = hidden ? 0x55FFFFFF : color();
                fr.drawString(text, 0, 0, col, shadow);
                if (num != null) fr.drawString(num, fr.getStringWidth(text) + 6, 0, hidden ? 0x55FF5555 : 0xFFFF5555, shadow);
                GlStateManager.popMatrix();
                lineBox.add(new float[]{i, x, y, lw, fh});
            }
        }
    }
}
