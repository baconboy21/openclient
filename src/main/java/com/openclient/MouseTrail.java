package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.opengl.GL11;

import java.util.ArrayDeque;

/**
 * Mouse Trail: a HUD box with a line that moves with your mouse and drifts back to the middle,
 * so people watching a video can see your aim. Move it in Edit HUD; turn off "Show background" for just the line.
 */
public class MouseTrail extends HudElement {
    private static final int SIZE = 64;
    private final ArrayDeque<float[]> trail = new ArrayDeque<float[]>();
    private float tx, ty, lastYaw, lastPitch;
    private boolean first = true;
    private long lastNs = 0L;

    public MouseTrail() {
        super("mousetrail", "Mouse Trail", false, 0.85f, 0.70f);
        cat("HUD");
        bgOptions();
        num("length", "Trail length", 10f, 80f, 5f, 30f);
        num("sens", "How far it moves", 0.2f, 3f, 0.1f, 1f);
        num("width", "Line thickness", 1f, 5f, 0.5f, 2f);
        col("line", "Trail color", 0x3D5AFE);
        bool("dot", "Dot in the middle", true);
    }

    @Override
    public void draw(Minecraft mc, boolean preview) {
        w = SIZE;
        h = SIZE;
        if (getB("bg")) drawBox(0, 0, SIZE, SIZE, bgColor());
        float half = SIZE / 2f;
        if (getB("dot")) Ui.round(half - 1.5f, half - 1.5f, 3f, 3f, 1.5f, 0x88FFFFFF);

        int n;
        float[][] pts;
        if (preview || mc.thePlayer == null) {             // a still squiggle for the menu and Edit HUD
            n = 24;
            pts = new float[n][];
            for (int i = 0; i < n; i++) {
                float t = i / (float) (n - 1);
                pts[i] = new float[]{(t - 1f) * 22f, (float) Math.sin(t * 6.0) * 9f * (1f - t)};
            }
        } else {
            update(mc);
            n = trail.size();
            pts = trail.toArray(new float[0][]);
        }
        if (n < 2) return;
        int c = color("line") & 0xFFFFFF;
        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GL11.glLineWidth(Math.max(1f, getF("width") * scale()));
        Tessellator t = Tessellator.getInstance();
        WorldRenderer wr = t.getWorldRenderer();
        wr.begin(3, DefaultVertexFormats.POSITION_COLOR);
        for (int i = 0; i < n; i++) {
            int a = (int) (230 * ((i + 1) / (float) n));               // the old part fades away
            wr.pos(half + pts[i][0], half + pts[i][1], 0).color((c >> 16) & 255, (c >> 8) & 255, c & 255, a).endVertex();
        }
        t.draw();
        GL11.glLineWidth(1f);
        GlStateManager.enableTexture2D();
    }

    private void update(Minecraft mc) {
        if (mc.currentScreen != null) { first = true; trail.clear(); return; }
        long now = System.nanoTime();
        float dt = lastNs == 0 ? 0.016f : Math.min(0.1f, (now - lastNs) / 1e9f);
        lastNs = now;
        float yaw = mc.thePlayer.rotationYaw, pitch = mc.thePlayer.rotationPitch;
        if (first) { lastYaw = yaw; lastPitch = pitch; first = false; }
        float k = getF("sens") * 0.4f;
        tx += (yaw - lastYaw) * k;
        ty += (pitch - lastPitch) * k;
        lastYaw = yaw;
        lastPitch = pitch;
        float back = (float) Math.exp(-dt * 5f);                       // drifts back to the middle
        tx *= back;
        ty *= back;
        float lim = SIZE / 2f - 4f;
        tx = Math.max(-lim, Math.min(lim, tx));
        ty = Math.max(-lim, Math.min(lim, ty));
        trail.addLast(new float[]{tx, ty});
        while (trail.size() > Math.round(getF("length"))) trail.pollFirst();
    }
}
