package com.openclient.gl;

public final class Project {
    private Project() {}
    public static void gluPerspective(float fovy, float aspect, float near, float far) { Gl.top().perspective((float) Math.toRadians(fovy), aspect, near, far); }
}
