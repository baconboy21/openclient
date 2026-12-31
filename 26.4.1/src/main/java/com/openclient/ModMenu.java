package com.openclient;

import com.openclient.compat.Gui;
import com.openclient.compat.GuiScreen;
import com.openclient.compat.GlStateManager;
import com.openclient.compat.I18n;
import com.openclient.compat.ChatAllowedCharacters;
import com.openclient.compat.ResourceLocation;
import com.openclient.compat.Keyboard;
import com.openclient.compat.Mouse;
import com.openclient.compat.GL11;

import java.awt.Color;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The OpenClient menu (Right Shift).
 * It draws itself on its own fixed-size canvas, so it stays the same size whatever GUI scale Minecraft uses.
 * Layout: sidebar on the left (Edit HUD, Mods, Profiles, Keybinds, Themes, Cosmetics, Preferences, Changelog, Credits),
 * a top bar (back / forward, page name, search, close), and the page itself.
 * Mods are square cards: icon on top, name on a band at the bottom. Blue band = on. Click the band to turn a mod
 * on or off, click the card to open its settings.
 */
public class ModMenu extends GuiScreen {
    // ---------------------------------------------------------------- pages
    public static final int P_MODS = 0, P_PROFILES = 1, P_KEYBINDS = 2, P_THEMES = 3, P_COSMETICS = 4, P_PREFS = 5,
            P_CHANGELOG = 6, P_CREDITS = 7, P_MCSET = 8, P_WHEEL = 9, P_OTHER = 10;
    private static final String[] PAGE_NAMES = {"Mods", "Profiles", "Keybinds", "Themes", "Cosmetics", "Preferences",
            "Changelog", "Credits", "Minecraft Settings", "Emote Wheel", "Other"};

    private static final int PW = 780, PH = 440, SIDE_W = 152, PAD = 16, CH = 80, BAND = 22, GAP = 8, COLS = 4, PREV_H = 70;
    private static final int GOOD = 0xFF22C55E, WARN = 0xFFE0A030, RED = 0xFFE5484D, TEAL = 0xFF14B8A6;

    // ---- the category chips on the Mods page
    private static final String[] CHIPS = {"All", "Favorites", "Hypixel", "Visuals", "HUD", "Utility", "Quality of Life", "DonutSMP", "Skyblock"};
    private static final String[] CHIP_ICON = {"", "star", "tag", "eye", "layers", "gear", "sliders", "donut", "cube"};
    /** chipOf() answer for mods that live on the Other page (performance and the rest) instead of Mods. */
    private static final int OTHER = -1;
    private static final Map<String, Integer> CHIP_OF = new HashMap<String, Integer>();
    static {
        String[][] g = {
                {"2", "quickplay", "partylist", "namemenu", "statsoverlay", "hypixelutils", "bedwarsextras", "traphud", "resourcehud", "nametags", "heightlimit", "heightleft", "scoreboard", "cooldowns", "autogg", "killsound", "bedsounds", "autowho", "sessionstats", "questreminder", "chatmacros", "duelsstats", "skywarsoverlay", "bridgegoals", "g_hypixel", "respawnbeep"},
                {"-1", "fpssaver", "g_fps", "perfboost", "fpsboost", "menufps", "memsaver", "unfocusedfps", "rawinput", "serverbtn", "benchmark", "borderless", "colorblind", "reducemotion", "g_access", "updatecheck", "crashreports"},
                {"3", "fullbright", "timechanger", "fog", "crosshair", "outline", "menusky", "loadscreen", "gamesky", "motionblur", "colorsat",
                        "itemphysics", "oldanim", "celestialweather", "hidearmor", "hitcolor", "hitboxes", "hurtcam", "hotbarnums", "lowfire", "itempos", "pvplooks", "f5crosshair", "killfx", "hitfx", "winfx", "christmas", "g_hand", "g_sky", "g_hits", "hitparticles"},
                {"4", "textui", "hudborders", "hudthemes", "glasshud"},
                {"7", "donutboard", "shulkerpreview", "invsearch", "streamer", "totemhud", "durawarn", "chatfilter", "donutmoney", "donutafk", "donutcombat", "donutah", "donuttpa", "pickupfeed", "laststack"},
                {"8", "skybars", "skyprices", "skyslayer", "skydungeon"},
                {"5", "g_f5", "g_sprint", "combosound", "wtap", "skipfront", "zoom", "freelook", "togglesprint", "togglesneak", "smoothsneak", "smoothf5", "fovchanger", "tiktok", "discordoverlay"},
                {"6", "tabping", "chat", "chattime", "chatcopy", "gallery", "photomode", "pausemenu", "simplef3", "autocopy", "soundmixer", "afkstatus", "noachieve", "hotbarlock", "bossbar", "namealert", "autoprofile", "packswitch", "dropprotect", "g_chat", "g_sounds", "g_shots", "g_popups", "g_discord", "chatsearch"}};
        for (String[] row : g) for (int i = 1; i < row.length; i++) CHIP_OF.put(row[i], Integer.valueOf(row[0]));
    }

    private static int chipOf(Module m) {
        Integer c = CHIP_OF.get(m.id);
        if (c != null) return c.intValue();
        if (m instanceof HudElement) return 4;
        if ("Visual".equalsIgnoreCase(m.category)) return 3;
        if ("Mechanic".equalsIgnoreCase(m.category)) return 5;
        if ("Server".equalsIgnoreCase(m.category)) return 2;
        return OTHER;
    }

    /** Which grid page a mod's card lives on. */
    private static int pageOf(Module m) {
        if (isCosmetic(m)) return P_COSMETICS;
        return chipOf(m) == OTHER ? P_OTHER : P_MODS;
    }

    /** Mods that have no card at all (Discord Status is always on). */
    private static boolean noCard(Module m) { return m == Registry.discordRpc || m == Registry.autoSave || m == Registry.polyglass || m.parent != null; }

    /** The card a mod is on: its merged mod, or itself. */
    private static Module cardOf(Module m) { return m.parent != null ? m.parent : m; }

    private static boolean isCosmetic(Module m) {
        return "Cosmetics".equalsIgnoreCase(m.category);
    }

    private static final String[] SECTIONS = {"SETTINGS", "GENERAL", "BACKGROUND", "COLOR"};
    private static final int[] PRESETS = {0xFFFFFF, 0xFF5555, 0xFFAA33, 0xFFFF55, 0x55FF55, 0x55FFFF, 0x3D5AFE,
            0xAA55FF, 0xFF77DD, 0xAAAAAA, 0x000000, 0x0EA5E9};

    // remembered between opens
    private static int sPage = P_MODS, sChip = 0, sGscroll = 0, sOscroll = 0, sChipBefore = -1;
    private static String sSearch = "";
    private static Module sSel = null;

    // canvas
    private float ppu = 2f, ms = 1f;
    private int vw, vh, x0, y0;
    private F f6, f7, f8, f10, f12;
    private int fontKey = 3;
    private float mxv = -1000, myv = -1000;
    private String tip = null;

    private int page = P_MODS;
    private int chip = 0;
    private String search = "";
    private boolean searchFocus = false;
    private Module sel;                      // options page when not null
    private int gscroll = 0, oscroll = 0, tscroll = 0;
    private float gDisp = 0f, oDisp = 0f, tDisp = 0f;
    private long lastFrameNs = 0;
    private List<Row> rowsCache = null;
    private Module.Opt listenOpt = null;     // waiting for you to press a key for this option
    private Module.Opt editing;
    private String editBuf = "";
    private boolean blurOn = false, blurTried = false;
    private final Map<Module, Float> glow = new HashMap<Module, Float>();
    private String presetName = "";
    private boolean presetFocus = false;
    private String presetMsg = "";
    private int presetScroll = 0;
    private List<String> presetList = null;

    // back / forward
    private static final class Nav { int page; Module sel; Nav(int p, Module s) { page = p; sel = s; } }
    private final List<Nav> back = new ArrayList<Nav>(), fwd = new ArrayList<Nav>();

    // slider drag
    private int dragMode = 0;               // 1 slider, 2 wheel, 3 brightness, 4 accent hue
    private Module.Opt dragOpt;
    private float dragX, dragW;

    // color picker
    private Module pickMod;
    private Module.Opt pickOpt;
    private float pickH, pickS, pickV;
    private boolean hexFocus = false;
    private String hexBuf = "";

    // keybinds page
    private int kbSel = Integer.MIN_VALUE;   // the key you clicked (MIN_VALUE = none)

    public ModMenu() { this(null); }

    /** Opens the menu on one page, like ModMenu.atPage(ModMenu.P_THEMES). */
    public static ModMenu atPage(int p) { sPage = p; sSel = null; return new ModMenu(); }

    /** Where the Back button goes when there is nothing else to go back to (the Screenshots gallery, for its gear). */
    private GuiScreen returnTo;

    public ModMenu(Module open, GuiScreen returnTo) {
        this(open);
        this.returnTo = returnTo;
    }

    public ModMenu(Module open) {
        page = sPage; chip = sChip; chipBeforeSearch = sChipBefore; search = sSearch; gscroll = sGscroll; oscroll = sOscroll; gDisp = gscroll; oDisp = oscroll;
        this.sel = open != null ? open : sSel;
        if (open != null) page = pageOf(open);
        if (chip < 0 || chip >= CHIPS.length) chip = 0;
    }

    // ---------------------------------------------------------------- text helper: Minecraft's font, always sharp
    private static final class F {
        final CanvasFont c;
        F(CanvasFont c) { this.c = c; }
        float w(String s) { return c.w(s); }
        float h() { return c.h(); }
        void draw(String s, float x, float y, int col, boolean shadow) { c.draw(s, x, y, col, shadow); }
        void center(String s, float cx, float y, int col) { c.center(s, cx, y, col); }
        void right(String s, float rx, float y, int col) { c.right(s, rx, y, col); }
        void mid(String s, float x, float y, float bh, int col) { c.mid(s, x, y, bh, col); }
        void midCenter(String s, float cx, float y, float bh, int col) { c.midCenter(s, cx, y, bh, col); }
        String fit(String s, float maxW) { return c.fit(s, maxW); }
    }

    private void layout() {
        float size = Math.max(0.6f, Math.min(1.6f, Settings.getFloat("menu.size", 1f)));
        int sf = UIFont.scaleFactor();
        float p = Math.min(0.82f * mc.displayWidth / PW, 0.86f * mc.displayHeight / PH) * size;
        p = Math.max(p, 1.0f);
        p = Math.min(p, Math.min(0.96f * mc.displayWidth / PW, 0.96f * mc.displayHeight / PH));
        ppu = p;
        ms = p / sf;
        vw = Math.round(width / ms);
        vh = Math.round(height / ms);
        x0 = (vw - PW) / 2;
        y0 = (vh - PH) / 2;
        int kb = Math.max(1, (int) (p + 0.25f));            // body text: screen pixels per font pixel (a whole number = sharp)
        int kt = kb + Math.max(1, kb / 2);                  // titles: a bit bigger
        f6 = new F(new CanvasFont(p, ms, kb));
        f7 = f6;
        f8 = f6;
        f10 = new F(new CanvasFont(p, ms, kt));
        f12 = f10;
        rowsCache = null; pickWide.clear();                 // another size or font: names can need more room
        fontKey = Theme.glass ? Registry.polyglass.getI("font") : 3;
        if (fontKey < 3) {
            CanvasFont body = new CanvasFont(p, ms, fontKey, Math.max(9, Math.round(8.6f * p)), false), head = new CanvasFont(p, ms, fontKey, Math.max(12, Math.round(14f * p)), true);
            if (body.works() && head.works()) { f6 = f7 = f8 = new F(body); f10 = f12 = new F(head); }
        }
    }

    @Override
    public void initGui() {
        Theme.refresh();
        layout();
        Keyboard.enableRepeatEvents(true);
        if (sel instanceof HudElement) Hud.highlight = (HudElement) sel;
    }

    @Override
    public void onGuiClosed() {
        sPage = page; sChip = chip; sChipBefore = chipBeforeSearch; sSearch = search; sGscroll = gscroll; sOscroll = oscroll; sSel = sel;
        Keyboard.enableRepeatEvents(false);
        setBlur(false);
        Hud.highlight = null;
        Settings.save();
    }

    @Override
    public boolean doesGuiPauseGame() { return false; }

    // ---------------------------------------------------------------- blur
    private void setBlur(boolean want) {
        try {
            if (want == blurOn) return;
            if (want) {
                if (blurTried || mc.theWorld == null) return;
                blurTried = true;
                blurBackground = true;          // 1.21.11 has its own blur: GuiScreen draws it under the menu
                blurOn = true;
            } else {
                blurBackground = false;
                blurOn = false;
                blurTried = false;
            }
        } catch (Throwable t) {
            blurOn = false;
        }
    }

    // ---------------------------------------------------------------- geometry
    private int cx() { return x0 + SIDE_W + PAD; }
    private int cr() { return x0 + PW - PAD; }
    private int cw() { return cr() - cx(); }
    private int hy() { return y0 + 14; }
    private float cardW() { return (cw() - (COLS - 1) * GAP) / (float) COLS; }
    private boolean gridPage() { return page == P_MODS || page == P_COSMETICS || page == P_OTHER; }
    private int gridTop() { return page == P_MODS ? y0 + 78 : y0 + 50; }
    private int gridBottom() { return y0 + PH - 10; }
    private int oTop() { return y0 + 50; }
    private int oBottom() { return y0 + PH - 10; }

    private boolean in(float mx, float my, float x, float y, float w, float h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private boolean hot(float x, float y, float w, float h) { return in(mxv, myv, x, y, w, h); }

    private float bandTop = -1e6f, bandBottom = 1e6f;       // while the settings scroll: nothing draws above or below their area, also not a preview

    private void clipV(float x, float y, float w, float h) {
        float end = Math.min(y + h, bandBottom);
        y = Math.max(y, bandTop);
        h = Math.max(0f, end - y);
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        int px = Math.round(x * ppu), pw = Math.round(w * ppu), ph = Math.round(h * ppu);
        int py = mc.displayHeight - Math.round((y + h) * ppu);
        GL11.glScissor(Math.max(0, px), Math.max(0, py), Math.max(0, pw), Math.max(0, ph));
    }

    private void unclip() { GL11.glDisable(GL11.GL_SCISSOR_TEST); }

    // ---------------------------------------------------------------- navigation
    /** How far you had scrolled on each page with cards, so going back puts you where you were. */
    private static final Map<Integer, Integer> KEEP = new HashMap<Integer, Integer>();

    private void keepScroll() { if (gridPage() && sel == null) KEEP.put(page, gscroll); }

    /** Back on a page with cards: scroll to where you were, and make sure the mod you come from is on the screen. */
    private void restoreScroll(Module from) {
        if (!gridPage() || sel != null) return;
        List<Module> list = filtered();
        Integer was = KEEP.get(page);
        int g = was == null ? 0 : was, see = gridBottom() - gridTop(), i = from == null ? -1 : list.indexOf(cardOf(from));
        if (i >= 0) {
            int y = i / COLS * (CH + GAP);
            if (y + CH <= g || y >= g + see) g = y - (see - CH) / 2;
        }
        gscroll = Math.max(0, Math.min(maxGridScroll(list.size()), g));
        gDisp = gscroll;
    }

    private void go(int p, Module s) {
        if (p == page && s == sel) return;
        keepScroll();
        back.add(new Nav(page, sel));
        if (back.size() > 30) back.remove(0);
        fwd.clear();
        show(p, s);
    }

    /** The menu, opened on this page. */
    static ModMenu at(int p, Module s) {
        ModMenu m = new ModMenu();
        m.go(p, s);
        return m;
    }

    private void show(int p, Module s) {
        page = p;
        sel = s;
        rowsCache = null;
        editing = null;
        listenOpt = null;
        searchFocus = false;
        gscroll = 0; gDisp = 0f;
        oscroll = 0; oDisp = 0f;
        tscroll = 0; tDisp = 0f;
        if (p == P_PROFILES) presetList = null;
        Hud.highlight = s instanceof HudElement ? (HudElement) s : null;
    }

    private void goBack() {
        if (back.isEmpty()) {
            if (returnTo != null) { GuiScreen r = returnTo; returnTo = null; mc.displayGuiScreen(r); }
            return;
        }
        fwd.add(new Nav(page, sel));
        Nav n = back.remove(back.size() - 1);
        Module from = sel;
        keepScroll();
        show(n.page, n.sel);
        restoreScroll(from);
    }

    private void goForward() {
        if (fwd.isEmpty()) return;
        back.add(new Nav(page, sel));
        Nav n = fwd.remove(fwd.size() - 1);
        keepScroll();
        show(n.page, n.sel);
        restoreScroll(null);
    }

    /** Opens a module: its own screen, or its settings page. */
    private void open(Module m) {
        if (m.opener != null) { m.opener.run(); return; }
        go(page, m);
    }

    // ---------------------------------------------------------------- search helpers
    /** "cc" finds "Custom Crosshair": the letters you type can be the first letters of the words. */
    private static boolean acronym(String name, String q) {
        q = q.replace(" ", "");
        if (q.length() == 0) return false;
        return acr(name.split("[^a-z0-9]+"), 0, q, 0);
    }

    private static boolean acr(String[] words, int wi, String q, int qi) {
        if (qi >= q.length()) return true;
        for (int w = wi; w < words.length; w++) {
            String word = words[w];
            for (int len = Math.min(word.length(), q.length() - qi); len >= 1; len--) {
                if (word.startsWith(q.substring(qi, qi + len)) && acr(words, w + 1, q, qi + len)) return true;
            }
        }
        return false;
    }

    private static boolean isFav(Module m) {
        return ("," + Settings.getStr("fav.list", "") + ",").contains("," + m.id + ",");
    }

    private static void toggleFav(Module m) {
        List<String> ids = new ArrayList<String>();
        for (String id : Settings.getStr("fav.list", "").split(",")) if (id.length() > 0 && !id.equals(m.id)) ids.add(id);
        if (!isFav(m)) ids.add(m.id);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < ids.size(); i++) sb.append(i > 0 ? "," : "").append(ids.get(i));
        Settings.set("fav.list", sb.toString());
    }

    /** A module with nothing to edit (no options, no preview, no screen): clicking its card just switches it on or off. */
    private static boolean switchOnly(Module m) {
        if (m instanceof HudElement || m.opener != null || hasPreview(m) || m.isGroup()) return false;
        for (Module.Opt o : m.opts) if (o.shown()) return false;
        return true;
    }

    /** PRIVATE: mods added or changed this session (DevUpdates.java is only in the developer's own copy). */
    private static final java.util.Set<String> DEV_MODS = devMods();

    private static java.util.Set<String> devMods() {
        try {
            String[] ids = (String[]) Class.forName("com.openclient.DevUpdates").getField("MODS").get(null);
            return new java.util.LinkedHashSet<String>(java.util.Arrays.asList(ids));
        } catch (Throwable t) {
            return null;                                   // the public copy: no such list, "update" is a normal search
        }
    }

    /** Typing "update" on the Mods page (developer copy only) shows everything that is new or changed. */
    private boolean updateSearch() {
        if (DEV_MODS == null || page != P_MODS) return false;
        String q = search.trim().toLowerCase();
        return q.equals("update") || q.equals("updated") || q.equals("updates");
    }

    private List<Module> filtered() {
        List<Module> out = new ArrayList<Module>();
        if (updateSearch()) {
            for (String id : DEV_MODS)
                for (Module m : Registry.ALL) {
                    if (!m.id.equals(id)) continue;
                    Module c = cardOf(m);
                    if (!noCard(c) && !out.contains(c)) out.add(c);
                }
            return out;
        }
        String q = search.trim().toLowerCase();
        for (Module m : Registry.ALL) {
            if (noCard(m)) continue;
            boolean cos = isCosmetic(m);
            if (page == P_COSMETICS ? !cos : cos) continue;
            boolean other = chipOf(m) == OTHER;
            if (page == P_OTHER && !other) continue;
            // the Mods page leaves out the Other mods, except in Favorites and while searching
            if (page == P_MODS && other && chip != 1 && q.length() == 0) continue;
            if (page == P_MODS && chip == 1 && !isFav(m)) continue;
            if (page == P_MODS && chip > 1 && chipOf(m) != chip) continue;
            if (q.length() > 0 && !matches(m, q)) continue;
            out.add(m);
        }
        return out;
    }

    private static boolean nameMatch(Module m, String q) {
        if (m.name.toLowerCase().contains(q) || acronym(m.name.toLowerCase(), q)) return true;
        for (Module c : m.children) if (nameMatch(c, q)) return true;      // "kill sounds" finds Game Sounds
        return false;
    }

    private static boolean matches(Module m, String q) {
        if (nameMatch(m, q) || (m.desc != null && m.desc.toLowerCase().contains(q))) return true;
        for (Module c : m.children) if (matches(c, q)) return true;
        return false;
    }

    /** The chip you were on before you started typing (put back when the search is cleared), -1 = not searching. */
    private int chipBeforeSearch = -1;

    /**
     * After the search text changes: jump to the chip the matching mods live in (All when they are spread out),
     * and go back to the chip you were on once the search box is empty again.
     */
    private void searchChanged() {
        gscroll = 0;
        gDisp = 0f;
        if (page != P_MODS) return;
        String q = search.trim().toLowerCase();
        if (q.isEmpty()) {
            if (chipBeforeSearch >= 0) chip = chipBeforeSearch;
            chipBeforeSearch = -1;
            return;
        }
        if (chipBeforeSearch < 0) chipBeforeSearch = chip;
        if (updateSearch()) { chip = 0; return; }
        int found = -2;
        for (int pass = 0; pass < 2 && found == -2; pass++) {     // names first, then descriptions
            for (Module m : Registry.ALL) {
                if (noCard(m) || isCosmetic(m)) continue;
                if (pass == 0 ? !nameMatch(m, q) : !matches(m, q)) continue;
                int c = chipOf(m);
                if (c == OTHER) { found = 0; break; }              // Other mods only show under All
                if (found == -2) found = c;
                else if (found != c) { found = 0; break; }
            }
        }
        if (found >= 0) chip = found;
        else chip = chipBeforeSearch;                              // nothing matches: stay where you were
    }

    private int gridRows(int count) { return (count + COLS - 1) / COLS; }

    private int maxGridScroll(int count) {
        return Math.max(0, gridRows(count) * (CH + GAP) - GAP - (gridBottom() - gridTop()));
    }

    /** How tall a mod's preview box is (chat needs room to show its real size). */
    private static int prevH(Module m) { Module p = previewOf(m); return p == Registry.chat || p == Registry.menuSky || p == Registry.loadScreen || p == Registry.gameSky || p == Registry.pauseMenu || p == Registry.wings || p == Registry.hats || p == Registry.masks || p == Registry.pets || p == Registry.auras || p == Registry.trails || p == Registry.killFx || p == Registry.hitFx || p == Registry.winFx || p == Registry.customSword || p == Registry.ghost || p == Registry.headless || p == Registry.killStreak || p == Registry.spawnFx || p == Registry.shotTrails || p == Registry.blockGlow || p == Registry.nametags || p == Registry.nickMod ? 190 : PREV_H; }

    /** Which mod's preview to show: a merged mod shows the preview of the mod inside it that has one. */
    private static Module previewOf(Module m) {
        if (m == null || !m.isGroup()) return m;
        for (Module c : m.children) if (c == Registry.chat || c == Registry.hitColor || c == Registry.gameSky || c == Registry.nickMod) return c;
        return null;
    }

    private static boolean hasPreview(Module m) {
        if (m != null && m.isGroup()) return previewOf(m) != null;
        return m instanceof HudElement || m == Registry.crosshair || m == Registry.nametags || m == Registry.outline
                || m == Registry.hitColor || m == Registry.fog || m == Registry.heightLimit || m == Registry.hotbarLock || m == Registry.chat || m == Registry.menuSky || m == Registry.loadScreen || m == Registry.gameSky || m == Registry.pauseMenu || m == Registry.wings || m == Registry.hats || m == Registry.masks || m == Registry.pets || m == Registry.auras || m == Registry.trails || m == Registry.killFx || m == Registry.hitFx || m == Registry.winFx || m == Registry.customSword || m == Registry.ghost || m == Registry.headless || m == Registry.nickMod || m == Registry.killStreak || m == Registry.spawnFx || m == Registry.blockGlow || m == Registry.shotTrails;
    }

