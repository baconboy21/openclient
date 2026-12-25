package com.openclient;

import com.openclient.compat.Minecraft;

/**
 * Looks-only mods from the 1.8.9 client for 1.21.11: Hide Armor, Headless, Smooth Sneak, Fog Color,
 * Block Outline, Show Hitboxes and Item Physics. Only you see any of these.
 */
public final class VisualMods {
    private VisualMods() {}

    private static Module on(Module m) { return m != null && m.isOn() ? m : null; }

    private static boolean mine(Object state) {
        net.minecraft.client.player.LocalPlayer p = Minecraft.real().player;
        return p != null && state instanceof net.minecraft.client.renderer.entity.state.AvatarRenderState
                && ((net.minecraft.client.renderer.entity.state.AvatarRenderState) state).id == p.getId();
    }

    // ---- Hide Armor
    public static boolean hideArmor(Object state) {
        if (LooksMods.ghostHidesArmor(state)) return true;
        Module m = on(Registry.hideArmor);
        if (m == null) return false;
        return m.getI("who") == 1 ? state instanceof net.minecraft.client.renderer.entity.state.AvatarRenderState : mine(state);
    }

    // ---- Headless
    public static boolean headless(Object state) {
        return on(Registry.headless) != null && mine(state);
    }

    // ---- Smooth Sneak (like 1.8.9: eyes go down only 0.08 blocks when you crouch, and glide there)
    /** How much of the way the camera height moves each tick (Minecraft's own is 0.5). Same speed as 1.8.9's glide. */
    public static float sneakStep(float normal) {
        Module m = on(Registry.smoothSneak);
        if (m == null) return normal;
        return (float) (1.0 - Math.exp(-Math.max(3f, m.getF("speed")) / 20.0));
    }

    /** Where your eyes should be. Crouching in first person: 0.08 lower than standing, like 1.8.9 (1.21 drops much more). */
    public static float sneakEye(net.minecraft.world.entity.Entity e) {
        float normal = e.getEyeHeight();
        Module m = on(Registry.smoothSneak);
        net.minecraft.client.Minecraft mc = Minecraft.real();
        if (m == null || e != mc.player || !mc.options.getCameraType().isFirstPerson()
                || e.getPose() != net.minecraft.world.entity.Pose.CROUCHING) return normal;
        float old = e.getEyeHeight(net.minecraft.world.entity.Pose.STANDING) - 0.08f;
        // a block right above your head? then use the normal height so the camera never goes inside it
        if (!e.level().noCollision(e, e.getBoundingBox().setMaxY(e.getY() + old + 0.1))) return normal;
        return old;
    }

    // ---- Fog Color
    public static void fog(Object v) {
        if (!(v instanceof org.joml.Vector4f)) return;
        org.joml.Vector4f f = (org.joml.Vector4f) v;
        Module m = on(Registry.fog);
        if (m != null) {
            int c = m.color("color");
            f.set(((c >> 16) & 255) / 255f, ((c >> 8) & 255) / 255f, (c & 255) / 255f, f.w);
            return;
        }
        if (GameSky.active()) {        // Game Sky: far-away ground fades into the sky's lower color (no red sunset band), like 1.8.9
            Module g = Registry.gameSky;
            int a = SkyShader.skyColor(g, "c1"), b = SkyShader.skyColor(g, "c2");
            float br = Math.max(0.2f, g.getF("bright"));
            float r = (((a >> 16) & 255) / 255f + 0.22f * ((b >> 16) & 255) / 255f) * br;
            float gr = (((a >> 8) & 255) / 255f + 0.22f * ((b >> 8) & 255) / 255f) * br;
            float bl = ((a & 255) / 255f + 0.22f * (b & 255) / 255f) * br;
            f.set(Math.min(1f, r), Math.min(1f, gr), Math.min(1f, bl), f.w);
        }
    }

    // ---- Block Outline (Minecraft's own color is see-through black)
    public static int outline(int normal) {
        Module m = on(Registry.outline);
        if (m == null) return normal;
        return 0xFF000000 | m.color("color");
    }

