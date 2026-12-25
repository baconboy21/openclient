package com.openclient.compat;

import org.lwjgl.glfw.GLFW;

/**
 * Stand-in for 1.8.9's Keyboard (LWJGL 2). OpenClient keeps the OLD key numbers everywhere, so saved keybinds
 * and shared profiles work the same in both versions. They are turned into 1.21.11's (GLFW) keys here.
 */
public final class Keyboard {
    public static final int KEY_NONE = 0;
    public static final int KEY_ESCAPE = 1;
    public static final int KEY_1 = 2;
    public static final int KEY_2 = 3;
    public static final int KEY_3 = 4;
    public static final int KEY_4 = 5;
    public static final int KEY_5 = 6;
    public static final int KEY_6 = 7;
    public static final int KEY_7 = 8;
    public static final int KEY_8 = 9;
    public static final int KEY_9 = 10;
    public static final int KEY_0 = 11;
    public static final int KEY_MINUS = 12;
    public static final int KEY_EQUALS = 13;
    public static final int KEY_BACK = 14;
    public static final int KEY_TAB = 15;
    public static final int KEY_Q = 16;
    public static final int KEY_W = 17;
    public static final int KEY_E = 18;
    public static final int KEY_R = 19;
    public static final int KEY_T = 20;
    public static final int KEY_Y = 21;
    public static final int KEY_U = 22;
    public static final int KEY_I = 23;
    public static final int KEY_O = 24;
    public static final int KEY_P = 25;
    public static final int KEY_LBRACKET = 26;
    public static final int KEY_RBRACKET = 27;
    public static final int KEY_RETURN = 28;
    public static final int KEY_LCONTROL = 29;
    public static final int KEY_A = 30;
    public static final int KEY_S = 31;
    public static final int KEY_D = 32;
    public static final int KEY_F = 33;
    public static final int KEY_G = 34;
    public static final int KEY_H = 35;
    public static final int KEY_J = 36;
    public static final int KEY_K = 37;
    public static final int KEY_L = 38;
    public static final int KEY_SEMICOLON = 39;
    public static final int KEY_APOSTROPHE = 40;
    public static final int KEY_GRAVE = 41;
    public static final int KEY_LSHIFT = 42;
    public static final int KEY_BACKSLASH = 43;
    public static final int KEY_Z = 44;
    public static final int KEY_X = 45;
    public static final int KEY_C = 46;
    public static final int KEY_V = 47;
    public static final int KEY_B = 48;
    public static final int KEY_N = 49;
    public static final int KEY_M = 50;
    public static final int KEY_COMMA = 51;
    public static final int KEY_PERIOD = 52;
    public static final int KEY_SLASH = 53;
    public static final int KEY_RSHIFT = 54;
    public static final int KEY_MULTIPLY = 55;
    public static final int KEY_LMENU = 56;
    public static final int KEY_SPACE = 57;
    public static final int KEY_CAPITAL = 58;
    public static final int KEY_F1 = 59;
    public static final int KEY_F2 = 60;
    public static final int KEY_F3 = 61;
    public static final int KEY_F4 = 62;
    public static final int KEY_F5 = 63;
    public static final int KEY_F6 = 64;
    public static final int KEY_F7 = 65;
    public static final int KEY_F8 = 66;
    public static final int KEY_F9 = 67;
    public static final int KEY_F10 = 68;
    public static final int KEY_NUMLOCK = 69;
    public static final int KEY_SCROLL = 70;
    public static final int KEY_NUMPAD7 = 71;
    public static final int KEY_NUMPAD8 = 72;
    public static final int KEY_NUMPAD9 = 73;
    public static final int KEY_SUBTRACT = 74;
    public static final int KEY_NUMPAD4 = 75;
    public static final int KEY_NUMPAD5 = 76;
    public static final int KEY_NUMPAD6 = 77;
    public static final int KEY_ADD = 78;
    public static final int KEY_NUMPAD1 = 79;
    public static final int KEY_NUMPAD2 = 80;
    public static final int KEY_NUMPAD3 = 81;
    public static final int KEY_NUMPAD0 = 82;
    public static final int KEY_DECIMAL = 83;
    public static final int KEY_F11 = 87;
    public static final int KEY_F12 = 88;
    public static final int KEY_F13 = 100;
    public static final int KEY_F14 = 101;
    public static final int KEY_F15 = 102;
    public static final int KEY_NUMPADEQUALS = 141;
    public static final int KEY_NUMPADENTER = 156;
    public static final int KEY_RCONTROL = 157;
    public static final int KEY_DIVIDE = 181;
    public static final int KEY_SYSRQ = 183;
    public static final int KEY_RMENU = 184;
    public static final int KEY_PAUSE = 197;
    public static final int KEY_HOME = 199;
    public static final int KEY_UP = 200;
    public static final int KEY_PRIOR = 201;
    public static final int KEY_LEFT = 203;
    public static final int KEY_RIGHT = 205;
    public static final int KEY_END = 207;
    public static final int KEY_DOWN = 208;
    public static final int KEY_NEXT = 209;
    public static final int KEY_INSERT = 210;
    public static final int KEY_DELETE = 211;
    public static final int KEY_LMETA = 219;
    public static final int KEY_RMETA = 220;
    public static final int KEY_APPS = 221;

    private static final int[] TO_GLFW = new int[256];
    private static final java.util.Map<Integer, Integer> FROM_GLFW = new java.util.HashMap<Integer, Integer>();
    private static final String[] NAMES = new String[256];

