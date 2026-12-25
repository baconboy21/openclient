package com.openclient;

import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.init.Blocks;
import org.lwjgl.opengl.GL11;

/** The loading screens. */
final class LoadScreen {
    private LoadScreen() {}

    static final String[] STYLES = {"Flying", "Lookout", "Champion ring"};
    private static final String[] TIPS = {"Press H to hide or show all your cosmetics.", "Matching sets are in Cosmetics > Dressing Room.", "Press F to inspect your sword.", "Drag your HUD anywhere with Edit HUD.",
            "Save an outfit and switch with one key.", "Click the sky button on the main menu for another background.", "Share your setup as a code in Profiles.", "Effects quality on Auto keeps your FPS up."};
    private static int tip = new java.util.Random().nextInt(TIPS.length);

    static void nextTip() { tip = (tip + 1) % TIPS.length; }

    private static UIFont big, small;
    private static float k, t;
    private static double clock = 0;
    private static long before = 0L;
    private static int color;

    /** How much of it you see over the sky (the first-time setup fades it in and out). */
    static float see = 1f;

    /** done: 0 to 1. style: see STYLES, or -1 for the start of the game (no character yet). */
    static void paint(Minecraft mc, int w, int h, float done, String title, String line, int style) {
        done = Math.max(0f, Math.min(1f, done));
        k = Math.max(0.5f, Math.min(1.6f, Math.min(w / 960f, h / 540f)));
        long now = System.nanoTime();                                   // after a hiccup you fly on from where you were, instead of jumping ahead
        clock = (clock + Math.min(0.04, Math.max(0L, now - before) / 1e9)) % 600.0;
        before = now;
        t = (float) clock;
        flat();
        boolean ok = false;
        try { ok = SkyShader.draw(mc, w, h, new float[]{0, 0, w, h}); } catch (Throwable ignored) {}
        if (!ok) Ui.gradV(0, 0, w, h, 0x2D5BFF, 0xB9CCFF);
        flat();
        if (see < 1f) Fade.grab();                                      // everything but the sky can fade
        big = UIFont.get(Math.max(8, Math.round(13 * k)));
        small = UIFont.get(Math.max(7, Math.round(9 * k)));
        String text = line == null || line.length() == 0 ? "Tip: " + TIPS[tip] : line;
        try {
            if (style == 0) flight(mc, w, h, done, title, text);
            else if (style == 1) lookout(mc, w, h, done, title, text);
            else ring(mc, w, h, done, title, text, style == 2);
        } catch (Throwable e) { Knives.logOnce("loading screen", e); }
        flat();
        if (see < 1f) Fade.cover(w, h, 1f - see);
    }

    private static void flat() {
        GlStateManager.disableDepth();
        GlStateManager.disableLighting();
        GlStateManager.disableFog();
        GlStateManager.enableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.color(1f, 1f, 1f, 1f);
    }

    /** The logo; its CLIENT part takes the color of the background. */
    private static void logo(Minecraft mc, float x, float y, float tw, int w, int h) {
        float th = UIFont.fitHeight("OPENCLIENT", tw);
        color = LogoColor.get(mc, x, y, tw, th, w, h);
        LogoColor.draw(x, y, tw, color);
    }

    private static void words(String title, String text, float done, float x, float y, float w) {
        big.draw(title, x, y, 0xFFFFFFFF, true);
        String pc = Math.round(done * 100) + "%";
        big.draw(pc, x + w - big.width(pc), y, color, true);
        small.draw(text, x, y + big.height() + 6 * k, 0xE0DBE4FF, true);
    }

