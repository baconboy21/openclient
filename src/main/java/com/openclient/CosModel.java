package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.OpenGlHelper;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.GZIPInputStream;

/**
 * A model made in Blender (wings, hats, masks, pets): one picture and a few lists of triangles, kept on the graphics card,
 * so drawing one is a single quick call. The light is already painted into the corners. Units are 1/16 block, like the player model.
 *
 * Each list has a kind (0 solid, 1 glowing, 2 see-through glow) and a group (so wings can flap: 0 middle, 1 left, 2 right).
 */
public final class CosModel {
    private static final Map<String, CosModel> ALL = new HashMap<String, CosModel>();
    private static final int SETS = 3;                    // 0 = its own colors, 1 = gray (gets one color or a rainbow), 2 = two colors

    private static final class Part { int kind, group; int[] list = {-1, -1, -1}; short[] p; short[] u; byte[] c; int[] ix; }

    private final String name;
    private volatile boolean ready = false, failed = false;
    private Part[] parts;
    private float unit = 1f;
    private BufferedImage pic;
    private final int[] tex = {-1, -1};
    private int two1 = 0, two2 = 0;
    private float size = 1f;
    long used;

    private CosModel(String name) { this.name = name; }

    /** The model with this name, or null while it is still being read. */
    static CosModel get(String name) {
        CosModel m = ALL.get(name);
        if (m == null) {
            final CosModel n = m = new CosModel(name);
            ALL.put(name, n);
            Thread t = new Thread(new Runnable() {
                public void run() {
                    try { n.read(); n.ready = true; }
                    catch (Throwable e) { n.failed = true; System.out.println("[OpenClient] " + n.name + " could not be read: " + e); }
                }
            }, "OpenClient model");
            t.setDaemon(true);
            t.start();
        }
        if (!m.ready) return null;
        m.used = System.currentTimeMillis();
        return m;
    }

    /** Frees models you have not worn for two minutes (so trying on everything does not fill the memory). */
    static void tidy() {
        long now = System.currentTimeMillis();
        for (java.util.Iterator<CosModel> it = ALL.values().iterator(); it.hasNext(); ) {
            CosModel m = it.next();
            if (!m.ready || now - m.used < 120000L) continue;
            for (Part p : m.parts) for (int l : p.list) if (l >= 0) GLAllocation.deleteDisplayLists(l);
            for (int t : m.tex) if (t >= 0) GL11.glDeleteTextures(t);
            it.remove();
        }
    }

    private static byte[] all(InputStream in) throws Exception {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        try {
            byte[] b = new byte[65536];
            int n;
            while ((n = in.read(b)) > 0) o.write(b, 0, n);
        } finally { in.close(); }
        return o.toByteArray();
    }

    private void read() throws Exception {
        InputStream in = CosModel.class.getResourceAsStream("/assets/openclient/models/cos/" + name + ".ocm");
        if (in == null) throw new IllegalStateException("missing");
        ByteBuffer b = ByteBuffer.wrap(all(new GZIPInputStream(in))).order(ByteOrder.LITTLE_ENDIAN);
        if (b.getInt() != 0x314D434F) throw new IllegalStateException("not a model");       // "OCM1"
        unit = b.getFloat();
        Part[] ps = new Part[b.get()];
        b.getShort(); b.getShort();
        for (int i = 0; i < ps.length; i++) {
            Part p = ps[i] = new Part();
            p.group = b.get(); p.kind = b.get();
            int n = b.getInt(), k = b.getInt();
            p.p = new short[n * 3]; p.u = new short[n * 2]; p.c = new byte[n * 4];
            for (int v = 0; v < n; v++) {
                for (int c = 0; c < 3; c++) { p.p[v * 3 + c] = b.getShort(); size = Math.max(size, Math.abs(p.p[v * 3 + c] * unit)); }
                p.u[v * 2] = b.getShort(); p.u[v * 2 + 1] = b.getShort();
                b.get(p.c, v * 4, 4);
            }
            p.ix = new int[k];
            for (int c = 0; c < k; c++) p.ix[c] = b.getInt();
        }
        parts = ps;
        pic = ImageIO.read(CosModel.class.getResourceAsStream("/assets/openclient/textures/cos/" + name + ".png"));
    }

