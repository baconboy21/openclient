package com.openclient;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.openclient.compat.Minecraft;
import com.openclient.compat.DynamicTexture;
import net.minecraft.world.entity.Entity;
import com.openclient.compat.ResourceLocation;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Real 3D models made in Blockbench (.bbmodel files). The model replaces your player body (only you, and the title screen,
 * see it). Boxes with textures, groups with rotation, and a simple walk / head-turn animation when bones are named like
 * "head", "left_arm", "right_leg"...
 */
public final class CustomModel {
    private static final String[] FACES = {"north", "east", "south", "west", "up", "down"};

    static final class Cube {
        float[] from = new float[3], to = new float[3], origin = new float[3], rot = new float[3];
        float inflate;
        float[][] uv = new float[6][];     // per face [u1,v1,u2,v2] in texture pixels, null = not drawn
        int[] tex = new int[6];
        int[] frot = new int[6];
    }

    static final class Group {
        String name = "";
        float[] origin = new float[3], rot = new float[3];
        List<Group> kids = new ArrayList<Group>();
        List<Cube> cubes = new ArrayList<Cube>();
        int kind = 0;       // 1 head, 2 right arm, 3 left arm, 4 right leg, 5 left leg
    }

    public static final class Anim {
        public float limbSwing, limbAmount, headYaw, headPitch;
        public Emotes.Pose pose;
    }

    public String name = "";
    private final Group root = new Group();
    private int resW = 16, resH = 16;
    private ResourceLocation[] tex = new ResourceLocation[0];
    private float minX = 1e9f, minY = 1e9f, minZ = 1e9f, maxX = -1e9f, maxY = -1e9f, maxZ = -1e9f;
    private boolean hasLimbs = false;
    public int cubeCount = 0;

    // smooth mesh models (.obj)
    private float[] mvx;                 // x,y,z per vertex
    private float[] mnx;                 // normals, same layout
    private int[] mface;                 // 3 vertex indices per triangle
    private int[] mfmat;                 // material per triangle
    private float[][] mcol;              // r,g,b per material
    private static final int MAX_TRIS = 150000;

    private static CustomModel current;
    private static String loadedFile = null;
    private static boolean tried = false;
    public static String status = "";

    private static void note(String s) {
        status = s;
        if (Registry.customModel != null) Registry.customModel.note = s;
    }

    /** Opens a file picker (in the background) for a .bbmodel file. */
    public static void chooseFile() {
        new Thread(new Runnable() {
            public void run() {
                try { javax.swing.UIManager.setLookAndFeel(javax.swing.UIManager.getSystemLookAndFeelClassName()); } catch (Exception ignored) {}
                com.openclient.compat.FileChooser fc = new com.openclient.compat.FileChooser();
                fc.setDialogTitle("Choose a model (.bbmodel from Blockbench, or .obj)");
                fc.setFileFilter(new com.openclient.compat.FileChooser.Filter("3D model (.bbmodel, .obj)", "bbmodel", "obj"));
                if (fc.showOpenDialog(null) == com.openclient.compat.FileChooser.APPROVE_OPTION) {
                    final File f = fc.getSelectedFile();
                    Minecraft.getMinecraft().execute(new Runnable() {
                        public void run() { choose(f); }
                    });
                }
            }
        }).start();
    }

    private CustomModel() {}

    // ------------------------------------------------------------------ files

    public static File dir() {
        File d = new File(Minecraft.getMinecraft().mcDataDir, "openclient/models");
        d.mkdirs();
        return d;
    }

    private static final String[] BUILT_IN = {"tung_tung_sahur_3d.obj", "big_buddy.bbmodel"};
    /** Old built-in models that were removed: deleted from the models folder so they stop showing up. */
    private static final String[] REMOVED = {"tung_tung_sahur.bbmodel"};

    /** The models that come inside the mod (Tung Tung Sahur) are copied into the models folder the first time. */
    private static void installBuiltIns() {
        for (String n : REMOVED) {
            File old = new File(dir(), n);
            if (old.isFile()) old.delete();
            if (n.equals(Settings.getStr("custommodel.file", ""))) Settings.set("custommodel.file", "tung_tung_sahur_3d.obj");
        }
        for (String n : BUILT_IN) {
            File f = new File(dir(), n);
            if (f.exists()) continue;
            java.io.InputStream in = null;
            try {
                in = CustomModel.class.getResourceAsStream("/assets/openclient/models/" + n);
                if (in != null) java.nio.file.Files.copy(in, f.toPath());
            } catch (Exception ignored) {
            } finally {
                if (in != null) try { in.close(); } catch (Exception ignored) {}
            }
        }
    }

    public static List<File> saved() {
        installBuiltIns();
        List<File> l = new ArrayList<File>();
        File[] fs = dir().listFiles();
        if (fs != null) {
            for (File f : fs) if (f.isFile() && (f.getName().toLowerCase().endsWith(".bbmodel") || f.getName().toLowerCase().endsWith(".obj"))) l.add(f);
        }
        java.util.Collections.sort(l);
        return l;
    }

