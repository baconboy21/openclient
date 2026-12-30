package com.openclient;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.client.renderer.entity.layers.LayerCape;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.player.EnumPlayerModelParts;

/**
 * Your cape while you do an emote: it stays on your back when you lean, flip or spin, hangs down like cloth, swings
 * after you and never goes through the floor. Without an emote Minecraft draws it like always.
 */
final class EmoteCape extends LayerCape {
    private static final int N = 8;                          // pieces from the neck to the end
    private static final float LEN = 16f / N;                // each this long (in skin pixels)

    /** How one player's cape hangs right now. */
    private static final class Cloth {
        final float[] a = new float[N], va = new float[N], shown = new float[N];     // away from the back (degrees), its speed, and after the floor
        float side, vside, t = -1f;
        float[] m, neck;
    }

    private static final Map<UUID, Cloth> all = new HashMap<UUID, Cloth>();
    private final RenderPlayer r;

    EmoteCape(RenderPlayer r) { super(r); this.r = r; }

    @Override
    public void doRenderLayer(AbstractClientPlayer p, float limb, float amount, float pt, float age, float headYaw, float headPitch, float scale) {
        if (Emotes.bare(p)) return;
        Emotes.Model m = r.getMainModel() instanceof Emotes.Model ? (Emotes.Model) r.getMainModel() : null;
        boolean under = Wings.worn(p);
        if (m == null || !m.torsoOn || !Emotes.isActive(p.getUniqueID())) {
            if (under) { underWings(p, amount, pt, scale); return; }
            super.doRenderLayer(p, limb, amount, pt, age, headYaw, headPitch, scale);
            return;
        }
        if (!p.hasPlayerInfo() || p.isInvisible() || !p.isWearing(EnumPlayerModelParts.CAPE) || p.getLocationCape() == null) return;
        boolean mine = p == Minecraft.getMinecraft().thePlayer;
        if (all.size() > 100) all.clear();
        Cloth c = all.get(p.getUniqueID());
        if (c == null) all.put(p.getUniqueID(), c = new Cloth());
        float[] b = Emotes.bodyNow(p.getUniqueID(), mine);
        if (b == null) b = new float[6];
        float[] body = mul(mul(rx(-b[3]), ry(-b[4])), rz(b[5])), up = mul(mul(rz(m.troll), ry(m.tyaw)), rx(m.tpitch)), w = mul(body, up);
        move(c, w, world(body, up, m, b, 0f, 0f, 2f), Emotes.time(p.getUniqueID()), under);

        // how it is shown: the same, but it lies down on the floor instead of going through it
        float[][] at = new float[N + 1][3];
        at[0][2] = 2f;
        for (int i = 0; i < N; i++) {
            float best = c.a[i], low = 1e9f;
            for (int d = 0; d <= 180; d += 6) {
                boolean fits = false;
                for (int s = -1; s <= 1 && !fits; s += 2) {
                    float a = c.a[i] + s * d;
                    if (a < 0f || a > 178f) continue;
                    step(at[i], at[i + 1], a, c.side * (i + 1) / N);
                    float y = world(body, up, m, b, at[i + 1][0], at[i + 1][1], at[i + 1][2])[1];
                    if (y < low - 0.05f) { low = y; best = a; }
                    if (y <= -0.6f) { best = a; fits = true; }
                }
                if (fits) break;
            }
            c.shown[i] += (best - c.shown[i]) * 0.5f;
            step(at[i], at[i + 1], c.shown[i], c.side * (i + 1) / N);
        }

        GlStateManager.color(1f, 1f, 1f, 1f);
        r.bindTexture(p.getLocationCape());
        GlStateManager.pushMatrix();
        m.upperBodyTransform(scale);
        draw(at, c.shown, scale);
        GlStateManager.popMatrix();
        if (under) Wings.overCape((c.shown[0] + c.shown[1]) / 2f, 0f, 2f);
    }

