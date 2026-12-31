package com.openclient;

import net.minecraft.client.renderer.OpenGlHelper;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;

import java.lang.reflect.Method;
import java.nio.FloatBuffer;

/**
 * OpenClient Vulkan: is it running, and the extra bits our own shaders need for it.
 * In normal mode every method here does exactly what the plain OpenGL call does.
 */
final class Vk {
    private Vk() {}

    private static Method active;
    private static boolean looked = false;
    private static int now = 0;
    private static final FloatBuffer A = BufferUtils.createFloatBuffer(16), B = BufferUtils.createFloatBuffer(16), OUT = BufferUtils.createFloatBuffer(16);

    /** Is Vulkan drawing right now? */
    static boolean on() {
        if (!looked) {
            looked = true;
            try { active = Class.forName("terrain.vulkan.Vulkan").getMethod("active"); } catch (Throwable t) { active = null; }
        }
        if (active == null) return false;
        try { return (Boolean) active.invoke(null); } catch (Throwable t) { active = null; return false; }
    }

    private static final String VERTEX =
            "#version 120\n"
          + "attribute vec4 Position;\n"
          + "uniform mat4 ProjMat;\n"
          + "uniform vec2 ocBox;\n"
          + "varying vec3 ocDir;\n"
          + "varying vec2 ocAt;\n"
          + "void main(){\n"
          + "  gl_Position = ProjMat * vec4(Position.xyz, 1.0);\n"
          + "  ocDir = Position.xyz;\n"
          + "  ocAt = vec2(Position.x / ocBox.x, 1.0 - Position.y / ocBox.y);\n"
          + "}\n";

    /** Our shaders use OpenGL's built-in corner values. Vulkan has none, so ours come along from the first half. */
    static String frag(String src) {
        if (!on()) return src;
        String s = src.replace("gl_TexCoord[0].xyz", "ocDir").replace("gl_TexCoord[0].st", "ocAt").replace("gl_FragCoord.xy", "(ocAt * res)");
        int e = s.indexOf('\n') + 1;
        return s.substring(0, e) + "varying vec3 ocDir;\nvarying vec2 ocAt;\n" + s.substring(e);
    }

    /** Adds the first half to a program that is about to be put together. */
    static void attach(int program) {
        if (!on()) return;
        int vs = GL20.glCreateShader(GL20.GL_VERTEX_SHADER);
        GL20.glShaderSource(vs, VERTEX);
        GL20.glCompileShader(vs);
        GL20.glAttachShader(program, vs);
        GL20.glBindAttribLocation(program, 0, "Position");
    }

    static void use(int program) {
        GL20.glUseProgram(program);
        now = program;
        if (program == 0 && on()) OpenGlHelper.glUseProgram(0);
    }

    /** Right before drawing: w and h are how big the box is that gets drawn. */
    static void ready(float w, float h) {
        if (now == 0 || !on()) return;
        ((java.nio.Buffer) A).clear(); ((java.nio.Buffer) B).clear(); ((java.nio.Buffer) OUT).clear();
        GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, A);
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, B);
        for (int c = 0; c < 4; c++) for (int r = 0; r < 4; r++) {
            float v = 0f;
            for (int k = 0; k < 4; k++) v += A.get(k * 4 + r) * B.get(c * 4 + k);
            OUT.put(c * 4 + r, v);
        }
        int m = GL20.glGetUniformLocation(now, "ProjMat"), b = GL20.glGetUniformLocation(now, "ocBox");
        if (m >= 0) GL20.glUniformMatrix4(m, false, OUT);
        if (b >= 0) GL20.glUniform2f(b, w, h);
        OpenGlHelper.glUseProgram(now);
    }
}
