package com.openclient.compat;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fStack;
import org.joml.Vector2f;

import java.util.ArrayDeque;

/**
 * The bridge between OpenClient's old 1.8.9 drawing code and 1.21.11.
 * In 1.21.11 everything on screen goes through a GuiGraphicsExtractor, so every draw call made by the old code
 * (Gui.drawRect, GlStateManager.translate, the Tessellator...) ends up here and is passed to the
 * GuiGraphicsExtractor of the frame that is being drawn right now.
 */
public final class Gfx {
    /** The GuiGraphicsExtractor of the frame being drawn (null when nothing is being drawn). */
    public static GuiGraphicsExtractor g;
    private static int depth = 0;            // nesting of begin()/end()
    private static int pushes = 0;           // matrix pushes made by the old code (popped again at end())
    private static final ArrayDeque<ScreenRectangle> clips = new ArrayDeque<ScreenRectangle>();

    /** Tint set with GlStateManager.color (used for pictures). */
    public static float tr = 1f, tg = 1f, tb = 1f, ta = 1f;
    /** Picture picked with TextureManager.bindTexture. */
    public static Identifier bound;

    private Gfx() {}

    public static void begin(GuiGraphicsExtractor graphics) {
        if (depth++ == 0) {
            g = graphics;
            pushes = 0;
            clips.clear();
            tr = tg = tb = ta = 1f;
            Minecraft.getMinecraft().refresh();
        }
    }

    public static void end() {
        if (--depth > 0) return;
        depth = 0;
        if (g != null) {
            while (pushes > 0) { g.pose().popMatrix(); pushes--; }
            while (!clips.isEmpty()) { clips.pop(); g.disableScissor(); }
        }
        g = null;
    }

    public static boolean on() { return g != null; }

    public static Matrix3x2fStack pose() { return g.pose(); }

    // ---- matrix (GlStateManager.pushMatrix etc.)
    static void push() { if (g == null) return; g.pose().pushMatrix(); pushes++; }

    static void pop() {
        if (g == null || pushes <= 0) return;
        g.pose().popMatrix();
        pushes--;
    }

    // ---- scissor
    /** Only draw inside this box (in GUI pixels, ignoring any move/scale that is active). */
    public static void clipAbs(float x, float y, float w, float h) {
        if (g == null) return;
        int x0 = (int) Math.floor(x), y0 = (int) Math.floor(y), x1 = (int) Math.ceil(x + w), y1 = (int) Math.ceil(y + h);
        if (x1 < x0) x1 = x0;
        if (y1 < y0) y1 = y0;
        Matrix3x2fStack p = g.pose();
        p.pushMatrix();
        p.identity();
        g.enableScissor(x0, y0, x1, y1);
        p.popMatrix();
        // the box after Minecraft cut it to the window: 26.4 crashes when anything is clipped outside of it
        ScreenRectangle cut = g.scissorStack.peek();
        clips.push(cut != null ? cut : ScreenRectangle.empty());
    }

    public static void unclip() {
        if (g == null || clips.isEmpty()) return;
        clips.pop();
        g.disableScissor();
    }

    public static void unclipAll() { while (!clips.isEmpty()) unclip(); }

    static ScreenRectangle currentClip() { return clips.peek(); }

    // ---- solid colors
    public static void fill(int x1, int y1, int x2, int y2, int argb) {
        if (g == null) return;
        if (x1 > x2) { int t = x1; x1 = x2; x2 = t; }
        if (y1 > y2) { int t = y1; y1 = y2; y2 = t; }
        g.fill(x1, y1, x2, y2, argb);
    }

    /** A filled box at any (not whole-number) position. */
    public static void fillF(float x1, float y1, float x2, float y2, int argb) {
        quad(x1, y1, argb, x1, y2, argb, x2, y2, argb, x2, y1, argb);
    }

