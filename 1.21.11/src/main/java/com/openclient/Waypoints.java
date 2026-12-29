package com.openclient;

import com.openclient.compat.Gfx;
import com.openclient.compat.Minecraft;

/**
 * Waypoints: type in coordinates (a friend's base, your bed, a farm...) and the HUD shows how far away each one is,
 * with an arrow that points the way. Only uses numbers you type in yourself.
 */
public class Waypoints extends HudElement {
    public static final int COUNT = 5;

    /** Only the death spot, as its own HUD piece ("Death Spot"). */
    private final boolean deathOnly;

    public Waypoints(boolean only) {
        super("deathspot", "Death Spot", false, 0.01f, 0.14f);
        deathOnly = true;
        cat("Utility");
        col("deathcol", "Color", 0xFF5555);
        bool("gone", "Goes away when you get there", true);
        bool("say", "Say where it is in chat when you come back", true);
        action("deathclear", "Forget where I died", "Clear", new Runnable() {
            public void run() { Settings.remove("waypoints.dpos"); Settings.save(); }
        });
        section("LOOK");
        bool("arrow", "Arrow that points the way", true);
        bool("coords", "Show the coordinates", false);
        bool("height", "Show how far up or down it is", true);
        textOptions();
        bgOptions();
        note = "When you die, this shows how far away your stuff is, with an arrow that points the way. It goes away when you get there. "
                + "Works on Realms, in your own worlds and in LAN worlds. Only you see it.";
    }

    public Waypoints() {
        super("waypoints", "Waypoints", false, 0.01f, 0.20f);
        deathOnly = false;
        cat("Utility");
        for (int i = 1; i <= COUNT; i++) {
            final int n = i;
            section("WAYPOINT " + i);
            bool("w" + i, "Show waypoint " + i, i == 1);
            textLen("w" + i + "name", "Name", i == 1 ? "Base" : "Waypoint " + i, 24);
            textLen("w" + i + "x", "X", "0", 9);
            textLen("w" + i + "y", "Y", "64", 9);
            textLen("w" + i + "z", "Z", "0", 9);
            col("w" + i + "col", "Color", new int[]{0x55FFFF, 0xFFD83A, 0x55FF55, 0xFF6EC7, 0xFF7A3A}[i - 1]);
            action("w" + i + "here", "Put it where I am standing", "Set here", new Runnable() {
                public void run() { setHere(n); }
            });
        }
        section("DEATH POINT");
        bool("death", "Show where I last died", true);
        col("deathcol", "Color", 0xFF5555);
        action("deathclear", "Forget my death point", "Clear", new Runnable() {
            public void run() { Settings.remove("waypoints.dpos"); Settings.save(); }
        });
        section("LOOK");
        bool("arrow", "Arrow that points the way", true);
        bool("coords", "Show the coordinates", false);
        bool("height", "Show how far up or down it is", true);
        textOptions();
        bgOptions();
        note = "Type in coordinates (like your friend's base) and see how far away they are, with an arrow pointing the way. "
                + "\"Set here\" saves where you are standing right now. When you die, your death spot is added by itself so you can get your stuff back. "
                + "Type /oc coords to copy where you are, ready to paste to a friend. Nothing is shared with anyone.";
    }

    private void setHere(int n) {
        net.minecraft.client.player.LocalPlayer p = Minecraft.real().player;
        if (p == null) { note = "Join a world first, then press Set here."; return; }
        setOpt(opt("w" + n + "x"), String.valueOf((int) Math.floor(p.getX())));
        setOpt(opt("w" + n + "y"), String.valueOf((int) Math.floor(p.getY())));
        setOpt(opt("w" + n + "z"), String.valueOf((int) Math.floor(p.getZ())));
        setOpt(opt("w" + n), true);
    }

    // ------------------------------------------------ death point and /coords

    private static boolean wasDead = false;

