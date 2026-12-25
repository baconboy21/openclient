package com.openclient.gl;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.platform.DestFactor;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.SourceFactor;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The 3D translator: the swords, wings, pets, auras and effects were written for 1.8.9, which draws with simple commands
 * ("move, turn, pick a picture, put down corners"). 1.21.11 can't do that any more, so this class remembers
 * the same settings and sends every finished shape to the graphics card the new way.
 * All 3D code runs between begin(...) and end().
 */
public final class Gl {
    private Gl() {}

    // ================================================================= the settings

    static final class State implements Cloneable {
        boolean blend = false, depth = true, depthMask = true, cull = true, alphaTest = true, tex = true, light = false, fog = false, colorMask = true, sphere = false, offset = false;
        int src = 770, dst = 771, srcA = 1, dstA = 771, depthFunc = 515, cullFace = 1029, tex1 = 0;
        float alphaRef = 0.1f, r = 1f, g = 1f, b = 1f, a = 1f, ambient = 0.4f;
        boolean unit1 = false, tintMode = false;               // the second picture slot: the light map, or one color
        float lx = 240f, ly = 240f, tr = 1f, tg = 1f, tb = 1f, ta = 1f;
        final Vector3f l0 = new Vector3f(0.1617f, 0.8085f, -0.566f), l1 = new Vector3f(-0.1617f, 0.8085f, 0.566f);
        State copy() {
            try {
                State s = (State) super.clone();
                return s;
            } catch (CloneNotSupportedException e) { throw new IllegalStateException(e); }
        }
    }

    static State s = new State();
    static int unit = 0;                                       // which picture slot the commands are about
    static boolean on = false;
    private static final List<State> attribs = new ArrayList<State>();

    // ---- the drawing space
    static final List<Matrix4f> mv = new ArrayList<Matrix4f>(), pj = new ArrayList<Matrix4f>(), tx = new ArrayList<Matrix4f>();
    static int mode = GL11.GL_MODELVIEW;
    static boolean ownProj = false, keepProj = false;
    private static net.minecraft.client.renderer.PerspectiveProjectionMatrixBuffer projBuf;

    static List<Matrix4f> stack() { return mode == GL11.GL_PROJECTION ? pj : mode == GL11.GL_TEXTURE ? tx : mv; }
    static Matrix4f top() { List<Matrix4f> l = stack(); if (mode == GL11.GL_PROJECTION) ownProj = true; return l.get(l.size() - 1); }
    public static Matrix4f modelView() { return mv.get(mv.size() - 1); }
    public static Matrix4f projection() { return pj.get(pj.size() - 1); }

    /** The world's own projection of this frame (only its up-down sign and zoom are read by the effects). */
    private static Matrix4f lastProj = new Matrix4f().setPerspective((float) Math.toRadians(70), 1.6f, 0.05f, 1000f);

    /** Starts 3D drawing at this place. light: packed light of the thing that is drawn (like 1.21.11 hands it over). */
    public static void begin(PoseStack.Pose pose, int light) {
        begin(new Matrix4f(RenderSystem.getModelViewMatrix()).mul(pose.pose()), light, null);
    }

    public static void begin(Matrix4f m, int light, Matrix4f projection) {
        if (on) { nested.add(new Object[]{s, new ArrayList<Matrix4f>(mv), new ArrayList<Matrix4f>(pj), new ArrayList<Matrix4f>(tx), mode, ownProj, unit}); }
        on = true;
        s = new State();
        unit = 0;
        mode = GL11.GL_MODELVIEW;
        mv.clear(); pj.clear(); tx.clear();
        mv.add(new Matrix4f(m)); pj.add(new Matrix4f(projection != null ? projection : lastProj)); tx.add(new Matrix4f());
        ownProj = keepProj = projection != null;
        s.unit1 = true;
        flip = false;
        s.lx = (light & 0xFFFF); s.ly = (light >>> 16) & 0xFFFF;
        attribs.clear();
    }

    /** Swaps left and right for everything that comes next (the hand on the other side). */
    public static void mirror() { flip = !flip; mv.get(0).scaleLocal(-1f, 1f, 1f); for (int i = 1; i < mv.size(); i++) mv.get(i).scaleLocal(-1f, 1f, 1f); }
    static boolean flip = false;

    private static final List<Object[]> nested = new ArrayList<Object[]>();

