// Signing in with Microsoft. You type your password only on Microsoft's own page, in your browser.
// What this program keeps is a pass from Microsoft. It is locked to your Windows user (DPAPI), stays on this PC and is only sent to Microsoft, Xbox and Minecraft.
#pragma once
#include "json.hpp"
#include "net.hpp"
#include <dpapi.h>
#include <ctime>
static const char* CLIENT = "95ac64dc-03f8-4b8b-b2d0-404305ba5c14";   // only says "this is OpenClient Launcher". It is not a secret and unlocks nothing
struct Acc { string name, id, pass, token; int64_t until = 0; };      // pass: gets a new token. token: starts the game, works for a day
inline std::mutex accLock; inline vector<Acc> signedIn;
struct SignAgain : Oops { using Oops::Oops; };

inline string lockUp(const string& s) { DATA_BLOB in{(DWORD)s.size(), (BYTE*)s.data()}, out{}; if (!CryptProtectData(&in, L"OpenClient Launcher", 0, 0, 0, CRYPTPROTECT_UI_FORBIDDEN, &out)) throw Oops("Windows couldn't lock the sign-in, so it wasn't saved."); string r((char*)out.pbData, out.cbData); LocalFree(out.pbData); return r; }
inline string unlock(const string& s) { if (s.empty()) return ""; DATA_BLOB in{(DWORD)s.size(), (BYTE*)s.data()}, out{}; if (!CryptUnprotectData(&in, 0, 0, 0, 0, CRYPTPROTECT_UI_FORBIDDEN, &out)) return ""; string r((char*)out.pbData, out.cbData); SecureZeroMemory(out.pbData, out.cbData); LocalFree(out.pbData); return r; }
inline fs::path accStore() { return HOME() / L"signin.dat"; }
inline void loadAccs() { std::lock_guard<std::mutex> g(accLock); signedIn.clear(); for (auto& x : J::tryParse(unlock(slurp(accStore()))).a) { Acc a{x.at("name").s, x.at("id").s, x.at("pass").s, x.at("token").s, strtoll(x.at("until").s.c_str(), 0, 10)}; if (!a.name.empty() && !a.id.empty()) signedIn.push_back(a); } }
inline void saveAccsLocked() { J l = J::arr(); for (auto& a : signedIn) { J j = J::obj(); j["name"] = a.name; j["id"] = a.id; j["pass"] = a.pass; j["token"] = a.token; j["until"] = std::to_string(a.until); l.a.push_back(j); } spit(accStore(), lockUp(l.dump())); }
/** The same person signing in again replaces the old one, also after a name change. */
inline void keepAcc(const Acc& a) { std::lock_guard<std::mutex> g(accLock); for (auto& x : signedIn) if (x.id == a.id) { x = a; saveAccsLocked(); return; } signedIn.push_back(a); saveAccsLocked(); }
inline void signOut(const string& n) { std::lock_guard<std::mutex> g(accLock); signedIn.erase(std::remove_if(signedIn.begin(), signedIn.end(), [&](const Acc& a) { return low(a.name) == low(n); }), signedIn.end()); saveAccsLocked(); }
inline vector<string> accNames() { std::lock_guard<std::mutex> g(accLock); vector<string> r; for (auto& a : signedIn) r.push_back(a.name); return r; }
inline bool findAcc(const string& n, Acc& a) { std::lock_guard<std::mutex> g(accLock); for (auto& x : signedIn) if (low(x.name) == low(n)) { a = x; return true; } return false; }