    /** Copies a model into the openclient/models folder and uses it. Game thread. */
    public static void choose(File src) {
        try {
            File dst = new File(dir(), src.getName());
            if (!dst.getCanonicalPath().equals(src.getCanonicalPath())) {
                java.nio.file.Files.copy(src.toPath(), dst.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
            // the texture can sit next to the model instead of inside it
            File[] sib = src.getParentFile() == null ? null : src.getParentFile().listFiles();
            if (sib != null) {
                for (File s : sib) {
                    String n = s.getName().toLowerCase();
                    if (s.isFile() && (n.endsWith(".png") || n.endsWith(".mtl")) && !new File(dir(), s.getName()).exists()) {
                        try { java.nio.file.Files.copy(s.toPath(), new File(dir(), s.getName()).toPath()); } catch (Exception ignored) {}
                    }
                }
            }
            use(dst);
        } catch (Exception e) {
            note("Could not copy that file.");
        }
    }

    public static void use(File f) {
        if (Registry.customModel != null) Registry.customModel.setOn(true);      // picking a model also turns the module on
        Settings.set("custommodel.file", f.getName());
        Settings.save();
        loadedFile = null;
        tried = false;
        current = null;
        ensure();
        try {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc.thePlayer != null) mc.thePlayer.displayClientMessage(net.minecraft.network.chat.Component.literal("\u00a77[OpenClient] " + status), false);
        } catch (Throwable ignored) {}
    }

    public static void clear() {
        Settings.set("custommodel.file", "");
        Settings.save();
        current = null;
        loadedFile = null;
        tried = true;
        note("Using the normal player body.");
    }

    public static void next() {
        List<File> l = saved();
        if (l.isEmpty()) { note("No saved models yet. Use Choose... first."); return; }
        String cur = Settings.getStr("custommodel.file", "");
        int idx = -1;
        for (int i = 0; i < l.size(); i++) if (l.get(i).getName().equals(cur)) idx = i;
        use(l.get((idx + 1) % l.size()));
    }

    /** Loads the model the player picked (once). */
    public static void ensure() {
        String f = Settings.getStr("custommodel.file", "");
        if (f.length() == 0) { current = null; return; }
        if (f.equals(loadedFile) && (current != null || tried)) return;
        loadedFile = f;
        tried = true;
        File file = new File(dir(), f);
        if (!file.exists()) { note("Model file is missing: " + f); current = null; return; }
        try {
            current = load(file);
            note("Model: " + current.name + (current.mface != null ? " (" + current.mface.length / 3 + " triangles, bobs when you walk)" : " (" + current.cubeCount + " boxes)" + (current.hasLimbs ? ", walks" : ", no arms/legs found: it will bob")) + ". Press F5 to see yourself.");
        } catch (Throwable t) {
            current = null;
            note("Could not read that model (" + t.getClass().getSimpleName() + ": " + t.getMessage() + ")");
            System.out.println("[OpenClient] model error: " + t);
        }
    }

    /** The model to draw for this entity (only you), or null for the normal body. */
    public static CustomModel activeFor(Entity e) {
        Module m = Registry.customModel;
        if (m == null || !m.isOn()) return null;
        if (e != Minecraft.getMinecraft().thePlayer) return null;
        ensure();
        return current;
    }

    /** How tall the model is in blocks in the world (for the name tag), or the normal body height. */
    public static float topBlocks(Entity e, float normal) {
        CustomModel c = activeFor(e);
        if (c == null) return normal;
        Module m = Registry.customModel;
        float h = m.getB("orig") ? c.height() / 16f : m.getF("height");
        return Math.max(h, 0.5f);
    }

    public static CustomModel forMenu() {
        Module m = Registry.customModel;
        if (m == null || !m.isOn() || !m.getB("menu")) return null;
        ensure();
        return current;
    }

    // ------------------------------------------------------------------ parsing

    private static float[] arr(JsonObject o, String k, float d) {
        float[] r = {d, d, d};
        if (o.has(k) && o.get(k).isJsonArray()) {
            JsonArray a = o.getAsJsonArray(k);
            for (int i = 0; i < 3 && i < a.size(); i++) {
                try { r[i] = a.get(i).getAsFloat(); } catch (Exception ignored) {}
            }
        }
        return r;
    }

    static CustomModel load(File f) throws Exception {
        if (f.getName().toLowerCase().endsWith(".obj")) return loadObj(f);
        InputStreamReader in = new InputStreamReader(new FileInputStream(f), "UTF-8");
        JsonObject root;
        try { root = new JsonParser().parse(in).getAsJsonObject(); } finally { in.close(); }
        CustomModel m = new CustomModel();
        m.name = root.has("name") ? root.get("name").getAsString() : f.getName();
        if (root.has("meta") && root.get("meta").isJsonObject()) {
            // nothing needed, but make sure it really is a Blockbench file
        }
        if (root.has("resolution") && root.get("resolution").isJsonObject()) {
            JsonObject r = root.getAsJsonObject("resolution");
            m.resW = Math.max(1, r.get("width").getAsInt());
            m.resH = Math.max(1, r.get("height").getAsInt());
        }
        // textures
        List<ResourceLocation> texList = new ArrayList<ResourceLocation>();
        if (root.has("textures") && root.get("textures").isJsonArray()) {
            int ti = 0;
            for (JsonElement te : root.getAsJsonArray("textures")) {
                BufferedImage img = null;
                try {
                    JsonObject t = te.getAsJsonObject();
                    String src = t.has("source") ? t.get("source").getAsString() : "";
                    int comma = src.indexOf("base64,");
                    if (comma >= 0) {
                        byte[] b = java.util.Base64.getDecoder().decode(src.substring(comma + 7));
                        img = ImageIO.read(new ByteArrayInputStream(b));
                    }
                    if (img == null && t.has("name")) {      // png next to the model
                        File tf = new File(f.getParentFile(), t.get("name").getAsString());
                        if (!tf.exists()) tf = new File(f.getParentFile(), t.get("name").getAsString() + ".png");
                        if (tf.exists()) img = ImageIO.read(tf);
                    }
                } catch (Exception ignored) {}
                if (img == null) { texList.add(null); continue; }
                texList.add(Minecraft.getMinecraft().getTextureManager().getDynamicTextureLocation("ocmodel" + (ti++) + "_" + System.nanoTime(), new DynamicTexture(img)));
            }
        }
        m.tex = texList.toArray(new ResourceLocation[0]);
        // cubes
        Map<String, Cube> cubes = new HashMap<String, Cube>();
        if (root.has("elements") && root.get("elements").isJsonArray()) {
            for (JsonElement ee : root.getAsJsonArray("elements")) {
                JsonObject e = ee.getAsJsonObject();
                if (e.has("type") && !"cube".equals(e.get("type").getAsString())) continue;
                if (e.has("export") && !e.get("export").getAsBoolean()) continue;
                Cube c = m.cube(e);
                String id = e.has("uuid") ? e.get("uuid").getAsString() : "x" + cubes.size();
                cubes.put(id, c);
            }
        }
        // groups (outliner)
        if (root.has("outliner") && root.get("outliner").isJsonArray()) {
            for (JsonElement oe : root.getAsJsonArray("outliner")) m.node(oe, m.root, cubes, false);
        } else {
            m.root.cubes.addAll(cubes.values());
        }
        m.cubeCount = cubes.size();
        if (m.cubeCount == 0) throw new IllegalStateException("no boxes in file");
        if (m.minX > m.maxX) throw new IllegalStateException("empty model");
        m.classify(m.root, false);
        return m;
    }


    // ------------------------------------------------------------------ .obj meshes

    private static float[] grow(float[] a, int need) {
        return need <= a.length ? a : Arrays.copyOf(a, Math.max(need, a.length * 2));
    }

    private static int[] grow(int[] a, int need) {
        return need <= a.length ? a : Arrays.copyOf(a, Math.max(need, a.length * 2));
    }

    static CustomModel loadObj(File f) throws Exception {
        CustomModel m = new CustomModel();
        m.name = f.getName().replaceFirst("\\.obj$", "");
        float[] v = new float[3000], n = new float[3000];
        int vc = 0, nc = 0;
        int[] fv = new int[3000], fn = new int[3000], fm = new int[1000];
        int tc = 0;
        List<String> matNames = new ArrayList<String>();
        Map<String, float[]> kd = new HashMap<String, float[]>();
        int cur = -1;
        java.io.BufferedReader br = new java.io.BufferedReader(new InputStreamReader(new FileInputStream(f), "UTF-8"), 1 << 16);
        String line;
        String mtllib = null;
        while ((line = br.readLine()) != null) {
            if (line.length() < 2) continue;
            char c0 = line.charAt(0);
            if (c0 == 'v') {
                char c1 = line.charAt(1);
                if (c1 == ' ') {
                    String[] p = line.trim().split("\\s+");
                    v = grow(v, (vc + 1) * 3);
                    v[vc * 3] = Float.parseFloat(p[1]); v[vc * 3 + 1] = Float.parseFloat(p[2]); v[vc * 3 + 2] = Float.parseFloat(p[3]);
                    vc++;
                } else if (c1 == 'n') {
                    String[] p = line.trim().split("\\s+");
                    n = grow(n, (nc + 1) * 3);
                    n[nc * 3] = Float.parseFloat(p[1]); n[nc * 3 + 1] = Float.parseFloat(p[2]); n[nc * 3 + 2] = Float.parseFloat(p[3]);
                    nc++;
                }
            } else if (c0 == 'f' && line.charAt(1) == ' ') {
                String[] p = line.trim().split("\\s+");
                int k = p.length - 1;
                int[] vi = new int[k], ni = new int[k];
                for (int i = 0; i < k; i++) {
                    String[] q = p[i + 1].split("/", -1);
                    int a = Integer.parseInt(q[0]);
                    vi[i] = a < 0 ? vc + a : a - 1;
                    ni[i] = -1;
                    if (q.length >= 3 && q[2].length() > 0) { int b = Integer.parseInt(q[2]); ni[i] = b < 0 ? nc + b : b - 1; }
                }
                for (int i = 1; i + 1 < k; i++) {
                    fv = grow(fv, (tc + 1) * 3); fn = grow(fn, (tc + 1) * 3); fm = grow(fm, tc + 1);
                    fv[tc * 3] = vi[0]; fv[tc * 3 + 1] = vi[i]; fv[tc * 3 + 2] = vi[i + 1];
                    fn[tc * 3] = ni[0]; fn[tc * 3 + 1] = ni[i]; fn[tc * 3 + 2] = ni[i + 1];
                    fm[tc] = Math.max(0, cur);
                    tc++;
                }
            } else if (line.startsWith("usemtl")) {
                String nm = line.substring(6).trim();
                int idx = matNames.indexOf(nm);
                if (idx < 0) { matNames.add(nm); idx = matNames.size() - 1; }
                cur = idx;
            } else if (line.startsWith("#kd ")) {          // our own colour lines: #kd name r g b
                String[] p = line.trim().split("\\s+");
                if (p.length >= 5) kd.put(p[1], new float[]{Float.parseFloat(p[2]), Float.parseFloat(p[3]), Float.parseFloat(p[4])});
            } else if (line.startsWith("mtllib")) {
                mtllib = line.substring(6).trim();
            }
        }
        br.close();
        if (matNames.isEmpty()) matNames.add("default");
        if (tc == 0 || vc == 0) throw new IllegalStateException("no triangles in file");
        // colours from the .mtl next to the file (Kd), if we do not have our own
        if (mtllib != null) {
            File mf = new File(f.getParentFile(), mtllib);
            if (mf.isFile()) {
                try {
                    java.io.BufferedReader mr = new java.io.BufferedReader(new InputStreamReader(new FileInputStream(mf), "UTF-8"));
                    String cn = null, l2;
                    while ((l2 = mr.readLine()) != null) {
                        l2 = l2.trim();
                        if (l2.startsWith("newmtl")) cn = l2.substring(6).trim();
                        else if (l2.startsWith("Kd ") && cn != null && !kd.containsKey(cn)) {
                            String[] p = l2.split("\\s+");
                            kd.put(cn, new float[]{Float.parseFloat(p[1]), Float.parseFloat(p[2]), Float.parseFloat(p[3])});
                        }
                    }
                    mr.close();
                } catch (Exception ignored) {}
            }
        }
        m.mcol = new float[matNames.size()][];
        for (int i = 0; i < matNames.size(); i++) {
            float[] c = kd.get(matNames.get(i));
            if (c == null) c = matNames.get(i).toLowerCase().contains("wood") ? new float[]{0.70f, 0.49f, 0.27f} : new float[]{0.8f, 0.8f, 0.8f};
            m.mcol[i] = c;
        }
        m.mvx = Arrays.copyOf(v, vc * 3);
        m.mface = Arrays.copyOf(fv, tc * 3);
        m.mfmat = Arrays.copyOf(fm, tc);
        boolean haveN = nc > 0;
        for (int i = 0; i < tc * 3 && haveN; i++) if (fn[i] < 0 || fn[i] != fv[i] || fn[i] >= nc) haveN = false;
        if (haveN && nc == vc) m.mnx = Arrays.copyOf(n, nc * 3);
        if (tc > MAX_TRIS) m.simplify(MAX_TRIS);
        if (m.mnx == null) m.computeNormals();
        // size, then ground at 0 and centred
        float x0 = 1e9f, y0 = 1e9f, z0 = 1e9f, x1 = -1e9f, y1 = -1e9f, z1 = -1e9f;
        for (int i = 0; i < m.mvx.length; i += 3) {
            x0 = Math.min(x0, m.mvx[i]); x1 = Math.max(x1, m.mvx[i]);
            y0 = Math.min(y0, m.mvx[i + 1]); y1 = Math.max(y1, m.mvx[i + 1]);
            z0 = Math.min(z0, m.mvx[i + 2]); z1 = Math.max(z1, m.mvx[i + 2]);
        }
        m.minX = x0; m.maxX = x1; m.minY = y0; m.maxY = y1; m.minZ = z0; m.maxZ = z1;
        // OBJ files are measured in blocks-ish units; treat 1 unit = 16 "pixels" so the same height maths works
        for (int i = 0; i < m.mvx.length; i++) m.mvx[i] *= 16f;
        m.minX *= 16f; m.maxX *= 16f; m.minY *= 16f; m.maxY *= 16f; m.minZ *= 16f; m.maxZ *= 16f;
        m.cubeCount = tc;
        return m;
    }

    private void computeNormals() {
        int nv = mvx.length / 3;
        mnx = new float[nv * 3];
        for (int t = 0; t < mface.length; t += 3) {
            int a = mface[t] * 3, b = mface[t + 1] * 3, c = mface[t + 2] * 3;
            float ux = mvx[b] - mvx[a], uy = mvx[b + 1] - mvx[a + 1], uz = mvx[b + 2] - mvx[a + 2];
            float wx = mvx[c] - mvx[a], wy = mvx[c + 1] - mvx[a + 1], wz = mvx[c + 2] - mvx[a + 2];
            float nx = uy * wz - uz * wy, ny = uz * wx - ux * wz, nz = ux * wy - uy * wx;
            for (int k = 0; k < 3; k++) {
                int vi = mface[t + k] * 3;
                mnx[vi] += nx; mnx[vi + 1] += ny; mnx[vi + 2] += nz;
            }
        }
        for (int i = 0; i < nv * 3; i += 3) {
            float l = (float) Math.sqrt(mnx[i] * mnx[i] + mnx[i + 1] * mnx[i + 1] + mnx[i + 2] * mnx[i + 2]);
            if (l > 1e-9f) { mnx[i] /= l; mnx[i + 1] /= l; mnx[i + 2] /= l; }
        }
    }

    /** Too many triangles for the game: merge nearby points on a grid until it is small enough. */
    private void simplify(int maxTris) {
        float x0 = 1e9f, y0 = 1e9f, z0 = 1e9f, x1 = -1e9f, y1 = -1e9f, z1 = -1e9f;
        for (int i = 0; i < mvx.length; i += 3) {
            x0 = Math.min(x0, mvx[i]); x1 = Math.max(x1, mvx[i]);
            y0 = Math.min(y0, mvx[i + 1]); y1 = Math.max(y1, mvx[i + 1]);
            z0 = Math.min(z0, mvx[i + 2]); z1 = Math.max(z1, mvx[i + 2]);
        }
        float dim = Math.max(x1 - x0, Math.max(y1 - y0, z1 - z0));
        float cell = dim / 80f;
        int[] bestFace = null, bestMat = null;
        float[] bestV = null;
        for (int iter = 0; iter < 8; iter++) {
            Map<Long, Integer> ids = new HashMap<Long, Integer>();
            int nv = mvx.length / 3;
            int[] cid = new int[nv];
            float[] sum = new float[nv * 3];
            int[] cnt = new int[nv];
            int nc = 0;
            for (int i = 0; i < nv; i++) {
                long kx = (long) Math.floor((mvx[i * 3] - x0) / cell), ky = (long) Math.floor((mvx[i * 3 + 1] - y0) / cell), kz = (long) Math.floor((mvx[i * 3 + 2] - z0) / cell);
                Long key = Long.valueOf((kx * 4096L + ky) * 4096L + kz);
                Integer id = ids.get(key);
                if (id == null) { id = Integer.valueOf(nc++); ids.put(key, id); }
                cid[i] = id.intValue();
                sum[id * 3] += mvx[i * 3]; sum[id * 3 + 1] += mvx[i * 3 + 1]; sum[id * 3 + 2] += mvx[i * 3 + 2];
                cnt[id]++;
            }
            int[] nf = new int[mface.length], nm = new int[mfmat.length];
            int k = 0;
            for (int t = 0; t < mface.length; t += 3) {
                int a = cid[mface[t]], b = cid[mface[t + 1]], c = cid[mface[t + 2]];
                if (a == b || b == c || a == c) continue;
                nf[k * 3] = a; nf[k * 3 + 1] = b; nf[k * 3 + 2] = c;
                nm[k] = mfmat[t / 3];
                k++;
            }
            float[] nvv = new float[nc * 3];
            for (int i = 0; i < nc; i++) { nvv[i * 3] = sum[i * 3] / cnt[i]; nvv[i * 3 + 1] = sum[i * 3 + 1] / cnt[i]; nvv[i * 3 + 2] = sum[i * 3 + 2] / cnt[i]; }
            bestFace = Arrays.copyOf(nf, k * 3);
            bestMat = Arrays.copyOf(nm, k);
            bestV = nvv;
            if (k <= maxTris) break;
            cell *= 1.4f;
        }
        mvx = bestV;
        mface = bestFace;
        mfmat = bestMat;
        mnx = null;
    }

    private Cube cube(JsonObject e) {
        Cube c = new Cube();
        c.from = arr(e, "from", 0f);
        c.to = arr(e, "to", 0f);
        c.origin = e.has("origin") ? arr(e, "origin", 0f) : new float[]{(c.from[0] + c.to[0]) / 2, (c.from[1] + c.to[1]) / 2, (c.from[2] + c.to[2]) / 2};
        c.rot = arr(e, "rotation", 0f);
        c.inflate = e.has("inflate") ? e.get("inflate").getAsFloat() : 0f;
        boolean box = e.has("box_uv") && e.get("box_uv").getAsBoolean();
        boolean mirror = e.has("mirror_uv") && e.get("mirror_uv").getAsBoolean();
        float w = Math.abs(c.to[0] - c.from[0]), h = Math.abs(c.to[1] - c.from[1]), d = Math.abs(c.to[2] - c.from[2]);
        if (box) {
            float u = 0, v = 0;
            if (e.has("uv_offset") && e.get("uv_offset").isJsonArray()) {
                u = e.getAsJsonArray("uv_offset").get(0).getAsFloat();
                v = e.getAsJsonArray("uv_offset").get(1).getAsFloat();
            }
            w = (float) Math.floor(w); h = (float) Math.floor(h); d = (float) Math.floor(d);
            float[][] b = new float[6][];
            b[0] = new float[]{u + d, v + d, u + d + w, v + d + h};                   // north
            b[1] = new float[]{u, v + d, u + d, v + d + h};                           // east
            b[2] = new float[]{u + d + w + d, v + d, u + d + w + d + w, v + d + h};   // south
            b[3] = new float[]{u + d + w, v + d, u + d + w + d, v + d + h};           // west
            b[4] = new float[]{u + d, v, u + d + w, v + d};                           // up
            b[5] = new float[]{u + d + w, v + d, u + d + w + w, v};                   // down (flipped)
            if (mirror) {
                for (float[] q : b) { float t = q[0]; q[0] = q[2]; q[2] = t; }
                float[] t = b[1]; b[1] = b[3]; b[3] = t;
            }
            for (int i = 0; i < 6; i++) { c.uv[i] = b[i]; c.tex[i] = 0; }
            if (e.has("faces") && e.get("faces").isJsonObject()) {     // texture index per face still comes from faces
                JsonObject fo = e.getAsJsonObject("faces");
                for (int i = 0; i < 6; i++) {
                    if (fo.has(FACES[i]) && fo.get(FACES[i]).isJsonObject()) {
                        JsonObject fa = fo.getAsJsonObject(FACES[i]);
                        if (fa.has("texture") && fa.get("texture").isJsonNull()) c.uv[i] = null;
                        else if (fa.has("texture")) c.tex[i] = fa.get("texture").getAsInt();
                    }
                }
            }
        } else if (e.has("faces") && e.get("faces").isJsonObject()) {
            JsonObject fo = e.getAsJsonObject("faces");
            for (int i = 0; i < 6; i++) {
                if (!fo.has(FACES[i]) || !fo.get(FACES[i]).isJsonObject()) continue;
                JsonObject fa = fo.getAsJsonObject(FACES[i]);
                if (!fa.has("uv") || !fa.get("uv").isJsonArray() || fa.getAsJsonArray("uv").size() < 4) continue;
                if (fa.has("texture") && fa.get("texture").isJsonNull()) continue;
                JsonArray ua = fa.getAsJsonArray("uv");
                c.uv[i] = new float[]{ua.get(0).getAsFloat(), ua.get(1).getAsFloat(), ua.get(2).getAsFloat(), ua.get(3).getAsFloat()};
                c.tex[i] = fa.has("texture") ? fa.get("texture").getAsInt() : 0;
                c.frot[i] = fa.has("rotation") ? ((fa.get("rotation").getAsInt() / 90) % 4 + 4) % 4 : 0;
            }
        }
        // size of the whole model (rotations are ignored: good enough for centering)
        for (int i = 0; i < 3; i++) {
            float lo = Math.min(c.from[i], c.to[i]) - c.inflate, hi = Math.max(c.from[i], c.to[i]) + c.inflate;
            if (i == 0) { minX = Math.min(minX, lo); maxX = Math.max(maxX, hi); }
            if (i == 1) { minY = Math.min(minY, lo); maxY = Math.max(maxY, hi); }
            if (i == 2) { minZ = Math.min(minZ, lo); maxZ = Math.max(maxZ, hi); }
        }
        return c;
    }

    private void node(JsonElement el, Group parent, Map<String, Cube> cubes, boolean unused) {
        if (el.isJsonPrimitive()) {
            Cube c = cubes.get(el.getAsString());
            if (c != null) parent.cubes.add(c);
            return;
        }
        if (!el.isJsonObject()) return;
        JsonObject o = el.getAsJsonObject();
        Group g = new Group();
        g.name = o.has("name") ? o.get("name").getAsString() : "";
        g.origin = arr(o, "origin", 0f);
        g.rot = arr(o, "rotation", 0f);
        parent.kids.add(g);
        if (o.has("children") && o.get("children").isJsonArray()) {
            for (JsonElement ce : o.getAsJsonArray("children")) node(ce, g, cubes, false);
        }
    }

    private static boolean has(String n, String side) {
        if (n.contains(side)) return true;
        String s = side.substring(0, 1);
        return n.matches(".*(^|[^a-z])" + s + "([^a-z]|$).*") || n.matches(".*" + s + "_?(arm|leg|hand|foot).*") || n.matches(".*(arm|leg|hand|foot)_?" + s + "$");
    }

    private void classify(Group g, boolean inside) {
        String n = g.name.toLowerCase();
        if (!inside && g != root) {
            if (n.contains("head")) g.kind = 1;
            else if (n.contains("arm")) g.kind = has(n, "left") ? 3 : (has(n, "right") ? 2 : 0);
            else if (n.contains("leg")) g.kind = has(n, "left") ? 5 : (has(n, "right") ? 4 : 0);
            if (g.kind >= 2) hasLimbs = true;
        }
        for (Group k : g.kids) classify(k, inside || g.kind != 0);
    }

    // ------------------------------------------------------------------ drawing

    /** Height of the model in its own pixels. */
    public float height() { return Math.max(1f, maxY - minY); }

    // ------------------------------------------------------------------ first person (Tung Tung Sahur arm and bat)

    /** A small extra mesh that comes inside the mod (arm or bat), already placed where Minecraft draws the arm / sword. */
    static final class Part {
        float[] v, n;     // 3 floats per corner, 3 corners per triangle
        float r, g, b;

    }

    private static Part arm, bat;
    private static boolean partsTried = false;

    private static Part loadPart(String res, float r, float g, float b) {
        java.io.InputStream in = CustomModel.class.getResourceAsStream("/assets/openclient/models/" + res);
        if (in == null) return null;
        try {
            java.io.BufferedReader br = new java.io.BufferedReader(new InputStreamReader(in, "UTF-8"));
            List<float[]> vs = new ArrayList<float[]>();
            List<int[]> fs = new ArrayList<int[]>();
            String line;
            while ((line = br.readLine()) != null) {
                String[] p = line.trim().split("\\s+");
                if (p[0].equals("v") && p.length >= 4) vs.add(new float[]{Float.parseFloat(p[1]), Float.parseFloat(p[2]), Float.parseFloat(p[3])});
                else if (p[0].equals("f") && p.length >= 4) fs.add(new int[]{Integer.parseInt(p[1]) - 1, Integer.parseInt(p[2]) - 1, Integer.parseInt(p[3]) - 1});
            }
            br.close();
            // smooth normals per corner
            float[][] vn = new float[vs.size()][3];
            for (int[] f : fs) {
                float[] a = vs.get(f[0]), b2 = vs.get(f[1]), c = vs.get(f[2]);
                float ux = b2[0] - a[0], uy = b2[1] - a[1], uz = b2[2] - a[2], wx = c[0] - a[0], wy = c[1] - a[1], wz = c[2] - a[2];
                float nx = uy * wz - uz * wy, ny = uz * wx - ux * wz, nz = ux * wy - uy * wx;
                for (int k : f) { vn[k][0] += nx; vn[k][1] += ny; vn[k][2] += nz; }
            }
            Part pt = new Part();
            pt.v = new float[fs.size() * 9];
            pt.n = new float[fs.size() * 9];
            int o = 0;
            for (int[] f : fs) {
                for (int k : f) {
                    float[] p3 = vs.get(k), q = vn[k];
                    float l = (float) Math.sqrt(q[0] * q[0] + q[1] * q[1] + q[2] * q[2]);
                    if (l < 1e-9f) l = 1f;
                    pt.v[o] = p3[0]; pt.v[o + 1] = p3[1]; pt.v[o + 2] = p3[2];
                    pt.n[o] = q[0] / l; pt.n[o + 1] = q[1] / l; pt.n[o + 2] = q[2] / l;
                    o += 3;
                }
            }
            pt.r = r; pt.g = g; pt.b = b;
            return pt;
        } catch (Exception e) {
            return null;
        }
    }

    /** True when you are the Tung Tung Sahur (3D) and want its arm and bat in first person. */
    public static boolean tungFirstPerson() {
        Module m = Registry.customModel;
        if (m == null || !m.isOn() || !m.getB("fparm")) return false;
        if (!Settings.getStr("custommodel.file", "").toLowerCase().startsWith("tung_tung_sahur_3d")) return false;
        if (!partsTried) {
            partsTried = true;
            arm = loadPart("tung_arm.part", 0.70f, 0.49f, 0.27f);
            bat = loadPart("tung_bat.part", 0.62f, 0.42f, 0.22f);
        }
        return arm != null && bat != null;
    }

    static Part arm() { return arm; }
    static Part bat() { return bat; }

    // ------------------------------------------------------------------ drawing (1.21.11)

    private static final float DEG = (float) Math.toDegrees(1.0);
    private float curK = 1f / 16f;
    private static ResourceLocation white;

    /** A plain white picture: smooth .obj models are colored by their materials, so they use this. */
    private static net.minecraft.resources.Identifier white() {
        if (white == null) {
            java.awt.image.BufferedImage b = new java.awt.image.BufferedImage(4, 4, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            for (int y = 0; y < 4; y++) for (int x = 0; x < 4; x++) b.setRGB(x, y, 0xFFFFFFFF);
            white = Minecraft.getMinecraft().getTextureManager().getDynamicTextureLocation("ocmodel_white", new DynamicTexture(b));
        }
        return white.id();
    }

    /** Which pictures this model uses (-1 = the white one for .obj colors). */
    private int[] usedTextures() {
        if (mface != null) return new int[]{-1};
        List<Integer> l = new ArrayList<Integer>();
        for (int i = 0; i < tex.length; i++) if (tex[i] != null) l.add(i);
        int[] r = new int[l.size()];
        for (int i = 0; i < r.length; i++) r[i] = l.get(i);
        return r;
    }

    private net.minecraft.resources.Identifier texId(int ti) { return ti < 0 ? white() : tex[ti].id(); }

    /** In the world: one batch per picture. The PoseStack stands at the feet, already turned. */
    public void submit(com.mojang.blaze3d.vertex.PoseStack ps, net.minecraft.client.renderer.SubmitNodeCollector c, final Anim a, final float blocks, final int light) {
        for (final int ti : usedTextures()) {
            c.submitCustomGeometry(ps, net.minecraft.client.renderer.rendertype.RenderTypes.entityCutoutNoCull(texId(ti)), (pose, vc) -> {
                com.mojang.blaze3d.vertex.PoseStack l = new com.mojang.blaze3d.vertex.PoseStack();
                l.last().set(pose);
                emit(l, vc, a, blocks, light, ti);
            });
        }
    }

    /** On the title screen (drawn straight into a picture). */
    public void buffer(com.mojang.blaze3d.vertex.PoseStack ps, net.minecraft.client.renderer.MultiBufferSource bs, Anim a, float blocks, int light) {
        for (int ti : usedTextures()) emit(ps, bs.getBuffer(net.minecraft.client.renderer.rendertype.RenderTypes.entityCutoutNoCull(texId(ti))), a, blocks, light, ti);
    }

    /** Draws the faces that use picture ti, standing on the ground at the origin, front facing -Z. blocks = height (0 = Blockbench size). */
    private void emit(com.mojang.blaze3d.vertex.PoseStack ps, com.mojang.blaze3d.vertex.VertexConsumer vc, Anim a, float blocks, int light, int ti) {
        float k = blocks > 0f ? blocks / height() : 1f / 16f;
        curK = k;
        ps.pushPose();
        bodyEmote(ps, a, blocks > 0f ? blocks : height() / 16f);
        ps.scale(k, k, k);
        ps.translate(-(minX + maxX) / 2f, -minY, -(minZ + maxZ) / 2f);
        float bob = 0f;
        if (!hasLimbs && a != null) bob = (float) Math.abs(Math.sin(a.limbSwing * 0.6662f * 2f)) * 2.0f * a.limbAmount;
        if (bob != 0f) ps.translate(0f, bob, 0f);
        if (mface != null) emitMesh(ps.last(), vc, light);
        else drawGroup(ps, vc, root, a, ti, light);
        ps.popPose();
    }

    private static void rx(com.mojang.blaze3d.vertex.PoseStack ps, float d) { if (d != 0f) ps.mulPose(com.mojang.math.Axis.XP.rotationDegrees(d)); }
    private static void ry(com.mojang.blaze3d.vertex.PoseStack ps, float d) { if (d != 0f) ps.mulPose(com.mojang.math.Axis.YP.rotationDegrees(d)); }
    private static void rz(com.mojang.blaze3d.vertex.PoseStack ps, float d) { if (d != 0f) ps.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(d)); }

    private static void vtx(com.mojang.blaze3d.vertex.PoseStack.Pose p, com.mojang.blaze3d.vertex.VertexConsumer vc, float x, float y, float z,
                            int argb, float u, float v, int light, float nx, float ny, float nz) {
        vc.addVertex(p, x, y, z).setColor(argb).setUv(u, v).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
    }

    private void emitMesh(com.mojang.blaze3d.vertex.PoseStack.Pose p, com.mojang.blaze3d.vertex.VertexConsumer vc, int light) {
        for (int t = 0; t < mfmat.length; t++) {
            float[] c = mcol[mfmat[t]];
            int argb = 0xFF000000 | (Math.round(Math.min(1f, c[0]) * 255) << 16) | (Math.round(Math.min(1f, c[1]) * 255) << 8) | Math.round(Math.min(1f, c[2]) * 255);
            for (int k = 0; k < 4; k++) {                    // a triangle drawn as a quad with the last corner twice
                int vi = mface[t * 3 + Math.min(k, 2)] * 3;
                vtx(p, vc, mvx[vi], mvx[vi + 1], mvx[vi + 2], argb, 0.5f, 0.5f, light, mnx[vi], mnx[vi + 1], mnx[vi + 2]);
            }
        }
    }

    /** Moves the whole model for an emote: the torso track if the emote has one, otherwise a happy sway so every model can dance. */
    private void bodyEmote(com.mojang.blaze3d.vertex.PoseStack ps, Anim a, float hBlocks) {
        if (a == null || a.pose == null) return;
        Emotes.Pose p = a.pose;
        float pivot = hBlocks * 0.5f;
        if (p.has[1]) {
            ps.translate(p.dx[1] / 16f, -p.dy[1] / 16f, p.dz[1] / 16f);
            ps.translate(0f, pivot, 0f);
            rz(ps, -p.roll[1] * p.k * DEG);
            ry(ps, p.yaw[1] * p.k * DEG);
            rx(ps, p.pitch[1] * p.k * DEG);
            ps.translate(0f, -pivot, 0f);
        } else if (!hasLimbs) {
            float w = (float) Math.sin(p.t * 7.85f);
            ps.translate(0f, Math.abs(w) * 0.12f * p.k * hBlocks, 0f);
            ps.translate(0f, pivot, 0f);
            rz(ps, w * 9f * p.k);
            ps.translate(0f, -pivot, 0f);
        }
    }

    /** Emote on one arm / leg / head: position moves a little, angles blend from the normal pose to the emote's. */
    private void emoteLimb(com.mojang.blaze3d.vertex.PoseStack ps, Group g, Anim a) {
        Emotes.Pose p = a.pose;
        int i = g.kind == 1 ? 0 : g.kind == 2 ? 2 : g.kind == 3 ? 3 : g.kind == 4 ? 4 : 5;
        if (!p.has[i]) return;
        float swing = a.limbSwing * 0.6662f, amp = a.limbAmount * 1.4f;
        float cur;
        if (g.kind == 2 || g.kind == 5) cur = -(float) Math.cos(swing + Math.PI) * amp * DEG;
        else if (g.kind == 3 || g.kind == 4) cur = -(float) Math.cos(swing) * amp * DEG;
        else cur = -a.headPitch;
        ps.translate(p.dx[i] / 16f / curK, -p.dy[i] / 16f / curK, p.dz[i] / 16f / curK);
        if (p.hasRoll[i]) rz(ps, -p.roll[i] * p.k * DEG);
        if (p.hasYaw[i]) ry(ps, p.yaw[i] * p.k * DEG);
        if (p.hasPitch[i]) rx(ps, (-p.pitch[i] * DEG - cur) * p.k);
    }

    private static void rotate(com.mojang.blaze3d.vertex.PoseStack ps, float[] r) {
        rz(ps, r[2]);
        ry(ps, r[1]);
        rx(ps, r[0]);
    }

    private void drawGroup(com.mojang.blaze3d.vertex.PoseStack ps, com.mojang.blaze3d.vertex.VertexConsumer vc, Group g, Anim a, int ti, int light) {
        ps.pushPose();
        if (g != root) {
            ps.translate(g.origin[0], g.origin[1], g.origin[2]);
            rotate(ps, g.rot);
            if (a != null && g.kind != 0) {
                float swing = a.limbSwing * 0.6662f, amp = a.limbAmount * 1.4f;
                if (g.kind == 1) {
                    ry(ps, -a.headYaw);
                    rx(ps, -a.headPitch);
                } else if (g.kind == 2 || g.kind == 5) {
                    rx(ps, -(float) Math.cos(swing + Math.PI) * amp * DEG);
                } else {
                    rx(ps, -(float) Math.cos(swing) * amp * DEG);
                }
            }
            if (a != null && a.pose != null && g.kind != 0) emoteLimb(ps, g, a);
            ps.translate(-g.origin[0], -g.origin[1], -g.origin[2]);
        }
        for (Cube c : g.cubes) drawCube(ps, vc, c, ti, light);
        for (Group k : g.kids) drawGroup(ps, vc, k, a, ti, light);
        ps.popPose();
    }

    private void drawCube(com.mojang.blaze3d.vertex.PoseStack ps, com.mojang.blaze3d.vertex.VertexConsumer vc, Cube c, int want, int light) {
        boolean any = false;
        for (int i = 0; i < 6; i++) if (c.uv[i] != null && c.tex[i] == want) any = true;
        if (!any) return;
        ps.pushPose();
        if (c.rot[0] != 0f || c.rot[1] != 0f || c.rot[2] != 0f) {
            ps.translate(c.origin[0], c.origin[1], c.origin[2]);
            rotate(ps, c.rot);
            ps.translate(-c.origin[0], -c.origin[1], -c.origin[2]);
        }
        float x0 = Math.min(c.from[0], c.to[0]) - c.inflate, x1 = Math.max(c.from[0], c.to[0]) + c.inflate;
        float y0 = Math.min(c.from[1], c.to[1]) - c.inflate, y1 = Math.max(c.from[1], c.to[1]) + c.inflate;
        float z0 = Math.min(c.from[2], c.to[2]) - c.inflate, z1 = Math.max(c.from[2], c.to[2]) + c.inflate;
        // corners per face: top-left, top-right, bottom-right, bottom-left (seen from outside)
        float[][][] q = {
                {{x1, y1, z0}, {x0, y1, z0}, {x0, y0, z0}, {x1, y0, z0}},   // north
                {{x1, y1, z1}, {x1, y1, z0}, {x1, y0, z0}, {x1, y0, z1}},   // east
                {{x0, y1, z1}, {x1, y1, z1}, {x1, y0, z1}, {x0, y0, z1}},   // south
                {{x0, y1, z0}, {x0, y1, z1}, {x0, y0, z1}, {x0, y0, z0}},   // west
                {{x0, y1, z0}, {x1, y1, z0}, {x1, y1, z1}, {x0, y1, z1}},   // up
                {{x0, y0, z1}, {x1, y0, z1}, {x1, y0, z0}, {x0, y0, z0}}    // down
        };
        float[][] nrm = {{0, 0, -1}, {1, 0, 0}, {0, 0, 1}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}};
        com.mojang.blaze3d.vertex.PoseStack.Pose p = ps.last();
        for (int i = 0; i < 6; i++) {
            if (c.uv[i] == null || c.tex[i] != want) continue;
            float u1 = c.uv[i][0] / resW, v1 = c.uv[i][1] / resH, u2 = c.uv[i][2] / resW, v2 = c.uv[i][3] / resH;
            float[][] uv = {{u1, v1}, {u2, v1}, {u2, v2}, {u1, v2}};
            for (int j = 0; j < 4; j++) {
                float[] t = uv[((j - c.frot[i]) % 4 + 4) % 4];
                vtx(p, vc, q[i][j][0], q[i][j][1], q[i][j][2], 0xFFFFFFFF, t[0], t[1], light, nrm[i][0], nrm[i][1], nrm[i][2]);
            }
        }
        ps.popPose();
    }


