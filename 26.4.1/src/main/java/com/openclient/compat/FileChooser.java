package com.openclient.compat;

import java.io.File;

/**
 * Stand-in for Java's JFileChooser. 1.21.11 runs without Java's window system, so the normal file picker can't open;
 * this opens Windows' own file picker instead (through the LWJGL that comes with Minecraft).
 */
public class FileChooser {
    public static final int APPROVE_OPTION = 0, CANCEL_OPTION = 1;

    /** Which files to show, like FileNameExtensionFilter. */
    public static class Filter {
        final String desc;
        final String[] exts;
        public Filter(String desc, String... exts) { this.desc = desc; this.exts = exts; }
    }

    private String title = "Choose a file";
    private File dir, picked;
    private Filter filter;

    public FileChooser() {}
    public FileChooser(File dir) { this.dir = dir; }
    public FileChooser(String dir) { this.dir = dir == null ? null : new File(dir); }

    public void setDialogTitle(String t) { title = t; }
    public void setFileFilter(Filter f) { filter = f; }
    public void setCurrentDirectory(File d) { dir = d; }
    public void setAcceptAllFileFilterUsed(boolean b) {}
    public void setFileSelectionMode(int m) {}
    public void setSelectedFile(File f) { picked = f; }
    public File getSelectedFile() { return picked; }

    public int showOpenDialog(Object parent) { return show(false); }
    public int showSaveDialog(Object parent) { return show(true); }

    private int show(boolean save) {
        String start = dir != null ? dir.getAbsolutePath() + File.separator : (picked != null ? picked.getAbsolutePath() : null);
        final String[] got = {null};
        final java.util.concurrent.atomic.AtomicBoolean done = new java.util.concurrent.atomic.AtomicBoolean(false);
        org.lwjgl.sdl.SDL_DialogFileCallback cb = null;
        org.lwjgl.sdl.SDL_DialogFileFilter.Buffer f = null;
        java.nio.ByteBuffer n = null, p = null;
        try {
            cb = org.lwjgl.sdl.SDL_DialogFileCallback.create((user, list, which) -> {
                try { if (list != 0L) { long s = org.lwjgl.system.MemoryUtil.memGetAddress(list); if (s != 0L) got[0] = org.lwjgl.system.MemoryUtil.memUTF8(s); } } finally { done.set(true); }
            });
            if (filter != null && filter.exts.length > 0) {
                f = org.lwjgl.sdl.SDL_DialogFileFilter.calloc(1);
                n = org.lwjgl.system.MemoryUtil.memUTF8(filter.desc);
                p = org.lwjgl.system.MemoryUtil.memUTF8(String.join(";", filter.exts));
                f.get(0).name(n).pattern(p);
            }
            if (save) org.lwjgl.sdl.SDLDialog.SDL_ShowSaveFileDialog(cb, 0L, 0L, f, start);
            else org.lwjgl.sdl.SDLDialog.SDL_ShowOpenFileDialog(cb, 0L, 0L, f, start, false);
            boolean game = com.mojang.blaze3d.systems.RenderSystem.isOnRenderThread();
            while (!done.get()) {                             // waits for you; the game's window stays alive meanwhile
                if (game) org.lwjgl.sdl.SDLEvents.SDL_PumpEvents();
                Thread.sleep(15L);
            }
        } catch (Throwable t) {
            System.out.println("[OpenClient] file picker failed: " + t);
            got[0] = null;
        } finally {
            if (f != null) f.free();
            if (n != null) org.lwjgl.system.MemoryUtil.memFree(n);
            if (p != null) org.lwjgl.system.MemoryUtil.memFree(p);
            if (cb != null) cb.free();
        }
        if (got[0] == null || got[0].isEmpty()) return CANCEL_OPTION;
        picked = new File(got[0]);
        return APPROVE_OPTION;
    }
}
