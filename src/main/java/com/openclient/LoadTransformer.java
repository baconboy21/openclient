package com.openclient;

import net.minecraft.launchwrapper.IClassTransformer;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * Two small fixes for joining a server or changing worlds:
 *  - Minecraft cleans the whole memory every time a world is loaded, and the game stands still while it does. Java cleans up
 *    by itself when it needs to, so that call is taken out.
 *  - Hypixel sometimes tells the game to remove scoreboard things that are already gone. Each time that made an error and a long
 *    text in the log. Now nothing happens.
 * Found by shape, not by name, so it works with any name mapping.
 */
public class LoadTransformer implements IClassTransformer {
    @Override
    public byte[] transform(String name, String transformedName, byte[] bytes) {
        if (bytes == null || transformedName == null) return bytes;
        boolean game = transformedName.equals("net.minecraft.client.Minecraft"), board = transformedName.equals("net.minecraft.scoreboard.Scoreboard");
        if (!game && !board) return bytes;
        String what = game ? "memory clean on world load" : "scoreboard errors";
        try {
            ClassNode cn = new ClassNode();
            new ClassReader(bytes).accept(cn, 0);
            int changed = game ? noClean(cn) : guard(cn);
            if (changed == 0) { System.out.println("[OpenClient] " + what + ": target not found, left as is"); return bytes; }
            ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
            cn.accept(cw);
            System.out.println("[OpenClient] " + what + " patched (" + changed + ")");
            return cw.toByteArray();
        } catch (Throwable t) {
            System.out.println("[OpenClient] " + what + " patch failed: " + t);
            return bytes;
        }
    }

    /** loadWorld(world, text) */
    private static int noClean(ClassNode cn) {
        int n = 0;
        for (MethodNode mn : cn.methods) {
            if (!mn.desc.matches("\\(L[^;]+;Ljava/lang/String;\\)V")) continue;
            for (AbstractInsnNode in : mn.instructions.toArray()) {
                if (!(in instanceof MethodInsnNode)) continue;
                MethodInsnNode m = (MethodInsnNode) in;
                if (m.owner.equals("java/lang/System") && m.name.equals("gc")) { mn.instructions.remove(in); n++; }
            }
        }
        return n;
    }

    /** removeObjective(x) and removeTeam(x): leave right away when x is null. */
    private static int guard(ClassNode cn) {
        int n = 0;
        for (MethodNode mn : cn.methods) {
            if (!mn.desc.matches("\\(L[^;]+;\\)V") || (mn.access & Opcodes.ACC_STATIC) != 0) continue;
            boolean hit = false;
            AbstractInsnNode a = null, b = null;                 // the last two real instructions
            int seen = 0;
            for (AbstractInsnNode in : mn.instructions.toArray()) {
                if (in.getOpcode() < 0) continue;
                if (++seen > 6) break;
                if (in instanceof MethodInsnNode && ((MethodInsnNode) in).owner.equals("java/util/Map") && ((MethodInsnNode) in).name.equals("remove")
                        && b instanceof MethodInsnNode && ((MethodInsnNode) b).desc.equals("()Ljava/lang/String;")
                        && a instanceof VarInsnNode && ((VarInsnNode) a).var == 1) hit = true;
                a = b; b = in;
            }
            if (!hit) continue;
            LabelNode go = new LabelNode();
            InsnList add = new InsnList();
            add.add(new VarInsnNode(Opcodes.ALOAD, 1));
            add.add(new JumpInsnNode(Opcodes.IFNONNULL, go));
            add.add(new InsnNode(Opcodes.RETURN));
            add.add(go);
            if ((cn.version & 0xFFFF) >= 50) add.add(new FrameNode(Opcodes.F_SAME, 0, null, 0, null));
            mn.instructions.insert(add);
            n++;
        }
        return n;
    }
}
