package com.openclient;

import com.openclient.compat.Minecraft;
import com.openclient.compat.Keyboard;

import java.io.IOException;

/** Quick Play: press a key, click a game, and Hypixel puts you in it. It only sends the normal /play command, once, when you click. */
final class QuickPlay extends SmallScreen {
    private static final String[] HEAD = {"Bed Wars", "SkyWars", "Duels", "More"};
    /** {name, command} */
    static final String[][][] GAMES = {
            {{"Solo", "/play bedwars_eight_one"}, {"Doubles", "/play bedwars_eight_two"}, {"3v3v3v3", "/play bedwars_four_three"},
                    {"4v4v4v4", "/play bedwars_four_four"}, {"4v4", "/play bedwars_two_four"}, {"Lobby", "/lobby bedwars"}},
            {{"Solo Normal", "/play solo_normal"}, {"Solo Insane", "/play solo_insane"}, {"Doubles Normal", "/play teams_normal"},
                    {"Doubles Insane", "/play teams_insane"}, {"Lobby", "/lobby skywars"}},
            {{"Classic", "/play duels_classic_duel"}, {"The Bridge", "/play duels_bridge_duel"}, {"Sumo", "/play duels_sumo_duel"},
                    {"UHC", "/play duels_uhc_duel"}, {"OP", "/play duels_op_duel"}, {"Lobby", "/lobby duels"}},
            {{"SkyBlock", "/skyblock"}, {"Murder Mystery", "/play murder_classic"}, {"Murder Doubles", "/play murder_double_up"}, {"Main Lobby", "/lobby main"}}};

    static Module build() {
        Module m = new Module("quickplay", "Quick Play", "Server", true)
                .key("key", "Open Quick Play", Keyboard.KEY_N)
                .key("again", "Play the last game again", 0);
        m.note = "Hypixel only. Press the key and click a game: no walking to an NPC. The number keys 1 to 5 pick a Bed Wars mode, and Enter plays your last game again. If you are in a party, only the leader can start a game.";
        return m;
    }

    private static final int W = 92, H = 19, TOP = 60;

    QuickPlay() { super(null, 14 * 2 + W * 4 + 8 * 3, TOP + 6 * (H + 4) + 36); }

    /** {name, command} of the last game, or null. */
    static String[] last() {
        String c = Settings.getStr("ui.quickplay", "");
        for (int i = 0; i < GAMES.length; i++) for (String[] g : GAMES[i]) if (g[1].equals(c)) return new String[]{HEAD[i].equals("More") ? g[0] : HEAD[i] + " " + g[0], c};
        return null;
    }

    private static long sentAt = 0L, closedAt = 0L;               // closedAt: the key that closes it must not open it again

    static void play(String cmd) {
        if (!Qol.inWorld() || !Qol.hypixel()) { Qol.bar("Quick Play works on Hypixel."); return; }
        long now = System.currentTimeMillis();
        if (now - sentAt < 1500L) return;                          // no spamming the server
        sentAt = now;
        if (!cmd.startsWith("/lobby")) Settings.set("ui.quickplay", cmd);
        Qol.send(cmd);
    }

    static void key() {
        Module m = Registry.quickPlay;
        if (m == null) return;
        boolean open = Keys.pressed("quickplay", m.getI("key")), again = Keys.pressed("quickagain", m.getI("again"));
        Minecraft mc = Minecraft.getMinecraft();
        if (!m.isOn() || mc.currentScreen != null || !Qol.inWorld() || !Qol.hypixel()) return;
        if (again && last() != null) play(last()[1]);
        else if (open && System.currentTimeMillis() - closedAt > 250L) mc.displayGuiScreen(new QuickPlay());
    }

    private int bx(int c) { return px + 14 + c * (W + 8); }
    private int by(int r) { return py + TOP + r * (H + 4); }

    @Override
    public void drawScreen(int mx, int my, float pt) {
        panel("Quick Play", "Click a game. Keys 1 to 5 pick a Bed Wars mode.");
        UIFont f = UIFont.get(8);
        for (int c = 0; c < GAMES.length; c++) {
            f.draw(HEAD[c], bx(c) + 1, py + TOP - 14, Theme.TEXT, false);
            for (int r = 0; r < GAMES[c].length; r++) button(bx(c), by(r), W, H, GAMES[c][r][0], false, mx, my);
        }
        String[] l = last();
        if (l != null) button(px + 14, py + ph - 32, pw - 28, 21, "Play again: " + l[0] + "  (Enter)", true, mx, my);
        else f.drawCentered("Your last game shows up here, so you can play it again.", px + pw / 2f, py + ph - 26, Theme.MUTED, false);
    }

    private void pick(String cmd) { leave(); play(cmd); }

    @Override
    protected void mouseClicked(int mx, int my, int btn) throws IOException {
        if (btn != 0) return;
        for (int c = 0; c < GAMES.length; c++) for (int r = 0; r < GAMES[c].length; r++)
            if (Ui.in(mx, my, bx(c), by(r), W, H)) { pick(GAMES[c][r][1]); return; }
        if (last() != null && Ui.in(mx, my, px + 14, py + ph - 32, pw - 28, 21)) { pick(last()[1]); return; }
        if (!Ui.in(mx, my, px, py, pw, ph)) leave();
    }

    @Override
    protected void keyTyped(char ch, int k) throws IOException {
        if (k >= Keyboard.KEY_1 && k <= Keyboard.KEY_5) pick(GAMES[0][k - Keyboard.KEY_1][1]);
        else if ((k == Keyboard.KEY_RETURN || k == Keyboard.KEY_NUMPADENTER) && last() != null) pick(last()[1]);
        else if (k == Registry.quickPlay.getI("key") && k != 0) { closedAt = System.currentTimeMillis(); leave(); }
        else super.keyTyped(ch, k);
    }
}
