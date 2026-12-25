package com.openclient.compat;

import com.mojang.blaze3d.platform.NativeImage;

import java.awt.image.BufferedImage;

/** A picture made in code (from a Java BufferedImage), like 1.8.9's DynamicTexture. */
public final class DynamicTexture {
    private static final class Tex extends net.minecraft.client.renderer.texture.DynamicTexture {
        Tex(NativeImage ni) { super(() -> "openclient", ni); }
        void smooth() { sampler = com.mojang.blaze3d.systems.RenderSystem.getSamplerCache().getClampToEdge(com.mojang.blaze3d.textures.FilterMode.LINEAR); }
    }
    private final Tex tex;
    private final NativeImage img;
    public final int width, height;
    private int[] data;          // the pixels as 0xAARRGGBB, for code that changes them (1.8.9's getTextureData)

    public DynamicTexture(BufferedImage img) {
        width = img.getWidth();
        height = img.getHeight();
        NativeImage ni = new NativeImage(width, height, false);
        for (int y = 0; y < height; y++)
            for (int x = 0; x < width; x++) ni.setPixel(x, y, img.getRGB(x, y));
        this.img = ni;
        tex = new Tex(ni);
    }

    public DynamicTexture(int w, int h) { this(new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB)); }

    public net.minecraft.client.renderer.texture.DynamicTexture real() { return tex; }

    /** Smooth (not blocky) when stretched. */
    public DynamicTexture smooth() {
        tex.smooth();
        return this;
    }

    /** The pixels (0xAARRGGBB). Change them, then call updateDynamicTexture(). */
    public int[] getTextureData() {
        if (data == null) data = new int[width * height];
        return data;
    }

    public void updateDynamicTexture() {
        if (data != null) {
            for (int y = 0; y < height; y++)
                for (int x = 0; x < width; x++) this.img.setPixel(x, y, data[y * width + x]);
        }
        tex.upload();
    }

    public void deleteGlTexture() { tex.close(); }
}