    // ---- Block Outline (1.8.9 version): your color, thickness, a see-through fill, and through walls
    /** True = our outline replaces Minecraft's. */
    public static boolean ownOutline() { return on(Registry.outline) != null; }

    public static void outline(float pt) {
        Module m = on(Registry.outline);
        net.minecraft.client.Minecraft mc = Minecraft.real();
        if (m == null || mc.level == null || mc.gui.hud.isHidden() || !(mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult)
                || mc.hitResult.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK) return;
        if (mc.gameMode != null && mc.gameMode.getPlayerMode() == net.minecraft.world.level.GameType.SPECTATOR) return;
        net.minecraft.core.BlockPos pos = ((net.minecraft.world.phys.BlockHitResult) mc.hitResult).getBlockPos();
        net.minecraft.world.level.block.state.BlockState bs = mc.level.getBlockState(pos);
        if (bs.isAir()) return;
        net.minecraft.world.phys.shapes.VoxelShape shape = bs.getShape(mc.level, pos,
                net.minecraft.world.phys.shapes.CollisionContext.of(mc.getCameraEntity()));
        if (shape.isEmpty()) return;
        int rgb = m.color("color") & 0xFFFFFF;
        float fill = Math.max(0f, Math.min(0.6f, m.getF("fill")));
        net.minecraft.gizmos.GizmoStyle style = fill > 0.001f
                ? net.minecraft.gizmos.GizmoStyle.strokeAndFill(0xFF000000 | rgb, m.getF("thick"), (Math.round(fill * 255f) << 24) | rgb)
                : net.minecraft.gizmos.GizmoStyle.stroke(0xFF000000 | rgb, m.getF("thick"));
        net.minecraft.world.phys.AABB box = shape.bounds().move(pos).inflate(0.002);
        net.minecraft.gizmos.GizmoProperties g = net.minecraft.gizmos.Gizmos.cuboid(box, style);
        if (m.getB("walls")) g.setAlwaysOnTop();
    }

    public static void say(String what, Throwable t) { Knives.logOnce(what, t); }

    // ---- Break Block Progress, inside the block: a box that grows until the block breaks
    public static void breakBox() {
        HudElement m = Registry.breakProgress;
        if (m == null || !m.isOn() || !m.getB("world") || Elements2.breakPos == null) return;
        float prog = Math.min(1f, Elements2.breakProgress);
        net.minecraft.client.Minecraft mc = Minecraft.real();
        if (prog <= 0.001f || mc.level == null) return;
        net.minecraft.core.BlockPos pos = Elements2.breakPos;
        net.minecraft.world.phys.shapes.VoxelShape shape = mc.level.getBlockState(pos).getShape(mc.level, pos);
        if (shape.isEmpty()) return;
        net.minecraft.world.phys.AABB full = shape.bounds().move(pos);
        net.minecraft.world.phys.Vec3 c = full.getCenter();
        double hx = full.getXsize() / 2 * prog, hy = full.getYsize() / 2 * prog, hz = full.getZsize() / 2 * prog;
        net.minecraft.gizmos.Gizmos.cuboid(new net.minecraft.world.phys.AABB(c.x - hx, c.y - hy, c.z - hz, c.x + hx, c.y + hy, c.z + hz),
                net.minecraft.gizmos.GizmoStyle.fill(0x96000000 | m.color() & 0xFFFFFF)).setAlwaysOnTop();
        if (m.getB("outline")) net.minecraft.gizmos.Gizmos.cuboid(full.inflate(0.002), net.minecraft.gizmos.GizmoStyle.stroke(0xFF000000 | m.color("ocolor") & 0xFFFFFF, 2f)).setAlwaysOnTop();
        if (m.getB("percent")) {
            String txt = (int) (prog * 100) + "%";
            if (Elements2.breakRate > 0.01f) txt += "  " + String.format(java.util.Locale.US, "%.1fs", Math.max(0f, (1f - prog) / Elements2.breakRate));
            net.minecraft.gizmos.Gizmos.billboardText(txt, new net.minecraft.world.phys.Vec3(c.x, full.maxY + 0.35, c.z), net.minecraft.gizmos.TextGizmo.Style.whiteAndCentered()).setAlwaysOnTop();
        }
    }

