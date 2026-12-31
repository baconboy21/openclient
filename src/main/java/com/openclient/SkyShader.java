package com.openclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.shader.Framebuffer;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;

/**
 * The moving sky (a small shader). There are two versions of it:
 * - the flat one behind the title screen (drawn small and stretched up, so it costs almost no FPS),
 * - the dome one for inside the game (it uses the direction you look, so it turns with you).
 * You pick the colors in the mod menu (Menu Sky and Game Sky).
 */
public final class SkyShader {
    private static final String COMMON =
            "#version 120\n"
          + "uniform vec3 c0;\n"
          + "uniform vec3 c1;\n"
          + "uniform vec3 c2;\n"
          + "uniform float amt;\n"
          + "uniform float time;\n"
          + "float hash(vec2 p){ p = fract(p * vec2(0.1031, 0.1030)); p += dot(p, p.yx + 33.33); return fract((p.x + p.y) * p.x); }\n"
          + "float noise(vec2 p){\n"
          + "  vec2 i = floor(p); vec2 f = fract(p);\n"
          + "  f = f * f * (3.0 - 2.0 * f);\n"
          + "  return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x), mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), f.x), f.y);\n"
          + "}\n"
          + "float fbm3(vec2 p){\n"
          + "  float v = 0.0; float a = 0.5;\n"
          + "  for (int i = 0; i < 3; i++) { v += a * noise(p); p = p * 2.03 + vec2(1.7, 9.2); a *= 0.5; }\n"
          + "  return v * 1.14;\n"
          + "}\n"
          + "float fbm4(vec2 p){\n"
          + "  float v = 0.0; float a = 0.5;\n"
          + "  for (int i = 0; i < 4; i++) { v += a * noise(p); p = p * 2.03 + vec2(1.7, 9.2); a *= 0.5; }\n"
          + "  return v * 1.07;\n"
          + "}\n";

    /** Title screen: flat, uses the pixel position. */
    private static final String FRAG_MENU = COMMON
          + "uniform vec2 res;\n"
          + "void main(){\n"
          + "  vec2 uv = gl_FragCoord.xy / res.y;\n"
          + "  float t = time * 0.06;\n"
          + "  vec2 q = vec2(fbm3(uv * 1.3 + vec2(0.0, t)), fbm3(uv * 1.3 + vec2(5.2, 1.3) - t));\n"
          + "  float f = fbm4(uv * 1.6 + 3.2 * q + vec2(t * 0.8, -t * 0.5));\n"
          + "  vec3 col = mix(c0, c1, smoothstep(0.15, 0.75, f));\n"
          + "  col = mix(col, c2, smoothstep(0.55, 1.0, f * f * 1.7) * 0.85);\n"
          + "  float rib = sin(uv.x * 5.0 + f * 7.0 + t * 5.0);\n"
          + "  rib = pow(0.5 + 0.5 * rib, 7.0);\n"
          + "  col += c2 * rib * 0.22 * smoothstep(0.2, 0.9, f);\n"
          + "  col *= amt;\n"
          + "  vec2 p = gl_FragCoord.xy / res;\n"
          + "  float vig = smoothstep(1.15, 0.25, length(p - 0.5) * 1.25);\n"
          + "  col *= 0.35 + 0.65 * vig;\n"
          + "  gl_FragColor = vec4(col, 1.0);\n"
          + "}\n";

    /** In the game: the direction comes from the dome's corners (gl_TexCoord[0]). Same colors and swirls as the title screen. */
    private static final String FRAG_WORLD = COMMON
          + "void main(){\n"
          + "  vec3 d = normalize(gl_TexCoord[0].xyz);\n"
          + "  float h = d.y;\n"
          + "  float t = time * 0.06;\n"
          + "  vec2 uv = d.xz / (abs(h) + 0.55) * 1.1 + vec2(0.0, h * 0.6);\n"
          + "  vec2 q = vec2(fbm3(uv * 1.3 + vec2(0.0, t)), fbm3(uv * 1.3 + vec2(5.2, 1.3) - t));\n"
          + "  float f = fbm3(uv * 1.6 + 3.2 * q + vec2(t * 0.8, -t * 0.5)) * 1.07;\n"
          + "  vec3 col = mix(c0, c1, smoothstep(0.15, 0.75, f));\n"
          + "  col = mix(col, c2, smoothstep(0.55, 1.0, f * f * 1.7) * 0.85);\n"
          + "  float rib = pow(0.5 + 0.5 * sin(uv.x * 5.0 + f * 7.0 + t * 5.0), 7.0);\n"
          + "  col += c2 * rib * 0.22 * smoothstep(0.2, 0.9, f);\n"
          + "  col += c2 * pow(1.0 - clamp(abs(h), 0.0, 1.0), 5.0) * 0.12;\n"
          + "  col *= mix(1.0, 0.55, smoothstep(0.0, -0.5, h));\n"
          + "  col *= amt;\n"
          + "  gl_FragColor = vec4(col, 1.0);\n"
          + "}\n";

