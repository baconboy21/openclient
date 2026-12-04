package com.openclient;

import net.minecraft.launchwrapper.IClassTransformer;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * Lets Game Sky draw its own sky. Around RenderGlobal.renderSky(float, int) we call SkyHook.begin(...) first
 * (it draws our sky and then hides everything the normal sky draws) and SkyHook.end() last (it shows drawing again).
 * No jumps are added, so this is safe for any class format. If anything is off, the normal sky is drawn like always.
 */
public class SkyTransformer implements IClassTransformer {
    @Override
    public byte[] transform(String name, String transformedName, byte[] bytes) {
        if (bytes == null || !"net.minecraft.client.renderer.RenderGlobal".equals(transformedName)) return bytes;
        try {
            ClassNode cn = new ClassNode();
            new ClassReader(bytes).accept(cn, 0);
            int changed = 0;
            // Names change between dev / SRG / obfuscated games, so find renderSky by what it uses instead:
            // it is the only (float,int) method that touches the sun texture field.
            String sunField = null;
            for (MethodNode mn : cn.methods) {
                if (!"<clinit>".equals(mn.name)) continue;
                boolean seenSun = false;
                for (AbstractInsnNode in : mn.instructions.toArray()) {
                    if (in instanceof LdcInsnNode && "textures/environment/sun.png".equals(((LdcInsnNode) in).cst)) seenSun = true;
                    else if (seenSun && in instanceof FieldInsnNode && in.getOpcode() == Opcodes.PUTSTATIC) { sunField = ((FieldInsnNode) in).name; break; }
                }
            }
            StringBuilder cands = new StringBuilder();
            for (MethodNode mn : cn.methods) {
                if (!"(FI)V".equals(mn.desc) || (mn.access & Opcodes.ACC_STATIC) != 0) continue;
                cands.append(mn.name).append(' ');
                boolean byName = "renderSky".equals(mn.name) || "func_174976_a".equals(mn.name);
                boolean bySun = false;
                if (sunField != null) {
                    for (AbstractInsnNode in : mn.instructions.toArray()) {
                        if (in instanceof FieldInsnNode && in.getOpcode() == Opcodes.GETSTATIC && sunField.equals(((FieldInsnNode) in).name)) { bySun = true; break; }
                    }
                }
                if (!byName && !bySun) continue;
                for (AbstractInsnNode in : mn.instructions.toArray()) {
                    if (in.getOpcode() == Opcodes.RETURN) mn.instructions.insertBefore(in, new MethodInsnNode(Opcodes.INVOKESTATIC, "com/openclient/SkyHook", "end", "()V", false));
                }
                InsnList add = new InsnList();
                add.add(new VarInsnNode(Opcodes.FLOAD, 1));
                add.add(new VarInsnNode(Opcodes.ILOAD, 2));
                add.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "com/openclient/SkyHook", "begin", "(FI)V", false));
                mn.instructions.insert(add);
                changed++;
            }
            if (changed == 0) {
                System.setProperty("openclient.sky", "target not found (sun field " + sunField + ", methods " + cands.toString().trim() + ")");
                System.out.println("[OpenClient] game sky patch: renderSky not found, left as is");
                return bytes;
            }
            ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
            cn.accept(cw);
            System.setProperty("openclient.sky", "patched");
            System.out.println("[OpenClient] game sky patched (" + changed + ")");
            return cw.toByteArray();
        } catch (Throwable t) {
            System.setProperty("openclient.sky", "failed: " + t);
            System.out.println("[OpenClient] game sky patch failed: " + t);
            return bytes;
        }
    }
}
