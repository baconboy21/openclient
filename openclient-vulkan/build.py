"""Puts OpenClient's changes into the original Cesium 0.1.0 file.  python build.py <cesium jar> <version>
Needs a JDK (17 or newer) and the 1.8.9 project built once, because that downloads the Minecraft files to compile against."""
import glob, hashlib, os, subprocess, sys, tempfile, zipfile

HERE = os.path.dirname(os.path.abspath(__file__))
SHA = "42706a8f1b29bd54"      # the start of the original file's SHA-256


def main():
    src, ver = sys.argv[1], sys.argv[2]
    assert hashlib.sha256(open(src, "rb").read()).hexdigest().startswith(SHA), "This isn't the Cesium 0.1.0 Vulkan file."
    home = os.path.expanduser("~")
    loom = glob.glob(home + "/.gradle/caches/essential-loom/1.8.9/*/minecraft-srg.jar")
    libs = [f for f in glob.glob(home + "/.gradle/caches/**/*.jar", recursive=True) if "lwjgl" in f or "guava-17" in f or "launchwrapper" in f or "asm-" in f or "log4j-api-2.0" in f or "authlib" in f or "netty-all-4.0" in f or "gson-2.2" in f or "commons-" in f]
    cp = os.pathsep.join([src] + loom + glob.glob(home + "/.gradle/caches/essential-loom/1.8.9/*/forge/forge-srg.jar") + libs)
    jdk = glob.glob(os.path.join(HERE, "..", "openclient visual", ".buildtools", "jdk*", "bin", "javac.exe"))
    with tempfile.TemporaryDirectory() as out:
        args = os.path.join(out, "args.txt")
        open(args, "w", encoding="utf-8").write('-cp "%s"' % cp.replace("\\", "/"))
        subprocess.run([jdk[0] if jdk else "javac", "--release", "8", "-nowarn", "@" + args, "-d", out] + glob.glob(HERE + "/*.java"), check=True)
        new = {os.path.relpath(os.path.join(d, f), out).replace("\\", "/"): os.path.join(d, f) for d, _, fs in os.walk(out) for f in fs if f.endswith(".class")}
        name = os.path.join(HERE, "OpenClient-Vulkan-1.8.9-%s.jar" % ver)
        info = '[{"modid": "cesium", "name": "OpenClient Vulkan", "description": "Draws Minecraft with Vulkan. Based on Cesium by Brandon Howe (MIT license).", "version": "%s", "mcversion": "1.8.9", "authorList": ["Brandon Howe (Cesium)", "OpenClient"], "url": "https://github.com/BrandonHowe/cesium"}]' % ver
        with zipfile.ZipFile(src) as a, zipfile.ZipFile(name, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as b:
            for i in a.infolist():
                if i.filename.startswith("natives/linux"):      # Windows only, so the download is smaller
                    continue
                data = open(new.pop(i.filename), "rb").read() if i.filename in new else info.encode() if i.filename == "mcmod.info" else a.read(i.filename)
                b.writestr(zipfile.ZipInfo(i.filename, (2020, 1, 1, 0, 0, 0)), data, zipfile.ZIP_DEFLATED)
            for n, f in new.items():
                b.writestr(zipfile.ZipInfo(n, (2020, 1, 1, 0, 0, 0)), open(f, "rb").read(), zipfile.ZIP_DEFLATED)
            b.write(os.path.join(HERE, "README.md"), "README-OpenClient-Vulkan.md")
    print(os.path.basename(name), os.path.getsize(name))


main()
