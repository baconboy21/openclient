package com.openclient;

import com.openclient.compat.Gui;
import com.openclient.compat.GuiScreen;
import com.openclient.compat.GlStateManager;
import com.openclient.compat.Keyboard;
import com.openclient.compat.Mouse;

import java.io.IOException;
import java.util.UUID;

/**
 * Emote wheel: a round menu with 5 emotes. Point at a slice to see your character do that emote in the middle,
 * click to play it. You choose what is on each wheel in the menu's "Emote Wheel" tab. Scroll or use the arrow
 * keys to switch between wheels.
 */
public class EmoteScreen extends GuiScreen {
    private static final int N = Emotes.SLOTS;
    private int hover = -1;
    private int lastPlayed = -2;
    private long since = 0L;                                 // when the little picture started its emote
    private int wheel = 0;

    private float outer() { return Math.max(40f, Math.min(130f, height / 2f - 29f)); }       // leaves room for the title above and the help line below
    private float inner() { return outer() * 0.40f; }

    @Override
    public void initGui() {
        Emotes.reloadUser();
        net.minecraft.client.Options o = com.openclient.compat.Minecraft.real().options;
        if (!begun) {                                        // Minecraft lets go of every key when a screen opens: press them again right away
            begun = true;
            if (sneak) o.keyShift.setDown(true);
            if (sprint) o.keySprint.setDown(true);
        }
        walk(o);
    }

    // ---- you keep walking while the wheel is open
    private boolean begun = false;
    private final boolean sneak = com.openclient.compat.Minecraft.real().options.keyShift.isDown(), sprint = com.openclient.compat.Minecraft.real().options.keySprint.isDown();

    private static void hand(net.minecraft.client.KeyMapping k) { k.setDown(Keys.down(OpenClient.keyOf(k))); }

    /** The keys you really hold right now move you. */
    private static void walk(net.minecraft.client.Options o) {
        hand(o.keyUp); hand(o.keyDown); hand(o.keyLeft); hand(o.keyRight); hand(o.keyJump);
    }

    @Override
    public void updateScreen() {
        net.minecraft.client.Options o = com.openclient.compat.Minecraft.real().options;
        walk(o);
        // Toggle Sneak and Toggle Sprint (ours and Minecraft's own) take care of these two themselves
        if (!Registry.toggleSneak.isOn() && !o.toggleCrouch().get()) hand(o.keyShift);
        if (!Registry.toggleSprint.isOn() && !o.toggleSprint().get()) hand(o.keySprint);
    }

    @Override
    public void onGuiClosed() {
        // Minecraft's own "Toggle" sneak and sprint: it switches them on again itself right after this, so they have to be off here
        net.minecraft.client.Options o = com.openclient.compat.Minecraft.real().options;
        if (sneak && o.toggleCrouch().get() && o.keyShift.isDown()) o.keyShift.setDown(true);
        if (sprint && o.toggleSprint().get() && o.keySprint.isDown()) o.keySprint.setDown(true);
    }

    /** Back to the game. A toggled sneak stays on, so you never fall off a block for a moment. */
    private void close() {
        net.minecraft.client.Options o = com.openclient.compat.Minecraft.real().options;
        boolean down = Registry.toggleSneak.isOn() && !o.toggleCrouch().get() && o.keyShift.isDown();
        mc.displayGuiScreen(null);
        if (down) o.keyShift.setDown(true);
    }

    private int sliceAt(int mx, int my) {
        float dx = mx - width / 2f, dy = my - height / 2f;
        double d = Math.sqrt(dx * dx + dy * dy);
        if (d < inner() || d > outer() + 10) return -1;
        double a = Math.toDegrees(Math.atan2(dy, dx)) + 90.0;      // 0 = straight up
        a = (a + 360.0 + 180.0 / N) % 360.0;
        return (int) (a / (360.0 / N)) % N;
    }

    private void setWheel(int p) {
        int np = Math.max(0, Math.min(Emotes.WHEELS - 1, p));
        if (np != wheel) {
            wheel = np;
            hover = -1;
            lastPlayed = -2;
        }
    }