    private int texture(boolean gray) {
        int g = gray ? 1 : 0;
        if (tex[g] >= 0) return tex[g];
        int w = pic.getWidth(), h = pic.getHeight();
        int[] px = pic.getRGB(0, 0, w, h, null, 0, w);
        ByteBuffer b = ByteBuffer.allocateDirect(w * h * 4);
        for (int c : px) {
            int r = (c >> 16) & 255, gg = (c >> 8) & 255, bl = c & 255;
            if (gray) r = gg = bl = light(r, gg, bl);
            b.put((byte) r).put((byte) gg).put((byte) bl).put((byte) (c >>> 24));
        }
        ((java.nio.Buffer) b).flip();
        int t = GL11.glGenTextures();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, t);
        GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 4);
        GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, 0);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, w, h, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, b);
        return tex[g] = t;
    }

    /** How bright a color is, pushed up a bit so a new color on top of it stays strong. */
    private static int light(int r, int g, int b) {
        float l = Math.max(r, Math.max(g, b)) * 0.6f + (r * 0.3f + g * 0.59f + b * 0.11f) * 0.4f;
        return Math.min(255, Math.round((float) Math.pow(l / 255f, 0.75) * 255f));
    }

    private void list(Part p, int set) {
        if (p.list[set] >= 0) return;
        int l = p.list[set] = GLAllocation.generateDisplayLists(1);
        GL11.glNewList(l, GL11.GL_COMPILE);
        GL11.glBegin(GL11.GL_TRIANGLES);
        for (int i : p.ix) {
            int r = p.c[i * 4] & 255, g = p.c[i * 4 + 1] & 255, b = p.c[i * 4 + 2] & 255;
            float x = p.p[i * 3] * unit, y = p.p[i * 3 + 1] * unit, z = p.p[i * 3 + 2] * unit;
            if (set > 0) r = g = b = light(r, g, b);
            if (set == 2) {                                             // the first color in the middle, the second one at the ends
                float k = Math.min(1f, (float) Math.sqrt(x * x + y * y * 0.5f + z * z) / (size * 0.85f));
                k = k * k * (3 - 2 * k);
                r = (int) (r * mix((two1 >> 16) & 255, (two2 >> 16) & 255, k) / 255f);
                g = (int) (g * mix((two1 >> 8) & 255, (two2 >> 8) & 255, k) / 255f);
                b = (int) (b * mix(two1 & 255, two2 & 255, k) / 255f);
            }
            Gl.c4b((byte) r, (byte) g, (byte) b, p.c[i * 4 + 3]);
            GL11.glTexCoord2f((p.u[i * 2] & 0xFFFF) / 65535f, (p.u[i * 2 + 1] & 0xFFFF) / 65535f);
            GL11.glVertex3f(x, y, z);
        }
        GL11.glEnd();
        GL11.glEndList();
    }

    private static float mix(float a, float b, float k) { return a + (b - a) * k; }

    /** How a cosmetic is colored: 0 its own look, 1 one color, 2 two colors, 3 rainbow. */
    static final class Paint {
        int mode = 0, c1 = 0xFFFFFF, c2 = 0xFFFFFF;
        float glow = 1f, light = 1f, alpha = 1f;
    }

    private static final String[] MODES = {"Its own colors", "One color", "Two colors", "Rainbow"};

    /** The color settings every new cosmetic has. */
    static Module options(Module m) {
        m.cycle("cmode", "Color", MODES, 0).col("cc1", "Color 1", 0x55AAFF).col("cc2", "Color 2", 0xFF66CC).num("cglow", "Glow strength", 0f, 2f, 0.1f, 1f);
        final Module f = m;
        m.opt("cc1").showIf = new Module.ShowIf() { public boolean show() { int k = f.getI("cmode"); return k == 1 || k == 2; } };
        m.opt("cc2").showIf = new Module.ShowIf() { public boolean show() { return f.getI("cmode") == 2; } };
        return m;
    }

    static Paint paint(Module m, float light) {
        Paint p = new Paint();
        p.mode = m.getI("cmode"); p.c1 = m.color("cc1") & 0xFFFFFF; p.c2 = m.color("cc2") & 0xFFFFFF;
        p.glow = m.getF("cglow"); p.light = light;
        return p;
    }

    /** How bright it is where this player stands (1 = full light, also in menus). */
    static float lightAt(net.minecraft.entity.Entity e) {
        Minecraft mc = Minecraft.getMinecraft();
        if (e == null || e.worldObj == null || mc.theWorld == null) return 1f;
        float b = e.worldObj.getLightBrightness(new net.minecraft.util.BlockPos(e.posX, e.posY + 1.0, e.posZ));
        return Math.min(1f, 0.22f + 0.78f * b + 0.25f * Math.min(1f, mc.gameSettings.gammaSetting) * (1f - b));
    }

    private static final FloatBuffer CONST = GLAllocation.createDirectFloatBuffer(4);

    /** Vulkan has no extra color slot. A tiny one-color picture where Minecraft's light would be does the same. */
    private static final java.util.Map<Integer, Integer> SOLID = new java.util.HashMap<Integer, Integer>();
    private static void vulkanTint(float r, float g, float b, float a) {
        if (a < 0.999f && GL11.glGetInteger(GL11.GL_BLEND_DST) == GL11.GL_ONE) { r *= a; g *= a; b *= a; }      // added light: less of it looks the same as see-through
        int c = Math.max(0, Math.min(63, Math.round(r * 63))) << 12 | Math.max(0, Math.min(63, Math.round(g * 63))) << 6 | Math.max(0, Math.min(63, Math.round(b * 63)));
        Integer t = SOLID.get(c);
        OpenGlHelper.setActiveTexture(OpenGlHelper.lightmapTexUnit);
        if (t == null) {
            t = GL11.glGenTextures();
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, t);
            ByteBuffer px = ByteBuffer.allocateDirect(16);
            for (int i = 0; i < 4; i++) px.put((byte) ((c >> 12 & 63) * 255 / 63)).put((byte) ((c >> 6 & 63) * 255 / 63)).put((byte) ((c & 63) * 255 / 63)).put((byte) 255);
            ((java.nio.Buffer) px).flip();
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, 2, 2, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, px);
            SOLID.put(c, t);
        } else GL11.glBindTexture(GL11.GL_TEXTURE_2D, t);
        OpenGlHelper.setActiveTexture(OpenGlHelper.defaultTexUnit);
    }

    /** Everything drawn from here on is multiplied with this color (it uses the second picture slot of the graphics card, like Minecraft's own light). */
    static void tint(float r, float g, float b, float a) {
        if (Vk.on()) { vulkanTint(r, g, b, a); return; }
        OpenGlHelper.setActiveTexture(OpenGlHelper.lightmapTexUnit);
        ((java.nio.Buffer) CONST).clear();
        CONST.put(r).put(g).put(b).put(a);
        ((java.nio.Buffer) CONST).flip();
        GL11.glTexEnv(GL11.GL_TEXTURE_ENV, GL11.GL_TEXTURE_ENV_COLOR, CONST);
        OpenGlHelper.setActiveTexture(OpenGlHelper.defaultTexUnit);
    }

    /** Sets the drawing up. Always followed by end(), which puts every setting back exactly as it was. */
    static void begin() {
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_TEXTURE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_CURRENT_BIT | GL11.GL_LIGHTING_BIT | GL11.GL_POLYGON_BIT | GL11.GL_LINE_BIT);
        OpenGlHelper.setActiveTexture(OpenGlHelper.lightmapTexUnit);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, white());
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL11.GL_TEXTURE_ENV_MODE, GL13.GL_COMBINE);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_COMBINE_RGB, GL11.GL_MODULATE);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_SOURCE0_RGB, GL13.GL_PREVIOUS);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_SOURCE1_RGB, GL13.GL_CONSTANT);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_OPERAND0_RGB, GL11.GL_SRC_COLOR);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_OPERAND1_RGB, GL11.GL_SRC_COLOR);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_COMBINE_ALPHA, GL11.GL_MODULATE);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_SOURCE0_ALPHA, GL13.GL_PREVIOUS);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_SOURCE1_ALPHA, GL13.GL_CONSTANT);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_OPERAND0_ALPHA, GL11.GL_SRC_ALPHA);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_OPERAND1_ALPHA, GL11.GL_SRC_ALPHA);
        GL11.glTexEnvf(GL11.GL_TEXTURE_ENV, GL13.GL_RGB_SCALE, 1f);
        GL11.glTexEnvf(GL11.GL_TEXTURE_ENV, GL11.GL_ALPHA_SCALE, 1f);
        OpenGlHelper.setActiveTexture(OpenGlHelper.defaultTexUnit);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL11.GL_TEXTURE_ENV_MODE, GL11.GL_MODULATE);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glDisable(GL11.GL_COLOR_MATERIAL);
        GL11.glEnable(GL11.GL_ALPHA_TEST);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glDepthFunc(GL11.GL_LEQUAL);
        GL11.glShadeModel(GL11.GL_SMOOTH);
    }

    static void end() {
        OpenGlHelper.setActiveTexture(OpenGlHelper.defaultTexUnit);
        GL11.glPopAttrib();
    }

    private static int white = -1;
    private static int white() {
        if (white >= 0) return white;
        white = GL11.glGenTextures();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, white);
        ByteBuffer b = ByteBuffer.allocateDirect(16);
        for (int i = 0; i < 16; i++) b.put((byte) 255);
        ((java.nio.Buffer) b).flip();
        GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, 0);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, 2, 2, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, b);
        return white;
    }

    /** Moves one group before it is drawn (flapping, spinning). */
    interface Mover { void move(int group); }

    /** Draws the whole model where the drawing space is now (1 unit = 1/16 block, the player model's way round). */
    void draw(Paint p, Mover mv) {
        begin();
        try {
            int set = p.mode == 0 ? 0 : p.mode == 2 ? 2 : 1;
            if (set == 2 && (two1 != p.c1 || two2 != p.c2)) {
                two1 = p.c1; two2 = p.c2;
                for (Part q : parts) if (q.list[2] >= 0) { GLAllocation.deleteDisplayLists(q.list[2]); q.list[2] = -1; }
            }
            for (Part q : parts) list(q, set);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture(set > 0));
            float r = 1f, g = 1f, b = 1f;
            if (set == 1) {
                int c = p.mode == 3 ? java.awt.Color.HSBtoRGB((System.currentTimeMillis() % 5000L) / 5000f, 0.75f, 1f) : p.c1;
                r = ((c >> 16) & 255) / 255f; g = ((c >> 8) & 255) / 255f; b = (c & 255) / 255f;
            }
            for (int kind = 0; kind < 3; kind++) {
                float l = kind == 0 ? p.light : Math.min(1f, 0.25f + 0.75f * p.glow);
                tint(r * l, g * l, b * l, kind == 2 ? p.alpha * Math.min(1f, p.glow) : p.alpha);
                GL11.glDepthMask(kind != 2);
                GL11.glAlphaFunc(GL11.GL_GREATER, kind == 2 ? 0.01f : 0.35f * p.alpha);
                GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
                run(kind, set, mv);
            }
            if (p.glow > 1.01f && Cosmetics.quality() != Cosmetics.LOW) {      // stronger glow: the glowing parts once more, as added light
                float k = Math.min(1f, p.glow - 1f) * 0.7f;
                GL11.glDepthMask(false);
                GL11.glAlphaFunc(GL11.GL_GREATER, 0.01f);
                GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
                tint(r, g, b, k * p.alpha);
                run(1, set, mv);
                run(2, set, mv);
            }
        } finally {
            end();
        }
    }

    private void run(int kind, int set, Mover mv) {
        for (Part q : parts) {
            if (q.kind != kind) continue;
            if (mv == null) { GL11.glCallList(q.list[set]); continue; }
            GL11.glPushMatrix();
            mv.move(q.group);
            GL11.glCallList(q.list[set]);
            GL11.glPopMatrix();
        }
    }
}
