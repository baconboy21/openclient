#!/bin/sh
# Builds OpenClient-Launcher-1.0.0.exe with Zig (https://ziglang.org), on Windows, Linux or Mac.
ZIG="${ZIG:-zig}"; mkdir -p dist
$ZIG c++ -target x86_64-windows-gnu -std=c++20 -O2 -s -fno-strict-aliasing -Wl,--subsystem,windows -municode -o dist/OpenClient-Launcher-1.0.0.exe src/app.cpp launcher.rc \
  -ldcomp -ld3d11 -ldxgi -ld2d1 -ldwrite -lwindowscodecs -lwinhttp -lbcrypt -lcrypt32 -ldwmapi -lcomdlg32 -lshell32 -lole32 -luuid -ladvapi32 -lgdi32 -luser32
