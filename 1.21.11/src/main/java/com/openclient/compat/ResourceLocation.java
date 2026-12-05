package com.openclient.compat;

import net.minecraft.resources.Identifier;

/** Stand-in for 1.8.9's ResourceLocation (a picture or sound name), backed by 1.21.11's Identifier. */
public final class ResourceLocation {
    private final Identifier id;

    public ResourceLocation(String ns, String path) { id = Identifier.fromNamespaceAndPath(ns, path); }

    public ResourceLocation(String full) { id = full.indexOf(':') >= 0 ? Identifier.parse(full) : Identifier.withDefaultNamespace(full); }

    public ResourceLocation(Identifier id) { this.id = id; }

    public Identifier id() { return id; }

    public String getResourceDomain() { return id.getNamespace(); }

    public String getResourcePath() { return id.getPath(); }

    @Override public String toString() { return id.toString(); }
    @Override public boolean equals(Object o) { return o instanceof ResourceLocation && ((ResourceLocation) o).id.equals(id); }
    @Override public int hashCode() { return id.hashCode(); }
}