    public static void quad(float ax, float ay, int ac, float bx, float by, int bc, float cx, float cy, int cc, float dx, float dy, int dc) {
        if (g == null) return;
        submit(new float[]{ax, ay, bx, by, cx, cy, dx, dy}, new int[]{ac, bc, cc, dc});
    }

    /**
     * Triangles: xy = {x0,y0,x1,y1,x2,y2, ...} (3 points each), one color per point.
     * They are sent as four-corner shapes (the last corner repeated) because 1.21.11's GUI only draws those.
     */
    public static void triangles(float[] xy, int[] cols) {
        if (g == null) return;
        int n = cols.length / 3;
        if (n == 0) return;
        float[] q = new float[n * 8];
        int[] qc = new int[n * 4];
        for (int i = 0; i < n; i++) {
            for (int k = 0; k < 3; k++) {
                q[i * 8 + k * 2] = xy[(i * 3 + k) * 2];
                q[i * 8 + k * 2 + 1] = xy[(i * 3 + k) * 2 + 1];
                qc[i * 4 + k] = cols[i * 3 + k];
            }
            q[i * 8 + 6] = q[i * 8 + 4];
            q[i * 8 + 7] = q[i * 8 + 5];
            qc[i * 4 + 3] = qc[i * 4 + 2];
        }
        submit(q, qc);
    }

    /** Many four-corner shapes in one go: xy = 8 numbers per shape, cols = 4 colors per shape (one per corner). */
    public static void quads(float[] xy, int[] cols) {
        if (g == null || cols.length == 0) return;
        submit(xy, cols);
    }

    /** Sends finished four-corner shapes (already in local GUI coordinates) to the frame. */
    private static void submit(float[] quads, int[] cols) {
        Matrix3x2f m = new Matrix3x2f(g.pose());
        float[] out = new float[quads.length];
        float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE, maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
        Vector2f v = new Vector2f();
        for (int i = 0; i < quads.length; i += 2) {
            m.transformPosition(quads[i], quads[i + 1], v);
            out[i] = v.x;
            out[i + 1] = v.y;
            minX = Math.min(minX, v.x); minY = Math.min(minY, v.y);
            maxX = Math.max(maxX, v.x); maxY = Math.max(maxY, v.y);
        }
        // 1.21.11 only draws shapes whose corners go round the same way as its own boxes (others are culled), so turn any that go the other way
        for (int q = 0; q + 7 < out.length; q += 8) {
            float area = 0f;
            for (int k = 0; k < 4; k++) {
                int a = q + k * 2, b = q + ((k + 1) % 4) * 2;
                area += out[a] * out[b + 1] - out[b] * out[a + 1];
            }
            if (area > 0f) {
                int ci = q / 2;
                float tx = out[q + 2], ty = out[q + 3]; out[q + 2] = out[q + 6]; out[q + 3] = out[q + 7]; out[q + 6] = tx; out[q + 7] = ty;
                int tc = cols[ci + 1]; cols[ci + 1] = cols[ci + 3]; cols[ci + 3] = tc;
            }
        }
        int bx = (int) Math.floor(minX), by = (int) Math.floor(minY);
        ScreenRectangle bounds = new ScreenRectangle(bx, by, Math.max(1, (int) Math.ceil(maxX) - bx), Math.max(1, (int) Math.ceil(maxY) - by));
        ScreenRectangle clip = currentClip();
        if (clip != null) {
            bounds = clip.intersection(bounds);
            if (bounds == null) return;
        }
        int[] c = new int[cols.length];
        for (int i = 0; i < cols.length; i++) c[i] = cols[i];
        ((GuiGraphicsAccess) g).oc$state().addGuiElement(new Shape(out, c, clip, bounds));
    }

    /** The number of the picture that glBindTexture / bindTexture picked. */
    public static int boundId = 0;

