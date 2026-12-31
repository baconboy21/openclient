// Just enough zip reading to look inside mod jars.
#pragma once
#include "util.hpp"
struct Zip {
    struct F { int how; uint32_t size, full, at; }; string b; std::map<string, F> all;
    uint16_t u2(size_t p) const { if (p + 2 > b.size()) throw std::runtime_error("zip"); return (uint8_t)b[p] | (uint8_t)b[p + 1] << 8; }
    uint32_t u4(size_t p) const { return u2(p) | (uint32_t)u2(p + 2) << 16; }
    explicit Zip(const fs::path& f) : Zip(slurp(f), true) {}
    Zip(string bytes, bool) : b(std::move(bytes)) {
        if (b.size() < 22) throw std::runtime_error("zip"); size_t e = b.size() - 22; while (u4(e) != 0x06054b50) if (!e--) throw std::runtime_error("zip");
        size_t p = u4(e + 16); for (int i = u2(e + 10); i > 0 && u4(p) == 0x02014b50; i--) { size_t n = u2(p + 28); if (p + 46 + n > b.size()) throw std::runtime_error("zip"); all[b.substr(p + 46, n)] = {u2(p + 10), u4(p + 20), u4(p + 24), u4(p + 42)}; p += 46 + n + u2(p + 30) + u2(p + 32); }
    }
    bool hasFile(const string& n) const { return all.count(n) > 0; }
    string read(const string& n) const {
        auto i = all.find(n); if (i == all.end()) return ""; const F& f = i->second; size_t s = f.at + 30 + u2(f.at + 26) + u2(f.at + 28); if (s + f.size > b.size() || f.full > (1u << 28)) throw std::runtime_error("zip");
        return f.how == 8 ? inflate((const uint8_t*)b.data() + s, f.size, f.full) : b.substr(s, f.size);
    }
    static string inflate(const uint8_t* d, size_t n, size_t full) {
        string out; out.reserve(full); size_t at = 0; uint32_t hold = 0; int have = 0; auto bad = [] { throw std::runtime_error("inflate"); };
        auto bits = [&](int k) { while (have < k) { if (at >= n) bad(); hold |= (uint32_t)d[at++] << have; have += 8; } uint32_t v = hold & ((1u << k) - 1); hold >>= k; have -= k; return v; };
        struct H { uint16_t count[16] = {}, sym[320] = {}; void make(const uint8_t* l, int n) { memset(count, 0, sizeof count); for (int i = 0; i < n; i++) count[l[i]]++; count[0] = 0; uint16_t o[17] = {}; for (int i = 1; i < 16; i++) o[i + 1] = o[i] + count[i]; for (int i = 0; i < n; i++) if (l[i]) sym[o[l[i]]++] = (uint16_t)i; } };
        auto dec = [&](const H& h) { int code = 0, first = 0, index = 0; for (int l = 1; l < 16; l++) { code |= (int)bits(1); int c = h.count[l]; if (code - c < first) return (int)h.sym[index + code - first]; index += c; first = (first + c) << 1; code <<= 1; } bad(); return 0; };
        static const uint16_t LB[] = {3,4,5,6,7,8,9,10,11,13,15,17,19,23,27,31,35,43,51,59,67,83,99,115,131,163,195,227,258}, LE[] = {0,0,0,0,0,0,0,0,1,1,1,1,2,2,2,2,3,3,3,3,4,4,4,4,5,5,5,5,0}, DB[] = {1,2,3,4,5,7,9,13,17,25,33,49,65,97,129,193,257,385,513,769,1025,1537,2049,3073,4097,6145,8193,12289,16385,24577}, DE[] = {0,0,0,0,1,1,2,2,3,3,4,4,5,5,6,6,7,7,8,8,9,9,10,10,11,11,12,12,13,13};
        for (bool last = false; !last;) {
            last = bits(1); int type = (int)bits(2); H L, D;
            if (type == 0) { hold = 0; have = 0; if (at + 4 > n) bad(); size_t k = d[at] | d[at + 1] << 8; at += 4; if (at + k > n) bad(); out.append((const char*)d + at, k); at += k; continue; }
            if (type == 1) { uint8_t l[320]; for (int i = 0; i < 288; i++) l[i] = i < 144 ? 8 : i < 256 ? 9 : i < 280 ? 7 : 8; L.make(l, 288); memset(l, 5, 30); D.make(l, 30); }
            else if (type == 2) {
                int nl = (int)bits(5) + 257, nd = (int)bits(5) + 1, nc = (int)bits(4) + 4; uint8_t l[320] = {}; static const uint8_t O[] = {16,17,18,0,8,7,9,6,10,5,11,4,12,3,13,2,14,1,15}; for (int i = 0; i < nc; i++) l[O[i]] = (uint8_t)bits(3); H C; C.make(l, 19); memset(l, 0, sizeof l);
                for (int i = 0; i < nl + nd;) { int s = dec(C); if (s < 16) { l[i++] = (uint8_t)s; continue; } int p = 0, r; if (s == 16) { if (!i) bad(); p = l[i - 1]; r = 3 + (int)bits(2); } else r = s == 17 ? 3 + (int)bits(3) : 11 + (int)bits(7); if (i + r > nl + nd) bad(); while (r--) l[i++] = (uint8_t)p; }
                L.make(l, nl); D.make(l + nl, nd);
            } else bad();
            while (true) { int s = dec(L); if (s < 256) { out += (char)s; continue; } if (s == 256) break; s -= 257; if (s >= 29) bad(); size_t len = LB[s] + bits(LE[s]); int q = dec(D); if (q >= 30) bad(); size_t dist = DB[q] + bits(DE[q]); if (dist > out.size()) bad(); for (size_t f = out.size() - dist; len--; f++) out += out[f]; if (out.size() > (1u << 28)) bad(); }
        }
        return out;
    }
};
