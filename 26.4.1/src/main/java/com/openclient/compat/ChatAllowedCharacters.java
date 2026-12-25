package com.openclient.compat;

public final class ChatAllowedCharacters {
    private ChatAllowedCharacters() {}
    public static boolean isAllowedCharacter(char c) { return c != '§' && c >= ' ' && c != 127; }
    public static String filterAllowedCharacters(String s) {
        StringBuilder b = new StringBuilder();
        for (char c : s.toCharArray()) if (isAllowedCharacter(c)) b.append(c);
        return b.toString();
    }
}
