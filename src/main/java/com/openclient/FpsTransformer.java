package com.openclient;

import net.minecraft.launchwrapper.IClassTransformer;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.IntInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * Minecraft's getLimitFramerate() says "30" whenever no world is loaded and a screen is open
 * (that is the title screen). We swap that 30 for your own Max Framerate setting.
 * Found by shape, not by name, so it works with any name mapping.
 */
public class FpsTransformer implements IClassTransformer {
    @Override
    public byte[] transform(String name, String transformedName, byte[] bytes) {
        if (bytes == null || !"net.minecraft.client.Minecraft".equals(transformedName)) return bytes;
        try {
            ClassNode cn = new ClassNode();
            new ClassReader(bytes).accept(cn, 0);
            int changed = 0;
            for (MethodNode mn : cn.methods) {
                if (!"()I".equals(mn.desc) || (mn.access & Opcodes.ACC_STATIC) != 0) continue;
                AbstractInsnNode thirty = null;
                boolean readsSettings = false;
                for (AbstractInsnNode in : mn.instructions.toArray()) {
                    if (in.getOpcode() == Opcodes.BIPUSH && ((IntInsnNode) in).operand == 30) thirty = in;
                    if (in.getOpcode() == Opcodes.GETFIELD && in instanceof org.objectweb.asm.tree.FieldInsnNode) {
                        org.objectweb.asm.tree.FieldInsnNode fi = (org.objectweb.asm.tree.FieldInsnNode) in;
                        if ("I".equals(fi.desc) && (fi.owner.endsWith("GameSettings") || fi.name.equals("limitFramerate")
                                || fi.name.equals("field_74350_i"))) readsSettings = true;
                    }
                }
                if (thirty != null && readsSettings && mn.instructions.size() < 40) {
                    mn.instructions.set(thirty, new MethodInsnNode(Opcodes.INVOKESTATIC, "com/openclient/FpsHook", "menuLimit", "()I", false));
                    changed++;
                }
            }
            if (changed == 0) {
                System.setProperty("openclient.fps", "target not found");
                System.out.println("[OpenClient] title screen FPS patch: target not found, left as is");
                return bytes;
            }
            ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
            cn.accept(cw);
            System.setProperty("openclient.fps", "patched");
            System.out.println("[OpenClient] title screen FPS limit patched (" + changed + ")");
            return cw.toByteArray();
        } catch (Throwable t) {
            System.setProperty("openclient.fps", "failed: " + t);
            System.out.println("[OpenClient] title screen FPS patch failed: " + t);
            return bytes;
        }
    }
}
