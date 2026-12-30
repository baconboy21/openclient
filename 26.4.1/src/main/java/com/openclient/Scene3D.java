package com.openclient;

import com.openclient.compat.Gfx;
import com.openclient.gl.Gl;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;

/**
 * 3D things inside menus (swords, wings, effects): 1.21.11 draws menus at the very end of the picture, so 3D drawing is
 * noted down here and done at the right moment, on its own little picture that then goes into the menu.
 */
public final class Scene3D {
    private Scene3D() {}

    public record State(Runnable draw, String what, boolean gui, int x0, int y0, int x1, int y1, float scale, ScreenRectangle scissorArea, ScreenRectangle bounds) implements PictureInPictureRenderState {}

    /** Everything in this box of the screen, with the camera the drawing code sets up by itself (looks along -z, y up). */
    public static void camera(int x0, int y0, int x1, int y1, String what, Runnable r) { add(x0, y0, x1, y1, false, what, r); }

    /** Like 1.8.9's menus: x and y are menu positions (y down), and bigger z is closer to you. */
    public static void flat(int x0, int y0, int x1, int y1, String what, Runnable r) { add(x0, y0, x1, y1, true, what, r); }

    private static void add(int x0, int y0, int x1, int y1, boolean gui, String what, Runnable r) {
        if (Gfx.g == null || x1 <= x0 || y1 <= y0) return;
        // a menu can be moved or scaled while it opens: the picture moves along
        org.joml.Matrix3x2f m = new org.joml.Matrix3x2f(Gfx.g.pose());
        ScreenRectangle sc = Gfx.g.scissorStack.peek();
        final java.util.Map<String, String> pretend = Settings.pretend;
        Runnable run = pretend == null ? r : () -> { Settings.pretend = pretend; try { r.run(); } finally { Settings.pretend = null; } };
        int ax = Math.round(m.m00() * x0 + m.m20()), ay = Math.round(m.m11() * y0 + m.m21()), bx = Math.round(m.m00() * x1 + m.m20()), by = Math.round(m.m11() * y1 + m.m21());
        if (bx <= ax || by <= ay) return;
        final float kx = (bx - ax) / (float) (x1 - x0), ky = (by - ay) / (float) (y1 - y0);
        Runnable in = !gui ? run : () -> {
            com.openclient.gl.GlStateManager.scale(kx, ky, (kx + ky) / 2f);
            com.openclient.gl.GlStateManager.translate(-x0, -y0, 0f);
            run.run();
        };
        ScreenRectangle bounds = PictureInPictureRenderState.getBounds(ax, ay, bx, by, sc);
        if (bounds == null) return;
        Gfx.g.guiRenderState.addPicturesInPictureState(new State(in, what, gui, ax, ay, bx, by, 1f, sc, bounds));
    }

    /**
     * Minecraft leaves out every spot of the little picture that is fully empty, and light alone counts as empty: glows with nothing
     * behind them were gone. So the whole picture starts with the thinnest black there is (1 of 255), which nobody can see.
     */
    private static void base() {
        Gl.begin(new org.joml.Matrix4f(), 0xF000F0, new org.joml.Matrix4f());
        try {
            com.openclient.gl.GlStateManager.disableTexture2D();
            com.openclient.gl.GlStateManager.disableBlend();
            com.openclient.gl.GlStateManager.disableAlpha();
            com.openclient.gl.GlStateManager.disableDepth();
            com.openclient.gl.GlStateManager.depthMask(false);
            com.openclient.gl.GlStateManager.disableCull();
            com.openclient.gl.Tessellator t = com.openclient.gl.Tessellator.getInstance();
            com.openclient.gl.WorldRenderer w = t.getWorldRenderer();
            w.begin(com.openclient.gl.GL11.GL_QUADS, com.openclient.gl.DefaultVertexFormats.POSITION_COLOR);
            for (int i = 0; i < 4; i++) w.pos(i == 0 || i == 3 ? -1f : 1f, i < 2 ? -1f : 1f, 0.5f).color(0f, 0f, 0f, 1.2f / 255f).endVertex();
            t.draw();
        } finally { Gl.end(); }
    }

    public static final class Renderer extends PictureInPictureRenderer<State> {
        @Override public Class<State> getRenderStateClass() { return State.class; }
        @Override protected String getTextureLabel() { return "openclient 3d"; }

        @Override
        protected void renderToTexture(State s, com.mojang.blaze3d.vertex.PoseStack ps, net.minecraft.client.renderer.SubmitNodeCollector c) {
            final org.joml.Matrix4f proj = new org.joml.Matrix4f();
            if (s.gui()) proj.setOrtho(0f, s.x1() - s.x0(), s.y1() - s.y0(), 0f, -2000f, 2000f);
            collector = c;
            try {
                com.openclient.gl.GlFeature.whole(c, Gl.note(() -> {
                    base();
                    Gl.begin(new org.joml.Matrix4f(), 0xF000F0, proj);
                    try { s.draw().run(); } catch (Throwable t) { Knives.logOnce(s.what(), t); } finally { Gl.end(); }
                }));
            } finally { collector = null; }
        }
    }

    /** Where Minecraft's own things (blocks) go while a 3D picture is being made. */
    static net.minecraft.client.renderer.SubmitNodeCollector collector = null;
}
