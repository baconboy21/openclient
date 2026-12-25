package com.openclient;

import com.openclient.compat.Old;
import com.openclient.compat.Minecraft;


/** Soft switches: takes a picture of the screen and lays it over the next thing, see-through more and more. */
public class Fade {
    private static int tex = -1, tw = 0, th = 0;
    private static long since = 0L;

    private static com.mojang.blaze3d.pipeline.TextureTarget copy;
    private static long wanted = 0L;

    /** While a screen that fades is up: the last picture is kept (1.21.11 draws menus at the end, so it cannot be read in between). */
    static void keep() { wanted = System.currentTimeMillis(); }

    /** Before a new picture starts: the old one is still there. */
    static void tick() {
        if (System.currentTimeMillis() - wanted > 1000L || frozen) return;
        com.mojang.blaze3d.pipeline.RenderTarget main = Minecraft.real().gameRenderer.mainRenderTarget();
        if (copy == null || copy.width != main.width || copy.height != main.height) {
            if (copy != null) copy.destroyBuffers();
            copy = new com.mojang.blaze3d.pipeline.TextureTarget("openclient fade", main.width, main.height, com.mojang.renderpearl.api.GpuFormat.RGBA8_UNORM, null);
        }
        com.mojang.blaze3d.systems.RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(main.getColorTexture(), copy.getColorTexture(), 0, 0, 0, 0, 0, main.width, main.height);
        tw = main.width; th = main.height;
        tex = 1;
    }
    private static boolean frozen = false;

    /** Remembers what is on the screen now. */
    static void grab() { keep(); }

    /** Lays the remembered picture over the whole screen. a: 1 = only the picture, 0 = nothing. */
    static void cover(int w, int h, float a) {
        if (tex < 0 || a <= 0.003f) return;
        if (copy != null) com.openclient.compat.Gfx.fadePicture(copy.getColorTextureView(), w, h, Math.min(1f, a));
    }

    /** The next screen comes in softly over what is on the screen now. */
    static void intoNext() { since = tex < 0 ? 0L : -1L; frozen = tex >= 0; }
    static void onDraw(net.minecraft.client.gui.screens.Screen gui) {
        if (since == 0L || gui instanceof SetupScreen) return;
        long now = System.currentTimeMillis();
        if (since < 0L) since = now;
        float q = (now - since) / 700f;
        Minecraft mc = Minecraft.getMinecraft();
        if (q >= 1f || tw != mc.displayWidth || th != mc.displayHeight) { since = 0L; frozen = false; return; }
        com.openclient.compat.ScaledResolution r = new com.openclient.compat.ScaledResolution(mc);
        cover(r.getScaledWidth(), r.getScaledHeight(), 1f - q * q * (3f - 2f * q));
    }
}
