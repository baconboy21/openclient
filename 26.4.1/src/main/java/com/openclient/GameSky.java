package com.openclient;

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.openclient.compat.Minecraft;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Game Sky, drawn the same way as in the 1.8.9 client: a big box around you, and a small program on the
 * graphics card colors every direction (the moving Swirl, or the Gradient with twinkling stars).
 */
public final class GameSky {
    private GameSky() {}

    private static final RenderPipeline PIPE = RenderPipeline.builder()
            .withBindGroupLayout(net.minecraft.client.renderer.BindGroupLayouts.PROJECTION).withBindGroupLayout(net.minecraft.client.renderer.BindGroupLayouts.DYNAMIC_TRANSFORMS)
            .withLocation(net.minecraft.resources.Identifier.fromNamespaceAndPath("openclient", "pipeline/oc_sky"))
            .withVertexShader(net.minecraft.resources.Identifier.fromNamespaceAndPath("openclient", "core/oc_sky"))
            .withFragmentShader(net.minecraft.resources.Identifier.fromNamespaceAndPath("openclient", "core/oc_sky"))
            .withBindGroupLayout(com.mojang.renderpearl.api.pipeline.BindGroupLayout.builder().withUniform("OcSky", com.mojang.renderpearl.api.pipeline.UniformType.UNIFORM_BUFFER).build())
            .withCull(false)
            .withVertexBinding(0, com.mojang.blaze3d.vertex.DefaultVertexFormat.POSITION).withPrimitiveTopology(com.mojang.renderpearl.api.pipeline.PrimitiveTopology.TRIANGLES)
            .withColorTargetState(com.mojang.renderpearl.api.pipeline.ColorTargetState.DEFAULT)
            .build();

    /** Same box, but the program also reads a picture (your own picture, or the Nebula clouds). */
    private static final RenderPipeline PIPE_TEX = RenderPipeline.builder()
            .withBindGroupLayout(net.minecraft.client.renderer.BindGroupLayouts.PROJECTION).withBindGroupLayout(net.minecraft.client.renderer.BindGroupLayouts.DYNAMIC_TRANSFORMS)
            .withLocation(net.minecraft.resources.Identifier.fromNamespaceAndPath("openclient", "pipeline/oc_sky_tex"))
            .withVertexShader(net.minecraft.resources.Identifier.fromNamespaceAndPath("openclient", "core/oc_sky"))
            .withFragmentShader(net.minecraft.resources.Identifier.fromNamespaceAndPath("openclient", "core/oc_sky_tex"))
            .withBindGroupLayout(com.mojang.renderpearl.api.pipeline.BindGroupLayout.builder().withUniform("OcSky", com.mojang.renderpearl.api.pipeline.UniformType.UNIFORM_BUFFER).build())
            .withBindGroupLayout(net.minecraft.client.renderer.BindGroupLayouts.SAMPLER0)
            .withCull(false)
            .withVertexBinding(0, com.mojang.blaze3d.vertex.DefaultVertexFormat.POSITION).withPrimitiveTopology(com.mojang.renderpearl.api.pipeline.PrimitiveTopology.TRIANGLES)
            .withColorTargetState(com.mojang.renderpearl.api.pipeline.ColorTargetState.DEFAULT)
            .build();

    private static final net.minecraft.resources.Identifier NEBULA = net.minecraft.resources.Identifier.fromNamespaceAndPath("openclient", "textures/sky_red.png");
    private static boolean texBroken = false;

    private static GpuBuffer box;
    private static boolean broken = false;
    private static final long T0 = System.nanoTime();

    /** Should our sky replace Minecraft's right now? (on, Overworld, no error) */
    public static boolean active() {
        Module m = Registry.gameSky;
        if (broken || m == null || !m.isOn()) return false;
        net.minecraft.client.multiplayer.ClientLevel lv = Minecraft.real().level;
        return lv != null && lv.dimension() == net.minecraft.world.level.Level.OVERWORLD;
    }

    /** The 6 sides of the box, as 12 triangles. */
    private static GpuBuffer box() {
        if (box != null) return box;
        float s = 60f;
        float[][] f = {
                {-1, -1, -1, 1, -1, -1, 1, -1, 1, -1, -1, 1}, {-1, 1, -1, -1, 1, 1, 1, 1, 1, 1, 1, -1},
                {-1, -1, -1, -1, 1, -1, 1, 1, -1, 1, -1, -1}, {-1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1},
                {-1, -1, -1, -1, -1, 1, -1, 1, 1, -1, 1, -1}, {1, -1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1}};
        ByteBuffer b = ByteBuffer.allocateDirect(6 * 6 * 3 * 4).order(ByteOrder.nativeOrder());
        int[] order = {0, 1, 2, 0, 2, 3};
        for (float[] q : f) for (int i : order) { b.putFloat(q[i * 3] * s); b.putFloat(q[i * 3 + 1] * s); b.putFloat(q[i * 3 + 2] * s); }
        b.flip();
        box = RenderSystem.getDevice().createBuffer(() -> "OpenClient sky box", GpuBuffer.USAGE_VERTEX, b);
        return box;
    }

