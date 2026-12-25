package com.openclient;

import com.openclient.compat.Old;
import com.openclient.compat.Minecraft;
import com.openclient.compat.GlStateManager;
import com.openclient.compat.DynamicTexture;
import com.openclient.compat.ResourceLocation;

import java.awt.image.BufferedImage;
import java.util.List;

/** Glass Everywhere: the frosted glass look on the HUD, hotbar, chat, scoreboard and inventory. Off until you turn it on. */
public class GlassHud {
    static boolean on(String part) {
        Module m = Registry.glassHud;
        return m != null && m.isOn() && m.getB(part);
    }

    private static int tint(float extra) {
        Module m = Registry.glassHud;
        return Theme.alpha(m.color("tint"), Math.min(255, Math.round(255 * (1f - m.getF("see") / 100f) * extra)));
    }

    /** A glass box for a HUD piece. */
    static void box(float x, float y, float w, float h, float r) {
        Glass.panel(x, y, w, h, r, tint(0.8f), 0.72f, 0.75f);
    }

    // =================================================================== the blurry picture, once a frame

    /** At the start of every picture. */
    static void frame() {
        Module m = Registry.glassHud;
        if (m != null && m.isOn() && Minecraft.real().level != null) Glass.captureWorld(m.getF("blur") / 100f);
    }

    /** The hotbar: glass instead of Minecraft's bar. True = drawn (asked by GuiGraphicsMixin). */
    public static boolean sprite(net.minecraft.client.gui.GuiGraphicsExtractor g, String path, int x, int y, int w, int h) {
        if (!path.startsWith("hud/hotbar") || !on("hotbar")) return false;
        boolean bar = path.equals("hud/hotbar"), sel = path.equals("hud/hotbar_selection");
        if (!bar && !sel) return false;
        com.openclient.compat.Gfx.begin(g);
        try {
            if (bar) {
                box(x - 2, y - 2, w + 4, h + 2, 7);
                for (int i = 0; i < 9; i++) Ui.round(x + 3 + i * 20, y + 3, 16, 16, 2, 0x1EFFFFFF);
            } else {
                Ui.outline(x + 2, y + 2, w - 4, h - 4, 0xE8FFFFFF);
            }
        } finally { com.openclient.compat.Gfx.end(); }
        return true;
    }

    /** The frosted plate behind an inventory or chest (called by InventoryGlassMixin, right behind its picture). */
    public static void plate(net.minecraft.client.gui.GuiGraphicsExtractor g, net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> s, int left, int top, int w, int h) {
        if (!on("inventory")) return;
        com.openclient.compat.Gfx.begin(g);
        try {
            Module m = Registry.glassHud;
            Glass.capture(m.getF("blur") / 100f);
            Glass.panel(left, top, w, h, 4, Theme.alpha(Theme.mix(m.color("tint"), 0xFFFFFFFF, 0.88f), 150), 1f, 0.9f);
            slots(s, left, top);
        } catch (Throwable t) { Knives.logOnce("glass inventory", t); } finally { com.openclient.compat.Gfx.end(); }
    }

    /** Our own slot boxes: many packs have a clear inventory without any, and then you can't see the slots on glass. Your hotbar keys go under the bottom row. */
    private static void slots(net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> g, int left, int top) {
        Minecraft mc = Minecraft.getMinecraft();
        boolean keys = Registry.glassHud.getB("invkeys");
        for (net.minecraft.world.inventory.Slot s : g.getMenu().slots) {
            if (s.x < 0 || s.y < 0 || !s.isActive()) continue;
            int x = left + s.x, y = top + s.y;
            Ui.round(x - 0.5f, y - 0.5f, 17, 17, 2.5f, 0x70FFFFFF);
            Ui.round(x, y, 16, 16, 2f, 0x66202A44);
            if (!keys || mc.thePlayer == null || s.container != mc.thePlayer.getInventory() || s.getContainerSlot() > 8) continue;
            String n = GameEvents.slotKey(s.getContainerSlot());
            if (n.isEmpty()) continue;
            GlStateManager.pushMatrix();
            GlStateManager.translate(x + 8f - (mc.fontRendererObj.getStringWidth(n) - 1) * 0.35f, y + 17.6f, 0f);
            GlStateManager.scale(0.7f, 0.7f, 1f);
            mc.fontRendererObj.drawString(n, 0f, 0f, 0xFF262C40, false);
            GlStateManager.popMatrix();
        }
    }

