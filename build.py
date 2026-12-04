"""Builds supersonic-d3d12-<version>.jar (one jar for every supported Minecraft version).

The jar contains no Minecraft code, only a shim for LWJGL's OpenGL classes, so the same file works on
1.21 - 1.21.11 and 26.1 - 26.4. Needs a JDK 21+ (javac) and the LWJGL OpenGL jar.

  python build.py                       downloads LWJGL from Maven Central
  python build.py --lwjgl a.jar b.jar   uses jars you already have
"""
import argparse
import shutil
import subprocess
import sys
import urllib.request
import zipfile
from pathlib import Path

ROOT = Path(__file__).parent
BUILD = ROOT / "build"
VERSION = "1.0.0"
LWJGL = "3.3.6"
MAVEN = "https://repo1.maven.org/maven2/org/lwjgl"


def run(cmd):
    print("+", " ".join(map(str, cmd)))
    subprocess.run(list(map(str, cmd)), check=True)


def fetch_lwjgl():
    cache = ROOT / ".cache"
    cache.mkdir(exist_ok=True)
    jars = []
    for art in ("lwjgl", "lwjgl-opengl"):
        dest = cache / f"{art}-{LWJGL}.jar"
        if not dest.is_file():
            urllib.request.urlretrieve(f"{MAVEN}/{art}/{LWJGL}/{art}-{LWJGL}.jar", dest)
        jars.append(dest)
    return jars


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--lwjgl", nargs="*", help="LWJGL jars (lwjgl, lwjgl-opengl)")
    args = ap.parse_args()
    jars = [Path(j) for j in args.lwjgl] if args.lwjgl else fetch_lwjgl()
    cp = ";".join(map(str, jars)) if sys.platform == "win32" else ":".join(map(str, jars))

    shutil.rmtree(BUILD, ignore_errors=True)
    (BUILD / "gen").mkdir(parents=True)
    (BUILD / "tool").mkdir()
    (BUILD / "classes").mkdir()

    run(["javac", "-d", BUILD / "tool", ROOT / "tools" / "ShimGenerator.java"])
    run(["java", "-cp", BUILD / "tool", "ShimGenerator", BUILD / "gen", *jars])

    sources = [str(p) for p in (BUILD / "gen").rglob("*.java")] + [str(p) for p in (ROOT / "src/main/java").rglob("*.java")]
    run(["javac", "--release", "21", "-nowarn", "-cp", cp, "-d", BUILD / "classes", *sources])

    out = ROOT / f"supersonic-d3d12-{VERSION}.jar"
    with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as z:
        z.writestr("META-INF/MANIFEST.MF", "Manifest-Version: 1.0\r\n\r\n")
        for p in (BUILD / "classes").rglob("*.class"):
            z.write(p, p.relative_to(BUILD / "classes").as_posix())
        for p in (ROOT / "src/main/resources").rglob("*"):
            if p.is_file():
                z.write(p, p.relative_to(ROOT / "src/main/resources").as_posix())
    print("built", out, out.stat().st_size // 1024, "KB")


if __name__ == "__main__":
    main()