    /** Every tick: remembers where you died (and in which world: Overworld, Nether or End). */
    public static void tick() {
        net.minecraft.client.Minecraft mc = Minecraft.real();
        if (mc.player == null || mc.level == null) { wasDead = false; return; }
        boolean dead = mc.player.isDeadOrDying();
        if (dead && !wasDead) {
            Settings.set("waypoints.dpos", (int) Math.floor(mc.player.getX()) + "," + (int) Math.floor(mc.player.getY()) + ","
                    + (int) Math.floor(mc.player.getZ()) + "," + dim(mc) + "," + world(mc));
            Settings.save();
        }
        HudElement ds = Registry.deathSpot;
        if (!dead && ds != null && ds.isOn() && friendly(mc)) {
            String[] d = spot(mc);
            if (d != null) {
                if (wasDead && ds.getB("say")) Minecraft.getMinecraft().addChat(QolExtra.hideCoords() ? "\u00a7b[OpenClient] \u00a7fThe arrow shows where you died."
                        : "\u00a7b[OpenClient] \u00a7fYou died at \u00a7e" + d[0] + " " + d[1] + " " + d[2] + "\u00a7f. The arrow shows the way.");
                if (ds.getB("gone") && !wasDead && d[3].equals(dim(mc))) try {
                    double x = Integer.parseInt(d[0]) + 0.5 - mc.player.getX(), y = Integer.parseInt(d[1]) - mc.player.getY(), z = Integer.parseInt(d[2]) + 0.5 - mc.player.getZ();
                    if (x * x + y * y + z * z < 9) { Settings.remove("waypoints.dpos"); Settings.save(); }
                } catch (NumberFormatException ignored) {}
            }
        }
        wasDead = dead;
    }

    private static String dim(net.minecraft.client.Minecraft mc) {
        try { return mc.level.dimension().identifier().getPath(); } catch (Throwable t) { return "?"; }
    }

