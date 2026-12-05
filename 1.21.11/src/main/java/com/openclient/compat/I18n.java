package com.openclient.compat;

public final class I18n {
    private I18n() {}
    public static String format(String key, Object... args) { return net.minecraft.client.resources.language.I18n.get(key, args); }
}