inline string form(const vector<std::pair<string, string>>& f) { string r; for (auto& p : f) { if (!r.empty()) r += '&'; r += p.first + "="; for (unsigned char c : p.second) if (isalnum(c) || strchr("-_.~", c)) r += (char)c; else { char b[4]; snprintf(b, 4, "%%%02X", c); r += b; } } return r; }
static const char *FORM = "Content-Type: application/x-www-form-urlencoded\r\nAccept: application/json\r\n", *JSON = "Content-Type: application/json\r\nAccept: application/json\r\n", *MS = "https://login.microsoftonline.com/consumers/oauth2/v2.0/";
struct Code { string device, user, url; int every = 5; double left = 900; };
inline Code askCode() {
    Reply r = call(L"POST", string(MS) + "devicecode", FORM, form({{"client_id", CLIENT}, {"scope", "XboxLive.signin offline_access"}})); J j = J::tryParse(r.body); Code c{j.at("device_code").s, j.at("user_code").s, j.at("verification_uri").s, std::max(1, j.at("interval").num(5)), (double)j.at("expires_in").num(900)};
    if (r.status != 200 || c.device.empty() || c.user.empty()) throw Oops("Microsoft didn't answer. Try again in a minute."); if (!starts(c.url, "https://www.microsoft.com/") && !starts(c.url, "https://microsoft.com/") && !starts(c.url, "https://login.microsoftonline.com/") && !starts(c.url, "https://login.live.com/")) c.url = "https://www.microsoft.com/link"; return c;
}
/** True once you typed the code on Microsoft's page. */
inline bool codeDone(Code& c, J& out) {
    Reply r = call(L"POST", string(MS) + "token", FORM, form({{"client_id", CLIENT}, {"grant_type", "urn:ietf:params:oauth:grant-type:device_code"}, {"device_code", c.device}})); out = J::tryParse(r.body); if (r.status == 200 && !out.at("access_token").s.empty()) return true; string e = out.at("error").s;
    if (e == "slow_down") c.every += 5; else if (e == "authorization_declined" || e == "access_denied") throw Oops("You said no on Microsoft's page. Click Try again if that was a mistake."); else if (e == "expired_token" || e == "bad_verification_code") throw Oops("That code ran out. Click Try again for a new one."); else if (e != "authorization_pending" && r.status < 500) throw Oops("Microsoft didn't accept that. Try again."); return false;
}
/** Microsoft -> Xbox -> Minecraft. Ends with your name and a token that starts the game. */
inline Acc climb(const J& ms) {
    Acc a; a.pass = ms.at("refresh_token").s; J p = J::obj(); p["Properties"]["AuthMethod"] = "RPS"; p["Properties"]["SiteName"] = "user.auth.xboxlive.com"; p["Properties"]["RpsTicket"] = "d=" + ms.at("access_token").s; p["RelyingParty"] = "http://auth.xboxlive.com"; p["TokenType"] = "JWT";
    Reply r = call(L"POST", "https://user.auth.xboxlive.com/user/authenticate", JSON, p.dump()); J j = J::tryParse(r.body); if (r.status >= 500) throw NetFail(r.status, "Xbox isn't answering right now"); if (r.status != 200) throw Oops("Xbox didn't let you in. Try again in a minute.");
    J q = J::obj(), t = J::arr(); t.a.push_back(j.at("Token").s); q["Properties"]["SandboxId"] = "RETAIL"; q["Properties"]["UserTokens"] = t; q["RelyingParty"] = "rp://api.minecraftservices.com/"; q["TokenType"] = "JWT"; r = call(L"POST", "https://xsts.auth.xboxlive.com/xsts/authorize", JSON, q.dump()); j = J::tryParse(r.body);
    if (r.status == 401) { string e = j.at("XErr").s; throw Oops(e == "2148916233" ? "This Microsoft account has no Xbox profile yet. Sign in once at xbox.com to make one, then try again." : e == "2148916235" ? "Xbox Live isn't available in your country, so Minecraft can't sign in." : e == "2148916236" || e == "2148916237" ? "Xbox wants you to verify your age first. Sign in at xbox.com, then try again." : e == "2148916238" ? "This is a child account. A parent has to add it to a Microsoft family first, then try again." : "Xbox didn't let you in. Sign in once at xbox.com, then try again."); }
    if (r.status != 200) throw NetFail(r.status, "Xbox isn't answering right now"); string hash = j.at("DisplayClaims").at("xui").a.empty() ? "" : j.at("DisplayClaims").at("xui").a[0].at("uhs").s;
    J m = J::obj(); m["identityToken"] = "XBL3.0 x=" + hash + ";" + j.at("Token").s; r = call(L"POST", "https://api.minecraftservices.com/authentication/login_with_xbox", JSON, m.dump()); j = J::tryParse(r.body); if (r.status == 403) throw Oops("Minecraft didn't accept the launcher's sign-in. Tell us on Discord."); if (r.status == 429) throw Oops("Too many sign-ins in a row. Wait a few minutes and try again."); if (r.status != 200) throw NetFail(r.status, "Minecraft isn't answering right now");
    a.token = j.at("access_token").s; a.until = (int64_t)time(0) + j.at("expires_in").num(86400); r = call(L"GET", "https://api.minecraftservices.com/minecraft/profile", "Authorization: Bearer " + a.token + "\r\n", ""); j = J::tryParse(r.body);
    if (r.status == 404) throw Oops("This account doesn't have Minecraft: Java Edition. If you just bought it, pick a name at minecraft.net first."); if (r.status != 200) throw NetFail(r.status, "Minecraft isn't answering right now"); a.name = j.at("name").s; a.id = j.at("id").s; if (a.name.empty() || a.id.empty()) throw NetFail(0, "Minecraft gave a strange answer"); return a;
}
/** A token that works. A new one is only fetched when the old one is close to its end. */
inline Acc freshAcc(const string& n, int64_t need, bool force = false) {
    static std::mutex one; std::lock_guard<std::mutex> g(one); Acc a; if (!findAcc(n, a)) throw SignAgain("Sign in to " + n + " first."); if (!force && a.until - (int64_t)time(0) > need) return a;
    Reply r = call(L"POST", string(MS) + "token", FORM, form({{"client_id", CLIENT}, {"grant_type", "refresh_token"}, {"refresh_token", a.pass}, {"scope", "XboxLive.signin offline_access"}})); J j = J::tryParse(r.body); if (r.status >= 500) throw NetFail(r.status, "Microsoft isn't answering right now"); if (r.status != 200) throw SignAgain("Microsoft wants you to sign in to " + n + " again.");
    if (j.at("refresh_token").s.empty()) j["refresh_token"] = a.pass; Acc b = climb(j); if (b.id != a.id) throw SignAgain("Microsoft wants you to sign in to " + n + " again."); keepAcc(b); return b;
}
/** Changes your real skin, for everyone. */
inline void sendSkin(const string& who, const string& png, bool slim) {
    for (int i = 0;; i++) {
        Acc a = freshAcc(who, 60, i > 0); string b = "----openclient" + std::to_string(GetTickCount64()), body = "--" + b + "\r\nContent-Disposition: form-data; name=\"variant\"\r\n\r\n" + (slim ? "slim" : "classic") + "\r\n--" + b + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"skin.png\"\r\nContent-Type: image/png\r\n\r\n" + png + "\r\n--" + b + "--\r\n";
        Reply r = call(L"POST", "https://api.minecraftservices.com/minecraft/profile/skins", "Authorization: Bearer " + a.token + "\r\nContent-Type: multipart/form-data; boundary=" + b + "\r\n", body); if (r.status == 200 || r.status == 204) return; if (r.status == 401 && !i) continue;
        throw Oops(r.status == 429 ? "Mojang says that was too fast. Wait a minute and try again." : r.status >= 500 ? "Mojang isn't answering right now. Try again in a minute." : r.status == 401 ? "Sign in again, then try the skin once more." : "Mojang didn't take that skin.");
    }
}
// ------------------------------------------------------------------ the capes your account owns
struct RealCape { string id, name, url; bool active; };
inline vector<RealCape> askCapes(const string& who) {
    for (int i = 0;; i++) { Acc a = freshAcc(who, 60, i > 0); Reply r = call(L"GET", "https://api.minecraftservices.com/minecraft/profile", "Authorization: Bearer " + a.token + "\r\n", ""); if (r.status == 401 && !i) continue; if (r.status != 200) throw NetFail(r.status, "Mojang isn't answering right now"); vector<RealCape> l; J j = J::tryParse(r.body);
        for (auto& c : j.at("capes").a) { string id = c.at("id").s, u = c.at("url").s; if (id.size() < 8 || id.size() > 64 || id.find_first_not_of("0123456789abcdefABCDEF-") != string::npos) continue; if (starts(u, "http://textures.minecraft.net/")) u = "https" + u.substr(4); if (!starts(u, "https://textures.minecraft.net/")) u = ""; l.push_back({id, c.at("alias").s, u, c.at("state").s == "ACTIVE"}); } return l; }
}
/** id empty = no cape. */
inline void sendCape(const string& who, const string& id) {
    for (int i = 0;; i++) { Acc a = freshAcc(who, 60, i > 0); J j = J::obj(); j["capeId"] = id; string h = "Authorization: Bearer " + a.token + "\r\n"; const char* u = "https://api.minecraftservices.com/minecraft/profile/capes/active"; Reply r = id.empty() ? call(L"DELETE", u, h, "") : call(L"PUT", u, h + "Content-Type: application/json\r\n", j.dump()); if (r.status == 200 || r.status == 204) return; if (r.status == 401 && !i) continue;
        throw Oops(r.status == 429 ? "Mojang says that was too fast. Wait a minute and try again." : r.status >= 500 ? "Mojang isn't answering right now. Try again in a minute." : "Mojang didn't change your cape. Try again."); }
}