    /** In the game, "Red" theme: your picture, stretched around the sky and slowly flowing (same idea as the title screen sky). */
    private static final String FRAG_PIC = COMMON
          + "uniform sampler2D tex;\n"
          + "void main(){\n"
          + "  vec3 d = normalize(gl_TexCoord[0].xyz);\n"
          + "  float h = d.y;\n"
          + "  float t = time * 0.06;\n"
          + "  vec2 p = d.xz / (abs(h) + 0.55) * 1.1 + vec2(0.0, h * 0.6);\n"          // seamless all the way round
          + "  vec2 q = vec2(fbm3(p * 1.3 + vec2(0.0, t)), fbm3(p * 1.3 + vec2(5.2, 1.3) - t));\n"
          + "  vec2 uv = vec2(atan(d.z, d.x) * 0.3183099 + t * 0.35, h * 0.55 + 0.5 + t * 0.12);\n"
          + "  uv += (q - 0.5) * 0.45;\n"
          + "  uv = abs(fract(uv * 0.5) * 2.0 - 1.0);\n"                                // mirrored, so no seams
          + "  vec3 tint = c2 / max(max(c2.r, c2.g), max(c2.b, 0.001));\n"                // your color, at full strength
          + "  vec3 col = tint * texture2D(tex, uv).r * 1.6;\n"                              // the picture's light and dark, in your color
          + "  col *= 0.8 + 0.5 * fbm3(p * 2.2 + 3.2 * q + vec2(t, -t));\n"
          + "  col += tint * pow(1.0 - clamp(abs(h), 0.0, 1.0), 5.0) * 0.18;\n"
          + "  col *= mix(1.0, 0.55, smoothstep(0.0, -0.5, h));\n"
          + "  col *= amt;\n"
          + "  gl_FragColor = vec4(col, 1.0);\n"
          + "}\n";

    /** Title screen, "Nebula" style: the same picture as the game sky, flowing across the screen in your color. */
    private static final String FRAG_MENUPIC = COMMON
          + "uniform vec2 res;\n"
          + "uniform sampler2D tex;\n"
          + "void main(){\n"
          + "  vec2 g = gl_FragCoord.xy / res;\n"
          + "  float t = time * 0.06;\n"
          + "  vec2 p = (g - 0.5) * vec2(res.x / res.y, 1.0) * 2.0;\n"
          + "  vec2 q = vec2(fbm3(p * 1.3 + vec2(0.0, t)), fbm3(p * 1.3 + vec2(5.2, 1.3) - t));\n"
          + "  vec2 uv = g * 0.9 + vec2(t * 0.35, t * 0.12) + (q - 0.5) * 0.45;\n"
          + "  uv = abs(fract(uv * 0.5) * 2.0 - 1.0);\n"
          + "  vec3 tint = c2 / max(max(c2.r, c2.g), max(c2.b, 0.001));\n"
          + "  vec3 col = tint * texture2D(tex, uv).r * 1.6;\n"
          + "  col *= 0.8 + 0.5 * fbm3(p * 2.2 + 3.2 * q + vec2(t, -t));\n"
          + "  col *= amt;\n"
          + "  gl_FragColor = vec4(col, 1.0);\n"
          + "}\n";

    /** Title screen, "Gradient" style: a soft diagonal blend of your three colors that slowly drifts. */
    private static final String FRAG_MENUGRAD = COMMON
          + "uniform vec2 res;\n"
          + "void main(){\n"
          + "  vec2 g = gl_FragCoord.xy / res;\n"
          + "  float t = time * 0.05;\n"
          + "  vec2 p = (g - 0.5) * vec2(res.x / res.y, 1.0);\n"
          + "  float k = clamp(g.x * 0.55 + (1.0 - g.y) * 0.45, 0.0, 1.0);\n"
          + "  k += 0.07 * sin(g.x * 3.1 + g.y * 2.3 + t * 6.0);\n"
          + "  k += 0.10 * (fbm3(p * 1.4 + vec2(t, -t * 0.7)) - 0.5);\n"
          + "  k = clamp(k, 0.0, 1.0);\n"
          + "  vec3 col = mix(c0, c1, smoothstep(0.0, 0.55, k));\n"
          + "  col = mix(col, c2, smoothstep(0.45, 1.0, k));\n"
          + "  col += (hash(gl_FragCoord.xy) - 0.5) / 255.0;\n"          // a tiny bit of grain so the blend has no stripes
          + "  col *= amt;\n"
          + "  gl_FragColor = vec4(col, 1.0);\n"
          + "}\n";