    private static void put(String name, int lw, int gl) {
        TO_GLFW[lw] = gl;
        FROM_GLFW.put(gl, lw);
        NAMES[lw] = name;
    }

    static {
        put("ESCAPE", 1, 256);
        put("1", 2, 49);
        put("2", 3, 50);
        put("3", 4, 51);
        put("4", 5, 52);
        put("5", 6, 53);
        put("6", 7, 54);
        put("7", 8, 55);
        put("8", 9, 56);
        put("9", 10, 57);
        put("0", 11, 48);
        put("MINUS", 12, 45);
        put("EQUALS", 13, 61);
        put("BACK", 14, 259);
        put("TAB", 15, 258);
        put("Q", 16, 81);
        put("W", 17, 87);
        put("E", 18, 69);
        put("R", 19, 82);
        put("T", 20, 84);
        put("Y", 21, 89);
        put("U", 22, 85);
        put("I", 23, 73);
        put("O", 24, 79);
        put("P", 25, 80);
        put("LBRACKET", 26, 91);
        put("RBRACKET", 27, 93);
        put("RETURN", 28, 257);
        put("LCONTROL", 29, 341);
        put("A", 30, 65);
        put("S", 31, 83);
        put("D", 32, 68);
        put("F", 33, 70);
        put("G", 34, 71);
        put("H", 35, 72);
        put("J", 36, 74);
        put("K", 37, 75);
        put("L", 38, 76);
        put("SEMICOLON", 39, 59);
        put("APOSTROPHE", 40, 39);
        put("GRAVE", 41, 96);
        put("LSHIFT", 42, 340);
        put("BACKSLASH", 43, 92);
        put("Z", 44, 90);
        put("X", 45, 88);
        put("C", 46, 67);
        put("V", 47, 86);
        put("B", 48, 66);
        put("N", 49, 78);
        put("M", 50, 77);
        put("COMMA", 51, 44);
        put("PERIOD", 52, 46);
        put("SLASH", 53, 47);
        put("RSHIFT", 54, 344);
        put("MULTIPLY", 55, 332);
        put("LMENU", 56, 342);
        put("SPACE", 57, 32);
        put("CAPITAL", 58, 280);
        put("F1", 59, 290);
        put("F2", 60, 291);
        put("F3", 61, 292);
        put("F4", 62, 293);
        put("F5", 63, 294);
        put("F6", 64, 295);
        put("F7", 65, 296);
        put("F8", 66, 297);
        put("F9", 67, 298);
        put("F10", 68, 299);
        put("NUMLOCK", 69, 282);
        put("SCROLL", 70, 281);
        put("NUMPAD7", 71, 327);
        put("NUMPAD8", 72, 328);
        put("NUMPAD9", 73, 329);
        put("SUBTRACT", 74, 333);
        put("NUMPAD4", 75, 324);
        put("NUMPAD5", 76, 325);
        put("NUMPAD6", 77, 326);
        put("ADD", 78, 334);
        put("NUMPAD1", 79, 321);
        put("NUMPAD2", 80, 322);
        put("NUMPAD3", 81, 323);
        put("NUMPAD0", 82, 320);
        put("DECIMAL", 83, 330);
        put("F11", 87, 300);
        put("F12", 88, 301);
        put("F13", 100, 302);
        put("F14", 101, 303);
        put("F15", 102, 304);
        put("NUMPADEQUALS", 141, 336);
        put("NUMPADENTER", 156, 335);
        put("RCONTROL", 157, 345);
        put("DIVIDE", 181, 331);
        put("SYSRQ", 183, 283);
        put("RMENU", 184, 346);
        put("PAUSE", 197, 284);
        put("HOME", 199, 268);
        put("UP", 200, 265);
        put("PRIOR", 201, 266);
        put("LEFT", 203, 263);
        put("RIGHT", 205, 262);
        put("END", 207, 269);
        put("DOWN", 208, 264);
        put("NEXT", 209, 267);
        put("INSERT", 210, 260);
        put("DELETE", 211, 261);
        put("LMETA", 219, 343);
        put("RMETA", 220, 347);
        put("APPS", 221, 348);
    }

    private Keyboard() {}

    /** Old key number -> 1.21.11 key number (-1 if unknown). */
    public static int toGlfw(int lwjgl2) { return lwjgl2 > 0 && lwjgl2 < 256 && TO_GLFW[lwjgl2] != 0 ? TO_GLFW[lwjgl2] : -1; }

    /** 1.21.11 key number -> old key number (0 if unknown). */
    public static int fromGlfw(int glfw) { Integer i = FROM_GLFW.get(glfw); return i == null ? 0 : i.intValue(); }

    public static boolean isKeyDown(int lwjgl2) {
        int k = toGlfw(lwjgl2);
        if (k < 0) return false;
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        return mc != null && mc.getWindow() != null && com.mojang.blaze3d.platform.InputConstants.isKeyDown(mc.getWindow(), k);
    }

    public static String getKeyName(int lwjgl2) { return lwjgl2 > 0 && lwjgl2 < 256 ? NAMES[lwjgl2] : null; }

    public static int getKeyIndex(String name) {
        for (int i = 0; i < NAMES.length; i++) if (name.equals(NAMES[i])) return i;
        return KEY_NONE;
    }

    /** Key repeat is always on in 1.21.11. */
    public static void enableRepeatEvents(boolean b) {}

    // ---- the key event being handled right now (set by GuiScreen)
    static int evKey = 0;
    static char evChar = 0;
    public static int getEventKey() { return evKey; }
    public static char getEventCharacter() { return evChar; }
    public static boolean getEventKeyState() { return true; }
}