    // ------------------------------------------------------------------ first person: the Tung Tung Sahur arm and bat (1.21.11)

    private static void emitPart(Part pt, com.mojang.blaze3d.vertex.PoseStack ps, net.minecraft.client.renderer.SubmitNodeCollector c, final int light) {
        final int argb = 0xFF000000 | (Math.round(pt.r * 255) << 16) | (Math.round(pt.g * 255) << 8) | Math.round(pt.b * 255);
        final float[] v = pt.v, n = pt.n;
        c.submitCustomGeometry(ps, net.minecraft.client.renderer.rendertype.RenderTypes.entityCutoutNoCull(white()), (pose, vc) -> {
            for (int i = 0; i < v.length; i += 9) {
                for (int k = 0; k < 4; k++) {               // triangles drawn as quads with the last corner twice
                    int o = i + Math.min(k, 2) * 3;
                    vtx(pose, vc, v[o], v[o + 1], v[o + 2], argb, 0.5f, 0.5f, light, n[o], n[o + 1], n[o + 2]);
                }
            }
        });
    }

    private static float sin(float f) { return (float) Math.sin(f); }
    private static float sqrt(float f) { return (float) Math.sqrt(f); }
    private static final float PI = (float) Math.PI;

    /** Minecraft's own first-person moves from 1.8.9 (so the bat and arm swing exactly like the real ones). */
    private static void itemTransform(com.mojang.blaze3d.vertex.PoseStack ps, float equip, float swing) {
        ps.translate(0.56f, -0.52f, -0.71999997f);
        ps.translate(0f, equip * -0.6f, 0f);
        ry(ps, 45f);
        float a = sin(swing * swing * PI), b = sin(sqrt(swing) * PI);
        ry(ps, a * -20f);
        rz(ps, b * -20f);
        rx(ps, b * -80f);
        ps.scale(0.4f, 0.4f, 0.4f);
    }