    /** Title screen "Space": slowly drifting purple and blue clouds with twinkling stars and a shooting star now and then. */
    private static final String FRAG_SPACE = COMMON
          + "uniform vec2 res;\n"
          + "void main(){\n"
          + "  vec2 uv = gl_FragCoord.xy / res.y;\n"
          + "  float t = time;\n"
          + "  vec3 col = vec3(0.012, 0.010, 0.040);\n"
          + "  vec2 q = uv * 1.2 + vec2(t * 0.012, 0.0);\n"
          + "  float n = fbm4(q * 1.5 + fbm3(q * 2.0 + t * 0.02));\n"
          + "  col += vec3(0.30, 0.06, 0.42) * smoothstep(0.45, 0.98, n);\n"
          + "  col += vec3(0.04, 0.16, 0.40) * smoothstep(0.55, 1.0, fbm3(q * 2.5 - t * 0.015 + 4.0));\n"
          + "  for (int L = 0; L < 3; L++) {\n"
          + "    float fl = float(L);\n"
          + "    vec2 p = (uv + vec2(t * 0.004 * (fl + 1.0), 0.0)) * (70.0 + fl * 45.0);\n"
          + "    vec2 id = floor(p); vec2 f = fract(p) - 0.5;\n"
          + "    float h = hash(id + fl * 17.0);\n"
          + "    if (h > 0.965) {\n"
          + "      vec2 o = vec2(hash(id + 3.1), hash(id + 7.7)) - 0.5;\n"
          + "      float d = length(f - o * 0.6);\n"
          + "      float tw = 0.55 + 0.45 * sin(t * 2.0 + h * 60.0);\n"
          + "      col += vec3(0.85, 0.92, 1.0) * tw * smoothstep(0.10, 0.0, d) * (0.45 + fl * 0.3);\n"
          + "    }\n"
          + "  }\n"
          + "  float ph = fract(t * 0.06);\n"
          + "  float seed = floor(t * 0.06);\n"
          + "  vec2 st = vec2(0.2 + hash(vec2(seed, 1.0)) * (res.x / res.y), 0.95 - hash(vec2(seed, 2.0)) * 0.3);\n"
          + "  vec2 dir = normalize(vec2(-1.0, -0.45));\n"
          + "  vec2 head = st + dir * ph * 1.4;\n"
          + "  vec2 rel = uv - head; float along = dot(rel, -dir); float side = abs(dot(rel, vec2(-dir.y, dir.x)));\n"
          + "  if (ph < 0.25 && along > 0.0 && along < 0.18) col += vec3(0.9, 0.95, 1.0) * smoothstep(0.004, 0.0, side) * (1.0 - along / 0.18) * (1.0 - ph * 4.0);\n"
          + "  col *= amt;\n"
          + "  gl_FragColor = vec4(col, 1.0);\n"
          + "}\n";

    /** Title screen "Ocean": a sunset over moving waves, with the sun sparkling on the water. */
    private static final String FRAG_OCEAN = COMMON
          + "uniform vec2 res;\n"
          + "void main(){\n"
          + "  vec2 g = gl_FragCoord.xy / res; float asp = res.x / res.y; vec2 p = vec2(g.x * asp, g.y);\n"
          + "  float t = time; float hz = 0.42; float sx = asp * 0.5;\n"
          + "  vec3 col;\n"
          + "  if (g.y > hz) {\n"
          + "    float k = (g.y - hz) / (1.0 - hz);\n"
          + "    col = mix(vec3(1.0, 0.62, 0.40), vec3(0.16, 0.28, 0.58), pow(k, 0.6));\n"
          + "    float sun = length(p - vec2(sx, hz + 0.11));\n"
          + "    col += vec3(1.0, 0.82, 0.55) * smoothstep(0.085, 0.075, sun) + vec3(1.0, 0.55, 0.28) * 0.4 * exp(-sun * 5.0);\n"
          + "    float cl = fbm3(vec2(p.x * 1.6 + t * 0.02, g.y * 7.0));\n"
          + "    col = mix(col, vec3(1.0, 0.78, 0.72), smoothstep(0.62, 0.9, cl) * 0.35 * k);\n"
          + "  } else {\n"
          + "    float d = (hz - g.y) / hz;\n"
          + "    vec2 wp = vec2((p.x - sx) / (d + 0.06), 1.0 / (d + 0.06));\n"
          + "    float wv = fbm3(wp * vec2(0.9, 0.55) + vec2(0.0, t * 0.5));\n"
          + "    col = mix(vec3(0.62, 0.42, 0.45), vec3(0.03, 0.13, 0.28), smoothstep(0.0, 0.55, d));\n"
          + "    col += (wv - 0.5) * 0.18;\n"
          + "    float glit = exp(-abs(p.x - sx) * (5.0 + d * 3.0)) * smoothstep(0.52, 0.72, wv);\n"
          + "    col += vec3(1.0, 0.75, 0.45) * glit * (1.2 - d * 0.8);\n"
          + "  }\n"
          + "  col *= amt;\n"
          + "  gl_FragColor = vec4(col, 1.0);\n"
          + "}\n";

