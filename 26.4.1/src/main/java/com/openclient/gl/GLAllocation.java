package com.openclient.gl;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

public final class GLAllocation {
    private GLAllocation() {}
    public static int generateDisplayLists(int n) { int i = Gl.nextList; Gl.nextList += n; return i; }
    public static void deleteDisplayLists(int l) { Gl.deleteList(l); }
    public static void deleteDisplayLists(int l, int n) { for (int i = 0; i < n; i++) Gl.deleteList(l + i); }
    public static ByteBuffer createDirectByteBuffer(int n) { return ByteBuffer.allocateDirect(n).order(ByteOrder.nativeOrder()); }
    public static FloatBuffer createDirectFloatBuffer(int n) { return createDirectByteBuffer(n * 4).asFloatBuffer(); }
}
