package com.openclient;

import net.minecraft.client.Minecraft;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayDeque;
import java.util.Queue;
import java.util.concurrent.FutureTask;

/**
 * Keeps the loading screen moving. When you join, the server sends a lot of map at once and Minecraft works through all of it
 * before it draws the next picture, so everything stands still. While a loading screen is up, this does a little of that work
 * per picture instead. The order stays the same and nothing is left out.
 * It also writes in the log how long the picture stood still, and what the game was doing.
 */
final class Smooth {
    private Smooth() {}

    private static volatile long seen = 0L;                  // the last time a loading screen was drawn (nanoseconds)
    private static volatile Thread game;
    private static volatile boolean watching = false;
    private static long began = 0L;
    private static Queue<FutureTask<?>> old;
    private static boolean tried = false;

    /** A loading screen was just drawn. */
    static void drawn() {
        long now = System.nanoTime();
        if (seen == 0L || now - seen > 3000000000L) began = now;
        seen = now;
        if (!watching) watch();
    }

    /** True while a loading screen is up, and for a moment after it. */
    static boolean busy() { return seen != 0L && System.nanoTime() - seen < 1500000000L; }

    /** Every tick: swaps Minecraft's list of waiting work for ours (once). */
    @SuppressWarnings("unchecked")
    static void install(Minecraft mc) {
        if (old != null) {                                    // something was still added to the old list while we swapped
            synchronized (old) { while (!old.isEmpty()) { FutureTask<?> f = old.poll(); mc.addScheduledTask(f); } }
        }
        if (tried) return;
        tried = true;
        game = Thread.currentThread();
        try {
            Field q = null;
            for (Field f : Minecraft.class.getDeclaredFields()) {
                if (f.getType() != Queue.class || Modifier.isStatic(f.getModifiers())) continue;
                if (q != null) { q = null; break; }           // more than one: do not guess
                q = f;
            }
            if (q == null) { System.out.println("[OpenClient] smooth loading: not available"); return; }
            q.setAccessible(true);
            Queue<FutureTask<?>> was = (Queue<FutureTask<?>>) q.get(mc);
            if (was == null || was.getClass() != ArrayDeque.class) { System.out.println("[OpenClient] smooth loading: another mod uses the list, left as is"); return; }
            Tasks mine = new Tasks();
            synchronized (was) {
                mine.addAll(was);
                was.clear();
                q.set(mc, mine);
            }
            old = was;
            System.out.println("[OpenClient] smooth loading is on");
        } catch (Throwable t) {
            System.out.println("[OpenClient] smooth loading: " + t);
        }
    }

    /** Minecraft asks "is it empty?" before every piece of work. We say yes when this picture has had enough. */
    static final class Tasks extends ArrayDeque<FutureTask<?>> {
        private long from = 0L;

        @Override
        public boolean isEmpty() {
            if (super.isEmpty()) { from = 0L; return true; }
            if (Thread.currentThread() != game || !busy()) { from = 0L; return false; }
            long now = System.nanoTime();
            if (from == 0L) { from = now; return false; }      // always at least one piece per picture
            long most = now - began > 5000000000L ? 40000000L : 7000000L;     // a very slow join: hurry up
            if (now - from < most) return false;
            from = 0L;
            return true;
        }
    }

    /** Looks from the side, a few times a second and only while loading, if the picture stands still. */
    private static synchronized void watch() {
        if (watching) return;
        watching = true;
        Thread t = new Thread("OpenClient loading watch") {
            @Override
            public void run() {
                long start = System.nanoTime(), worst = 0L, last = seen;
                int notes = 0;
                StackTraceElement[] at = null;
                try {
                    while (true) {
                        Thread.sleep(15L);
                        long s = seen, now = System.nanoTime();
                        if (s != last) {
                            long gap = s - last;
                            if (gap < 1500000000L || at != null) worst = Math.max(worst, gap);
                            if (at != null && notes < 6) { notes++; note(gap, at); }
                            last = s;
                            at = null;
                        } else if (at == null && now - s > 90000000L && now - s < 400000000L && game != null) at = game.getStackTrace();
                        if (now - s > 3000000000L) break;
                    }
                    System.out.println("[OpenClient] loading took " + (last - start) / 1000000L + " ms, longest freeze " + worst / 1000000L + " ms");
                } catch (Throwable ignored) {
                } finally { watching = false; }
            }
        };
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        t.start();
    }

    private static void note(long gap, StackTraceElement[] at) {
        StringBuilder b = new StringBuilder("[OpenClient] loading froze for " + gap / 1000000L + " ms in:");
        int n = 0;
        for (StackTraceElement e : at) {
            if (e.getClassName().startsWith("java.lang.reflect") || e.getClassName().startsWith("sun.")) continue;
            if (n++ >= 14) break;
            String c = e.getClassName();
            b.append(n == 1 ? " " : " < ").append(c.substring(c.lastIndexOf('.') + 1)).append('.').append(e.getMethodName());
        }
        System.out.println(b);
    }
}