    /** Title screen "Midnight": a calm dark blue night sky (the top of a night city sky, all the way down). */
    private static final String FRAG_CITY = COMMON
          + "uniform vec2 res;\n"
          + "void main(){\n"
          + "  vec2 g = gl_FragCoord.xy / res; float asp = res.x / res.y; vec2 p = vec2(g.x * asp, g.y);\n"
          + "  float t = time;\n"
          + "  vec3 col = mix(vec3(0.10, 0.17, 0.42), vec3(0.012, 0.02, 0.085), smoothstep(0.0, 0.85, g.y));\n"
          + "  for (int L = 0; L < 2; L++) {\n"
          + "    float fl = float(L); vec2 sp = p * (46.0 + fl * 44.0) + fl * 17.3; vec2 id = floor(sp); float sh = hash(id);\n"
          + "    vec2 o = vec2(hash(id + 3.1), hash(id + 7.7)) * 0.6 + 0.2;\n"
          + "    if (sh > 0.955) col += vec3(0.80, 0.87, 1.0) * smoothstep(0.13 - fl * 0.02, 0.0, length(fract(sp) - o)) * (0.45 + 0.4 * sin(t * 1.3 + sh * 90.0)) * smoothstep(0.1, 0.6, g.y);\n"
          + "  }\n"
          + "  float moon = length(p - vec2(asp * 0.52, 0.80));\n"
          + "  col += vec3(0.93, 0.95, 1.0) * smoothstep(0.052, 0.047, moon) + vec3(0.30, 0.42, 0.85) * 0.35 * exp(-moon * 5.5);\n"
          + "  col *= amt;\n"
          + "  gl_FragColor = vec4(col, 1.0);\n"
          + "}\n";

    /** In the game, "Gradient" style: top of the sky = color 1, middle = color 2, near the ground = color 3, with stars. */
    private static final String FRAG_WORLDGRAD = COMMON
          + "uniform float stars;\n"
          + "void main(){\n"
          + "  vec3 d = normalize(gl_TexCoord[0].xyz);\n"
          + "  float h = d.y;\n"
          + "  vec3 col = mix(c2, c1, smoothstep(-0.05, 0.35, h));\n"
          + "  col = mix(col, c0, smoothstep(0.3, 0.95, h));\n"
          + "  col = mix(col, c0 * 0.55, smoothstep(0.0, -0.6, h));\n"
          + "  if (stars > 0.5) {\n"
          + "    vec3 a = abs(d);\n"
          + "    vec2 sp = a.x > a.y && a.x > a.z ? d.yz / a.x : (a.y > a.z ? d.xz / a.y : d.xy / a.z);\n"
          + "    vec2 cell = floor(sp * 70.0 + vec2(a.x > a.y && a.x > a.z ? 300.0 : 0.0, a.y > a.z ? 600.0 : 0.0));\n"
          + "    float s = hash(cell);\n"
          + "    float tw = 0.55 + 0.45 * sin(time * 1.7 + s * 80.0);\n"
          + "    col += vec3(0.85, 0.9, 1.0) * step(0.992, s) * tw * smoothstep(0.08, 0.5, h);\n"
          + "  }\n"
          + "  col *= amt;\n"
          + "  gl_FragColor = vec4(col, 1.0);\n"
          + "}\n";

    private static final net.minecraft.util.ResourceLocation PIC = new net.minecraft.util.ResourceLocation("openclient", "textures/sky_red.png");
    private static boolean picSmooth = false;

    private static final class Prog {
        int id = 0;
        boolean failed = false;
        int uRes, uTime, uC0, uC1, uC2, uAmt, uStars = -1;
    }

