package com.openclient;

import com.openclient.compat.Old;

/**
 * Custom Sword animations: a 3-hit combo, blocking, block-hitting, several inspects, and smooth blending between them.
 *
 * Every frame the knife has a "pose": where your arm is, where the knife is, and how each knife part is turned
 * (the butterfly's handles). A pose comes either from the knife file (equip, the file's inspect and slash) or from a
 * made-in-code move: a list of key moments, each saying how far to move and turn the whole arm + knife, how far to
 * spin the knife in your fingers, and which butterfly handle position to use. Between key moments it eases smoothly.
 * Switching moves always blends from where the knife is right now, so nothing ever jumps.
 */
final class KnifeAnim {
    private KnifeAnim() {}

    // =================================================================== poses

    static final class Pose {
        float[] root, arm;          // {x, y, z, qx, qy, qz, qw} in front of the camera
        float[][] parts;            // one turn per knife part
    }

    static final class Clip {
        String name;
        String file;                // from the knife file, or null for a made-in-code move
        float from, to;             // file frames to play
        float sec;                  // how long it lasts at speed 1
        float[] c, kp;              // turning point for the whole arm (camera space) and for the knife (knife units)
        float[][] keys;             // u, move xyz, turn xyz, knife turn xyz, knife move xyz, butterfly handle frame
        boolean hit, inspect;
        boolean spline;             // flow through the key moments without stopping at each one
        float[] sa = {0, 0, 1};     // camera-space axis for the extra spin column (key column 14)
    }

    static Clip spline(Clip c, float[] axis) { c.spline = true; c.sa = axis; return c; }

    static Clip file(String name, String file, float from, float to, float sec) {
        Clip c = new Clip();
        c.name = name; c.file = file; c.from = from; c.to = to; c.sec = sec;
        return c;
    }

    static Clip proc(String name, float sec, float[] c0, float[] kp, float[][] keys) {
        Clip c = new Clip();
        c.name = name; c.sec = sec; c.c = c0; c.kp = kp; c.keys = keys;
        return c;
    }

    // the made-in-code moves (tuned with a test renderer; columns as in Clip.keys)
    static final Clip SLASH1 = proc("slash1", 0.45f, new float[]{0.4f, -0.6f, -0.45f}, new float[]{0f, 0f, 0f}, new float[][]{
                {0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f},
                {0.2f, 0.05f, 0.07f, 0f, 10f, -20f, -28f, 0f, 0f, 20f, 0f, 0f, 0f, 0f},
                {0.48f, -0.1f, 0.03f, 0f, 0f, 38f, 12f, 0f, 0f, -20f, 0f, 0f, 0f, 0f},
                {0.72f, -0.06f, 0.02f, 0f, 0f, 24f, 8f, 0f, 0f, -10f, 0f, 0f, 0f, 0f},
                {1f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f}});
    static final Clip SLASH2 = proc("slash2", 0.45f, new float[]{0.4f, -0.6f, -0.45f}, new float[]{0f, 0f, 0f}, new float[][]{
                {0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f},
                {0.18f, -0.06f, 0.03f, 0f, 0f, 30f, 20f, 0f, 0f, -25f, 0f, 0f, 0f, 0f},
                {0.48f, 0.1f, -0.02f, 0f, 0f, -45f, -25f, 0f, 0f, 15f, 0f, 0f, 0f, 0f},
                {0.72f, 0.06f, 0f, 0f, 0f, -25f, -12f, 0f, 0f, 8f, 0f, 0f, 0f, 0f},
                {1f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f}});
    static final Clip STAB = proc("stab", 0.5f, new float[]{0.65f, -0.95f, -0.15f}, new float[]{0f, 0f, 0f}, new float[][]{
                {0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f},
                {0.22f, 0f, -0.02f, 0.08f, 0f, 5f, 0f, -120f, 0f, 120f, 0f, 0f, 0f, 0f},
                {0.45f, -0.06f, 0.04f, -0.2f, 0f, -12f, 0f, -130f, 0f, 130f, 0f, 0f, 0f, 0f},
                {0.62f, -0.05f, 0.03f, -0.17f, 0f, -10f, 0f, -130f, 0f, 130f, 0f, 0f, 0f, 0f},
                {0.85f, 0f, 0f, 0f, 0f, 0f, 0f, -40f, 0f, 40f, 0f, 0f, 0f, 0f},
                {1f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f}});
    // block: the blade lies flat across the screen like a Minecraft sword block (flat side facing you)
    static final Clip BLOCK = proc("block", 1f, new float[]{0.27f, -0.23f, -0.87f}, new float[]{0f, 0f, 0f}, new float[][]{
                {0f, -0.12f, 0.1f, 0.08f, 0f, 0f, 0f, 0f, -35f, -5f, 0f, 0f, 0f, 0f}});
    static final Clip BLOCKHIT = proc("blockhit", 0.32f, new float[]{0.27f, -0.23f, -0.87f}, new float[]{0f, 0f, 0f}, new float[][]{
                {0f, -0.12f, 0.1f, 0.08f, 0f, 0f, 0f, 0f, -35f, -5f, 0f, 0f, 0f, 0f},
                {0.3f, -0.1f, 0.03f, 0.05f, 18f, 0f, 0f, 0f, -35f, -5f, 0f, 0f, 0f, 0f},
                {1f, -0.12f, 0.1f, 0.08f, 0f, 0f, 0f, 0f, -35f, -5f, 0f, 0f, 0f, 0f}});