    // =================================================================== glass pictures for the inventories

    private static final String[] BOXES = {"inventory", "generic_54", "shulker_box", "crafting_table", "furnace", "blast_furnace", "smoker", "anvil", "brewing_stand", "dispenser", "crafter", "hopper",
            "enchanting_table", "beacon", "horse", "nautilus", "villager", "grindstone", "smithing", "stonecutter", "cartography_table", "loom",
            "creative_inventory/tab_inventory", "creative_inventory/tab_items", "creative_inventory/tab_item_search"};
    private static final List<ResourceLocation> mine = new java.util.ArrayList<ResourceLocation>();
    private static String madeFor = "";
    private static int ticks = 0;

    static void tick() {
        if (++ticks % 10 != 0 || Minecraft.real().gui.overlay() != null) return;
        String want = on("inventory") ? "i|" + Minecraft.real().options.resourcePacks : "";
        if (want.equals(madeFor)) return;
        madeFor = want;
        for (ResourceLocation r : mine) Minecraft.getMinecraft().getTextureManager().deleteTexture(r);       // Minecraft reads its own again
        mine.clear();
        if (on("inventory")) for (String n : BOXES) swap(new ResourceLocation("textures/gui/container/" + n + ".png"));
    }

    private static void swap(ResourceLocation r) {
        try {
            java.util.Optional<net.minecraft.server.packs.resources.Resource> f = Minecraft.real().getResourceManager().getResource(r.id());
            if (f.isEmpty()) return;
            BufferedImage im;
            try (java.io.InputStream in = f.get().open()) { im = javax.imageio.ImageIO.read(in); }
            int w = im.getWidth(), h = im.getHeight();
            BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
                int c = im.getRGB(x, y), a = c >>> 24, cr = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
                int lo = Math.min(cr, Math.min(g, b)), hi = Math.max(cr, Math.max(g, b)), l = (cr + g + b) / 3;
                if (a < 20 || hi - lo > 26) { out.setRGB(x, y, c); continue; }                               // colored parts stay
                int n = l > 225 ? 0x66FFFFFF : l > 165 ? 0x30FFFFFF : l > 110 ? 0x4C18243E : l > 30 ? 0x40101A30 : 0x48FFFFFF;
                out.setRGB(x, y, n);
            }
            Minecraft.getMinecraft().getTextureManager().loadTexture(r, new DynamicTexture(out));
            mine.add(r);
        } catch (Throwable t) {
            System.out.println("[OpenClient] glass picture " + r + ": " + t);
        }
    }

    // =================================================================== chat

    /** True while Minecraft draws its chat on our glass: its own dark lines stay away (GuiGraphicsMixin). */
    public static boolean chatNow = false;

    /** Before Minecraft draws its chat: one glass box behind all lines that you can see. bottom: where the newest line ends. */
    public static void chat(net.minecraft.client.gui.GuiGraphicsExtractor g, List<net.minecraft.client.multiplayer.chat.GuiMessage.Line> l, int scroll, int max, int width, float scale, int lineHeight, int ticks, boolean open) {
        chatNow = false;
        if (!on("chat")) return;
        int n = 0;
        float strongest = 0f;
        for (int i = 0; i + scroll < l.size() && i < max; i++) {
            double d = open ? 1 : Math.max(0, Math.min(1, (1.0 - (ticks - l.get(i + scroll).addedTime()) / 200.0) * 10.0));
            if (d * d > 0.03) { n = i + 1; strongest = Math.max(strongest, (float) (d * d)); }
        }
        if (n == 0) return;
        chatNow = true;
        if (strongest <= 0.35f) return;
        com.openclient.compat.Gfx.begin(g);
        try {
            int bottom = (int) Math.floor((g.guiHeight() - 40) / scale);
            GlStateManager.pushMatrix();
            GlStateManager.scale(scale, scale, 1f);
            box(1, bottom - n * lineHeight - 3, width / scale + 10, n * lineHeight + 6, 6);
            GlStateManager.popMatrix();
        } finally { com.openclient.compat.Gfx.end(); }
    }
}