    /** The cape while you wear wings: the same as Minecraft's, but it stays close to your back, so the wings are on top of it. */
    private void underWings(AbstractClientPlayer p, float amount, float pt, float scale) {
        if (!p.hasPlayerInfo() || p.isInvisible() || !p.isWearing(EnumPlayerModelParts.CAPE) || p.getLocationCape() == null) return;
        double dx = p.prevChasingPosX + (p.chasingPosX - p.prevChasingPosX) * pt - (p.prevPosX + (p.posX - p.prevPosX) * pt);
        double dy = p.prevChasingPosY + (p.chasingPosY - p.prevChasingPosY) * pt - (p.prevPosY + (p.posY - p.prevPosY) * pt);
        double dz = p.prevChasingPosZ + (p.chasingPosZ - p.prevChasingPosZ) * pt - (p.prevPosZ + (p.posZ - p.prevPosZ) * pt);
        double yaw = Math.toRadians(p.prevRenderYawOffset + (p.renderYawOffset - p.prevRenderYawOffset) * pt);
        float lift = clamp((float) dy * 10f, -6f, 32f), back = Math.max(0f, (float) (dx * Math.sin(yaw) - dz * Math.cos(yaw)) * 100f);
        boolean sneak = p.isSneaking();
        float a = Wings.hang(6f + back / 2f + lift, amount) + (sneak ? 25f : 0f), y = sneak ? 2.27f : 0f, z = sneak ? 1.72f : 2f;
        GlStateManager.color(1f, 1f, 1f, 1f);
        r.bindTexture(p.getLocationCape());
        GlStateManager.pushMatrix();
        GlStateManager.translate(0f, y * 0.0625f, z * 0.0625f);
        GlStateManager.rotate(a, 1f, 0f, 0f);
        GlStateManager.rotate(180f, 0f, 1f, 0f);
        r.getMainModel().renderCape(scale);
        GlStateManager.popMatrix();
        Wings.overCape(a, y, z);
    }

    /** Swings the cape: it wants to hang down, stays behind when you move and opens up when you spin. */
    private static void move(Cloth c, float[] w, float[] neck, float t, boolean under) {
        float dt = t - c.t;
        boolean fresh = c.t < 0f || dt < 0f || dt > 0.5f;
        float gx = w[3], gy = w[4], gz = w[5];                                     // which way is down, seen from your back
        float want = (float) Math.toDegrees(Math.atan2(gz, gy));
        want = want < -110f ? 168f : Math.max(5f, Math.min(168f, want));
        float side = (float) Math.toDegrees(Math.atan2(gx, 0.45f + Math.abs(gy))) * 0.7f, flare = 0f;
        if (!fresh && dt > 1e-4f) {
            float vx = (neck[0] - c.neck[0]) / dt, vy = (neck[1] - c.neck[1]) / dt, vz = (neck[2] - c.neck[2]) / dt;
            float lx = w[0] * vx + w[3] * vy + w[6] * vz, ly = w[1] * vx + w[4] * vy + w[7] * vz, lz = w[2] * vx + w[5] * vy + w[8] * vz;
            float turn = 0f;
            for (int k = 0; k < 3; k++) turn += c.m[k * 3] * w[k * 3 + 2] - c.m[k * 3 + 2] * w[k * 3];
            flare = clamp(-lz * 0.55f + Math.max(0f, ly) * 0.45f, -20f, 55f) + Math.min(60f, Math.abs(turn) / 2f / dt * 4.5f);
            side += clamp(-lx * 0.6f, -30f, 30f);
        }
        want = clamp(want + flare, 3f, 172f);
        if (under) { want = Wings.hang(want, 0f); side = 0f; }                      // your wings hold it down
        c.m = w; c.neck = neck; c.t = t;
        if (fresh) {
            for (int i = 0; i < N; i++) { c.a[i] = c.shown[i] = want; c.va[i] = 0f; }
            c.side = side; c.vside = 0f;
            return;
        }
        for (float left = dt; left > 0f; left -= 0.01f) {
            float s = Math.min(0.01f, left);
            for (int i = 0; i < N; i++) {
                float k = 15f - i * 1.15f, to = clamp(want * (want < 90f ? 0.55f + 0.45f * Math.min(1f, i / 3f) : 1f) + 3.5f * (float) Math.sin(t * 3.4f - i * 0.7f), 2f, 175f);
                if (i > 0) to += (c.a[i - 1] - c.a[i]) * 0.35f;                     // each piece also pulls on the next one
                c.va[i] += ((to - c.a[i]) * k * k - c.va[i] * 1.25f * k) * s;
                c.a[i] = clamp(c.a[i] + c.va[i] * s, 0f, 178f);
            }
            c.vside += ((clamp(side, -40f, 40f) - c.side) * 100f - c.vside * 12f) * s;
            c.side += c.vside * s;
        }
    }