    // ---------------------------------------------------------------- option rows
    private static class Row {
        Module.Opt o;          // null = the "Enabled" switch
        Module mod;            // whose switch / option this is (a merged mod has rows from the mods inside it)
        String label = "Enabled";
        int kind;              // 0 header, 1 option, 2 preview
        String head;
        int x, y, w, h;
    }

    private List<Row> buildRows() {
        if (rowsCache == null) rowsCache = buildRowsNow();
        return rowsCache;
    }

    private static final int CARD_W = 236, CARD_H = 206;
    private int colW = 0;       // how wide the options are, when something sits next to them (0 = all of it)

    private List<Row> buildRowsNow() {
        List<Row> rows = new ArrayList<Row>();
        if (sel == null) return rows;
        int cw = cw(), half = (cw - 8) / 2, y = 0;
        if (hasPreview(sel)) {
            Row r = new Row();
            r.kind = 2; r.x = 0; r.y = y; r.w = cw; r.h = prevH(sel);
            rows.add(r);
            y += r.h + 10;
        }
        int[] yy = {y};
        if (!sel.isGroup()) {
            addSections(rows, sel, !sel.noSwitch, null, yy);
        } else {
            if (!sel.noSwitch) addSections(rows, sel, true, null, yy);   // the merged mod's own switch
            for (Module c : sel.children) {
                int from = yy[0];
                colW = c == Registry.nameMenu ? cw - CARD_W - 10 : 0;
                addSections(rows, c, c.opener == null && !c.lockedOn, c.sectionTitle(), yy);
                colW = 0;
                if (c != Registry.nameMenu) continue;
                Row r = new Row();                                    // the card, next to its settings
                r.kind = 3; r.x = cw - CARD_W; r.y = from + 18; r.w = CARD_W; r.h = Math.max(CARD_H, yy[0] - from - 24);
                rows.add(r);
            }
        }
        return rows;
    }

    /**
     * Adds one mod's options. head == null: the normal page (SETTINGS first with the Enabled switch).
     * head != null: a mod inside a merged mod, under its own heading with its own switch first.
     */
    private void addSections(List<Row> rows, Module m, boolean withSwitch, String head, int[] yy) {
        int cw = colW > 0 ? colW : cw(), half = (cw - 8) / 2, y = yy[0];
        List<String> names = new ArrayList<String>();
        for (String s : SECTIONS) names.add(s);
        for (Module.Opt o : m.opts) if (!names.contains(o.section)) names.add(o.section);
        boolean firstDone = false;
        for (String sec : names) {
            List<Module.Opt> list = new ArrayList<Module.Opt>();
            boolean first = head == null ? sec.equals("SETTINGS") : !firstDone;
            for (Module.Opt o : m.opts) if (o.section.equals(sec) && o.shown()) list.add(o);
            if (list.isEmpty() && !first) continue;
            if (head != null && list.isEmpty() && !withSwitch && m.opener == null) continue;
            firstDone = true;
            Row hd = new Row();
            hd.kind = 0; hd.x = 0; hd.y = y; hd.w = cw; hd.h = 16;
            hd.head = head == null ? sec : (first ? head : head + "  \u00b7  " + sec);
            rows.add(hd);
            y += 18;
            int pending = 0;     // 0 none, 1 left column used
            List<Module.Opt> all = new ArrayList<Module.Opt>();
            if (first && withSwitch) all.add(null);   // the switch
            if (first && head != null && m.opener != null) all.add(openerOpt(m));
            all.addAll(list);
            for (Module.Opt o : all) {
                boolean b = o == null || o.type == Module.Opt.BOOL;
                Row r = new Row();
                r.kind = 1; r.o = o; r.h = 22; r.mod = m;
                if (o == null && head != null) r.label = m.name;
                else if (o == null && m.isGroup()) r.label = "Enabled (turns off everything below)";
                if (b && f7 != null && f7.w(o == null ? r.label : o.label) > half - 40) {      // a long name gets the whole line
                    if (pending == 1) { y += 24; pending = 0; }
                    r.x = 0; r.y = y; r.w = cw;
                    y += 24;
                } else if (b) {
                    r.w = half;
                    if (pending == 0) { r.x = 0; r.y = y; pending = 1; }
                    else { r.x = half + 8; r.y = y; pending = 0; y += 24; }
                } else {
                    if (pending == 1) { y += 24; pending = 0; }
                    r.x = 0; r.y = y; r.w = cw;
                    y += 24;
                }
                rows.add(r);
            }
            if (pending == 1) y += 24;
            y += 6;
        }
        yy[0] = y;
    }

    /** A mod that opens its own screen (Screenshot Gallery) gets an Open button inside a merged mod. */
    private static final Map<Module, Module.Opt> OPENERS = new HashMap<Module, Module.Opt>();
    private static Module.Opt openerOpt(final Module m) {
        Module.Opt o = OPENERS.get(m);
        if (o == null) {
            Module tmp = new Module(m.id, m.name, m.category, false)
                    .action("open", m == Registry.gallery ? "See your screenshots" : "Open " + m.name, "Open", m.opener);
            o = tmp.opts.get(0);
            o.owner = m;
            OPENERS.put(m, o);
        }
        return o;
    }

    private int rowsHeight(List<Row> rows) {
        int m = 0;
        for (Row r : rows) m = Math.max(m, r.y + r.h);
        return m + noteHeight() + 6;
    }

    private int maxOptScroll() {
        return Math.max(0, rowsHeight(buildRows()) - (oBottom() - oTop()));
    }

    private List<String> wrap(F f, String s, float maxW) {
        List<String> out = new ArrayList<String>();
        if (s == null || s.length() == 0) return out;
        for (String para : s.split("\n")) {
            String line = "";
            for (String word : para.split(" ")) {
                String test = line.length() == 0 ? word : line + " " + word;
                if (f.w(test) > maxW && line.length() > 0) { out.add(line); line = word; }
                else line = test;
            }
            out.add(line);
        }
        return out;
    }

    private static String noteOf(Module m) {
        if (m.isGroup()) {
            StringBuilder sb = new StringBuilder(m.note);
            for (Module c : m.children) {
                String n = noteOf(c);
                if (n.length() == 0) continue;
                if (sb.length() > 0) sb.append("\n");
                sb.append(c.name).append(": ").append(n);
            }
            return sb.toString();
        }
        if (m == Registry.gameSky) return m.note + "  Sky status: " + SkyHook.status() + ".";
        return m.note;
    }

    private int noteHeight() {
        if (sel == null || noteOf(sel).length() == 0) return 0;
        return wrap(f6, noteOf(sel), cw()).size() * 11 + 8;
    }

    // slider geometry (same numbers for drawing and clicking)
    private float trackX(Row r) { return cx() + r.x + trackAt(r); }
    private float trackW(Row r) { return r.w - trackAt(r) - 50; }
    /** Where the slider starts: further right when its name is long. */
    private float trackAt(Row r) { return Math.max(236f, Math.min(f7.w(r.o.label) + 14f, r.w - 160f)); }
    /** How wide the box of a choice is: its longest choice fits. */
    private float pickW(Module.Opt o) {
        Float w = pickWide.get(o);
        if (w == null) {
            float m = 160f;
            for (String s : o.choices) m = Math.max(m, f7.w(s) + 16f);
            pickWide.put(o, w = Math.min(300f, m));
        }
        return w;
    }
    private final Map<Module.Opt, Float> pickWide = new HashMap<Module.Opt, Float>();
    /** How much room the name of an option has. */
    private float nameW(Row r) {
        Module.Opt o = r.o;
        int t = o.type;
        return t == Module.Opt.NUM ? trackAt(r) - 10 : r.w - 10 - (t == Module.Opt.CYCLE ? pickW(o) : t == Module.Opt.TEXT ? 210 : t == Module.Opt.KEY ? 168 : t == Module.Opt.ACTION ? 120 : 98);
    }

    // ---------------------------------------------------------------- small widgets
    private void button(String text, float x, float y, float w, float h, boolean hot, boolean primary) {
        int bg = primary ? (hot ? Ui.accentHot() : Ui.ACCENT) : (hot ? Theme.FIELD_HOT : Theme.FIELD);
        Ui.round(x, y, w, h, Math.min(7f, h / 2f), bg);
        f7.midCenter(text, x + w / 2f, y, h, primary ? 0xFFFFFFFF : Theme.TEXT);
    }

    private void iconButton(int icon, float x, float y, float s, boolean hot, boolean enabled, String tipText) {
        Ui.round(x, y, s, s, 6, hot && enabled ? Theme.FIELD_HOT : Theme.FIELD);
        Icons.draw(icon, Math.round(x + s / 2f - 5), Math.round(y + s / 2f - 5), 10, enabled ? Theme.ICON : Theme.alpha(Theme.MUTED, 0x80));
        if (hot && enabled && tipText != null) tip = tipText;
    }

    private void sectionTitle(String s, float x, float y) {
        f6.draw(s, x, y, Ui.accentText(), false);
    }

    // ---------------------------------------------------------------- drawing
    @Override
    public void drawScreen(int mx, int my, float pt) {
        mxv = mx / ms;
        myv = my / ms;
        tip = null;
        rowsCache = null;
        if (fontKey != (Theme.glass ? Registry.polyglass.getI("font") : 3)) layout();
        long nowNs = System.nanoTime();
        float dt = lastFrameNs == 0 ? 0.016f : Math.min(0.1f, (nowNs - lastFrameNs) / 1.0e9f);
        lastFrameNs = nowNs;
        float k = Registry.reduceMotion != null && Registry.reduceMotion.isOn() ? 1f : 1f - (float) Math.exp(-dt * 22f);   // Reduce Motion: no gliding
        gDisp += (gscroll - gDisp) * k;
        oDisp += (oscroll - oDisp) * k;
        tDisp += (tscroll - tDisp) * k;
        if (Math.abs(gscroll - gDisp) < 0.02f) gDisp = gscroll;
        if (Math.abs(oscroll - oDisp) < 0.02f) oDisp = oscroll;
        if (Math.abs(tscroll - tDisp) < 0.02f) tDisp = tscroll;
        for (Module gm : Registry.ALL) {
            Float cur = glow.get(gm);
            float target = gm.isOn() ? 1f : 0f;
            float v2 = cur == null ? target : cur.floatValue() + (target - cur.floatValue()) * (1f - (float) Math.exp(-dt * 12f));
            if (Math.abs(target - v2) < 0.01f) v2 = target;
            glow.put(gm, Float.valueOf(v2));
        }
        Ui.backdrop(width, height);
        if (Theme.glass) { setBlur(false); Glass.capture(Theme.blur()); }
        else setBlur(true);
        Gui.drawRect(0, 0, width, height, Theme.DIM);

        GlStateManager.pushMatrix();
        GlStateManager.scale(ms, ms, 1f);
        float savedX = mxv, savedY = myv;
        if (pickOpt != null) { mxv = -1000; myv = -1000; }   // nothing behind the picker reacts

        // panel: soft shadow, then the body and the sidebar
        ResourceLocation pic = menuPicture();
        if (pic == null) Ui.window(x0, y0, PW, PH, SIDE_W, 12);
        if (pic != null) {
            // your own picture / GIF, stretched to fill the whole menu, with the menu colors laid over it
            CustomBg.drawRounded(pic, x0, y0, PW, PH, 12);
            int bg = Theme.glass ? 0xFF10152A : Theme.BG, side = Theme.glass ? 0xFF0C1022 : Theme.SIDE;
            int a = Math.round(255f * Math.max(0f, Math.min(0.95f, Registry.menuPic.getF("cover") / 100f)));
            Ui.round(x0, y0, PW, PH, 12, Theme.alpha(bg, a));
            clipV(x0, y0, SIDE_W, PH);
            Ui.round(x0, y0, SIDE_W + 24, PH, 12, Theme.alpha(side, a));
            unclip();
            Gui.drawRect(x0 + SIDE_W, y0, x0 + SIDE_W + 1, y0 + PH, Theme.LINE);
        }

        drawSidebar();
        drawTopBar();

        if (sel != null) drawOptions();
        else if (gridPage()) drawGrid();
        else if (page == P_PROFILES) drawPresets();
        else if (page == P_KEYBINDS) drawKeybinds();
        else if (page == P_THEMES) drawThemes();
        else if (page == P_PREFS) drawPrefs();
        else if (page == P_CHANGELOG || page == P_CREDITS) drawTextPage();
        else if (page == P_MCSET) drawMc();
        else if (page == P_WHEEL) drawWheelTab();

        mxv = savedX; myv = savedY;
        if (pickOpt != null) drawPicker();

        if (tip != null && pickOpt == null) {
            float tw = f6.w(tip) + 14;
            float tx = Math.min(mxv + 8, x0 + PW - tw - 4), ty = myv + 12;
            Ui.round(tx, ty, tw, 17, 5, Theme.TIP);
            f6.midCenter(tip, tx + tw / 2f, ty, 17, Theme.TIP_TEXT);
        }
        GlStateManager.popMatrix();
    }

    // ---- sidebar
    // {label, kind (0 header, 1 page, 2 Edit HUD, 3 Screenshot Gallery), page, icon}
    private static final String[][] NAV = {
            {"Edit HUD", "2", "-1", "pencil"},
            {"MODS & OPTIONS", "0"},
            {"Mods", "1", "0", "sliders"}, {"Other", "1", "10", "bolt"}, {"Profiles", "1", "1", "user"}, {"Keybinds", "1", "2", "keyboard"},
            {"PERSONALIZATION", "0"},
            {"Themes", "1", "3", "palette"}, {"Cosmetics", "1", "4", "sparkle"}, {"Preferences", "1", "5", "gear"},
            {"OPENCLIENT", "0"},
            {"Changelog", "1", "6", "doc"}, {"Credits", "1", "7", "heart"}, {"Screenshots", "3", "-1", "camera"}};
    private static final int NAV_H = 21, NAV_STEP = 24, NAV_HEAD = 22;

    private float[] navYs() {
        float[] ys = new float[NAV.length];
        float y = y0 + 46;
        for (int i = 0; i < NAV.length; i++) {
            boolean head = NAV[i][1].equals("0");
            if (head) y += 6;
            ys[i] = y;
            y += head ? NAV_HEAD - 6 : NAV_STEP;
        }
        return ys;
    }

    private boolean navActive(String[] n) {
        if (!n[1].equals("1")) return false;
        int p = Integer.parseInt(n[2]);
        if (p == page) return true;
        return p == P_PREFS && (page == P_MCSET || page == P_WHEEL);
    }

    private void drawSidebar() {
        // the name: OPEN in blue, CLIENT in the text color
        boolean own = menuPicture() != null;
        int oc = LogoColor.open(mc, own ? new float[]{x0, y0, PW, PH} : new float[]{0, 0, vw, vh}, new float[]{x0 + 12, y0 + 10, 90, 22}, ppu, own);
        if (Theme.glass || own) {                          // a thin dark edge, so it pops out on any picture
            int edge = LogoColor.dark(oc);
            for (int i = 0; i < 8; i++) f10.draw("OPEN", x0 + 16 + 0.7f * (float) Math.cos(i * Math.PI / 4), y0 + 17 + 0.7f * (float) Math.sin(i * Math.PI / 4), edge, false);
        }
        f10.draw("OPEN", x0 + 16, y0 + 17, oc, false);
        f10.draw("CLIENT", x0 + 16 + f10.w("OPEN"), y0 + 17, Theme.TITLE, false);
        float[] ys = navYs();
        for (int i = 0; i < NAV.length; i++) {
            String[] n = NAV[i];
            if (n[1].equals("0")) {
                f6.draw(n[0], x0 + 16, ys[i] + 4, Theme.MUTED, false);
                continue;
            }
            float x = x0 + 8, y = ys[i], w = SIDE_W - 16, h = NAV_H;
            boolean act = navActive(n);
            boolean hv = hot(x, y, w, h);
            if (act) Ui.round(x, y, w, h, 6, Ui.ACCENT);
            else if (hv) Ui.round(x, y, w, h, 6, Theme.FIELD);
            int ic = act ? 0xFFFFFFFF : Theme.ICON;
            if (n[3].equals("camera")) camera(x + 9, y + (h - 11) / 2f, ic, act ? Ui.ACCENT : hv ? Theme.FIELD : Theme.SIDE);
            else Icons.draw(Icons.named(n[3]), Math.round(x + 9), Math.round(y + (h - 11) / 2f), 11, ic);
            f7.mid(n[0], x + 28, y, h, act ? 0xFFFFFFFF : Theme.TEXT);
        }
        drawProfile();
    }

    /** An 11 px camera: body with a bump on top and a round lens (the lens hole uses the color behind it). */
    private static void camera(float x, float y, int col, int behind) {
        Ui.round(x + 3, y + 1, 5, 3, 1, col);           // the bump the button sits on
        Ui.round(x, y + 2.5f, 11, 8, 2, col);           // body
        Ui.round(x + 3, y + 4, 5, 5, 2.5f, behind);     // lens ring
        Ui.round(x + 4.25f, y + 5.25f, 2.5f, 2.5f, 1.25f, col);   // lens glass
        Ui.round(x + 8.6f, y + 3.6f, 1.2f, 1.2f, 0.6f, behind);   // little flash light
    }

    /** Your name and face at the bottom of the sidebar. */
    private void drawProfile() {
        float x = x0 + 8, y = y0 + PH - 40, w = SIDE_W - 16, h = 30;
        Gui.drawRect(x0 + 8, (int) y - 6, x0 + SIDE_W - 8, (int) y - 5, Theme.LINE);
        try {
            ResourceLocation skin = OpenMainMenu.mySkin();         // your real face, on the title screen too
            Ui.round(x + 3, y + 3, 24, 24, 5, Theme.FIELD);
            G.face((int) (x + 5), (int) (y + 5), 20);
        } catch (Throwable ignored) { /* no picture is fine */ }
        String name = mc.getSession() == null ? "Player" : mc.getSession().getUsername();
        f7.draw(f7.fit(name, w - 36), x + 33, y + 5, Theme.TITLE, false);
        f6.draw("Fabric " + OpenClient.MC, x + 33, y + 17, Theme.MUTED, false);
    }

    // ---- top bar: < > title ........ [search] X
    private float[] searchBox() { return new float[]{cr() - 28 - 170, hy(), 170, 22}; }

    private void drawTopBar() {
        float y = hy();
        iconButton(Icons.named("back"), cx(), y, 22, hot(cx(), y, 22, 22), !back.isEmpty() || returnTo != null, "Back");
        iconButton(Icons.named("forward"), cx() + 26, y, 22, hot(cx() + 26, y, 22, 22), !fwd.isEmpty(), "Forward");
        String title = sel != null ? sel.name : PAGE_NAMES[page];
        f12.mid(f12.fit(title, cw() - 240), cx() + 58, y, 22, Theme.TITLE);
        float xs = cr() - 22;
        iconButton(Icons.named("close"), xs, y, 22, hot(xs, y, 22, 22), true, null);
        if (sel != null) {
            xs -= 28;
            iconButton(Icons.named("reset"), xs, y, 22, hot(xs, y, 22, 22), true, "Reset options");
            if (sel instanceof HudElement) {
                xs -= 28;
                iconButton(Icons.named("move"), xs, y, 22, hot(xs, y, 22, 22), true, "Move it on the screen");
            }
            return;
        }
        if (!gridPage()) return;
        float[] s = searchBox();
        Ui.round(s[0], s[1], s[2], s[3], 7, searchFocus ? Theme.FIELD_HOT : Theme.FIELD);
        if (searchFocus) Ui.outline(Math.round(s[0]), Math.round(s[1]), Math.round(s[2]), Math.round(s[3]), Theme.alpha(Ui.ACCENT, 0x90));
        Icons.draw(Icons.named("search"), Math.round(s[0] + 8), Math.round(s[1] + 6), 10, Theme.MUTED);
        String shown = search;
        while (shown.length() > 0 && f7.w(shown) > s[2] - 34) shown = shown.substring(1);
        if (shown.length() == 0 && !searchFocus) f7.mid("Search mods...", s[0] + 24, s[1], s[3], Theme.MUTED);
        else f7.mid(shown, s[0] + 24, s[1], s[3], Theme.TEXT);
        if (searchFocus && (System.currentTimeMillis() / 500L) % 2 == 0)
            Ui.round(s[0] + 25 + f7.w(shown), s[1] + 6, 1, 10, 0, Theme.TITLE);
    }

    // ---- mods / cosmetics grid
    /** Space inside each chip: as much as fits on one line. */
    private float chipPad() {
        float text = 0;
        for (int i = 0; i < CHIPS.length; i++) text += f7.w(CHIPS[i]) + chipIconW(i);
        float room = cw() - 5 * (CHIPS.length - 1) - text;
        return Math.max(4f, Math.min(10f, room / (CHIPS.length * 2f)));
    }

    private float[] chipBox(int i) {
        float pad = chipPad(), x = cx();
        for (int k = 0; k < i; k++) x += f7.w(CHIPS[k]) + chipIconW(k) + pad * 2 + 5;
        return new float[]{x, y0 + 48, f7.w(CHIPS[i]) + chipIconW(i) + pad * 2, 20};
    }

    private void drawChips() {
        float pad = chipPad();
        for (int i = 0; i < CHIPS.length; i++) {
            float[] b = chipBox(i);
            boolean act = chip == i, hv = hot(b[0], b[1], b[2], b[3]);
            Ui.round(b[0], b[1], b[2], b[3], 6, act ? Ui.ACCENT : (hv ? Theme.FIELD_HOT : Theme.FIELD));
            int tc = act ? 0xFFFFFFFF : Theme.TEXT;
            if (chipIconW(i) > 0) Icons.draw(Icons.named(CHIP_ICON[i]), Math.round(b[0] + pad), Math.round(b[1] + 5), 10, tc);
            f7.mid(CHIPS[i], b[0] + pad + chipIconW(i), b[1], b[3], tc);
        }
    }

    /** Room for a chip's little picture (only the DonutSMP tab has one: a donut). */
    private static float chipIconW(int i) { return i >= 7 ? 13f : 0f; }

    private void drawGrid() {
        if (page == P_MODS) drawChips();
        List<Module> list = filtered();
        gscroll = Math.max(0, Math.min(maxGridScroll(list.size()), gscroll));
        int top = gridTop(), bottom = gridBottom();
        clipV(x0 + SIDE_W + 1, top - 3, PW - SIDE_W - 1, bottom - top + 6);
        float cw = cardW();
        int gi = (int) Math.floor(gDisp);
        GlStateManager.pushMatrix();
        GlStateManager.translate(0f, -(gDisp - gi), 0f);
        boolean live = myv >= top && myv < bottom;
        for (int i = 0; i < list.size(); i++) {
            int col = i % COLS, row = i / COLS;
            float x = cx() + col * (cw + GAP);
            int y = top + row * (CH + GAP) - gi;
            if (y + CH < top - 1 || y > bottom + 1) continue;
            drawCard(list.get(i), x, y, cw, live);
        }
        GlStateManager.popMatrix();
        unclip();
        if (list.isEmpty()) {
            String msg = page == P_MODS && chip == 1 ? "No favorites yet. Point at a card and click its star."
                    : search.length() > 0 ? "No mods match \"" + search + "\"." : "Nothing here.";
            f7.center(msg, cx() + cw() / 2f, top + 30, Theme.MUTED);
        }
        int maxS = maxGridScroll(list.size());
        if (maxS > 0) {
            float trackH = bottom - top;
            float th = Math.max(20, trackH * trackH / (trackH + maxS));
            float ty = top + (trackH - th) * Math.max(0f, Math.min(maxS, gDisp)) / maxS;
            Ui.round(cr() + 5, ty, 3, th, 1.5f, Theme.alpha(Ui.ACCENT, 0x70));
        }
    }

