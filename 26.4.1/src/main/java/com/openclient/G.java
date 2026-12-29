package com.openclient;

import com.openclient.compat.Gfx;
import net.minecraft.ChatFormatting;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Game info for the 1.21.11 version, in one place: where you are, your ping, items, effects...
 * (In the 1.8.9 version the HUD read these straight from the game; the names all changed in 1.21.11.)
 */
public final class G {
    private G() {}

    public static net.minecraft.client.Minecraft mc() { return net.minecraft.client.Minecraft.getInstance(); }

    public static LocalPlayer player() { return mc().player; }

    public static boolean inGame() { return mc().player != null && mc().level != null; }

    // ---- the old color letters
    private static final int[] RGB = {0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA, 0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF};
    /** The color of a color code, or -1 for the ones that aren't a color (bold...). */
    public static int rgb(ChatFormatting f) { return f != null && f.ordinal() < 16 ? RGB[f.ordinal()] : -1; }
    public static char letter(ChatFormatting f) { return f.toString().charAt(1); }

    /** Hides or shows the HUD (like F1). */
    public static void hideHud(boolean b) { if (mc().gui.hud.isHidden() != b) mc().gui.hud.toggle(); }

    // ---- where you are
    public static double x() { return player() == null ? 0 : player().getX(); }
    public static double y() { return player() == null ? 64 : player().getY(); }
    public static double z() { return player() == null ? 0 : player().getZ(); }

    /** north / south / east / west */
    public static String facing() { return player() == null ? "north" : player().getDirection().getName(); }

    public static long dayTime() { return mc().level == null ? 0L : mc().level.getDefaultClockTime(); }

    // ---- worlds
    public static boolean singleplayer() { return mc().isLocalServer(); }

    /** Same as Minecraft's own Disconnect / Save and quit button. */
    public static void leaveWorld() {
        net.minecraft.client.Minecraft mc = mc();
        boolean local = mc.isLocalServer();
        net.minecraft.client.multiplayer.ServerData sd = mc.getCurrentServer();
        if (mc.level != null) mc.level.disconnect(net.minecraft.client.multiplayer.ClientLevel.DEFAULT_QUIT_MESSAGE);
        if (local) mc.disconnectWithSavingScreen();
        else mc.disconnectWithProgressScreen();
        net.minecraft.client.gui.screens.TitleScreen title = new net.minecraft.client.gui.screens.TitleScreen();
        if (local) mc.gui.setScreen(title);
        else if (sd != null && sd.isRealm()) mc.gui.setScreen(new com.mojang.realmsclient.RealmsMainScreen(title));
        else mc.gui.setScreen(new net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen(title));
    }

    /** Sends a chat message (or a command if it starts with /) like you typed it. */
    public static void sendChat(String msg) {
        if (mc().player == null || mc().getConnection() == null) return;
        if (msg.startsWith("/")) mc().getConnection().sendCommand(msg.substring(1));
        else mc().getConnection().sendChat(msg);
    }

    // ---- connection
    public static int ping() {
        LocalPlayer p = player();
        if (p == null || mc().getConnection() == null) return 0;
        PlayerInfo info = mc().getConnection().getPlayerInfo(p.getUUID());
        return info == null ? 0 : info.getLatency();
    }

    /** The address of the server you are on, or null. */
    public static String serverAddress() {
        net.minecraft.client.multiplayer.ServerData d = mc().getCurrentServer();
        return d == null ? null : d.ip;
    }

    // ---- tab list
    public static java.util.Collection<PlayerInfo> tabPlayers() {
        if (mc().getConnection() == null) return java.util.Collections.emptyList();
        return mc().getConnection().getOnlinePlayers();
    }

    public static java.util.UUID infoId(PlayerInfo i) {
        return i == null || i.getProfile() == null ? null : i.getProfile().id();
    }

    /** The name as the tab list shows it (with colors and rank), old-style § text. */
    public static String tabName(PlayerInfo i) {
        try { return legacy(mc().gui.hud.getTabList().getNameForDisplay(i)); }
        catch (Throwable t) { return i == null || i.getProfile() == null ? "" : i.getProfile().name(); }
    }

