package com.openclient;

import com.openclient.compat.Old;
import com.openclient.compat.Minecraft;
import com.openclient.gl.GlStateManager;
import com.openclient.gl.GL11;

/** Worn models made in Blender: hats, masks and pets. */
final class Wear {
    private Wear() {}

    static final String[] HATS = {"Horns", "Samurai Helmet", "Orbiting Sabers", "Void Crown", "Reaper Hood", "Pirate Hat", "Ninja Headband", "Viking Helmet", "Astronaut", "Frog Hood",
            "Cowboy Hat", "Steampunk Hat", "Propeller Cap", "Pumpkin", "Halo", "Ice Crown", "Emerald Helmet"};
    static final String[] MASKS = {"Shark Bite", "Fox", "Oni", "Plague Doctor", "Skull", "LED", "Demon Eyes"};
    static final String[] PETS = {"Bitcoin", "Ethereum", "Litecoin", "Solana", "Sahur", "Baby Dragon", "Ghost", "Mini Reaper", "Robot", "Phoenix", "Penguin", "Cat", "Mini Black Hole", "UFO", "Rubber Duck"};

    /** The settings every hat and mask shares. */
    static Module place(Module m) {
        return m.section("PLACE")
                .num("wup", "Up or down", -4f, 6f, 0.25f, 0f)
                .num("wfwd", "Forward or back", -4f, 4f, 0.25f, 0f)
                .num("wtilt", "Tilt back or forward", -40f, 40f, 1f, 0f)
                .section("SETTINGS");
    }

    /** One hat or mask on a head (call after bipedHead.postRender). */
    static void head(Module m, String name, float age, float light) {
        CosModel md = CosModel.get(name);
        if (md == null) return;
        final float t = age * m.getF("wspeed"), s = m.getF("wsize");
        float bob = name.equals("hat3") || name.equals("hat14") ? 0.45f * (float) Math.sin(t * 0.08f) : 0f;       // the crown of shards and the halo float
        final float spin = t * (name.equals("hat2") ? 2.4f : 18f);
        GlStateManager.pushMatrix();
        GlStateManager.scale(0.0625f, 0.0625f, 0.0625f);
        GlStateManager.translate(0f, -4f - m.getF("wup") + bob, m.getF("wfwd"));
        GlStateManager.rotate(-m.getF("wtilt"), 1f, 0f, 0f);
        GlStateManager.scale(s, s, s);
        GlStateManager.translate(0f, 4f, 0f);
        md.draw(CosModel.paint(m, light), new CosModel.Mover() {
            public void move(int g) { if (g == 1) GL11.glRotatef(spin, 0f, 1f, 0f); }
        });
        GlStateManager.popMatrix();
    }

    /** A hat's file: "Horns" is the old one, drawn by Hats. */
    static String hatFile(int i) { return "hat" + (i - 1); }

    // =================================================================== pets

    private static float lagYaw = 0f, lastYaw = 0f;
    private static long lagAt = 0L;

    /** The pet, where the drawing space is now (y down, 1 unit = 1 block, the pet's middle at 0). */
    private static void pet(float age, float light, float size, float turn) {
        Module m = Registry.pets;
        int k = m.getI("pet");
        CosModel md = CosModel.get("pet" + k);
        if (md == null) return;
        float t = age * m.getF("wspeed"), bob = m.getB("bob") ? 1f : 0f;
        boolean coin = k < 4, spins = coin || k == 12 || k == 13;
        GlStateManager.pushMatrix();
        GlStateManager.translate(0f, 0.07f * bob * (float) Math.sin(t * 0.10f), 0f);
        if (spins && m.getB("spin")) GlStateManager.rotate(t * (coin ? 4f : 2.5f), 0f, 1f, 0f);
        else GlStateManager.rotate(turn + 7f * bob * (float) Math.sin(t * 0.045f), 0f, 1f, 0f);
        GlStateManager.rotate(4f * bob * (float) Math.sin(t * 0.07f + 1f), 0f, 0f, 1f);
        float s = 0.0625f * size;
        GlStateManager.scale(s, s, s);
        md.draw(CosModel.paint(m, light), null);
        GlStateManager.popMatrix();
    }

    /** Next to a body (F5, the inventory, the title screen). The drawing space must be the player model's; headYaw: where you look. */
    static void petOnBody(float age, float light, float bodyYaw, float headYaw, boolean moving) {
        Module m = Registry.pets;
        float side = m.getI("side") == 1 ? 1f : -1f, far = m.getF("far");             // -x is your right hand
        long now = System.currentTimeMillis();
        float dt = Math.min(0.2f, (now - lagAt) / 1000f);
        lagAt = now;
        float d = bodyYaw - lastYaw;                                                  // it swings after you when you turn
        lastYaw = bodyYaw;
        while (d > 180f) d -= 360f;
        while (d < -180f) d += 360f;
        lagYaw = Math.max(-70f, Math.min(70f, lagYaw + d)) * (float) Math.exp(-dt * 5f);
        GlStateManager.pushMatrix();
        GlStateManager.rotate(-lagYaw, 0f, 1f, 0f);
        if (m.getI("side") == 2) GlStateManager.translate(0.25f, -0.55f - m.getF("wup") * 0.0625f, 0.75f * far + (moving ? 0.25f : 0f));
        else GlStateManager.translate(side * 0.92f * far, -0.42f - m.getF("wup") * 0.0625f, 0.10f + (moving ? 0.22f : 0f));
        pet(age, light, 0.95f * m.getF("wsize"), m.getB("look") ? headYaw * 0.7f : 0f);
        GlStateManager.popMatrix();
    }

    /** First person: it floats at the edge of your view. The camera looks along -z with y up. */
    static void petFirst(float age, float light, float yawLag) {
        Module m = Registry.pets;
        float side = m.getI("side") == 0 ? 1f : -1f, far = m.getF("fpfar");
        GlStateManager.translate(side * (1.12f + 0.12f * m.getF("wsize")) * far * 0.92f + yawLag * 0.004f, 0.42f + m.getF("fpup") * 0.05f, -1.35f * far);
        GlStateManager.scale(-1f, -1f, 1f);
        GlStateManager.rotate(180f, 0f, 1f, 0f);                                        // it looks at you ...
        pet(age, light, 0.55f * m.getF("wsize"), side * 28f + (m.getB("look") ? 0f : 0f));
    }
}
