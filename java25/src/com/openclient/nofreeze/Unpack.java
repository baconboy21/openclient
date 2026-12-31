package com.openclient.nofreeze;

import java.io.IOException;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

/**
 * Forge 1.8.9 keeps its patches for Minecraft in a Pack200 file, and Java 14 and newer can't open those any more.
 * This reads such a file the way the public Pack200 format (JSR 200) describes it. Forge's file only holds plain files
 * and no classes, so the part of the format that is about classes is not needed and not here.
 */
final class Unpack {
    /** One way to write a number: up to b bytes, bytes from 256-h on mean "one more follows", s = how signs are kept, delta = difference to the number before. */
    private record Code(int b, int h, int s, boolean delta) {
        int l() { return 256 - h; }
        /** How many different numbers this can write. */
        long size() {
            long n = 0, p = 1;
            for (int i = 0; i < b; i++) { n += i == b - 1 ? p * 256 : p * l(); p *= h; }
            return n;
        }
    }

    private static final Code[] LIST = new Code[116];
    static {
        int n = 1;
        for (int b = 1; b <= 4; b++) for (int d = 0; d < 2; d++) for (int s = 0; s < 2; s++) LIST[n++] = new Code(b, 256, s, d == 1);
        for (int d = 0; d < 2; d++) for (int h : new int[]{4, 16, 32, 64, 128}) for (int s = 0; s < 3; s++) LIST[n++] = new Code(5, h, s, d == 1);
        for (int b = 2; b <= 4; b++) {
            for (int h : new int[]{192, 224, 240, 248, 252}) LIST[n++] = new Code(b, h, 0, false);
            for (int h : new int[]{8, 16, 32, 64, 128, 192, 224, 240, 248}) for (int s = 0; s < 2; s++) LIST[n++] = new Code(b, h, s, true);
        }
        if (n != LIST.length) throw new AssertionError(n);
    }
    private static final Code BYTE = new Code(1, 256, 0, false), PLAIN = new Code(5, 64, 0, false), DELTA = new Code(5, 64, 1, true), LETTER = new Code(3, 128, 0, false);

    private final byte[] in;
    private int at, headAt;
    private byte[] heads = new byte[0];

    private Unpack(byte[] in) { this.in = in; }

    private int next() throws IOException {
        if (at >= in.length) throw new IOException("the patch file ends too early");
        return in[at++] & 255;
    }

    /** One number, before signs. */
    private long raw(Code c) throws IOException {
        long v = 0, p = 1;
        for (int i = 0; i < c.b; i++) {
            int x = next();
            v += x * p;
            if (x < c.l()) break;
            p *= c.h;
        }
        return v;
    }

    private static long signed(Code c, long u) {
        if (c.s == 0) return u;
        long m = (1L << c.s) - 1;
        return (u & m) == m ? ~(u >>> c.s) : u - (u >>> c.s);
    }

    /** n numbers in one way of writing. first = a number that was read already, or null. */
    private int[] numbers(Code c, int n, Long first) throws IOException {
        int[] r = new int[n];
        long before = 0, size = c.size(), max = c.s == 0 ? size - 1 : size - 1 - (size >>> c.s);
        for (int i = 0; i < n; i++) {
            long v = i == 0 && first != null ? first : signed(c, raw(c));
            if (c.delta) {
                v += before;
                if (size < 1L << 32) { while (v > max) v -= size; while (v < max - size + 1) v += size; }
                else v = (int) v;
                before = v;
            }
            r[i] = (int) v;
        }
        return r;
    }

    private interface Way { int[] read(int n) throws IOException; }

    private int head() throws IOException {
        if (headAt >= heads.length) throw new IOException("the patch file is broken (band headers)");
        return heads[headAt++] & 255;
    }

    private Way way(int x, Code usual) throws IOException {
        if (x == 0) return n -> numbers(usual, n, null);
        if (x <= 115) { Code c = LIST[x]; return n -> numbers(c, n, null); }
        if (x == 116) { int a = head(), h = head() + 1; Code c = new Code((a >> 3 & 7) + 1, h, a >> 1 & 3, (a & 1) == 1); return n -> numbers(c, n, null); }
        if (x <= 140) {                                         // the first k numbers one way, the rest another way
            int y = x - 117, kb = (y & 4) != 0 ? head() : 3, k = kb + 1 << 4 * (y & 3), def = y >> 3;
            Way a = def == 1 ? way(0, usual) : way(head(), usual), b = def == 2 ? way(0, usual) : way(head(), usual);
            return n -> {
                int m = Math.min(k, n); int[] p = a.read(m), r = java.util.Arrays.copyOf(p, n);
                if (n > m) System.arraycopy(b.read(n - m), 0, r, m, n - m);
                return r;
            };
        }
        if (x <= 188) {                                         // a short list of favourites, then for each number its place in that list
            int y = x - 141, t = y >> 2; boolean fd = (y & 1) != 0, ud = (y & 2) != 0;
            Way f = fd ? null : way(head(), usual), tok = t != 0 ? null : way(head(), BYTE), u = ud ? null : way(head(), usual);
            return n -> popular(n, usual, f, tok, t, u);
        }
        throw new IOException("the patch file is broken (coding " + x + ")");
    }

