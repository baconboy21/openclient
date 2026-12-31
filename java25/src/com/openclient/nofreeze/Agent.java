package com.openclient.nofreeze;

import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.classfile.ClassTransform;
import java.lang.classfile.CodeTransform;
import java.lang.classfile.Opcode;
import java.lang.classfile.CodeModel;
import java.lang.classfile.constantpool.ClassEntry;
import java.lang.classfile.constantpool.StringEntry;
import java.lang.classfile.instruction.InvokeInstruction;
import java.lang.classfile.instruction.TypeCheckInstruction;
import java.lang.constant.ClassDesc;
import java.lang.constant.MethodTypeDesc;
import java.lang.instrument.ClassFileTransformer;
import java.lang.instrument.Instrumentation;
import java.security.ProtectionDomain;
import java.util.Map;

/**
 * No-Freeze Mode: lets Minecraft 1.8.9 with Forge run on Java 25. Started with -javaagent, before the game.
 * Old Forge uses a handful of things that new Java removed. This changes only those spots, in memory, while the
 * classes are loaded. No file of Minecraft, Forge or a mod is changed.
 */
public final class Agent {
    private static final ClassDesc FIX = ClassDesc.of("com.openclient.nofreeze.Fix");
    private static final String REF = "net/minecraftforge/fml/common/registry/ObjectHolderRef", STACK = "net/minecraftforge/fml/common/registry/ItemStackHolderRef";
    static Instrumentation tool;

    public static void premain(String args, Instrumentation i) {
        tool = i;
        System.setProperty("java.specification.version", "1.8");     // the old helper library in 1.8.9 only knows Java up to 1.8 and breaks on "25"
        i.addTransformer(new Changer());
    }

    /** A call to swap: "owner.name" -> our method in Fix with these types. The things on the stack stay the same. */
    private record Swap(String name, String types) {}

    private static final Map<String, Swap> FORGE = Map.of(
        "java/lang/System.setSecurityManager", new Swap("noManager", "(Ljava/lang/SecurityManager;)V"),
        "java/util/jar/Pack200.newUnpacker", new Swap("unpacker", "()Ljava/lang/Object;"),
        "java/util/jar/Pack200$Unpacker.unpack", new Swap("unpack", "(Ljava/lang/Object;Ljava/io/InputStream;Ljava/util/jar/JarOutputStream;)V"));
    private static final Map<String, Swap> CALLS = Map.of(
        "java/lang/reflect/Method.invoke", new Swap("invoke", "(Ljava/lang/reflect/Method;Ljava/lang/Object;[Ljava/lang/Object;)Ljava/lang/Object;"));
    /** Mods that take "final" off a field: new Java hides that switch, so we set the field another way. */
    private static final Map<String, Swap> FINALS = Map.of(
        "java/lang/Class.getDeclaredField", new Swap("field", "(Ljava/lang/Class;Ljava/lang/String;)Ljava/lang/reflect/Field;"),
        "java/lang/reflect/Field.setInt", new Swap("setInt", "(Ljava/lang/reflect/Field;Ljava/lang/Object;I)V"),
        "java/lang/reflect/Field.set", new Swap("set", "(Ljava/lang/reflect/Field;Ljava/lang/Object;Ljava/lang/Object;)V"));

    private static CodeTransform swap(Map<String, Swap> m) {
        return (b, e) -> {
            if (e instanceof InvokeInstruction i) {
                Swap s = m.get(i.owner().asInternalName() + "." + i.name().stringValue());
                if (s != null) { b.invokestatic(FIX, s.name, MethodTypeDesc.ofDescriptor(s.types)); return; }
            }
            b.with(e);
        };
    }

    private static ClassTransform calls(Map<String, Swap> m) { return ClassTransform.transformingMethodBodies(swap(m)); }

    /** Replaces the whole inside of one method. */
    private static ClassTransform body(String name, java.util.function.Consumer<java.lang.classfile.CodeBuilder> with) {
        return ClassTransform.transformingMethods(m -> m.methodName().equalsString(name), (b, e) -> { if (e instanceof CodeModel) b.withCode(with); else b.with(e); });
    }

    private static MethodTypeDesc t(String s) { return MethodTypeDesc.ofDescriptor(s); }