    private static Clip hit(Clip c) { c.hit = true; return c; }
    private static Clip insp(Clip c) { c.inspect = true; return c; }

    private static final java.util.Map<String, Clip[]> HITS = new java.util.HashMap<String, Clip[]>(), INSPECTS = new java.util.HashMap<String, Clip[]>();
    private static final java.util.Map<String, Clip> EQUIP = new java.util.HashMap<String, Clip>();
    static {
        for (String id : Knives.KNIVES) {
            // made-in-code hits that stay on screen (the file's own slash swings down out of view)
            HITS.put(id, new Clip[]{hit(SLASH1), hit(SLASH2), hit(STAB)});
            EQUIP.put(id, file("equip", "equip", 0f, -1f, -1f));
        }
        // the Butterfly: only its own inspect from the file
        INSPECTS.put("butterfly", new Clip[]{insp(file("inspect", "inspect", 0f, -1f, -1f))});
        // the Bayonet: only its own inspect from the file
        INSPECTS.put("bayonet", new Clip[]{insp(file("inspect", "inspect", 0f, -1f, -1f))});
        hit(BLOCKHIT);
    }

    static Clip[] hits(Knives.Knife k) { return HITS.get(k.id); }
    static Clip[] inspects(Knives.Knife k) { return INSPECTS.get(k.id); }
    static Clip equip(Knives.Knife k) { return EQUIP.get(k.id); }

    /** How long a clip lasts at speed 1, in seconds. */
    static float seconds(Knives.Knife k, Clip c) {
        if (c.file == null || c.sec > 0) return c.sec;
        return Math.max(1, k.frames(c.file) - 1) / 30f;
    }

    // ----- maths

    static float[] qmul(float[] a, float[] b) {
        return new float[]{
                a[3] * b[0] + a[0] * b[3] + a[1] * b[2] - a[2] * b[1],
                a[3] * b[1] - a[0] * b[2] + a[1] * b[3] + a[2] * b[0],
                a[3] * b[2] + a[0] * b[1] - a[1] * b[0] + a[2] * b[3],
                a[3] * b[3] - a[0] * b[0] - a[1] * b[1] - a[2] * b[2]};
    }

    static float[] qaxis(float x, float y, float z, float deg) {
        double h = Math.toRadians(deg) / 2;
        float s = (float) Math.sin(h);
        return new float[]{x * s, y * s, z * s, (float) Math.cos(h)};
    }

    /** Turn x, then y, then z degrees (applied to a point as Rx * Ry * Rz). */
    static float[] qeuler(float rx, float ry, float rz) {
        return qmul(qmul(qaxis(1, 0, 0, rx), qaxis(0, 1, 0, ry)), qaxis(0, 0, 1, rz));
    }

