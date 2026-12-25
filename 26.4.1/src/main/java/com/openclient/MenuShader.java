package com.openclient;

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.resources.Identifier;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * The moving title screen backgrounds, drawn on the graphics card like in 1.8.9: Swirl, Nebula, Space, Ocean sunset and
 * Midnight. The picture is made a bit smaller than the screen (it is soft anyway) and stretched over it.
 */
public final class MenuShader {
    private MenuShader() {}

    private static final RenderPipeline PIPE = RenderPipeline.builder()
            .withLocation(Identifier.fromNamespaceAndPath("openclient", "pipeline/oc_menu"))
            .withVertexShader(Identifier.fromNamespaceAndPath("openclient", "core/oc_menu"))
            .withFragmentShader(Identifier.fromNamespaceAndPath("openclient", "core/oc_menu"))
            .withBindGroupLayout(com.mojang.renderpearl.api.pipeline.BindGroupLayout.builder().withUniform("OcMenu", com.mojang.renderpearl.api.pipeline.UniformType.UNIFORM_BUFFER).build())
            .withCull(false)
            .withVertexBinding(0, com.mojang.blaze3d.vertex.DefaultVertexFormat.POSITION).withPrimitiveTopology(com.mojang.renderpearl.api.pipeline.PrimitiveTopology.TRIANGLES)
            .withColorTargetState(com.mojang.renderpearl.api.pipeline.ColorTargetState.DEFAULT)
            .build();

    public static final Identifier TEX = Identifier.fromNamespaceAndPath("openclient", "dynamic/menu_sky");
    private static final long T0 = System.nanoTime();
    private static TextureTarget target;
    private static GpuBuffer quad;
    private static boolean broken = false, registered = false;
    private static long lastFrame = -1;

    /** Hands our picture to Minecraft's texture list, so the menu can draw it like any other picture. */
    private static final net.minecraft.client.renderer.texture.TextureHandle HANDLE = new net.minecraft.client.renderer.texture.TextureHandle() {
        public com.mojang.renderpearl.api.textures.GpuTextureView textureView() { return target.getColorTextureView(); }
        public com.mojang.renderpearl.api.textures.GpuSampler sampler() { return RenderSystem.getSamplerCache().getClampToEdge(com.mojang.renderpearl.api.textures.FilterMode.LINEAR); }
    };

    private static GpuBuffer quad() {
        if (quad != null) return quad;
        float[] v = {-1, -1, 0, 1, -1, 0, 1, 1, 0, -1, -1, 0, 1, 1, 0, -1, 1, 0};
        ByteBuffer b = ByteBuffer.allocateDirect(v.length * 4).order(ByteOrder.nativeOrder());
        for (float f : v) b.putFloat(f);
        b.flip();
        quad = RenderSystem.getDevice().createBuffer(() -> "OpenClient menu quad", GpuBuffer.USAGE_VERTEX, b);
        return quad;
    }

    private static void vec(ByteBuffer b, int rgb) {
        b.putFloat(((rgb >> 16) & 255) / 255f).putFloat(((rgb >> 8) & 255) / 255f).putFloat((rgb & 255) / 255f).putFloat(1f);
    }

    /** True = drawn into the box (x, y, w, h in menu units). style: 0 = Swirl/Nebula (colors from the module), 4 Space, 5 Ocean, 6 City, 7 Midnight. */
    public static boolean draw(Module m, int style, float x, float y, float w, float h) {
        if (broken) return false;
        try {
            net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
            int div = style == 0 ? 3 : 2;
            int pw = Math.max(style == 0 ? 96 : 160, mc.getWindow().getWidth() / div);
            int ph = Math.max(style == 0 ? 54 : 90, mc.getWindow().getHeight() / div);
            if (target == null) target = new TextureTarget("OpenClient menu sky", pw, ph, com.mojang.renderpearl.api.GpuFormat.RGBA8_UNORM, null);
            else if (target.width != pw || target.height != ph) target.resize(pw, ph);
            long frame = mc.getFrameTimeNs();
            if (frame != lastFrame) {                       // draw once per frame (the preview and the menu share it)
                lastFrame = frame;
                boolean still = Registry.reduceMotion != null && Registry.reduceMotion.isOn();
                float time = still ? 30f : (System.nanoTime() - T0) / 1e9f * Math.max(0.05f, m.getF("speed"));
                ByteBuffer b = ByteBuffer.allocateDirect(80).order(ByteOrder.nativeOrder());
                vec(b, SkyShader.skyColor(m, "c0") & 0xFFFFFF);
                vec(b, SkyShader.skyColor(m, "c1") & 0xFFFFFF);
                vec(b, SkyShader.skyColor(m, "c2") & 0xFFFFFF);
                b.putFloat(Math.max(0.2f, m.getF("bright"))).putFloat(time).putFloat(pw).putFloat(ph);
                b.putFloat(style).putFloat(0f).putFloat(0f).putFloat(0f);
                b.flip();
                GpuBuffer ub = RenderSystem.getDevice().createBuffer(() -> "OpenClient menu sky", GpuBuffer.USAGE_UNIFORM, b);
                try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "OpenClient menu sky",
                        net.minecraft.client.renderer.RenderPassLayouts.COLOR_ONLY, target.getColorTextureView())) {
                    pass.setPipeline(RenderSystem.getCompiledPipeline(PIPE, pass.activeSubpass()));
                    pass.setUniform("OcMenu", ub);
                    pass.setVertexBuffer(0, quad().slice());
                    pass.draw(6, 1, 0, 0);
                } finally {
                    com.openclient.gl.Gl.later(ub::close);
                }
            }
            if (!registered) { com.openclient.compat.TextureManager.put(TEX, HANDLE); registered = true; }
            com.openclient.compat.Gfx.blitUv(TEX, x, y, w, h, 0f, 0f, 1f, 1f, 0xFFFFFFFF);    // the program already drew it the right way up
            return true;
        } catch (Throwable t) {
            broken = true;
            System.out.println("[OpenClient] Moving menu background turned off: " + t);
            return false;
        }
    }
}
