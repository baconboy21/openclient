package com.openclient.nofreeze;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.ArrayList;
import java.util.List;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;

/** What the changed spots in Forge call instead of the old Java parts. */
@SuppressWarnings("removal")
public final class Fix {
    private Fix() {}

    private static final sun.misc.Unsafe U;
    static {
        try {
            Field f = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
            f.setAccessible(true);
            U = (sun.misc.Unsafe) f.get(null);
        } catch (ReflectiveOperationException e) { throw new ExceptionInInitializerError(e); }
    }

    // ---- starting up

    /** Java's own loader, dressed up as the list of files that Java 8 had. */
    public static URLClassLoader files(Object l) throws IOException {
        if (l == null || l instanceof URLClassLoader) return (URLClassLoader) l;
        if (l != ClassLoader.getSystemClassLoader()) throw new ClassCastException(l.getClass().getName() + " is not a URLClassLoader");
        return Dressed.ONE;
    }

    private static final class Dressed extends URLClassLoader {
        static final Dressed ONE;
        static {
            List<URL> r = new ArrayList<>();
            try { for (String s : System.getProperty("java.class.path").split(File.pathSeparator)) if (!s.isEmpty()) r.add(new File(s).toURI().toURL()); }
            catch (IOException e) { throw new ExceptionInInitializerError(e); }
            ONE = new Dressed(r.toArray(new URL[0]));
        }
        private Dressed(URL[] u) { super(u, ClassLoader.getSystemClassLoader()); }

        @Override protected void addURL(URL u) { add(u); }

        /** Old Mixin versions look inside Java's own classes, but refuse them when they say "made for Java 25". They only read them, so let them say "Java 8". */
        @Override public InputStream getResourceAsStream(String n) {
            InputStream in = ClassLoader.getSystemClassLoader().getResourceAsStream(n);
            if (in == null || !n.endsWith(".class")) return in;
            try (in) {
                byte[] b = in.readAllBytes();
                if (b.length > 8 && ((b[6] & 255) << 8 | b[7] & 255) > 52) { b[4] = b[5] = b[6] = 0; b[7] = 52; }
                return new java.io.ByteArrayInputStream(b);
            } catch (IOException e) { return null; }
        }
    }

    private static void add(URL u) {
        try { Agent.tool.appendToSystemClassLoaderSearch(new JarFile(new File(u.toURI()))); }
        catch (IOException | java.net.URISyntaxException e) { throw new IllegalArgumentException("could not add " + u, e); }
    }

    public static ClassLoader java() { return ClassLoader.getPlatformClassLoader(); }

    /** New Java has no security manager any more. Forge only used it to catch mods that close the game. */
    public static void noManager(SecurityManager m) {}

    public static Object unpacker() { return null; }

    public static void unpack(Object none, InputStream in, JarOutputStream out) throws IOException { Unpack.run(in.readAllBytes(), out); }

    // ---- Forge calling hidden Java methods

    public static Object invoke(Method m, Object on, Object[] a) throws Throwable {
        if (a != null && a.length == 1 && a[0] instanceof URL u && !(on instanceof URLClassLoader)) {      // "add this jar" to Java's own loader
            add(u);
            return null;
        }
        if (a != null && a.length == 2 && a[0] instanceof Field && a[1] instanceof Boolean) return a[0];    // "give me a writer for this field"
        if (m == null && on instanceof Field f) { force(f, a[0], a[1]); return null; }                      // "write this field"
        return m.invoke(on, a);
    }

    // ---- fields that are final