    @SuppressWarnings("unchecked")
    public static void end() {
        attribs.clear();
        if (nested.isEmpty()) { on = false; return; }
        Object[] o = nested.remove(nested.size() - 1);
        s = (State) o[0];
        mv.clear(); mv.addAll((List<Matrix4f>) o[1]); pj.clear(); pj.addAll((List<Matrix4f>) o[2]); tx.clear(); tx.addAll((List<Matrix4f>) o[3]);
        mode = (Integer) o[4]; ownProj = keepProj = (Boolean) o[5]; unit = (Integer) o[6];
    }

    /** After an error inside 3D code: everything back to normal. */
    public static void reset() { nested.clear(); on = false; attribs.clear(); }

    static void pushAttrib() { attribs.add(s.copy()); }
    static void popAttrib() { if (!attribs.isEmpty()) s = attribs.remove(attribs.size() - 1); unit = 0; }

    /** The current place as a PoseStack, for Minecraft's own drawing (items, blocks, player models). */
    public static PoseStack pose() {
        PoseStack ps = new PoseStack();
        ps.last().pose().set(new Matrix4f(RenderSystem.getModelViewMatrix()).invert().mul(modelView()));
        new Matrix4f(ps.last().pose()).normal(ps.last().normal());
        return ps;
    }

    /** Minecraft's two lamps, fixed in the world (for bodies). */
    public static void worldLight() {
        s.light = true;
        s.ambient = 0.4f;
        Matrix4f m = RenderSystem.getModelViewMatrix();
        s.l0.set(m.transformDirection(new Vector3f(0.2f, 1f, -0.7f).normalize()));
        s.l1.set(m.transformDirection(new Vector3f(-0.2f, 1f, 0.7f).normalize()));
    }

    public static void lightmap(boolean b) { s.unit1 = b; s.tintMode = false; }

    public static int light() { return (((int) s.ly) << 16) | ((int) s.lx & 0xFFFF); }

    // ================================================================= pictures

    public static final class Tex {
        AbstractTexture t;
        Identifier id;
        boolean linear = false, repeat = true;
        public boolean linear() { return linear; }
        public boolean repeat() { return repeat; }
        public GpuTextureView view() {
            try {
                AbstractTexture a = id != null ? Minecraft.getInstance().getTextureManager().getTexture(id) : t;
                return a == null ? null : a.getTextureView();
            } catch (Throwable e) { return null; }
        }
    }

    private static final Map<Integer, Tex> texs = new HashMap<Integer, Tex>();
    private static final Map<Identifier, Integer> ids = new HashMap<Identifier, Integer>();
    private static int nextTex = 1;
    private static Tex white;

    public static Tex tex(int id) { return texs.get(id); }
    public static int genTexture() { texs.put(nextTex, new Tex()); return nextTex++; }

    /** The number of a picture that 1.21.11 knows by name. */
    public static int idOf(Identifier id) {
        Integer n = ids.get(id);
        if (n == null) { Tex t = new Tex(); t.id = id; n = nextTex++; texs.put(n, t); ids.put(id, n); }
        return n;
    }

    static void bind(int id) { if (unit == 0) s.tex1 = id; }
    public static void bindTexture(Identifier id) { bind(idOf(id)); }
    public static void bindTexture(com.openclient.compat.ResourceLocation r) { bindTexture(r.id()); }

    public static void deleteTexture(int id) { Tex t = texs.remove(id); if (t != null && t.t != null && t.id == null) t.t.close(); }

    static void texParam(int p, int v) { if (unit == 0) texParam(s.tex1, p, v); }

    public static void texParam(int id, int p, int v) {
        Tex t = texs.get(id);
        if (t == null) return;
        if (p == GL11.GL_TEXTURE_MAG_FILTER) t.linear = v == GL11.GL_LINEAR;
        if (p == GL11.GL_TEXTURE_WRAP_S) t.repeat = v == GL11.GL_REPEAT;
    }

    static void image(int w, int h, ByteBuffer b) { if (unit == 0) image(s.tex1, w, h, b); }