    static float[] rot(float[] q, float x, float y, float z) {
        float qx = q[0], qy = q[1], qz = q[2], qw = q[3];
        return new float[]{
                (1 - 2 * (qy * qy + qz * qz)) * x + 2 * (qx * qy - qz * qw) * y + 2 * (qx * qz + qy * qw) * z,
                2 * (qx * qy + qz * qw) * x + (1 - 2 * (qx * qx + qz * qz)) * y + 2 * (qy * qz - qx * qw) * z,
                2 * (qx * qz - qy * qw) * x + 2 * (qy * qz + qx * qw) * y + (1 - 2 * (qx * qx + qy * qy)) * z};
    }

    /** A then B (B measured inside A). */
    static float[] comp(float[] a, float[] b) {
        float[] p = rot(new float[]{a[3], a[4], a[5], a[6]}, b[0], b[1], b[2]);
        float[] q = qmul(new float[]{a[3], a[4], a[5], a[6]}, new float[]{b[3], b[4], b[5], b[6]});
        return new float[]{a[0] + p[0], a[1] + p[1], a[2] + p[2], q[0], q[1], q[2], q[3]};
    }

    /** Turn by q around point c, then move by (ox, oy, oz). */
    static float[] about(float[] c, float[] q, float ox, float oy, float oz) {
        float[] r = rot(q, c[0], c[1], c[2]);
        return new float[]{c[0] - r[0] + ox, c[1] - r[1] + oy, c[2] - r[2] + oz, q[0], q[1], q[2], q[3]};
    }

    static float[] nl(float[] a, float[] b, float w) {
        float[] o = new float[7];
        for (int i = 0; i < 3; i++) o[i] = a[i] + (b[i] - a[i]) * w;
        float d = a[3] * b[3] + a[4] * b[4] + a[5] * b[5] + a[6] * b[6], s = d < 0 ? -1f : 1f, len = 0f;
        for (int i = 3; i < 7; i++) { o[i] = a[i] + (b[i] * s - a[i]) * w; len += o[i] * o[i]; }
        len = (float) Math.sqrt(len);
        if (len > 1e-6f) for (int i = 3; i < 7; i++) o[i] /= len;
        return o;
    }

    static float smooth(float t) { t = Math.max(0f, Math.min(1f, t)); return t * t * (3 - 2 * t); }

    /** Catmull-Rom through the key rows: smooth speed, no stop at each key (ends clamped). */
    private static float[] keysAtSpline(float[][] keys, float u) {
        int n = keys.length;
        if (u <= keys[0][0]) return keys[0];
        if (u >= keys[n - 1][0]) return keys[n - 1];
        for (int i = 0; i < n - 1; i++) {
            if (u <= keys[i + 1][0]) {
                float[] p0 = keys[Math.max(0, i - 1)], p1 = keys[i], p2 = keys[i + 1], p3 = keys[Math.min(n - 1, i + 2)];
                float d1 = p2[0] - p1[0], t = (u - p1[0]) / Math.max(1e-6f, d1);
                float t2 = t * t, t3 = t2 * t;
                float h1 = 2 * t3 - 3 * t2 + 1, h2 = t3 - 2 * t2 + t, h3 = -2 * t3 + 3 * t2, h4 = t3 - t2;
                float[] o = new float[p1.length];
                o[0] = u;
                for (int c = 1; c < p1.length; c++) {
                    float m1 = i > 0 ? (p2[c] - p0[c]) / Math.max(1e-6f, p2[0] - p0[0]) * d1 : 0f;
                    float m2 = i + 2 < n ? (p3[c] - p1[c]) / Math.max(1e-6f, p3[0] - p1[0]) * d1 : 0f;
                    o[c] = h1 * p1[c] + h2 * m1 + h3 * p2[c] + h4 * m2;
                }
                return o;
            }
        }
        return keys[n - 1];
    }

    private static float[] keysAt(float[][] keys, float u) {
        if (u <= keys[0][0]) return keys[0];
        for (int i = 0; i < keys.length - 1; i++) {
            float[] a = keys[i], b = keys[i + 1];
            if (u <= b[0]) {
                float t = smooth((u - a[0]) / Math.max(1e-6f, b[0] - a[0]));
                float[] o = new float[a.length];
                for (int c = 0; c < a.length; c++) o[c] = a[c] + (b[c] - a[c]) * t;
                return o;
            }
        }
        return keys[keys.length - 1];
    }

    private static final float[] ID = {0, 0, 0, 0, 0, 0, 1};

