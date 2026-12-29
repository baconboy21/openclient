package com.openclient;

import com.openclient.compat.Old;
import com.openclient.compat.Minecraft;
import com.openclient.compat.GlStateManager;
import com.openclient.compat.GL11;
import com.openclient.gl.GL12;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.InputStream;

/**
 * The painted skies (Galaxy, Aurora, Blood Moon ...) and the title screen pictures (Cherry Valley, Neon City).
 * They are plain pictures, so drawing one costs almost nothing. Only the one you picked is in memory; it is read on its
 * own thread, so the game never freezes when you switch.
 */
public final class SkyPic {
    private SkyPic() {}

    public static final String[] SKIES = {"Galaxy", "Aurora", "Blood Moon", "Anime Day", "Sakura Sunset", "Ringed Planet", "Deep Space", "Emerald Storm"};
    public static final String[] SCENES = {"Cherry Valley", "Neon City"};
    /** The color far-away ground fades into, one for each sky (it is also the color under the horizon in the picture). */
    static final int[] FOG = {0x1B1436, 0x12434C, 0x7E1C15, 0xBFE6FF, 0xFFB7C6, 0x16233A, 0x070910, 0x1F6E4C};
    /** Where the painted skies start in the two style lists. */
    static final int GAME_FIRST = 5, MENU_SCENE = 7, MENU_SKY = 9;
    /** The pictures go from straight up to 10 degrees under the horizon. */
    private static final double DOWN = 10.02, TALL = 90 + DOWN;

    /** One picture on the graphics card. */
    private static final class Slot {
        String want = "", have = "";
        volatile BufferedImage ready;
        volatile String readyName = "";
        int tex = -1, w, h;
        long since;

