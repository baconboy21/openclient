package com.openclient;

import net.minecraft.launchwrapper.IClassTransformer;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.IntInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * Fixes a crash of Minecraft 1.8.9 itself: "Cannot set property variant to oak on block minecraft:leaves2".
 * Acacia and dark oak only have the numbers 0 and 1, but the game can be asked for 2 or 3 and then it crashes.
 * We turn 2 into 0 and 3 into 1 first (the other bits stay). No jumps are added, so this is safe for any class format.
 */
public class LeafTransformer implements IClassTransformer {
    @Override
    public byte[] transform(String name, String transformedName, byte[] bytes) {
        if (bytes == null || !("net.minecraft.block.BlockNewLeaf".equals(transformedName) || "net.minecraft.block.BlockNewLog".equals(transformedName))) return bytes;
        try {
            ClassNode cn = new ClassNode();
            new ClassReader(bytes).accept(cn, 0);
            for (MethodNode mn : cn.methods) {
                if (!mn.desc.startsWith("(I)L") || (mn.access & (Opcodes.ACC_STATIC | Opcodes.ACC_ABSTRACT)) != 0) continue;
                InsnList add = new InsnList();
                add.add(new VarInsnNode(Opcodes.ILOAD, 1));
                add.add(new IntInsnNode(Opcodes.BIPUSH, ~2));
                add.add(new InsnNode(Opcodes.IAND));
                add.add(new VarInsnNode(Opcodes.ISTORE, 1));
                mn.instructions.insert(add);
            }
            ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
            cn.accept(cw);
            return cw.toByteArray();
        } catch (Throwable t) {
            System.out.println("[OpenClient] leaf crash fix failed: " + t);
            return bytes;
        }
    }
}