    // ---- food
    public static float saturation() { return player() == null ? 0f : player().getFoodData().getSaturationLevel(); }

    // ---- items
    /** How many of this item are in your inventory (hotbar + the 27 slots above). */
    public static int count(Item item) {
        LocalPlayer p = player();
        if (p == null) return 0;
        int n = 0;
        for (int i = 0; i < 36; i++) {
            ItemStack st = p.getInventory().getItem(i);
            if (st != null && !st.isEmpty() && st.getItem() == item) n += st.getCount();
        }
        return n;
    }

    /** Armor from boots (0) to helmet (3), null where there is none. */
    public static ItemStack[] armor() {
        ItemStack[] out = new ItemStack[4];
        LocalPlayer p = player();
        if (p == null) return out;
        EquipmentSlot[] s = {EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD};
        for (int i = 0; i < 4; i++) {
            ItemStack st = p.getItemBySlot(s[i]);
            out[i] = st == null || st.isEmpty() ? null : st;
        }
        return out;
    }

    public static boolean damageable(ItemStack s) { return s != null && s.isDamageableItem() && s.getMaxDamage() > 0; }

    public static int durabilityLeft(ItemStack s) { return s.getMaxDamage() - s.getDamageValue(); }

    /** Draws an item (16 x 16) on the current screen. */
    public static void item(ItemStack s, int x, int y) {
        if (Gfx.g == null || s == null || s.isEmpty()) return;
        Gfx.g.item(s, x, y);
    }

    public static void playSound(net.minecraft.sounds.SoundEvent e, float vol, float pitch) {
        if (player() != null) player().playSound(e, vol, pitch);
    }

    // ---- effects
    public static final class Effect {
        public final String name, time;
        public final Holder<MobEffect> type;
        Effect(String name, String time, Holder<MobEffect> type) { this.name = name; this.time = time; this.type = type; }
    }

    public static List<Effect> effects() {
        List<Effect> out = new ArrayList<Effect>();
        LocalPlayer p = player();
        if (p == null) return out;
        for (MobEffectInstance e : p.getActiveEffects()) {
            String name = net.minecraft.client.resources.language.I18n.get(e.getEffect().value().getDescriptionId());
            if (e.getAmplifier() > 0) name += " " + roman(e.getAmplifier() + 1);
            out.add(new Effect(name, duration(e), e.getEffect()));
        }
        return out;
    }

    private static String roman(int n) {
        String[] r = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
        return n >= 0 && n < r.length ? r[n] : String.valueOf(n);
    }

    public static String duration(MobEffectInstance e) {
        if (e.isInfiniteDuration()) return "**:**";
        int s = e.getDuration() / 20;
        return (s / 60) + ":" + String.format("%02d", s % 60);
    }

    /** Draws an effect's icon (18 x 18). */
    public static void effectIcon(Holder<MobEffect> type, int x, int y) {
        if (Gfx.g == null || type == null) return;
        try {
            net.minecraft.resources.Identifier sprite = net.minecraft.client.gui.Hud.getMobEffectSprite(type);
            Gfx.g.blitSprite(net.minecraft.client.gui.GuiPipeline.TEXTURED, sprite, x, y, 18, 18);
        } catch (Throwable ignored) {}
    }

    // ---- text
    /** Turns 1.21.11 text into old-style text with § color codes (the way all of OpenClient's code reads text). */
    public static String legacy(Component c) {
        if (c == null) return "";
        final StringBuilder b = new StringBuilder();
        c.visit((Style style, String part) -> {
            if (part.isEmpty()) return Optional.empty();
            b.append(codes(style));
            b.append(part);
            return Optional.empty();
        }, Optional.empty(), Style.EMPTY);
        return b.toString();
    }

