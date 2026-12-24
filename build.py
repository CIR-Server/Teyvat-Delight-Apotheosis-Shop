"""Compile with a local, NeoForge-patched Minecraft 1.21.1 development classpath."""
import argparse
import os
from pathlib import Path
import subprocess
import tempfile
import tomllib
import zipfile

here = Path(__file__).resolve().parent
parser = argparse.ArgumentParser()
parser.add_argument("--mods", type=Path, default=os.environ.get("CIR_MODS_DIR"),
                    help="Mod dependency directory (or set CIR_MODS_DIR)")
parser.add_argument("--classpath-file", type=Path, default=os.environ.get("CIR_CLASSPATH_FILE"))
parser.add_argument("--jdk", type=Path, default=os.environ.get("CIR_JDK21") or os.environ.get("JAVA_HOME"))
args = parser.parse_args()
if args.mods is None:
    # Retain support for the original instance/_ops checkout and standalone projects.
    args.mods = next((folder for folder in (here / "mods", here.parents[1] / "mods")
                      if folder.is_dir()), None)
if args.mods is None or not args.mods.is_dir():
    parser.error("Provide --mods pointing to the modpack's mods directory or set CIR_MODS_DIR.")
if not args.classpath_file:
    parser.error("Provide --classpath-file pointing to a NeoForge development classpath.")
def dependency(mask):
    jars = list(args.mods.glob(mask))
    if len(jars) != 1:
        parser.error(f"Expected one {mask} under {args.mods}, found {len(jars)}")
    return str(jars[0])
deps = [dependency(mask) for mask in ("*teyvatdelight-1.2.1.jar", "*Apotheosis-1.21.1-8.9.0.jar", "*ApothicEnchanting-1.21.1-*.jar", "*ApothicAttributes-1.21.1-*.jar", "*Placebo-*.jar")]
classpath = os.pathsep.join(deps + [args.classpath_file.read_text(encoding="utf-8-sig").strip()])
sources = here / "src/main"
assets = sources / "resources"
meta = tomllib.loads((assets / "META-INF/neoforge.mods.toml").read_text(encoding="utf-8"))["mods"][0]
output = here / "build" / "libs" / f"{meta['modId']}-{meta['version']}.jar"
output.parent.mkdir(parents=True, exist_ok=True)
javac = args.jdk / "bin" / ("javac.exe" if os.name == "nt" else "javac") if args.jdk else "javac"
with tempfile.TemporaryDirectory(dir=here / "build") as folder:
    subprocess.run([javac, "-proc:none", "--release", "21", "-encoding", "UTF-8", "-classpath",
                    classpath, "-d", folder, *sorted((sources / "java").rglob("*.java"))], check=True)
    with zipfile.ZipFile(output, "w") as jar:
        def add(name, data):
            entry = zipfile.ZipInfo(name, date_time=(2024, 1, 1, 0, 0, 0))
            jar.writestr(entry, data, compress_type=zipfile.ZIP_DEFLATED, compresslevel=9)
        add("META-INF/MANIFEST.MF", b"Manifest-Version: 1.0\r\nFMLModType: MOD\r\n\r\n")
        for base in (Path(folder), assets):
            for file in sorted(base.rglob("*")):
                if file.is_file():
                    add(file.relative_to(base).as_posix(), file.read_bytes())
print(output)
