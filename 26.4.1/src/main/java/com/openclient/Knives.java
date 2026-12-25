package com.openclient;

import com.openclient.compat.Old;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.openclient.compat.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import com.openclient.gl.GLAllocation;
import com.openclient.gl.GlStateManager;
import com.openclient.gl.OpenGlHelper;
import com.openclient.gl.RenderHelper;
import com.openclient.gl.Tessellator;
import com.openclient.gl.WorldRenderer;
import com.openclient.gl.DefaultVertexFormats;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.BlockPos;
import com.openclient.compat.ResourceLocation;
import com.openclient.compat.MathHelper;
import com.openclient.gl.GL11;

import java.io.DataInputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.HashMap;
import java.util.Map;

/**
 * Custom Sword (Butterfly and Bayonet knives) and the Horns hat.
 *
 * The knife files (.knm) hold the 3D knife in parts plus its animations (equip, inspect, attack) at 30 frames a
 * second: where the knife ("root") and your arm are in front of the camera, and how each part moves (the butterfly's
 * handles flip open and closed). The horns file (.hrn) is one shape made of triangles.
 * Only you see all of this.
 */
public final class Knives {
    private Knives() {}

    static final String[] KNIVES = {"butterfly", "bayonet"};
    private static final float FPS = 30f;
    /** Your arm next to the knife: how big one skin pixel is in front of the camera. */
    private static final float ARM_PX = 0.04f;
    /** How much longer than normal the first-person arm is drawn (so the shoulder end never shows). */
    private static final float ARM_STRETCH = 2.2f;

    // =================================================================== the knife files

    static final class Part {
        String name;
        float[] pivot = new float[3];
        boolean tint;
        float[] verts;                                   // x y z, u v, nx ny nz for every corner, 4 corners per face
        final Map<String, float[][]> anim = new HashMap<String, float[][]>();
        int list = -1;
    }

    static final class Knife {
        String id;
        float scale = 0.6f;
        final Map<String, float[][]> root = new HashMap<String, float[][]>(), arm = new HashMap<String, float[][]>(),
                armFit = new HashMap<String, float[][]>();
        Part[] parts;
        ResourceLocation tex;
        boolean texSet = false;

        int frames(String a) { float[][] t = root.get(a); return t == null ? 1 : t.length; }
    }

    private static final Map<String, Knife> loaded = new HashMap<String, Knife>();
    private static final Map<String, Boolean> failed = new HashMap<String, Boolean>();

    static Knife knife(String id) {
        Knife k = loaded.get(id);
        if (k != null || failed.containsKey(id)) return k;
        try {
            k = readKnife(id);
            loaded.put(id, k);
        } catch (Throwable t) {
            System.out.println("[OpenClient] knife " + id + " could not be read: " + t);
            failed.put(id, Boolean.TRUE);
        }
        return k;
    }

    private static byte[] readAll(String path) throws Exception {
        InputStream in = Knives.class.getResourceAsStream(path);
        if (in == null) throw new IllegalStateException("missing " + path);
        try {
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return out.toByteArray();
        } finally {
            in.close();
        }
    }

    private static float[][] frames(JsonElement e) {
        if (e == null || !e.isJsonArray()) return null;
        JsonArray a = e.getAsJsonArray();
        float[][] out = new float[a.size()][7];
        for (int i = 0; i < a.size(); i++) {
            JsonArray f = a.get(i).getAsJsonArray();
            for (int c = 0; c < 7 && c < f.size(); c++) out[i][c] = f.get(c).getAsFloat();
        }
        return out;
    }

    private static void anims(JsonObject o, Map<String, float[][]> into) {
        if (o == null) return;
        for (Map.Entry<String, JsonElement> en : o.entrySet()) {
            float[][] f = frames(en.getValue());
            if (f != null && f.length > 0) into.put(en.getKey(), f);
        }
    }

