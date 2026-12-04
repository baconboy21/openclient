package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.EffectRenderer;
import net.minecraft.client.particle.EntityFX;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.ReflectionHelper;

import java.util.List;

/**
 * Performance Boost: skips drawing things that are too far away to matter, so the game has less to draw every frame.
 * - mobs and animals far away
 * - other players very far away
 * - Hypixel holograms and NPC stands (armor stands) far away
 * - name tags far away
 * - dropped items far away (see OpenRenderItem)
 * - too many particles at once (big explosions, Bedwars bed breaks)
 * Things you can hit are never hidden: every limit is far past your reach.
 */
public class PerfBoost {
    /** Slider value at or above this = no limit. */
    private static final float NO_LIMIT = 128f;

    private static float limit(String key) {
        float v = Registry.perfBoost.getF(key);
        return v >= NO_LIMIT ? -1f : v;
    }

    private static boolean on() {
        return Registry.perfBoost != null && Registry.perfBoost.isOn();
    }

    private static boolean tooFar(Entity e, float lim) {
        if (lim <= 0f) return false;
        Entity view = Minecraft.getMinecraft().getRenderViewEntity();
        if (view == null || e == view) return false;
        return e.getDistanceSqToEntity(view) > (double) lim * lim;
    }

    /** Dropped items: used by OpenRenderItem before it draws an item on the ground. */
    public static boolean skipItem(Entity e) {
        return on() && tooFar(e, limit("items"));
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onLiving(RenderLivingEvent.Pre e) {
        if (!on()) return;
        EntityLivingBase ent = e.entity;
        Minecraft mc = Minecraft.getMinecraft();
        if (ent == null || ent == mc.thePlayer) return;
        float lim;
        if (ent instanceof EntityPlayer) lim = limit("players");
        else if (ent instanceof EntityArmorStand) lim = limit("stands");
        else lim = limit("mobs");
        if (tooFar(ent, lim)) e.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onName(RenderLivingEvent.Specials.Pre e) {
        if (!on() || e.entity == null) return;
        if (e.entity instanceof EntityArmorStand) return;          // holograms follow the "stands" limit instead
        if (tooFar(e.entity, limit("names"))) e.setCanceled(true);
    }

    // ---- particles
    private boolean particleBroken = false;
    private int tick = 0;

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END || particleBroken || !on()) return;
        if ((++tick & 1) != 0) return;                              // every other tick is plenty
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld == null || mc.effectRenderer == null) return;
        int max = Math.round(Registry.perfBoost.getF("particles"));
        if (max >= 4000) return;
        try {
            @SuppressWarnings("unchecked")
            List<EntityFX>[][] layers = (List<EntityFX>[][]) ReflectionHelper.getPrivateValue(EffectRenderer.class, mc.effectRenderer, "fxLayers", "field_78876_b");
            int total = 0;
            for (List<EntityFX>[] layer : layers) for (List<EntityFX> l : layer) total += l.size();
            if (total <= max) return;
            // remove the oldest ones (front of each list) until we are under the limit
            int extra = total - max;
            for (List<EntityFX>[] layer : layers) {
                for (List<EntityFX> l : layer) {
                    if (extra <= 0) return;
                    int cut = Math.min(extra, Math.max(0, l.size() * extra / Math.max(1, total) + 1));
                    cut = Math.min(cut, l.size());
                    if (cut > 0) { l.subList(0, cut).clear(); extra -= cut; }
                }
            }
        } catch (Throwable t) {
            particleBroken = true;                                   // something different in this game version: stop trying
            System.out.println("[OpenClient] particle limit turned off: " + t);
        }
    }
}
