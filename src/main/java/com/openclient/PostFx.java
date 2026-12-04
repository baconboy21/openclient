package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;

/**
 * Motion Blur and Color Saturation. After the world is drawn we (1) blend the last frame over it (that is the blur),
 * (2) keep a copy of the picture, (3) draw that copy back through a tiny color shader (that is the saturation).
 * The HUD and your hand are drawn after this, so they stay sharp.
 */
public class PostFx {
    private static final String FRAG =
            "#version 120\n"
          + "uniform sampler2D tex;\n"
          + "uniform float sat;\n"
          + "void main(){\n"
          + "  vec3 c = texture2D(tex, gl_TexCoord[0].st).rgb;\n"
          + "  float l = dot(c, vec3(0.299, 0.587, 0.114));\n"
          + "  gl_FragColor = vec4(clamp(mix(vec3(l), c, sat), 0.0, 1.0), 1.0);\n"
          + "}\n";

    private static int tex = 0, tw = 0, th = 0, prog = 0, uTex, uSat;
    private static boolean hasPrev = false, progFailed = false, broken = false;
    private static long last = 0;

    private static boolean build() {
        if (prog != 0) return true;
        if (progFailed) return false;
        try {
            int fs = GL20.glCreateShader(GL20.GL_FRAGMENT_SHADER);
            GL20.glShaderSource(fs, FRAG);
            GL20.glCompileShader(fs);
            if (GL20.glGetShaderi(fs, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE) { progFailed = true; return false; }
            int p = GL20.glCreateProgram();
            GL20.glAttachShader(p, fs);
            GL20.glLinkProgram(p);
            if (GL20.glGetProgrami(p, GL20.GL_LINK_STATUS) == GL11.GL_FALSE) { progFailed = true; return false; }
            prog = p;
            uTex = GL20.glGetUniformLocation(p, "tex");
            uSat = GL20.glGetUniformLocation(p, "sat");
            return true;
        } catch (Throwable t) {
            progFailed = true;
            return false;
        }
    }

    private static void ensureTex(int w, int h) {
        if (tex != 0 && w == tw && h == th) return;
        if (tex == 0) tex = GL11.glGenTextures();
        GlStateManager.bindTexture(tex);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGB, w, h, 0, GL11.GL_RGB, GL11.GL_UNSIGNED_BYTE, (java.nio.ByteBuffer) null);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL11.GL_CLAMP);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL11.GL_CLAMP);
        tw = w;
        th = h;
        hasPrev = false;
    }

    private static void quad(float w, float h) {
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2f(0f, 0f); GL11.glVertex2f(0, h);
        GL11.glTexCoord2f(1f, 0f); GL11.glVertex2f(w, h);
        GL11.glTexCoord2f(1f, 1f); GL11.glVertex2f(w, 0);
        GL11.glTexCoord2f(0f, 1f); GL11.glVertex2f(0, 0);
        GL11.glEnd();
    }

    @SubscribeEvent
    public void onWorldLast(RenderWorldLastEvent e) {
        Module mb = Registry.motionBlur, cs = Registry.colorSat;
        boolean blur = mb != null && mb.isOn();
        boolean sat = cs != null && cs.isOn() && Math.abs(cs.getF("amount") - 1f) > 0.01f;
        if (broken || (!blur && !sat)) { hasPrev = false; last = 0; return; }
        Minecraft mc = Minecraft.getMinecraft();
        int w = mc.getFramebuffer().framebufferWidth, h = mc.getFramebuffer().framebufferHeight;
        if (w <= 0 || h <= 0) return;
        boolean fog = GL11.glIsEnabled(GL11.GL_FOG), alpha = GL11.glIsEnabled(GL11.GL_ALPHA_TEST), blend = GL11.glIsEnabled(GL11.GL_BLEND),
                cull = GL11.glIsEnabled(GL11.GL_CULL_FACE), light = GL11.glIsEnabled(GL11.GL_LIGHTING), depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        try {
            ensureTex(w, h);
            long now = System.nanoTime();
            float dt = last == 0 ? 1f / 60f : Math.max(1f / 300f, Math.min(0.1f, (now - last) / 1e9f));
            last = now;
            GlStateManager.matrixMode(5889);
            GlStateManager.pushMatrix();
            GlStateManager.loadIdentity();
            GlStateManager.ortho(0.0D, (double) w, (double) h, 0.0D, -1.0D, 1.0D);
            GlStateManager.matrixMode(5888);
            GlStateManager.pushMatrix();
            GlStateManager.loadIdentity();
            GlStateManager.disableDepth();
            GlStateManager.depthMask(false);
            GlStateManager.disableLighting();
            GlStateManager.disableFog();
            GlStateManager.disableAlpha();
            GlStateManager.disableCull();
            GlStateManager.enableTexture2D();
            GlStateManager.bindTexture(tex);
            if (blur && hasPrev) {
                // the stronger the blur, the more of the last picture stays; adjusted so it looks the same at any FPS
                float keep = (float) Math.pow(Math.max(0.05f, Math.min(0.92f, mb.getF("strength"))), Math.min(6f, dt * 60f));
                GlStateManager.enableBlend();
                GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
                GlStateManager.color(1f, 1f, 1f, keep);
                quad(w, h);
            }
            GlStateManager.bindTexture(tex);
            GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, w, h);
            hasPrev = true;
            if (sat && build()) {
                GlStateManager.disableBlend();
                GlStateManager.color(1f, 1f, 1f, 1f);
                GL20.glUseProgram(prog);
                GL20.glUniform1i(uTex, 0);
                GL20.glUniform1f(uSat, Math.max(0f, Math.min(2f, cs.getF("amount"))));
                quad(w, h);
                GL20.glUseProgram(0);
            }
        } catch (Throwable t) {
            broken = true;
            System.out.println("[OpenClient] screen effects turned off: " + t);
            try { GL20.glUseProgram(0); } catch (Throwable ignored) {}
        } finally {
            GlStateManager.matrixMode(5889);
            GlStateManager.popMatrix();
            GlStateManager.matrixMode(5888);
            GlStateManager.popMatrix();
            GlStateManager.color(1f, 1f, 1f, 1f);
            GlStateManager.depthMask(true);
            if (depth) GlStateManager.enableDepth(); else GlStateManager.disableDepth();
            if (fog) GlStateManager.enableFog(); else GlStateManager.disableFog();
            if (alpha) GlStateManager.enableAlpha(); else GlStateManager.disableAlpha();
            if (blend) GlStateManager.enableBlend(); else GlStateManager.disableBlend();
            if (cull) GlStateManager.enableCull(); else GlStateManager.disableCull();
            if (light) GlStateManager.enableLighting(); else GlStateManager.disableLighting();
        }
    }
}
