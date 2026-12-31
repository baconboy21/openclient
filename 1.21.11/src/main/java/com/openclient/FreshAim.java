package com.openclient;

import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL15C;
import org.lwjgl.opengl.GL32C;
import org.lwjgl.opengl.GL33C;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.util.Arrays;
import java.util.Locale;

/**
 * Fresh Aim: less time between moving your mouse and seeing it.
 * 1. The graphics card can have finished "orders" for pictures waiting in line. Every picture in that line shows an old aim.
 *    We put a marker behind each frame and wait for it before the next frame looks at your mouse, so the line stays empty.
 * 2. Minecraft asks Windows for the mouse right after a frame is shown, and then it may wait (your FPS limit) and run the game ticks.
 *    We ask Windows again right before the camera turns.
 * It only changes WHEN the mouse is read. Every movement is still counted once, by Minecraft itself, and nothing is added or smoothed.
 *
 * The hooks are in FrameMixin (frame start, frame shown) and MouseTurnMixin (right before the camera turns).
 *
 * Measuring (for tests, -Dopenclient.freshaim.measure=PATH): the graphics card's own clock is read when the mouse was last read,
 * and again when the frame that uses it is finished. It switches Off / None / One every few seconds and writes the averages.
 */
public final class FreshAim {
    private FreshAim() {}

    private static final int MOST = 3;
    private static final long[] line = new long[MOST];
    private static int waiting = 0, can = -1;          // can: -1 = not looked yet, 0 = no markers here, 1 = yes

    static Module build() {
        Module m = new Module("freshaim", "Fresh Aim", "Misc", false)
                .cycle("line", "Pictures allowed to wait in line", new String[]{"None (least lag)", "One (more FPS)"}, 0);
        m.note = "Your aim shows up on your screen a tiny bit sooner. It reads your mouse at the last moment before a frame is drawn, and it stops finished frames from waiting in line at your graphics card. "
                + "It never moves your aim, smooths it or changes your sensitivity. It helps most when your graphics card is the slow part or when you use an FPS limit. If your FPS is already very high, or with VSync, you may not feel a difference. It can cost some FPS.";
        return m;
    }

    /** -1 = what the switch says, 0 = off, 1 = None, 2 = One (only the measuring test sets this). */
    private static int force = -1;