    private static final Prog MENU = new Prog(), MENUPIC = new Prog(), WORLD = new Prog(), WORLDPIC = new Prog(), MENUGRAD = new Prog(), WORLDGRAD = new Prog();
    private static final Prog SPACE = new Prog(), OCEAN = new Prog(), CITY = new Prog();
    private static long t0 = System.nanoTime();
    private static Framebuffer small;
    public static String error = "";

    private SkyShader() {}

    private static boolean build(Prog pr, String src, String name) {
        if (pr.id != 0) return true;
        if (pr.failed) return false;
        try {
            int fs = GL20.glCreateShader(GL20.GL_FRAGMENT_SHADER);
            GL20.glShaderSource(fs, Vk.frag(src));
            GL20.glCompileShader(fs);
            if (GL20.glGetShaderi(fs, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE) {
                error = GL20.glGetShaderInfoLog(fs, 2048);
                System.out.println("[OpenClient] " + name + " sky shader failed: " + error);
                pr.failed = true;
                return false;
            }
            int p = GL20.glCreateProgram();
            GL20.glAttachShader(p, fs);
            Vk.attach(p);
            GL20.glLinkProgram(p);
            if (GL20.glGetProgrami(p, GL20.GL_LINK_STATUS) == GL11.GL_FALSE) {
                error = GL20.glGetProgramInfoLog(p, 2048);
                System.out.println("[OpenClient] " + name + " sky shader link failed: " + error);
                pr.failed = true;
                return false;
            }
            pr.id = p;
            pr.uRes = GL20.glGetUniformLocation(p, "res");
            pr.uTime = GL20.glGetUniformLocation(p, "time");
            pr.uC0 = GL20.glGetUniformLocation(p, "c0");
            pr.uC1 = GL20.glGetUniformLocation(p, "c1");
            pr.uC2 = GL20.glGetUniformLocation(p, "c2");
            pr.uAmt = GL20.glGetUniformLocation(p, "amt");
            pr.uStars = GL20.glGetUniformLocation(p, "stars");
            return true;
        } catch (Throwable t) {
            pr.failed = true;
            error = String.valueOf(t);
            return false;
        }
    }

    /** One of the sky's three colors ("c0", "c1" or "c2"). Nebula uses the one "Nebula color" you pick; Swirl uses the three color boxes. */
    public static int skyColor(Module m, String key) {
        if (m == Registry.gameSky && SkyPic.gameSky(m) >= 0) return 0xFF000000 | SkyPic.FOG[SkyPic.gameSky(m)];
        if (m == Registry.menuSky && m.opt("theme") != null && m.getI("theme") >= 4) {      // the built-in animated themes: colors for the little preview
            int th = m.getI("theme");
            int[] c = th == 4 ? new int[]{0x05040F, 0x4A1270, 0x1A3A90} : th == 5 ? new int[]{0xFF9E66, 0x2A4794, 0x082142} : new int[]{0x05060F, 0x070A1A, 0x0B0D20};
            return 0xFF000000 | c[key.equals("c0") ? 0 : key.equals("c1") ? 1 : 2];
        }
        if (m == Registry.gameSky && m.opt("solid") != null && m.getI("theme") == 4) {      // One color: the top a bit darker
            int c = m.color("solid") & 0xFFFFFF;
            float k = key.equals("c0") ? 0.55f : key.equals("c1") ? 0.8f : 1f;
            int r = (int) (((c >> 16) & 255) * k), g = (int) (((c >> 8) & 255) * k), b = (int) ((c & 255) * k);
            return 0xFF000000 | (r << 16) | (g << 8) | b;
        }
        if (m.opt("theme") != null && m.getI("theme") == 1 && m.opt("tint") != null) {
            int c = m.color("tint") & 0xFFFFFF;
            float k = key.equals("c0") ? 0.08f : key.equals("c1") ? 0.4f : 1f;
            int r = (int) (((c >> 16) & 255) * k), g = (int) (((c >> 8) & 255) * k), b = (int) ((c & 255) * k);
            return 0xFF000000 | (r << 16) | (g << 8) | b;
        }
        return m.color(key);
    }

    private static void rgb(int loc, int argb) {
        GL20.glUniform3f(loc, ((argb >> 16) & 255) / 255f, ((argb >> 8) & 255) / 255f, (argb & 255) / 255f);
    }

    private static void setup(Prog pr, Module m, float rw, float rh) {
        Vk.use(pr.id);
        if (pr.uRes >= 0) GL20.glUniform2f(pr.uRes, rw, rh);
        boolean still = Registry.reduceMotion != null && Registry.reduceMotion.isOn();     // Reduce Motion: a still picture
        GL20.glUniform1f(pr.uTime, still ? 30f : (System.nanoTime() - t0) / 1e9f * Math.max(0.05f, m.getF("speed")));
        rgb(pr.uC0, skyColor(m, "c0"));
        rgb(pr.uC1, skyColor(m, "c1"));
        rgb(pr.uC2, skyColor(m, "c2"));
        GL20.glUniform1f(pr.uAmt, Math.max(0.2f, m.getF("bright")));
        if (pr.uStars >= 0) GL20.glUniform1f(pr.uStars, m.opt("stars") != null && m.getB("stars") ? 1f : 0f);
    }

    private static void quad(float w, float h) {
        Vk.ready(w, h);
        GL11.glBegin(GL11.GL_QUADS);
        Gl.v2(0, h);
        Gl.v2(w, h);
        Gl.v2(w, 0);
        Gl.v2(0, 0);
        GL11.glEnd();
    }

    private static void menuTex(Minecraft mc, boolean pic, Prog pr) {
        if (!pic) { GlStateManager.disableTexture2D(); return; }
        GlStateManager.enableTexture2D();
        mc.getTextureManager().bindTexture(PIC);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        Vk.use(pr.id);
        int u = GL20.glGetUniformLocation(pr.id, "tex");
        if (u >= 0) GL20.glUniform1i(u, 0);
    }

    // ------------------------------------------------------------------------------------------ title screen
    /** Fills the whole screen with the sky. Returns false when it could not (then draw something plain). */
    public static boolean draw(Minecraft mc, int w, int h) { return draw(mc, w, h, null); }

    /**
     * dst = {x, y, width, height}: draw the whole title screen background shrunk into that box (the preview in the
     * Menu Background settings). null = fill the screen.
     */
    public static boolean draw(Minecraft mc, int w, int h, float[] dst) { return draw(mc, w, h, dst, Registry.menuSky); }

    /** The same for the Game Sky module's flat styles (its preview). */
    static boolean draw(Minecraft mc, int w, int h, float[] dst, Module m) {
        boolean game = m == Registry.gameSky;
        if (m == null || (dst == null && !m.isOn())) return false;
        if (!game && m.opt("theme") != null && m.getI("theme") >= SkyPic.MENU_SCENE) return SkyPic.menu(m, w, h, dst);
        if (m.opt("theme") != null && m.getI("theme") == 2) {
            net.minecraft.util.ResourceLocation cr = CustomBg.tex(game ? CustomBg.GAME : CustomBg.MENU, m);
            if (cr != null) {
                GlStateManager.pushMatrix();
                if (dst != null) { GlStateManager.translate(dst[0], dst[1], 0f); GlStateManager.scale(dst[2] / w, dst[3] / h, 1f); }
                CustomBg.drawFlat(game ? CustomBg.GAME : CustomBg.MENU, cr, w, h, m.getF("bright"));
                GlStateManager.popMatrix();
                return true;
            }
        }
        if (dst != null && !OpenGlHelper.isFramebufferEnabled() && !(game && m.getI("theme") < 2)) return false;       // Fast Render: Swirl and Nebula show a piece of the real sky instead
        if (m.opt("theme") != null && m.getI("theme") >= 4 && !game && drawTheme(mc, w, h, m, m.getI("theme"), dst)) return true;
        boolean pic = m.opt("theme") != null && m.getI("theme") == 1 && build(MENUPIC, FRAG_MENUPIC, "menu picture");
        boolean grad = !pic && m.opt("theme") != null && m.getI("theme") == 3 && build(MENUGRAD, FRAG_MENUGRAD, "menu gradient");
        Prog pr = pic ? MENUPIC : grad ? MENUGRAD : MENU;
        if (!pic && !grad && !build(MENU, FRAG_MENU, "menu")) return false;
        try {
            GlStateManager.disableLighting();
            GlStateManager.disableBlend();
            GlStateManager.disableAlpha();
            GlStateManager.color(1f, 1f, 1f, 1f);
            boolean viaSmall = OpenGlHelper.isFramebufferEnabled();
            if (viaSmall) {
                // the sky is soft, so draw it at a third of the size and stretch it: about 9x less work for the graphics card
                int fw = Math.max(96, mc.displayWidth / 3), fh = Math.max(54, mc.displayHeight / 3);
                if (small == null || small.framebufferWidth != fw || small.framebufferHeight != fh) {
                    if (small != null) small.deleteFramebuffer();
                    small = new Framebuffer(fw, fh, false);
                    small.setFramebufferFilter(GL11.GL_LINEAR);
                }
                boolean sc = beginOff(dst);
                small.bindFramebuffer(true);
                menuTex(mc, pic, pr);
                setup(pr, m, (float) fw, (float) fh);
                if (dst == null) quad(w, h); else quad(1, 1);
                Vk.use(0);
                mc.getFramebuffer().bindFramebuffer(true);
                endOff(dst, sc);
                GlStateManager.enableTexture2D();
                small.bindFramebufferTexture();
                stretch(w, h, dst);
                small.unbindFramebufferTexture();
            } else {
                menuTex(mc, pic, pr);
                setup(pr, m, (float) mc.displayWidth, (float) mc.displayHeight);
                if (dst == null) quad(w, h);
                else {
                    GlStateManager.pushMatrix();
                    GlStateManager.translate(dst[0], dst[1], 0f);
                    quad(dst[2], dst[3]);
                    GlStateManager.popMatrix();
                }
                Vk.use(0);
            }
            GlStateManager.enableTexture2D();
            GlStateManager.enableAlpha();
            GlStateManager.enableBlend();
            GlStateManager.color(1f, 1f, 1f, 1f);
            return true;
        } catch (Throwable t) {
            pr.failed = true;
            error = String.valueOf(t);
            try { Vk.use(0); } catch (Throwable ignored) {}
            try { mc.getFramebuffer().bindFramebuffer(true); } catch (Throwable ignored) {}
            GlStateManager.enableTexture2D();
            GlStateManager.enableAlpha();
            return false;
        }
    }

    private static Framebuffer half;

    /** Space / Ocean / Midnight, drawn at half size and stretched (4x less work for the graphics card, still sharp enough). */
    /** Before drawing into a small picture for the preview: plain matrix and no clipping (the menu clips the preview box). */
    private static boolean beginOff(float[] dst) {
        if (dst == null) return false;
        boolean sc = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        if (sc) GL11.glDisable(GL11.GL_SCISSOR_TEST);
        GlStateManager.matrixMode(GL11.GL_PROJECTION);      // its own flat view, so it never depends on the screen it is drawn on
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        GlStateManager.ortho(0, 1, 1, 0, -1, 1);
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        GlStateManager.disableDepth();
        return sc;
    }

    private static void endOff(float[] dst, boolean sc) {
        if (dst == null) return;
        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.popMatrix();
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlStateManager.popMatrix();
        if (sc) GL11.glEnable(GL11.GL_SCISSOR_TEST);
    }

    /** Draws the small picture over the screen (or the preview box). */
    private static void stretch(int w, int h, float[] dst) {
        float x0 = dst == null ? 0 : dst[0], y0 = dst == null ? 0 : dst[1];
        float x1 = dst == null ? w : dst[0] + dst[2], y1 = dst == null ? h : dst[1] + dst[3];
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2f(0f, 0f); Gl.v2(x0, y1);
        GL11.glTexCoord2f(1f, 0f); Gl.v2(x1, y1);
        GL11.glTexCoord2f(1f, 1f); Gl.v2(x1, y0);
        GL11.glTexCoord2f(0f, 1f); Gl.v2(x0, y0);
        GL11.glEnd();
    }

    private static boolean drawTheme(Minecraft mc, int w, int h, Module m, int th, float[] dst) {
        Prog pr = th == 4 ? SPACE : th == 5 ? OCEAN : CITY;
        if (!build(pr, th == 4 ? FRAG_SPACE : th == 5 ? FRAG_OCEAN : FRAG_CITY, th == 4 ? "space" : th == 5 ? "ocean" : "city")) return false;
        try {
            GlStateManager.disableLighting();
            GlStateManager.disableBlend();
            GlStateManager.disableAlpha();
            GlStateManager.disableTexture2D();
            GlStateManager.color(1f, 1f, 1f, 1f);
            if (OpenGlHelper.isFramebufferEnabled()) {
                int fw = Math.max(160, mc.displayWidth / 2), fh = Math.max(90, mc.displayHeight / 2);
                if (half == null || half.framebufferWidth != fw || half.framebufferHeight != fh) {
                    if (half != null) half.deleteFramebuffer();
                    half = new Framebuffer(fw, fh, false);
                    half.setFramebufferFilter(GL11.GL_LINEAR);
                }
                boolean sc = beginOff(dst);
                half.bindFramebuffer(true);
                setup(pr, m, (float) fw, (float) fh);
                if (dst == null) quad(w, h); else quad(1, 1);
                Vk.use(0);
                mc.getFramebuffer().bindFramebuffer(true);
                endOff(dst, sc);
                GlStateManager.enableTexture2D();
                half.bindFramebufferTexture();
                stretch(w, h, dst);
                half.unbindFramebufferTexture();
            } else {
                setup(pr, m, (float) mc.displayWidth, (float) mc.displayHeight);
                quad(w, h);
                Vk.use(0);
            }
            GlStateManager.enableTexture2D();
            GlStateManager.enableAlpha();
            GlStateManager.enableBlend();
            return true;
        } catch (Throwable t) {
            pr.failed = true;
            error = String.valueOf(t);
            try { Vk.use(0); } catch (Throwable ignored) {}
            try { mc.getFramebuffer().bindFramebuffer(true); } catch (Throwable ignored) {}
            GlStateManager.enableTexture2D();
            GlStateManager.enableAlpha();
            return false;
        }
    }

    // ------------------------------------------------------------------------------------------ in the game
    private static final float[][] CUBE = {
            {-1, -1, -1, 1, -1, -1, 1, 1, -1, -1, 1, -1}, {-1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1, 1},
            {-1, -1, -1, -1, -1, 1, -1, 1, 1, -1, 1, -1}, {1, -1, -1, 1, -1, 1, 1, 1, 1, 1, 1, -1},
            {-1, -1, -1, 1, -1, -1, 1, -1, 1, -1, -1, 1}, {-1, 1, -1, 1, 1, -1, 1, 1, 1, -1, 1, 1}};

    /** Draws the sky dome around the camera (the caller has the world's camera turn already set). */
    public static boolean drawDome(Module m) {
        if (SkyPic.gameSky(m) >= 0) return SkyPic.dome(m);
        if (m != null && m.opt("theme") != null && m.getI("theme") == 2) {
            net.minecraft.util.ResourceLocation cr = CustomBg.tex(CustomBg.GAME, m);
            if (cr != null) {
                try { CustomBg.drawSphere(cr, m.getF("bright")); return true; } catch (Throwable t) { error = String.valueOf(t); }
            }
        }
        if (m != null && m.opt("theme") != null && (m.getI("theme") == 3 || m.getI("theme") == 4) && build(WORLDGRAD, FRAG_WORLDGRAD, "game gradient"))
            return drawDomeWith(m, WORLDGRAD, false);
        boolean pic = m != null && m.opt("theme") != null && m.getI("theme") == 1 && !WORLDPIC.failed;
        Prog pr = pic ? WORLDPIC : WORLD;
        if (m == null || !build(pr, pic ? FRAG_PIC : FRAG_WORLD, pic ? "game picture" : "game")) {
            if (pic) { return drawDomeColors(m); }   // picture shader failed: fall back to the colors
            return false;
        }
        return drawDomeWith(m, pr, pic);
    }

    private static boolean drawDomeColors(Module m) {
        if (!build(WORLD, FRAG_WORLD, "game")) return false;
        return drawDomeWith(m, WORLD, false);
    }

    private static boolean drawDomeWith(Module m, Prog pr, boolean pic) {
        try {
            GlStateManager.disableLighting();
            GlStateManager.disableFog();
            GlStateManager.disableBlend();
            GlStateManager.disableAlpha();
            GlStateManager.disableCull();
            GlStateManager.disableDepth();
            GlStateManager.depthMask(false);
            GlStateManager.color(1f, 1f, 1f, 1f);
            if (pic) {
                GlStateManager.enableTexture2D();
                Minecraft.getMinecraft().getTextureManager().bindTexture(PIC);
                if (!picSmooth) {
                    GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
                    GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
                    picSmooth = true;
                }
            } else {
                GlStateManager.disableTexture2D();
            }
            setup(pr, m, 1f, 1f);
            if (pic) {
                int u = GL20.glGetUniformLocation(pr.id, "tex");
                if (u >= 0) GL20.glUniform1i(u, 0);
            }
            float s = 60f;
            Vk.ready(1f, 1f);
            GL11.glBegin(GL11.GL_QUADS);
            for (float[] f : CUBE) {
                for (int i = 0; i < 4; i++) {
                    GL11.glTexCoord3f(f[i * 3], f[i * 3 + 1], f[i * 3 + 2]);
                    GL11.glVertex3f(f[i * 3] * s, f[i * 3 + 1] * s, f[i * 3 + 2] * s);
                }
            }
            GL11.glEnd();
            Vk.use(0);
            return true;
        } catch (Throwable t) {
            pr.failed = true;
            error = String.valueOf(t);
            try { Vk.use(0); } catch (Throwable ignored) {}
            return false;
        }
    }
}