    /** Like legacy(), but keeps exact colors (custom server colors and fades) as §x§r§r§g§g§b§b, which our font helper can draw. */
    public static String legacyExact(Component c) {
        if (c == null) return "";
        final StringBuilder b = new StringBuilder();
        c.visit((Style style, String part) -> {
            if (part.isEmpty()) return Optional.empty();
            b.append("§r");
            TextColor col = style.getColor();
            if (col != null) {
                ChatFormatting named = null;
                for (ChatFormatting f : ChatFormatting.values()) {
                    if (rgb(f) == (col.getValue() & 0xFFFFFF)) { named = f; break; }
                }
                if (named != null) b.append('§').append(letter(named));
                else {
                    String hex = String.format("%06x", col.getValue() & 0xFFFFFF);
                    b.append("§x");
                    for (int i = 0; i < 6; i++) b.append('§').append(hex.charAt(i));
                }
            }
            if (style.isObfuscated()) b.append("§k");
            if (style.isBold()) b.append("§l");
            if (style.isStrikethrough()) b.append("§m");
            if (style.isUnderlined()) b.append("§n");
            if (style.isItalic()) b.append("§o");
            b.append(part);
            return Optional.empty();
        }, Optional.empty(), Style.EMPTY);
        return b.toString();
    }

    private static String codes(Style s) {
        StringBuilder b = new StringBuilder("§r");
        TextColor col = s.getColor();
        if (col != null) {
            ChatFormatting named = null;
            for (ChatFormatting f : ChatFormatting.values()) {
                if (rgb(f) == (col.getValue() & 0xFFFFFF)) { named = f; break; }
            }
            if (named == null) named = nearest(col.getValue());
            b.append('§').append(letter(named));
        }
        if (s.isObfuscated()) b.append("§k");
        if (s.isBold()) b.append("§l");
        if (s.isStrikethrough()) b.append("§m");
        if (s.isUnderlined()) b.append("§n");
        if (s.isItalic()) b.append("§o");
        return b.toString();
    }

    private static ChatFormatting nearest(int rgb) {
        ChatFormatting best = ChatFormatting.WHITE;
        long bd = Long.MAX_VALUE;
        for (ChatFormatting f : ChatFormatting.values()) {
            if (rgb(f) < 0) continue;
            int c = rgb(f);
            long dr = ((c >> 16) & 255) - ((rgb >> 16) & 255), dg = ((c >> 8) & 255) - ((rgb >> 8) & 255), db = (c & 255) - (rgb & 255);
            long d = dr * dr + dg * dg + db * db;
            if (d < bd) { bd = d; best = f; }
        }
        return best;
    }

    // ---- sidebar scoreboard
    /** The sidebar: element 0 is the title, then {line, score} from top to bottom (at most 15). Null when there is none. */
    public static List<String[]> sidebar() {
        if (!inGame()) return null;
        net.minecraft.world.scores.Scoreboard sb = mc().level.getScoreboard();
        net.minecraft.world.scores.Objective o = null;
        net.minecraft.world.scores.PlayerTeam t = sb.getPlayersTeam(player().getScoreboardName());
        if (t != null) {
            net.minecraft.world.scores.DisplaySlot slot = t.getColor().map(net.minecraft.world.scores.TeamColor::displaySlot).orElse(null);
            if (slot != null) o = sb.getDisplayObjective(slot);
        }
        if (o == null) o = sb.getDisplayObjective(net.minecraft.world.scores.DisplaySlot.SIDEBAR);
        if (o == null) return null;
        List<net.minecraft.world.scores.PlayerScoreEntry> es = new ArrayList<net.minecraft.world.scores.PlayerScoreEntry>();
        for (net.minecraft.world.scores.PlayerScoreEntry e : sb.listPlayerScores(o)) if (!e.isHidden()) es.add(e);
        es.sort((a, b2) -> a.value() != b2.value() ? Integer.compare(b2.value(), a.value()) : a.owner().compareToIgnoreCase(b2.owner()));
        if (es.size() > 15) es = new ArrayList<net.minecraft.world.scores.PlayerScoreEntry>(es.subList(0, 15));
        List<String[]> out = new ArrayList<String[]>();
        out.add(new String[]{legacyExact(o.getDisplayName()), ""});
        // the numbers on the right look the way the server asks (some servers hide them or show their own text)
        net.minecraft.network.chat.numbers.NumberFormat nf = o.numberFormatOrDefault(net.minecraft.network.chat.numbers.StyledFormat.SIDEBAR_DEFAULT);
        for (net.minecraft.world.scores.PlayerScoreEntry e : es) {
            net.minecraft.world.scores.PlayerTeam team = sb.getPlayersTeam(e.owner());
            out.add(new String[]{legacyExact(net.minecraft.world.scores.PlayerTeam.formatNameForTeam(team, e.ownerName())), legacyExact(e.formatValue(nf))});
        }
        return out;
    }

