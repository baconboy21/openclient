package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.EntityViewRenderEvent;

/** Called from the patched RenderGlobal.renderSky(). Draws the Game Sky (the same moving sky as the title screen). */
public final class SkyHook {
    private static final ResourceLocation SUN = new ResourceLocation("textures/environment/sun.png");
    private static final ResourceLocation MOON = new ResourceLocation("textures/environment/moon_phases.png");
    private static boolean hidden = false;
    private static boolean broken = false;

    private SkyHook() {}

    /** One line for the Game Sky options page, so you can see if the sky patch is working. */
    public static String status() {
        String patch = System.getProperty("openclient.sky", "not running");
        boolean called = System.getProperty("openclient.sky.called") != null;
        String s = "patch " + patch + ", " + (called ? "sky is being drawn" : "sky not drawn yet");
        if (broken) s += ", turned itself off after an error";
        if (SkyShader.error.length() > 0) s += ", shader problem: " + SkyShader.error.replace('\n', ' ');
        return s;
    }

    public static boolean active() {
        Module m = Registry.gameSky;
        if (broken || m == null || !m.isOn()) return false;
        Minecraft mc = Minecraft.getMinecraft();
        return mc != null && mc.theWorld != null && mc.theWorld.provider != null && mc.theWorld.provider.getDimensionId() == 0;
    }

    /** First thing in renderSky: draw our sky, then hide what the normal sky draws after it. */
    public static void begin(float pt, int pass) {
        hidden = false;
        System.setProperty("openclient.sky.called", "1");
        try {
            if (!active()) return;
            Minecraft mc = Minecraft.getMinecraft();
            Module m = Registry.gameSky;
            GlStateManager.pushMatrix();
            boolean ok = SkyShader.drawDome(m);
            if (ok && m.getB("sun") && SkyPic.gameSky(m) < 0) drawSunMoon(mc, pt);
            GlStateManager.popMatrix();
            // put the drawing state back the way the normal sky expects it
            GlStateManager.enableTexture2D();
            GlStateManager.enableAlpha();
            GlStateManager.disableBlend();
            GlStateManager.enableCull();
            GlStateManager.enableDepth();
            GlStateManager.depthMask(true);
            GlStateManager.color(1f, 1f, 1f, 1f);
            if (ok) {
                GlStateManager.colorMask(false, false, false, false);   // the normal sky now draws nothing you can see
                hidden = true;
            }
        } catch (Throwable t) {
            broken = true;
            System.out.println("[OpenClient] game sky turned off: " + t);
            hidden = false;
            try { GlStateManager.colorMask(true, true, true, true); } catch (Throwable ignored) {}
        }
    }

    /** Last thing in renderSky: show drawing again. */
    public static void end() {
        if (!hidden) return;
        hidden = false;
        try { GlStateManager.colorMask(true, true, true, true); } catch (Throwable ignored) {}
    }

    private static void drawSunMoon(Minecraft mc, float pt) {
        float rain = 1f - mc.theWorld.getRainStrength(pt);
        GlStateManager.enableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 1, 1, 0);
        GlStateManager.color(1f, 1f, 1f, rain);
        Tessellator tess = Tessellator.getInstance();
        WorldRenderer wr = tess.getWorldRenderer();
        GlStateManager.pushMatrix();
        GlStateManager.rotate(-90.0F, 0.0F, 1.0F, 0.0F);
        GlStateManager.rotate(mc.theWorld.getCelestialAngle(pt) * 360.0F, 1.0F, 0.0F, 0.0F);
        float s = 30.0F;
        mc.getTextureManager().bindTexture(SUN);
        wr.begin(7, DefaultVertexFormats.POSITION_TEX);
        wr.pos(-s, 100.0D, -s).tex(0.0D, 0.0D).endVertex();
        wr.pos(s, 100.0D, -s).tex(1.0D, 0.0D).endVertex();
        wr.pos(s, 100.0D, s).tex(1.0D, 1.0D).endVertex();
        wr.pos(-s, 100.0D, s).tex(0.0D, 1.0D).endVertex();
        tess.draw();
        s = 20.0F;
        mc.getTextureManager().bindTexture(MOON);
        int k = mc.theWorld.getMoonPhase();
        int l = k % 4, i1 = k / 4 % 2;
        float u0 = (float) l / 4.0F, v0 = (float) i1 / 2.0F, u1 = (float) (l + 1) / 4.0F, v1 = (float) (i1 + 1) / 2.0F;
        wr.begin(7, DefaultVertexFormats.POSITION_TEX);
        wr.pos(-s, -100.0D, s).tex((double) u1, (double) v1).endVertex();
        wr.pos(s, -100.0D, s).tex((double) u0, (double) v1).endVertex();
        wr.pos(s, -100.0D, -s).tex((double) u0, (double) v0).endVertex();
        wr.pos(-s, -100.0D, -s).tex((double) u1, (double) v0).endVertex();
        tess.draw();
        GlStateManager.popMatrix();
        GlStateManager.disableBlend();
        GlStateManager.color(1f, 1f, 1f, 1f);
    }

    /** Far-away ground fades into the sky's lower color instead of the normal light blue. */
    public static void fog(EntityViewRenderEvent.FogColors e) {
        if (!active()) return;
        Module m = Registry.gameSky;
        if (SkyPic.gameSky(m) >= 0) {                                    // painted skies: exactly the color under their horizon
            int f = SkyPic.FOG[SkyPic.gameSky(m)];
            float k = Math.min(1f, m.getF("bright"));
            e.red = ((f >> 16) & 255) / 255f * k; e.green = ((f >> 8) & 255) / 255f * k; e.blue = (f & 255) / 255f * k;
            return;
        }
        int a = SkyShader.skyColor(m, "c1"), b = SkyShader.skyColor(m, "c2");
        float br = Math.max(0.2f, m.getF("bright"));
        float r = ((a >> 16) & 255) / 255f + 0.22f * ((b >> 16) & 255) / 255f;
        float g = ((a >> 8) & 255) / 255f + 0.22f * ((b >> 8) & 255) / 255f;
        float bl = (a & 255) / 255f + 0.22f * (b & 255) / 255f;
        e.red = Math.min(1f, r * br);
        e.green = Math.min(1f, g * br);
        e.blue = Math.min(1f, bl * br);
    }
}
