package com.openclient.gl;

/** The names the 3D code passes in (what every corner has is found out by itself). */
public final class DefaultVertexFormats {
    private DefaultVertexFormats() {}
    public static final int POSITION = 0, POSITION_COLOR = 1, POSITION_TEX = 2, POSITION_TEX_COLOR = 3, POSITION_TEX_NORMAL = 4,
            POSITION_TEX_COLOR_NORMAL = 5, POSITION_NORMAL = 6, POSITION_TEX_LMAP_COLOR = 7, BLOCK = 8, ITEM = 9;
}
