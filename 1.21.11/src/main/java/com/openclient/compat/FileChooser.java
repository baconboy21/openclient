package com.openclient.compat;

import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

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
        String result;
        try (MemoryStack st = MemoryStack.stackPush()) {
            PointerBuffer pats = null;
            if (filter != null && filter.exts.length > 0) {
                pats = st.mallocPointer(filter.exts.length);
                for (String e : filter.exts) pats.put(st.UTF8("*." + e));
                pats.flip();
            }
            String desc = filter == null ? null : filter.desc;
            result = save ? TinyFileDialogs.tinyfd_saveFileDialog(title, start, pats, desc)
                    : TinyFileDialogs.tinyfd_openFileDialog(title, start, pats, desc, false);
        } catch (Throwable t) {
            System.out.println("[OpenClient] file picker failed: " + t);
            result = null;
        }
        if (result == null || result.isEmpty()) return CANCEL_OPTION;
        picked = new File(result);
        return APPROVE_OPTION;
    }
}