    /** "KNM1", a 4-byte length, the description (JSON), then every part's numbers (big-endian floats). */
    private static Knife readKnife(String id) throws Exception {
        byte[] b = readAll("/assets/openclient/knives/" + id + ".knm");
        DataInputStream in = new DataInputStream(new java.io.ByteArrayInputStream(b));
        byte[] magic = new byte[4];
        in.readFully(magic);
        if (!"KNM1".equals(new String(magic, "US-ASCII"))) throw new IllegalStateException("not a knife file");
        int n = in.readInt();
        byte[] js = new byte[n];
        in.readFully(js);
        JsonObject j = new JsonParser().parse(new String(js, "UTF-8")).getAsJsonObject();
        Knife k = new Knife();
        k.id = id;
        if (j.has("scale")) k.scale = j.get("scale").getAsFloat();
        anims(j.getAsJsonObject("root"), k.root);
        anims(j.getAsJsonObject("arm"), k.arm);
        anims(j.getAsJsonObject("arm_fit"), k.armFit);
        JsonArray ps = j.getAsJsonArray("parts");
        k.parts = new Part[ps.size()];
        ByteBuffer bb = ByteBuffer.wrap(b, 8 + n, b.length - 8 - n).order(ByteOrder.BIG_ENDIAN);
        for (int i = 0; i < ps.size(); i++) {
            JsonObject po = ps.get(i).getAsJsonObject();
            Part p = new Part();
            p.name = po.get("name").getAsString();
            p.tint = po.has("tint") && po.get("tint").getAsBoolean();
            if (po.has("pivot")) {
                JsonArray pv = po.getAsJsonArray("pivot");
                for (int c = 0; c < 3; c++) p.pivot[c] = pv.get(c).getAsFloat();
            }
            for (String a : new String[]{"equip", "inspect", "attack", "idle"}) {
                float[][] f = frames(po.get(a));
                if (f != null && f.length > 0) p.anim.put(a, f);
            }
            int count = po.get("vertices").getAsInt();          // how many numbers this part has (8 per corner)
            p.verts = new float[count];
            for (int c = 0; c < count; c++) p.verts[c] = bb.getFloat();
            k.parts[i] = p;
        }
        k.tex = new ResourceLocation("openclient", "textures/knives/" + id + ".png");
        return k;
    }