    private static int color(Module m, String key) {
        int theme = m.getI("theme");
        if (theme == 4) {                                    // One color: the top a bit darker
            int c = m.color("solid") & 0xFFFFFF;
            float k = key.equals("c0") ? 0.55f : key.equals("c1") ? 0.8f : 1f;
            return ((int) (((c >> 16) & 255) * k) << 16) | ((int) (((c >> 8) & 255) * k) << 8) | (int) ((c & 255) * k);
        }
        if (theme == 1) {                                    // Nebula: your color, dark to bright
            int c = m.color("tint") & 0xFFFFFF;
            float k = key.equals("c0") ? 0.08f : key.equals("c1") ? 0.4f : 1f;
            return ((int) (((c >> 16) & 255) * k) << 16) | ((int) (((c >> 8) & 255) * k) << 8) | (int) ((c & 255) * k);
        }
        return m.color(key) & 0xFFFFFF;
    }

    private static void vec(ByteBuffer b, int rgb) {
        b.putFloat(((rgb >> 16) & 255) / 255f).putFloat(((rgb >> 8) & 255) / 255f).putFloat((rgb & 255) / 255f).putFloat(1f);
    }

    // what draw() needs, made by prepare() (nothing can be sent to the graphics card while Minecraft has its drawing open)
    private static com.openclient.gl.Gl.Rec painted;
    private static com.mojang.renderpearl.api.buffers.GpuBufferSlice colors, transforms;
    private static net.minecraft.client.renderer.texture.TextureHandle pic;

    /** Gets our sky ready, right before Minecraft draws the world. */
    public static void prepare() {
        painted = null; colors = null; pic = null;
        if (!active()) return;
        Module m = Registry.gameSky;
        if (SkyPic.gameSky(m) >= 0) {                        // a painted sky: a picture all around you
            painted = com.openclient.gl.Gl.note(() -> {
                com.openclient.gl.Gl.begin(RenderSystem.getModelViewMatrixCopy(), 0xF000F0, null);
                try { SkyPic.dome(m); } catch (Throwable t) { Knives.logOnce("painted sky", t); } finally { com.openclient.gl.Gl.end(); }
            });
            if (painted.isEmpty()) painted = null;
            return;
        }
        try {
            int theme = m.getI("theme");
            net.minecraft.resources.Identifier picId = null;
            if (!texBroken && theme == 2) {
                com.openclient.compat.ResourceLocation r = CustomBg.tex(CustomBg.GAME, m);
                if (r != null) picId = r.id();
            } else if (!texBroken && theme == 1) {
                picId = NEBULA;
            }
            if (picId != null) {
                try { pic = net.minecraft.client.Minecraft.getInstance().getTextureManager().getTexture(picId); } catch (Throwable t) { pic = null; }
                if (pic != null && pic.textureView() == null) pic = null;
            }
            float style = pic != null ? (theme == 2 ? 2f : 1f) : (theme == 3 || theme == 4 ? 1f : 0f);
            boolean still = Registry.reduceMotion != null && Registry.reduceMotion.isOn();
            float time = still ? 30f : (System.nanoTime() - T0) / 1e9f * Math.max(0.05f, m.getF("speed"));
            ByteBuffer b = ByteBuffer.allocateDirect(64).order(ByteOrder.nativeOrder());
            vec(b, color(m, "c0"));
            vec(b, color(m, "c1"));
            vec(b, color(m, "c2"));
            b.putFloat(Math.max(0.2f, m.getF("bright"))).putFloat(time).putFloat(m.getB("stars") ? 1f : 0f).putFloat(style);
            b.flip();
            GpuBuffer ub = RenderSystem.getDevice().createBuffer(() -> "OpenClient sky", GpuBuffer.USAGE_UNIFORM, b);
            com.openclient.gl.Gl.later(ub::close);
            transforms = RenderSystem.getDynamicUniforms().writeTransform(RenderSystem.getModelViewMatrixCopy());
            box();
            colors = ub.slice();
        } catch (Throwable t) { off(t); }
    }

    private static void off(Throwable t) {
        colors = null;
        if (pic != null && !texBroken) {                     // the picture part failed: keep the sky, without pictures
            texBroken = true;
            System.out.println("[OpenClient] Game Sky picture turned off: " + t);
            return;
        }
        broken = true;                                       // never crash the game over the sky: go back to the normal one
        System.out.println("[OpenClient] Game Sky turned off: " + t);
    }

    /** Draws our sky instead of Minecraft's sky disc. True = drawn. */
    public static boolean draw(RenderPass pass) {
        if (painted != null) { painted.play(pass, 0); return true; }
        if (colors == null) return false;
        try {
            pass.setPipeline(RenderSystem.getCompiledPipeline(pic != null ? PIPE_TEX : PIPE, pass.activeSubpass()));
            if (pic != null) pass.setUniform("Sampler0", pic.textureView(), RenderSystem.getSamplerCache().getRepeat(com.mojang.renderpearl.api.textures.FilterMode.LINEAR));
            pass.setUniform("DynamicTransforms", transforms);
            pass.setUniform("OcSky", colors);
            pass.setVertexBuffer(0, box.slice());
            pass.draw(36, 1, 0, 0);
            return true;
        } catch (Throwable t) { off(t); return false; }
    }
}