    // ---- blocks
    private static void blocksOn(Minecraft mc, float x, float y, float s, float pitch, float yaw) {
        GlStateManager.enableLighting();                        // light from the top left, so the tops of the blocks are brighter than their sides
        GlStateManager.enableLight(0);
        GlStateManager.disableLight(1);
        GlStateManager.enableColorMaterial();
        GlStateManager.colorMaterial(1032, 5634);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        light(GL11.GL_POSITION, -0.35f, -1f, 0.45f, 0f);
        light(GL11.GL_DIFFUSE, 0.5f, 0.5f, 0.5f, 1f);
        light(GL11.GL_AMBIENT, 0f, 0f, 0f, 1f);
        light(GL11.GL_SPECULAR, 0f, 0f, 0f, 1f);
        GlStateManager.popMatrix();
        GL11.glLightModel(GL11.GL_LIGHT_MODEL_AMBIENT, floats(0.62f, 0.62f, 0.66f, 1f));
        GL11.glEnable(GL11.GL_NORMALIZE);
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 0f);
        GlStateManager.scale(s, -s, s);
        GlStateManager.rotate(pitch, 1f, 0f, 0f);
        GlStateManager.rotate(yaw, 0f, 1f, 0f);
        GlStateManager.enableDepth();
        GlStateManager.depthMask(true);
        GlStateManager.enableCull();
        GlStateManager.disableBlend();
        GlStateManager.enableAlpha();
        GlStateManager.enableTexture2D();
        GlStateManager.color(1f, 1f, 1f, 1f);
        mc.getTextureManager().bindTexture(TextureMap.locationBlocksTexture);
    }

    private static java.nio.FloatBuffer floats(float a, float b, float c, float d) {
        java.nio.FloatBuffer f = org.lwjgl.BufferUtils.createFloatBuffer(4);
        f.put(a).put(b).put(c).put(d);
        ((java.nio.Buffer) f).flip();                                  // written like this so it also runs on Java 8
        return f;
    }

    private static void light(int what, float a, float b, float c, float d) { GL11.glLight(GL11.GL_LIGHT0, what, floats(a, b, c, d)); }

    private static void block(Minecraft mc, IBlockState b, float x, float y, float z, float size) {
        GlStateManager.pushMatrix();
        GlStateManager.translate(x + 0.5f - size / 2f, y + 0.5f - size / 2f, z + 0.5f + size / 2f);
        GlStateManager.scale(size, size, size);
        mc.getBlockRendererDispatcher().renderBlockBrightness(b, 1f);
        GlStateManager.popMatrix();
    }

    private static void blocksOff() {
        GlStateManager.disableCull();
        GlStateManager.popMatrix();
        net.minecraft.client.renderer.RenderHelper.disableStandardItemLighting();
        GL11.glDisable(GL11.GL_NORMALIZE);
        flat();
    }

    /** Where you are on the round through the sky at this moment: x, y, size, and how far to the front (-1 to 1). */
    private static float[] spot(double q, int w, int h) {
        float near = (float) Math.sin(q);
        return new float[]{w * (0.5f + 0.30f * (float) Math.cos(q)), h * (0.49f + 0.045f * near + 0.065f * (float) Math.sin(q * 2 + 0.6)), h * (0.155f + 0.055f * near), near};
    }

    /** Look 1: you fly rounds through the sky with your wings, and leave two shining lines behind. */
    private static void flight(Minecraft mc, int w, int h, float done, String title, String text) {
        Ui.fadeV(0, h * 0.6f, w, h * 0.4f, 0x0004070F, 0xC804070F);
        float tw = 270 * k, lx = (w - tw) / 2f, ly = h * 0.09f;
        color = LogoColor.get(mc, lx, ly, tw, UIFont.fitHeight("OPENCLIENT", tw), w, h);
        double q = t * 1.05;
        float[] p = spot(q, w, h), n = spot(q + 0.02, w, h);
        float vx = (n[0] - p[0]) / (w * 0.31f) / 0.02f, vz = (float) Math.cos(q), vy = (n[1] - p[1]) / h / 0.02f;
        float yaw = (float) Math.toDegrees(Math.atan2(vx, vz));
        boolean front = vz > 0;
        if (front) lines(q, w, h);
        OpenMainMenu.flying(p[0], p[1], p[2], yaw, 58f + vy * 60f, -24f);
        flat();
        if (!front) lines(q, w, h);
        LogoColor.draw(lx, ly, tw, color);
        float bw = w * 0.56f, x = (w - bw) / 2f, by = h * 0.815f;
        bar(x, by, bw, 6 * k, done);
        words(title, text, done, x, by + 16 * k, bw);
    }

    /** The shining lines behind the wings, and some sparkles. */
    private static void lines(double q, int w, int h) {
        GlStateManager.disableTexture2D();
        GlStateManager.disableAlpha();
        GlStateManager.disableCull();
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        GlStateManager.tryBlendFuncSeparate(770, 1, 1, 0);
        int n = 46;
        for (int side = -1; side <= 1; side += 2) for (int layer = 0; layer < 2; layer++) {
            GL11.glBegin(GL11.GL_TRIANGLE_STRIP);
            for (int i = 0; i <= n; i++) {
                double a = q - 0.17 - i * 0.034;
                float[] p = spot(a, w, h);
                float f = 1f - i / (float) n, in = Math.min(1f, i / 5f), wide = p[2] * (layer == 0 ? 0.13f : 0.035f) * f;
                float dx = side * (float) Math.sin(a) * p[2] * (OpenMainMenu.plain ? 0.26f : 0.75f), dy = side * p[2] * (OpenMainMenu.plain ? 0.12f : 0.30f);                 // the tips of the wings
                int c = layer == 0 ? color : 0xFFFFFF;
                GL11.glColor4f((c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f, f * in * (layer == 0 ? 0.42f : 0.75f));
                GL11.glVertex2f(p[0] + dx, p[1] + dy - wide);
                GL11.glVertex2f(p[0] + dx, p[1] + dy + wide);
            }
            GL11.glEnd();
        }
        java.util.Random r = new java.util.Random(5);
        for (int i = 0; i < 34; i++) {
            float life = (float) ((t * (0.5 + 0.4 * r.nextFloat()) + r.nextFloat()) % 1.0);
            float[] p = spot(q - 0.15 - life * 1.3, w, h);
            float x = p[0] + (r.nextFloat() - 0.5f) * p[2] * 1.5f, y = p[1] + (r.nextFloat() - 0.5f) * p[2] * 1.1f + life * p[2] * 0.5f, s = p[2] * (0.02f + 0.03f * r.nextFloat()) * (1f - life);
            GL11.glBegin(GL11.GL_QUADS);
            GL11.glColor4f(1f, 1f, 1f, (1f - life) * 0.9f);
            GL11.glVertex2f(x - s, y); GL11.glVertex2f(x, y + s * 1.6f); GL11.glVertex2f(x + s, y); GL11.glVertex2f(x, y - s * 1.6f);
            GL11.glEnd();
        }
        GlStateManager.shadeModel(GL11.GL_FLAT);
        GL11.glColor4f(1f, 1f, 1f, 1f);
        flat();
        GlStateManager.enableAlpha();
    }

    /** Look 2: you stand on a hill and look out over the sky, your cape or wings in the wind. */
    private static void lookout(Minecraft mc, int w, int h, float done, String title, String text) {
        Ui.fadeV(0, h * 0.55f, w, h * 0.45f, 0x0004070F, 0xD804070F);
        float tw = 270 * k, s = h * 0.13f;
        logo(mc, w * 0.07f, h * 0.10f, tw, w, h);
        float cx = w * 0.69f, y = h * 0.84f;
        IBlockState grass = Blocks.grass.getDefaultState(), dirt = Blocks.dirt.getDefaultState();
        blocksOn(mc, cx, y, s, 9f, 0f);
        java.util.Random r = new java.util.Random(11);
        for (int i = -5; i <= 5; i++) for (int z = -1; z <= 1; z++) {
            int a = Math.abs(i), top = a <= 1 ? 0 : a <= 2 ? (z < 1 ? 0 : -1) : a <= 3 ? -1 : a <= 4 ? -2 : -3;
            block(mc, grass, i - 0.5f, top - 1, z, 1f);
            for (int d = 2; d < 5; d++) block(mc, dirt, i - 0.5f, top - d, z, 1f);
            if (z != 0 || a > 1) { if (r.nextInt(3) == 0) block(mc, r.nextInt(3) == 0 ? Blocks.red_flower.getDefaultState() : Blocks.tallgrass.getStateFromMeta(1), i - 0.5f, top, z, 1f); }
        }
        blocksOff();
        OpenMainMenu.lookingOut(cx, y - s * 0.03f, s * 1.75f, 172f + (float) Math.sin(t * 0.5) * 6f, t);
        flat();
        float bw = w * 0.30f, x = w * 0.07f, by = h * 0.70f;
        String pc = Math.round(done * 100) + "%";
        UIFont huge = UIFont.get(Math.max(16, Math.round(44 * k)));
        huge.draw(pc, x, by - huge.height() - 12 * k, 0xFFFFFFFF, true);
        bar(x, by, bw, 5 * k, done);
        big.draw(title, x, by + 14 * k, 0xFFFFFFFF, true);
        small.draw(text, x, by + 14 * k + big.height() + 6 * k, 0xE0DBE4FF, true);
    }

    private static void bar(float x, float y, float w, float h, float done) {
        Ui.round(x, y, w, h, h / 2f, 0x70FFFFFF);
        Ui.round(x, y, Math.max(h, w * done), h, h / 2f, color);
    }

    /** Look 3: a big glowing ring fills up around you. The start of the game shows it with only the number inside. */
    private static void ring(Minecraft mc, int w, int h, float done, String title, String text, boolean you) {
        Ui.fadeV(0, h * 0.45f, w, h * 0.55f, 0x0004070F, 0xC804070F);
        float R = h * 0.265f, cx = w / 2f, cy = h * 0.46f, wide = 9 * k;
        float tw = 230 * k;
        logo(mc, (w - tw) / 2f, h * 0.055f, tw, w, h);
        circle(cx, cy, 0, R, 0x8C04070F, 0x3004070F, 0f, 1f);
        circle(cx, cy, R - wide, R, 0x46FFFFFF, 0x46FFFFFF, 0f, 1f);
        circle(cx, cy, R, R + 26 * k, color & 0xFFFFFF | 0x70000000, color & 0xFFFFFF, 0f, done);       // glow
        circle(cx, cy, R - wide - 22 * k, R - wide, color & 0xFFFFFF, color & 0xFFFFFF | 0x50000000, 0f, done);
        circle(cx, cy, R - wide, R, color, color, 0f, done);
        double a = Math.PI * 2 * done - Math.PI / 2;
        float mx = cx + (float) Math.cos(a) * (R - wide / 2f), my = cy + (float) Math.sin(a) * (R - wide / 2f);
        circle(mx, my, 0, 26 * k, 0xB0FFFFFF, 0x00FFFFFF, 0f, 1f);
        circle(mx, my, 0, wide * 0.8f, 0xFFFFFFFF, 0xFFFFFFFF, 0f, 1f);
        flat();
        String pc = Math.round(done * 100) + "%";
        UIFont huge = UIFont.get(Math.max(14, Math.round((you ? 26 : 44) * k)));
        if (you) {
            OpenMainMenu.preview(cx, cy + R * 0.80f, R * 0.80f, (float) Math.sin(t * 0.7) * 24f, null);
            flat();
            logo(mc, (w - tw) / 2f, h * 0.055f, tw, w, h);              // big wings would cover it
            flat();
            huge.draw(pc, cx - huge.width(pc) / 2f, cy + R + 18 * k, 0xFFFFFFFF, true);
        } else huge.draw(pc, cx - huge.width(pc) / 2f, cy - huge.height() / 2f, 0xFFFFFFFF, true);
        float y = cy + R + (you ? 18 * k + huge.height() + 12 * k : 34 * k);
        big.draw(title, cx - big.width(title) / 2f, y, 0xFFFFFFFF, true);
        small.draw(text, cx - small.width(text) / 2f, y + big.height() + 7 * k, 0xE0DBE4FF, true);
    }

    /** A piece of a ring from r0 to r1 (color in to color out), from part a to part b of the way around, starting at the top. */
    private static void circle(float cx, float cy, float r0, float r1, int in, int out, float a, float b) {
        if (b <= a) return;
        GlStateManager.disableTexture2D();
        GlStateManager.disableAlpha();
        GlStateManager.disableCull();
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        int n = Math.max(3, (int) (160 * (b - a)));
        float e = 0.8f;                                         // a soft edge, so it is not jagged
        float[] rr = {r0 - (r0 > 0 ? e : 0), r0, r1, r1 + e};
        int[] cc = {in & 0xFFFFFF, in, out, out & 0xFFFFFF};
        for (int j = 0; j < 3; j++) {
            GL11.glBegin(GL11.GL_TRIANGLE_STRIP);
            for (int i = 0; i <= n; i++) {
                double q = Math.PI * 2 * (a + (b - a) * i / n) - Math.PI / 2;
                float x = (float) Math.cos(q), y = (float) Math.sin(q);
                for (int z = 0; z < 2; z++) {
                    int c = cc[j + z];
                    float soft = b < 1f && b > a && r1 - r0 > 15 * k ? Math.min(1f, Math.min(i, n - i) / 7f) : 1f;          // the glow fades in at its ends
                    GL11.glColor4f((c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f, (c >>> 24) / 255f * soft);
                    GL11.glVertex2f(cx + x * rr[j + z], cy + y * rr[j + z]);
                }
            }
            GL11.glEnd();
        }
        GlStateManager.shadeModel(GL11.GL_FLAT);
        GL11.glColor4f(1f, 1f, 1f, 1f);
        GlStateManager.color(1f, 1f, 1f, 1f);
        GlStateManager.enableAlpha();
        GlStateManager.enableTexture2D();
    }
}