    private static void usedTransform(com.mojang.blaze3d.vertex.PoseStack ps, float swing) {
        ps.translate(-0.4f * sin(sqrt(swing) * PI), 0.2f * sin(sqrt(swing) * PI * 2f), -0.2f * sin(swing * PI));
    }

    private static void blockTransform(com.mojang.blaze3d.vertex.PoseStack ps) {
        ps.translate(-0.5f, 0.2f, 0f);
        ry(ps, 30f);
        rx(ps, -80f);
        ry(ps, 60f);
    }

    private static void batTransform(com.mojang.blaze3d.vertex.PoseStack ps) {
        ps.scale(2f, 2f, 2f);
        ps.translate(0f, 0.25f, 0.125f);
        ry(ps, -135f);
        rz(ps, 25f);
        ps.scale(1.7f, 1.7f, 1.7f);
        ps.scale(0.5f, 0.5f, 0.5f);
    }

    private static void armTransform(com.mojang.blaze3d.vertex.PoseStack ps, float equip, float swing) {
        ps.translate(-0.3f * sin(sqrt(swing) * PI), 0.4f * sin(sqrt(swing) * PI * 2f), -0.4f * sin(swing * PI));
        ps.translate(0.64000005f, -0.6f, -0.71999997f);
        ps.translate(0f, equip * -0.6f, 0f);
        ry(ps, 45f);
        float a = sin(swing * swing * PI), b = sin(sqrt(swing) * PI);
        ry(ps, b * 70f);
        rz(ps, a * -20f);
        ps.translate(-1f, 3.6f, 3.5f);
        rz(ps, 120f);
        rx(ps, 200f);
        ry(ps, -135f);
        ps.translate(5.6f, 0f, 0f);
    }