    static Pose filePose(Knives.Knife k, String file, float f) {
        Pose p = new Pose();
        p.root = Knives.at(k.root.get(file), f).clone();
        p.arm = Knives.at(k.arm.get(file), f).clone();
        float[] fit = Knives.at(k.armFit.get(file), f * 2f);      // small fixes so the hand stays on the handle
        p.arm[0] += fit[0]; p.arm[1] += fit[1]; p.arm[2] += fit[2];
        p.parts = new float[k.parts.length][];
        for (int i = 0; i < k.parts.length; i++) {
            float[][] tr = k.parts[i].anim.get(file);
            p.parts[i] = tr == null ? ID : Knives.at(tr, f);
        }
        return p;
    }

    static Pose idle(Knives.Knife k) { return filePose(k, "idle", 0f); }

    /** The pose of a clip at u (0 = start, 1 = end). */
    static Pose pose(Knives.Knife k, Clip c, float u) {
        u = Math.max(0f, Math.min(1f, u));
        if (c.file != null) {
            if (!k.root.containsKey(c.file)) return idle(k);
            float to = c.to < 0 ? k.frames(c.file) - 1 : c.to;
            return filePose(k, c.file, c.from + (to - c.from) * u);
        }
        Pose b = idle(k);
        float[] v = c.spline ? keysAtSpline(c.keys, u) : keysAt(c.keys, u);
        float[] m = about(c.c, qeuler(v[4], v[5], v[6]), v[1], v[2], v[3]);
        float s = k.scale * (Registry.customSword == null ? 1f : Registry.customSword.getF("size"));
        float[] kp = about(new float[]{c.kp[0] * s, c.kp[1] * s, c.kp[2] * s}, qeuler(v[7], v[8], v[9]), 0, 0, 0);
        Pose p = new Pose();
        p.root = comp(m, comp(b.root, kp));
        p.root[0] += v[10]; p.root[1] += v[11]; p.root[2] += v[12];
        if (v.length > 14 && Math.abs(v[14]) > 1e-6f) {
            // spin in a camera-space plane around the knife's turning point (keeps the spin facing you)
            float[] off = rot(new float[]{p.root[3], p.root[4], p.root[5], p.root[6]}, c.kp[0] * s, c.kp[1] * s, c.kp[2] * s);
            float[] piv = {p.root[0] + off[0], p.root[1] + off[1], p.root[2] + off[2]};
            float l = (float) Math.sqrt(c.sa[0] * c.sa[0] + c.sa[1] * c.sa[1] + c.sa[2] * c.sa[2]);
            p.root = comp(about(piv, qaxis(c.sa[0] / l, c.sa[1] / l, c.sa[2] / l, v[14]), 0, 0, 0), p.root);
        }
        p.arm = comp(m, b.arm);
        p.parts = new float[k.parts.length][];
        for (int i = 0; i < k.parts.length; i++) {
            float[][] tr = k.parts[i].anim.get("inspect");          // the butterfly's handle flips, from its inspect
            p.parts[i] = tr == null ? ID : Knives.at(tr, Math.max(0f, v[13]));
        }
        return p;
    }

    static Pose blend(Pose a, Pose b, float w) {
        if (w <= 0f) return a;
        if (w >= 1f) return b;
        Pose p = new Pose();
        p.root = nl(a.root, b.root, w);
        p.arm = nl(a.arm, b.arm, w);
        p.parts = new float[a.parts.length][];
        for (int i = 0; i < a.parts.length; i++) p.parts[i] = nl(a.parts[i], b.parts[i], w);
        return p;
    }

    // =================================================================== what the knife is doing

    /** One knife "player": the game has one, the preview screen has its own. */
    static final class Player {
        private static final float BLEND = 0.09f;        // seconds to blend into a new move
        private static final float NEXT_AT = 0.62f;      // a waiting hit starts when the current one is this far
        private static final long COMBO_RESET = 700L;    // stop clicking this long and the combo starts over at hit 1

        private Clip cur;
        private long start;
        private float speed = 1f, curSec = 1f;
        private Pose from, last;
        private long fromT;
        private boolean queued;
        private int combo = -1, inspectN = 0;
        private long lastHitEnd = 0L;
        private Clip blockAct;
        private long blockStart;
        private float blockW = 0f;
        private long lastFrame = 0L;
        private final long[] clicks = new long[40];
        private int ci = 0;
        private String knifeId = "";