    /** What to change in a class, one step after the other. Empty = nothing. */
    private static java.util.List<ClassTransform> plan(String n, ClassModel c) {
        switch (n) {
            case "net/minecraft/launchwrapper/LaunchClassLoader":   // parts of Java live in a second loader since Java 9
                return java.util.List.of(ClassTransform.transformingMethodBodies(m -> m.methodName().equalsString("<init>"), (b, e) -> {
                    if (e instanceof InvokeInstruction i && i.owner().asInternalName().equals("java/net/URLClassLoader")) { b.pop(); b.invokestatic(FIX, "java", t("()Ljava/lang/ClassLoader;")); b.with(e); }
                    else if (e instanceof java.lang.classfile.instruction.ReturnInstruction) { b.aload(0); b.ldc("com.openclient.nofreeze."); b.invokevirtual(ClassDesc.of("net.minecraft.launchwrapper.LaunchClassLoader"), "addClassLoaderExclusion", t("(Ljava/lang/String;)V")); b.with(e); }
                    else b.with(e);
                }));
            case "net/minecraftforge/fml/common/launcher/FMLTweaker", "net/minecraftforge/fml/common/patcher/ClassPatchManager":
                return java.util.List.of(calls(FORGE));
            case "net/minecraftforge/fml/relauncher/CoreModManager":
                return java.util.List.of(calls(CALLS));
            case REF, STACK:
                return java.util.List.of(calls(CALLS), body("makeWritable", b -> { b.aload(0); b.iconst_1(); b.invokevirtual(ClassDesc.of("java.lang.reflect.Field"), "setAccessible", t("(Z)V")); b.return_(); }));
            case "net/minecraftforge/common/util/EnumHelper":
                return java.util.List.of(body("setup", b -> b.return_()),
                    body("makeEnum", b -> { b.aload(0); b.aload(1); b.iload(2); b.aload(3); b.aload(4); b.invokestatic(FIX, "newEnum", t("(Ljava/lang/Class;Ljava/lang/String;I[Ljava/lang/Class;[Ljava/lang/Object;)Ljava/lang/Enum;")); b.areturn(); }),
                    body("setFailsafeFieldValue", b -> { b.aload(0); b.aload(1); b.aload(2); b.invokestatic(FIX, "force", t("(Ljava/lang/reflect/Field;Ljava/lang/Object;Ljava/lang/Object;)V")); b.return_(); }),
                    body("cleanEnumCache", b -> { b.aload(0); b.invokestatic(FIX, "forgetEnum", t("(Ljava/lang/Class;)V")); b.return_(); }));
            default:
                java.util.List<ClassTransform> r = new java.util.ArrayList<>();
                if (uses(c, "java/net/URLClassLoader")) r.add(LOADER);
                if (uses(c, "modifiers")) r.add(calls(FINALS));
                return r;
        }
    }

    /** Old code thinks Java's own loader is a list of files (a URLClassLoader). Since Java 9 it isn't, so hand out something that acts like one. */
    private static final ClassTransform LOADER = ClassTransform.transformingMethodBodies((b, e) -> {
        if (e instanceof TypeCheckInstruction k && k.opcode() == Opcode.CHECKCAST && k.type().asInternalName().equals("java/net/URLClassLoader")) b.invokestatic(FIX, "files", t("(Ljava/lang/Object;)Ljava/net/URLClassLoader;"));
        else b.with(e);
    });

    private static boolean uses(ClassModel c, String word) {
        for (var e : c.constantPool()) if (e instanceof StringEntry s && s.stringValue().equals(word) || e instanceof ClassEntry k && k.asInternalName().equals(word)) return true;
        return false;
    }

    private static final byte[] FINAL = "modifiers".getBytes(), URLS = "java/net/URLClassLoader".getBytes();
    private static boolean has(byte[] b, byte[] WORD) {
        for (int i = 0, n = b.length - WORD.length; i <= n; i++) { if (b[i] != WORD[0]) continue; int k = 1; while (k < WORD.length && b[i + k] == WORD[k]) k++; if (k == WORD.length) return true; }
        return false;
    }

    private static final class Changer implements ClassFileTransformer {
        public byte[] transform(ClassLoader l, String n, Class<?> was, ProtectionDomain d, byte[] b) {
            if (l == null || n == null || n.startsWith("com/openclient/nofreeze/") || n.startsWith("java/") || n.startsWith("jdk/") || n.startsWith("sun/")) return null;
            boolean known = n.equals("net/minecraft/launchwrapper/LaunchClassLoader") || n.startsWith("net/minecraftforge/");
            if (!known && !has(b, FINAL) && !has(b, URLS)) return null;
            try {
                ClassFile f = ClassFile.of(ClassFile.StackMapsOption.STACK_MAPS_WHEN_REQUIRED);
                ClassModel c = f.parse(b);
                byte[] r = null;
                for (ClassTransform t : plan(n, c)) { r = f.transformClass(c, t); c = f.parse(r); }
                return r;
            } catch (Throwable x) {
                System.err.println("[OpenClient] No-Freeze Mode could not change " + n + ": " + x);
                return null;
            }
        }
    }
}