    private void drawCard(Module m, float x, int y, float w, boolean live) {
        boolean hv = live && hot(x, y, w, CH);
        boolean on = m.isOn();
        Float gv = glow.get(m);
        float g = gv == null ? (on ? 1f : 0f) : gv.floatValue();
        if (!Theme.glass) Ui.round(x + 0.5f, y + 1.5f, w, CH, 8, Theme.dark ? 0x30000000 : 0x14000000);   // shadow
        Ui.round(x, y, w, CH, 8, hv ? Theme.CARD_HOT : Theme.CARD);
        if (Theme.glass) Glass.stroke(x, y, w, CH, 8, 0.55f);
        // icon
        int icon = Icons.forModule(m.id);
        float isz = Math.round(28f * ppu) / ppu;                                          // whole screen pixels, so it is sharp and really in the middle
        Icons.drawAt(icon, Math.round((x + w / 2f - isz / 2f) * ppu) / ppu, y + (CH - BAND) / 2f - isz / 2f, isz, Theme.ICON);
        // name band: blue when on
        int band = Theme.mix(Theme.BAND_OFF, Ui.ACCENT, g);
        Ui.roundBottom(x, y + CH - BAND, w, BAND, 8, band);
        boolean bh = hv && myv >= y + CH - BAND;
        if (bh) Ui.roundBottom(x, y + CH - BAND, w, BAND, 8, 0x22FFFFFF);
        int tc = Theme.mix(Theme.BAND_OFF_TEXT, 0xFFFFFFFF, g);
        f7.midCenter(f7.fit(m.name, w - 12), x + w / 2f, y + CH - BAND, BAND, tc);
        // star (favorite) and settings hint, only when you point at it (or it is a favorite)
        boolean fav = isFav(m);
        if (hv || fav) {
            boolean sh = hv && hot(x + 3, y + 3, 16, 16);
            Ui.star(x + 11, y + 11, 5.5f, fav, fav ? 0xFFFFC53D : (sh ? Ui.ACCENT : Theme.MUTED));
        }
        if (hv) {
            if (bh || switchOnly(m)) tip = on ? "Click to turn off" : "Click to turn on";
            else if (hot(x + 3, y + 3, 16, 16)) tip = fav ? "Remove from favorites" : "Add to favorites";
        }
    }

    // ---- options page
    private void drawOptions() {
        int top = oTop(), bottom = oBottom();
        List<Row> rows = buildRows();
        oscroll = Math.max(0, Math.min(maxOptScroll(), oscroll));
        bandTop = top; bandBottom = bottom;
        clipV(x0 + SIDE_W + 1, top, PW - SIDE_W - 1, bottom - top);
        int oi = (int) Math.floor(oDisp);
        int base = top - oi;
        GlStateManager.pushMatrix();
        GlStateManager.translate(0f, -(oDisp - oi), 0f);
        for (Row r : rows) {
            int y = base + r.y;
            if (y + r.h < top - 1 || y > bottom + 1) continue;
            if (r.kind == 0) sectionTitle(r.head, cx(), y + 3);
            else if (r.kind == 3) {                                                    // stays on the screen while you scroll through its settings
                int cy = Math.max(y, Math.min(y + r.h - CARD_H, top + 4));
                Ui.round(cx() + r.x, cy, r.w, CARD_H, 8, 0xFF141A28);
                f6.draw("PREVIEW", cx() + r.x + 9, cy + 6, 0xFF8A94AD, false);
                f6.draw("A made-up player", cx() + r.x + r.w - 9 - f6.w("A made-up player"), cy + 6, 0xFF667089, false);
                try { NameMenu.preview(cx() + r.x + 4, cy + 18, r.w - 8, CARD_H - 24); } catch (Throwable t) { Knives.logOnce("card preview", t); }
                GlStateManager.enableBlend();
            }
            else if (r.kind == 2) { drawPreview(previewOf(sel), cx(), y, r.w, r.h); clipV(x0 + SIDE_W + 1, top, PW - SIDE_W - 1, bottom - top); }
            else drawOptRow(r, y);
        }
        int ny = base + rowsHeight(rows) - noteHeight() - 6 + 4;
        for (String line : wrap(f6, noteOf(sel), cw())) {
            f6.draw(line, cx(), ny, Theme.MUTED, false);
            ny += 11;
        }
        GlStateManager.popMatrix();
        bandTop = -1e6f; bandBottom = 1e6f;
        unclip();
    }

    private String numText(Module.Opt o) {
        float v = o.owner.getF(o.key);
        if (o.step >= 1f) return String.valueOf((int) v);
        return o.step >= 0.1f ? String.format("%.1f", v) : String.format("%.2f", v);
    }

    private void drawOptRow(Row r, int y) {
        Module.Opt o = r.o;
        int x = cx() + r.x;
        int type = o == null ? Module.Opt.BOOL : o.type;
        String label = o == null ? r.label : o.label;
        Module sel = o == null ? r.mod : o.owner;          // whose value this row shows
        boolean live = pickOpt == null;
        if (type == Module.Opt.BOOL) {
            boolean on = o == null ? sel.isOnSelf() : sel.getB(o.key);
            Ui.pill(x, y + 3, 30, 16, on);
            f7.mid(f7.fit(label, r.w - 40), x + 38, y, 22, Theme.TEXT);
            return;
        }
        f7.mid(f7.fit(label, nameW(r)), x, y, 22, Theme.TEXT);
        int right = x + r.w;
        if (type == Module.Opt.NUM) {
            float tx = trackX(r), tw = trackW(r);
            float t = (sel.getF(o.key) - o.min) / (o.max - o.min);
            t = Math.max(0f, Math.min(1f, t));
            Ui.round(tx, y + 9, tw, 4, 2, Theme.FIELD_HOT);
            Ui.round(tx, y + 9, Math.max(4f, tw * t), 4, 2, Ui.ACCENT);
            Ui.round(tx + tw * t - 5, y + 6, 10, 10, 5, 0xFFFFFFFF);
            Ui.round(tx + tw * t - 3, y + 8, 6, 6, 3, Ui.ACCENT);
            f7.right(numText(o), right, y + (22 - f7.h()) / 2f, Theme.TEXT);
        } else if (type == Module.Opt.CYCLE) {
            float w = pickW(o);
            boolean hv = live && hot(right - w, y + 2, w, 18);
            Ui.round(right - w, y + 2, w, 18, 6, hv ? Theme.FIELD_HOT : Theme.FIELD);
            f7.midCenter(f7.fit(o.choices[sel.getI(o.key)], w - 10), right - w / 2f, y + 2, 18, Theme.TEXT);
        } else if (type == Module.Opt.TEXT) {
            float w = 210;
            boolean focus = editing == o;
            Ui.round(right - w, y + 2, w, 18, 6, focus ? Theme.FIELD_HOT : Theme.FIELD);
            String shown = focus ? editBuf : sel.getS(o.key);
            if ((o.key.toLowerCase().contains("key") || o.key.toLowerCase().contains("secret")) && !focus && shown.length() > 0) shown = "********";
            while (shown.length() > 0 && f7.w(shown) > w - 14) shown = shown.substring(1);
            f7.mid(shown, right - w + 7, y + 2, 18, Theme.TEXT);
            if (focus && (System.currentTimeMillis() / 500L) % 2 == 0)
                Ui.round(right - w + 8 + f7.w(shown), y + 6, 1, 10, 0, Theme.TITLE);
        } else if (type == Module.Opt.KEY) {
            float w = 150;
            boolean listening = listenOpt == o;
            boolean hv = live && hot(right - w, y + 2, w, 18);
            Ui.round(right - w, y + 2, w, 18, 6, listening ? Ui.ACCENT : (hv ? Theme.FIELD_HOT : Theme.FIELD));
            int code = sel.getI(o.key);
            int n = code == 0 ? 0 : usesOf(code).size();
            f7.midCenter(listening ? "Press a key..." : Keys.name(code), right - w / 2f, y + 2, 18, listening ? 0xFFFFFFFF : Theme.TEXT);
            if (!listening && n > 1) {          // the same key is used by something else too
                Ui.round(right - w - 16, y + 6, 10, 10, 5, RED);
                f6.midCenter("!", right - w - 11, y + 6, 10, 0xFFFFFFFF);
                if (hv || hot(right - w - 16, y + 6, 10, 10)) tip = "This key is also used by something else (see Keybinds)";
            }
        } else if (type == Module.Opt.ACTION) {
            float w = 120;
            button(o.buttonText, right - w, y + 2, w, 18, live && hot(right - w, y + 2, w, 18), true);
        } else if (type == Module.Opt.COLOR) {
            int c = sel.color(o.key);
            String hex = String.format("#%06X", c & 0xFFFFFF);
            float sw = 34;
            boolean hv = live && hot(right - sw - 62, y + 2, sw + 62, 18);
            Ui.round(right - sw - 62, y + 2, sw + 62, 18, 6, hv ? Theme.FIELD_HOT : Theme.FIELD);
            Ui.round(right - sw - 58, y + 5, sw - 2, 12, 4, Theme.LINE);
            Ui.round(right - sw - 57, y + 6, sw - 4, 10, 3, c);
            f7.mid(hex, right - 58 + 2, y + 2, 18, Theme.MUTED);
        }
    }

    // ---- previews (how it will look)
    private int loadColor = LogoColor.NORMAL;

    /** Menu Background: the real title screen background, shrunk into a little screen with the logo and buttons on top. */
    private void drawMenuPreview(Module m, int x, int y, int w, int h) {
        float ph = h - 30, pw = Math.min(w - 24, ph * 16f / 9f);
        ph = pw * 9f / 16f;
        float px = x + (w - pw) / 2f, py = y + 20 + (h - 26 - ph) / 2f;
        com.openclient.compat.ScaledResolution sr = new com.openclient.compat.ScaledResolution(mc);
        boolean ok = false;
        float[] d = {px, py, pw, ph};
        int th = m.getI("theme");
        try { ok = SkyShader.draw(mc, sr.getScaledWidth(), sr.getScaledHeight(), d); } catch (Throwable ignored) {}
        if (!ok) ok = SkyPic.still(th, d);
        if (!ok) Ui.gradV(px, py, pw, ph, 0x12225C, 0x060A1E);
        GlStateManager.enableBlend();
        try {                                                      // you, standing where you stand there
            boolean old = OpenMainMenu.classic();
            OpenMainMenu.preview(px + pw * (old ? 0.86f : 0.72f), py + ph * (old ? 0.90f : 0.79f), ph * 0.29f, 0f, null);
        } catch (Throwable t) { Knives.logOnce("title screen preview", t); }
        GlStateManager.enableBlend();
        GlStateManager.disableDepth();
        if (OpenMainMenu.classic()) {
            float bx = px + pw / 2f, bw = pw * 0.21f, bh = ph * 0.042f;
            f8.center("OPENCLIENT", bx, py + ph * 0.26f, 0xFFFFFFFF);
            for (int i = 0; i < 4; i++) Ui.round(bx - bw / 2f, py + ph * 0.38f + i * (bh + 3), bw, bh, 2, Theme.dark ? 0xE6141A2C : 0xEFFFFFFF);
        } else {
            float bx = px + pw * 0.078f, bw = pw * 0.29f, bh = ph * 0.07f;
            f8.draw("OPEN", bx, py + ph * 0.20f, 0xFFFFFFFF, true);
            f8.draw("CLIENT", bx + f8.w("OPEN") + 1, py + ph * 0.20f, LogoColor.small(mc, d, new float[]{bx, py + ph * 0.18f, bw, ph * 0.08f}, ppu), true);
            for (int i = 0; i < 4; i++) Ui.round(bx, py + ph * 0.333f + i * (bh + 2.5f), i == 2 ? bw * 0.56f : bw, bh, 2, i == 2 ? Ui.ACCENT : 0xA80A0F22);
        }
        String s = th == 2 && m.getS("file").trim().isEmpty() ? "Pick your own picture with Choose..." : m.opt("theme").choices[th] + (m.isOn() ? "" : " (turned off right now)");
        f6.draw(s, x + w - 9 - f6.w(s), y + 6, 0xFF8A94AD, false);
    }

    private void drawPreview(Module m, int x, int y, int w, int h) {
        Ui.round(x, y, w, h, 8, 0xFF141A28);
        f6.draw("PREVIEW", x + 9, y + 6, 0xFF8A94AD, false);
        clipV(x + 1, y + 1, w - 2, h - 2);
        int cx = x + w / 2, cy = y + h / 2 + 6;
        if (m instanceof HudElement) {
            HudElement el = (HudElement) m;
            float sc = el.scale() / ms;
            sc = Math.min(sc, (w - 24f) / Math.max(10, el.w));
            sc = Math.min(sc, (h - 26f) / Math.max(8, el.h));
            GlStateManager.pushMatrix();
            GlStateManager.translate(x + (w - el.w * sc) / 2f, y + 18 + (h - 24 - el.h * sc) / 2f, 0f);
            GlStateManager.scale(sc, sc, 1f);
            GlStateManager.enableBlend();
            try { el.draw(mc, true); } catch (Throwable ignored) {}      // a broken preview must not crash the menu
            GlStateManager.popMatrix();
        } else if (m == Registry.crosshair) {
            GlStateManager.pushMatrix();
            GlStateManager.translate((float) cx, (float) cy, 0f);
            GlStateManager.scale(1f / ms, 1f / ms, 1f);     // same size as in the game
            Crosshair.draw(m, 0f, 0f);
            GlStateManager.popMatrix();
        } else if (m == Registry.nametags || m == Registry.nickMod) {
            drawTag(m, x, y, w, h, cx);
        } else if (m == Registry.outline) {
            int c = m.color("color"), t = (int) m.getF("thick");
            int s = 22, bx = cx - s / 2, by = cy - s / 2;
            Gui.drawRect(bx, by, bx + s, by + s, 0x66555560);
            float fill = m.getF("fill");
            if (fill > 0.01f) Gui.drawRect(bx, by, bx + s, by + s, ((int) (fill * 255) << 24) | (c & 0xFFFFFF));
            Gui.drawRect(bx - t, by - t, bx + s + t, by, c);
            Gui.drawRect(bx - t, by + s, bx + s + t, by + s + t, c);
            Gui.drawRect(bx - t, by, bx, by + s, c);
            Gui.drawRect(bx + s, by, bx + s + t, by + s, c);
        } else if (m == Registry.hitColor) {
            int c = m.color("color"), a = (int) (m.getF("strength") * 255) & 255;
            int[][] parts = {{-5, -16, 10, 10}, {-6, -5, 12, 14}, {-11, -5, 5, 14}, {6, -5, 5, 14}, {-6, 9, 6, 12}, {0, 9, 6, 12}};
            for (int i = 0; i < parts.length; i++) {
                Gui.drawRect(cx + parts[i][0], cy + parts[i][1], cx + parts[i][0] + parts[i][2], cy + parts[i][1] + parts[i][3], 0xFF8A8F9C);
                Gui.drawRect(cx + parts[i][0], cy + parts[i][1], cx + parts[i][0] + parts[i][2], cy + parts[i][1] + parts[i][3], (a << 24) | (c & 0xFFFFFF));
            }
        } else if (m == Registry.fog) {
            Gui.drawRect(x + 6, y + 18, x + w - 6, y + h - 6, 0xFF000000 | (m.color("color") & 0xFFFFFF));
        } else if (m == Registry.hotbarLock) {
            int sw = 20, gap = 3, tot = 9 * sw + 8 * gap, bx = cx - tot / 2, by = y + 22;
            for (int i = 0; i < 9; i++) {
                boolean sk = MiscMods.slotSkipped(i);
                int sx = bx + i * (sw + gap);
                Gui.drawRect(sx, by, sx + sw, by + sw, sk ? 0xFF4A1A1E : 0xFF1F3B2A);
                Gui.drawRect(sx, by + sw, sx + sw, by + sw + 2, sk ? 0xFFFF4040 : 0xFF2ECC71);
                String n = String.valueOf(i + 1);
                f8.draw(n, sx + (sw - f8.w(n)) / 2f, by + (sw - f8.h()) / 2f - 1, sk ? 0xFFFF8080 : 0xFFB8F5CF, false);
            }
            f6.draw("Red = the wheel jumps over it.  Green = the wheel stops there.", x + 9, y + h - 14, 0xFF8A94AD, false);
        } else if (m == Registry.chat) {
            drawChatPreview(m, x, y, w, h);
        } else if (m == Registry.menuSky) {
            drawMenuPreview(m, x, y, w, h);
        } else if (m == Registry.loadScreen) {
            float ph = h - 30, pw = ph * 16f / 9f, px = x + (w - pw) / 2f, py = y + 20;
            clipV(px, py, pw, ph);
            GlStateManager.pushMatrix();
            GlStateManager.translate(px, py, 0f);
            GlStateManager.scale(pw / 960f, pw / 960f, 1f);
            LogoColor.fixed = loadColor;
            try { LoadScreen.paint(mc, 960, 540, System.currentTimeMillis() % 6000L / 5400f, "Joining mc.hypixel.net", "", m.getI("style")); }
            catch (Throwable t) { Knives.logOnce("loading screen preview", t); }
            finally { LogoColor.fixed = 0; }
            GlStateManager.popMatrix();
            loadColor = LogoColor.small(mc, new float[]{px, py, pw, ph}, new float[]{px + pw * 0.7f, py + ph * 0.05f, pw * 0.28f, ph * 0.09f}, ppu);
            clipV(x + 1, y + 1, w - 2, h - 2);
        } else if (m == Registry.gameSky) {
            float ph = h - 30, pw = ph * 16f / 9f;
            float[] d = {x + (w - pw) / 2f, y + 21, pw, ph};
            try { SkyPic.gamePreview(mc, m, d, false); } catch (Throwable t) { Knives.logOnce("sky preview", t); }
            GlStateManager.enableBlend();
            String s = m.getI("theme") == 2 && m.getS("file").trim().isEmpty() ? "Pick your own picture with Choose..." : m.opt("theme").choices[m.getI("theme")] + (m.isOn() ? "" : " (turned off right now)");
            f6.draw(s, x + w - 9 - f6.w(s), y + 6, 0xFF8A94AD, false);
        } else if (m == Registry.pauseMenu) {
            try { PauseScreen.preview(x + 10, y + 18, w - 20, h - 24); } catch (Throwable ignored) {}
            GlStateManager.enableBlend();
        } else if (m == Registry.wings || m == Registry.hats || m == Registry.masks || m == Registry.pets || m == Registry.auras || m == Registry.trails) {
            // you, slowly turning, with your own skin
            boolean head = m == Registry.hats || m == Registry.masks;
            float yaw = (System.currentTimeMillis() % 12000L) / 12000f * 360f, s = m == Registry.trails ? 58f : m == Registry.wings || m == Registry.auras ? 62f : 78f;
            if (m == Registry.trails) yaw = 100f + 48f * (float) Math.sin((System.currentTimeMillis() % 12000L) / 12000.0 * Math.PI * 2);      // from the side, so you see the trail
            float feet = head ? y + 22 + (h - 18) / 2f + s * 1.35f : y + h - 20;
            try { OpenMainMenu.preview(cx, feet, s, yaw, m); } catch (Throwable t) { Knives.logOnce("cosmetic preview", t); }
            GlStateManager.enableBlend();
            GlStateManager.disableDepth();
            GlStateManager.color(1f, 1f, 1f, 1f);
            if (!m.isOnSelf()) f6.draw("Turned off right now", x + w - 9 - f6.w("Turned off right now"), y + 6, 0xFF8A94AD, false);
        } else if (m == Registry.ghost || m == Registry.headless) {
            float yaw = (System.currentTimeMillis() % 12000L) / 12000f * 360f;
            try { OpenMainMenu.preview(cx, y + h - 20, 72f, yaw, m); } catch (Throwable t) { Knives.logOnce("cosmetic preview", t); }
            GlStateManager.enableBlend();
            GlStateManager.disableDepth();
            GlStateManager.color(1f, 1f, 1f, 1f);
            if (!m.isOnSelf()) f6.draw("Turned off right now", x + w - 9 - f6.w("Turned off right now"), y + 6, 0xFF8A94AD, false);
        } else if (m == Registry.customSword) {
            try { KnifePreview.inBox(x + 1, y + 1, w - 2, h - 2); } catch (Throwable t) { Knives.logOnce("sword preview", t); }
            GlStateManager.enableBlend();
            GlStateManager.disableDepth();
            GlStateManager.color(1f, 1f, 1f, 1f);
            if (!m.isOnSelf()) f6.draw("Turned off right now", x + w - 9 - f6.w("Turned off right now"), y + 6, 0xFF8A94AD, false);
        } else if (FxPreview.kindOf(m) >= 0 || m == Registry.killStreak || m == Registry.spawnFx || m == Registry.blockGlow || m == Registry.shotTrails) {
            try { FxPreview.draw(m, x, y, w, h, cx); } catch (Throwable t) { Knives.logOnce("effect preview", t); }
            GlStateManager.enableBlend();
            GlStateManager.disableDepth();
            GlStateManager.color(1f, 1f, 1f, 1f);
            if (FxPreview.kindOf(m) >= 0) f7.draw(FxPreview.fxLabel(m), x + 9, y + h - 15, 0xFFE7EBF5, false);
            if (m == Registry.spawnFx) f7.draw(FxPreview.spawnLabel(), x + 9, y + h - 15, 0xFFE7EBF5, false);
            if (m == Registry.killStreak) f7.draw(FxPreview.label(), x + 9, y + h - 15, 0xFFE7EBF5, false);
            if (m == Registry.shotTrails) { f7.draw("Arrow", x + 9, y + 24, 0xFFE7EBF5, false); f7.draw("Pearl", x + 9, y + 24 + (h - 24) / 2, 0xFFE7EBF5, false); }
            if (!m.isOnSelf()) f6.draw("Turned off right now", x + w - 9 - f6.w("Turned off right now"), y + 6, 0xFF8A94AD, false);
        } else if (m == Registry.heightLimit) {
            int c = m.color("color");
            for (int i = -4; i <= 4; i++) Gui.drawRect(cx + i * 12, cy - 8, cx + i * 12 + 1, cy + 14, 0x99000000 | (c & 0xFFFFFF));
            for (int j = 0; j <= 2; j++) Gui.drawRect(cx - 48, cy - 8 + j * 11, cx + 49, cy - 7 + j * 11, 0x99000000 | (c & 0xFFFFFF));
            f6.draw("Y " + (int) m.getF("limit"), x + w - 44, y + 6, 0xFFE7EBF5, false);
        }
        unclip();
    }

    /** You with your own skin and your name over your head, just like in the game (Name Tags, and Name and Rank). */
    private void drawTag(Module m, int x, int y, int w, int h, int cx) {
        boolean tags = m == Registry.nametags, on = m.parent == null ? m.isOnSelf() : m.parent.isOnSelf();
        String s = NameTags.previewText(tags);
        int sw = mc.fontRendererObj.getStringWidth(s);
        boolean under = tags && m.getB("under");
        float size = tags ? m.getF("scale") : 1f, lines = under ? 20f : 10f, body = Math.min(62f, (h - 34f) / (1.92f + lines * 0.02667f * size)), feet = y + h - 14f, yaw = 24f * (float) Math.sin((System.currentTimeMillis() % 7000L) / 7000.0 * Math.PI * 2);
        float k = Math.min(0.02667f * body * size, (w - 24f) / Math.max(1, sw + 4)), top = Math.min(feet - 2.3f * body, feet - 1.92f * body - lines * k);      // a very big tag never covers your head
        try { OpenMainMenu.preview(cx, feet, body, yaw, m); } catch (Throwable t) { Knives.logOnce("name preview", t); }
        GlStateManager.enableBlend();
        GlStateManager.disableDepth();
        GlStateManager.color(1f, 1f, 1f, 1f);
        GlStateManager.pushMatrix();
        GlStateManager.translate((float) cx, top, 0f);
        GlStateManager.scale(k, k, 1f);
        if (!tags || m.getB("bg")) Gui.drawRect(-sw / 2 - 2, -1, sw / 2 + 2, 9, 0x4D000000);
        mc.fontRendererObj.drawString(s, -sw / 2, 0, 0xFFFFFFFF, tags && m.getB("shadow"));
        if (under) { String u = "20 \u00a7c\u2764"; mc.fontRendererObj.drawString(u, -mc.fontRendererObj.getStringWidth(u) / 2, 10, 0xFFFFFFFF, m.getB("shadow")); }
        GlStateManager.popMatrix();
        GlStateManager.color(1f, 1f, 1f, 1f);
        if (!on) f6.draw("Turned off right now", x + w - 9 - f6.w("Turned off right now"), y + 6, 0xFF8A94AD, false);
    }

