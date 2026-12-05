package com.openclient.compat;

import java.util.regex.Pattern;

/** The § color codes, like 1.8.9's EnumChatFormatting. */
public enum EnumChatFormatting {
    BLACK('0'), DARK_BLUE('1'), DARK_GREEN('2'), DARK_AQUA('3'), DARK_RED('4'), DARK_PURPLE('5'), GOLD('6'), GRAY('7'),
    DARK_GRAY('8'), BLUE('9'), GREEN('a'), AQUA('b'), RED('c'), LIGHT_PURPLE('d'), YELLOW('e'), WHITE('f'),
    OBFUSCATED('k'), BOLD('l'), STRIKETHROUGH('m'), UNDERLINE('n'), ITALIC('o'), RESET('r');

    private static final Pattern CODES = Pattern.compile("(?i)§x(?:§[0-9A-F]){6}|§[0-9A-FK-OR]");
    private final String s;

    EnumChatFormatting(char c) { s = "§" + c; }

    @Override public String toString() { return s; }

    public static String getTextWithoutFormattingCodes(String t) { return t == null ? null : CODES.matcher(t).replaceAll(""); }
}
