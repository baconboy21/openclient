package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import java.nio.ByteBuffer;

/** Soft switches: takes a picture of the screen and lays it over the next thing, see-through more and more. */
public class Fade {
    private static int tex = -1, tw = 0, th = 0;
    private static long since = 0L;

    /** Remembers what is on the screen now. */
    static void grab() {
        Minecraft mc = Minecraft.getMinecraft();
        int w = mc.displayWidth, h = mc.displayHeight;
        if (tex < 0) tex = GL11.glGenTextures();
        GlStateManager.enableTexture2D();
        GlStateManager.bindTexture(tex);
        if (w != tw || h != th) {
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGB8, w, h, 0, GL11.GL_RGB, GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
            tw = w; th = h;
        }
        GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, w, h);
    }

    /** Lays the remembered picture over the whole screen. a: 1 = only the picture, 0 = nothing. */
    static void cover(int w, int h, float a) {
        if (tex < 0 || a <= 0.003f) return;
        GlStateManager.disableDepth();
        GlStateManager.disableLighting();
        GlStateManager.disableAlpha();
        GlStateManager.enableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.bindTexture(tex);
        GlStateManager.color(1f, 1f, 1f, Math.min(1f, a));
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2f(0f, 0f); GL11.glVertex2f(0f, h);
        GL11.glTexCoord2f(1f, 0f); GL11.glVertex2f(w, h);
        GL11.glTexCoord2f(1f, 1f); GL11.glVertex2f(w, 0f);
        GL11.glTexCoord2f(0f, 1f); GL11.glVertex2f(0f, 0f);
        GL11.glEnd();
        GlStateManager.color(1f, 1f, 1f, 1f);
        GlStateManager.enableAlpha();
    }

    /** The next screen comes in softly over what is on the screen now. */
    static void intoNext() { grab(); since = -1L; }

    @SubscribeEvent
    public void onDraw(GuiScreenEvent.DrawScreenEvent.Post e) {
        if (since == 0L || e.gui instanceof SetupScreen) return;
        long now = System.currentTimeMillis();
        if (since < 0L) since = now;
        float q = (now - since) / 700f;
        if (q >= 1f || tw != e.gui.mc.displayWidth || th != e.gui.mc.displayHeight) { since = 0L; return; }
        net.minecraft.client.gui.ScaledResolution r = new net.minecraft.client.gui.ScaledResolution(e.gui.mc);
        GlStateManager.pushMatrix();                             // the title screen has a size of its own, so start clean
        GlStateManager.loadIdentity();
        GlStateManager.translate(0f, 0f, -2000f);
        cover(r.getScaledWidth(), r.getScaledHeight(), 1f - q * q * (3f - 2f * q));
        GlStateManager.popMatrix();
    }
}
