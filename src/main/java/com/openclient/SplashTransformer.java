package com.openclient;

import net.minecraft.launchwrapper.IClassTransformer;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/** In Forge's loading screen, the little "set the drawing color" method: hands every color to SplashHook first (it paints our gradient). */
public class SplashTransformer implements IClassTransformer {
    @Override
    public byte[] transform(String name, String transformedName, byte[] bytes) {
        if (bytes == null || !"net.minecraftforge.fml.client.SplashProgress".equals(transformedName)) return bytes;
        try {
            ClassNode cn = new ClassNode();
            new ClassReader(bytes).accept(cn, 0);
            int changed = 0;
            for (MethodNode mn : cn.methods) {
                if (!"(I)V".equals(mn.desc) || (mn.access & Opcodes.ACC_STATIC) == 0) continue;
                boolean setsColor = false;
                for (AbstractInsnNode in : mn.instructions.toArray()) {
                    if (in instanceof MethodInsnNode && ((MethodInsnNode) in).name.startsWith("glColor")) setsColor = true;
                }
                if (!setsColor) continue;
                InsnList add = new InsnList();
                add.add(new VarInsnNode(Opcodes.ILOAD, 0));
                add.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "com/openclient/SplashHook", "fix", "(I)I", false));
                add.add(new VarInsnNode(Opcodes.ISTORE, 0));
                mn.instructions.insert(add);
                changed++;
            }
            if (changed == 0) {
                System.setProperty("openclient.splash", "target not found");
                System.out.println("[OpenClient] loading screen logo patch: color method not found, left as is");
                return bytes;
            }
            ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
            cn.accept(cw);
            System.setProperty("openclient.splash", "patched");
            System.out.println("[OpenClient] loading screen logo patched (" + changed + ")");
            return cw.toByteArray();
        } catch (Throwable t) {
            System.setProperty("openclient.splash", "failed: " + t);
            System.out.println("[OpenClient] loading screen logo patch failed: " + t);
            return bytes;
        }
    }
}