    /** Four-corner shapes with the picked picture on them: uv = 0..1 places in the picture. */
    public static void pictures(float[] xy, float[] uv, int[] cols) {
        if (g == null || cols.length == 0) return;
        com.openclient.gl.Gl.Tex t = com.openclient.gl.Gl.tex(boundId);
        com.mojang.renderpearl.api.textures.GpuTextureView view = t == null ? null : t.view();
        if (view == null) return;
        Matrix3x2f m = new Matrix3x2f(g.pose());
        float[] out = new float[xy.length];
        float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE, maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
        Vector2f v = new Vector2f();
        for (int i = 0; i < xy.length; i += 2) {
            m.transformPosition(xy[i], xy[i + 1], v);
            out[i] = v.x; out[i + 1] = v.y;
            minX = Math.min(minX, v.x); minY = Math.min(minY, v.y); maxX = Math.max(maxX, v.x); maxY = Math.max(maxY, v.y);
        }
        for (int q = 0; q + 7 < out.length; q += 8) {
            float area = 0f;
            for (int k = 0; k < 4; k++) { int a = q + k * 2, b = q + ((k + 1) % 4) * 2; area += out[a] * out[b + 1] - out[b] * out[a + 1]; }
            if (area > 0f) {
                int ci = q / 2;
                float x = out[q + 2], y = out[q + 3]; out[q + 2] = out[q + 6]; out[q + 3] = out[q + 7]; out[q + 6] = x; out[q + 7] = y;
                x = uv[q + 2]; y = uv[q + 3]; uv[q + 2] = uv[q + 6]; uv[q + 3] = uv[q + 7]; uv[q + 6] = x; uv[q + 7] = y;
                int c = cols[ci + 1]; cols[ci + 1] = cols[ci + 3]; cols[ci + 3] = c;
            }
        }
        int bx = (int) Math.floor(minX), by = (int) Math.floor(minY);
        ScreenRectangle bounds = new ScreenRectangle(bx, by, Math.max(1, (int) Math.ceil(maxX) - bx), Math.max(1, (int) Math.ceil(maxY) - by)), clip = currentClip();
        if (clip != null) { bounds = clip.intersection(bounds); if (bounds == null) return; }
        com.mojang.renderpearl.api.textures.FilterMode f = t.linear() ? com.mojang.renderpearl.api.textures.FilterMode.LINEAR : com.mojang.renderpearl.api.textures.FilterMode.NEAREST;
        com.mojang.blaze3d.systems.SamplerCache sc = com.mojang.blaze3d.systems.RenderSystem.getSamplerCache();
        TextureSetup setup = TextureSetup.singleTexture(view, t.repeat() ? sc.getRepeat(f) : sc.getClampToEdge(f));
        ((GuiGraphicsAccess) g).oc$state().addGuiElement(new PicShape(out, uv, cols, clip, bounds, setup));
    }

    /** A picture of the whole screen laid over everything, a: how strong. */
    public static void fadePicture(com.mojang.renderpearl.api.textures.GpuTextureView view, float w, float h, float a) {
        if (g == null) return;
        int c = Math.round(a * 255f) << 24 | 0xFFFFFF;
        g.nextStratum();
        ScreenRectangle b = new ScreenRectangle(0, 0, (int) Math.ceil(w), (int) Math.ceil(h));
        ((GuiGraphicsAccess) g).oc$state().addGuiElement(new PicShape(new float[]{0, 0, 0, h, w, h, w, 0}, new float[]{0, 1, 0, 0, 1, 0, 1, 1}, new int[]{c, c, c, c}, null, b,
                TextureSetup.singleTexture(view, com.mojang.blaze3d.systems.RenderSystem.getSamplerCache().getClampToEdge(com.mojang.renderpearl.api.textures.FilterMode.LINEAR))));
    }