    /** Sets a field, also when it is final. */
    public static void force(Field f, Object on, Object v) throws IllegalAccessException {
        boolean st = Modifier.isStatic(f.getModifiers());
        if (!Modifier.isFinal(f.getModifiers())) { f.setAccessible(true); f.set(on, v); return; }
        if (st) try { Class.forName(f.getDeclaringClass().getName(), true, f.getDeclaringClass().getClassLoader()); } catch (ClassNotFoundException e) { throw new IllegalStateException(e); }
        Object o = st ? U.staticFieldBase(f) : on;
        long at = st ? U.staticFieldOffset(f) : U.objectFieldOffset(f);
        Class<?> t = f.getType();
        if (t == int.class) U.putIntVolatile(o, at, ((Number) v).intValue());
        else if (t == boolean.class) U.putBooleanVolatile(o, at, (Boolean) v);
        else if (t == long.class) U.putLongVolatile(o, at, ((Number) v).longValue());
        else if (t == float.class) U.putFloatVolatile(o, at, ((Number) v).floatValue());
        else if (t == double.class) U.putDoubleVolatile(o, at, ((Number) v).doubleValue());
        else if (t == byte.class) U.putByteVolatile(o, at, ((Number) v).byteValue());
        else if (t == short.class) U.putShortVolatile(o, at, ((Number) v).shortValue());
        else if (t == char.class) U.putCharVolatile(o, at, (Character) v);
        else { if (v != null && !t.isInstance(v)) throw new IllegalArgumentException("wrong kind of value for " + f); U.putObjectVolatile(o, at, v); }
    }

    /** Stands in for the hidden "modifiers" switch of a field. */
    private static final class Stand { int modifiers; }

    public static Field field(Class<?> c, String n) throws NoSuchFieldException {
        return c == Field.class && n.equals("modifiers") ? Stand.class.getDeclaredField(n) : c.getDeclaredField(n);
    }

    public static void setInt(Field f, Object on, int v) throws IllegalAccessException {
        if (f.getDeclaringClass() == Stand.class) return;           // nothing to switch: set() below writes final fields anyway
        if (Modifier.isFinal(f.getModifiers())) force(f, on, v); else f.setInt(on, v);
    }

    public static void set(Field f, Object on, Object v) throws IllegalAccessException {
        if (f.getDeclaringClass() == Stand.class) return;
        if (Modifier.isFinal(f.getModifiers())) force(f, on, v); else f.set(on, v);
    }

    // ---- enums that Forge makes longer

    public static Enum<?> newEnum(Class<?> c, String name, int place, Class<?>[] types, Object[] args) throws Exception {
        Class<?>[] t = new Class<?>[types.length + 2];
        t[0] = String.class; t[1] = int.class;
        System.arraycopy(types, 0, t, 2, types.length);
        Object[] a = new Object[args.length + 2];
        a[0] = name; a[1] = place;
        System.arraycopy(args, 0, a, 2, args.length);
        Constructor<?> k = c.getDeclaredConstructor(t);
        k.setAccessible(true);
        // Java refuses to make enums this way on purpose, so go through the maker one step below
        var look = (java.lang.invoke.MethodHandles.Lookup) lookup();
        try { return (Enum<?>) look.unreflectConstructor(k).invokeWithArguments(a); }
        catch (Exception | Error e) { throw e; }
        catch (Throwable e) { throw new InvocationTargetException(e); }
    }

    /** A lookup that may use private things. */
    private static Object lookup() throws ReflectiveOperationException {
        Field f = java.lang.invoke.MethodHandles.Lookup.class.getDeclaredField("IMPL_LOOKUP");
        return U.getObject(U.staticFieldBase(f), U.staticFieldOffset(f));
    }

    /** Java remembers the list of an enum. After Forge adds one, it has to look again. */
    public static void forgetEnum(Class<?> c) throws ReflectiveOperationException {
        var look = (java.lang.invoke.MethodHandles.Lookup) lookup();
        for (String n : new String[]{"enumConstants", "enumConstantDirectory"}) {
            try { look.findVarHandle(Class.class, n, n.equals("enumConstants") ? Object[].class : java.util.Map.class).setVolatile(c, null); }
            catch (NoSuchFieldException e) { /* a newer Java may have renamed it */ }
        }
    }
}