    @Override
    public void drawScreen(int mx, int my, float pt) {
        if (mc.thePlayer == null || mc.theWorld == null) { mc.displayGuiScreen(null); return; }      // you left the game with the wheel open
        Gui.drawRect(0, 0, width, height, 0x70000000);
        float cx = width / 2f, cy = height / 2f, r1 = outer(), r0 = inner();
        UIFont f = UIFont.get(8);
        UIFont t = UIFont.get(10);
        float step = 360f / N;
        int s = sliceAt(mx, my);
        hover = s >= 0 && Emotes.slotId(wheel, s).length() > 0 ? s : -1;

        Ui.round(cx - r1 - 6, cy - r1 - 6, (r1 + 6) * 2, (r1 + 6) * 2, r1 + 6, 0x90000000);
        for (int i = 0; i < N; i++) {
            float mid = -90f + i * step;
            String id = Emotes.slotId(wheel, i);
            boolean has = id.length() > 0;
            boolean hot = has && i == hover;
            Ui.wedge(cx, cy, r0, r1, mid - step / 2f + 1f, mid + step / 2f - 1f, hot ? Ui.ACCENT : 0xE01A1A20);
            double ang = Math.toRadians(mid);
            float lr = (r0 + r1) / 2f;
            String title = has ? Emotes.titleOfId(id) : "Empty";
            f.drawCentered(title, cx + (float) Math.cos(ang) * lr, cy + (float) Math.sin(ang) * lr - f.height() / 2f, has ? 0xFFFFFFFF : 0xFF77778A, false);
        }
        Ui.round(cx - r0 + 3, cy - r0 + 3, (r0 - 3) * 2, (r0 - 3) * 2, r0 - 3, 0xF0101014);

        // your character in the middle doing the emote you are pointing at; outside the wheel you just keep doing yours
        String show = hover >= 0 ? Emotes.slotId(wheel, hover) : "";
        long now = System.currentTimeMillis();
        if (hover != lastPlayed || show.length() > 0 && now - since > Emotes.length(show) * 1000f) { lastPlayed = hover; since = now; }     // again when it is over
        GlStateManager.pushMatrix();
        if (com.openclient.compat.Gfx.g != null) {
            int hs = (int) (r0 * 0.6f);
            net.minecraft.client.renderer.entity.state.EntityRenderState st = com.openclient.compat.Minecraft.real().getEntityRenderDispatcher().getRenderer(mc.thePlayer).createRenderState(mc.thePlayer, 1f);
            st.lightCoords = 15728880;
            st.shadowPieces.clear();
            st.outlineColor = 0;
            if (st instanceof net.minecraft.client.renderer.entity.state.LivingEntityRenderState l) {
                l.bodyRot = 180f; l.yRot = 0f; l.xRot = 0f;
                l.boundingBoxWidth /= l.scale; l.boundingBoxHeight /= l.scale; l.scale = 1f;
            }
            Emotes.picture = show.length() > 0 ? st : null;
            Emotes.pictureEmote = show;
            Emotes.pictureSince = since;
            com.openclient.compat.Gfx.g.submitEntityRenderState(st, r0 * 0.45f, new org.joml.Vector3f(0f, st.boundingBoxHeight / 2f + 0.0625f, 0f),
                    new org.joml.Quaternionf().rotateZ((float) Math.PI), new org.joml.Quaternionf(), (int) (cx - hs), (int) (cy - hs), (int) (cx + hs), (int) (cy + hs));
        }
        GlStateManager.popMatrix();
        GlStateManager.disableLighting();
        GlStateManager.color(1f, 1f, 1f, 1f);
        String ht = hover >= 0 ? Emotes.titleOfId(Emotes.slotId(wheel, hover)) : "Emotes";
        t.drawCentered(ht, cx, cy - r1 - 9 - t.height(), 0xFFFFFFFF, true);
        String help = "Wheel " + (wheel + 1) + "/" + Emotes.WHEELS + "  (scroll or arrow keys)", more = help + "  |  change them in the menu's Emote Wheel tab";
        f.drawCentered(f.width(more) < width - 8 ? more : help, cx, cy + r1 + 11, 0xFFB9B9C6, false);
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int w = Mouse.getEventDWheel();
        if (w != 0) setWheel(wheel + (w < 0 ? 1 : -1));
    }

    @Override
    protected void keyTyped(char c, int key) throws IOException {
        if (key == Keyboard.KEY_RIGHT) setWheel(wheel + 1);
        else if (key == Keyboard.KEY_LEFT) setWheel(wheel - 1);
        else if (key == Keyboard.KEY_ESCAPE) close();
        else super.keyTyped(c, key);
    }

    @Override
    protected void mouseClicked(int mx, int my, int b) throws IOException {
        int i = sliceAt(mx, my);
        if (i < 0) return;
        String id = Emotes.slotId(wheel, i);
        if (id.length() == 0) return;
        close();
        Emotes.playMine(id);
    }

    @Override
    public boolean doesGuiPauseGame() { return false; }
}
