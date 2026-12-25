package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.client.renderer.texture.ITextureObject;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GLContext;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.HashMap;
import java.util.Map;

/**
 * Custom Sword: the Green Saber (a curved green blade with black cracks, five round holes, a silver edge and gold
 * parts, made and animated in Blender).
 *
 * All of its moves are in saber.sab: for 60 moments a second, where the saber and your arm are in front of the camera.
 * It is always held with one hand. Clicking plays a combo of 3, 4 or 5 hits, one hit per click (one click = one slash).
 * A click during a hit is remembered, so the next hit flows on right after it. After the last hit it loops back to
 * hit 1. Clicking faster plays the hits a bit faster. Blocking raises the saber, and clicking while blocking (block
 * hitting) slashes with the guard still up. F looks at both sides of it and spins it in a circle.
 *
 * This is ONLY a picture. It never changes when or how you hit, your reach or anything sent to the server.
 */
public final class Saber {
    private Saber() {}

    // =================================================================== the saber file

    static final class Clip {
        float[][] knife, arm;                            // {x, y, z, qx, qy, qz, qw} for every moment
        float[] cuts;                                    // combos: when each hit ends (seconds)
        float seconds, fps;
    }

    /** One piece of the saber: its corners (x y z u v nx ny nz), later only its number on the graphics card. */
    static final class Part {
        float[] v;
        int list = -1;
        int list() {
            if (list < 0) { list = build(v); v = null; }
            return list;
        }
    }

    static final class Data {
        Part blade, edge, gold, grip;                    // green blade ("Blade color" changes it), silver edge, gold parts, handle
        final Map<String, Clip> clips = new HashMap<String, Clip>();
    }

    /** The picture, and the same picture with a white-gray blade that takes on your own color. */
    private static final ResourceLocation TEX = new ResourceLocation("openclient", "textures/knives/saber.png"),
            TINT = new ResourceLocation("openclient", "textures/knives/saber_tint.png");
    /** How strong each part shines. */
    private static final float BLADE_SHINE = 0.10f, EDGE_SHINE = 0.55f, GOLD_SHINE = 0.60f;
    /** Light on the sides that face away (Minecraft uses 0.4): a bit more, so the green stays bright while blocking. */
    private static final float AMBIENT = 0.58f;

    private static Data data;
    private static boolean failed = false;
    private static final ResourceLocation ENV = new ResourceLocation("openclient", "textures/knives/katana_env.png");
    /** The view the moves were made for (up and down, in degrees). */
    private static final float FOVY = 70f;
    /** One skin pixel of your arm, how far the hand end is from the arm's middle point, and how much longer the arm is drawn. */
    private static final float ARM_PX = 0.056f, ARM_TIP = 0.13f, ARM_STRETCH = 3f;

    static Data data() {
        if (data != null || failed) return data;
        try {
            data = read();
        } catch (Throwable t) {
            failed = true;
            System.out.println("[OpenClient] saber could not be read: " + t);
        }
        return data;
    }