    // ---- your face (the menu's profile corner)
    /** Draws your skin's face (with the hat layer) size x size. */
    public static void face(int x, int y, int size) {
        if (Gfx.g == null) return;
        net.minecraft.world.entity.player.PlayerSkin skin;
        if (player() != null) skin = player().getSkin();
        else skin = net.minecraft.client.resources.DefaultPlayerSkin.get(mc().getUser().getProfileId());
        net.minecraft.client.gui.components.PlayerFaceExtractor.extractRenderState(Gfx.g, skin, x, y, size);
    }

    // ---- the title screen
    public static void openSingleplayer(net.minecraft.client.gui.screens.Screen back) {
        mc().gui.setScreen(new net.minecraft.client.gui.screens.worldselection.SelectWorldScreen(back));
    }

    public static void openMultiplayer(net.minecraft.client.gui.screens.Screen back) {
        mc().gui.setScreen(new net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen(back));
    }

    /** Minecraft's own Realms list. It uses your Minecraft login, and tells you when a Realm needs another version. */
    public static void openRealms(net.minecraft.client.gui.screens.Screen back) {
        mc().gui.setScreen(new com.mojang.realmsclient.RealmsMainScreen(back));
    }

    /** Joins a server straight away (the title screen's Server Button). */
    public static void joinServer(net.minecraft.client.gui.screens.Screen back, String name, String ip) {
        net.minecraft.client.multiplayer.ServerData sd = new net.minecraft.client.multiplayer.ServerData(name, ip, net.minecraft.client.multiplayer.ServerData.Type.OTHER);
        net.minecraft.client.gui.screens.ConnectScreen.startConnecting(back, mc(),
                net.minecraft.client.multiplayer.resolver.ServerAddress.parseString(ip), sd, false, null);
    }

    private static java.util.function.Supplier<net.minecraft.world.entity.player.PlayerSkin> skinLookup;
    private static net.minecraft.client.model.player.PlayerModel wideModel, slimModel;

    /** Your skin (your real one once it has loaded, Steve/Alex until then). */
    public static net.minecraft.world.entity.player.PlayerSkin mySkin() {
        if (player() != null) return player().getSkin();
        if (skinLookup == null) skinLookup = mc().getSkinManager().createLookup(mc().getGameProfile(), false);
        return skinLookup.get();
    }

