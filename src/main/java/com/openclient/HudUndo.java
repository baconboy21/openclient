package com.openclient;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Ctrl + Z in HUD Layout. Remembers how everything was before each change. */
final class HudUndo {
    private final List<Map<String, String>> back = new ArrayList<Map<String, String>>(), fwd = new ArrayList<Map<String, String>>();
    private Object lastWhat = null;
    private long lastAt = 0L;

    /** Call this right before something changes. Turning the wheel on the same piece counts as one change. */
    void mark(Object what) {
        long now = System.currentTimeMillis();
        boolean same = what != null && what == lastWhat && now - lastAt < 800L;
        lastWhat = what;
        lastAt = now;
        if (same) return;
        Map<String, String> s = Settings.all();
        if (!back.isEmpty() && back.get(back.size() - 1).equals(s)) return;     // the last click changed nothing
        back.add(s);
        if (back.size() > 60) back.remove(0);
        fwd.clear();
    }

    /** True when something went back. */
    boolean undo() { return step(back, fwd); }
    boolean redo() { return step(fwd, back); }

    private boolean step(List<Map<String, String>> from, List<Map<String, String>> to) {
        lastWhat = null;
        Map<String, String> now = Settings.all();
        while (!from.isEmpty()) {
            Map<String, String> old = from.remove(from.size() - 1);
            if (old.equals(now)) continue;                                       // a click that changed nothing
            to.add(now);
            Set<String> keys = new HashSet<String>(now.keySet());
            keys.addAll(old.keySet());
            for (String k : keys) {
                String a = old.get(k);
                if (a == null) Settings.remove(k);
                else if (!a.equals(now.get(k))) Settings.set(k, a);
            }
            return true;
        }
        return false;
    }
}
