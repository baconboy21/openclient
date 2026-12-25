package com.openclient;

import com.openclient.compat.*;

/**
 * FPS Boost (the 1.21.11 version).
 * - Hides mobs, players, holograms and dropped items that are too far away to matter.
 * - Stops huge piles of particles (explosions, bed breaks) from tanking your FPS.
 * - One button sets Minecraft's own settings for the most FPS (and one puts them back).
 * - Tells you if Sodium (the big free FPS mod for Fabric) is installed.
 */
public final class FpsBoost {
    private FpsBoost() {}

    /** OptiFine does not exist for Fabric 1.21.11 (Sodium is the FPS mod there). */
    public static boolean optiFine() { return false; }

    /** Is Sodium in your mods folder? */
    public static boolean sodium() {
        try { return net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("sodium"); }
        catch (Throwable t) { return false; }
    }

    public static void openOptiFinePage() { openSodiumPage(); }
    public static void openSodiumPage() { GuiScreen.openLink("https://modrinth.com/mod/sodium"); }

    private static Module mod() {
        Module m = Registry.perfBoost;
        return m != null && m.isOn() ? m : null;
    }

    // ------------------------------------------------------------ far-away things

    /** True = don't draw this entity this frame (it is too far away to matter). */
    public static boolean hide(net.minecraft.world.entity.Entity e, double cx, double cy, double cz) {
        Module m = mod();
        if (m == null || e == null) return false;
        net.minecraft.client.Minecraft mc = Minecraft.real();
        if (e == mc.player || e == mc.getCameraEntity()) return false;
        if (mc.player != null && (e.hasPassenger(mc.player) || mc.player.hasPassenger(e))) return false;
        String key;
        if (e instanceof net.minecraft.world.entity.player.Player) key = "players";
        else if (e instanceof net.minecraft.world.entity.decoration.ArmorStand) key = "stands";
        else if (e instanceof net.minecraft.world.entity.item.ItemEntity) key = "items";
        else if (e instanceof net.minecraft.world.entity.LivingEntity) key = "mobs";
        else return false;                                  // arrows, TNT, fireballs...: always drawn
        float lim = m.getF(key);
        if (lim >= 127.9f) return false;
        double dx = e.getX() - cx, dy = e.getY() - cy, dz = e.getZ() - cz;
        return dx * dx + dy * dy + dz * dz > (double) lim * lim;
    }

    /** Names that are too far away to read. Holograms follow their own limit. */
    public static boolean hideName(net.minecraft.world.entity.Entity e, double distSq) {
        Module m = mod();
        if (m == null || e instanceof net.minecraft.world.entity.decoration.ArmorStand) return false;
        float lim = m.getF("names");
        return lim < 127.9f && distSq > (double) lim * lim;
    }

    // ------------------------------------------------------------ particles

    private static long tickAt = -1L;
    private static int madeThisTick = 0;

    /** False = skip this new particle. Particles live about a second, so "at once" is about 20 ticks' worth. */
    public static boolean allowParticle() {
        Module m = mod();
        if (m == null) return true;
        float lim = m.getF("particles");
        if (lim >= 3999f) return true;
        net.minecraft.client.Minecraft mc = Minecraft.real();
        long now = mc.level == null ? 0L : mc.level.getGameTime();
        if (now != tickAt) { tickAt = now; madeThisTick = 0; }
        madeThisTick++;
        return madeThisTick <= Math.max(5, Math.round(lim / 20f));
    }

    // ------------------------------------------------------------ one-click Minecraft settings

    /** Sets Minecraft's own settings for the most FPS. The old ones are kept so Undo can put them back. */
    public static void boostSettings() {
        net.minecraft.client.Options o = Minecraft.real().options;
        if (Settings.getStr("fpsboost.prev", "").isEmpty())
            Settings.set("fpsboost.prev", o.cloudStatus().get().name() + "," + o.entityShadows().get() + ","
                    + o.biomeBlendRadius().get() + "," + o.enableVsync().get() + "," + o.framerateLimit().get());
        o.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
        o.entityShadows().set(false);
        o.biomeBlendRadius().set(0);
        o.enableVsync().set(false);
        o.framerateLimit().set(260);                       // 260 = Unlimited
        o.save();
        Settings.save();
        Minecraft.getMinecraft().addChat("§b[OpenClient] §fFPS settings on: clouds off, no entity shadows, no biome blend, VSync off, FPS unlimited. Press Undo to put them back.");
    }

    /** Puts back the settings from before Boost was pressed. */
    public static void undoSettings() {
        String s = Settings.getStr("fpsboost.prev", "");
        if (s.isEmpty()) { Minecraft.getMinecraft().addChat("§b[OpenClient] §fNothing to undo: Boost was not used."); return; }
        try {
            String[] p = s.split(",");
            net.minecraft.client.Options o = Minecraft.real().options;
            o.cloudStatus().set(net.minecraft.client.CloudStatus.valueOf(p[0]));
            o.entityShadows().set(Boolean.parseBoolean(p[1]));
            o.biomeBlendRadius().set(Integer.parseInt(p[2]));
            o.enableVsync().set(Boolean.parseBoolean(p[3]));
            o.framerateLimit().set(Integer.parseInt(p[4]));
            o.save();
        } catch (Throwable ignored) {}
        Settings.remove("fpsboost.prev");
        Settings.save();
        Minecraft.getMinecraft().addChat("§b[OpenClient] §fYour old Minecraft settings are back.");
    }
}