    private static boolean on() {
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.level == null || mc.screen != null) return false;
        if (force >= 0) return force > 0;
        return Registry.freshAim != null && Registry.freshAim.isOn();
    }

    private static int keep() {
        if (force >= 0) return force == 2 ? 1 : 0;
        return Registry.freshAim != null && Registry.freshAim.getI("line") == 1 ? 1 : 0;
    }

    private static boolean ready() {
        if (can < 0) {
            try { can = GL.getCapabilities().OpenGL32 ? 1 : 0; } catch (Throwable t) { can = 0; }
        }
        return can > 0;
    }

    /** The picture is drawn and about to be shown: put a marker behind it. */
    static int hooksDrawn = 0, hooksPolled = 0, hooksTurn = 0, fences = 0, waits = 0;

    public static void frameDrawn() {
        hooksDrawn++;
        Measure.frameDrawn();
        try {
            if (!on() || !ready()) return;
            if (waiting == MOST) drop();
            long s = GL32C.glFenceSync(GL32C.GL_SYNC_GPU_COMMANDS_COMPLETE, 0);
            if (s != 0L) { line[waiting++] = s; fences++; }
        } catch (Throwable t) { can = 0; waiting = 0; }
    }

    /** Minecraft just asked Windows for new input (after the picture was shown). */
    public static void polled() { hooksPolled++; Measure.polled(); }

    /** The camera is about to turn from your mouse: wait for the pictures before, then read the mouse again. */
    public static void beforeTurn() {
        hooksTurn++;
        Measure.tick();
        try {
            if (!on()) { while (waiting > 0) drop(); Measure.read(); return; }
            int keep = keep();
            while (waiting > keep) {
                GL32C.glClientWaitSync(line[0], GL32C.GL_SYNC_FLUSH_COMMANDS_BIT, 50_000_000L);      // never longer than 0.05 seconds
                waits++;
                drop();
            }
            GLFW.glfwPollEvents();                         // Minecraft counts the moves itself, right here, like it always does
            Measure.polled();
        } catch (Throwable t) { can = 0; waiting = 0; }
        Measure.read();
    }

    private static void drop() {
        long s = line[0];
        for (int i = 1; i < waiting; i++) line[i - 1] = line[i];
        line[--waiting] = 0L;
        GL32C.glDeleteSync(s);
    }

    // =================================================================== measuring (tests only)

    static final class Measure {
        private static final String OUT = System.getProperty("openclient.freshaim.measure", "");
        private static final int PHASE = intProp("openclient.freshaim.measure.phase", 10), WARM = intProp("openclient.freshaim.measure.warmup", 20);
        private static final String[] NAMES = {"off", "none", "one"};
        private static long lastPollGpu = 0L, readGpu = 0L, since = 0L, phaseStart = 0L, lastNs = 0L;
        private static int phase = 0;
        private static final int Q = 8;
        private static final int[] qid = new int[Q];
        private static final long[] qRead = new long[Q];
        private static final int[] qMode = new int[Q];
        private static int qHead = 0, qCount = 0;
        private static final double[] sum = new double[3], frameSum = new double[3];
        private static final int[] n = new int[3], frames = new int[3];
        private static final float[][] all = new float[3][1 << 16];
        private static boolean gone = false;

        private static int intProp(String k, int d) {
            try { return Integer.parseInt(System.getProperty(k, "" + d).trim()); } catch (Throwable t) { return d; }
        }

        static boolean active() { return OUT.length() > 0 && !gone; }

        /** Starts counting again (the tester calls this between its tests). */
        static void reset() {
            since = 0L; phase = 0; lastNs = 0L; readGpu = 0L; lastPollGpu = 0L; force = -1;
            for (int m = 0; m < 3; m++) { sum[m] = 0; frameSum[m] = 0; n[m] = 0; frames[m] = 0; }
        }

        private static long gpuNow() { return GL32C.glGetInteger64(GL33C.GL_TIMESTAMP); }

        static void polled() {
            if (!active() || since == 0L) return;
            try { lastPollGpu = gpuNow(); } catch (Throwable t) { gone = true; }
        }

        static void read() { if (active()) readGpu = lastPollGpu; }

        /** Before the camera turns: start or switch the test phase, and collect finished results. */
        static void tick() {
            if (!active()) return;
            net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
            long now = System.currentTimeMillis();
            if (mc.level == null || mc.player == null) { since = 0L; force = -1; return; }
            if (since == 0L) { since = now; force = 0; phaseStart = now + WARM * 1000L; return; }
            if (now < phaseStart) return;
            if (now - phaseStart >= PHASE * 1000L) {
                phase++;
                phaseStart = now;
                force = phase % 3;
                if (phase % 3 == 0) write();
            }
            long ns = System.nanoTime();
            if (lastNs != 0L) { frameSum[force] += (ns - lastNs) / 1e6; frames[force]++; }
            lastNs = ns;
            collect();
        }

        static void frameDrawn() {
            if (!active() || since == 0L || readGpu == 0L || System.currentTimeMillis() < phaseStart) return;
            try {
                if (qid[0] == 0) GL15C.glGenQueries(qid);
                if (qCount == Q) collect(true);
                int slot = (qHead + qCount) % Q;
                GL33C.glQueryCounter(qid[slot], GL33C.GL_TIMESTAMP);
                qRead[slot] = readGpu;
                qMode[slot] = force;
                qCount++;
            } catch (Throwable t) { gone = true; }
        }

        private static void collect() { collect(false); }

        private static void collect(boolean must) {
            while (qCount > 0) {
                int id = qid[qHead];
                if (!must && GL15C.glGetQueryObjecti(id, GL15C.GL_QUERY_RESULT_AVAILABLE) == 0) return;
                long done = GL33C.glGetQueryObjecti64(id, GL15C.GL_QUERY_RESULT);
                double ms = (done - qRead[qHead]) / 1e6;
                int m = qMode[qHead];
                if (ms > 0 && ms < 1000) {
                    sum[m] += ms;
                    if (n[m] < all[m].length) all[m][n[m]] = (float) ms;
                    n[m]++;
                }
                qHead = (qHead + 1) % Q;
                qCount--;
                must = false;
            }
        }

        private static void write() {
            StringBuilder b = new StringBuilder();
            for (int m = 0; m < 3; m++) {
                float[] s = Arrays.copyOf(all[m], Math.min(n[m], all[m].length));
                Arrays.sort(s);
                double med = s.length == 0 ? 0 : s[s.length / 2], p95 = s.length == 0 ? 0 : s[Math.min(s.length - 1, (int) (s.length * 0.95))];
                b.append(String.format(Locale.US, "%s_latency_avg_ms=%.2f\n%s_latency_median_ms=%.2f\n%s_latency_p95_ms=%.2f\n%s_samples=%d\n%s_fps=%.1f\n",
                        NAMES[m], n[m] == 0 ? 0 : sum[m] / n[m], NAMES[m], med, NAMES[m], p95, NAMES[m], n[m], NAMES[m], frames[m] == 0 ? 0 : 1000.0 * frames[m] / Math.max(1e-3, frameSum[m])));
            }
            b.append("rounds=").append(phase / 3).append('\n');
            b.append("hooks: drawn=").append(hooksDrawn).append(" polled=").append(hooksPolled).append(" turn=").append(hooksTurn).append(" fences=").append(fences).append(" waits=").append(waits).append('\n');
            try {
                File f = new File(OUT);
                if (f.getParentFile() != null) f.getParentFile().mkdirs();
                try (Writer w = new OutputStreamWriter(new FileOutputStream(f), "UTF-8")) { w.write(b.toString()); }
            } catch (Throwable t) {
                System.out.println("[OpenClient] Fresh Aim measure: " + t);
            }
        }
    }
}