    private static final String[] CHAT_SAMPLE = {
            "\u00a7a[VIP] Steve\u00a7f: anyone want to party?",
            "\u00a76[MVP\u00a7c+\u00a76] Alex\u00a7f: gg that was close",
            "\u00a7eThe game starts in \u00a7c5 \u00a7eseconds!",
            "\u00a7bYou earned \u00a76+10 coins\u00a7b for playing.",
            "\u00a77Notch\u00a7f: has anyone seen my diamond pickaxe? I left it right next to the spawn",
            "\u00a7cBED DESTRUCTION > \u00a7fYour bed was broken by \u00a7aHerobrine\u00a7f!",
            "\u00a7a[VIP] Steve\u00a7f: go go go",
            "\u00a7eCross-teaming is not allowed!",
            "\u00a7b+2 Diamonds"};

    /** The chat as it will really look in game: its size, width, height, background and colors. */
    private void drawChatPreview(Module m, int x, int y, int w, int h) {
        com.openclient.compat.FontRenderer fr = mc.fontRendererObj;
        float sc = Math.max(0.25f, m.getF("scale") / 100f);
        int widthPx = Math.max(40, (int) m.getF("width"));
        int closed = Math.max(1, (int) m.getF("hclosed") / 9), open = Math.max(1, (int) m.getF("hopen") / 9);
        float op = Math.max(0.1f, m.getF("opacity") / 100f) * 0.9f + 0.1f;
        boolean colors = m.getB("colors"), compact = m.getB("compact");
        String stamp = Registry.chatTime != null && Registry.chatTime.isOn() ? QolMods.stampText((Registry.chatTime.getI("format") == 1 ? "2:05" : "14:05") + (Registry.chatTime.getB("seconds") ? ":30" : "") + (Registry.chatTime.getI("format") == 1 ? " PM" : "")) : "";

        // the messages, oldest first (compact chat folds the 3 coin messages into one with (x3))
        List<String> msgs = new ArrayList<String>();
        for (int i = 0; i < CHAT_SAMPLE.length; i++) {
            if (i == 3) {
                if (compact) msgs.add(stamp + CHAT_SAMPLE[i] + " \u00a77(x3)");
                else for (int k = 0; k < 3; k++) msgs.add(stamp + CHAT_SAMPLE[i]);
            } else msgs.add(stamp + CHAT_SAMPLE[i]);
        }
        int wrapW = Math.max(10, (int) (widthPx / sc));
        List<String> lines = new ArrayList<String>();
        for (String s0 : msgs) {
            String s1 = colors ? s0 : com.openclient.compat.EnumChatFormatting.getTextWithoutFormattingCodes(s0);
            lines.addAll(fr.listFormattedStringToWidth(s1, wrapW));
        }

        // fit the real size into the box (never bigger than in game)
        float boxW = (wrapW + 4) * sc, boxH = Math.max(open, closed) * 9 * sc;
        float k = Math.min(1f / ms, Math.min((w - 24f) / boxW, (h - 34f) / boxH));
        float ox = x + 12, oy = y + h - 10;
        GlStateManager.pushMatrix();
        GlStateManager.translate(ox, oy, 0f);
        GlStateManager.scale(k, k, 1f);
        // gray box = how tall the chat gets when you open it, blue box = when it is closed
        int ow = Math.round(boxW), ohOpen = Math.round(open * 9 * sc), ohClosed = Math.round(closed * 9 * sc);
        Ui.outline(-1, -ohOpen - 1, ow + 2, ohOpen + 2, 0x55FFFFFF);
        Ui.outline(-1, -ohClosed - 1, ow + 2, ohClosed + 2, Ui.accentA(0xCC));
        GlStateManager.scale(sc, sc, 1f);
        int a = (int) (255f * op);
        int n = Math.min(closed, lines.size());
        for (int i = 0; i < n; i++) {
            String line = lines.get(lines.size() - 1 - i);
            int yy = -i * 9;
            Gui.drawRect(0, yy - 9, wrapW + 4, yy, (a / 2) << 24);
            GlStateManager.enableBlend();
            if (a > 3) fr.drawStringWithShadow(line, 0f, yy - 8, 0xFFFFFF | (a << 24));
        }
        GlStateManager.popMatrix();
        f6.draw("Blue box = chat closed   Gray box = chat open", x + w - 9 - f6.w("Blue box = chat closed   Gray box = chat open"), y + 6, 0xFF8A94AD, false);
    }

    // ---- color picker (hue wheel)
    private static final int PKW = 250, PKH = 176;
    private float pkx() { return cx() + (cw() - PKW) / 2f; }
    private float pky() { return y0 + (PH - PKH) / 2f; }
    private float wheelCx() { return pkx() + 72; }
    private float wheelCy() { return pky() + 88; }
    private static final float WHEEL_R = 52;

    private void openPicker(Module m, Module.Opt o) {
        pickMod = m;
        pickOpt = o;
        int c = m.color(o.key);
        float[] hsb = Color.RGBtoHSB((c >> 16) & 255, (c >> 8) & 255, c & 255, null);
        pickH = hsb[0]; pickS = hsb[1]; pickV = hsb[2];
        hexFocus = false;
        hexBuf = String.format("%06X", c & 0xFFFFFF);
    }

    private void closePicker() {
        pickOpt = null;
        pickMod = null;
        hexFocus = false;
        dragMode = 0;
    }

    private void applyPick() {
        int rgb = Color.HSBtoRGB(pickH, pickS, pickV) & 0xFFFFFF;
        pickMod.setColor(pickOpt, rgb);
        if (!hexFocus) hexBuf = String.format("%06X", rgb);
    }

    private void drawPicker() {
        Ui.round(x0, y0, PW, PH, 12, 0x88000000);
        float px = pkx(), py = pky();
        Ui.round(px - 1, py - 1, PKW + 2, PKH + 2, 11, Theme.LINE);
        Ui.round(px, py, PKW, PKH, 10, Theme.dark ? 0xFF171C2A : 0xFFFFFFFF);
        f7.draw("Pick a color", px + 14, py + 9, Theme.TITLE, false);

        Ui.wheel(wheelCx(), wheelCy(), WHEEL_R, pickV);
        double ang = Math.PI * 2 * pickH;
        float mx = (float) (wheelCx() + Math.cos(ang) * WHEEL_R * pickS);
        float my = (float) (wheelCy() + Math.sin(ang) * WHEEL_R * pickS);
        Ui.round(mx - 4.5f, my - 4.5f, 9, 9, 4.5f, 0xFFFFFFFF);
        Ui.round(mx - 3, my - 3, 6, 6, 3, 0xFF000000 | (Color.HSBtoRGB(pickH, pickS, pickV) & 0xFFFFFF));

        float bx = px + 20, by = py + 156, bw = 104;
        Ui.gradH(bx, by, bw, 8, 0x000000, Color.HSBtoRGB(pickH, pickS, 1f) & 0xFFFFFF);
        float kx = bx + bw * pickV;
        Ui.round(kx - 3, by - 2, 6, 12, 3, 0xFFFFFFFF);

        float rx = px + 146;
        int cur = Color.HSBtoRGB(pickH, pickS, pickV) & 0xFFFFFF;
        Ui.round(rx, py + 30, 90, 22, 6, 0xFF000000 | cur);
        Ui.round(rx, py + 58, 90, 20, 6, hexFocus ? Theme.FIELD_HOT : Theme.FIELD);
        String hx = "#" + hexBuf;
        f7.mid(hx, rx + 9, py + 58, 20, Theme.TEXT);
        if (hexFocus && (System.currentTimeMillis() / 500L) % 2 == 0)
            Ui.round(rx + 10 + f7.w(hx), py + 63, 1, 10, 0, Theme.TITLE);
        for (int i = 0; i < PRESETS.length; i++) {
            float sx = rx + (i % 4) * 23, sy = py + 92 + (i / 4) * 23;
            boolean hv = hot(sx, sy, 16, 16);
            Ui.round(sx - 1, sy - 1, 18, 18, 5, hv ? Ui.ACCENT : Theme.LINE);
            Ui.round(sx, sy, 16, 16, 4, 0xFF000000 | PRESETS[i]);
        }
    }

    private void pickFromWheel(float mx, float my) {
        float dx = mx - wheelCx(), dy = my - wheelCy();
        float dist = (float) Math.sqrt(dx * dx + dy * dy);
        pickS = Math.min(1f, dist / WHEEL_R);
        double a = Math.atan2(dy, dx) / (Math.PI * 2);
        pickH = (float) ((a + 1.0) % 1.0);
        applyPick();
    }

    private void pickFromBar(float mx) {
        float bx = pkx() + 20;
        pickV = Math.max(0f, Math.min(1f, (mx - bx) / 104f));
        applyPick();
    }

    private void clickPicker(float mx, float my) {
        float px = pkx(), py = pky();
        hexFocus = false;
        if (!in(mx, my, px, py, PKW, PKH)) { closePicker(); return; }
        float dx = mx - wheelCx(), dy = my - wheelCy();
        if (dx * dx + dy * dy <= (WHEEL_R + 3) * (WHEEL_R + 3)) { dragMode = 2; pickFromWheel(mx, my); return; }
        if (in(mx, my, px + 14, py + 150, 116, 20)) { dragMode = 3; pickFromBar(mx); return; }
        float rx = px + 146;
        if (in(mx, my, rx, py + 58, 90, 20)) { hexFocus = true; return; }
        for (int i = 0; i < PRESETS.length; i++) {
            float sx = rx + (i % 4) * 23, sy = py + 92 + (i / 4) * 23;
            if (in(mx, my, sx, sy, 16, 16)) {
                int c = PRESETS[i];
                float[] hsb = Color.RGBtoHSB((c >> 16) & 255, (c >> 8) & 255, c & 255, null);
                pickH = hsb[0]; pickS = hsb[1]; pickV = hsb[2];
                pickMod.setColor(pickOpt, c);
                hexBuf = String.format("%06X", c);
                return;
            }
        }
    }

    // ---------------------------------------------------------------- Profiles (presets): save, share, import
    private float sy() { return y0 + 54; }
    private float[] presetField() { return new float[]{cx(), sy() + 14, cw() - 74, 22}; }
    private float[] presetSave() { return new float[]{cr() - 66, sy() + 14, 66, 22}; }
    private float[] importBtn() { return new float[]{cx(), sy() + 42, 130, 20}; }
    private float[] pasteBtn() { return new float[]{cx() + 136, sy() + 42, 120, 20}; }
    private float[] cleanBtn() { return new float[]{cx() + 262, sy() + 42, 110, 20}; }
    private int presetRowsVisible() { return Math.max(1, (int) ((gridBottom() - (sy() + 96)) / 28f)); }
    private float presetRowY(int i) { return sy() + 96 + i * 28; }
    private volatile String importedMsg = null;

    private void drawPresets() {
        float y = sy();
        f6.draw("A profile saves your mods, their settings, colors and HUD spots.", cx(), y - 2, Theme.MUTED, false);
        float[] pf = presetField();
        Ui.round(pf[0], pf[1], pf[2], pf[3], 7, presetFocus ? Theme.FIELD_HOT : Theme.FIELD);
        if (presetName.length() == 0 && !presetFocus) f7.mid("Name your profile, like Bedwars", pf[0] + 9, pf[1], pf[3], Theme.MUTED);
        else f7.mid(presetName, pf[0] + 9, pf[1], pf[3], Theme.TEXT);
        if (presetFocus && (System.currentTimeMillis() / 500L) % 2 == 0) Ui.round(pf[0] + 10 + f7.w(presetName), pf[1] + 6, 1, 10, 0, Theme.TITLE);
        float[] sv = presetSave(), ib = importBtn();
        button("Save", sv[0], sv[1], sv[2], sv[3], hot(sv[0], sv[1], sv[2], sv[3]), true);
        button("Import a file", ib[0], ib[1], ib[2], ib[3], hot(ib[0], ib[1], ib[2], ib[3]), false);
        float[] pb = pasteBtn();
        button("Paste a code", pb[0], pb[1], pb[2], pb[3], hot(pb[0], pb[1], pb[2], pb[3]), false);
        if (hot(pb[0], pb[1], pb[2], pb[3])) tip = "Copy a friend's profile code, then click here";
        float[] cb = cleanBtn();
        button("Clean Profile", cb[0], cb[1], cb[2], cb[3], hot(cb[0], cb[1], cb[2], cb[3]), false);
        if (hot(cb[0], cb[1], cb[2], cb[3])) tip = "Adds a profile with every mod turned off and the smallest HUD (uses the name you typed, if any)";
        if (hot(ib[0], ib[1], ib[2], ib[3])) tip = "Add a .openclient file a friend sent you";
        if (importedMsg != null) {
            presetMsg = importedMsg;
            importedMsg = null;
            presetList = null;
        }
        if (presetMsg.length() > 0) f6.draw(f6.fit(presetMsg, cw()), cx(), y + 68, GOOD, false);
        sectionTitle("YOUR PROFILES", cx(), y + 82);
        if (presetList == null) presetList = PresetStore.list();
        int vis = presetRowsVisible();
        presetScroll = Math.max(0, Math.min(Math.max(0, presetList.size() - vis), presetScroll));
        if (presetList.isEmpty()) f7.draw("No profiles yet. Type a name and press Save.", cx(), y + 100, Theme.MUTED, false);
        for (int i = 0; i < vis && i + presetScroll < presetList.size(); i++) {
            String n = presetList.get(i + presetScroll);
            float ry = presetRowY(i), rw = cw() - 8;
            Ui.round(cx(), ry, rw, 24, 7, Theme.CARD);
            int pc = profileColor(n);
            if (pc == 0) Icons.draw(Icons.named("user"), cx() + 8, Math.round(ry + 7), 10, Theme.ICON);
            else Ui.round(cx() + 8, ry + 7, 10, 10, 5, pc);
            if (hot(cx() + 4, ry + 3, 18, 18)) tip = "Click to give this profile a color";
            f7.mid(f7.fit(n, rw - 322), cx() + 24, ry, 24, Theme.TEXT);
            float cdx = cx() + rw - 282, lx = cx() + rw - 224, ux = cx() + rw - 166, shx = cx() + rw - 98, dx = cx() + rw - 30;
            button("Code", cdx, ry + 3, 52, 18, hot(cdx, ry + 3, 52, 18), false);
            if (hot(cdx, ry + 3, 52, 18)) tip = "Copies a short code you can paste in Discord";
            button("Load", lx, ry + 3, 52, 18, hot(lx, ry + 3, 52, 18), true);
            button("Update", ux, ry + 3, 62, 18, hot(ux, ry + 3, 62, 18), false);
            if (hot(ux, ry + 3, 62, 18)) tip = "Saves your setup right now into this profile";
            button("File", shx, ry + 3, 62, 18, hot(shx, ry + 3, 62, 18), false);
            button("X", dx, ry + 3, 24, 18, hot(dx, ry + 3, 24, 18), false);
            if (hot(shx, ry + 3, 62, 18)) tip = "Saves it to your Desktop as a .openclient file to send";
        }
        if (presetList.size() > vis) {
            float trackH = vis * 28f, th = Math.max(16f, trackH * vis / presetList.size());
            float ty = presetRowY(0) + (trackH - th) * presetScroll / Math.max(1, presetList.size() - vis);
            Ui.round(cr() + 5, ty, 3, th, 1.5f, Theme.alpha(Ui.ACCENT, 0x70));
        }
    }

    // ---- profile colors (saved only on this PC, never inside the profile itself)
    private static final int[] PCOLORS = {0, 0xFF3D5AFE, 0xFF22C55E, 0xFFEF4444, 0xFFF59E0B, 0xFFA855F7, 0xFFEC4899, 0xFF06B6D4, 0xFFFFFFFF};

    private static int profileColor(String name) {
        int i = (int) Settings.getFloat("ui.picon." + PresetStore.clean(name).replace(' ', '_'), 0f);
        return i <= 0 || i >= PCOLORS.length ? 0 : PCOLORS[i];
    }

    /** Opens a file picker (in the background so the game keeps running) and adds the chosen profile file. */
    private void chooseImport() {
        new Thread(new Runnable() {
            public void run() {
                try { javax.swing.UIManager.setLookAndFeel(javax.swing.UIManager.getSystemLookAndFeelClassName()); } catch (Exception ignored) {}
                com.openclient.compat.FileChooser fc = new com.openclient.compat.FileChooser(PresetStore.desktop());
                fc.setDialogTitle("Pick an OpenClient profile (.openclient)");
                fc.setFileFilter(new com.openclient.compat.FileChooser.Filter("OpenClient profile", "openclient", "properties"));
                if (fc.showOpenDialog(null) == com.openclient.compat.FileChooser.APPROVE_OPTION) {
                    String n = PresetStore.importFile(fc.getSelectedFile());
                    importedMsg = n != null ? "Added \"" + n + "\". Press Load to use it." : "That file is not an OpenClient profile.";
                }
            }
        }, "OpenClient-Import").start();
    }

    private static void showFile(java.io.File f) {
        try { Runtime.getRuntime().exec(new String[]{"explorer.exe", "/select,", f.getAbsolutePath()}); }
        catch (Throwable t) { try { com.openclient.compat.GuiScreen.openFile(f.getParentFile()); } catch (Throwable ignored) {} }
    }

    private void clickPresets(float vx, float vy, int btn) {
        if (btn != 0) return;
        float[] pf = presetField(), sv = presetSave(), ib = importBtn();
        if (in(vx, vy, pf[0], pf[1], pf[2], pf[3])) { presetFocus = true; return; }
        if (in(vx, vy, sv[0], sv[1], sv[2], sv[3])) { doSavePreset(); return; }
        if (in(vx, vy, ib[0], ib[1], ib[2], ib[3])) { chooseImport(); return; }
        float[] cb = cleanBtn();
        if (in(vx, vy, cb[0], cb[1], cb[2], cb[3])) {
            String made = PresetStore.newClean(presetName);
            presetName = "";
            presetMsg = made != null ? "Added \"" + made + "\". Load it to turn every mod off (your other profiles stay)." : "Could not make a clean profile.";
            presetList = null;
            return;
        }
        float[] pb = pasteBtn();
        if (in(vx, vy, pb[0], pb[1], pb[2], pb[3])) {
            String got = PresetStore.importCode(getClipboardString());
            presetMsg = got != null ? "Added \"" + got + "\" from the code. Press Load to use it." : "No profile code found. Copy the whole code (it starts with OC1:) and try again.";
            presetList = null;
            return;
        }
        if (presetList == null) return;
        int vis = presetRowsVisible();
        for (int i = 0; i < vis && i + presetScroll < presetList.size(); i++) {
            String n = presetList.get(i + presetScroll);
            float ry = presetRowY(i), rw = cw() - 8;
            float cdx = cx() + rw - 282, lx = cx() + rw - 224, ux = cx() + rw - 166, shx = cx() + rw - 98, dx = cx() + rw - 30;
            if (in(vx, vy, cx() + 4, ry + 3, 18, 18)) {
                String key = "ui.picon." + PresetStore.clean(n).replace(' ', '_');
                Settings.set(key, ((int) Settings.getFloat(key, 0f) + 1) % PCOLORS.length);
                return;
            }
            if (in(vx, vy, cdx, ry + 3, 52, 18)) {
                String code = PresetStore.toCode(n);
                if (code == null) { presetMsg = "Could not make a code for that profile."; return; }
                setClipboardString(code);
                presetMsg = code.length() <= 2000 ? "Code copied! Paste it in Discord. Your friend copies it and presses Paste a code."
                        : "Code copied (" + code.length() + " letters, too long for one Discord message: use File instead).";
                return;
            }
            if (in(vx, vy, ux, ry + 3, 62, 18)) {
                presetMsg = PresetStore.save(n) ? "Updated \"" + n + "\" with your setup right now." : "Could not update that profile.";
                return;
            }
            if (in(vx, vy, lx, ry + 3, 52, 18)) {
                presetMsg = PresetStore.load(n) ? "Loaded \"" + n + "\"." : "Could not load that profile.";
                if (presetMsg.startsWith("Loaded")) AutoProfile.loadedByHand(n);
                rowsCache = null;
                for (Module gm : Registry.ALL) glow.remove(gm);
                Theme.refresh();
                Ui.refreshAccent();
                return;
            }
            if (in(vx, vy, shx, ry + 3, 62, 18)) {
                java.io.File out = PresetStore.share(n);
                presetMsg = out != null ? "Saved " + out.getName() + " to your Desktop. Send it to a friend!" : "Could not save that profile.";
                if (out != null) showFile(out);
                return;
            }
            if (in(vx, vy, dx, ry + 3, 24, 18)) {
                PresetStore.delete(n);
                presetList = PresetStore.list();
                presetMsg = "Deleted \"" + n + "\".";
                return;
            }
        }
    }

    private void doSavePreset() {
        String n = PresetStore.clean(presetName);
        if (n.length() == 0) { presetMsg = "Type a name first."; return; }
        presetMsg = PresetStore.save(n) ? "Saved \"" + n + "\"." : "Could not save the profile.";
        presetList = PresetStore.list();
        presetName = "";
        presetFocus = false;
    }

    // ---------------------------------------------------------------- Keybinds: a keyboard that shows every key in use
    /** One thing that uses a key. */
    private static final class Use {
        final String name; final boolean ours; final boolean active; final Module mod;
        Use(String name, boolean ours, boolean active, Module mod) { this.name = name; this.ours = ours; this.active = active; this.mod = mod; }
    }

    private Map<Integer, List<Use>> usesCache = null;
    private long usesAt = 0L;

    private Map<Integer, List<Use>> uses() {
        long now = System.currentTimeMillis();
        if (usesCache != null && now - usesAt < 400L) return usesCache;
        Map<Integer, List<Use>> map = new HashMap<Integer, List<Use>>();
        // Minecraft's own keys (and OpenClient's menu key, which lives there too)
        for (net.minecraft.client.KeyMapping kb : com.openclient.compat.Minecraft.real().options.keyMappings) {
            if (kb.getCategory() == net.minecraft.client.KeyMapping.Category.DEBUG) continue;      // these only work together with F3
            int code = OpenClient.keyOf(kb);
            if (code == 0) continue;
            boolean ours = OpenClient.isMenuKey(kb);
            String cat = G.keyCategory(kb);
            add(map, code, new Use(I18n.format(kb.getName()) + (ours ? "" : "  (" + cat + ")"), ours, true, null));
        }
        // keys that are built into the game and cannot be changed
        add(map, Keyboard.KEY_ESCAPE, new Use("Pause menu (built in)", false, true, null));
        add(map, Keyboard.KEY_F1, new Use("Hide the HUD (built in)", false, true, null));
        add(map, Keyboard.KEY_F3, new Use("Debug screen (built in)", false, true, null));
        // OpenClient mods
        for (Module m : Registry.ALL) {
            for (Module.Opt o : m.opts) {
                if (o.type != Module.Opt.KEY) continue;
                int code = m.getI(o.key);
                if (code == 0) continue;
                add(map, code, new Use(m.name + ": " + o.label, true, m.isOn(), m));
            }
        }
        usesCache = map;
        usesAt = now;
        return map;
    }

    private static void add(Map<Integer, List<Use>> map, int code, Use u) {
        List<Use> l = map.get(Integer.valueOf(code));
        if (l == null) { l = new ArrayList<Use>(); map.put(Integer.valueOf(code), l); }
        l.add(u);
    }

    private List<Use> usesOf(int code) {
        List<Use> l = uses().get(Integer.valueOf(code));
        return l == null ? new ArrayList<Use>() : l;
    }

    private static int activeCount(List<Use> l) {
        int n = 0;
        for (Use u : l) if (u.active) n++;
        return n;
    }