        /** The texture for this picture, or -1 while it is still being read. */
        int get(final String name) {
            if (!name.equals(want)) {
                want = name;
                final Slot me = this;
                Thread t = new Thread(new Runnable() {
                    public void run() {
                        InputStream in = SkyPic.class.getResourceAsStream("/assets/openclient/textures/sky/" + name + ".jpg");
                        if (in == null) return;
                        try {
                            BufferedImage b = ImageIO.read(in);
                            me.readyName = name;
                            me.ready = b;
                        } catch (Throwable e) {
                            System.out.println("[OpenClient] sky picture " + name + ": " + e);
                        } finally {
                            try { in.close(); } catch (Exception ignored) {}
                        }
                    }
                }, "OpenClient sky picture");
                t.setDaemon(true);
                t.start();
            }
            BufferedImage b = ready;
            if (b != null && readyName.equals(want)) {
                ready = null;
                if (tex < 0) tex = GL11.glGenTextures();
                w = b.getWidth(); h = b.getHeight();
                GlStateManager.bindTexture(tex);
                com.openclient.gl.Gl.image(tex, b);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL11.GL_REPEAT);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
                have = want;
                since = System.currentTimeMillis();
            }
            return have.equals(name) ? tex : -1;
        }
    }

    private static final Slot GAME = new Slot(), MENU = new Slot(), LOOK = new Slot(), SMALL = new Slot(), NEW = new Slot(), OLD = new Slot(), STILL = new Slot();
    private static final com.openclient.compat.ResourceLocation GROUND = new com.openclient.compat.ResourceLocation("openclient", "textures/preview/ground.png");

    /** A part of a picture in a box. */
    private static void part(int t, float x, float y, float w, float h, double u0, double v0, double u1, double v1, float b, boolean see) {
        GlStateManager.disableLighting();
        GlStateManager.enableTexture2D();
        GlStateManager.disableCull();
        if (see) { GlStateManager.enableBlend(); GlStateManager.disableAlpha(); GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0); } else GlStateManager.disableBlend();
        if (t >= 0) GlStateManager.bindTexture(t);
        GlStateManager.color(b, b, b, 1f);
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2d(u0, v1); GL11.glVertex2f(x, y + h);
        GL11.glTexCoord2d(u1, v1); GL11.glVertex2f(x + w, y + h);
        GL11.glTexCoord2d(u1, v0); GL11.glVertex2f(x + w, y);
        GL11.glTexCoord2d(u0, v0); GL11.glVertex2f(x, y);
        GL11.glEnd();
        GlStateManager.enableAlpha();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.color(1f, 1f, 1f, 1f);
    }

    /** A picture of a title screen style (0 = new, 1 = classic) for the pages where you pick one. */
    static void layoutPicture(int i, float x, float y, float w, float h) {
        int t = (i == 0 ? NEW : OLD).get("menu" + i);
        if (t >= 0) part(t, x, y, w, h, 0, 0, 1, 1, 1f, false); else Ui.round(x, y, w, h, 2, 0xFF1D3FAE);
    }

    private static final Slot[] STYLES = {new Slot(), new Slot(), new Slot()};

    /** A real picture of the mod menu in a style (0 = light, 1 = dark, 2 = Polyglass) for the pages where you pick one. */
    static void stylePicture(int i, float x, float y, float w, float h) {
        int t = STYLES[i].get("theme" + i);
        if (t >= 0) part(t, x, y, w, h, 0, 0, Math.min(1.0, w / h * 0.605), 1, 1f, false); else Ui.round(x, y, w, h, 2, i == 0 ? 0xFFDDE6FA : i == 1 ? 0xFF161D33 : 0xFFB5679F);
    }

    /** A picture of an animated background, for PCs that cannot draw it small (OptiFine's Fast Render for example). */
    static boolean still(int theme, float[] d) {
        if (theme == 2) return false;
        int t = STILL.get("pv" + theme);
        if (t < 0) return false;
        part(t, d[0], d[1], d[2], d[3], 0, 0, 1, 1, 1f, false);
        return true;
    }

    /** What the Game Sky looks like in a game: the sky you picked with a bit of a map in front. small: for the little card. */
    static void gamePreview(Minecraft mc, Module m, float[] d, boolean small) {
        float x = d[0], y = d[1], w = d[2], h = d[3], b = Math.min(1f, m.getF("bright"));
        double wide = 52 * w / Math.max(1.0, h), time = (System.currentTimeMillis() % 86400000L) / 1000.0 * m.getF("speed");
        int k = gameSky(m), th = m.getI("theme");
        boolean on = m.isOn() || !small;
        if (!on) Ui.gradV(x, y, w, h, 0x78A7FF, 0xC0D8FF);
        else if (k >= 0) {
            int t = (small ? SMALL : LOOK).get("sky" + k);
            if (t < 0) Ui.round(x, y, w, h, 0, 0xFF000000 | FOG[k]);
            else { double u = time * 0.12 / 360.0 + 0.1; part(t, x, y, w, h, u, (90 - 40) / TALL, u + wide / 360.0, (90 + 12) / TALL, b, false); }
        } else if (th > 2 || !SkyShader.small(mc, d, m)) {
            int a = SkyShader.skyColor(m, "c0") & 0xFFFFFF, c = SkyShader.skyColor(m, "c1") & 0xFFFFFF, e = SkyShader.skyColor(m, "c2") & 0xFFFFFF;
            int top = th == 3 ? Theme.mix(c, a, 0.5f) & 0xFFFFFF : a;
            Ui.gradV(x, y, w, h * 0.45f, dim(top, b), dim(c, b));
            Ui.gradV(x, y + h * 0.45f, w, h * 0.55f, dim(c, b), dim(e, b));
            if (th == 3 && m.getB("stars")) {
                java.util.Random r = new java.util.Random(7);
                for (int i = 0; i < 40; i++) {
                    float q = r.nextFloat(), s = small ? 0.6f : 1.2f;
                    Ui.round(x + r.nextFloat() * (w - 2), y + r.nextFloat() * h * 0.62f, s, s, 0, Theme.alpha(0xFFE6EEFF, (int) (90 + 140 * (0.5 + 0.5 * Math.sin(time * 1.7 + q * 80)))));
                }
            }
        }
        mc.getTextureManager().bindTexture(GROUND);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        part(-1, x, y, w, h, 0, 0, 1, 1, 1f, true);
    }

    private static int dim(int c, float b) { return Theme.mix(0xFF000000, 0xFF000000 | c, b) & 0xFFFFFF; }
    private static int dome = -1;

    /** The number of the painted sky this Game Sky setting uses, or -1. */
    static int gameSky(Module m) {
        int i = m == null || m.opt("theme") == null ? -1 : m.getI("theme") - GAME_FIRST;
        return i >= 0 && i < SKIES.length ? i : -1;
    }

    /** Draws the painted sky around the camera. False while it is still loading. */
    static boolean dome(Module m) {
        int k = gameSky(m);
        if (k < 0) return false;
        int t = GAME.get("sky" + k);
        if (t < 0) return false;
        com.openclient.gl.GlStateManager.disableLighting();
        com.openclient.gl.GlStateManager.disableFog();
        com.openclient.gl.GlStateManager.disableBlend();
        com.openclient.gl.GlStateManager.disableAlpha();
        com.openclient.gl.GlStateManager.disableCull();
        com.openclient.gl.GlStateManager.disableDepth();
        com.openclient.gl.GlStateManager.depthMask(false);
        com.openclient.gl.GlStateManager.enableTexture2D();
        com.openclient.gl.GlStateManager.bindTexture(t);
        float b = Math.min(1f, m.getF("bright"));
        com.openclient.gl.GlStateManager.color(b, b, b, 1f);
        if (dome < 0) dome = build();
        com.openclient.gl.GlStateManager.pushMatrix();
        com.openclient.gl.GlStateManager.rotate((float) ((System.currentTimeMillis() % 86400000L) / 1000.0 * 0.12 * m.getF("speed") % 360.0), 0f, 1f, 0f);
        com.openclient.gl.GL11.glCallList(dome);
        com.openclient.gl.GlStateManager.popMatrix();
        com.openclient.gl.GlStateManager.color(1f, 1f, 1f, 1f);
        return true;
    }

    private static int build() {
        int l = com.openclient.gl.GLAllocation.generateDisplayLists(1);
        final int LON = 64, LAT = 28;
        final double R = 60;
        com.openclient.gl.GL11.glNewList(l, com.openclient.gl.GL11.GL_COMPILE);
        com.openclient.gl.GL11.glBegin(com.openclient.gl.GL11.GL_QUADS);
        for (int i = 0; i < LAT; i++)
            for (int j = 0; j < LON; j++) {
                point(i, j, LON, LAT, R); point(i, j + 1, LON, LAT, R); point(i + 1, j + 1, LON, LAT, R); point(i + 1, j, LON, LAT, R);
            }
        for (int j = 0; j < LON; j++) {                                  // the floor: the last line of the picture, which is one color
            double a0 = 2 * Math.PI * j / LON, a1 = 2 * Math.PI * (j + 1) / LON, y = -R * Math.sin(Math.toRadians(DOWN)), r = R * Math.cos(Math.toRadians(DOWN));
            com.openclient.gl.GL11.glTexCoord2f(0.5f, 0.999f);
            com.openclient.gl.GL11.glVertex3d(0, -R, 0); com.openclient.gl.GL11.glVertex3d(0, -R, 0);
            com.openclient.gl.GL11.glVertex3d(r * Math.sin(a1), y, r * Math.cos(a1)); com.openclient.gl.GL11.glVertex3d(r * Math.sin(a0), y, r * Math.cos(a0));
        }
        com.openclient.gl.GL11.glEnd();
        com.openclient.gl.GL11.glEndList();
        return l;
    }

    private static void point(int i, int j, int lon, int lat, double R) {
        double el = Math.toRadians(90 - TALL * i / lat), az = 2 * Math.PI * j / lon;
        com.openclient.gl.GL11.glTexCoord2f(j / (float) lon, i / (float) lat);
        com.openclient.gl.GL11.glVertex3d(R * Math.cos(el) * Math.sin(az), R * Math.sin(el), R * Math.cos(el) * Math.cos(az));
    }

    /** The title screen's background: a scene, or one of the skies. dst = {x, y, w, h} for the small preview, null = the whole screen. */
    static boolean menu(Module m, int w, int h, float[] dst) {
        int th = m.getI("theme");
        if (th < MENU_SCENE) return false;
        boolean scene = th < MENU_SKY;
        int t = MENU.get(scene ? "bg" + (th - MENU_SCENE) : "sky" + (th - MENU_SKY));
        if (t < 0) {                                                      // still being read: its color for a moment, not another background
            if (dst != null) return false;
            int c = scene ? th == MENU_SCENE ? 0xF7A8D8 : 0x2A1766 : FOG[th - MENU_SKY];
            Ui.gradV(0, 0, w, h, dim(c, 0.8f), c);
            return true;
        }
        float x = dst == null ? 0 : dst[0], y = dst == null ? 0 : dst[1], ww = dst == null ? w : dst[2], hh = dst == null ? h : dst[3];
        boolean still = Registry.reduceMotion != null && Registry.reduceMotion.isOn();
        double time = still ? 0 : (System.currentTimeMillis() % 86400000L) / 1000.0 * m.getF("speed");
        double u0, v0, u1, v1, asp = ww / Math.max(1.0, hh);
        if (scene) {                                                      // fills the screen, and slowly drifts
            double pic = MENU.w / (double) MENU.h, zoom = 1.06, sw = Math.min(1, asp / pic) / zoom, sh = Math.min(1, pic / asp) / zoom;
            double dx = (1 - sw) / 2, dy = (1 - sh) / 2;
            u0 = dx + dx * Math.sin(time * 0.10); v0 = dy + dy * 0.8 * Math.sin(time * 0.073 + 1);
            u1 = u0 + sw; v1 = v0 + sh;
        } else {                                                          // a window into the sky that slowly turns
            double tall = 52, wide = tall * asp;
            u0 = 0.06 + time * 0.12 / 360.0; u1 = u0 + wide / 360.0;
            v0 = (90 - 46) / TALL; v1 = v0 + tall / TALL;
        }
        float b = Math.min(1f, m.getF("bright"));
        GlStateManager.disableLighting();
        GlStateManager.disableAlpha();
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
        GlStateManager.bindTexture(t);
        GlStateManager.color(b, b, b, 1f);
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2d(u0, v1); GL11.glVertex2f(x, y + hh);
        GL11.glTexCoord2d(u1, v1); GL11.glVertex2f(x + ww, y + hh);
        GL11.glTexCoord2d(u1, v0); GL11.glVertex2f(x + ww, y);
        GL11.glTexCoord2d(u0, v0); GL11.glVertex2f(x, y);
        GL11.glEnd();
        GlStateManager.enableAlpha();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.color(1f, 1f, 1f, 1f);
        return true;
    }

    /** Minecraft's block clouds do not fit in front of a painted sky, so they stay away while one is on (asked by OptionsMixin). */
    public static boolean noClouds() {
        Module m = Registry.gameSky;
        return m != null && gameSky(m) >= 0 && m.getB("noclouds") && GameSky.active();
    }

    static void clouds(Object mc) {}

    static String[] plus(String[] a, String[]... more) {
        java.util.List<String> l = new java.util.ArrayList<String>(java.util.Arrays.asList(a));
        for (String[] x : more) l.addAll(java.util.Arrays.asList(x));
        return l.toArray(new String[0]);
    }
}