    public static void image(int id, int w, int h, ByteBuffer b) {
        Tex t = texs.get(id);
        if (t == null) return;
        NativeImage ni = new NativeImage(w, h, false);
        int p = b == null ? 0 : b.position();
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            if (b == null) { ni.setPixel(x, y, 0); continue; }
            int i = p + (y * w + x) * 4;
            ni.setPixel(x, y, ((b.get(i + 3) & 255) << 24) | ((b.get(i) & 255) << 16) | ((b.get(i + 1) & 255) << 8) | (b.get(i + 2) & 255));
        }
        if (t.t != null) t.t.close();
        t.t = new DynamicTexture(() -> "openclient 3d", ni);
    }

    /** Puts a Java picture into a texture number. */
    public static void image(int id, java.awt.image.BufferedImage b) {
        Tex t = texs.get(id);
        if (t == null) return;
        int w = b.getWidth(), h = b.getHeight();
        int[] p = b.getRGB(0, 0, w, h, null, 0, w);
        NativeImage ni = new NativeImage(w, h, false);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) ni.setPixel(x, y, p[y * w + x]);
        if (t.t != null) t.t.close();
        t.t = new DynamicTexture(() -> "openclient picture", ni);
    }

    private static Tex white() {
        if (white == null) {
            NativeImage ni = new NativeImage(2, 2, false);
            for (int i = 0; i < 4; i++) ni.setPixel(i & 1, i >> 1, 0xFFFFFFFF);
            white = new Tex();
            white.t = new DynamicTexture(() -> "openclient white", ni);
        }
        return white;
    }

    // ================================================================= shapes

    static final int SIZE = 28;

    /** Finished corners (3 per triangle): place, picture place, color, direction. */
    static final class Mesh {
        ByteBuffer b = ByteBuffer.allocateDirect(SIZE * 768).order(ByteOrder.nativeOrder());
        int n = 0;
        boolean colored = false, textured = false, normals = false;
        com.mojang.blaze3d.buffers.GpuBuffer gpu;
        void clear() { b.clear(); n = 0; colored = textured = normals = false; }
        void room(int corners) {
            if (b.remaining() >= corners * SIZE) return;
            ByteBuffer c = ByteBuffer.allocateDirect(Math.max(b.capacity() * 2, b.position() + corners * SIZE)).order(ByteOrder.nativeOrder());
            b.flip(); c.put(b); b = c;
        }
        void free() { if (gpu != null) { gpu.close(); gpu = null; } }
    }

    /** One thing in a list: a shape, or a setting that was changed while the list was made. */
    static final class ListPart { Mesh mesh; Runnable act; }

    static final Map<Integer, List<ListPart>> lists = new HashMap<Integer, List<ListPart>>();
    static int nextList = 1;
    static List<ListPart> recording = null;

    static void drawn(Mesh m) {
        if (m.n == 0) return;
        if (recording != null) {
            Mesh c = new Mesh();
            c.colored = m.colored; c.textured = m.textured; c.normals = m.normals; c.n = m.n;
            ByteBuffer d = m.b.duplicate().order(ByteOrder.nativeOrder());
            d.flip();
            c.b = ByteBuffer.allocateDirect(d.remaining()).order(ByteOrder.nativeOrder());
            c.b.put(d);
            ListPart p = new ListPart();
            p.mesh = c;
            recording.add(p);
            return;
        }
        draw(m, false);
    }

    static void call(int list) {
        List<ListPart> l = lists.get(list);
        if (l == null) return;
        for (ListPart p : l) if (p.act != null) p.act.run(); else draw(p.mesh, true);
    }

    static void deleteList(int id) {
        List<ListPart> l = lists.remove(id);
        if (l != null) for (ListPart p : l) if (p.mesh != null) p.mesh.free();
    }

    private static final Map<Long, RenderPipeline> pipes = new HashMap<Long, RenderPipeline>();

    private static SourceFactor src(int f) {
        switch (f) {
            case 0: return SourceFactor.ZERO; case 1: return SourceFactor.ONE; case 768: return SourceFactor.SRC_COLOR; case 769: return SourceFactor.ONE_MINUS_SRC_COLOR;
            case 771: return SourceFactor.ONE_MINUS_SRC_ALPHA; case 772: return SourceFactor.DST_ALPHA; case 774: return SourceFactor.DST_COLOR; case 775: return SourceFactor.ONE_MINUS_DST_COLOR;
            default: return SourceFactor.SRC_ALPHA;
        }
    }

    private static DestFactor dst(int f) {
        switch (f) {
            case 0: return DestFactor.ZERO; case 1: return DestFactor.ONE; case 768: return DestFactor.SRC_COLOR; case 769: return DestFactor.ONE_MINUS_SRC_COLOR;
            case 770: return DestFactor.SRC_ALPHA; case 772: return DestFactor.DST_ALPHA; case 774: return DestFactor.DST_COLOR; case 775: return DestFactor.ONE_MINUS_DST_COLOR;
            default: return DestFactor.ONE_MINUS_SRC_ALPHA;
        }
    }

    private static RenderPipeline pipe() {
        boolean blend = s.blend;
        int sc = blend ? s.src : 1, dc = blend ? s.dst : 0;
        int depth = !s.depth || s.depthFunc == 519 ? 0 : s.depthFunc == 514 ? 1 : s.depthFunc == 513 ? 3 : s.depthFunc == 516 || s.depthFunc == 518 ? 4 : 2;
        long key = sc | ((long) dc << 10) | ((long) depth << 20) | (s.depthMask && s.depth ? 1L << 24 : 0) | (s.colorMask ? 1L << 25 : 0) | (s.offset ? 1L << 26 : 0) | (blend ? 1L << 27 : 0);
        RenderPipeline p = pipes.get(key);
        if (p != null) return p;
        Identifier sh = Identifier.fromNamespaceAndPath("openclient", "core/oc_gl");
        RenderPipeline.Builder b = RenderPipeline.builder(net.minecraft.client.renderer.RenderPipelines.MATRICES_FOG_SNIPPET)
                .withLocation(Identifier.fromNamespaceAndPath("openclient", "pipeline/gl_" + Long.toHexString(key)))
                .withVertexShader(sh).withFragmentShader(sh)
                .withSampler("Sampler0").withSampler("Sampler2")
                .withDepthTestFunction(depth == 0 ? DepthTestFunction.NO_DEPTH_TEST : depth == 1 ? DepthTestFunction.EQUAL_DEPTH_TEST : depth == 3 ? DepthTestFunction.LESS_DEPTH_TEST
                        : depth == 4 ? DepthTestFunction.GREATER_DEPTH_TEST : DepthTestFunction.LEQUAL_DEPTH_TEST)
                .withDepthWrite(s.depthMask && s.depth)
                .withColorWrite(s.colorMask)
                .withCull(false)
                .withVertexFormat(DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL, VertexFormat.Mode.TRIANGLES);
        // (the last two numbers are for see-through: they matter for pictures inside menus)
        if (blend) b.withBlend(dc == 1 ? new BlendFunction(src(sc), dst(dc), SourceFactor.ZERO, DestFactor.ONE) : new BlendFunction(src(sc), dst(dc), SourceFactor.ONE, DestFactor.ONE_MINUS_SRC_ALPHA));
        else b.withoutBlend();
        if (s.offset) b.withDepthBias(-1f, -10f);
        p = b.build();
        pipes.put(key, p);
        return p;
    }

    private static void draw(Mesh m, boolean keep) {
        if (m.n == 0 || !on) return;
        Tex t = s.tex && m.textured ? texs.get(s.tex1) : null;
        GpuTextureView view = t == null ? null : t.view();
        boolean textured = view != null;
        if (!textured) { t = white(); view = t.view(); }
        com.mojang.blaze3d.buffers.GpuBuffer vb;
        if (keep) {
            if (m.gpu == null) {
                ByteBuffer d = m.b.duplicate().order(ByteOrder.nativeOrder());
                d.flip();
                m.gpu = RenderSystem.getDevice().createBuffer(() -> "openclient model", com.mojang.blaze3d.buffers.GpuBuffer.USAGE_VERTEX, d);
            }
            vb = m.gpu;
        } else {
            ByteBuffer d = m.b.duplicate().order(ByteOrder.nativeOrder());
            d.flip();
            vb = DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL.uploadImmediateVertexBuffer(d);
        }
        boolean lit = s.light && m.normals, map = s.unit1 && !s.tintMode, tint = s.unit1 && s.tintMode;
        float r = m.colored ? 1f : s.r, g = m.colored ? 1f : s.g, b = m.colored ? 1f : s.b, a = m.colored ? 1f : s.a;
        if (tint) { r *= s.tr; g *= s.tg; b *= s.tb; a *= s.ta; }
        int flags = (lit ? 1 : 0) | (s.sphere ? 2 : 0) | (map ? 4 : 0) | (s.fog ? 8 : 0) | (s.cull ? ((s.cullFace == 1028) != flip ? 32 : 16) : 0) | (t.linear ? 64 : 0);
        Matrix4f tm = tx.get(tx.size() - 1);
        Matrix4f pack = new Matrix4f(tm.m00(), tm.m01(), tm.m10(), tm.m11(), tm.m30(), tm.m31(), (s.lx + 8f) / 256f, (s.ly + 8f) / 256f,
                s.l0.x, s.l0.y, s.l0.z, s.ambient, s.l1.x, s.l1.y, s.l1.z, 0f);
        com.mojang.blaze3d.buffers.GpuBufferSlice tr = RenderSystem.getDynamicUniforms().writeTransform(new Matrix4f(modelView()), new Vector4f(r, g, b, a),
                new Vector3f(s.alphaTest ? s.alphaRef : -1f, flags, 0f), pack);
        com.mojang.blaze3d.buffers.GpuBufferSlice proj = null;
        if (ownProj) {
            if (projBuf == null) projBuf = new net.minecraft.client.renderer.PerspectiveProjectionMatrixBuffer("openclient");
            proj = projBuf.getBuffer(new Matrix4f(projection()));
        }
        com.mojang.blaze3d.pipeline.RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        GpuTextureView col = RenderSystem.outputColorTextureOverride != null ? RenderSystem.outputColorTextureOverride : main.getColorTextureView();
        GpuTextureView dep = RenderSystem.outputDepthTextureOverride != null ? RenderSystem.outputDepthTextureOverride : main.getDepthTextureView();
        RenderPipeline p = pipe();
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "openclient 3d", col, java.util.OptionalInt.empty(), dep, java.util.OptionalDouble.empty())) {
            pass.setPipeline(p);
            RenderSystem.bindDefaultUniforms(pass);
            if (proj != null) pass.setUniform("Projection", proj);
            pass.setUniform("DynamicTransforms", tr);
            AddressMode ad = t.repeat ? AddressMode.REPEAT : AddressMode.CLAMP_TO_EDGE;
            FilterMode f = t.linear ? FilterMode.LINEAR : FilterMode.NEAREST;
            pass.bindTexture("Sampler0", view, RenderSystem.getSamplerCache().getSampler(ad, ad, f, f, false));
            pass.bindTexture("Sampler2", Minecraft.getInstance().gameRenderer.lightTexture().getTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
            pass.setVertexBuffer(0, vb);
            pass.draw(0, m.n);
        }
    }

    /** Empties the depth picture (so things drawn next are always in front). */
    static void clearDepth() {
        GpuTextureView dep = RenderSystem.outputDepthTextureOverride != null ? RenderSystem.outputDepthTextureOverride : Minecraft.getInstance().getMainRenderTarget().getDepthTextureView();
        if (dep != null) RenderSystem.getDevice().createCommandEncoder().clearDepthTexture(dep.texture(), 1.0);
    }

    // ================================================================= Minecraft's own models

    private static final VertexConsumer INTO = new VertexConsumer() {
        private final WorldRenderer w = Tessellator.getInstance().getWorldRenderer();
        private boolean open = false;
        public VertexConsumer addVertex(float x, float y, float z) { w.pos(x, y, z); return this; }
        public VertexConsumer setColor(int r, int g, int b, int a) { return this; }
        public VertexConsumer setColor(int c) { return this; }
        public VertexConsumer setUv(float u, float v) { w.tex(u, v); return this; }
        public VertexConsumer setUv1(int a, int b) { return this; }
        public VertexConsumer setUv2(int a, int b) { return this; }
        public VertexConsumer setNormal(float x, float y, float z) { w.normal(x, y, z); w.endVertex(); return this; }
        public VertexConsumer setLineWidth(float f) { return this; }
        public void addVertex(float x, float y, float z, int c, float u, float v, int ov, int li, float nx, float ny, float nz) { w.pos(x, y, z).tex(u, v).normal(nx, ny, nz).endVertex(); }
    };

    /** Draws one piece of the player model here, with the picture and color that are set now. scale is 1/16 like in 1.8.9. */
    public static void part(net.minecraft.client.model.geom.ModelPart p, float scale) {
        Tessellator t = Tessellator.getInstance();
        t.getWorldRenderer().begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_NORMAL);
        PoseStack ps = new PoseStack();
        float k = scale * 16f;
        ps.scale(k, k, k);
        p.render(ps, INTO, 0, 0, -1);
        t.draw();
    }

    /** Moves the drawing to a body part (1.8.9's postRender). */
    public static void postRender(net.minecraft.client.model.geom.ModelPart p, float scale) {
        GlStateManager.translate(p.x * scale, p.y * scale, p.z * scale);
        if (p.zRot != 0f) GlStateManager.rotate((float) Math.toDegrees(p.zRot), 0f, 0f, 1f);
        if (p.yRot != 0f) GlStateManager.rotate((float) Math.toDegrees(p.yRot), 0f, 1f, 0f);
        if (p.xRot != 0f) GlStateManager.rotate((float) Math.toDegrees(p.xRot), 1f, 0f, 0f);
    }
}
