package com.openclient.gl;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BlendFactor;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.textures.AddressMode;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.client.Minecraft;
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
 * ("move, turn, pick a picture, put down corners"). The new Minecraft can't do that any more (it draws
 * with Vulkan), so this class remembers the same settings and notes down every finished shape (a Rec). The notes are
 * played back when Minecraft has its drawing open. All 3D code runs between begin(...) and end().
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

    static List<Matrix4f> stack() { return mode == GL11.GL_PROJECTION ? pj : mode == GL11.GL_TEXTURE ? tx : mv; }
    static Matrix4f top() { List<Matrix4f> l = stack(); if (mode == GL11.GL_PROJECTION) ownProj = true; return l.get(l.size() - 1); }
    public static Matrix4f modelView() { return mv.get(mv.size() - 1); }
    public static Matrix4f projection() { return pj.get(pj.size() - 1); }

    /** The world's own projection of this frame (only its up-down sign and zoom are read by the effects). */
    private static Matrix4f lastProj = new Matrix4f().setPerspective((float) Math.toRadians(70), 1.6f, 0.05f, 1000f);

    /** Starts 3D drawing at this place. light: packed light of the thing that is drawn (like 1.21.11 hands it over). */
    public static void begin(PoseStack.Pose pose, int light) {
        begin(RenderSystem.getModelViewMatrixCopy().mul(pose.pose()), light, null);
    }

    public static void begin(Matrix4f m, int light, Matrix4f projection) {
        if (on) { nested.add(new Object[]{s, new ArrayList<Matrix4f>(mv), new ArrayList<Matrix4f>(pj), new ArrayList<Matrix4f>(tx), mode, ownProj, unit}); }
        else if (rec == null) { rec = new Rec(); mine = true; }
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
        if (nested.isEmpty()) {
            on = false;
            if (mine) { Rec r = rec; rec = null; mine = false; r.show(); }
            return;
        }
        Object[] o = nested.remove(nested.size() - 1);
        s = (State) o[0];
        mv.clear(); mv.addAll((List<Matrix4f>) o[1]); pj.clear(); pj.addAll((List<Matrix4f>) o[2]); tx.clear(); tx.addAll((List<Matrix4f>) o[3]);
        mode = (Integer) o[4]; ownProj = keepProj = (Boolean) o[5]; unit = (Integer) o[6];
    }

    /** After an error inside 3D code: everything back to normal. */
    public static void reset() { nested.clear(); on = false; attribs.clear(); rec = null; mine = false; }

    static void pushAttrib() { attribs.add(s.copy()); }
    static void popAttrib() { if (!attribs.isEmpty()) s = attribs.remove(attribs.size() - 1); unit = 0; }

    /** The current place as a PoseStack, for Minecraft's own drawing (items, blocks, player models). */
    public static PoseStack pose() {
        PoseStack ps = new PoseStack();
        ps.last().pose().set(RenderSystem.getModelViewMatrixCopy().invert().mul(modelView()));
        new Matrix4f(ps.last().pose()).normal(ps.last().normal());
        return ps;
    }

    /** Minecraft's two lamps, fixed in the world (for bodies). */
    public static void worldLight() {
        s.light = true;
        s.ambient = 0.4f;
        Matrix4f m = RenderSystem.getModelViewMatrixCopy();
        s.l0.set(m.transformDirection(new Vector3f(0.2f, 1f, -0.7f).normalize()));
        s.l1.set(m.transformDirection(new Vector3f(-0.2f, 1f, 0.7f).normalize()));
    }

    public static void lightmap(boolean b) { s.unit1 = b; s.tintMode = false; }

    public static int light() { return (((int) s.ly) << 16) | ((int) s.lx & 0xFFFF); }

    // ================================================================= pictures

    public static final class Tex {
        TextureResources t;
        Identifier id;
        boolean linear = false, repeat = true;
        public boolean linear() { return linear; }
        public boolean repeat() { return repeat; }
        public GpuTextureView view() {
            try {
                if (id != null) return Minecraft.getInstance().getTextureManager().getTexture(id).textureView();
                return t == null ? null : t.textureView();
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

    public static void deleteTexture(int id) { Tex t = texs.remove(id); if (t != null && t.t != null && t.id == null) later(t.t::close); }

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
        if (t.t != null) later(t.t::close);
        t.t = upload("openclient 3d", ni);
    }

    /** Puts a Java picture into a texture number. */
    public static void image(int id, java.awt.image.BufferedImage b) {
        Tex t = texs.get(id);
        if (t == null) return;
        int w = b.getWidth(), h = b.getHeight();
        int[] p = b.getRGB(0, 0, w, h, null, 0, w);
        NativeImage ni = new NativeImage(w, h, false);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) ni.setPixel(x, y, p[y * w + x]);
        if (t.t != null) later(t.t::close);
        t.t = upload("openclient picture", ni);
    }

    private static TextureResources upload(String name, NativeImage ni) {
        try { return TextureResources.from2dImage(() -> name, ni); } finally { ni.close(); }
    }

    private static Tex white() {
        if (white == null) {
            NativeImage ni = new NativeImage(2, 2, false);
            for (int i = 0; i < 4; i++) ni.setPixel(i & 1, i >> 1, 0xFFFFFFFF);
            white = new Tex();
            white.t = upload("openclient white", ni);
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
        GpuBuffer gpu;
        void clear() { b.clear(); n = 0; colored = textured = normals = false; }
        void room(int corners) {
            if (b.remaining() >= corners * SIZE) return;
            ByteBuffer c = ByteBuffer.allocateDirect(Math.max(b.capacity() * 2, b.position() + corners * SIZE)).order(ByteOrder.nativeOrder());
            b.flip(); c.put(b); b = c;
        }
        void free() { if (gpu != null) { later(gpu::close); gpu = null; } }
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

    private static BlendFactor factor(int f) {
        switch (f) {
            case 0: return BlendFactor.ZERO; case 1: return BlendFactor.ONE; case 768: return BlendFactor.SRC_COLOR; case 769: return BlendFactor.ONE_MINUS_SRC_COLOR;
            case 771: return BlendFactor.ONE_MINUS_SRC_ALPHA; case 772: return BlendFactor.DST_ALPHA; case 774: return BlendFactor.DST_COLOR; case 775: return BlendFactor.ONE_MINUS_DST_COLOR;
            default: return BlendFactor.SRC_ALPHA;
        }
    }

    private static RenderPipeline pipe() {
        boolean blend = s.blend;
        int sc = blend ? s.src : 1, dc = blend ? s.dst : 0;
        int depth = !s.depth || s.depthFunc == 519 ? 0 : s.depthFunc == 514 ? 1 : s.depthFunc == 513 ? 3 : s.depthFunc == 516 || s.depthFunc == 518 ? 4 : 2;
        return pipe(blend, sc, dc, depth, s.depthMask && s.depth, s.colorMask, s.offset);
    }

    private static RenderPipeline pipe(boolean blend, int sc, int dc, int depth, boolean write, boolean color, boolean offset) {
        long key = sc | ((long) dc << 10) | ((long) depth << 20) | (write ? 1L << 24 : 0) | (color ? 1L << 25 : 0) | (offset ? 1L << 26 : 0) | (blend ? 1L << 27 : 0);
        RenderPipeline p = pipes.get(key);
        if (p != null) return p;
        Identifier sh = Identifier.fromNamespaceAndPath("openclient", "core/oc_gl");
        // The new Minecraft measures distance the other way around: 1 is right in front of you, 0 is far away. So "closer" is "greater".
        CompareOp op = depth == 0 ? CompareOp.ALWAYS_PASS : depth == 1 ? CompareOp.EQUAL : depth == 3 ? CompareOp.GREATER_THAN : depth == 4 ? CompareOp.LESS_THAN : CompareOp.GREATER_THAN_OR_EQUAL;
        // (the last two numbers are for see-through: they matter for pictures inside menus)
        java.util.Optional<BlendFunction> mix = !blend ? java.util.Optional.empty() : java.util.Optional.of(dc == 1
                ? new BlendFunction(factor(sc), factor(dc), BlendFactor.ZERO, BlendFactor.ONE) : new BlendFunction(factor(sc), factor(dc), BlendFactor.ONE, BlendFactor.ONE_MINUS_SRC_ALPHA));
        RenderPipeline.Builder b = RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
                .withLocation(Identifier.fromNamespaceAndPath("openclient", "pipeline/gl_" + Long.toHexString(key)))
                .withVertexShader(sh).withFragmentShader(sh)
                .withBindGroupLayout(BindGroupLayouts.SAMPLER0_SAMPLER2)
                .withColorTargetState(new ColorTargetState(mix, color ? ColorTargetState.WRITE_ALL : ColorTargetState.WRITE_NONE))
                .withCull(false)
                .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL).withPrimitiveTopology(com.mojang.renderpearl.api.pipeline.PrimitiveTopology.TRIANGLES);
        if (depth != 0 || write) b.withDepthStencilState(new DepthStencilState(op, write, offset ? 1f : 0f, offset ? 10f : 0f));      // (the sky is drawn on a picture without distances)
        p = b.build();
        pipes.put(key, p);
        return p;
    }

    // ================================================================= the notes

    /** One finished shape with everything it needs. own = its corners are in the notebook's own buffer, starting at first. */
    private static final class Shape {
        RenderPipeline pipe;
        GpuBuffer model;
        int first, n;
        GpuBufferSlice place, proj;
        GpuTextureView pic;
        GpuSampler smp;
        boolean solid;
    }

    /** The notebook: shapes in the order they were made. */
    public static final class Rec {
        final List<Shape> shapes = new ArrayList<Shape>();
        ByteBuffer data;
        GpuBuffer buf;
        GpuTextureView light;

        int put(Mesh m) {
            ByteBuffer d = m.b.duplicate().order(ByteOrder.nativeOrder());
            d.flip();
            if (data == null) data = ByteBuffer.allocateDirect(Math.max(SIZE * 1536, d.remaining() * 2)).order(ByteOrder.nativeOrder());
            if (data.remaining() < d.remaining()) {
                ByteBuffer c = ByteBuffer.allocateDirect(Math.max(data.capacity() * 2, data.position() + d.remaining())).order(ByteOrder.nativeOrder());
                data.flip(); c.put(data); data = c;
            }
            int first = data.position() / SIZE;
            data.put(d);
            return first;
        }

        /** Sends the corners to the graphics card. Must happen while no drawing is open. */
        void upload() {
            if (data == null || buf != null) return;
            data.flip();
            buf = RenderSystem.getDevice().createBuffer(() -> "openclient 3d", GpuBuffer.USAGE_VERTEX, data);
            data = null;
            later(buf::close);
        }

        public boolean isEmpty() { return shapes.isEmpty(); }

        /** Draws the notes. which: 0 everything, 1 only what hides things behind it, 2 only the see-through glows. */
        public void play(RenderPass pass, int which) {
            if (shapes.isEmpty()) return;
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("Sampler2", light, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
            RenderPipeline last = null;
            boolean own = false;
            for (Shape c : shapes) {
                if (which != 0 && c.solid != (which == 1)) continue;
                GpuBuffer v = c.model != null ? c.model : buf;
                if (v == null || v.isClosed() || c.pic.isClosed()) continue;
                if (c.pipe != last) { pass.setPipeline(RenderSystem.getCompiledPipeline(c.pipe, pass.activeSubpass())); last = c.pipe; }
                if (c.proj != null) { pass.setUniform("Projection", c.proj); own = true; }
                else if (own) { RenderSystem.bindDefaultUniforms(pass); own = false; }
                pass.setUniform("DynamicTransforms", c.place);
                pass.setUniform("Sampler0", c.pic, c.smp);
                pass.setVertexBuffer(0, v.slice());
                pass.draw(c.n, 1, c.first, 0);
            }
            if (own) RenderSystem.bindDefaultUniforms(pass);
        }

        /** Draws the notes right now, on the screen (or on the picture that was picked with target). */
        void show() {
            if (shapes.isEmpty()) return;
            upload();
            com.mojang.blaze3d.pipeline.RenderTarget to = target != null ? target : Minecraft.getInstance().gameRenderer.mainRenderTarget();
            try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "openclient 3d", RenderPassLayouts.COLOR_DEPTH,
                    to.getColorTextureView(), java.util.Optional.empty(), to.getDepthTextureView(), java.util.OptionalDouble.empty())) {
                play(pass, 0);
            }
        }
    }

    private static Rec rec = null;
    private static boolean mine = false;
    /** Another picture to draw on instead of the screen (it needs a depth picture too), or null. */
    public static com.mojang.blaze3d.pipeline.RenderTarget target = null;

    /** Runs 3D code and gives back its notes, to be played later. */
    public static Rec note(Runnable r) {
        Rec before = rec, n = new Rec();
        boolean m = mine;
        rec = n; mine = false;
        try { r.run(); } finally { rec = before; mine = m; }
        n.upload();
        return n;
    }

    // ---- things the graphics card may still be using: thrown away a few pictures later
    private static final java.util.ArrayDeque<Object[]> trash = new java.util.ArrayDeque<Object[]>();
    private static long frame = 0;
    public static void later(Runnable r) { trash.add(new Object[]{frame, r}); }
    /** Once per picture. */
    public static void newFrame() {
        frame++;
        while (!trash.isEmpty() && (Long) trash.peek()[0] < frame - 3) ((Runnable) trash.poll()[1]).run();
        projs.clear();
    }

    /** Our own cameras, written the way the graphics card wants them. */
    private static final Map<Matrix4f, GpuBufferSlice> projs = new HashMap<Matrix4f, GpuBufferSlice>();
    private static GpuBufferSlice camera(Matrix4f p) {
        GpuBufferSlice g = projs.get(p);
        if (g != null) return g;
        boolean half = RenderSystem.getDevice().getDeviceInfo().isZZeroToOne();
        // 1.8.9's cameras go from -1 (near) to 1 (far); now it is 1 (near) to 0 (far), or 1 to -1 on some cards
        Matrix4f flip = new Matrix4f();
        flip.m22(half ? -0.5f : -1f).m32(half ? 0.5f : 0f);
        Matrix4f m = flip.mul(p);
        ByteBuffer b = ByteBuffer.allocateDirect(RenderSystem.PROJECTION_MATRIX_UBO_SIZE).order(ByteOrder.nativeOrder());
        m.get(0, b);
        b.position(0).limit(RenderSystem.PROJECTION_MATRIX_UBO_SIZE);
        GpuBuffer u = RenderSystem.getDevice().createBuffer(() -> "openclient camera", GpuBuffer.USAGE_UNIFORM, b);
        later(u::close);
        g = u.slice();
        projs.put(new Matrix4f(p), g);
        return g;
    }

    private static void draw(Mesh m, boolean keep) {
        if (m.n == 0 || !on || rec == null) return;
        Tex t = s.tex && m.textured ? texs.get(s.tex1) : null;
        GpuTextureView view = t == null ? null : t.view();
        boolean textured = view != null;
        if (!textured) { t = white(); view = t.view(); }
        Shape c = new Shape();
        if (keep) {
            if (m.gpu == null) {
                ByteBuffer d = m.b.duplicate().order(ByteOrder.nativeOrder());
                d.flip();
                m.gpu = RenderSystem.getDevice().createBuffer(() -> "openclient model", GpuBuffer.USAGE_VERTEX, d);
            }
            c.model = m.gpu;
        } else c.first = rec.put(m);
        c.n = m.n;
        boolean lit = s.light && m.normals, map = s.unit1 && !s.tintMode, tint = s.unit1 && s.tintMode;
        float r = m.colored ? 1f : s.r, g = m.colored ? 1f : s.g, b = m.colored ? 1f : s.b, a = m.colored ? 1f : s.a;
        if (tint) { r *= s.tr; g *= s.tg; b *= s.tb; a *= s.ta; }
        int flags = (lit ? 1 : 0) | (s.sphere ? 2 : 0) | (map ? 4 : 0) | (s.fog ? 8 : 0) | (s.cull ? ((s.cullFace == 1028) != flip ? 32 : 16) : 0) | (t.linear ? 64 : 0);
        Matrix4f tm = tx.get(tx.size() - 1);
        Matrix4f pack = new Matrix4f(tm.m00(), tm.m01(), tm.m10(), tm.m11(), tm.m30(), tm.m31(), (s.lx + 8f) / 256f, (s.ly + 8f) / 256f,
                s.l0.x, s.l0.y, s.l0.z, s.ambient, s.l1.x, s.l1.y, s.l1.z, 0f);
        c.place = RenderSystem.getDynamicUniforms().writeTransform(new Matrix4f(modelView()), new Vector4f(r, g, b, a),
                new Vector3f(s.alphaTest ? s.alphaRef : -1f, flags, 0f), pack);
        if (ownProj) c.proj = camera(projection());
        c.pipe = pipe();
        c.solid = s.depth && s.depthMask;
        AddressMode ad = t.repeat ? AddressMode.REPEAT : AddressMode.CLAMP_TO_EDGE;
        FilterMode f = t.linear ? FilterMode.LINEAR : FilterMode.NEAREST;
        c.pic = view;
        c.smp = RenderSystem.getSamplerCache().getSampler(ad, ad, f, f, false);
        if (rec.light == null) rec.light = Minecraft.getInstance().gameRenderer.lightmap();
        rec.shapes.add(c);
    }

    /** Empties the depth picture (so things drawn next are always in front): one big far-away shape that only writes depth. */
    static void clearDepth() {
        if (rec == null) return;
        Shape c = new Shape();
        Mesh m = new Mesh();
        float[][] q = {{-1f, -1f}, {3f, -1f}, {-1f, 3f}};
        for (float[] v : q) m.b.putFloat(v[0]).putFloat(v[1]).putFloat(1f).putFloat(0f).putFloat(0f).putInt(-1).putInt(0x007F0000);
        c.first = rec.put(m);
        c.n = 3;
        c.place = RenderSystem.getDynamicUniforms().writeTransform(new Matrix4f(), new Vector4f(1f), new Vector3f(-1f, 0f, 0f), new Matrix4f());
        c.proj = camera(new Matrix4f());
        c.pipe = pipe(false, 1, 0, 0, true, false, false);
        c.solid = true;
        Tex t = white();
        c.pic = t.view();
        c.smp = RenderSystem.getSamplerCache().getSampler(AddressMode.REPEAT, AddressMode.REPEAT, FilterMode.NEAREST, FilterMode.NEAREST, false);
        if (rec.light == null) rec.light = Minecraft.getInstance().gameRenderer.lightmap();
        rec.shapes.add(c);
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
        public VertexConsumer setUv3(float a, float b) { return this; }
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