    /** A picture of the whole screen, seen through a shape (corners around its middle). bright: 0 to 1. */
    public static void screenPicture(com.mojang.renderpearl.api.textures.GpuTextureView view, float[] fan, float bright) {
        if (g == null) return;
        Matrix3x2f m = new Matrix3x2f(g.pose());
        int n = fan.length / 2;
        Vector2f v = new Vector2f();
        float[] p = new float[fan.length];
        float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE, maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
        for (int i = 0; i < n; i++) {
            m.transformPosition(fan[i * 2], fan[i * 2 + 1], v);
            p[i * 2] = v.x; p[i * 2 + 1] = v.y;
            minX = Math.min(minX, v.x); minY = Math.min(minY, v.y); maxX = Math.max(maxX, v.x); maxY = Math.max(maxY, v.y);
        }
        float gw = Math.max(1f, Minecraft.getMinecraft().displayWidth / (float) Minecraft.guiScale()), gh = Math.max(1f, Minecraft.getMinecraft().displayHeight / (float) Minecraft.guiScale());
        float mx = (minX + maxX) / 2f, my = (minY + maxY) / 2f;
        float[] out = new float[n * 8], uv = new float[n * 8];
        int[] cols = new int[n * 4];
        int b = Math.max(0, Math.min(255, Math.round(bright * 255f)));
        java.util.Arrays.fill(cols, 0xFF000000 | b << 16 | b << 8 | b);
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            float[] q = {mx, my, p[j * 2], p[j * 2 + 1], p[i * 2], p[i * 2 + 1], p[i * 2], p[i * 2 + 1]};      // the same way round as Minecraft's own boxes
            for (int k = 0; k < 4; k++) { out[i * 8 + k * 2] = q[k * 2]; out[i * 8 + k * 2 + 1] = q[k * 2 + 1]; uv[i * 8 + k * 2] = q[k * 2] / gw; uv[i * 8 + k * 2 + 1] = 1f - q[k * 2 + 1] / gh; }
        }
        int bx = (int) Math.floor(minX), by = (int) Math.floor(minY);
        ScreenRectangle bounds = new ScreenRectangle(bx, by, Math.max(1, (int) Math.ceil(maxX) - bx), Math.max(1, (int) Math.ceil(maxY) - by)), clip = currentClip();
        if (clip != null) { bounds = clip.intersection(bounds); if (bounds == null) return; }
        TextureSetup setup = TextureSetup.singleTexture(view, com.mojang.blaze3d.systems.RenderSystem.getSamplerCache().getClampToEdge(com.mojang.renderpearl.api.textures.FilterMode.LINEAR));
        ((GuiGraphicsAccess) g).oc$state().addGuiElement(new PicShape(out, uv, cols, clip, bounds, setup));
    }

    record PicShape(float[] xy, float[] uv, int[] cols, ScreenRectangle scissorArea, ScreenRectangle bounds, TextureSetup textureSetup) implements GuiElementRenderState {
        public void buildVertices(VertexConsumer vc) {
            for (int i = 0; i < cols.length; i++) vc.addVertex(xy[i * 2], xy[i * 2 + 1], 0f).setUv(uv[i * 2], uv[i * 2 + 1]).setColor(cols[i]);
        }
        public GuiPipeline pipeline() { return GuiPipeline.TEXTURED; }
    }

    /** One batch of shapes for 1.21.11's GUI renderer. */
    static final class Shape implements GuiElementRenderState {
        private final float[] xy;
        private final int[] cols;
        private final ScreenRectangle clip, bounds;

        Shape(float[] xy, int[] cols, ScreenRectangle clip, ScreenRectangle bounds) {
            this.xy = xy;
            this.cols = cols;
            this.clip = clip;
            this.bounds = bounds;
        }

        public void buildVertices(VertexConsumer vc) {
            for (int i = 0; i < cols.length; i++) vc.addVertex(xy[i * 2], xy[i * 2 + 1], 0f).setColor(cols[i]);
        }

        public void buildVertices(VertexConsumer vc, float z) {
            for (int i = 0; i < cols.length; i++) vc.addVertex(xy[i * 2], xy[i * 2 + 1], z).setColor(cols[i]);
        }

        public GuiPipeline pipeline() { return GuiPipeline.DEFAULT; }

        public TextureSetup textureSetup() { return TextureSetup.noTexture(); }

        public ScreenRectangle scissorArea() { return clip; }

        public ScreenRectangle bounds() { return bounds; }
    }

    // ---- pictures
    public static int tintColor() {
        return ((int) (ta * 255f) << 24) | ((int) (tr * 255f) << 16) | ((int) (tg * 255f) << 8) | (int) (tb * 255f);
    }

    /** Draws part of a picture: (u,v,uw,vh) of a tw x th picture, stretched to w x h. */
    public static void blit(Identifier tex, int x, int y, float u, float v, int w, int h, int uw, int vh, int tw, int th, int argb) {
        if (g == null || tex == null) return;
        g.blit(GuiPipeline.TEXTURED, tex, x, y, u, v, w, h, uw, vh, tw, th, argb);
    }

    /** A whole picture stretched over (x, y, w, h), at any position and size. */
    public static void blitWhole(Identifier tex, float x, float y, float w, float h, int argb) {
        blitF(tex, x, y, w, h, 0f, 0f, 1, 1, 1, 1, argb);
    }

    /** Part of a picture given as 0..1 corners (u0,v0)-(u1,v1), stretched over (x, y, w, h). */
    public static void blitUv(Identifier tex, float x, float y, float w, float h, float u0, float v0, float u1, float v1, int argb) {
        final int R = 4096;                                    // texture coordinates as whole numbers out of 4096
        int iu = Math.round(u0 * R), iv = Math.round(v0 * R), iw = Math.max(1, Math.round((u1 - u0) * R)), ih = Math.max(1, Math.round((v1 - v0) * R));
        blitF(tex, x, y, w, h, iu, iv, iw, ih, R, R, argb);
    }

    /** A whole picture in a box with rounded corners (row by row clipping makes the corners). */
    public static void blitRounded(Identifier tex, float x, float y, float w, float h, float r, int argb) {
        if (g == null || tex == null) return;
        r = Math.max(0f, Math.min(r, Math.min(w, h) / 2f));
        if (r < 0.5f) { blitWhole(tex, x, y, w, h, argb); return; }
        int rows = (int) Math.ceil(r);
        // the middle part, without corners
        g.enableScissor((int) Math.floor(x), (int) Math.floor(y + rows), (int) Math.ceil(x + w), (int) Math.ceil(y + h - rows));
        blitWhole(tex, x, y, w, h, argb);
        g.disableScissor();
        for (int i = 0; i < rows; i++) {
            float d = r - (i + 0.5f);
            float in = r - (float) Math.sqrt(Math.max(0f, r * r - d * d));
            int x0 = Math.round(x + in), x1 = Math.round(x + w - in);
            int yt = (int) Math.floor(y) + i, yb = (int) Math.ceil(y + h) - i - 1;
            g.enableScissor(x0, yt, x1, yt + 1);
            blitWhole(tex, x, y, w, h, argb);
            g.disableScissor();
            g.enableScissor(x0, yb, x1, yb + 1);
            blitWhole(tex, x, y, w, h, argb);
            g.disableScissor();
        }
    }

    /** Same, but at any position and size (uses a move + scale so nothing is rounded). */
    public static void blitF(Identifier tex, float x, float y, float w, float h, float u, float v, int uw, int vh, int tw, int th, int argb) {
        if (g == null || tex == null || w <= 0 || h <= 0) return;
        Matrix3x2fStack p = g.pose();
        p.pushMatrix();
        p.translate(x, y);
        p.scale(w / uw, h / vh);
        g.blit(GuiPipeline.TEXTURED, tex, 0, 0, u, v, uw, vh, uw, vh, tw, th, argb);
        p.popMatrix();
    }
}