    // {label, key code, width (in key units)}; a label of "" with code 0 is a gap
    private static final Object[][][] KB = {
            {{"Esc", Keyboard.KEY_ESCAPE, 1f}, {"", 0, 1f}, {"F1", Keyboard.KEY_F1, 1f}, {"F2", Keyboard.KEY_F2, 1f}, {"F3", Keyboard.KEY_F3, 1f}, {"F4", Keyboard.KEY_F4, 1f},
                    {"", 0, 0.5f}, {"F5", Keyboard.KEY_F5, 1f}, {"F6", Keyboard.KEY_F6, 1f}, {"F7", Keyboard.KEY_F7, 1f}, {"F8", Keyboard.KEY_F8, 1f},
                    {"", 0, 0.5f}, {"F9", Keyboard.KEY_F9, 1f}, {"F10", Keyboard.KEY_F10, 1f}, {"F11", Keyboard.KEY_F11, 1f}, {"F12", Keyboard.KEY_F12, 1f}},
            {{"`", Keyboard.KEY_GRAVE, 1f}, {"1", Keyboard.KEY_1, 1f}, {"2", Keyboard.KEY_2, 1f}, {"3", Keyboard.KEY_3, 1f}, {"4", Keyboard.KEY_4, 1f},
                    {"5", Keyboard.KEY_5, 1f}, {"6", Keyboard.KEY_6, 1f}, {"7", Keyboard.KEY_7, 1f}, {"8", Keyboard.KEY_8, 1f}, {"9", Keyboard.KEY_9, 1f},
                    {"0", Keyboard.KEY_0, 1f}, {"-", Keyboard.KEY_MINUS, 1f}, {"=", Keyboard.KEY_EQUALS, 1f}, {"Back", Keyboard.KEY_BACK, 2f}},
            {{"Tab", Keyboard.KEY_TAB, 1.5f}, {"Q", Keyboard.KEY_Q, 1f}, {"W", Keyboard.KEY_W, 1f}, {"E", Keyboard.KEY_E, 1f}, {"R", Keyboard.KEY_R, 1f},
                    {"T", Keyboard.KEY_T, 1f}, {"Y", Keyboard.KEY_Y, 1f}, {"U", Keyboard.KEY_U, 1f}, {"I", Keyboard.KEY_I, 1f}, {"O", Keyboard.KEY_O, 1f},
                    {"P", Keyboard.KEY_P, 1f}, {"[", Keyboard.KEY_LBRACKET, 1f}, {"]", Keyboard.KEY_RBRACKET, 1f}, {"\\", Keyboard.KEY_BACKSLASH, 1.5f}},
            {{"Caps", Keyboard.KEY_CAPITAL, 1.75f}, {"A", Keyboard.KEY_A, 1f}, {"S", Keyboard.KEY_S, 1f}, {"D", Keyboard.KEY_D, 1f}, {"F", Keyboard.KEY_F, 1f},
                    {"G", Keyboard.KEY_G, 1f}, {"H", Keyboard.KEY_H, 1f}, {"J", Keyboard.KEY_J, 1f}, {"K", Keyboard.KEY_K, 1f}, {"L", Keyboard.KEY_L, 1f},
                    {";", Keyboard.KEY_SEMICOLON, 1f}, {"'", Keyboard.KEY_APOSTROPHE, 1f}, {"Enter", Keyboard.KEY_RETURN, 2.25f}},
            {{"Shift", Keyboard.KEY_LSHIFT, 2.25f}, {"Z", Keyboard.KEY_Z, 1f}, {"X", Keyboard.KEY_X, 1f}, {"C", Keyboard.KEY_C, 1f}, {"V", Keyboard.KEY_V, 1f},
                    {"B", Keyboard.KEY_B, 1f}, {"N", Keyboard.KEY_N, 1f}, {"M", Keyboard.KEY_M, 1f}, {",", Keyboard.KEY_COMMA, 1f}, {".", Keyboard.KEY_PERIOD, 1f},
                    {"/", Keyboard.KEY_SLASH, 1f}, {"Shift", Keyboard.KEY_RSHIFT, 2.75f}},
            {{"Ctrl", Keyboard.KEY_LCONTROL, 1.25f}, {"Win", Keyboard.KEY_LMETA, 1.25f}, {"Alt", Keyboard.KEY_LMENU, 1.25f}, {"Space", Keyboard.KEY_SPACE, 6.25f},
                    {"Alt", Keyboard.KEY_RMENU, 1.25f}, {"Win", Keyboard.KEY_RMETA, 1.25f}, {"Menu", Keyboard.KEY_APPS, 1.25f}, {"Ctrl", Keyboard.KEY_RCONTROL, 1.25f}}};
    // the small block on the right: {label, code, column (0-2), row}
    private static final Object[][] NAVKEYS = {
            {"Ins", Keyboard.KEY_INSERT, 0, 1}, {"Home", Keyboard.KEY_HOME, 1, 1}, {"PgUp", Keyboard.KEY_PRIOR, 2, 1},
            {"Del", Keyboard.KEY_DELETE, 0, 2}, {"End", Keyboard.KEY_END, 1, 2}, {"PgDn", Keyboard.KEY_NEXT, 2, 2},
            {"↑", Keyboard.KEY_UP, 1, 4}, {"←", Keyboard.KEY_LEFT, 0, 5}, {"↓", Keyboard.KEY_DOWN, 1, 5}, {"→", Keyboard.KEY_RIGHT, 2, 5}};
    private static final String[] MOUSE_NAMES = {"Left click", "Right click", "Middle click", "Mouse 4", "Mouse 5"};

    private float kbU() { return Math.min(30f, cw() / 18.6f); }
    private float kbX() { return cx() + (cw() - 18.5f * kbU()) / 2f; }
    private float kbY() { return y0 + 58; }

    /** Every key on the drawing: {x, y, w, h, code} plus its label, in the same order every time. */
    private List<Object[]> keyBoxes() {
        List<Object[]> out = new ArrayList<Object[]>();
        float u = kbU(), x0k = kbX(), y0k = kbY(), pad = 1.6f;
        for (int r = 0; r < KB.length; r++) {
            float x = x0k, y = y0k + r * u + (r > 0 ? u * 0.3f : 0f);
            for (Object[] k : KB[r]) {
                float w = ((Float) k[2]).floatValue() * u;
                int code = ((Integer) k[1]).intValue();
                if (code != 0) out.add(new Object[]{x + pad / 2f, y + pad / 2f, w - pad, u - pad, code, k[0]});
                x += w;
            }
        }
        for (Object[] k : NAVKEYS) {
            int col = ((Integer) k[2]).intValue(), row = ((Integer) k[3]).intValue();
            float x = x0k + 15.5f * u + col * u, y = y0k + row * u + u * 0.3f;
            out.add(new Object[]{x + 0.8f, y + 0.8f, u - 1.6f, u - 1.6f, k[1], k[0]});
        }
        float my = y0k + 6 * u + u * 0.3f + 8, mw = (18.5f * u - 4 * 4f) / 5f;
        for (int i = 0; i < 5; i++) {
            out.add(new Object[]{x0k + i * (mw + 4f), my, mw, u * 0.8f, -100 + i, MOUSE_NAMES[i]});
        }
        return out;
    }

    private int keyColor(List<Use> l) {
        if (l.isEmpty()) return Theme.CARD;
        int act = activeCount(l);
        if (act >= 2) return RED;
        boolean ours = false, theirs = false;
        for (Use u : l) { if (!u.active) continue; if (u.ours) ours = true; else theirs = true; }
        if (ours) return TEAL;
        if (theirs) return Ui.ACCENT;
        return Theme.FIELD_HOT;            // only used by an OpenClient mod that is off
    }

    private void drawKeybinds() {
        List<Object[]> boxes = keyBoxes();
        int hoverCode = Integer.MIN_VALUE;
        for (Object[] b : boxes) {
            float x = (Float) b[0], y = (Float) b[1], w = (Float) b[2], h = (Float) b[3];
            int code = (Integer) b[4];
            List<Use> l = usesOf(code);
            boolean hv = hot(x, y, w, h), selK = kbSel == code;
            if (hv) hoverCode = code;
            int fill = keyColor(l);
            Ui.round(x, y + 1, w, h, 4, Theme.dark ? 0x40000000 : 0x18000000);
            Ui.round(x, y, w, h, 4, fill);
            if (hv || selK) Ui.round(x, y, w, h, 4, selK ? 0x40FFFFFF : 0x22FFFFFF);
            if (selK) Ui.outline(Math.round(x), Math.round(y), Math.round(w), Math.round(h), Theme.TITLE);
            boolean light = fill == Theme.CARD || fill == Theme.FIELD_HOT;
            int tc = light ? Theme.TEXT : 0xFFFFFFFF;
            String lab = layoutLabel((Integer) b[4], (String) b[5]);
            F f = f7;
            f.midCenter(f.fit(lab, w - 3), x + w / 2f, y, h, tc);
            if (!l.isEmpty() && activeCount(l) == 0) Ui.round(x + w - 5, y + 3, 3, 3, 1.5f, TEAL);   // used by a mod that is off
        }
        // legend
        float u = kbU(), ly = kbY() + 7 * u + u * 0.3f + 6;
        String[] ln = {"Free", "Minecraft", "OpenClient", "Used twice"};
        int[] lc = {Theme.CARD, Ui.ACCENT, TEAL, RED};
        float lx = cx();
        for (int i = 0; i < ln.length; i++) {
            Ui.round(lx, ly + 2, 10, 10, 3, lc[i]);
            if (i == 0) Ui.outline(Math.round(lx), Math.round(ly + 2), 10, 10, Theme.LINE);
            f6.mid(ln[i], lx + 15, ly, 14, Theme.TEXT);
            lx += 15 + f6.w(ln[i]) + 16;
        }
        float[] cb = controlsBtn();
        button("Change Minecraft keys", cb[0], cb[1], cb[2], cb[3], hot(cb[0], cb[1], cb[2], cb[3]), false);
        float[] lb = layoutBtn();
        button("Layout: " + LAYOUTS[kbLayout()], lb[0], lb[1], lb[2], lb[3], hot(lb[0], lb[1], lb[2], lb[3]), false);
        if (hot(lb[0], lb[1], lb[2], lb[3])) tip = "Click to match the letters on your keyboard";

        // details: the key you point at (or clicked)
        int show = hoverCode != Integer.MIN_VALUE ? hoverCode : kbSel;
        float dy = ly + 20, dh = gridBottom() - dy;
        Ui.round(cx(), dy, cw(), dh, 8, Theme.CARD);
        if (show == Integer.MIN_VALUE) {
            f7.mid("Point at a key to see what uses it. Click a key to keep it shown.", cx() + 10, dy, Math.min(24, dh), Theme.MUTED);
            return;
        }
        List<Use> l = usesOf(show);
        String kn = show < 0 ? MOUSE_NAMES[Math.max(0, Math.min(4, show + 100))] : Keys.name(show);
        f8.draw(kn, cx() + 10, dy + 7, Theme.TITLE, false);
        float sx = cx() + 18 + f8.w(kn);
        if (l.isEmpty()) {
            f7.draw("Free! Nothing uses this key, so you can bind it to anything.", sx, dy + 7, GOOD, false);
            return;
        }
        int act = activeCount(l);
        f7.draw(act >= 2 ? "Used " + act + " times: these will both fire when you press it." : "In use:", sx, dy + 7, act >= 2 ? RED : Theme.MUTED, false);
        float ry = dy + 24;
        for (Use us : l) {
            if (ry > dy + dh - 10) break;
            Ui.round(cx() + 10, ry + 3, 5, 5, 2.5f, !us.active ? Theme.FIELD_HOT : us.ours ? TEAL : Ui.ACCENT);
            String t = us.name + (us.ours ? "   [OpenClient" + (us.active ? "" : ", mod is off") + "]" : "   [Minecraft]");
            boolean link = us.mod != null && hot(cx() + 8, ry, cw() - 16, 12);
            f6.draw(f6.fit(t, cw() - 30), cx() + 20, ry + 1, link ? Ui.accentText() : Theme.TEXT, false);
            if (link) tip = "Click to open " + us.mod.name;
            ry += 12;
        }
    }

    // ---- keyboard layouts: Minecraft reads keys by where they are on the keyboard, so only the letters printed on them change
    private static final String[] LAYOUTS = {"QWERTY", "AZERTY", "QWERTZ"};

    private static int kbLayout() {
        int l = (int) Settings.getFloat("ui.kblayout", 0f);
        return l < 0 || l >= LAYOUTS.length ? 0 : l;
    }

    private static String layoutLabel(int code, String lab) {
        int l = kbLayout();
        if (l == 1) {                                                    // French AZERTY
            switch (code) {
                case Keyboard.KEY_Q: return "A";
                case Keyboard.KEY_A: return "Q";
                case Keyboard.KEY_W: return "Z";
                case Keyboard.KEY_Z: return "W";
                case Keyboard.KEY_SEMICOLON: return "M";
                case Keyboard.KEY_M: return ",";
                case Keyboard.KEY_COMMA: return ";";
                case Keyboard.KEY_PERIOD: return ":";
                case Keyboard.KEY_SLASH: return "!";
                case Keyboard.KEY_1: return "&";
                case Keyboard.KEY_2: return "\u00e9";
                case Keyboard.KEY_3: return "\"";
                case Keyboard.KEY_4: return "'";
                case Keyboard.KEY_5: return "(";
                case Keyboard.KEY_6: return "-";
                case Keyboard.KEY_7: return "\u00e8";
                case Keyboard.KEY_8: return "_";
                case Keyboard.KEY_9: return "\u00e7";
                case Keyboard.KEY_0: return "\u00e0";
                default: return lab;
            }
        }
        if (l == 2) {                                                    // German QWERTZ
            if (code == Keyboard.KEY_Y) return "Z";
            if (code == Keyboard.KEY_Z) return "Y";
        }
        return lab;
    }

    private float[] layoutBtn() {
        float[] cb = controlsBtn();
        return new float[]{cb[0] - 116, cb[1], 110, cb[3]};
    }

    private float[] controlsBtn() {
        float u = kbU(), ly = kbY() + 7 * u + u * 0.3f + 6;
        return new float[]{cr() - 150, ly - 2, 150, 18};
    }

    private void clickKeybinds(float vx, float vy, int btn) {
        if (btn != 0) return;
        float[] cb = controlsBtn();
        if (in(vx, vy, cb[0], cb[1], cb[2], cb[3])) { G.openMcScreen(2, this); return; }
        float[] lb = layoutBtn();
        if (in(vx, vy, lb[0], lb[1], lb[2], lb[3])) { Settings.set("ui.kblayout", (kbLayout() + 1) % LAYOUTS.length); return; }
        for (Object[] b : keyBoxes()) {
            if (in(vx, vy, (Float) b[0], (Float) b[1], (Float) b[2], (Float) b[3])) {
                int code = (Integer) b[4];
                kbSel = kbSel == code ? Integer.MIN_VALUE : code;
                return;
            }
        }
        // a line in the details box: open that mod
        if (kbSel != Integer.MIN_VALUE) {
            float u = kbU(), dy = kbY() + 7 * u + u * 0.3f + 6 + 20, ry = dy + 24;
            for (Use us : usesOf(kbSel)) {
                if (us.mod != null && in(vx, vy, cx() + 8, ry, cw() - 16, 12)) { go(pageOf(us.mod), us.mod); return; }
                ry += 12;
            }
        }
    }

    // ---------------------------------------------------------------- Themes
    private static final int[] ACCENTS = {0x3D5AFE, 0x0EA5E9, 0x6366F1, 0x8B5CF6, 0xEC4899, 0xEF4444, 0xF97316, 0x22C55E, 0x14B8A6};
    private static final String[] ACCENT_NAMES = {"Blue", "Sky", "Indigo", "Purple", "Pink", "Red", "Orange", "Green", "Teal"};

    private float[] modeCard(int i) { float w = (cw() - 20) / 3f; return new float[]{cx() + i * (w + 10), y0 + 66, w, 78}; }
    private float[] swatch(int i) { return new float[]{cx() + i * 27, y0 + 174, 20, 20}; }
    private float hueX() { return cx() + ACCENTS.length * 27 + 12; }
    private float hueY() { return y0 + 179; }
    private float hueW() { return cr() - hueX() - 4; }
    private float[] bgCard(int i) { float w = (cw() - 20) / 3f; return new float[]{cx() + i * (w + 10), y0 + 226, w, 58}; }

    /** The mod menu's own picture / GIF (null = none, or still loading). */
    private static ResourceLocation menuPicture() {
        Module m = Registry.menuPic;
        if (m == null || !m.isOn() || m.getS("file").trim().isEmpty()) return null;
        try { return CustomBg.tex(CustomBg.MODMENU, m); } catch (Throwable t) { return null; }
    }
    private float[] sizeMinus() { return new float[]{cr() - 110, y0 + 312, 22, 20}; }
    private float[] sizePlus() { return new float[]{cr() - 22, y0 + 312, 22, 20}; }
    private float[] resetLook() { return new float[]{cx(), y0 + 350, 170, 22}; }

    private void drawThemes() {
        sectionTitle("LOOK", cx(), y0 + 52);
        for (int i = 0; i < 3; i++) {
            float[] c = modeCard(i);
            boolean act = i == Theme.mode(), hv = hot(c[0], c[1], c[2], c[3]);
            if (Theme.glass) {
                Ui.round(c[0], c[1], c[2], c[3], 9, act ? 0x55FFFFFF : hv ? Theme.CARD_HOT : Theme.CARD);
                Glass.stroke(c[0], c[1], c[2], c[3], 9, act ? 1.4f : 0.6f);
            } else {
                Ui.round(c[0] - 1.5f, c[1] - 1.5f, c[2] + 3, c[3] + 3, 10, act ? Ui.ACCENT : (hv ? Theme.alpha(Ui.ACCENT, 0x60) : Theme.LINE));
                Ui.round(c[0], c[1], c[2], c[3], 9, Theme.CARD);
            }
            float px = c[0] + 8, py = c[1] + 8, pw = 74, ph = c[3] - 16;
            SkyPic.stylePicture(i, px, py, pw, ph);
            f10.draw(i == 0 ? "Light" : i == 1 ? "Dark" : "Glass", px + pw + 12, c[1] + 14, Theme.TITLE, false);
            f6.draw(i == 0 ? "White and blue" : i == 1 ? "Navy and blue" : "Polyglass", px + pw + 12, c[1] + 34, Theme.MUTED, false);
            if (act) {
                Ui.round(px + pw + 12, c[1] + 50, 56, 16, 8, Ui.ACCENT);
                f6.midCenter(i == 2 ? "Settings" : "In use", px + pw + 40, c[1] + 50, 16, 0xFFFFFFFF);
                if (i == 2 && hv) tip = "Click for the font, blur, tint and corners";
            }
        }

        sectionTitle("ACCENT COLOR", cx(), y0 + 158);
        for (int i = 0; i < ACCENTS.length; i++) {
            float[] s = swatch(i);
            float h = hueOf(ACCENTS[i]);
            boolean act = Math.abs(h - Ui.hue()) < 0.004f;
            boolean hv = hot(s[0], s[1], s[2], s[3]);
            Ui.round(s[0] - 2, s[1] - 2, s[2] + 4, s[3] + 4, 7, act ? Theme.TITLE : (hv ? Theme.LINE : 0x00000000));
            Ui.round(s[0], s[1], s[2], s[3], 5, 0xFF000000 | ACCENTS[i]);
            if (hv) tip = ACCENT_NAMES[i];
        }
        float hx = hueX(), hy2 = hueY(), hw = hueW();
        int segs = 28;
        for (int i = 0; i < segs; i++) Ui.gradH(hx + hw * i / segs, hy2, hw / segs + 0.6f, 10, hueRgb(i / (float) segs), hueRgb((i + 1) / (float) segs));
        float kx = hx + hw * Ui.hue();
        Ui.round(kx - 5, hy2 - 3, 10, 16, 5, 0xFFFFFFFF);
        Ui.round(kx - 3.5f, hy2 - 1.5f, 7, 13, 3.5f, Ui.ACCENT);
        if (hot(hx - 6, hy2 - 4, hw + 12, 18)) tip = "Slide for any color";

        sectionTitle("BACKGROUNDS", cx(), y0 + 210);
        Module[] mods = {Registry.menuSky, Registry.gameSky};
        String[] names = {"Title screen", "Game sky"};
        String[] subs = {"Main menu", "In the game"};
        for (int i = 0; i < 2; i++) {
            float[] c = bgCard(i);
            Module m = mods[i];
            boolean hv = hot(c[0], c[1], c[2], c[3]);
            Ui.round(c[0], c[1], c[2], c[3], 9, hv ? Theme.CARD_HOT : Theme.CARD);
            float gx = c[0] + 8, gy = c[1] + 8, gw = 56, gh = c[3] - 16;                // a real little picture of it
            float[] d = {gx, gy, gw, gh};
            try {
                if (i == 1) SkyPic.gamePreview(mc, m, d, true);
                else if (!m.isOn() || !SkyShader.draw(mc, 960, 540, d) && !SkyPic.still(m.getI("theme"), d)) Ui.gradH(gx, gy, gw, gh, 0x2D5BFF, 0xD9E4FF);
            } catch (Throwable t) { Knives.logOnce("little sky picture", t); }
            GlStateManager.enableBlend();
            Ui.outline(Math.round(gx), Math.round(gy), Math.round(gw), Math.round(gh), Theme.LINE);
            f8.draw(names[i], gx + gw + 10, c[1] + 9, Theme.TITLE, false);
            f6.draw(f6.fit(subs[i], c[2] - gw - 40), gx + gw + 10, c[1] + 23, Theme.MUTED, false);
            String own = m.getS("file").trim(), st = !m.isOn() ? "Off (normal)" : m.getI("theme") == 2 && !own.isEmpty() ? new java.io.File(own).getName() : m.opt("theme").choices[m.getI("theme")];
            f6.draw(f6.fit(st, c[2] - gw - 40), gx + gw + 10, c[1] + 37, Ui.accentText(), false);
            Icons.draw(Icons.named("forward"), Math.round(c[0] + c[2] - 18), Math.round(c[1] + c[3] / 2f - 5), 10, Theme.MUTED);
        }
        {   // third card: the mod menu's own picture
            float[] c = bgCard(2);
            Module m = Registry.menuPic;
            boolean hv = hot(c[0], c[1], c[2], c[3]);
            Ui.round(c[0], c[1], c[2], c[3], 9, hv ? Theme.CARD_HOT : Theme.CARD);
            float gx = c[0] + 8, gy = c[1] + 8, gw = 56, gh = c[3] - 16;
            ResourceLocation pic = menuPicture();
            if (pic != null) CustomBg.drawRounded(pic, gx, gy, gw, gh, 0);
            else Ui.round(gx, gy, gw, gh, 0, Theme.dark ? 0xFF121621 : 0xFFEEF2FB);
            Ui.outline(Math.round(gx), Math.round(gy), Math.round(gw), Math.round(gh), Theme.LINE);
            f8.draw("Mod menu", gx + gw + 10, c[1] + 9, Theme.TITLE, false);
            f6.draw(f6.fit("Your own picture", c[2] - gw - 40), gx + gw + 10, c[1] + 23, Theme.MUTED, false);
            String file = m.getS("file").trim();
            String st = file.isEmpty() ? "None (normal)" : new java.io.File(file).getName();
            f6.draw(f6.fit(st, c[2] - gw - 40), gx + gw + 10, c[1] + 37, Ui.accentText(), false);
            Icons.draw(Icons.named("forward"), Math.round(c[0] + c[2] - 18), Math.round(c[1] + c[3] / 2f - 5), 10, Theme.MUTED);
        }

        sectionTitle("MENU SIZE", cx(), y0 + 298);
        f7.mid("How big this menu is on your screen", cx(), y0 + 312, 20, Theme.TEXT);
        float[] mn = sizeMinus(), pl = sizePlus();
        button("-", mn[0], mn[1], mn[2], mn[3], hot(mn[0], mn[1], mn[2], mn[3]), false);
        button("+", pl[0], pl[1], pl[2], pl[3], hot(pl[0], pl[1], pl[2], pl[3]), false);
        int pct = Math.round(Settings.getFloat("menu.size", 1f) * 100f);
        f7.midCenter(pct + "%", (mn[0] + mn[2] + pl[0]) / 2f, mn[1], mn[3], Theme.TEXT);
        float[] rl = resetLook();
        button("Back to the normal look", rl[0], rl[1], rl[2], rl[3], hot(rl[0], rl[1], rl[2], rl[3]), false);
    }