    // ---- Height Limit: a grid at the highest block you can place, when you are close to it
    public static void heightGrid(float pt) {
        Module m = on(Registry.heightLimit);
        net.minecraft.client.Minecraft mc = Minecraft.real();
        if (m == null || !m.getB("plane") || mc.player == null) return;
        net.minecraft.world.phys.Vec3 p = mc.player.getPosition(pt);
        double y = m.getF("limit");
        if (Math.abs(p.y - y) > m.getF("range")) return;
        int rgb = m.color("color") & 0xFFFFFF, R = 8, cx = (int) Math.floor(p.x), cz = (int) Math.floor(p.z);
        for (int i = -R; i <= R; i++) {
            int col = Math.max(30, 190 - Math.abs(i) * 18) << 24 | rgb;
            net.minecraft.gizmos.Gizmos.line(new net.minecraft.world.phys.Vec3(cx + i, y, cz - R), new net.minecraft.world.phys.Vec3(cx + i, y, cz + R + 1), col, 2f);
            net.minecraft.gizmos.Gizmos.line(new net.minecraft.world.phys.Vec3(cx - R, y, cz + i), new net.minecraft.world.phys.Vec3(cx + R + 1, y, cz + i), col, 2f);
        }
    }

    // ---- Show Hitboxes: only the white box, only around real players (like 1.8.9 with NPCs left out)
    public static void tick() {}

    /** Real person = in the tab list and not a Hypixel NPC (NPCs have version 2 ids). */
    public static boolean realPlayer(net.minecraft.world.entity.player.Player p) {
        net.minecraft.client.Minecraft mc = Minecraft.real();
        if (p.getUUID().version() == 2) return false;
        return mc.getConnection() == null || mc.getConnection().getPlayerInfo(p.getUUID()) != null;
    }

    public static void hitboxes(net.minecraft.client.renderer.culling.Frustum f, float pt) {
        if (on(Registry.hitbox) == null) return;
        net.minecraft.client.Minecraft mc = Minecraft.real();
        if (mc.level == null) return;
        for (net.minecraft.client.player.AbstractClientPlayer p : mc.level.players()) {
            if (p.isInvisible() || !realPlayer(p)) continue;
            if (p == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson()) continue;
            net.minecraft.world.phys.AABB box = p.getBoundingBox().move(p.getPosition(pt).subtract(p.position()));
            if (!f.isVisible(box)) continue;
            net.minecraft.gizmos.Gizmos.cuboid(box, net.minecraft.gizmos.GizmoStyle.stroke(0xFFFFFFFF));
        }
    }

    // ---- Item Physics: dropped items lie still on the ground instead of floating and spinning
    public static boolean itemPhysics() { return on(Registry.itemPhysics) != null; }

    /** Which dropped items are still flying (not on the ground yet). Filled in when Minecraft looks at each item. */
    public static final java.util.Map<Object, Boolean> AIR = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<Object, Boolean>());
    public static Object drawingItem;

    /** Turn for a lying item: flat on its side, each one at its own angle. While it flies it tumbles over and over. */
    public static org.joml.Quaternionf lying(float spin) {
        Module m = Registry.itemPhysics;
        Object st = drawingItem;
        if (m != null && m.getB("tumble") && st instanceof net.minecraft.client.renderer.entity.state.ItemEntityRenderState
                && Boolean.TRUE.equals(AIR.get(st))) {
            float age = ((net.minecraft.client.renderer.entity.state.ItemEntityRenderState) st).ageInTicks;
            return new org.joml.Quaternionf().rotationX(age * 0.35f).rotateY(spin).rotateZ(age * 0.2f);
        }
        return new org.joml.Quaternionf().rotationX((float) (Math.PI / 2)).rotateZ(spin);
    }
}