    /**
     * Your character, standing with its feet at (cx, feetY) in real GUI pixels, s pixels per block, turned yaw degrees.
     * swing/swingAmt = walking, waveT/waveK = waving the right arm, headYaw/headPitch = where the head looks.
     */
    public static void drawPlayer(float cx, float feetY, float s, float yaw, float swing, float swingAmt, float waveT, float waveK, float headYaw, float headPitch) {
        if (Gfx.g == null) return;
        CustomModel cm = CustomModel.forMenu();
        if (cm != null) {                                  // Custom 3D Model: your model stands there instead of your skin
            float hb = Math.max(2.125f, CustomModel.menuHeightBlocks() + 0.3f);
            float hh = hb * s / 0.97f, ww = Math.max(2.125f * s / 0.97f, hh * 0.75f);
            int mx0 = Math.round(cx - ww / 2f), mx1 = Math.round(cx + ww / 2f), my1 = Math.round(feetY + s * 0.08f), my0 = Math.round(my1 - hh);
            if (cm.drawMenu(mx0, my0, mx1, my1, s, yaw, swing, swingAmt, headYaw, headPitch)) return;
        }
        net.minecraft.world.entity.player.PlayerSkin skin = mySkin();
        boolean slim = skin.model() == net.minecraft.world.entity.player.PlayerModelType.SLIM;
        net.minecraft.client.model.player.PlayerModel m;
        if (slim) {
            if (slimModel == null) slimModel = new net.minecraft.client.model.player.PlayerModel(mc().getEntityModels().bakeLayer(net.minecraft.client.model.geom.ModelLayers.PLAYER_SLIM), true);
            m = slimModel;
        } else {
            if (wideModel == null) wideModel = new net.minecraft.client.model.player.PlayerModel(mc().getEntityModels().bakeLayer(net.minecraft.client.model.geom.ModelLayers.PLAYER), false);
            m = wideModel;
        }
        m.root().getAllParts().forEach(net.minecraft.client.model.geom.ModelPart::resetPose);
        if (swingAmt > 0.001f) {     // Minecraft's walk: opposite arm and leg swing together
            float ph = swing * 0.6662f, pi = 3.1415927f;
            m.rightLeg.xRot = (float) Math.cos(ph) * 1.4f * swingAmt;
            m.leftLeg.xRot = (float) Math.cos(ph + pi) * 1.4f * swingAmt;
            m.rightArm.xRot = (float) Math.cos(ph + pi) * swingAmt;
            m.leftArm.xRot = (float) Math.cos(ph) * swingAmt;
        }
        if (waveT >= 0f) {           // waving: right arm up, wobbling side to side
            m.rightArm.xRot = m.rightArm.xRot * (1f - waveK) - 2.75f * waveK;
            m.rightArm.zRot = (float) Math.sin(waveT * 9.0) * 0.35f * waveK;
        }
        m.head.yRot = headYaw / 57.29578f;
        m.head.xRot = headPitch / 57.29578f;
        float h = 2.125f * s / 0.97f;                     // the box the model is drawn in (the same sizes Minecraft's own skin preview uses)
        int x0 = Math.round(cx - h / 2f), x1 = Math.round(cx + h / 2f), y1 = Math.round(feetY + s * 0.08f), y0 = Math.round(y1 - h);
        Gfx.g.skin(new net.minecraft.client.model.Model.Simple(m.root(), net.minecraft.client.renderer.rendertype.RenderTypes::entityTranslucent), skin.body().texturePath(), s, 0f, yaw, -1.0625f, x0, y0, x1, y1);
    }

    // ---- Minecraft's own option screens (the mod menu's Preferences page)
    /** 0 video, 1 sounds, 2 key binds, 3 chat, 4 resource packs, 5 language, anything else = all options. */
    public static void openMcScreen(int which, net.minecraft.client.gui.screens.Screen back) {
        net.minecraft.client.Minecraft mc = mc();
        net.minecraft.client.Options o = mc.options;
        net.minecraft.client.gui.screens.Screen s;
        switch (which) {
            case 0: s = new net.minecraft.client.gui.screens.options.VideoSettingsScreen(back, mc, o); break;
            case 1: s = new net.minecraft.client.gui.screens.options.SoundOptionsScreen(back, o); break;
            case 2: s = new net.minecraft.client.gui.screens.options.controls.KeyBindsScreen(back, o); break;
            case 3: s = new net.minecraft.client.gui.screens.options.ChatOptionsScreen(back, o); break;
            case 5: s = new net.minecraft.client.gui.screens.options.LanguageSelectScreen(back, o, mc.getLanguageManager()); break;
            default: s = new net.minecraft.client.gui.screens.options.OptionsScreen(back, o); break;
        }
        mc.gui.setScreen(s);
    }

    /** The heading a game control is listed under in Controls (Movement, Gameplay...). */
    public static String keyCategory(net.minecraft.client.KeyMapping km) {
        try {
            Identifier id = km.getCategory().id();
            String key = "key.category." + id.getNamespace() + "." + id.getPath();
            String t = net.minecraft.client.resources.language.I18n.get(key);
            return t.equals(key) ? id.getPath() : t;
        } catch (Throwable t) {
            return "Minecraft";
        }
    }

    // ---- keys from the game's controls
    public static boolean forward() { return mc().options.keyUp.isDown(); }
    public static boolean back() { return mc().options.keyDown.isDown(); }
    public static boolean left() { return mc().options.keyLeft.isDown(); }
    public static boolean right() { return mc().options.keyRight.isDown(); }
    public static boolean jump() { return mc().options.keyJump.isDown(); }
}
