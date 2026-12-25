package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ChatLine;
import net.minecraft.client.gui.GuiIngame;
import net.minecraft.client.gui.GuiNewChat;
import net.minecraft.client.gui.GuiUtilRenderComponents;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.ITextureObject;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.renderer.texture.TextureUtil;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.ReflectionHelper;

import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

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

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onPre(RenderGameOverlayEvent.Pre e) {
        Module m = Registry.glassHud;
        if (m == null || !m.isOn()) return;
        if (e.type == RenderGameOverlayEvent.ElementType.ALL) {
            Glass.capture(m.getF("blur") / 100f);
            Minecraft.getMinecraft().entityRenderer.setupOverlayRendering();
        } else if (e.type == RenderGameOverlayEvent.ElementType.HOTBAR && m.getB("hotbar")) {
            ScaledResolution sr = e.resolution;
            box(sr.getScaledWidth() / 2 - 93, sr.getScaledHeight() - 24, 186, 24, 7);
            GlStateManager.enableBlend();
            GlStateManager.color(1f, 1f, 1f, 1f);
        }
    }

    /** The frosted plate behind an inventory or chest. */
    @SubscribeEvent
    public void onBack(GuiScreenEvent.BackgroundDrawnEvent e) {
        if (!on("inventory") || !(e.gui instanceof GuiContainer)) return;
        try {
            int[] b = new int[4];
            String[][] n = {{"guiLeft", "field_147003_i"}, {"guiTop", "field_147009_r"}, {"xSize", "field_146999_f"}, {"ySize", "field_147000_g"}};
            for (int i = 0; i < 4; i++) b[i] = ((Integer) ReflectionHelper.getPrivateValue(GuiContainer.class, (GuiContainer) e.gui, n[i])).intValue();
            Module m = Registry.glassHud;
            Glass.capture(m.getF("blur") / 100f);
            Glass.panel(b[0], b[1], b[2], b[3], 4, Theme.alpha(Theme.mix(m.color("tint"), 0xFFFFFFFF, 0.88f), 150), 1f, 0.9f);
            slots((GuiContainer) e.gui, b[0], b[1]);
        } catch (Throwable ignored) {}
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.color(1f, 1f, 1f, 1f);
    }

    /** Our own slot boxes: many packs have a clear inventory without any, and then you can't see the slots on glass. Your hotbar keys go under the bottom row. */
    private static void slots(GuiContainer g, int left, int top) {
        Minecraft mc = Minecraft.getMinecraft();
        boolean keys = Registry.glassHud.getB("invkeys");
        for (Object o : g.inventorySlots.inventorySlots) {
            net.minecraft.inventory.Slot s = (net.minecraft.inventory.Slot) o;
            if (s.xDisplayPosition < 0 || s.yDisplayPosition < 0) continue;                                     // hidden ones wait far outside
            int x = left + s.xDisplayPosition, y = top + s.yDisplayPosition;
            Ui.round(x - 0.5f, y - 0.5f, 17, 17, 2.5f, 0x70FFFFFF);
            Ui.round(x, y, 16, 16, 2f, 0x66202A44);
            if (!keys || mc.thePlayer == null || s.inventory != mc.thePlayer.inventory || s.getSlotIndex() > 8) continue;
            String n = GameEvents.slotKey(mc, s.getSlotIndex());
            if (n.isEmpty()) continue;
            GlStateManager.pushMatrix();
            GlStateManager.translate(x + 8f - (mc.fontRendererObj.getStringWidth(n) - 1) * 0.35f, y + 17.6f, 0f);
            GlStateManager.scale(0.7f, 0.7f, 1f);
            mc.fontRendererObj.drawString(n, 0f, 0f, 0xFF262C40, false);
            GlStateManager.popMatrix();
        }
    }

    // =================================================================== glass pictures for the hotbar and the inventories

    private static final String[] BOXES = {"inventory", "generic_54", "crafting_table", "furnace", "anvil", "brewing_stand", "dispenser", "hopper", "enchanting_table", "beacon", "horse", "villager",
            "creative_inventory/tab_inventory", "creative_inventory/tab_items", "creative_inventory/tab_item_search", "creative_inventory/tabs"};
    private static final Map<ResourceLocation, ITextureObject> before = new HashMap<ResourceLocation, ITextureObject>();
    private static final Map<ResourceLocation, DynamicTexture> mine = new HashMap<ResourceLocation, DynamicTexture>();
    private static String madeFor = "";
    private int ticks = 0;

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END || ++ticks % 10 != 0) return;
        Minecraft mc = Minecraft.getMinecraft();
        chat(mc);
        String want = (on("hotbar") ? "h" : "") + (on("inventory") ? "i" : "") + (want(mc) ? "|" + mc.gameSettings.resourcePacks : "");
        if (want.equals(madeFor)) return;
        madeFor = want;
        try {
            TextureManager tm = mc.getTextureManager();
            for (Map.Entry<ResourceLocation, ITextureObject> b : before.entrySet()) tm.loadTexture(b.getKey(), b.getValue());
            for (DynamicTexture d : mine.values()) d.deleteGlTexture();
            before.clear(); mine.clear();
            if (on("hotbar")) swap(mc, new ResourceLocation("textures/gui/widgets.png"), true);
            if (on("inventory")) for (String n : BOXES) swap(mc, new ResourceLocation("textures/gui/container/" + n + ".png"), false);
        } catch (Throwable t) {
            System.out.println("[OpenClient] glass pictures: " + t);
        }
    }

    private static boolean want(Minecraft mc) { return on("hotbar") || on("inventory"); }

    private static void swap(Minecraft mc, ResourceLocation r, boolean bar) {
        try {
            BufferedImage im = TextureUtil.readBufferedImage(mc.getResourceManager().getResource(r).getInputStream());
            int w = im.getWidth(), h = im.getHeight();
            BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            float k = w / 256f;
            for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
                int c = im.getRGB(x, y), a = c >>> 24, cr = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
                int lo = Math.min(cr, Math.min(g, b)), hi = Math.max(cr, Math.max(g, b)), l = (cr + g + b) / 3;
                if (bar) {
                    if (y >= 46 * k || x >= 182 * k && y < 22 * k) { out.setRGB(x, y, c); continue; }       // the buttons and small things stay
                    if (y >= 22 * k) {                                                                        // the ring around the slot you hold
                        out.setRGB(x, y, a > 20 && hi > 90 ? 0xE8FFFFFF : 0);
                        continue;
                    }
                    float sx = (x / k - 1f) % 20f, sy = y / k;
                    boolean in = x / k >= 1 && x / k < 181 && sx >= 2 && sx < 18 && sy >= 3 && sy < 19;
                    out.setRGB(x, y, in ? 0x1EFFFFFF : 0);                                                  // soft slots on the glass bar
                    continue;
                }
                if (a < 20 || hi - lo > 26) { out.setRGB(x, y, c); continue; }                               // colored parts stay
                int n = l > 225 ? 0x66FFFFFF : l > 165 ? (r.getResourcePath().endsWith("tabs.png") ? 0x90E8EEFC : 0x30FFFFFF) : l > 110 ? 0x4C18243E : l > 30 ? 0x40101A30 : 0x48FFFFFF;
                out.setRGB(x, y, n);
            }
            DynamicTexture d = new DynamicTexture(out);
            TextureManager tm = mc.getTextureManager();
            tm.bindTexture(r);
            before.put(r, tm.getTexture(r));
            mine.put(r, d);
            tm.loadTexture(r, d);
        } catch (Throwable t) {
            System.out.println("[OpenClient] glass picture " + r + ": " + t);
        }
    }

    // =================================================================== chat

    private static boolean chatIn = false, chatBad = false;

    /** Puts our chat in place of Minecraft's (it is the same chat, it can only draw itself in glass too). */
    private static void chat(Minecraft mc) {
        if (chatIn || chatBad || mc.ingameGUI == null || !on("chat")) return;
        try {
            GuiNewChat old = mc.ingameGUI.getChatGUI();
            if (old.getClass() != GuiNewChat.class) { chatBad = true; return; }                             // another mod has its own chat: leave it
            Chat c = new Chat(mc);
            for (String[] f : new String[][]{{"chatLines", "field_146252_h"}, {"drawnChatLines", "field_146253_i"}, {"sentMessages", "field_146248_g"}}) {
                @SuppressWarnings("unchecked") List<Object> from = (List<Object>) ReflectionHelper.getPrivateValue(GuiNewChat.class, old, f), to = (List<Object>) ReflectionHelper.getPrivateValue(GuiNewChat.class, c, f);
                to.addAll(from);
            }
            ReflectionHelper.setPrivateValue(GuiIngame.class, mc.ingameGUI, c, "persistantChatGUI", "field_73840_e");
            chatIn = true;
        } catch (Throwable t) {
            chatBad = true;
            System.out.println("[OpenClient] glass chat: " + t);
        }
    }

    private static final class Chat extends GuiNewChat {
        private final Minecraft mc;
        Chat(Minecraft mc) { super(mc); this.mc = mc; }

        @Override
        public void drawChat(int counter) {
            if (!on("chat") || mc.gameSettings.chatVisibility == net.minecraft.entity.player.EntityPlayer.EnumChatVisibility.HIDDEN) { super.drawChat(counter); return; }
            List<ChatLine> l = ReflectionHelper.getPrivateValue(GuiNewChat.class, this, "drawnChatLines", "field_146253_i");
            int scroll = ((Integer) ReflectionHelper.getPrivateValue(GuiNewChat.class, this, "scrollPos", "field_146250_j")).intValue(), max = getLineCount(), n = 0;
            boolean open = getChatOpen();
            float s = getChatScale(), op = mc.gameSettings.chatOpacity * 0.9f + 0.1f, strongest = 0f;
            int w = MathHelper.ceiling_float_int(getChatWidth() / s);
            for (int i = 0; i + scroll < l.size() && i < max; i++) {
                float a = fade(l.get(i + scroll), counter, open);
                if (a > 0.03f) { n = i + 1; strongest = Math.max(strongest, a); }
            }
            if (n == 0) return;
            GlStateManager.pushMatrix();
            GlStateManager.translate(2f, 20f, 0f);
            GlStateManager.scale(s, s, 1f);
            if (strongest > 0.35f) box(-3, -n * 9 - 4, w + 10, n * 9 + 7, 6);
            for (int i = 0; i < n; i++) {
                ChatLine c = l.get(i + scroll);
                int a = (int) (255 * fade(c, counter, open) * op);
                if (a <= 7) continue;
                GlStateManager.enableBlend();
                mc.fontRendererObj.drawStringWithShadow(c.getChatComponent().getFormattedText(), 0f, -(i + 1) * 9 + 1, 0xFFFFFF | (a << 24));
                GlStateManager.disableAlpha();
                GlStateManager.disableBlend();
            }
            GlStateManager.enableAlpha();
            GlStateManager.popMatrix();
            GlStateManager.color(1f, 1f, 1f, 1f);
        }

        private static float fade(ChatLine c, int counter, boolean open) {
            if (c == null) return 0f;
            if (open) return 1f;
            double d = (1.0 - (counter - c.getUpdatedCounter()) / 200.0) * 10.0;
            d = Math.max(0, Math.min(1, d));
            return (float) (d * d);
        }
    }
}
