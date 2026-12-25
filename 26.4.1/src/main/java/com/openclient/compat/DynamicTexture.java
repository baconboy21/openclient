package com.openclient.compat;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.renderer.texture.TextureHandle;
import net.minecraft.client.renderer.texture.TextureResources;

import java.awt.image.BufferedImage;

/** A picture made in code (from a Java BufferedImage), like 1.8.9's DynamicTexture. */
public final class DynamicTexture {
    /** What Minecraft's texture list holds: always the newest picture. */
    private final class Handle implements TextureHandle {
        public GpuTextureView textureView() { return tex.textureView(); }
        public GpuSampler sampler() { return sampler; }
    }
    private final TextureResources tex;
    private GpuSampler sampler = RenderSystem.getSamplerCache().getRepeat(FilterMode.NEAREST);
    private final NativeImage img;
    private final Handle handle = new Handle();
    private boolean closed = false;
    public final int width, height;
    private int[] data;          // the pixels as 0xAARRGGBB, for code that changes them (1.8.9's getTextureData)

    public DynamicTexture(BufferedImage img) {
        width = img.getWidth();
        height = img.getHeight();
        NativeImage ni = new NativeImage(width, height, false);
        for (int y = 0; y < height; y++)
            for (int x = 0; x < width; x++) ni.setPixel(x, y, img.getRGB(x, y));
        this.img = ni;
        tex = TextureResources.from2dImage(() -> "openclient", ni);
    }

    public DynamicTexture(int w, int h) { this(new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB)); }

    public TextureHandle real() { return handle; }

    /** Smooth (not blocky) when stretched. */
    public DynamicTexture smooth() {
        sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        return this;
    }

    /** The pixels (0xAARRGGBB). Change them, then call updateDynamicTexture(). */
    public int[] getTextureData() {
        if (data == null) data = new int[width * height];
        return data;
    }

    public void updateDynamicTexture() {
        if (closed) return;
        if (data != null) {
            for (int y = 0; y < height; y++)
                for (int x = 0; x < width; x++) this.img.setPixel(x, y, data[y * width + x]);
        }
        img.writeToGpuTexture(RenderSystem.getDevice().createCommandEncoder(), tex.texture());
    }

    /** Thrown away a moment later: the picture that is being drawn right now may still need it. */
    public void deleteGlTexture() {
        if (closed) return;
        closed = true;
        com.openclient.gl.Gl.later(() -> { tex.close(); img.close(); });
    }
}