    private static byte[] readAll(String path) throws Exception {
        InputStream in = Saber.class.getResourceAsStream(path);
        if (in == null) throw new IllegalStateException("missing " + path);
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return out.toByteArray();
        } finally {
            in.close();
        }
    }

    private static float[] floats(ByteBuffer bb, int n) {
        float[] f = new float[n];
        for (int i = 0; i < n; i++) f[i] = bb.getFloat();
        return f;
    }

    private static Part part(ByteBuffer bb) {
        Part p = new Part();
        p.v = floats(bb, bb.getInt() * 8);
        return p;
    }

    /** "SAB1", the four parts, then every move. */
    private static Data read() throws Exception {
        ByteBuffer bb = ByteBuffer.wrap(readAll("/assets/openclient/knives/saber.sab")).order(ByteOrder.LITTLE_ENDIAN);
        byte[] magic = new byte[4];
        bb.get(magic);
        if (!"SAB1".equals(new String(magic, "US-ASCII"))) throw new IllegalStateException("not a saber file");
        Data d = new Data();
        d.blade = part(bb);
        d.edge = part(bb);
        d.gold = part(bb);
        d.grip = part(bb);
        int n = bb.getInt();
        for (int i = 0; i < n; i++) {
            byte[] nm = new byte[bb.getInt()];
            bb.get(nm);
            Clip c = new Clip();
            c.cuts = floats(bb, bb.getInt());
            c.fps = bb.getFloat();
            int moments = bb.getInt();
            c.knife = new float[moments][];
            c.arm = new float[moments][];
            for (int f = 0; f < moments; f++) {
                c.knife[f] = floats(bb, 7);
                c.arm[f] = floats(bb, 7);
            }
            c.seconds = (moments - 1) / c.fps;
            d.clips.put(new String(nm, "UTF-8"), c);
        }
        String[] need = {"Draw", "Idle", "Inspect", "Combo_3", "Combo_4", "Combo_5", "Block_Hold", "Block_Hit"};
        for (String s : need) if (!d.clips.containsKey(s)) throw new IllegalStateException("missing move " + s);
        return d;
    }

    /** Sends a shape to the graphics card once (a display list); after that it is drawn with one call. */
    private static int build(float[] v) {
        int list = GLAllocation.generateDisplayLists(1);
        GL11.glNewList(list, GL11.GL_COMPILE);
        Tessellator t = Tessellator.getInstance();
        WorldRenderer w = t.getWorldRenderer();
        w.begin(GL11.GL_TRIANGLES, DefaultVertexFormats.POSITION_TEX_NORMAL);
        for (int i = 0; i + 7 < v.length; i += 8) {
            w.pos(v[i], v[i + 1], v[i + 2]).tex(v[i + 3], v[i + 4]).normal(v[i + 5], v[i + 6], v[i + 7]).endVertex();
        }
        t.draw();
        GL11.glEndList();
        return list;
    }

    // =================================================================== poses

    /** Between two poses. A pose is {saber, arm}. */
    private static float[][] mix(float[][] a, float[][] b, float k) {
        if (k <= 0f) return a;
        if (k >= 1f) return b;
        return new float[][]{lerp(a[0], b[0], k), lerp(a[1], b[1], k)};
    }

    private static float[] lerp(float[] a, float[] b, float k) {
        float[] o = new float[7];
        for (int c = 0; c < 3; c++) o[c] = a[c] + (b[c] - a[c]) * k;
        float dot = a[3] * b[3] + a[4] * b[4] + a[5] * b[5] + a[6] * b[6];
        float s = dot < 0 ? -1f : 1f, len = 0f;
        for (int c = 3; c < 7; c++) { o[c] = a[c] + (b[c] * s - a[c]) * k; len += o[c] * o[c]; }
        len = (float) Math.sqrt(len);
        if (len > 1e-6f) for (int c = 3; c < 7; c++) o[c] /= len;
        return o;
    }

    /** A move at a time in seconds. */
    private static float[][] at(Data d, Clip c, float sec) {
        float f = clamp(sec * c.fps, 0f, c.knife.length - 1);
        int i = Math.min((int) f, c.knife.length - 1), n = Math.min(i + 1, c.knife.length - 1);
        return new float[][]{lerp(c.knife[i], c.knife[n], f - i), lerp(c.arm[i], c.arm[n], f - i)};
    }

    private static final FloatBuffer MAT = GLAllocation.createDirectFloatBuffer(16);

    private static void apply(float[] t) {
        float x = t[3], y = t[4], z = t[5], w = t[6];
        ((java.nio.Buffer) MAT).clear();              // (cast: the game runs on Java 8)
        MAT.put(1 - 2 * (y * y + z * z)).put(2 * (x * y + z * w)).put(2 * (x * z - y * w)).put(0f);
        MAT.put(2 * (x * y - z * w)).put(1 - 2 * (x * x + z * z)).put(2 * (y * z + x * w)).put(0f);
        MAT.put(2 * (x * z + y * w)).put(2 * (y * z - x * w)).put(1 - 2 * (x * x + y * y)).put(0f);
        MAT.put(t[0]).put(t[1]).put(t[2]).put(1f);
        ((java.nio.Buffer) MAT).flip();
        GL11.glMultMatrix(MAT);
    }

    private static float clamp(float v, float lo, float hi) { return v < lo ? lo : (v > hi ? hi : v); }
    private static float ease(float k) { k = clamp(k, 0f, 1f); return k * k * (3f - 2f * k); }

    // =================================================================== what you are doing with it

    private static final int IDLE = 0, EQUIP = 1, INSPECT = 2, HIT = 3, HOLD = 4, RECOVER = 5;
    private static final float HOLD_S = 0.10f, RECOVER_S = 0.30f, BLEND_S = 0.10f, CHAIN_S = 0.6f, GUARD_S = 0.14f;

    private static int mode = IDLE;
    private static long start = 0L, idleStart = 0L;
    private static Clip comboClip;                        // the combo that is playing (it keeps its length until it is over)
    private static int hit = 0;                           // which hit of the combo
    private static float rate = 1f;                       // how fast this hit plays
    private static boolean queued = false;                // clicked during a hit: the next hit follows right after it
    private static long lastEnd = 0L;

    private static float[][] shown, from;                 // what is on screen, and where a new move blends from
    private static long fromT = 0L;

    static boolean blocking = false;                      // (the preview screen sets this too)
    private static float guard = 0f;
    private static long lastFrame = 0L, tapStart = 0L;
    private static float tapRate = 1f;
    private static float[][] guardShown, tapFrom;          // so a new block-hit starts smoothly from the last one

    private static final long[] clicks = new long[24];
    private static int ci = 0;

    private static float speed() {
        Module m = Registry.customSword;
        return m == null ? 1f : Math.max(0.1f, m.getF("speed"));
    }

    /** How fast you click right now: faster clicks = a bit faster combo, but never crazy. */
    private static float clickSpeed(long now) {
        int n = 0;
        for (long t : clicks) if (now - t < 1000L) n++;
        return clamp(0.86f + 0.045f * n, 0.9f, 1.35f);
    }

    /** True when the saber is picked and you hold a sword with no menu open. */
    static boolean active() {
        Minecraft mc = Minecraft.getMinecraft();
        return Knives.isSaber() && mc.currentScreen == null && Knives.firstPerson(mc.thePlayer);
    }

    private static void begin(int newMode, long at, long now) {
        if (shown != null) { from = shown; fromT = now; }
        mode = newMode;
        start = at;
        queued = false;
    }

    static void equip() {
        if (mode == HIT) return;
        shown = null;                                     // it comes up from below the screen: nothing to blend from
        from = null;
        begin(EQUIP, now(), now());
    }

    static void inspect() {
        if (mode == HIT || mode == EQUIP || blocking) return;
        if (mode == INSPECT && now() - start < 400L) return;
        begin(INSPECT, now(), now());
    }

    /** Every game tick while you hold the saber: F inspects it. */
    static void tick(Module m) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.currentScreen == null && Keys.pressed("saber_inspect", m.getI("key"))) inspect();
    }

    /** Every left click (straight from the mouse, so no click is missed). */
    public static void onClick() {
        if (active()) click();
    }

    /** A click: a block-hit slash while blocking, else the next hit (or remember it if a hit is still going). */
    static void click() {
        Data d = data();
        if (d == null) return;
        long now = now();
        clicks[ci++ % clicks.length] = now;
        if (blocking) {
            float s = (now - tapStart) / 1000f * tapRate;
            if (s > d.clips.get("Block_Hit").seconds * 0.6f) { tapFrom = guardShown; tapStart = now; tapRate = clickSpeed(now) * speed(); }
            return;
        }
        if (mode == HIT) { queued = true; return; }        // spam clicking: one hit at a time
        boolean chain = comboClip != null && (mode == HOLD || mode == RECOVER) && now - lastEnd < (long) (CHAIN_S * 1000f);
        startHit(d, chain ? hit + 1 : 0, now, now);
    }

    private static void startHit(Data d, int which, long at, long now) {
        if (comboClip == null || which == 0 || which >= comboClip.cuts.length) {   // (loops back to hit 1)
            Module m = Registry.customSword;
            int len = m == null ? 5 : 3 + Math.max(0, Math.min(2, m.getI("combo")));
            comboClip = d.clips.get("Combo_" + len);
            which = 0;
        }
        hit = which;
        rate = clickSpeed(now) * speed();
        begin(HIT, at, now);
    }

    /** Where knife and arm are right now (without blocking). Also moves on to the next step when one has finished. */
    private static float[][] base(Data d, long now) {
        float t = (now - start) / 1000f;
        if (mode == EQUIP) {
            Clip c = d.clips.get("Draw");
            if (t * speed() < c.seconds) return at(d, c, t * speed());
            mode = IDLE;
            idleStart = now;
        } else if (mode == INSPECT) {
            Clip c = d.clips.get("Inspect");
            if (t * speed() < c.seconds) return at(d, c, t * speed());
            mode = IDLE;
            idleStart = now;
        } else if (mode == HIT) {
            float a = hit == 0 ? 0f : comboClip.cuts[hit - 1], b = comboClip.cuts[hit];
            float s = a + t * rate;
            if (s < b) return at(d, comboClip, s);
            long end = Math.min(now, start + (long) ((b - a) / rate * 1000f));
            lastEnd = end;
            if (queued) {
                boolean last = hit + 1 >= comboClip.cuts.length;
                float[][] old = from;
                long oldT = fromT;
                startHit(d, hit + 1, end, now);
                if (!last) { from = old; fromT = oldT; }   // same combo: it already flows on, no blending needed
                float a2 = hit == 0 ? 0f : comboClip.cuts[hit - 1];
                return at(d, comboClip, Math.min(a2 + (now - start) / 1000f * rate, comboClip.cuts[hit]));
            }
            mode = HOLD;
            start = end;
            return at(d, comboClip, b);
        } else if (mode == HOLD || mode == RECOVER) {
            float[][] end = at(d, comboClip, comboClip.cuts[hit]);
            if (mode == HOLD) {
                if (t < HOLD_S) return end;
                mode = RECOVER;                            // nobody clicked again: glide back to holding it
                start = now;
                idleStart = now;
                t = 0f;
            }
            if (t < RECOVER_S) return mix(end, at(d, d.clips.get("Idle"), t), ease(t / RECOVER_S));
            mode = IDLE;
        }
        Clip c = d.clips.get("Idle");
        return at(d, c, ((now - idleStart) / 1000f) % c.seconds);
    }

    private static float[][] pose(Data d, long now) {
        float dt = lastFrame == 0L ? 0f : clamp((now - lastFrame) / 1000f, 0f, 0.1f);
        lastFrame = now;
        guard = clamp(guard + (blocking ? dt : -dt) / GUARD_S, 0f, 1f);
        if (blocking && mode == INSPECT) begin(IDLE, now, now);   // blocking stops an inspect
        float[][] p = base(d, now);
        if (from != null) {
            float k = (now - fromT) / 1000f / BLEND_S;
            if (k < 1f) p = mix(from, p, ease(k));
            else from = null;
        }
        if (guard > 0f) {
            Clip hold = d.clips.get("Block_Hold"), tap = d.clips.get("Block_Hit");
            float s = (now - tapStart) / 1000f * tapRate;
            float[][] g = s < tap.seconds ? at(d, tap, s) : at(d, hold, (now / 1000f) % hold.seconds);
            if (tapFrom != null) {
                float k = (now - tapStart) / 1000f / BLEND_S;
                if (k < 1f) g = mix(tapFrom, g, ease(k));
                else tapFrom = null;
            }
            guardShown = g;
            p = mix(p, g, ease(guard));
        } else {
            guardShown = null;
            tapFrom = null;
        }
        shown = p;
        return p;
    }

    // =================================================================== drawing

    private static final Map<ResourceLocation, Integer> smooth = new HashMap<ResourceLocation, Integer>();

    /** Uses a picture. The first time (and after a resource reload) it is made smooth, with smaller copies so it never flickers. */
    private static void bind(ResourceLocation r) {
        Minecraft mc = Minecraft.getMinecraft();
        mc.getTextureManager().bindTexture(r);
        ITextureObject o = mc.getTextureManager().getTexture(r);
        int id = o == null ? -1 : o.getGlTextureId();
        Integer done = smooth.get(r);
        if (done != null && done == id) return;
        smooth.put(r, id);
        boolean small = false;
        try {
            if (r != ENV && GLContext.getCapabilities().OpenGL30) { GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D); small = true; }
        } catch (Throwable t) {
            Knives.logOnce("saber picture", t);
        }
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, small ? GL11.GL_LINEAR_MIPMAP_LINEAR : GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
    }

    private static final FloatBuffer LIGHT = GLAllocation.createDirectFloatBuffer(4);

    private static void ambient(float a) {
        ((java.nio.Buffer) LIGHT).clear();
        LIGHT.put(a).put(a).put(a).put(1f);
        ((java.nio.Buffer) LIGHT).flip();
        GL11.glLightModel(GL11.GL_LIGHT_MODEL_AMBIENT, LIGHT);
    }

    /** The saber: its picture, then the metal shine on top. */
    private static void drawModel(Data d) {
        int col = Knives.bladeColor();
        float r = ((col >> 16) & 255) / 255f, g = ((col >> 8) & 255) / 255f, b = (col & 255) / 255f;
        boolean own = col != 0xFFFFFF;                     // you picked a color
        int blade = d.blade.list(), edge = d.edge.list(), gold = d.gold.list(), grip = d.grip.list();
        GlStateManager.disableCull();
        GlStateManager.enableTexture2D();
        ambient(AMBIENT);
        GlStateManager.color(1f, 1f, 1f, 1f);
        int skin = KnifeSkins.pick("saber");
        if (skin > 0) KnifeSkins.bind("saber_s" + skin);
        else bind(own ? TINT : TEX);
        GL11.glCallList(edge);
        GL11.glCallList(gold);
        GL11.glCallList(grip);
        GlStateManager.color(r, g, b, 1f);                 // "Blade color" colors the green part
        GL11.glCallList(blade);
        ambient(0.4f);                                     // back to Minecraft's own light
        GlStateManager.disableLighting();
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GL11.GL_ONE, GL11.GL_ONE);
        GlStateManager.depthMask(false);
        GlStateManager.depthFunc(GL11.GL_LEQUAL);
        bind(ENV);
        GL11.glTexGeni(GL11.GL_S, GL11.GL_TEXTURE_GEN_MODE, GL11.GL_SPHERE_MAP);
        GL11.glTexGeni(GL11.GL_T, GL11.GL_TEXTURE_GEN_MODE, GL11.GL_SPHERE_MAP);
        GL11.glEnable(GL11.GL_TEXTURE_GEN_S);
        GL11.glEnable(GL11.GL_TEXTURE_GEN_T);
        GlStateManager.color(BLADE_SHINE, BLADE_SHINE, BLADE_SHINE, 1f);
        GL11.glCallList(blade);
        GlStateManager.color(EDGE_SHINE, EDGE_SHINE, EDGE_SHINE, 1f);
        GL11.glCallList(edge);
        GlStateManager.color(GOLD_SHINE, GOLD_SHINE * 0.80f, GOLD_SHINE * 0.35f, 1f);
        GL11.glCallList(gold);
        GL11.glDisable(GL11.GL_TEXTURE_GEN_S);
        GL11.glDisable(GL11.GL_TEXTURE_GEN_T);
        KnifeSkins.glow("saber", skin, blade, edge);
        GlStateManager.depthMask(true);
        GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GlStateManager.disableBlend();
        GlStateManager.enableLighting();
        GlStateManager.enableCull();
        GlStateManager.color(1f, 1f, 1f, 1f);
    }

    /** Your right arm from your own skin, its hand end where the move says. */
    private static void drawArm(AbstractClientPlayer p, float[] t) {
        if (p == null || p.isInvisible()) return;
        Render<?> r = Minecraft.getMinecraft().getRenderManager().getEntityRenderObject(p);
        if (!(r instanceof RenderPlayer)) return;
        ModelPlayer m = ((RenderPlayer) r).getMainModel();
        ModelRenderer[] arms = {m.bipedRightArm, m.bipedRightArmwear};
        float[][] keep = new float[2][];
        for (int i = 0; i < 2; i++) {
            ModelRenderer a = arms[i];
            keep[i] = new float[]{a.rotationPointX, a.rotationPointY, a.rotationPointZ, a.rotateAngleX, a.rotateAngleY, a.rotateAngleZ};
            a.rotationPointX = 0; a.rotationPointY = 0; a.rotationPointZ = 0;
            a.rotateAngleX = 0; a.rotateAngleY = 0; a.rotateAngleZ = 0;
        }
        Minecraft.getMinecraft().getTextureManager().bindTexture(p.getLocationSkin());
        boolean slim = "slim".equals(p.getSkinType());
        GlStateManager.pushMatrix();
        apply(t);
        GlStateManager.rotate(180f, 0f, 1f, 0f);
        GlStateManager.translate(0f, ARM_TIP, 0f);         // the end of the hand
        float s = ARM_PX / 0.0625f;
        GlStateManager.scale(s, s * ARM_STRETCH, s);       // longer toward the shoulder, so its far end is always off screen
        GlStateManager.translate((slim ? 0.5f : 1f) * 0.0625f, -10f * 0.0625f, 0f);
        GlStateManager.color(1f, 1f, 1f, 1f);
        arms[0].render(0.0625f);
        arms[1].render(0.0625f);
        GlStateManager.popMatrix();
        for (int i = 0; i < 2; i++) {
            ModelRenderer a = arms[i];
            a.rotationPointX = keep[i][0]; a.rotationPointY = keep[i][1]; a.rotationPointZ = keep[i][2];
            a.rotateAngleX = keep[i][3]; a.rotateAngleY = keep[i][4]; a.rotateAngleZ = keep[i][5];
        }
    }

    private static final FloatBuffer PROJ = GLAllocation.createDirectFloatBuffer(16);

    /** First person: arm and saber. Called by Knives.drawFirstPerson (hand camera already set up). */
    static void drawFirstPerson(AbstractClientPlayer p) {
        Data d = data();
        if (d == null) return;
        blocking = p instanceof EntityPlayerSP && ((EntityPlayerSP) p).isBlocking();
        drawScene(d, p);
    }

    /** The whole scene in front of the camera. Also used by the preview screen. */
    static void drawScene(Data d, AbstractClientPlayer p) {
        float[][] now = pose(d, now());
        Module m = Registry.customSword;
        float size = m == null ? 1f : m.getF("size");
        float low = m == null ? 0f : m.getF("lower2") - 0.18f;   // "Height": the normal setting is exactly how it was made

        // Framed for a 70 degree view: zoom the hand picture to match the game's FOV so it always looks the same.
        ((java.nio.Buffer) PROJ).clear();
        GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, PROJ);
        float cur = Math.abs(PROJ.get(5));
        float want = (float) (1.0 / Math.tan(Math.toRadians(FOVY / 2f))) * size;
        float k = cur > 1e-4f ? want / cur : 1f;
        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.pushMatrix();
        GlStateManager.scale(k, k, 1f);
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(0f, -low, 0f);
            RenderHelper.enableStandardItemLighting();
            GlStateManager.enableRescaleNormal();
            GlStateManager.enableDepth();
            if (m == null || m.getB("arm")) drawArm(p, now[1]);
            GlStateManager.pushMatrix();
            apply(now[0]);
            drawModel(d);
            GlStateManager.popMatrix();
            GlStateManager.disableRescaleNormal();
            RenderHelper.disableStandardItemLighting();
        } finally {
            GlStateManager.popMatrix();
            GlStateManager.matrixMode(GL11.GL_PROJECTION);
            GlStateManager.popMatrix();
            GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        }
    }

    /** The saber in your hand in F5: the blade points forward and up, cutting edge ahead (no animation). */
    static void drawThirdPerson() {
        Data d = data();
        if (d == null) return;
        Module m = Registry.customSword;
        float s = 0.85f * (m == null ? 1f : m.getF("size"));
        GlStateManager.pushMatrix();
        GlStateManager.rotate(65f, 1f, 0f, 0f);
        GlStateManager.rotate(-90f, 0f, 1f, 0f);
        GlStateManager.rotate(180f, 0f, 0f, 1f);
        GlStateManager.scale(s, s, s);
        RenderHelper.enableStandardItemLighting();
        GlStateManager.enableRescaleNormal();
        drawModel(d);
        GlStateManager.disableRescaleNormal();
        RenderHelper.disableStandardItemLighting();
        GlStateManager.popMatrix();
    }

    /** The clock (a test can set fakeNow to step through time). */
    static long fakeNow = -1L;
    private static long now() { return fakeNow >= 0L ? fakeNow : System.currentTimeMillis(); }
}