    /** Builds a part once into the graphics card (a display list), then it is drawn with one call. */
    private static void build(Part p) {
        p.list = GLAllocation.generateDisplayLists(1);
        GL11.glNewList(p.list, GL11.GL_COMPILE);
        Tessellator t = Tessellator.getInstance();
        WorldRenderer w = t.getWorldRenderer();
        w.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_NORMAL);
        float[] v = p.verts;
        for (int i = 0; i + 7 < v.length; i += 8) {
            w.pos(v[i], v[i + 1], v[i + 2]).tex(v[i + 3], v[i + 4]).normal(v[i + 5], v[i + 6], v[i + 7]).endVertex();
        }
        t.draw();
        GL11.glEndList();
        p.verts = null;                                  // the card has it now
    }

    // =================================================================== animation maths

    /** A transform {x, y, z, qx, qy, qz, qw} at a (fractional) frame: positions slide, turns blend smoothly. */
    static float[] at(float[][] tr, float frame) {
        if (tr == null || tr.length == 0) return new float[]{0, 0, 0, 0, 0, 0, 1};
        if (tr.length == 1 || frame <= 0f) return tr[0];
        if (frame >= tr.length - 1) return tr[tr.length - 1];
        int i = (int) frame;
        float k = frame - i;
        float[] a = tr[i], b = tr[i + 1], o = new float[7];
        for (int c = 0; c < 3; c++) o[c] = a[c] + (b[c] - a[c]) * k;
        float dot = a[3] * b[3] + a[4] * b[4] + a[5] * b[5] + a[6] * b[6];
        float s = dot < 0 ? -1f : 1f;
        float len = 0f;
        for (int c = 3; c < 7; c++) { o[c] = a[c] + (b[c] * s - a[c]) * k; len += o[c] * o[c]; }
        len = (float) Math.sqrt(len);
        if (len > 1e-6f) for (int c = 3; c < 7; c++) o[c] /= len;
        return o;
    }

    private static final FloatBuffer MAT = GLAllocation.createDirectFloatBuffer(16);

    /** Moves and turns the drawing by a transform {x, y, z, qx, qy, qz, qw}. */
    private static void apply(float[] t) {
        float x = t[3], y = t[4], z = t[5], w = t[6];
        ((java.nio.Buffer) MAT).clear();              // (cast: the game runs on Java 8)
        MAT.put(1 - 2 * (y * y + z * z)).put(2 * (x * y + z * w)).put(2 * (x * z - y * w)).put(0f);
        MAT.put(2 * (x * y - z * w)).put(1 - 2 * (x * x + z * z)).put(2 * (y * z + x * w)).put(0f);
        MAT.put(2 * (x * z + y * w)).put(2 * (y * z - x * w)).put(1 - 2 * (x * x + y * y)).put(0f);
        MAT.put(t[0]).put(t[1]).put(t[2]).put(1f);
        ((java.nio.Buffer) MAT).flip();
        GL11.glMultMatrix(MAT);
    }

    // =================================================================== what you are doing with the knife

    private static int lastSlot = -1;
    private static boolean lastSword = false, lastSwing = false;
    private static int lastSwingInt = 0;
    /** How far the swing is (0 to 1000); it falls back when a new one starts. */
    private static int swingNow(net.minecraft.client.player.LocalPlayer p) { return Math.round(p.getSwingAnimation(1f) * 1000f); }

    static String current() {
        Module m = Registry.customSword;
        return m == null ? KNIVES[0] : KNIVES[Math.max(0, Math.min(KNIVES.length - 1, m.getI("knife")))];
    }

    /** True when the Sakura Katana is picked (the 3rd choice); it has its own code in Katana.java. */
    static boolean isKatana() {
        Module m = Registry.customSword;
        return m != null && m.getI("knife") == 2;
    }

    /** True when the Karambit is picked (the 4th choice); it has its own code in Karambit.java. */
    static boolean isKarambit() {
        Module m = Registry.customSword;
        return m != null && m.getI("knife") == 3;
    }

    /** True when the Scythe is picked (the 5th choice); it has its own code in Scythe.java. */
    static boolean isScythe() {
        Module m = Registry.customSword;
        return m != null && m.getI("knife") == 4;
    }

    /** True when the Green Saber is picked (the 6th choice); it has its own code in Saber.java. */
    static boolean isSaber() {
        Module m = Registry.customSword;
        return m != null && m.getI("knife") == 5;
    }

    // ---- colors

    static final String[] SWORDS = {"Wood", "Stone", "Iron", "Gold", "Diamond"};
    static final String[] SWORD_KEYS = {"cwood", "cstone", "ciron", "cgold", "cdiamond"};
    /** The preview screen's sword (its number in SWORDS), or -1 in the game: the sword you really hold. */
    static int previewSword = -1;

    /** True when every kind of sword has its own color. */
    static boolean perSword() {
        Module m = Registry.customSword;
        return m != null && m.getB("persword");
    }

    /** Which kind of sword you hold (its number in SWORDS), or -1 when it is none of them. */
    static int heldSword() {
        LocalPlayer p = Minecraft.getMinecraft().thePlayer;
        if (!holdingSword(p)) return -1;
        return swordNumber(Old.material(p.getMainHandItem()));
    }

    static int swordNumber(String material) {
        if ("WOOD".equals(material)) return 0;
        if ("STONE".equals(material)) return 1;
        if ("IRON".equals(material)) return 2;
        if ("GOLD".equals(material)) return 3;
        return "EMERALD".equals(material) ? 4 : -1;       // (Minecraft calls diamond tools EMERALD)
    }

    /** The color for the blade right now (0xRRGGBB). White = the knife's own look. */
    static int bladeColor() {
        Module m = Registry.customSword;
        if (m == null) return 0xFFFFFF;
        if (perSword()) {
            int i = previewSword >= 0 ? previewSword : heldSword();
            if (i >= 0) return m.color(SWORD_KEYS[i]) & 0xFFFFFF;
        }
        return m.color("color") & 0xFFFFFF;
    }

    static boolean holdingSword(LocalPlayer p) {
        ItemStack s = p == null ? null : p.getMainHandItem();
        return s != null && Old.isSword(s);
    }

    static boolean blocking(LocalPlayer p) {
        return Old.blocking(p);
    }

    /** True when your first-person hand should be the knife (blocking too: the knife goes into a guard). */
    static boolean firstPerson(LocalPlayer p) {
        Module m = Registry.customSword;
        if (m == null || !m.isOn() || !m.getB("fp") || !Registry.cosmetics.getB("fp") || !holdingSword(p)) return false;
        if (isScythe()) return Scythe.data() != null;
        if (isSaber()) return Saber.data() != null;
        if (isKarambit()) return Karambit.data() != null;
        return isKatana() ? Katana.data() != null : knife(current()) != null;
    }

    /** Every game tick: switching to a sword pulls the knife out, F inspects, hitting plays the next combo hit. */
    public static void tick() {
        Minecraft mc = Minecraft.getMinecraft();
        LocalPlayer p = mc.thePlayer;
        Module m = Registry.customSword;
        if (p == null || m == null || !m.isOn()) { lastSword = false; return; }
        boolean sword = holdingSword(p);
        int slot = p.getInventory().getSelectedSlot();
        if (isKatana()) {                                 // the katana: its own combo (clicks come from CpsEvents)
            if (sword && (!lastSword || slot != lastSlot)) Katana.equip();
            lastSword = sword;
            lastSlot = slot;
            if (sword) Katana.tick(m);
            return;
        }
        if (isKarambit()) {                               // the karambit: its own combo too
            if (sword && (!lastSword || slot != lastSlot)) Karambit.equip();
            lastSword = sword;
            lastSlot = slot;
            if (sword) Karambit.tick(m);
            return;
        }
        if (isScythe()) {                                 // the scythe: its own combo too
            if (sword && (!lastSword || slot != lastSlot)) Scythe.equip();
            lastSword = sword;
            lastSlot = slot;
            if (sword) Scythe.tick(m);
            return;
        }
        if (isSaber()) {                                  // the saber: its own combo too
            if (sword && (!lastSword || slot != lastSlot)) Saber.equip();
            lastSword = sword;
            lastSlot = slot;
            if (sword) Saber.tick(m);
            return;
        }
        Knife k = knife(current());
        if (k != null && sword && (!lastSword || slot != lastSlot)) KnifeAnim.GAME.equip(k);
        lastSword = sword;
        lastSlot = slot;
        if (!sword || k == null) return;
        if (mc.currentScreen == null && Keys.pressed("knife_inspect", m.getI("key"))) KnifeAnim.GAME.inspect(k);
        boolean sw = p.isSwinging();
        boolean newSwing = sw && (!lastSwing || swingNow(p) < lastSwingInt);
        lastSwing = sw;
        lastSwingInt = swingNow(p);
        if (newSwing) KnifeAnim.GAME.click(k, blocking(p));
    }

    // =================================================================== drawing

    private static void bind(Knife k) {
        com.openclient.gl.Gl.bindTexture(k.tex);
        if (!k.texSet) {                                  // smooth, not blocky: these are detailed pictures
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
            k.texSet = true;
        }
    }

    /** The knife itself at its pose. Units: the file's own (the knife is about 1 long before "scale"). */
    private static void drawKnife(Knife k, float[][] parts, float size) {
        bind(k);
        int col = bladeColor();
        GlStateManager.pushMatrix();
        GlStateManager.scale(k.scale * size, k.scale * size, k.scale * size);
        GlStateManager.disableCull();
        for (int i = 0; i < k.parts.length; i++) {
            Part p = k.parts[i];
            if (p.list < 0) build(p);
            GlStateManager.pushMatrix();
            if (parts != null && parts[i] != null) {
                GlStateManager.translate(p.pivot[0], p.pivot[1], p.pivot[2]);
                apply(parts[i]);
                GlStateManager.translate(-p.pivot[0], -p.pivot[1], -p.pivot[2]);
            }
            if (p.tint) GlStateManager.color(((col >> 16) & 255) / 255f, ((col >> 8) & 255) / 255f, (col & 255) / 255f, 1f);
            else GlStateManager.color(1f, 1f, 1f, 1f);
            GL11.glCallList(p.list);
            GlStateManager.popMatrix();
        }
        GlStateManager.enableCull();
        GlStateManager.color(1f, 1f, 1f, 1f);
        GlStateManager.popMatrix();
    }

    /** Your right arm, ending in the hand that holds the knife (the arm comes from the bottom right). */
    private static void drawArm(AbstractClientPlayer p, float[] t) {
        if (p == null || p.isInvisible()) return;
        boolean slim = Old.slim(p);
        GlStateManager.pushMatrix();
        apply(t);
        float s = ARM_PX / 0.0625f;
        GlStateManager.scale(s, s, s);
        // make the arm longer toward the shoulder (the hand stays put), so its far end is always off screen:
        // you only see the hand and forearm going out of the bottom corner, like in CS2
        GlStateManager.scale(1f, ARM_STRETCH, 1f);
        // the arm box runs from the shoulder (y -2) to the hand (y 10): put the hand at the knife's handle
        GlStateManager.translate((slim ? 0.5f : 1f) * 0.0625f, -10f * 0.0625f, 0f);
        GlStateManager.color(1f, 1f, 1f, 1f);
        Old.drawArm(p, true, 0.0625f);
        GlStateManager.popMatrix();
    }

    // =================================================================== safety net

    private static final java.util.Set<String> logged = new java.util.HashSet<String>();

    /** Writes the first problem of each kind to the game log (latest.log), so it can be found and fixed. */
    static void logOnce(String what, Throwable t) {
        if (!logged.add(what)) return;
        System.out.println("[OpenClient] " + what + " could not be drawn: " + t);
        t.printStackTrace();
    }

    /** Pops leftover saved drawing positions so a failed drawing can never pile them up (OpenGL "stack overflow"). */
    static void restoreStack(int depth) {
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        int now = GL11.glGetInteger(GL11.GL_MODELVIEW_STACK_DEPTH);
        for (int i = now; i > depth && i > 1; i--) GlStateManager.popMatrix();
    }

    /** The whole first-person picture: arm and knife where the animation says, in front of the camera. */
    public static void drawFirstPerson(Minecraft mc, LocalPlayer p, float pt) {
        int light = Old.light(p);
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, (float) (light & 65535), (float) (light >> 16));
        if (isKatana()) { Katana.drawFirstPerson(p); return; }
        if (isKarambit()) { Karambit.drawFirstPerson(p); return; }
        if (isScythe()) { Scythe.drawFirstPerson(p); return; }
        if (isSaber()) { Saber.drawFirstPerson(p); return; }
        Knife k = knife(current());
        if (k == null) return;
        KnifeAnim.Pose pose = KnifeAnim.GAME.frame(k, blocking(p));
        float size = Registry.customSword.getF("size");
        drawScene(k, pose, size, p);
    }

    /** Arm + knife in camera space at a pose. Also used by the preview screen. */
    static void drawScene(Knife k, KnifeAnim.Pose pose, float size, AbstractClientPlayer p) {
        RenderHelper.enableStandardItemLighting();
        GlStateManager.enableRescaleNormal();
        GlStateManager.enableDepth();
        // "Lower": slide the whole arm + knife down (and a little right) so less arm shows
        float low = Registry.customSword.getF("lower2");
        GlStateManager.pushMatrix();
        GlStateManager.translate(low * 0.4f, -low, 0f);
        if (p != null && Registry.customSword.getB("arm")) drawArm(p, pose.arm);
        GlStateManager.pushMatrix();
        apply(pose.root);
        drawKnife(k, pose.parts, size);
        GlStateManager.popMatrix();
        GlStateManager.popMatrix();
        GlStateManager.disableRescaleNormal();
        RenderHelper.disableStandardItemLighting();
    }

    /** True when your player in F5 holds the knife instead of the sword. */
    public static boolean thirdPerson(net.minecraft.world.entity.LivingEntity e) {
        Module m = Registry.customSword;
        if (m == null || !m.isOn() || !m.getB("third") || e != Minecraft.getMinecraft().thePlayer) return false;
        ItemStack s = e.getMainHandItem();
        if (s == null || !(Old.isSword(s))) return false;
        if (isScythe()) return Scythe.data() != null;
        if (isSaber()) return Saber.data() != null;
        if (isKarambit()) return Karambit.data() != null;
        return isKatana() ? Katana.data() != null : knife(current()) != null;
    }

    /** The knife in your hand in F5. Call it where the held item would be drawn (after the arm is set up). */
    public static void drawThirdPerson() {
        if (isKatana()) { Katana.drawThirdPerson(); return; }
        if (isKarambit()) { Karambit.drawThirdPerson(); return; }
        if (isScythe()) { Scythe.drawThirdPerson(); return; }
        if (isSaber()) { Saber.drawThirdPerson(); return; }
        Knife k = knife(current());
        if (k == null) return;
        GlStateManager.pushMatrix();
        GlStateManager.rotate(-90f, 1f, 0f, 0f);                 // the blade points forward like a sword
        GlStateManager.rotate(180f, 0f, 1f, 0f);
        RenderHelper.enableStandardItemLighting();
        GlStateManager.enableRescaleNormal();
        drawKnife(k, null, Registry.customSword.getF("size"));
        GlStateManager.disableRescaleNormal();
        RenderHelper.disableStandardItemLighting();
        GlStateManager.popMatrix();
    }

    // =================================================================== the horns hat

    private static int[] hornList = null;                       // [0] = left horn, [1] = right horn
    private static boolean hornFailed = false;
    private static final ResourceLocation HORN_TEX = new ResourceLocation("openclient", "textures/hats/horns.png");
    /** Where each horn leaves the head, measured from the middle of the horn file (file units, head = 1 wide). */
    private static final float HORN_PIVOT = 0.35f;
    /** How far below the top of the head the horns come out (pixels, the head is 8 tall). */
    private static final float HORN_DOWN = 3.6f;

    /** "HRN1", corner count, triangle count, the corners (x y z u v + shade + spare byte), then the triangles.
     *  The file holds both horns; we split them into a left list and a right list so each can sit on its own side. */
    private static void buildHorns() throws Exception {
        byte[] b = readAll("/assets/openclient/knives/horns.hrn");
        ByteBuffer bb = ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN);
        byte[] magic = new byte[4];
        bb.get(magic);
        if (!"HRN1".equals(new String(magic, "US-ASCII"))) throw new IllegalStateException("not a horns file");
        int nv = bb.getInt(), nt = bb.getInt();
        float[][] v = new float[nv][6];
        for (int i = 0; i < nv; i++) {
            for (int c = 0; c < 5; c++) v[i][c] = bb.getFloat();
            v[i][5] = (bb.get() & 255) / 255f;                    // how lit this corner is
            bb.get();
        }
        int[][] tri = new int[nt][3];
        for (int i = 0; i < nt; i++) for (int c = 0; c < 3; c++) tri[i][c] = bb.getShort() & 0xFFFF;
        int[] lists = new int[2];
        for (int side = 0; side < 2; side++) {
            float sign = side == 0 ? -1f : 1f;
            lists[side] = GLAllocation.generateDisplayLists(1);
            GL11.glNewList(lists[side], GL11.GL_COMPILE);
            Tessellator t = Tessellator.getInstance();
            WorldRenderer w = t.getWorldRenderer();
            w.begin(GL11.GL_TRIANGLES, DefaultVertexFormats.POSITION_TEX_COLOR);
            for (int[] tr : tri) {
                float mx = v[tr[0]][0] + v[tr[1]][0] + v[tr[2]][0];
                if ((mx < 0) != (side == 0)) continue;            // only this side's horn
                for (int k : tr) {
                    float[] c = v[k];
                    // the file counts the head as 1 wide with "up" as +y; the player model counts 1/16 blocks with "up" as -y.
                    // The horn is moved so the spot where it leaves the head is at x = 0.
                    w.pos((c[0] - sign * HORN_PIVOT) * 8f, -c[1] * 8f, -c[2] * 8f).tex(c[3], c[4]).color(c[5], c[5], c[5], 1f).endVertex();
                }
            }
            t.draw();
            GL11.glEndList();
        }
        hornList = lists;
    }

    /** Draws the two horns coming out of the upper sides of the head and pointing up.
     *  The head must already be set up (model head postRender). size: how big, up: slide up/down (pixels),
     *  spread: push them further out from the head (pixels). */
    /** The horns' idle move: a slow, small float up and down (pixels). */
    public static float hornBob(float age) { return MathHelper.sin(age * 0.07f) * 0.5f; }

    public static void drawHorns(float size, float up, float spread, float age) {
        if (hornFailed) return;
        if (hornList == null) {
            try { buildHorns(); } catch (Throwable e) {
                hornFailed = true;
                System.out.println("[OpenClient] horns could not be read: " + e);
                return;
            }
        }
        com.openclient.gl.Gl.bindTexture(HORN_TEX);
        GlStateManager.disableCull();
        GlStateManager.disableLighting();
        GlStateManager.enableAlpha();
        GlStateManager.color(1f, 1f, 1f, 1f);
        for (int side = 0; side < 2; side++) {
            float sign = side == 0 ? -1f : 1f;
            GlStateManager.pushMatrix();
            GlStateManager.scale(0.0625f, 0.0625f, 0.0625f);
            // the head goes from -4 to 4 sideways and from -8 (top) to 0 (neck) up and down
            GlStateManager.translate(sign * (4f + spread), -8f + HORN_DOWN - up + hornBob(age), 0f);
            // idle move: each horn leans out and back a tiny bit, the two mirrored, a little out of step
            GlStateManager.rotate(sign * 2.5f * MathHelper.sin(age * 0.05f + side * 0.6f), 0f, 0f, 1f);
            GlStateManager.rotate(1.5f * MathHelper.sin(age * 0.04f + side), 1f, 0f, 0f);
            GlStateManager.scale(size, size, size);
            GL11.glCallList(hornList[side]);
            GlStateManager.popMatrix();
        }
        GlStateManager.enableCull();
    }
}