    /** A short code for the world you are in, so a death spot never shows up in another world. */
    private static String world(net.minecraft.client.Minecraft mc) {
        try {
            net.minecraft.client.multiplayer.ServerData sd = mc.getCurrentServer();
            String s = mc.isLocalServer() ? "w:" + mc.getSingleplayerServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).toAbsolutePath().normalize()
                    : sd == null ? "?" : sd.isRealm() ? "r:" + sd.name : "s:" + sd.ip.toLowerCase(java.util.Locale.ROOT);
            return Integer.toHexString(s.hashCode());
        } catch (Throwable t) { return "?"; }
    }

    /** Your own worlds, LAN worlds and Realms. */
    private static boolean friendly(net.minecraft.client.Minecraft mc) {
        net.minecraft.client.multiplayer.ServerData sd = mc.getCurrentServer();
        return mc.isLocalServer() || sd != null && (sd.isRealm() || sd.isLan());
    }

    /** x, y, z, dimension and world of your last death, if that was in this world. */
    private static String[] spot(net.minecraft.client.Minecraft mc) {
        String[] d = Settings.getStr("waypoints.dpos", "").split(",");
        return d.length == 5 && d[4].equals(world(mc)) ? d : null;
    }

    /** /oc coords: puts "X Y Z" on your clipboard and says it in chat (only you see it). */
    public static void copyCoords() {
        net.minecraft.client.Minecraft mc = Minecraft.real();
        if (mc.player == null) return;
        String c = (int) Math.floor(mc.player.getX()) + " " + (int) Math.floor(mc.player.getY()) + " " + (int) Math.floor(mc.player.getZ());
        mc.keyboardHandler.setClipboard(c);
        Minecraft.getMinecraft().addChat(QolExtra.hideCoords() ? "\u00a7b[OpenClient] \u00a7fCopied your coordinates \u00a77(hidden here because Streamer Mode is on)"
                : "\u00a7b[OpenClient] \u00a7fCopied your coordinates: \u00a7e" + c + " \u00a77(paste them anywhere)");
    }

    private int num(String key, int def) {
        try { return Integer.parseInt(getS(key).trim()); } catch (Exception e) { return def; }
    }

    private static final class Row {
        String name, info;
        float angle;
        int col;
    }

    @Override
    public void draw(Minecraft mc, boolean preview) {
        java.util.List<Row> rows = new java.util.ArrayList<Row>();
        net.minecraft.client.player.LocalPlayer p = Minecraft.real().player;
        for (int i = 1; i <= COUNT && !deathOnly; i++) {
            if (!getB("w" + i)) continue;
            Row r = new Row();
            r.name = getS("w" + i + "name").trim();
            if (r.name.isEmpty()) r.name = "Waypoint " + i;
            r.col = 0xFF000000 | color("w" + i + "col");
            int x = num("w" + i + "x", 0), y = num("w" + i + "y", 64), z = num("w" + i + "z", 0);
            double dist, dy;
            if (preview || p == null) {
                dist = 120 + i * 37; dy = i == 1 ? 6 : -12; r.angle = i * 70f - 40f;
            } else {
                double dx = x + 0.5 - p.getX(), dz = z + 0.5 - p.getZ();
                dy = y - Math.floor(p.getY());
                dist = Math.sqrt(dx * dx + dz * dz);
                float toward = (float) Math.toDegrees(Math.atan2(-dx, dz));      // Minecraft's yaw for "look at it"
                r.angle = net.minecraft.util.Mth.wrapDegrees(toward - p.getYRot());
            }
            StringBuilder b = new StringBuilder();
            b.append(Math.round(dist)).append("m");
            if (getB("height") && Math.abs(dy) >= 3) b.append(dy > 0 ? "  §a+" : "  §c").append((int) dy);
            if (getB("coords") && !QolExtra.hideCoords()) b.append("  §7").append(x).append(" ").append(y).append(" ").append(z);
            r.info = b.toString();
            rows.add(r);
        }
        if (deathOnly ? preview || p == null || friendly(Minecraft.real())
                : getB("death") && (Registry.deathSpot == null || !Registry.deathSpot.isOn())) {        // where you last died (same world only)
            String[] d = p == null ? null : spot(Minecraft.real());
            boolean ok = d != null;
            if (preview && !ok) { d = new String[]{"0", "64", "0", "?"}; ok = true; }
            if (ok && (preview || p == null || d[3].equals(dim(Minecraft.real())))) {
                try {
                    int x = Integer.parseInt(d[0]), y = Integer.parseInt(d[1]), z = Integer.parseInt(d[2]);
                    Row r = new Row();
                    r.name = deathOnly ? "You died here" : "Death";
                    r.col = 0xFF000000 | color("deathcol");
                    double dist, dy;
                    if (preview || p == null) { dist = 64; dy = -4; r.angle = 150f; }
                    else {
                        double dx = x + 0.5 - p.getX(), dz = z + 0.5 - p.getZ();
                        dy = y - Math.floor(p.getY());
                        dist = Math.sqrt(dx * dx + dz * dz);
                        r.angle = net.minecraft.util.Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-dx, dz)) - p.getYRot());
                    }
                    StringBuilder b = new StringBuilder();
                    b.append(Math.round(dist)).append("m");
                    if (getB("height") && Math.abs(dy) >= 3) b.append(dy > 0 ? "  §a+" : "  §c").append((int) dy);
                    if (getB("coords") && !QolExtra.hideCoords()) b.append("  §7").append(x).append(" ").append(y).append(" ").append(z);
                    r.info = b.toString();
                    rows.add(r);
                } catch (Exception ignored) {}
            }
        }
        if (rows.isEmpty()) { w = 0; h = 0; return; }
        HF f = font();
        boolean arrow = getB("arrow"), sh = getB("shadow");
        float fh = f.height();
        int rowH = (int) Math.ceil(fh) + 4;
        int tx = arrow ? 18 : 5;
        float mw = 0;
        for (Row r : rows) mw = Math.max(mw, f.width(r.name + "  ") + f.width(r.info));
        w = (int) (tx + mw + 6);
        h = rows.size() * rowH + 4;
        if (getB("bg")) drawBox(0, 0, w, h, bgColor());
        int y = 3;
        for (Row r : rows) {
            if (arrow) drawArrow(9, y + rowH / 2f - 1, r.angle, r.col);
            f.draw(r.name, tx, y + 1, r.col, sh);
            f.draw(r.info, tx + f.width(r.name + "  "), y + 1, color(), sh);
            y += rowH;
        }
    }

    /** A little arrow at (cx, cy): pointing up = straight ahead, turned by angle degrees (clockwise). */
    private static void drawArrow(float cx, float cy, float angle, int col) {
        double a = Math.toRadians(angle);
        float s = (float) Math.sin(a), c = (float) Math.cos(a);
        float[][] pts = {{0f, -5f}, {4f, 4f}, {0f, 2f}, {-4f, 4f}};
        float[] xy = new float[pts.length * 2];
        for (int i = 0; i < pts.length; i++) {
            float px = pts[i][0], py = pts[i][1];
            xy[i * 2] = cx + px * c - py * s;
            xy[i * 2 + 1] = cy + px * s + py * c;
        }
        // two triangles: tip-right-notch and tip-notch-left
        Gfx.triangles(new float[]{xy[0], xy[1], xy[2], xy[3], xy[4], xy[5], xy[0], xy[1], xy[4], xy[5], xy[6], xy[7]},
                new int[]{col, col, col, col, col, col});
    }
}
