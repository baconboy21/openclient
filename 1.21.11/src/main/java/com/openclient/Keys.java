package com.openclient;

import com.openclient.compat.Keyboard;
import com.openclient.compat.Mouse;

import java.util.HashMap;
import java.util.Map;

/** Keys you can pick in the mod menu. 0 = none, a negative number is a mouse button (-100 = button 0, ...). */
public final class Keys {
    private static final Map<String, Boolean> prev = new HashMap<String, Boolean>();

    private Keys() {}

    public static boolean down(int code) {
        if (code == 0) return false;
        try {
            if (code < 0) return Mouse.isButtonDown(code + 100);
            return Keyboard.isKeyDown(code);
        } catch (Throwable t) {
            return false;
        }
    }

    /** True once each time the key goes down. id is any name that is unique to that use. */
    public static boolean pressed(String id, int code) {
        boolean now = down(code);
        Boolean was = prev.get(id);
        prev.put(id, now);
        return now && (was == null || !was.booleanValue());
    }

    public static String name(int code) {
        if (code == 0) return "None";
        if (code < 0) return "Mouse " + (code + 100 + 1);
        String n = Keyboard.getKeyName(code);
        return n == null ? "Key " + code : n;
    }
}
