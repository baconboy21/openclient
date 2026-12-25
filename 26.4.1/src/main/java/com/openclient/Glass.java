package com.openclient;

import com.openclient.compat.Old;
import com.openclient.compat.Minecraft;
import com.openclient.compat.GlStateManager;
import com.openclient.compat.GL11;


/**
 * Frosted glass: takes what is on the screen, makes it blurry (by shrinking and stretching it a few times, which is very
 * cheap) and draws it inside rounded panels with a soft light edge. Without blur it is plain see-through.
 */
final class Glass {
    private Glass() {}

    private static final com.mojang.blaze3d.pipeline.TextureTarget[] F = new com.mojang.blaze3d.pipeline.TextureTarget[6];
    private static int w = 0, h = 0, result = -1;
    private static boolean broken = false, asked = false, world = false;
    private static float strength = 0.7f;
    private static com.mojang.blaze3d.pipeline.RenderPipeline downPipe, upPipe;

    private static com.mojang.blaze3d.pipeline.RenderPipeline pipe(String n, float spread) {
        return com.mojang.blaze3d.pipeline.RenderPipeline.builder(net.minecraft.client.renderer.pipeline.RenderPipelines.GLOBALS_SNIPPET)
                .withLocation(net.minecraft.resources.Identifier.fromNamespaceAndPath("openclient", "pipeline/blur_" + n))
                .withVertexShader("core/screentriangle").withFragmentShader(net.minecraft.resources.Identifier.fromNamespaceAndPath("openclient", "core/oc_blur"))
                .withShaderDefine("SPREAD", spread).withBindGroupLayout(net.minecraft.client.renderer.BindGroupLayouts.IN_SAMPLER)
                .withPrimitiveTopology(com.mojang.renderpearl.api.pipeline.PrimitiveTopology.TRIANGLES).withColorTargetState(com.mojang.renderpearl.api.pipeline.ColorTargetState.DEFAULT).build();
    }

    /** True when panels can show the blurry picture. */
    static boolean live() { return result >= 0; }

    private static boolean can(float blur) { return !broken && blur >= 0.02f && Cosmetics.quality() != Cosmetics.LOW; }

    /**
     * Panels drawn after this show a blurry picture of everything drawn before it. (1.21.11 draws menus at the very end, so this
     * only asks for it; blur() makes the picture at the right moment.) blur: 0 to 1.
     */
    static void capture(float blur) {
        if (!can(blur)) { result = -1; return; }
        result = 1;
        strength = blur;
        if (asked || com.openclient.compat.Gfx.g == null) return;
        try { com.openclient.compat.Gfx.g.nextStratum(); com.openclient.compat.Gfx.g.blurBeforeThisStratum(); asked = true; } catch (Throwable already) {}      // only once per picture
    }

    /** The same for the HUD: a blurry picture of the world, without any menu. */
    static void captureWorld(float blur) {
        if (!can(blur)) { result = -1; return; }
        result = 1;
        strength = blur;
        world = true;
    }

    /** A new picture starts. */
    static void frame() { asked = false; world = false; }

    /** Called right before the menu and the HUD are really drawn. */
    public static void beforeGui() { if (world) make(); }

    /** Called where Minecraft would blur its whole screen: we make our own blurry picture instead. True = done. */
    public static boolean blur() {
        if (!asked) return false;
        make();
        return true;
    }

    private static void make() {
        com.mojang.blaze3d.pipeline.RenderTarget main = Minecraft.real().gameRenderer.mainRenderTarget();
        try {
            if (w != main.width || h != main.height) {
                for (int i = 0; i < F.length; i++) { if (F[i] != null) F[i].destroyBuffers(); F[i] = null; }
                w = main.width; h = main.height;
            }
            if (downPipe == null) { downPipe = pipe("down", 0.5f); upPipe = pipe("up", 1.0f); }
            int steps = strength < 0.25f ? 2 : strength < 0.6f ? 3 : 4;
            com.mojang.renderpearl.api.textures.GpuTextureView tex = main.getColorTextureView();
            for (int i = 0; i < steps; i++) tex = pass(tex, i, downPipe);
            for (int i = steps - 2; i >= 1; i--) tex = pass(tex, i, upPipe);
        } catch (Throwable t) {
            broken = true;
            System.out.println("[OpenClient] glass blur turned off: " + t);
        }
    }

