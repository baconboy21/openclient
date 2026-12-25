package com.openclient;

import com.openclient.compat.Minecraft;
import com.openclient.compat.RenderWorldLastEvent;
import com.openclient.compat.TickEvent;
import com.openclient.gl.Gl;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

/** Hands Minecraft 1.21.11's moments (a tick, a hit, the end of the world drawing) to the effects and cosmetics. */
public final class Fx3D {
    private Fx3D() {}

    static final Cosmetics COS = new Cosmetics();
    static final Outfits OUT = new Outfits();
    static final KillFx KILL = new KillFx();
    static final MoreFx MORE = new MoreFx();
    static final SpawnFx SPAWN = new SpawnFx();
    static final BlockGlow BLOCK = new BlockGlow();
    static final ShotTrails SHOT = new ShotTrails();
    static final Auras AURA = new Auras();

    static void register() {
        // (the world effects are drawn by LevelRendererMixin, right after the world)
        net.fabricmc.fabric.api.event.player.AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (level.isClientSide() && player == Minecraft.real().player) safe("hit effect", () -> MoreFx.onAttack(entity));
            return net.minecraft.world.InteractionResult.PASS;
        });
        net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (level.isClientSide() && player == Minecraft.real().player) safe("block glow", () -> {
                BlockGlow.onUse(player.getItemInHand(hand), hit.getBlockPos(), hit.getDirection());
                ShotTrails.onUse(player.getItemInHand(hand));
            });
            return net.minecraft.world.InteractionResult.PASS;
        });
        net.fabricmc.fabric.api.event.player.UseItemCallback.EVENT.register((player, level, hand) -> {
            if (level.isClientSide() && player == Minecraft.real().player) safe("pearl trail", () -> ShotTrails.onUse(player.getItemInHand(hand)));
            return net.minecraft.world.InteractionResult.PASS;
        });
    }

    private static void safe(String what, Runnable r) { try { r.run(); } catch (Throwable t) { Knives.logOnce(what, t); } }

    public static void afterScreen(net.minecraft.client.gui.screens.Screen s, net.minecraft.client.gui.GuiGraphicsExtractor g) {
        com.openclient.compat.Gfx.begin(g);
        try { Fade.onDraw(s); } catch (Throwable t) { Knives.logOnce("fade", t); } finally { com.openclient.compat.Gfx.end(); }
    }
    public static void beforeGui() { Glass.beforeGui(); }
    public static boolean blur() { try { return Glass.blur(); } catch (Throwable t) { return false; } }

    /** Every game tick, also in the menus. */
    private static int second = 0;
    static void tick() {
        if (second++ % 20 == 0) safe("hud themes", HudThemes::tick);
        safe("logo color", LogoColor::tick);
        safe("fade", Fade::tick);
        safe("glass", GlassHud::tick);
        final TickEvent.ClientTickEvent e = new TickEvent.ClientTickEvent(TickEvent.Phase.END);
        safe("cosmetics", () -> COS.onTick(e));
        safe("outfits", () -> OUT.onTick(e));
        safe("kill effects", () -> KILL.onTick(e));
        safe("more effects", () -> MORE.onTick(e));
        safe("spawn effects", () -> SPAWN.onTick(e));
        safe("block glow", () -> BLOCK.onTick(e));
        safe("shot trails", () -> SHOT.onTick(e));
        safe("custom sword", Knives::tick);
    }

    /** At the start of every picture (called by GameRendererMixin). */
    public static void frame(float pt) {
        Glass.frame();
        GlassHud.frame();
        final TickEvent.RenderTickEvent e = new TickEvent.RenderTickEvent(TickEvent.Phase.START, pt);
        safe("spawn effect", () -> SPAWN.onFrame(e));
    }

    private static float pt() { return Minecraft.real().getDeltaTracker().getGameTimeDeltaPartialTick(false); }

    /** The world is drawn: our effects go on top. The drawing space is 1.8.9's: 0 is where you stand, y up. */
    public static void world() {
        net.minecraft.client.Minecraft mc = Minecraft.real();
        net.minecraft.world.entity.Entity v = mc.getCameraEntity();
        if (mc.level == null || mc.player == null || v == null) return;
        net.minecraft.client.Camera cam = mc.gameRenderer.mainCamera();
        final float pt = pt();
        Vec3 c = cam.position();
        double x = v.xOld + (v.getX() - v.xOld) * pt, y = v.yOld + (v.getY() - v.yOld) * pt, z = v.zOld + (v.getZ() - v.zOld) * pt;
        org.joml.Matrix4f m = new org.joml.Matrix4f().rotation(cam.rotation().conjugate(new org.joml.Quaternionf())).translate((float) (x - c.x), (float) (y - c.y), (float) (z - c.z));
        final RenderWorldLastEvent e = new RenderWorldLastEvent(pt);
        draw(m, "auras", () -> AURA.onWorldLast(e));
        draw(m, "block glow", () -> BLOCK.onRender(e));
        draw(m, "shot trails", () -> SHOT.onRender(e));
        draw(m, "effects", () -> KILL.onRender(e));
    }

    private static void draw(org.joml.Matrix4f m, String what, Runnable r) {
        Gl.begin(m, 0xF000F0, null);
        try { r.run(); } catch (Throwable t) { Knives.logOnce(what, t); } finally { Gl.end(); }
    }

    /** A spawn effect is drawing you right now, so the real you must not be drawn. */
    public static boolean hides(net.minecraft.world.entity.Entity e) { return SpawnFx.hides(e); }

    // =================================================================== your hand

    private static boolean sword = false;

    /** Before the hands are drawn: wings and pet at the edges, then the Custom Sword. */
    public static void hands(com.mojang.blaze3d.vertex.PoseStack ps, net.minecraft.client.renderer.SubmitNodeCollector c, LocalPlayer p, float pt, int light) {
        sword = false;
        com.openclient.gl.GlFeature.submit(ps, c, light, () -> { try { Cosmetics.firstPerson(p, pt); } catch (Throwable t) { Knives.logOnce("first-person wings", t); } });
        if (!Knives.firstPerson(p)) return;
        sword = true;
        com.openclient.gl.GlFeature.submit(ps, c, light, () -> {
            try {
                if (Registry.handSwitch != null && Registry.handSwitch.isOn()) {               // on the left: the mirrored picture
                    com.openclient.gl.GlStateManager.matrixMode(com.openclient.gl.GL11.GL_MODELVIEW);
                    Gl.mirror();
                }
                Knives.drawFirstPerson(Minecraft.getMinecraft(), p, pt);
            } catch (Throwable t) {
                Knives.logOnce("first-person sword", t);
            }
        });
    }

    /** True while the Custom Sword is drawn: Minecraft must not draw that hand. */
    public static boolean swordDrawn() { return sword; }
}