    private static void step(float[] from, float[] to, float a, float side) {
        double x = Math.toRadians(a), s = Math.toRadians(side);
        to[0] = from[0] + LEN * (float) Math.sin(s);
        to[1] = from[1] + LEN * (float) (Math.cos(s) * Math.cos(x));
        to[2] = from[2] + LEN * (float) (Math.cos(s) * Math.sin(x));
    }

    private static void draw(float[][] at, float[] a, float scale) {
        float[][][] in = new float[N + 1][2][3], out = new float[N + 1][2][3];         // [0] = your right side, [1] = your left side
        for (int i = 0; i <= N; i++) {
            double x = Math.toRadians(i == 0 ? a[0] : i == N ? a[N - 1] : (a[i - 1] + a[i]) / 2f);
            float ny = -(float) Math.sin(x), nz = (float) Math.cos(x);
            for (int k = 0; k < 2; k++) {
                float px = at[i][0] + (k == 0 ? -5f : 5f);
                in[i][k][0] = out[i][k][0] = px;
                in[i][k][1] = at[i][1]; in[i][k][2] = at[i][2];
                out[i][k][1] = at[i][1] + ny; out[i][k][2] = at[i][2] + nz;
            }
        }
        Tessellator t = Tessellator.getInstance();
        WorldRenderer w = t.getWorldRenderer();
        w.begin(7, DefaultVertexFormats.POSITION_TEX_NORMAL);
        for (int i = 0; i < N; i++) {                                                   // a cape picture is half as high as a skin, so v counts double
            float v0 = 2f * (1f + i * LEN), v1 = 2f * (1f + (i + 1) * LEN);
            BendLimb.face(w, scale, out[i][1], out[i][0], out[i + 1][0], out[i + 1][1], 1f, 11f, v0, v1);
            BendLimb.face(w, scale, in[i][0], in[i][1], in[i + 1][1], in[i + 1][0], 12f, 22f, v0, v1);
            BendLimb.face(w, scale, out[i][0], in[i][0], in[i + 1][0], out[i + 1][0], 11f, 12f, v0, v1);
            BendLimb.face(w, scale, in[i][1], out[i][1], out[i + 1][1], in[i + 1][1], 0f, 1f, v0, v1);
        }
        BendLimb.face(w, scale, out[0][0], out[0][1], in[0][1], in[0][0], 1f, 11f, 0f, 2f);
        BendLimb.face(w, scale, in[N][0], in[N][1], out[N][1], out[N][0], 11f, 21f, 0f, 2f);
        t.draw();
    }

    /** Where a spot on the upper body is in the world, in skin pixels: y counts down and 0 is the floor. */
    private static float[] world(float[] body, float[] up, Emotes.Model m, float[] b, float x, float y, float z) {
        float[] p = on(up, x, y - 12f, z);
        p = on(body, p[0] + m.tx, p[1] + 12f + m.ty - 24f, p[2] + m.tz);
        return new float[]{p[0] - b[0] * 17.07f, p[1] - b[1] * 17.07f, p[2] + b[2] * 17.07f};
    }

    private static float clamp(float v, float lo, float hi) { return Math.max(lo, Math.min(hi, v)); }
    private static float[] on(float[] m, float x, float y, float z) { return new float[]{m[0] * x + m[1] * y + m[2] * z, m[3] * x + m[4] * y + m[5] * z, m[6] * x + m[7] * y + m[8] * z}; }
    private static float[] rx(float a) { float c = (float) Math.cos(a), s = (float) Math.sin(a); return new float[]{1, 0, 0, 0, c, -s, 0, s, c}; }
    private static float[] ry(float a) { float c = (float) Math.cos(a), s = (float) Math.sin(a); return new float[]{c, 0, s, 0, 1, 0, -s, 0, c}; }
    private static float[] rz(float a) { float c = (float) Math.cos(a), s = (float) Math.sin(a); return new float[]{c, -s, 0, s, c, 0, 0, 0, 1}; }
    private static float[] mul(float[] a, float[] b) {
        float[] o = new float[9];
        for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) for (int k = 0; k < 3; k++) o[i * 3 + j] += a[i * 3 + k] * b[k * 3 + j];
        return o;
    }
}