    /** Your main hand in first person when you are the Tung Tung Sahur: its arm (empty hand) or the bat (sword). True = drawn. */
    public static boolean firstPerson(net.minecraft.client.player.AbstractClientPlayer p, net.minecraft.world.InteractionHand hand, float swing,
                                      net.minecraft.world.item.ItemStack stack, float equip, com.mojang.blaze3d.vertex.PoseStack ps,
                                      net.minecraft.client.renderer.SubmitNodeCollector c, int light) {
        if (hand != net.minecraft.world.InteractionHand.MAIN_HAND || !tungFirstPerson()) return false;
        if (MiscMods.arm(p.getMainArm()) != net.minecraft.world.entity.HumanoidArm.RIGHT) return false;
        boolean sword = stack.is(net.minecraft.tags.ItemTags.SWORDS);
        if (!stack.isEmpty() && !sword) return false;          // other items: Minecraft draws them as normal
        if (p.isInvisible() && stack.isEmpty()) return false;
        ps.pushPose();
        if (sword) {
            if (LooksMods.swordBlocking((net.minecraft.client.player.LocalPlayer) p)) {
                itemTransform(ps, equip, swing);
                blockTransform(ps);
            } else {
                usedTransform(ps, swing);
                itemTransform(ps, equip, swing);
            }
            batTransform(ps);
            emitPart(bat, ps, c, light);
        } else {
            armTransform(ps, equip, swing);
            ps.scale(0.0625f, 0.0625f, 0.0625f);
            emitPart(arm, ps, c, light);
        }
        ps.popPose();
        return true;
    }