    private static float hueOf(int rgb) {
        return Color.RGBtoHSB((rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255, null)[0];
    }

    private static int hueRgb(float h) {
        return Color.HSBtoRGB(h, 0.76f, 0.99f) & 0xFFFFFF;
    }

    private void setHueFrom(float vx) {
        float t = Math.max(0f, Math.min(1f, (vx - hueX()) / hueW()));
        Ui.setHue(t);
        Settings.set("ui.hue", t);
    }

    private void clickThemes(float vx, float vy, int btn) {
        if (btn != 0) return;
        for (int i = 0; i < 3; i++) {
            float[] c = modeCard(i);
            if (in(vx, vy, c[0], c[1], c[2], c[3])) {
                if (i == 2 && Theme.glass) { go(P_THEMES, Registry.polyglass); return; }
                Theme.mode(i);
                layout();
                return;
            }
        }
        for (int i = 0; i < ACCENTS.length; i++) {
            float[] s = swatch(i);
            if (in(vx, vy, s[0] - 2, s[1] - 2, s[2] + 4, s[3] + 4)) {
                float h = hueOf(ACCENTS[i]);
                Ui.setHue(h);
                Settings.set("ui.hue", h);
                return;
            }
        }
        if (in(vx, vy, hueX() - 6, hueY() - 4, hueW() + 12, 18)) { dragMode = 4; setHueFrom(vx); return; }
        Module[] mods = {Registry.menuSky, Registry.gameSky, Registry.menuPic};
        for (int i = 0; i < 3; i++) {
            float[] c = bgCard(i);
            if (in(vx, vy, c[0], c[1], c[2], c[3])) { go(P_THEMES, mods[i]); return; }
        }
        float[] mn = sizeMinus(), pl = sizePlus(), rl = resetLook();
        if (in(vx, vy, mn[0], mn[1], mn[2], mn[3]) || in(vx, vy, pl[0], pl[1], pl[2], pl[3])) {
            float s = Settings.getFloat("menu.size", 1f) + (in(vx, vy, mn[0], mn[1], mn[2], mn[3]) ? -0.1f : 0.1f);
            s = Math.max(0.6f, Math.min(1.6f, Math.round(s * 10f) / 10f));
            Settings.set("menu.size", s);
            layout();
            return;
        }
        if (in(vx, vy, rl[0], rl[1], rl[2], rl[3])) {
            Theme.set(false);
            Ui.setHue(Ui.DEFAULT_HUE);
            Settings.set("ui.hue", Ui.DEFAULT_HUE);
            Registry.skyPreset(Registry.menuSky, 3, 0x2D5BFF, 0x86A8FF, 0xF3F7FF);
            Registry.skyPreset(Registry.gameSky, 3, 0x040A22, 0x12307F, 0x3F6BFF);
            OpenMainMenu.resetColors();
            Settings.set("menupic.file", "");
        }
    }

    // ---------------------------------------------------------------- Preferences
    private static final String[] PREF_NAMES = {"Minecraft Settings", "Open OpenClient Folder", "Emote Wheel", "FPS Boost", "Background FPS Limit",
            "Memory Saver", "Raw Input Mouse", "Discord Overlay", "Hotbar Scrolling", "Privacy", "Sodium", "Auto Save Modules"};
    private static final String[] PREF_DESC = {"Video, sound, controls and more.", "Capes, skins, profiles, settings.",
            "Pick the emotes on your wheel.", "Everything for more FPS.", "Low FPS when tabbed out.",
            "Cleans unused memory.", "Mouse straight from hardware.", "Set up the voice overlay.",
            "Mouse wheel skips some slots.", "No server, no tracking.", "", "Saves every change right away."};
    private static final String[] PREF_ICON = {"list", "layers", "stickman", "gauge", "gauge", "chip", "mouse", "chat", "gear", "shield", "bolt", "doc"};

    private static Module prefMod(int i) {
        switch (i) {
            case 3: return Registry.gFps;
            case 4: return Registry.unfocusedFps;
            case 5: return Registry.memSaver;
            case 6: return Registry.rawInput;
            case 8: return Registry.hotbarLock;
            case 11: return Registry.autoSave;
            default: return null;
        }
    }

    private float prefW() { return (cw() - 8) / 2f; }
    private float prefX(int i) { return cx() + (i % 2) * (prefW() + 8); }
    private float prefY(int i) { return y0 + 52 + (i / 2) * 52; }

    private void drawPrefs() {
        for (int i = 0; i < PREF_NAMES.length; i++) {
            float x = prefX(i), y = prefY(i), w = prefW();
            boolean hv = hot(x, y, w, 46);
            Ui.round(x, y, w, 46, 9, hv ? Theme.CARD_HOT : Theme.CARD);
            Ui.round(x + 9, y + 10, 26, 26, 6, Theme.FIELD);
            Icons.draw(Icons.named(PREF_ICON[i]), Math.round(x + 15), Math.round(y + 16), 14, Theme.ICON);
            f8.draw(PREF_NAMES[i], x + 44, y + 11, Theme.TITLE, false);
            String desc = PREF_DESC[i];
            if (i == 10) desc = FpsBoost.sodium() ? "Installed. Click for FPS Boost." : "Not installed. Click to get it.";
            f6.draw(f6.fit(desc, w - 96), x + 44, y + 25, i == 10 && !FpsBoost.sodium() ? WARN : Theme.MUTED, false);
            Module mm = prefMod(i);
            if (mm != null && mm.opener == null) {
                Ui.pill(x + w - 42, y + 15, 30, 16, mm.isOn());
                if (hv && mxv > x + w - 46) tip = mm.isOn() ? "Click to turn off" : "Click to turn on";
                else if (hv && i == 11) tip = "Saves your mods the moment you change them, so a crash or restart never loses them";
            } else {
                Icons.draw(Icons.named("forward"), Math.round(x + w - 22), Math.round(y + 18), 10, Theme.MUTED);
            }
        }
    }

    private void clickPrefs(float vx, float vy, int btn) {
        if (btn != 0) return;
        for (int i = 0; i < PREF_NAMES.length; i++) {
            float x = prefX(i), y = prefY(i), w = prefW();
            if (!in(vx, vy, x, y, w, 46)) continue;
            Module mm = prefMod(i);
            if (mm != null) {
                if (mm.opener != null) mm.opener.run();
                else if (vx > x + w - 46) mm.setOn(!mm.isOn());
                else go(P_PREFS, mm);
            } else if (i == 0) go(P_MCSET, null);
            else if (i == 1) {
                try {
                    java.io.File d = new java.io.File(mc.mcDataDir, "openclient");
                    d.mkdirs();
                    com.openclient.compat.GuiScreen.openFile(d);
                } catch (Throwable t) { tip = "Could not open the folder."; }
            } else if (i == 2) { go(P_WHEEL, null); Emotes.reloadUser(); }
            else if (i == 7) mc.displayGuiScreen(new DiscordSetupScreen(this));
            else if (i == 9) go(P_CREDITS, null);
            else if (i == 10) {
                if (FpsBoost.sodium()) go(P_PREFS, Registry.gFps);
                else FpsBoost.openSodiumPage();
            }
            return;
        }
    }

    // ---------------------------------------------------------------- Minecraft settings
    private static final String[] MC_NAMES = {"Video Settings", "Sound", "Controls (keybinds)", "Chat", "Resource Packs", "Language", "All Options"};
    private static final String[] MC_DESC = {"Graphics, FPS, render distance", "Volume sliders", "Change keys and mouse buttons", "Chat size and colors",
            "Texture packs", "Game language", "The full Minecraft options"};

    private void drawMc() {
        for (int i = 0; i < MC_NAMES.length; i++) {
            float x = prefX(i), y = prefY(i), w = prefW();
            boolean hv = hot(x, y, w, 46);
            Ui.round(x, y, w, 46, 9, hv ? Theme.CARD_HOT : Theme.CARD);
            f8.draw(MC_NAMES[i], x + 14, y + 11, Theme.TITLE, false);
            f6.draw(f6.fit(MC_DESC[i], w - 50), x + 14, y + 25, Theme.MUTED, false);
            Icons.draw(Icons.named("forward"), Math.round(x + w - 22), Math.round(y + 18), 10, Theme.MUTED);
        }
    }

    private void clickMc(float vx, float vy, int btn) {
        if (btn != 0) return;
        for (int i = 0; i < MC_NAMES.length; i++) {
            if (!in(vx, vy, prefX(i), prefY(i), prefW(), 46)) continue;
            G.openMcScreen(i, this);
            return;
        }
    }

    // ---------------------------------------------------------------- Emote wheel editor
    private int wWheel = 0, wPick = -1, wScroll = 0;
    private long wPickT0 = 0L;
    private float wLastMx = -1, wLastMy = -1;

    private float[] wheelGeom() { return new float[]{cx() + cw() / 2f, y0 + PH / 2f + 20f, 44f, 120f}; }

    private int wheelSliceAt(float vx, float vy) {
        float[] g = wheelGeom();
        float dx = vx - g[0], dy = vy - g[1];
        double d = Math.sqrt(dx * dx + dy * dy);
        if (d < g[2] || d > g[3]) return -1;
        double a = Math.toDegrees(Math.atan2(dy, dx)) + 90.0;
        int n = Emotes.SLOTS;
        a = (a + 360.0 + 180.0 / n) % 360.0;
        return (int) (a / (360.0 / n)) % n;
    }

    private float[] wListBox() { return new float[]{cx() + 20, y0 + 82, cw() - 40, PH - 124}; }

    private void drawWheelTab() {
        for (int i = 0; i < Emotes.WHEELS; i++) {
            float bx = cx() + i * 74, by = y0 + 50;
            boolean on = i == wWheel;
            Ui.round(bx, by, 68, 20, 6, on ? Ui.ACCENT : (hot(bx, by, 68, 20) ? Theme.FIELD_HOT : Theme.FIELD));
            f7.midCenter("Wheel " + (i + 1), bx + 34, by, 20, on ? 0xFFFFFFFF : Theme.TEXT);
        }
        float[] g = wheelGeom();
        int n = Emotes.SLOTS;
        float step = 360f / n;
        int hv = wPick < 0 ? wheelSliceAt(mxv, myv) : -1;
        Ui.round(g[0] - g[3] - 5, g[1] - g[3] - 5, (g[3] + 5) * 2, (g[3] + 5) * 2, g[3] + 5, Theme.alpha(Theme.LINE, 0xA0));
        for (int i = 0; i < n; i++) {
            float mid = -90f + i * step;
            String id = Emotes.slotId(wWheel, i);
            boolean sel2 = wPick == i;
            Ui.wedge(g[0], g[1], g[2], g[3], mid - step / 2f + 1f, mid + step / 2f - 1f, sel2 ? Ui.ACCENT : (i == hv ? Ui.accentA(0xB0) : Theme.CARD));
            double ang = Math.toRadians(mid);
            float lr = (g[2] + g[3]) / 2f;
            String title = id.length() > 0 ? Emotes.titleOfId(id) : "Empty";
            boolean white = sel2 || i == hv;
            f6.midCenter(f6.fit(title, 92), g[0] + (float) Math.cos(ang) * lr, g[1] + (float) Math.sin(ang) * lr - 4, 8,
                    white ? 0xFFFFFFFF : (id.length() > 0 ? Theme.TEXT : Theme.MUTED));
        }
        Ui.round(g[0] - g[2] + 3, g[1] - g[2] + 3, (g[2] - 3) * 2, (g[2] - 3) * 2, g[2] - 3, Theme.FIELD);
        f6.midCenter("5 emotes", g[0], g[1] - 10, 8, Theme.MUTED);
        f6.midCenter("per wheel", g[0], g[1] + 2, 8, Theme.MUTED);
        if (wPick < 0) {
            f6.center("Click a slice to choose which emote goes there.", cx() + cw() / 2f, y0 + PH - 24, Theme.MUTED);
            return;
        }
        if (mxv != wLastMx || myv != wLastMy) { wLastMx = mxv; wLastMy = myv; wPickT0 = System.currentTimeMillis(); }
        long left = 5000L - (System.currentTimeMillis() - wPickT0);
        if (left <= 0) { wPick = -1; return; }
        float[] b = wListBox();
        Ui.round(b[0] - 4, b[1] - 24, b[2] + 8, b[3] + 28, 9, Theme.LINE);
        Ui.round(b[0] - 3, b[1] - 23, b[2] + 6, b[3] + 26, 8, Theme.dark ? 0xFF171C2A : 0xFFFFFFFF);
        f7.draw(f7.fit("Pick an emote for slot " + (wPick + 1) + "  (Esc cancels, closes in " + ((left + 999L) / 1000L) + "s)", b[2]), b[0] + 4, b[1] - 17, Theme.TITLE, false);
        int rows = (int) (b[3] / 16f);
        int total = Emotes.count() + 1;
        wScroll = Math.max(0, Math.min(Math.max(0, total - rows), wScroll));
        for (int r = 0; r < rows && wScroll + r < total; r++) {
            int idx = wScroll + r;
            float ry = b[1] + r * 16f;
            boolean hv2 = hot(b[0], ry, b[2], 15);
            if (hv2) Ui.round(b[0], ry, b[2], 15, 5, Ui.accentA(0x50));
            String label = idx == 0 ? "(empty slot)" : Emotes.titleAt(idx - 1);
            f7.mid(label, b[0] + 8, ry, 15, idx == 0 ? Theme.MUTED : Theme.TEXT);
        }
    }

    private void clickWheelTab(float vx, float vy, int btn) {
        if (btn != 0) return;
        if (wPick >= 0) {
            float[] b = wListBox();
            int rows = (int) (b[3] / 16f);
            if (in(vx, vy, b[0], b[1], b[2], rows * 16f)) {
                int idx = wScroll + (int) ((vy - b[1]) / 16f);
                if (idx >= 0 && idx < Emotes.count() + 1) {
                    Emotes.setSlot(wWheel, wPick, idx == 0 ? "" : Emotes.idAt(idx - 1));
                    wPick = -1;
                }
            } else {
                wPick = -1;
            }
            return;
        }
        for (int i = 0; i < Emotes.WHEELS; i++) {
            if (in(vx, vy, cx() + i * 74, y0 + 50, 68, 20)) { wWheel = i; return; }
        }
        int s = wheelSliceAt(vx, vy);
        if (s >= 0) { wPick = s; wScroll = 0; wPickT0 = System.currentTimeMillis(); wLastMx = vx; wLastMy = vy; Emotes.reloadUser(); }
    }

    // ---------------------------------------------------------------- Changelog + Credits
    private static final String[][] CHANGELOG = {
            {"h", "OpenClient " + OpenClient.VERSION + " for Minecraft " + OpenClient.MC},
            {"h", "New in 3.9"},
            {"b", "Smooth Score: the FPS Benchmark is now a smoothness test. It shows your average FPS, 1% and 0.1% lows, longest freeze and slow frames, gives one score from 0 to 100, and saves a picture you can share (no name, no server)."},
            {"b", "Auto-Tune: one button (in FPS or Smooth Score) tries the video settings this Minecraft has (there is no OptiFine here), measures each one twice and keeps only the ones that make it smoother. With Sodium it skips the settings Sodium does its own way. Your old settings are saved first and Undo Auto-Tune puts them back exactly. It never changes your render distance or how fights look unless you say so."},
            {"b", "No-Freeze Mode: the game cleans up memory while you play instead of stopping, so there are fewer freezes. You turn it on in the OpenClient Launcher, under Settings. Off until you do."},
            {"b", "Memory Saver never freezes your game anymore: it could stop the game for about half a second when you opened a menu. It now waits until you left the world."},
            {"b", "Tidier menus: long option names are no longer cut off, previews stay inside their box while you scroll, and the Emote Wheel, Edit HUD, Crosshair editor and hand preview fit on the screen with a big GUI size."},
            {"b", "Chat text can really be bigger than 100% now (Chat Settings), and the old title screen and Discord setup fit in a small window."},
            {"b", "Name Menu stats card: a new look, and it is yours to change: colors, size, corners, see-through, where it opens, and which stats and buttons it shows. It is in Chat Settings now, with a live preview."},
            {"h", "New in 3.8"},
            {"b", "Name Menu: right-click somebody's name in chat to see their Bed Wars stats, message them, invite them to your party, add them as a friend or copy their name."},
            {"h", "New in 3.7"},
            {"b", "Quick Play: press N on Hypixel, click a game and you are in. Number keys 1 to 5 pick a Bed Wars mode, Enter plays your last game again."},
            {"b", "Auto Profile: a different profile for every game. It switches by itself, and your normal setup is always kept."},
            {"b", "Balenci emote: the spinning hop dance from TikTok. Press B to pick it."},
            {"b", "Screenshot Editor: open a screenshot in the gallery and press Edit: crop, draw, arrows, text and blur. Your original stays."},
            {"b", "Party List: shows who is in your Hypixel party, who leads it and who is offline."},
            {"b", "Name Alert: a ding when somebody says your name in chat, and your name lights up."},
            {"b", "FPS Saver: turns effects down, then hides your cosmetics, when your FPS drops. They come back by themselves."},
            {"b", "Pack Switcher: swap texture packs with one key."},
            {"b", "Undo in HUD Layout: Ctrl + Z takes back what you moved, resized or removed. Ctrl + Y does it again."},
            {"b", "Drop Protection: now protects every sword, not only enchanted ones."},
            {"h", "New in 3.6"},
            {"b", "7 new Kill Effects: Dust Snap, Ghost Train, Shadow Clones, Giant Hand, Arcade K.O., Time Stop and Dragon Bite. That makes 23."},
            {"b", "9 more effects: Hit (Comic, Slash, Hearts, Pixels), Win (Spotlight, Meteor Shower) and Spawn (Elevator, Summoning Circle, Paper Plane)."},
            {"b", "3 new auras and 4 new trails: Galaxy, Water Dragon and Money auras. Money, Water, Pixel and Footprints trails."},
            {"b", "New Bow and Pearl Trails: Shadow, Money and Dragon. New Block Trails: Ripple, Neon and Petals."},
            {"b", "Better name previews: Name Tags and Name and Rank show you with your own skin and your real name over your head, just like in the game."},
            {"b", "Removed: all Bed Break Effects and the old Glitch kill effect."},
            {"h", "New in 3.5"},
            {"b", "12 new small wings, made like real ones with bones and stretched skin: White Bat (3D), Crystal Bat, Cyber Bat, Sakura Bat, Galaxy, Lightning, Emerald, Gold King, Phoenix, Shadow, Ocean and Aurora. The old ones are still there."},
            {"b", "More previews: Kill, Hit and Win Effects, Custom Sword, Ghost Module, Headless and Name and Rank now show how they look right in their settings."},
            {"b", "Kill, Hit and Win Effects moved to the Cosmetics page, next to Spawn Effects and Kill Streaks."},
            {"b", "Wings never show in first person anymore, so nothing is in your way. You see them in F5 and in your inventory."},
            {"b", "Fixed: soft glows were missing in the previews and on the title screen character."},
            {"h", "New in 3.4.1"},
            {"b", "Fixed: your cape covered your wings when you walked. The wings are on top of the cape now, and the cape stays calm under them."},
            {"h", "New in 3.4"},
            {"b", "Small wings (new): 7 of them, one wing on each side and close to your back, so they do not cover your screen in F5: Small Angel, Small Raven, Little Dragon, Small Crystal, Small Cyber, Small Sakura and White Bat. The big ones are still there."},
            {"b", "Fixed: a crash if you left a game with the emote wheel still open."},
            {"h", "New in 3.3"},
            {"b", "Realms button in the top right corner of the Multiplayer screen too. Going back takes you to Multiplayer again."},
            {"b", "Rejoin: when you get kicked or lose the connection, one click puts you back in. Works for servers and Realms."},
            {"b", "Death Spot (new): shows how far away your stuff is after you die, with an arrow that points the way. For Realms and your own worlds."},
            {"b", "Copy My Coords (new): one key copies where you are, ready to paste to a friend."},
            {"b", "Waypoints: your death point no longer shows up in a different world."},
            {"h", "New in 3.2"},
            {"b", "Capes in the launcher: pick a cape in the OpenClient Launcher, your own pictures too. The capes your Minecraft account owns are there as well, and everyone sees those. They change when you press Play."},
            {"b", "Realms: a Realms button next to Multiplayer on the title screen."},
            {"b", "Real pictures of the styles: the first-time setup and the Themes page show what Classic, Dark and Polyglass really look like."},
            {"b", "Fixed: the game could crash when a menu touched the top edge of the window."},
            {"h", "New in 3.1"},
            {"b", "Real Skin Changer: type any Minecraft name or pick a skin from your PC, see it in 3D (drag to spin), and wear it for everyone. It changes your real Minecraft skin, so it stays after you close the game and everybody sees it."},
            {"b", "You can also pick your skin in the OpenClient Launcher. It changes when you press Play."},
            {"b", "Your old skin is saved in the list first, so you can always go back. Only me still changes it just on your screen."},
            {"b", "Update Checker: a small note on the title screen when a new OpenClient is out, with a button to the download page. It sends nothing about you, installs nothing by itself, and you can turn it off."},
            {"h", "New in the " + OpenClient.MC + " version"},
            {"b", "Every mod, sword, cosmetic and effect from the 1.21.11 version, made to work with the new Minecraft and its new Vulkan graphics."},
            {"b", "Skyblock tab: Health and Mana Bars, Item Prices (live from Hypixel), Slayer Timer and Dungeon Timer."},
            {"b", "Raw Input Mouse is always on here, because the new Minecraft always reads your mouse that way."},
            {"h", "OpenClient 3.0"},
            {"p", "The big visual update: custom swords, wings, hats, pets, auras, kill effects, spawn effects, skies, loading screens and a new menu look. Everything from the 1.8.9 version is here too, plus the DonutSMP tab. Free and open source."},
            {"h", "The client"},
            {"b", "White and blue look, with a Dark theme. Pick any accent color in Themes."},
            {"b", "Mod menu with a sidebar, categories, search and big mod cards. Back and forward buttons at the top."},
            {"b", "Other tab: every performance mod in one place, plus the title screen Server Button (change its text and server)."},
            {"b", "Minecraft's own font everywhere, sharp at every size."},
            {"b", "Keybinds: a keyboard that shows every key Minecraft and OpenClient use, and which keys are free."},
            {"b", "Profiles: save your setup, update it, share it as a File or a Code you paste in Discord, import a friend's, and make a Clean Profile with every mod turned off."},
            {"b", "Auto Save Modules: every change is saved right away, so a crash or restart never loses your setup."},
            {"b", "A blue and white title screen and loading screen."},
            {"b", "Game sky: a dark blue gradient with twinkling stars, or your own colors."},
            {"b", "No account, no key, no tracking and no server of its own. Nothing about you is collected."},
            {"h", "Mods"},
            {"b", "HUD: FPS, CPS, keystrokes, armor, potions, coords, combo, reach, target HUD, scoreboard editor and more."},
            {"b", "PvP: toggle sprint and sneak, zoom (scroll to zoom more), free look (your character stays still, only the camera moves), hit color, hitboxes, 1.7 animations."},
            {"b", "Hypixel: Bedwars stars, upgrades and traps, resources, height limit, Auto GG and more."},
            {"b", "Performance Boost: far-away mobs, holograms, name tags and items are skipped, and huge particle piles are trimmed."},
            {"b", "Chat: size (up to 150%), width, height and background with a live preview, timestamps in your own look and color, and repeated messages shown once with (x2)."},
            {"b", "HUD Borders: turn on and color the border of every HUD piece from one screen."},
            {"b", "Stats Overlay by team (new): in 2s, 3s and 4s everyone is grouped by team with your team on top and your name first. In 1s it starts with you, then the teams next to you."},
            {"b", "Stats Overlay: everyone in your Bedwars game with star, FKDR, WLR, finals and wins (your own Hypixel API key), plus tab list ping numbers. The people in your game always load first and fast: stars in a lobby can never use up your key, and people you met in the last 6 hours are remembered. It also shows everyone's health during the game, as 20 (HP) or 10 (hearts)."},
            {"b", "Discord: your status always shows OpenClient, plus a voice overlay with an easy setup screen."},
            {"b", "Cosmetics only you can see: capes, wings, skins, emotes and 3D models."},
            {"b", "Kill Sounds: a ding when you get a final kill (and, if you want, kills and beds). Pick Ding, Level up, or your own .ogg / .wav sound."},
            {"b", "Session Stats: your kills, finals, beds, wins, games and FKDR since you opened the game."},
            {"b", "Auto /who: types /who for you when a Hypixel game starts."},
            {"b", "Lobby stars: Bed Wars stars in the tab list in Hypixel lobbies (part of Stats Overlay)."},
            {"b", "Armor Status flashes red (and clinks once) when a piece is almost broken."},
            {"b", "Hotbar Numbers: shows the key you set for each hotbar slot (read from your Minecraft controls)."},
            {"b", "Low Fire: smaller, see-through fire on your screen when you burn, with a live preview."},
            {"b", "Item Position: move, turn and resize the item in your hand, with a live preview."},
            {"b", "Copy Chat: right-click a chat message to copy it (Shift copies the color codes too)."},
            {"b", "Screenshots: see, copy and delete your screenshots without leaving the game. Click the Screenshots card (or Screenshots in the sidebar); the gear in the top right has the settings."},
            {"b", "Photo Mode: F6 hides the HUD, hand and name tags; F7 takes a clean screenshot in one press."},
            {"b", "Animated title screens: Space and Ocean sunset, plus the calm Midnight sky."},
            {"b", "Pause Menu UI: a clean pause menu in four styles: Slant (a slanted anime style panel, buttons light up when you point at them), Showcase (your character in the middle with everything you wear, the game blurry behind), Side bar and Card. It has Back to game, quick buttons for Mods, Edit HUD, Cosmetics (in Slant and Showcase), Screenshots and Profiles, Options and Disconnect. Change its size, how dark the game gets, and turn each part on or off. Turn it off for Minecraft's own, or hold Shift while pressing Esc."},
            {"b", "Combo Sound: a sound for every hit in your combo, higher each time. Use your own .ogg / .wav if you like."},
            {"b", "W-Tap Trainer: shows if you reset your sprint between hits, and how many were good."},
            {"b", "Auto GG can also say gl (or any message) when a game starts."},
            {"b", "Simple F3: press F3 for a short, clean list (FPS, coordinates, facing, biome) instead of the wall of text."},
            {"h", "More new stuff"},
            {"b", "Duels Opponent, SkyWars Overlay and Bridge Goals for other Hypixel games (Duels and SkyWars use your own Hypixel key)."},
            {"b", "Chat Macros: keys for /rejoin, /l, /p warp, party chat, gl, or anything you type."},
            {"b", "Sound Mixer: separate volume for footsteps, hits, explosions, bows, blocks, eating and fire, with one-click quiet explosions."},
            {"b", "PvP Looks: smaller swords, blocks and tools in your hand, built in."},
            {"b", "High quality 2K / 4K screenshots (Photo Mode, F9) and Auto-Copy Screenshots to paste straight into Discord."},
            {"b", "Crosshair in F5, Skip Front View, a Mouse Trail box (move it in Edit HUD, background optional), and reach numbers colored by distance."},
            {"b", "FPS Benchmark, Borderless Window, AFK Status on Discord and a daily Bed Wars Quest Reminder."},
            {"b", "Colorblind Mode, Reduce Motion, keyboard layouts (AZERTY, QWERTZ) on the Keybinds page, and colors for your profiles."},
            {"b", "The animated title screens now use 4 times less graphics power."},
            {"b", "Hit Particles: hit sparks in clean white, or none at all."},
            {"b", "Respawn Beep: beeps 3, 2, 1 before you respawn in Bed Wars."},
            {"b", "Lobby Music (in Media Player): pauses your music when a Hypixel game starts and plays it again in the lobby."},
            {"b", "Game Sky has a new One color style: pick any sky color you like."},
            {"b", "Menu Background has a live preview of your title screen."},
            {"b", "Crash Reports: if the game crashed, the title screen lets you copy the crash report to paste in the OpenClient Discord. Nothing is ever sent by itself."},
            {"h", "A tidier mod menu"},
            {"b", "Mods that change the same thing are now one card, with a section and its own switch for each part. Your settings stay the same."},
            {"b", "Chat Settings, Game Sounds, Screenshots, Third Person (F5), Hand View, Hypixel Auto, Sky and World, Hits, Hide Popups, Toggle Sprint / Sneak, Name and Rank, Discord and Accessibility."},
            {"b", "PvP Looks and Low Fire have their own cards again (Hand View is now Item Position and Hand Switch)."},
            {"b", "New icons: Low Fire has a Minecraft-style fire icon and PvP Looks has a pixel sword icon."},
            {"b", "Title screen: the OPENCLIENT title is now above the buttons, and exactly as wide as they are."},
            {"b", "Menu Background: Night city is gone. Midnight (a calm dark blue night sky) takes its place."},
            {"b", "Block Counter (new HUD piece): how many blocks you have left, with the block's own picture (your texture pack's too). Count the block in your hand, only wool, or every block."},
            {"b", "Zoom: fixed zoom not working. It now works with or without Smooth zoom."},
            {"b", "Bed Break Sounds: you hear the bed sounds again in Bed Wars, for your bed (wither) and other beds (dragon roar), even with Minecraft's Hostile Creatures sound turned off."},
            {"b", "Combo Sound: no more combo sounds when you hit a teammate. Only enemies count."},
            {"b", "Tab list: ping numbers get their own space, so they never run into names and the list stays centered."},
            {"b", "Stats Overlay: it stays where you put it in Edit HUD, with Tab too. In the middle, it stays in the middle however wide it gets."},
            {"b", "Edit HUD: hold Alt to hide all guide lines and place things freely with no snapping."},
            {"b", "Server Button: the Play Hypixel button on the title screen is always there now."},
            {"b", "Auto /who: on by default, so overlays like Cubelify get the player list without you typing /who."},
            {"b", "Hypixel API key: one key for everything. Put it in Stats Overlay or Name Tags and the other one (plus the Duels and SkyWars overlays) uses it too."},
            {"b", "Emotes: brand new set of 15, made for OpenClient. Dab, Griddy, Floss, Money Spread (flicks bills off a stack), Breakdance, Take the L, Backflip, The Worm, Robot, Air Guitar, Laugh and Point, Bow, Clap, Sit and Muscle Flex (he suddenly gets huge). Elbows and knees really bend now, and your cape, wings and hat move with you. You see yourself from the front while you do one. You can keep walking while the emote wheel is open, pick if you see yourself from the front or the back, and move the camera around you with your mouse. Opening the emote wheel again does not stop the emote you are doing. Your cosmetics are hidden while an emote plays, and you can turn that off in the Emotes settings. The old emotes are gone."},
            {"b", "Custom Sword (new, Cosmetics): every sword you hold becomes a Butterfly or Bayonet knife. It pulls out when you switch to it, does a smooth 3-hit combo when you hit (slash, backhand, stab; it speeds up a little when you click faster but spam clicking never makes it go crazy), blocks with the blade flat across the screen like a Minecraft sword, with quick block-hit taps, and press V to inspect it: each knife plays its own inspect. Pick a blade color, size, speed and how low it sits (it sits low by default and the arm runs off the bottom corner, so you only see the hand and forearm), see your arm holding it, hold it in F5 too, and watch it all with the Preview button. Only you see it."},
            {"b", "Sakura Katana (Custom Sword): a detailed pink katana for every sword, held with both hands. Clicking plays a smooth combo (pick 3, 4 or 5 cuts) at a steady pace, so spam clicking never makes it messy, with a light trail behind the blade. Blocking shows a guard and block-hitting gives a short tap. V inspects it: your left hand slides along the blade with a streak of light. Only a picture: it never changes how or when you hit."},
            {"b", "Karambit (Custom Sword): a realistic steel karambit with a black grip for every sword, made in Blender. It spins into your hand when you pull it out. Clicking plays a combo (pick 3, 4 or 5 hits) that ends with a spin and a big slash, speeds up a little when you click faster, and loops back to hit 1. Blocking raises the knife and block-hitting gives a quick slash. V inspects it, with two inspects that take turns: a close look and a long ring spin. Uses your own skin's arm. Only a picture: it never changes how or when you hit."},
            {"b", "Scythe (Custom Sword): a grim reaper scythe with a black pole, a glowing blue blade and a skull, for every sword, made in Blender. You swing it with one hand. One click is a big slash, and more clicks play a combo (pick 3, 4 or 5 hits) that loops back to hit 1; the 5-hit combo ends with a full spin and a slam. Blocking raises it, and block-hitting slashes with the guard still up. V inspects it: both hands spin it in a circle. Three skins on one button: Blue Reaper, Black and White, and Real Scythe (a wooden pole and worn steel). Uses your own skin's arms. Only a picture: it never changes how or when you hit."},
            {"b", "Green Saber (Custom Sword): a curved green blade with black cracks, five round holes, a silver edge and gold parts, for every sword, made in Blender. You hold it with one hand. One click is one slash, and more clicks play a combo (pick 3, 4 or 5 hits) that speeds up a little when you click faster and loops back to hit 1; the 5-hit combo ends with a full spin and a slam. Blocking raises it, and block-hitting slashes with the guard still up. V inspects it: you see both sides, then it spins in a circle. Your own blade color works on it too. Uses your own skin's arm. Only a picture: it never changes how or when you hit."},
            {"b", "Custom Sword colors: turn on \"Different color for each sword\" and give your wood, stone, iron, gold and diamond swords their own color. It works with every knife, and the Scythe's glow and the katana's trail use your color too. White = the knife's own look."},
            {"b", "Kill Effects: a show where the player you killed was, wearing their own skin. 16 effects made in Blender: Sakura, Lightning, Reaper, Fire Tornado, Black Hole, Heaven, Meteor, Sword Rain, Soul Rip, Kraken, Domain, One Slash, Supernova, Orbital Laser, Midas and UFO, or Random. Pick all kills or final kills only (final kills get a bigger version), and change the color, size and speed. Only you see it."},
            {"b", "Hats (new, Cosmetics): huge horns growing out of the upper sides of your head and pointing up, with a glowing fireball burning between them, and both gently float and sway in place. Sliders for size, height, spread and fire size, plus a fire color. Only you see it."},
            {"b", "A fresh start: new players begin with every mod turned off, so you only turn on what you want. The Server Button, Discord Status, Auto Save, Main Menu FPS and Performance Boost stay on. If you already use OpenClient, nothing of yours changes."},
            {"b", "Automatic FPS boost: the first time you start OpenClient it puts Minecraft's own settings on their fastest values for you. Your render distance stays the same."},
            {"b", "Smaller HUD: every HUD piece and the chat text start small for new players and in a Clean Profile. Make them bigger with the Size slider."},
            {"b", "Cosmetic Settings (new, Cosmetics): effects quality (Low, Medium, High, or Auto that follows your FPS), one key that hides every cosmetic (H), and first person settings."},
            {"b", "First person: auras, trails, pets and Custom Sword have a Show in first person switch. They show at the edges of your screen, and never in the middle where you aim. Wings, hats and masks never show in first person."},
            {"b", "Wings and Hats: a live preview with your own skin, and sliders to move, tilt and open them. They also show on your title screen character."},
            {"b", "The mod menu shows your real face on the title screen too, not Steve or Alex."},
            {"b", "Dressing Room (new, Cosmetics): your own character with everything you can wear. 8 matching sets (Sakura, Inferno, Void, Frost, Cyber, Reaper, Emerald, Holy), a list to swap single pieces, a random outfit button, day and night, and a look at it in the real game in F5 or first person."},
            {"b", "Saved outfits: save what you wear with a name, mark favorites and switch between them with one key while you play. Outfits are part of your profiles, files and codes."},
            {"b", "A soft start: the very first time, your character flies in and says hello while everything loads. Then the setup slides in, page by page."},
            {"b", "First-time setup: new players pick a menu style, a first outfit (or none) and their effects quality, and see the keys to remember. It shows once and you can skip it. The FPS boost is always on, no matter what you pick."},
            {"b", "Polyglass: a third menu style next to Light and Dark: frosted see-through glass with the Poppins, Rubik, Inter or Minecraft font. Change the blur, tint, corners and how see-through it is."},
            {"b", "Glass Everywhere (new, off until you turn it on): the same glass on your HUD, hotbar, chat, scoreboard, inventory, chests and pause menu. Slots are easy to see with any texture pack, and your hotbar keys are shown in the inventory."},
            {"b", "TikTok Recorder (all new): one key starts a smooth camera move for your videos: Orbit, Dolly zoom, Follow, Low angle, Spin, Still, Drone rise and Fly path (the last two in singleplayer). It hides the HUD, chat and name tags, puts effects on High, counts down and shows the 9:16 frame."},
            {"b", "11 wings: Seraph, Void Dragon, Inferno, Sakura Tree, Ice Crystal, Saber Blades, Sakura Butterfly, Thunder, Skeleton, Cyber Mech and Blood Moon. They replace the old Bat, Angel and Dragon wings."},
            {"b", "Hats and Masks: 16 new hats (Samurai Helmet, Void Crown, Reaper Hood, Halo, Ice Crown, Emerald Helmet and more) and 7 masks (Fox, Oni, LED, Skull and more). They never show in first person."},
            {"b", "OpenClient capes (new): 12 of them: Galaxy, Fire, Sakura, Lightning, Frost, Void, Emerald, Holy, Blood Moon, Black Hole, Aurora and Ocean. Each one moving or still."},
            {"b", "One Capes card: our capes, every Minecraft cape and your own pictures in one place. Add my own takes any picture or GIF and keeps it in My capes."},
            {"b", "Loading Screen (new): your own character flies around with its wings while you join a server or open a world. Two more styles: Lookout and Champion ring. The start of the game shows your sky with a bar. Joining is smoother: the work of loading the map is spread out, so the picture keeps moving."},
            {"b", "Two main menus: the new one or the classic one. Pick it in the first-time setup or in Menu Background. The small buttons at the bottom are exactly as wide as the big ones above."},
            {"b", "The logo matches your background: CLIENT takes the color of your sky or your own picture and always stays readable. OPEN in the mod menu has a stronger color and matches your picture too."},
            {"b", "Real previews: Menu Background and Game Sky show exactly how they will look, and Themes shows your own picture for the title screen, the game sky and the mod menu."},
            {"b", "First-time setup: choose your main menu, and a real test that shows how many FPS cosmetics cost on your PC."},
            {"b", "Auras and trails hide while you bridge (holding blocks or sneaking), so you can see your blocks."},
            {"b", "Main Menu FPS and Performance Boost are always on."},
            {"b", "FPS settings screen (in FPS Boost): every setting that raises FPS on three pages, with Boost everything and Undo. The switches OptiFine gives you in 1.8.9 work here without it: water, lava, fire, portal and smoke animations, sky, stars, sun and moon, fog, rain, capes, swamp colors and more."},
            {"b", "Your own Mod Menu Background now also works with the Glass look."},
            {"b", "Fixed: wings and pets were cut off on the title screen, the logo was wider than the buttons, and a cape sometimes only showed after rejoining."},
            {"b", "Pets (new): 15 little friends that float next to you: Baby Dragon, Ghost, Mini Reaper, Robot, Phoenix, Penguin, Cat, UFO, coins and more."},
            {"b", "Auras and Trails (new): 7 rings around your feet (Inferno, Lightning, Sakura, Emerald Runes, Void, Frost, Holy) and 6 trails behind you (Sakura, Fire, Lightning, Galaxy, Rainbow, Shadow)."},
            {"b", "Spawn Effects (new): 6 ways to arrive when you join a world or server, a Bed Wars game starts or you respawn: Superhero Landing, Lightning Strike, Portal Step, UFO Drop-Off, Hologram Build and Sakura Swirl. Moving or clicking skips it."},
            {"b", "Going back from a mod's settings puts you where you were in the list, not at the top."},
            {"b", "Kill Streaks (new): At 3, 5 and 10 kills without dying a burst goes off around you and your aura gets bigger and brighter. You can change the numbers."},
            {"b", "HUD Themes (new): One click gives your whole HUD matching colors, borders and backgrounds. 9 looks, plus one that matches your outfit, with an Undo button."},
            {"b", "Block Trails (new): Blocks you place glow for about a second, in their own color or yours. 3 styles."},
            {"b", "Bow and Pearl Trails (new): Sakura, Fire, Lightning, Galaxy, Rainbow or Frost behind your own arrows and pearls, each with its own style."},
            {"b", "Hit and Win Effects (new): 8 effects when you hit and 6 when you win a Bed Wars game."},
            {"b", "Weapon skins: the Katana, Karambit, Scythe and Saber now have 8 skins each."},
            {"b", "8 painted skies for Game Sky: they also work as your title screen background, together with the new Cherry Valley and Neon City scenes."},
            {"b", "Black Hole kill effect: calmer, so you can really see the black hole."},
            {"b", "Menus opened from the title screen: they show your background behind them now, not black."},
            {"b", "Title screen: a new look: the title and buttons on the left, your character on the right and a painted sky behind them (Sakura Sunset). Click the sky button at the top right to switch the background, or right-click it to go back."},
            {"b", "Trails preview: you see your trail in its settings and in the Dressing Room, with your character running."},
            {"h", "Before 3.0: how the 1.21.11 version was made"},
            {"b", "Part 1: the mod menu (every page), profiles (the same files and codes as the 1.8.9 version), Edit HUD, the HUD pieces, Toggle Sprint / Sneak, Zoom, Fullbright, FOV Changer and the Custom Crosshair."},
            {"b", "Part 2: the title screen (with your character), the Pause Menu UI (Side bar and Card, with Christmas Mode), Custom Cape and animated capes, Capes Preset, the Screenshots gallery, HUD Borders, the Crosshair Editor, and the Hypixel key and Discord setup screens."},
            {"b", "Menu Background: the Gradient and your own picture or GIF work."},
            {"b", "Part 3: Chat Settings, Chat Timestamps, Compact Chat, Auto GG, Background FPS Limit and Hide achievement popups. Minecraft's own pause menu and title screen get a Mods button."},
            {"b", "Fixes: going back from the mod menu or a Minecraft screen now lands on the OpenClient title screen again, and OpenClient's screens are no longer held to 60 FPS, so the mod menu is smooth."},
            {"b", "Part 4: Kill Sounds and Combo Sound (with your own .ogg or .wav), Respawn Beep, Auto /who and Auto GL, Session Stats, W-Tap Trainer, Hotbar Numbers, Disable Hotbar Scrolling, Memory Saver, Raw Input, Photo Mode, Skip Front View, AFK Status, Quest Reminder, Chat Macros and Auto-Copy Screenshots."},
            {"b", "The Combo Counter and Reach Display now count your hits."},
            {"b", "Part 5: Target HUD, Cooldowns, BedWars Resource Display (with team chest amounts), Trap Display, Media Player (with its buttons in chat), Mouse Trail, Hypixel Utilities (hide lobby join and Ticket Machine messages) and the Bed Wars bow distance."},
            {"b", "Part 6: Stats Overlay (the Bed Wars stats list with your own Hypixel key, and Bed Wars stars in the lobby tab list), Duels Opponent, SkyWars Overlay and Bridge Goals."},
            {"b", "Part 7: Discord Status and the Discord Overlay, Simple F3, Sound Mixer, Crosshair in F5, Borderless Window and the FPS Benchmark."},
            {"b", "New: Waypoints. Type in coordinates (like a friend's base) and see how far away they are, with an arrow pointing the way. Set here saves where you stand."},
            {"b", "Photo Mode can hide name tags again."},
            {"b", "Part 8: Free Look (hold Right Alt to look around), Time Changer, Hurt Cam and Hide Boss Bar now work."},
            {"b", "FPS Boost: Performance Boost, Main Menu FPS, Background FPS Limit, Memory Saver and the FPS Benchmark are now one card. Far-away mobs, players, holograms and items are hidden, big piles of particles are trimmed, and one Boost button sets Minecraft's settings for the most FPS (Undo puts them back). It tells you if Sodium is installed."},
            {"b", "Death point (new): Waypoints shows where you last died, so you can get your stuff back. /oc coords copies where you are."},
            {"b", "Discord Status: now says Playing OpenClient 1.21.11. It is always on, so it no longer has a card or a switch."},
            {"b", "Fixes: Simple F3 only shows when F3 is open, the Discord Overlay setup buttons work at any GUI scale, and the Sound Mixer now changes the volume."},
            {"b", "Part 9: Nickname (only you see it, in chat, the tab list and the scoreboard) and Hand Switch (your hand on the left side) now work."},
            {"b", "Tab Ping Numbers (new): the tab list shows each player's ping as a number in ms instead of the bars, colored green to red."},
            {"b", "Speedometer (new): a HUD piece that shows how fast you move, in blocks per second or km/h."},
            {"b", "Compass (new): a compass strip for the top of the screen that turns as you look around, with north in red and the exact angle."},
            {"b", "Part 10: four more mods from the 1.8.9 client now work in 1.21.11."},
            {"b", "Item Position: move, turn and resize the item you hold in first person."},
            {"b", "PvP Looks: smaller swords, blocks, bows and tools in your hand, like a PvP pack."},
            {"b", "Low Fire: the fire on your screen is lower and see-through, or hidden."},
            {"b", "Hit Particles: sharpness sparks turn white, or all hit sparks go away."},
            {"b", "Part 11: nine more mods from the 1.8.9 client now work in 1.21.11: Hide Armor, Headless, Smooth Sneak, Fog Color, Block Outline (color), Item Physics, Celestial Weather (stardust and meteors), TikTok Recorder and Copy Chat (right-click a message with chat open)."},
            {"b", "PvP Looks and Low Fire: now have their own cards instead of being inside Hand View."},
            {"b", "Item Counter: removed. Use the BedWars Resource Display instead."},
            {"b", "New icons: Low Fire has a Minecraft-style fire icon and PvP Looks has a pixel sword icon."},
            {"b", "Part 12: ten more mods from the 1.8.9 client now work in 1.21.11: Hit Color, Smooth Third Person, 1.7 Visuals, Ghost Module, Color Saturation, Motion Blur, Wings, Game Sky, Skin Changer and Show Hitboxes."},
            {"b", "Show Hitboxes: only a white box, and only around real players (no NPCs or mobs)."},
            {"b", "Smooth Sneak: now feels like 1.8.9: crouching only lowers your view a little, and it glides there."},
            {"b", "Previews: the Preview buttons on Item Position and Low Fire work: you see your hand (or the fire) live while you slide."},
            {"b", "Part 13: ten more mods from the 1.8.9 client now work in 1.21.11: Emotes (with the emote wheel), Name Tags, Ranks, Change Hypixel Stars, the Floating Ghost, Block Outline (full), Item Physics (spinning items), Glowing Rain, the Santa Hat and the moving Menu Backgrounds."},
            {"b", "Emotes: press B for the emote wheel and dance. You switch to third person while it plays, and moving or clicking stops it. /emote name works too."},
            {"b", "Name Tags: Bedwars stars in front of player names and their ping after it, a size slider, and your own tag in F5."},
            {"b", "Ranks and Change Hypixel Stars: your chosen rank and star show in your name tag, your chat messages and the tab list. The star can also be your green level number. Both can hide ranks and stars in the tab list while you are in a game."},
            {"b", "Ghost Module: fixed: you really turn see-through now, and the little floating ghost flies around you again."},
            {"b", "1.7 Visuals: fixed: hold right-click with a sword and it blocks like 1.8 (it turns across your screen), and your arm still swings while you block."},
            {"b", "Game Sky: remade to look like the 1.8.9 one: the moving Swirl, Nebula and the Gradient with twinkling stars, drawn all around you."},
            {"b", "Block Outline: now has thickness, a see-through fill and Show through walls."},
            {"b", "Item Physics: dropped items now tumble when they fall, then lie flat."},
            {"b", "Celestial Weather: Glowing Rain: when it rains, the drops glow in your colors."},
            {"b", "Christmas Mode: the Santa hat is on your player again (you see it in F5)."},
            {"b", "Menu Background: Swirl, Nebula, Space and Ocean sunset now move like in 1.8.9."},
            {"b", "Previews: previews for your hand and items now sit on the left, so they don't cover the settings."},
            {"b", "Part 14: the last mods from the 1.8.9 client now work in 1.21.11, so every 1.8.9 mod is here."},
            {"b", "Custom 3D Model: pick a .bbmodel (Blockbench) or .obj model and it replaces your body in third person. It walks, turns its head and does emotes, and it stands on the title screen too. Tung Tung Sahur also gets its own arm and a bat in first person."},
            {"b", "Game Sky: \"My picture / GIF\" wraps your own picture around the sky like a panorama, and Nebula is now the glowing cloud sky from 1.8.9."},
            {"b", "Lobby Music (in Media Player): pauses your music when a Hypixel game starts and plays it again in the lobby."},
            {"b", "Capes: the OptiFine cape button is gone, because OptiFine doesn't run on Fabric 1.21.11."},
            {"b", "Scoreboard: now looks exactly like Minecraft's own on every server (like Donut SMP): custom colors and color fades stay the same, and the numbers on the right follow the server (hidden numbers stay hidden)."},
            {"b", "DonutSMP tab (new): a new tab in Mods with a donut icon. It has 11 new mods: 6 that work on any server and 5 just for Donut SMP."},
            {"b", "Shulker Preview: point at a shulker box and see the 27 slots inside, without placing it."},
            {"b", "Inventory Search: a search box above your inventory and every chest. Everything that doesn't match goes dark."},
            {"b", "Streamer Mode: hides your coordinates (F3, Coordinates HUD, waypoint numbers) and the server IP on the scoreboard."},
            {"b", "Totem Counter: a HUD piece with how many totems you have, and how many you popped this fight."},
            {"b", "Durability Warning: a sound and a popup when your armor, elytra or tool is almost broken."},
            {"b", "Chat Filter: hides chat messages that have words you pick."},
            {"b", "Money Tracker (Donut SMP): your money and shards from the scoreboard, how much you earned since you joined, and how much per hour."},
            {"b", "AFK Timer (Donut SMP): how long you've been AFK, and how many shards you got in that time."},
            {"b", "Combat Timer (Donut SMP): a countdown while you're in combat, and a sound when it's safe to log off."},
            {"b", "Auction House Helper (Donut SMP): stacks in /ah also show the price for one item, and a key searches /ah for the item in your hand."},
            {"b", "TPA Alert (Donut SMP): a sound, a popup and a bright [TPA] in chat when someone sends you a teleport request."},
            {"b", "Scoreboard (Donut SMP): Donut SMP now has its own scoreboard. Move, line up or hide its lines however you like, and your normal (Hypixel) scoreboard stays the same. In HUD Layout both show side by side with an example."},
            {"b", "Menu Background: fixed: Swirl, Nebula, Space and Ocean sunset now look like they do in 1.8.9 (before, only one thin line of the picture was stretched over the screen)."},
            {"b", "Midnight (new menu background): the calm dark blue look you liked, kept as its own style."},
            {"b", "Hide Achievement Popups: fixed: achievement boxes really stay away now, and you can also hide new recipe and tutorial popups. OpenClient's own popups still show."},
            {"b", "Game Sky: fixed: no more red band far away. Far-away land fades into the sky's color, like in 1.8.9."},
            {"b", "Media Player: fixed: the time now moves every second and the pause button shows right away, instead of jumping every 10 seconds."},
            {"b", "Totem Counter: its icon is now the game's own totem (from your texture pack too), in white like the other icons."},
            {"b", "Title screen: the OPENCLIENT title is now above the buttons."},
            {"b", "Menu Background: Night city is gone. Midnight (the calm dark blue sky) takes its place."},
            {"b", "Chat Search (new, Quality of Life): open chat and press Ctrl+F to only see the messages with your words."},
            {"b", "Block Counter (new HUD piece): how many blocks you have left, with the block's own picture (your texture pack's too). Count the block in your hand, only wool, or every block."},
            {"b", "Drop Protection (new, DonutSMP tab): valuable items (netherite, elytra, shulkers, totems, enchanted gear and more) need two presses to drop, so you never lose them by accident."},
            {"b", "Item Pickup Feed (new, DonutSMP tab): a short list of what you just picked up, like \"+3 Diamond\"."},
            {"b", "Last Stack Warning (new, DonutSMP tab): a sound and a popup when you're about to run out of pearls, blocks, food and more."},
            {"b", "Keys are saved the same way in both versions, so a profile works in both."},
            {"b", "Emotes: brand new set. Dab, Griddy, Floss, Money Spread (with a fan of cash in each hand), Orange Justice, Sit and Take the L. The old emotes are gone. Emotes can now move your whole body too, so Sit really sits on the floor."}};

    /** The OpenClient Discord server (opens in your browser when you click it in Credits). */
    static final String DISCORD_URL = "https://discord.gg/uQzRFDnJmD";

    /** Clickable links on the Changelog / Credits page, worked out while drawing: {x, y, w, h} and the address. */
    private final List<float[]> linkBox = new ArrayList<float[]>();
    private final List<String> linkUrl = new ArrayList<String>();
    private long linkCopiedAt = 0L;

    private static final String[][] CREDITS = {
            {"h", "OpenClient"},
            {"p", "Made by baconboy21. Free and open source: anyone can read the code, change it and share it."},
            {"h", "Discord"},
            {"p", "Come hang out, get help and see what's coming next:"},
            {"l", "discord.gg/uQzRFDnJmD (click to copy)", DISCORD_URL},
            {"h", "Privacy"},
            {"p", "OpenClient has no server of its own, no accounts and no tracking. It never collects anything about you, and it never sends your computer ID or the server you play on anywhere."},
            {"p", "Discord Status shows your Discord friends that you are playing OpenClient, and whether you are in the menu, in singleplayer, in multiplayer or AFK. It never shows which server you are on."},
            {"p", "A few features go online, straight to the site they need and nowhere else: Mojang (skins and your real capes), Hypixel (Stats Overlay and Bedwars stars, only with your own API key, and its public price list for Item Prices while you are in Skyblock), Discord (the voice overlay, only if you set it up) and GitHub (Update Checker reads the public release list when the game starts, and you can turn it off). Like any website, those sites can see your IP. Discord Status only talks to the Discord app on your own PC. Cape pictures come inside OpenClient, nothing is downloaded for them."},
            {"h", "Built with"},
            {"b", "Fabric for Minecraft " + OpenClient.MC + " and LWJGL"},
            {"b", "Emote animations and the Tung Tung Sahur model by their creators"},
            {"b", "All pets are part of OpenClient (MIT license)"},
            {"b", "Fonts: Poppins, Rubik and Inter, under the SIL Open Font License 1.1 (the license texts are inside OpenClient)"},
            {"h", "Good to know"},
            {"p", "NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT."}};

    private int textHeight(String[][] t) {
        int y = 0;
        for (String[] l : t) {
            if (l[0].equals("h")) y += 46;
            else if (l[0].equals("l")) y += 17;
            else y += wrap(f7, l[1], cw() - (l[0].equals("b") ? 22 : 8)).size() * 13 + 11;
        }
        return y + 10;
    }

    private void drawTextPage() {
        String[][] t = page == P_CHANGELOG ? CHANGELOG : CREDITS;
        int top = y0 + 50, bottom = gridBottom();
        int max = Math.max(0, textHeight(t) - (bottom - top));
        tscroll = Math.max(0, Math.min(max, tscroll));
        clipV(x0 + SIDE_W + 1, top, PW - SIDE_W - 1, bottom - top);
        float y = top - tDisp;
        boolean firstHead = true;
        linkBox.clear();
        linkUrl.clear();
        for (String[] l : t) {
            if (l[0].equals("h")) {
                if (!firstHead) y += 16;                    // more room between sections
                firstHead = false;
                f10.draw(l[1], cx(), y + 2, Theme.TITLE, false);
                Ui.round(cx(), y + 18, 30, 2, 1, Ui.ACCENT);
                y += 30;
                continue;
            }
            if (l[0].equals("l")) {                       // a link you can click
                float lw = f7.w(l[1]);
                boolean hv = hot(cx(), y - 2, lw + 22, 16);
                int col = hv ? Ui.accentHot() : Ui.accentText();
                Icons.draw(Icons.named("forward"), Math.round(cx()), Math.round(y + 1), 10, col);
                f7.draw(l[1], cx() + 16, y, col, false);
                Ui.round(cx() + 16, y + f7.h() + 1, lw, 1, 0, col);            // underline
                linkBox.add(new float[]{cx(), y - 2, lw + 22, 16});
                linkUrl.add(l[2]);
                if (System.currentTimeMillis() - linkCopiedAt < 2000L) f6.draw("Copied! Paste it in Discord", cx() + 22 + lw, y + 1, GOOD, false);
                else if (hv) tip = "Click to copy the invite";
                y += 17;
                continue;
            }
            boolean bullet = l[0].equals("b");
            List<String> lines = wrap(f7, l[1], cw() - (bullet ? 22 : 8));
            if (bullet) Ui.round(cx() + 6, y + 2, 4, 4, 2, Ui.ACCENT);
            int colon = l[1].indexOf(": ");                 // "Name: what it does" -> the name stands out
            for (int li = 0; li < lines.size(); li++) {
                String s = lines.get(li);
                float tx = cx() + (bullet ? 16 : 0);
                if (li == 0 && bullet && colon > 0 && colon < 40 && s.length() > colon + 1 && s.startsWith(l[1].substring(0, colon + 1))) {
                    String name = s.substring(0, colon + 1);
                    f7.draw(name, tx, y, Theme.TITLE, false);
                    f7.draw(s.substring(colon + 1), tx + f7.w(name), y, Theme.TEXT, false);
                } else f7.draw(s, tx, y, Theme.TEXT, false);
                y += 13;
            }
            y += 11;                                        // room between points
        }
        unclip();
    }

    // ---------------------------------------------------------------- clicking
    @Override
    protected void mouseClicked(int mx, int my, int btn) throws IOException {
        float vx = mx / ms, vy = my / ms;
        mxv = vx; myv = vy;
        if (listenOpt != null) {                       // choosing a key: extra mouse buttons can be used too
            if (btn >= 2) listenOpt.owner.setOpt(listenOpt, -100 + btn);
            listenOpt = null;
            usesCache = null;
            return;
        }
        if (btn == 3) { goBack(); return; }            // the "back" button on the side of many mice
        if (btn == 4) { goForward(); return; }
        if (btn != 0 && btn != 1) return;
        if (pickOpt != null) { if (btn == 0) clickPicker(vx, vy); return; }
        editing = null;
        searchFocus = false;
        presetFocus = false;

        if (btn == 0) {
            float y = hy();
            if (in(vx, vy, cr() - 22, y, 22, 22)) {
                if (gridPage() && sel == null && search.length() > 0) { search = ""; searchChanged(); return; }   // X clears the search first
                mc.displayGuiScreen(null);
                return;
            }
            if (in(vx, vy, cx(), y, 22, 22)) { goBack(); return; }
            if (in(vx, vy, cx() + 26, y, 22, 22)) { goForward(); return; }
            // sidebar
            float[] ys = navYs();
            for (int i = 0; i < NAV.length; i++) {
                if (NAV[i][1].equals("0")) continue;
                if (in(vx, vy, x0 + 8, ys[i], SIDE_W - 16, NAV_H)) {
                    if (NAV[i][1].equals("2")) { mc.displayGuiScreen(new HudEditor()); return; }
                    if (NAV[i][1].equals("3")) { mc.displayGuiScreen(new GalleryScreen(this)); return; }
                    int target = Integer.parseInt(NAV[i][2]);
                    if (target != page && search.length() > 0) {          // a new tab starts with an empty search box
                        if (chipBeforeSearch >= 0) chip = chipBeforeSearch;
                        chipBeforeSearch = -1;
                        search = "";
                        searchFocus = false;
                        gscroll = 0;
                        gDisp = 0f;
                    }
                    go(target, null);
                    return;
                }
            }
        }

        if (sel != null) { clickOptions(vx, vy, btn); return; }
        if (gridPage()) { clickGrid(vx, vy, btn); return; }
        if (page == P_PROFILES) clickPresets(vx, vy, btn);
        else if (page == P_KEYBINDS) clickKeybinds(vx, vy, btn);
        else if (page == P_THEMES) clickThemes(vx, vy, btn);
        else if (page == P_PREFS) clickPrefs(vx, vy, btn);
        else if (page == P_MCSET) clickMc(vx, vy, btn);
        else if (page == P_WHEEL) clickWheelTab(vx, vy, btn);
        else if ((page == P_CHANGELOG || page == P_CREDITS) && btn == 0) {
            for (int i = 0; i < linkBox.size(); i++) {
                float[] b = linkBox.get(i);
                if (vy >= y0 + 50 && vy <= gridBottom() && in(vx, vy, b[0], b[1], b[2], b[3])) {
                    setClipboardString(linkUrl.get(i));          // just copies the invite, nothing opens
                    linkCopiedAt = System.currentTimeMillis();
                    return;
                }
            }
        }
    }

    private void clickGrid(float vx, float vy, int btn) {
        float[] s = searchBox();
        if (btn == 0 && in(vx, vy, s[0], s[1], s[2], s[3])) { searchFocus = true; return; }
        if (page == P_MODS && btn == 0) {
            for (int i = 0; i < CHIPS.length; i++) {
                float[] b = chipBox(i);
                if (in(vx, vy, b[0], b[1], b[2], b[3])) { chip = i; if (chipBeforeSearch >= 0) chipBeforeSearch = i; gscroll = 0; gDisp = 0f; return; }
            }
        }
        int top = gridTop(), bottom = gridBottom();
        if (vy < top || vy >= bottom) return;
        List<Module> list = filtered();
        float cw = cardW();
        for (int i = 0; i < list.size(); i++) {
            int col = i % COLS, row = i / COLS;
            float x = cx() + col * (cw + GAP);
            float y = top + row * (CH + GAP) - gDisp;
            if (!in(vx, vy, x, y, cw, CH)) continue;
            Module m = list.get(i);
            if (btn == 1) { if (m.isGroup()) go(page, m); else if (!switchOnly(m)) open(m); return; }                     // right click: settings
            if (in(vx, vy, x + 3, y + 3, 16, 16)) { toggleFav(m); return; }
            if (vy >= y + CH - BAND || switchOnly(m)) { m.setOn(!m.isOn()); usesCache = null; return; }
            open(m);
            return;
        }
    }

    private void clickOptions(float vx, float vy, int btn) {
        float hy = hy();
        float xs = cr() - 50;
        if (btn == 0 && in(vx, vy, xs, hy, 22, 22)) { sel.resetOptions(); usesCache = null; rowsCache = null; return; }
        if (btn == 0 && sel instanceof HudElement && in(vx, vy, xs - 28, hy, 22, 22)) {
            mc.displayGuiScreen(new HudEditor((HudElement) sel));
            return;
        }
        int top = oTop(), bottom = oBottom();
        if (vy < top || vy >= bottom) return;
        float base = top - oDisp;
        for (Row r : buildRows()) {
            if (r.kind != 1) continue;
            float y = base + r.y;
            int x = cx() + r.x;
            if (vy < y || vy >= y + r.h || vx < x || vx >= x + r.w) continue;
            Module.Opt o = r.o;
            int type = o == null ? Module.Opt.BOOL : o.type;
            int right = x + r.w;
            Module sel = o == null ? r.mod : o.owner;          // whose value this row changes
            if (type == Module.Opt.BOOL) {
                if (btn == 0) {
                    if (o == null) {
                        sel.setOn(!sel.isOnSelf());
                        if (sel.isOnSelf() && sel.parent != null && !sel.parent.isOnSelf()) sel.parent.setOn(true);   // a clean start has the merged card off too
                    } else sel.setOpt(o, !sel.getB(o.key));
                    usesCache = null;
                }
            } else if (type == Module.Opt.NUM) {
                if (btn == 0 && vx >= trackX(r) - 6 && vx <= trackX(r) + trackW(r) + 6) {
                    dragMode = 1; dragOpt = o; dragX = trackX(r); dragW = trackW(r);
                    slide(vx);
                }
            } else if (type == Module.Opt.CYCLE) {
                if (vx >= right - pickW(o)) {
                    sel.setOpt(o, o.next(sel.getI(o.key), btn == 1 ? -1 : 1));
                }
            } else if (type == Module.Opt.TEXT) {
                if (vx >= right - 210) { editing = o; editBuf = sel.getS(o.key); }
            } else if (type == Module.Opt.KEY) {
                if (btn == 0 && vx >= right - 150) listenOpt = o;
            } else if (type == Module.Opt.ACTION) {
                if (btn == 0 && vx >= right - 120 && o.action != null) o.action.run();
            } else if (type == Module.Opt.COLOR) {
                if (btn == 0 && vx >= right - 96) openPicker(sel, o);
            }
            return;
        }
    }

    private void slide(float vx) {
        if (dragOpt == null) return;
        float t = Math.max(0f, Math.min(1f, (vx - dragX) / dragW));
        float val = dragOpt.min + t * (dragOpt.max - dragOpt.min);
        val = Math.round(val / dragOpt.step) * dragOpt.step;
        val = Math.max(dragOpt.min, Math.min(dragOpt.max, val));
        dragOpt.owner.setOpt(dragOpt, val);
    }

    @Override
    protected void mouseClickMove(int mx, int my, int btn, long time) {
        float vx = mx / ms, vy = my / ms;
        mxv = vx; myv = vy;
        if (dragMode == 1) slide(vx);
        else if (dragMode == 2 && pickOpt != null) pickFromWheel(vx, vy);
        else if (dragMode == 3 && pickOpt != null) pickFromBar(vx);
        else if (dragMode == 4) setHueFrom(vx);
    }

    @Override
    protected void mouseReleased(int mx, int my, int state) {
        dragMode = 0;
        dragOpt = null;
    }

    // ---------------------------------------------------------------- keys + wheel
    @Override
    protected void keyTyped(char c, int code) throws IOException {
        if (listenOpt != null) {
            if (code == Keyboard.KEY_ESCAPE) { listenOpt = null; return; }          // cancel
            listenOpt.owner.setOpt(listenOpt, code == Keyboard.KEY_BACK ? 0 : code);            // Backspace = no key
            listenOpt = null;
            usesCache = null;
            return;
        }
        if (pickOpt != null) {
            if (hexFocus) {
                if (code == Keyboard.KEY_ESCAPE || code == Keyboard.KEY_RETURN || code == Keyboard.KEY_NUMPADENTER) { hexFocus = false; return; }
                if (code == Keyboard.KEY_BACK) {
                    if (hexBuf.length() > 0) hexBuf = hexBuf.substring(0, hexBuf.length() - 1);
                } else if (GuiScreen.isCtrlKeyDown() && code == Keyboard.KEY_V) {
                    String clip = GuiScreen.getClipboardString();
                    if (clip != null) {
                        clip = clip.replace("#", "").trim();
                        if (clip.length() > 6) clip = clip.substring(0, 6);
                        hexBuf = clip.toUpperCase();
                    }
                } else if (hexBuf.length() < 6 && "0123456789abcdefABCDEF".indexOf(c) >= 0 && c != 0) {
                    hexBuf += Character.toUpperCase(c);
                }
                if (hexBuf.length() == 6) {
                    try {
                        int rgb = Integer.parseInt(hexBuf, 16);
                        float[] hsb = Color.RGBtoHSB((rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255, null);
                        pickH = hsb[0]; pickS = hsb[1]; pickV = hsb[2];
                        pickMod.setColor(pickOpt, rgb);
                    } catch (NumberFormatException ignored) { /* wait for a valid color */ }
                }
                return;
            }
            if (code == Keyboard.KEY_ESCAPE || code == Keyboard.KEY_RETURN) closePicker();
            return;
        }
        if (editing != null) {
            int max = editing.maxLen;
            if (code == Keyboard.KEY_ESCAPE || code == Keyboard.KEY_RETURN || code == Keyboard.KEY_NUMPADENTER) { editing = null; return; }
            if (code == Keyboard.KEY_BACK) {
                if (editBuf.length() > 0) editBuf = editBuf.substring(0, editBuf.length() - 1);
            } else if (GuiScreen.isCtrlKeyDown() && code == Keyboard.KEY_V) {
                String clip = GuiScreen.getClipboardString();
                if (clip != null) editBuf += clip.replace("\n", "").replace("\r", "");
                if (editBuf.length() > max) editBuf = editBuf.substring(0, max);
            } else if (ChatAllowedCharacters.isAllowedCharacter(c) && editBuf.length() < max) {
                editBuf += c;
            }
            editing.owner.setOpt(editing, editBuf);
            return;
        }
        if (presetFocus) {
            if (code == Keyboard.KEY_ESCAPE) { presetFocus = false; return; }
            if (code == Keyboard.KEY_RETURN || code == Keyboard.KEY_NUMPADENTER) { doSavePreset(); return; }
            if (code == Keyboard.KEY_BACK) {
                if (presetName.length() > 0) presetName = presetName.substring(0, presetName.length() - 1);
            } else if (GuiScreen.isCtrlKeyDown() && code == Keyboard.KEY_V) {
                String clip = GuiScreen.getClipboardString();
                if (clip != null) presetName = (presetName + PresetStore.clean(clip)).substring(0, Math.min(24, (presetName + PresetStore.clean(clip)).length()));
            } else if ((Character.isLetterOrDigit(c) || c == ' ' || c == '_' || c == '-') && presetName.length() < 24) {
                presetName += c;
            }
            return;
        }
        if (searchFocus) {
            if (code == Keyboard.KEY_ESCAPE || code == Keyboard.KEY_RETURN) { searchFocus = false; return; }
            if (code == Keyboard.KEY_BACK) {
                if (search.length() > 0) search = search.substring(0, search.length() - 1);
                searchChanged();
            } else if (ChatAllowedCharacters.isAllowedCharacter(c) && search.length() < 20) {
                search += c;
                searchChanged();
            }
            return;
        }
        // just start typing on the Mods or Cosmetics page to search
        if (gridPage() && sel == null && ChatAllowedCharacters.isAllowedCharacter(c) && c != ' ' && !GuiScreen.isCtrlKeyDown()) {
            searchFocus = true;
            if (search.length() < 20) search += c;
            searchChanged();
            return;
        }
        if (page == P_WHEEL && wPick >= 0 && code == Keyboard.KEY_ESCAPE) { wPick = -1; return; }
        if (code == Keyboard.KEY_ESCAPE && sel != null) {
            if (back.isEmpty() && returnTo != null) { goBack(); return; }
            Module from = sel;
            goBack();
            if (sel != null) { show(page, null); restoreScroll(from); }
            return;
        }
        if (code == Keyboard.KEY_BACK && (!back.isEmpty() || returnTo != null)) { goBack(); return; }
        super.keyTyped(c, code);
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int d = Mouse.getEventDWheel();
        if (d == 0 || pickOpt != null) return;
        if (page == P_WHEEL && sel == null) {
            if (wPick >= 0) { wScroll = Math.max(0, wScroll + (d > 0 ? -1 : 1)); wPickT0 = System.currentTimeMillis(); }
            return;
        }
        int step = d > 0 ? -38 : 38;
        if (sel != null) { oscroll = Math.max(0, Math.min(maxOptScroll(), oscroll + step)); return; }
        if (gridPage()) { gscroll = Math.max(0, Math.min(maxGridScroll(filtered().size()), gscroll + step)); return; }
        if (page == P_PROFILES) { presetScroll = Math.max(0, presetScroll + (d > 0 ? -1 : 1)); return; }
        if (page == P_CHANGELOG || page == P_CREDITS) tscroll = Math.max(0, tscroll + step);
    }
}