        Clip current() { return cur; }
        boolean busy() { return cur != null || blockAct != null; }

        private float userSpeed() { return Registry.customSword == null ? 1f : Registry.customSword.getF("speed"); }

        private float u(long now) { return cur == null ? 0f : (now - start) / 1000f * speed / curSec; }

        private void start(Knives.Knife k, Clip c, float spd, long now) {
            knifeId = k.id;
            from = last != null ? last : idle(k);
            fromT = now;
            cur = c;
            start = now;
            speed = spd;
            curSec = Math.max(0.05f, seconds(k, c));
        }

        void equip(Knives.Knife k) {
            long now = now();
            queued = false;
            combo = -1;
            start(k, KnifeAnim.equip(k), userSpeed(), now);
        }

        void inspect(Knives.Knife k) {
            if (cur != null && (cur.hit || "equip".equals(cur.name))) return;   // only when not busy hitting or pulling out
            Clip[] list = inspects(k);
            start(k, list[inspectN++ % list.length], userSpeed(), now());
        }

        /** How fast you click right now: faster clicks = a bit faster combo, but never crazy. */
        private float clickSpeed(long now) {
            int n = 0;
            for (long t : clicks) if (now - t < 1000L) n++;
            return Math.max(0.9f, Math.min(1.45f, 0.85f + 0.06f * n));
        }

        void click(Knives.Knife k, boolean blocking) {
            long now = now();
            clicks[ci++ % clicks.length] = now;
            if (blocking) {
                // block-hitting: a quick chop from the guard; a new one only once the last one is mostly done
                if (blockAct == null || (now - blockStart) / 1000f * userSpeed() / BLOCKHIT.sec > 0.6f) {
                    blockAct = BLOCKHIT;
                    blockStart = now;
                }
                return;
            }
            if (cur != null && cur.hit && u(now) < NEXT_AT) { queued = true; return; }   // wait our turn: no spam
            nextHit(k, now);
        }

        private void nextHit(Knives.Knife k, long now) {
            Clip[] list = hits(k);
            boolean chaining = (cur != null && cur.hit) || now - lastHitEnd < COMBO_RESET;
            combo = chaining && combo >= 0 ? (combo + 1) % list.length : 0;
            queued = false;
            start(k, list[combo], clickSpeed(now) * userSpeed(), now);
        }

        /** The pose to draw right now. blocking: true while you hold block. */
        Pose frame(Knives.Knife k, boolean blocking) {
            long now = now();
            if (!k.id.equals(knifeId)) { knifeId = k.id; cur = null; from = null; last = null; queued = false; combo = -1; }
            float dt = lastFrame == 0L ? 0f : Math.min(0.1f, (now - lastFrame) / 1000f);
            lastFrame = now;
            blockW += (blocking ? 1f : -1f) * dt / 0.12f;
            blockW = Math.max(0f, Math.min(1f, blockW));
            if (blocking && cur != null && cur.inspect) cur = null;          // blocking stops an inspect

            if (cur != null && cur.hit && queued && u(now) >= NEXT_AT) nextHit(k, now);
            if (cur != null && u(now) >= 1f) {
                if (cur.hit) lastHitEnd = now;
                if (last != null) { from = last; fromT = now; }
                cur = null;
            }
            Pose p = cur == null ? idle(k) : pose(k, cur, u(now));
            if (from != null) {
                float w = (now - fromT) / 1000f / BLEND;
                if (w < 1f) p = blend(from, p, smooth(w));
                else from = null;
            }
            last = p;

            if (blockW > 0f || blockAct != null) {
                Pose b;
                if (blockAct != null) {
                    float ub = (now - blockStart) / 1000f * userSpeed() / blockAct.sec;
                    if (ub >= 1f) { blockAct = null; b = pose(k, BLOCK, 0f); }
                    else b = pose(k, blockAct, ub);
                } else b = pose(k, BLOCK, 0f);
                p = blend(p, b, smooth(blockW));
            }
            return p;
        }
    }

    static final Player GAME = new Player();

    /** The clock (a test can set fakeNow to step through time). */
    static long fakeNow = -1L;
    static long now() { return fakeNow >= 0L ? fakeNow : System.currentTimeMillis(); }
}
