package com.openclient;

import net.minecraft.util.MouseHelper;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/**
 * Raw Input Mouse: reads the mouse straight from the hardware (JInput's raw plugin, the same thing the
 * RawInput mod uses) instead of the Windows cursor, so Windows pointer acceleration and smoothing do not touch your aim.
 * Everything goes through reflection so a missing library can never stop the client from starting.
 */
public final class RawMouse {
    private static boolean tried = false, ok = false;
    private static final List<Object[]> mice = new ArrayList<Object[]>();   // {controller, xComponent, yComponent}
    private static Method mPoll, mPollData;
    private static boolean first = true;
    static float dx, dy;
    public static String error = "";

    private static synchronized boolean init() {
        if (tried) return ok;
        tried = true;
        try {
            Class<?> env = Class.forName("net.java.games.input.DirectAndRawInputEnvironmentPlugin");
            Object plugin = env.newInstance();
            Object[] ctrls = (Object[]) env.getMethod("getControllers").invoke(plugin);
            Class<?> cIf = Class.forName("net.java.games.input.Controller");
            Class<?> compIf = Class.forName("net.java.games.input.Component");
            Class<?> idIf = Class.forName("net.java.games.input.Component$Identifier");
            mPoll = cIf.getMethod("poll");
            mPollData = compIf.getMethod("getPollData");
            Method getType = cIf.getMethod("getType");
            Method getComps = cIf.getMethod("getComponents");
            Method getId = compIf.getMethod("getIdentifier");
            Method idName = idIf.getMethod("getName");
            for (Object c : ctrls) {
                if (!"Mouse".equals(String.valueOf(getType.invoke(c)))) continue;
                Object x = null, y = null;
                for (Object comp : (Object[]) getComps.invoke(c)) {
                    String n = String.valueOf(idName.invoke(getId.invoke(comp)));
                    if ("x".equals(n)) x = comp;
                    else if ("y".equals(n)) y = comp;
                }
                if (x != null && y != null) mice.add(new Object[]{c, x, y});
            }
            ok = !mice.isEmpty();
            if (!ok) error = "no mouse found";
        } catch (Throwable t) {
            ok = false;
            error = String.valueOf(t);
        }
        return ok;
    }

    public static boolean available() { return init(); }

    /** Adds up how far the mouse moved since the last call. */
    static boolean poll() {
        if (!init()) return false;
        float sx = 0f, sy = 0f;
        try {
            for (Object[] m : mice) {
                if (!((Boolean) mPoll.invoke(m[0])).booleanValue()) continue;
                sx += ((Float) mPollData.invoke(m[1])).floatValue();
                sy += ((Float) mPollData.invoke(m[2])).floatValue();
            }
        } catch (Throwable t) {
            ok = false;
            error = String.valueOf(t);
            return false;
        }
        if (first) { first = false; dx = 0f; dy = 0f; return true; }   // the first read holds old movement
        dx = sx; dy = sy;
        return true;
    }

    public static void resetFirst() { first = true; }

    /** Plugged into Minecraft in place of the normal mouse helper while the module is on. */
    public static class Helper extends MouseHelper {
        private float remX = 0f, remY = 0f;

        @Override
        public void mouseXYChange() {
            super.mouseXYChange();                // keeps LWJGL's own counters empty
            if (!poll()) return;                  // library missing: the normal mouse keeps working
            remX += dx;
            remY += dy;
            int ix = (int) remX, iy = (int) remY; // whole counts now, the rest next frame, nothing is lost
            remX -= ix;
            remY -= iy;
            this.deltaX = ix;
            this.deltaY = -iy;
        }
    }
}