    // ------------------------------------------------------------------ your player in the world

    /** Called instead of the normal body for your own player. True = we drew it (the normal body is skipped). */
    public static boolean submitPlayer(net.minecraft.client.renderer.entity.state.AvatarRenderState st, com.mojang.blaze3d.vertex.PoseStack ps,
                                       net.minecraft.client.renderer.SubmitNodeCollector c) {
        net.minecraft.client.player.LocalPlayer me = Minecraft.real().player;
        if (me == null || st.id != me.getId()) return false;
        CustomModel cm = activeFor(me);
        if (cm == null) return false;
        if (st.isInvisible) return true;
        Anim a = new Anim();
        a.headYaw = st.yRot;
        a.headPitch = st.xRot;
        a.limbSwing = st.walkAnimationPos;
        a.limbAmount = st.walkAnimationSpeed;
        a.pose = Emotes.poseOf(me);
        ps.pushPose();
        if (st.isCrouching) ps.translate(0f, -0.125f, 0f);
        ps.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180f - st.bodyRot));
        float blocks = Registry.customModel.getB("orig") ? 0f : Registry.customModel.getF("height");
        cm.submit(ps, c, a, blocks, st.lightCoords);
        ps.popPose();
        return true;
    }

    /** Moves the name tag to the top of the model. */
    public static void nameTagHeight(net.minecraft.client.renderer.entity.state.AvatarRenderState st) {
        net.minecraft.client.player.LocalPlayer me = Minecraft.real().player;
        if (me == null || st.id != me.getId() || st.nameTagAttachment == null) return;
        if (activeFor(me) == null) return;
        float top = topBlocks(me, 1.8f);
        st.nameTagAttachment = new net.minecraft.world.phys.Vec3(st.nameTagAttachment.x, st.nameTagAttachment.y + (top - 1.8f), st.nameTagAttachment.z);
    }

    // ------------------------------------------------------------------ title screen

    /** What the title screen draws: the model, its size and how it moves. */
    public record MenuState(CustomModel model, Anim anim, float blocks, float yaw, int x0, int y0, int x1, int y1, float scale,
                            net.minecraft.client.gui.navigation.ScreenRectangle scissorArea, net.minecraft.client.gui.navigation.ScreenRectangle bounds)
            implements net.minecraft.client.gui.render.state.pip.PictureInPictureRenderState {}

    /** Draws a picture of the model on the title screen (registered with Fabric's special GUI elements). */
    public static final class MenuRenderer extends net.minecraft.client.gui.render.pip.PictureInPictureRenderer<MenuState> {
        public MenuRenderer(net.minecraft.client.renderer.MultiBufferSource.BufferSource bs) { super(bs); }

        @Override public Class<MenuState> getRenderStateClass() { return MenuState.class; }

        @Override protected String getTextureLabel() { return "openclient custom model"; }

        @Override
        protected void renderToTexture(MenuState s, com.mojang.blaze3d.vertex.PoseStack ps) {
            net.minecraft.client.Minecraft.getInstance().gameRenderer.getLighting().setupFor(com.mojang.blaze3d.platform.Lighting.Entry.PLAYER_SKIN);
            ps.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-s.yaw()));
            ps.translate(0f, -0.101f, 0f);                 // where the feet of Minecraft's own skin preview stand
            ps.scale(-1f, -1f, 1f);                        // from the preview's upside-down space to the world's
            s.model().buffer(ps, bufferSource, s.anim(), s.blocks(), 15728880);
            bufferSource.endBatch();
        }
    }

    /** Title screen: puts the model in the same box Minecraft's skin preview would use. True = drawn. */
    public boolean drawMenu(int x0, int y0, int x1, int y1, float scale, float yaw, float swing, float swingAmt, float headYaw, float headPitch) {
        if (com.openclient.compat.Gfx.g == null) return false;
        Module m = Registry.customModel;
        Anim a = new Anim();
        a.limbSwing = swing;
        a.limbAmount = swingAmt;
        a.headYaw = headYaw;
        a.headPitch = headPitch;
        float blocks = m.getB("orig") ? 0f : m.getF("height");
        net.minecraft.client.gui.navigation.ScreenRectangle sc = com.openclient.compat.Gfx.g.scissorStack.peek();
        net.minecraft.client.gui.navigation.ScreenRectangle bounds = net.minecraft.client.gui.render.state.pip.PictureInPictureRenderState.getBounds(x0, y0, x1, y1, sc);
        com.openclient.compat.Gfx.g.guiRenderState.submitPicturesInPictureState(new MenuState(this, a, blocks, yaw, x0, y0, x1, y1, scale, sc, bounds));
        return true;
    }

    public static float menuHeightBlocks() {
        Module m = Registry.customModel;
        CustomModel c = forMenu();
        if (c == null) return 1.8f;
        return m.getB("orig") ? c.height() / 16f : m.getF("height");
    }
}