    private static final int[] TL = {4, 8, 16, 32, 64, 128, 192, 224, 240, 248, 252};

    private int[] popular(int n, Code usual, Way f, Way tok, int t, Way u) throws IOException {
        if (f != null) throw new IOException("a way of packing Forge does not use");
        java.util.List<Integer> fav = new java.util.ArrayList<>();
        long before = 0; Integer last = null, small = null;
        while (true) {
            int v = (int) (signed(usual, raw(usual)) + (usual.delta ? before : 0)); before = v;
            if (last != null && (v == last || v == small)) break;
            if (small == null || Math.abs((long) v) < Math.abs((long) small) || Math.abs((long) v) == Math.abs((long) small) && v > small) small = v;
            fav.add(v); last = v;
        }
        int[] ids;
        if (tok != null) ids = tok.read(n);
        else if (fav.size() < 256) ids = numbers(BYTE, n, null);
        else { int b = 1; Code c; do c = new Code(++b, 256 - TL[t - 1], 0, false); while (c.size() <= fav.size()); ids = numbers(c, n, null); }
        int rare = 0;
        for (int i : ids) if (i == 0) rare++;
        int[] rest = u != null ? u.read(rare) : numbers(usual, rare, null);
        int[] r = new int[n];
        for (int i = 0, k = 0; i < n; i++) r[i] = ids[i] == 0 ? rest[k++] : fav.get(ids[i] - 1);
        return r;
    }

    /** One list of numbers. Its first number can say that the list is written in another way than usual. */
    private int[] band(Code usual, int n) throws IOException {
        if (n == 0) return new int[0];
        if (usual.b == 1) return numbers(usual, n, null);
        long v = signed(usual, raw(usual)), x = usual.s > 0 ? -1 - v : v - usual.l();
        if (x >= 0 && x < 256) return way((int) x, usual).read(n);
        return numbers(usual, n, v);
    }

    static void run(byte[] file, JarOutputStream out) throws IOException {
        Unpack u = new Unpack(file);
        u.all(out);
    }

    private void all(JarOutputStream out) throws IOException {
        if (next() != 0xCA || next() != 0xFE || next() != 0xD0 || next() != 0x0D) throw new IOException("not a Pack200 file");
        int[] h = numbers(PLAIN, 3, null);
        int opt = h[2], files = 0, headSize = 0, defs = 0;
        if ((opt & 16) != 0) { int[] c = numbers(PLAIN, 5, null); if (c[2] != 0) throw new IOException("more than one part"); files = c[4]; }
        if ((opt & 1) != 0) { int[] c = numbers(PLAIN, 2, null); headSize = c[0]; defs = c[1]; }
        int words = numbers(PLAIN, 1, null)[0];
        if ((opt & 2) != 0) for (int i : numbers(PLAIN, 4, null)) if (i != 0) throw new IOException("it holds classes");
        int[] rest = numbers(PLAIN, 11, null);                 // seven kinds of names, inner classes, two version numbers, classes
        for (int i = 0; i < 11; i++) if (i != 8 && i != 9 && rest[i] != 0) throw new IOException("it holds classes");
        if (defs != 0) throw new IOException("it holds classes");
        heads = java.util.Arrays.copyOfRange(in, at, at + headSize);
        at += headSize;

        // the names
        String[] w = new String[words];
        int[] same = band(DELTA, Math.max(0, words - 2)), len = band(PLAIN, Math.max(0, words - 1));
        int letters = 0, longs = 0;
        for (int l : len) { letters += l; if (l == 0) longs++; }
        int[] ch = band(LETTER, letters), bigLen = band(DELTA, longs);
        if (words > 0) w[0] = "";
        for (int i = 1, c = 0, b = 0; i < words; i++) {
            int keep = i < 2 ? 0 : same[i - 2];
            StringBuilder s = new StringBuilder(w[i - 1].substring(0, keep));
            if (len[i - 1] == 0) for (int x : band(DELTA, bigLen[b++])) s.append((char) x);
            else for (int k = 0; k < len[i - 1]; k++) s.append((char) ch[c++]);
            w[i] = s.toString();
        }

        // the files
        int[] name = band(PLAIN, files);
        if ((opt & 256) != 0) for (int i : band(PLAIN, files)) if (i != 0) throw new IOException("a file is too big");
        int[] size = band(PLAIN, files);
        if ((opt & 64) != 0) band(DELTA, files);
        if ((opt & 128) != 0) band(PLAIN, files);
        for (int i = 0; i < files; i++) {
            if (size[i] < 0 || at + size[i] > in.length) throw new IOException("the patch file ends too early");
            out.putNextEntry(new JarEntry(w[name[i]]));
            out.write(in, at, size[i]);
            out.closeEntry();
            at += size[i];
        }
        out.finish();
    }
}