    /** Draws one picture into a smaller (or bigger) one, a little smeared. */
    private static com.mojang.renderpearl.api.textures.GpuTextureView pass(com.mojang.renderpearl.api.textures.GpuTextureView from, int to, com.mojang.blaze3d.pipeline.RenderPipeline p) {
        make(to);
        com.mojang.renderpearl.api.textures.GpuTextureView out = F[to].getColorTextureView();
        try (com.mojang.renderpearl.api.commands.RenderPass pass = com.mojang.blaze3d.systems.RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "openclient glass", net.minecraft.client.renderer.RenderPassLayouts.COLOR_ONLY, out)) {
            com.mojang.blaze3d.systems.RenderSystem.bindDefaultUniforms(pass);
            pass.setPipeline(com.mojang.blaze3d.systems.RenderSystem.getCompiledPipeline(p, pass.activeSubpass()));
            pass.setUniform("InSampler", from, com.mojang.blaze3d.systems.RenderSystem.getSamplerCache().getClampToEdge(com.mojang.renderpearl.api.textures.FilterMode.LINEAR));
            pass.draw(3, 1, 0, 0);
        }
        return out;
    }

    private static void make(int i) {
        int k = 2 << i;
        if (F[i] == null) F[i] = new com.mojang.blaze3d.pipeline.TextureTarget("openclient glass " + i, Math.max(8, w / k), Math.max(8, h / k), com.mojang.renderpearl.api.GpuFormat.RGBA8_UNORM, null);
    }

    /** The blurry picture on this shape: a list of corners around its middle. */
    private static void show(float[] fan, float bright) {
        com.mojang.blaze3d.pipeline.RenderTarget main = Minecraft.real().gameRenderer.mainRenderTarget();
        if (w != main.width || h != main.height) { for (int i = 0; i < F.length; i++) { if (F[i] != null) F[i].destroyBuffers(); F[i] = null; } w = main.width; h = main.height; }
        make(1);
        com.openclient.compat.Gfx.screenPicture(F[1].getColorTextureView(), fan, bright);
    }

    /**
     * One glass panel in whatever drawing space is set up. tint: the color laid over it (its alpha is how strong),
     * bright: how bright the picture behind it is (0 to 1), edge: how strong the light edge is.
     */
    static void panel(float x, float y, float ww, float hh, float r, int tint, float bright, float edge) {
        r = Math.max(0f, Math.min(r, Math.min(ww, hh) / 2f));
        GlStateManager.depthMask(false);                     // so things drawn later are never hidden behind the glass
        if (result >= 0) {
            show(ring(x, y, ww, hh, r), bright);
        } else if ((tint >>> 24) < 120) tint = Theme.mix(tint, 0xD0141A2C, 0.75f);        // no blur: a darker see-through, so text stays readable
        Ui.round(x, y, ww, hh, r, tint);
        if (edge > 0.01f) stroke(x, y, ww, hh, r, edge);
        GlStateManager.depthMask(true);
    }

    /** A glass panel whose right side is slanted: from x0 to xt at the top and to xb at the bottom. */
    static void slab(float x0, float xt, float xb, float y, float hh, int tint, float bright) {
        GlStateManager.depthMask(false);
        float[][] p = {{x0, y}, {xt, y}, {xb, y + hh}, {x0, y + hh}};
        GlStateManager.disableCull();
        if (result >= 0) {
            show(new float[]{p[0][0], p[0][1], p[1][0], p[1][1], p[2][0], p[2][1], p[3][0], p[3][1]}, bright);
        } else if ((tint >>> 24) < 160) tint = Theme.mix(tint | 0xFF000000, 0xFF121829, 0.85f);     // no blur: solid, or the chat behind it would show through the buttons
        GlStateManager.disableTexture2D();
        GlStateManager.disableAlpha();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.color(((tint >> 16) & 255) / 255f, ((tint >> 8) & 255) / 255f, (tint & 255) / 255f, (tint >>> 24) / 255f);
        GL11.glBegin(GL11.GL_TRIANGLE_FAN);
        for (float[] q : p) GL11.glVertex2f(q[0], q[1]);
        GL11.glEnd();
        GlStateManager.color(1f, 1f, 1f, 1f);
        GlStateManager.enableTexture2D();
        GlStateManager.enableAlpha();
        GlStateManager.depthMask(true);
    }

    private static float[] ring(float x, float y, float ww, float hh, float r) {
        float[][] c = {{x + r, y + r, 180}, {x + ww - r, y + r, 270}, {x + ww - r, y + hh - r, 0}, {x + r, y + hh - r, 90}};
        float[] o = new float[72];
        int n = 0;
        for (int k = 0; k < 4; k++) for (int i = 0; i <= 8; i++) {
            double a = Math.toRadians(c[k][2] + 90.0 * i / 8);
            o[n++] = c[k][0] + (float) Math.cos(a) * r;
            o[n++] = c[k][1] + (float) Math.sin(a) * r;
        }
        return o;
    }

    /** The light edge of the glass: bright at the top left, soft at the bottom. */
    static void stroke(float x, float y, float ww, float hh, float r, float k) {
        GlStateManager.disableTexture2D();
        GlStateManager.disableAlpha();
        GlStateManager.enableBlend();
        GlStateManager.disableCull();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        float t = Math.max(0.5f, Math.min(1f, hh / 40f));
        float[][] c = {{x + r, y + r, 180}, {x + ww - r, y + r, 270}, {x + ww - r, y + hh - r, 0}, {x + r, y + hh - r, 90}};
        GL11.glBegin(GL11.GL_TRIANGLE_STRIP);
        for (int q = 0; q <= 4; q++) for (int i = 0; i <= (q == 4 ? 0 : 8); i++) {
            double a = Math.toRadians(c[q % 4][2] + 90.0 * i / 8);
            float co = (float) Math.cos(a), si = (float) Math.sin(a), px = c[q % 4][0] + co * r, py = c[q % 4][1] + si * r;
            float up = 1f - (py - y) / Math.max(1f, hh), al = k * (0.16f + 0.42f * up * up + 0.10f * (1f - (px - x) / Math.max(1f, ww)));
            GL11.glColor4f(1f, 1f, 1f, al);
            GL11.glVertex2f(px, py);
            GL11.glVertex2f(px - co * t, py - si * t);
        }
        GL11.glEnd();
        GlStateManager.shadeModel(GL11.GL_FLAT);
        GL11.glColor4f(1f, 1f, 1f, 1f);
        GlStateManager.color(1f, 1f, 1f, 1f);
        GlStateManager.enableTexture2D();
        GlStateManager.enableAlpha();
    }
}
