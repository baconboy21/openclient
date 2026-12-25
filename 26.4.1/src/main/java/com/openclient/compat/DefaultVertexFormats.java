package com.openclient.compat;

/** Names the old Tessellator code passes in. Only position + color shapes are drawn on 2D screens. */
public final class DefaultVertexFormats {
    public static final int POSITION = 0, POSITION_COLOR = 1, POSITION_TEX = 2, POSITION_TEX_COLOR = 3, POSITION_TEX_NORMAL = 4,
            POSITION_TEX_COLOR_NORMAL = 5, POSITION_NORMAL = 6, POSITION_TEX_LMAP_COLOR = 7, BLOCK = 8, ITEM = 9;
    private DefaultVertexFormats() {}
}
