package com.openclient;

import net.minecraft.launchwrapper.IClassTransformer;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * 1.7 Visuals. In ItemRenderer's first-person method the game places the item with (equip, 0.0) while you block / eat / draw a bow,
 * so the arm never swings. We swap that 0.0 for OldAnimHook.swing(partialTicks), which gives the real swing (or 0.0 when the module is off).
 * Item Position: the same class also gets HandView.before() / after() around transformFirstPersonItem, so the held item can be moved, turned and resized.
 */
public class OldAnimTransformer implements IClassTransformer {
    @Override
    public byte[] transform(String name, String transformedName, byte[] bytes) {
        if (bytes == null || !"net.minecraft.client.renderer.ItemRenderer".equals(transformedName)) return bytes;
        try {
            ClassNode cn = new ClassNode();
            new ClassReader(bytes).accept(cn, 0);
            int changed = 0;
            java.util.Set<String> placeNames = new java.util.HashSet<String>();   // the method that places the held item (its name differs per game build)
            for (MethodNode mn : cn.methods) {
                if (!"(F)V".equals(mn.desc) || (mn.access & Opcodes.ACC_STATIC) != 0) continue;
                for (AbstractInsnNode in : mn.instructions.toArray()) {
                    if (!(in instanceof MethodInsnNode)) continue;
                    MethodInsnNode call = (MethodInsnNode) in;
                    if (!"(FF)V".equals(call.desc) || !call.owner.equals(cn.name)) continue;
                    AbstractInsnNode prev = in.getPrevious();
                    if (prev == null || prev.getOpcode() != Opcodes.FCONST_0) continue;
                    placeNames.add(call.name);
                    InsnList add = new InsnList();
                    add.add(new VarInsnNode(Opcodes.FLOAD, 1));
                    add.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "com/openclient/OldAnimHook", "swing", "(F)F", false));
                    mn.instructions.insertBefore(prev, add);
                    mn.instructions.remove(prev);
                    changed++;
                }
            }
            if (changed == 0) System.out.println("[OpenClient] 1.7 visuals patch: target not found, left as is");
            else System.out.println("[OpenClient] 1.7 visuals patched (" + changed + ")");

            // Item Position: HandView.before() at the start of transformFirstPersonItem, HandView.after() before it returns
            int placed = 0;
            for (MethodNode mn : cn.methods) {
                if (!"(FF)V".equals(mn.desc) || (mn.access & Opcodes.ACC_STATIC) != 0) continue;
                if (!placeNames.contains(mn.name) && !"func_178096_b".equals(mn.name) && !"transformFirstPersonItem".equals(mn.name)) continue;
                for (AbstractInsnNode in : mn.instructions.toArray()) {
                    if (in.getOpcode() == Opcodes.RETURN)
                        mn.instructions.insertBefore(in, new MethodInsnNode(Opcodes.INVOKESTATIC, "com/openclient/HandView", "after", "()V", false));
                }
                mn.instructions.insert(new MethodInsnNode(Opcodes.INVOKESTATIC, "com/openclient/HandView", "before", "()V", false));
                placed++;
            }
            if (placed == 0) System.out.println("[OpenClient] item position patch: target not found, left as is");
            if (changed == 0 && placed == 0) return bytes;
            ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
            cn.accept(cw);
            return cw.toByteArray();
        } catch (Throwable t) {
            System.out.println("[OpenClient] 1.7 visuals patch failed: " + t);
            return bytes;
        }
    }
}
