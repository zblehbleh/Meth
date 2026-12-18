"""Check that a release build still works with the Spotify extension.

The extension (spotify.kxt) runs on the app's own classes. A release build shrinks the app with
R8, which may rename an app class or change its methods' shape; the extension still calls the old
names and fails with NoSuchMethodError, so Spotify silently disappears (see DECISIONS.md D31).

This script lists every app class and method the extension calls (from its dex files) and checks
each against the release build's R8 mapping. Run after a release build:

    python scripts/check_extension_release.py [flavor]      # flavor: prod (default) or dev

Exit 0 = safe. Exit 1 = lists what broke; add a -keep rule in app/proguard-rules.pro.
"""
import os
import re
import subprocess
import sys
import zipfile
import glob
import tempfile

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
flavor = sys.argv[1] if len(sys.argv) > 1 else "prod"
mapping = os.path.join(ROOT, f"app/build/outputs/mapping/{flavor}Release/mapping.txt")
kxt = os.path.join(ROOT, "extension-spotify/build/outputs/extension/spotify.kxt")
sdk = os.environ.get("ANDROID_HOME") or os.path.join(os.environ.get("LOCALAPPDATA", ""), "Android", "Sdk")
dexdump = sorted(glob.glob(os.path.join(sdk, "build-tools", "*", "dexdump*")))
for path in (mapping, kxt):
    if not os.path.exists(path):
        sys.exit(f"missing {path} (build the release APK and the extension first)")
if not dexdump:
    sys.exit("dexdump not found under ANDROID_HOME/build-tools")

# App packages the extension may use. Its own code and its bundled libraries are not checked.
APP = ("com/meth/music/", "kotlinx/", "okhttp3/", "okio/")
call = re.compile(r"L((?:" + "|".join(re.escape(p) for p in APP) + r")[^;]*);\.([A-Za-z0-9_$<>]+):\(([^)]*)\)")
defined_re = re.compile(r"Class descriptor\s*:\s*'L([^;]+);'")

wanted, defined = set(), set()
with tempfile.TemporaryDirectory() as tmp:
    with zipfile.ZipFile(kxt) as z:
        for name in z.namelist():
            if re.fullmatch(r"classes\d*\.dex", name):
                z.extract(name, tmp)
    for dex in glob.glob(os.path.join(tmp, "classes*.dex")):
        out = subprocess.run([dexdump[-1], "-d", dex], capture_output=True, text=True, errors="replace").stdout
        defined.update(m.group(1) for m in defined_re.finditer(out))
        wanted.update((m.group(1), m.group(2)) for m in call.finditer(out))

wanted = {(c.replace("/", "."), m) for c, m in wanted if c not in defined}

# Parse the mapping. A method is safe when one of its lines still maps it to its own name and that
# line has no residual (changed) signature. Lines mapping it to another name are inlined copies.
classes, seen, same, reshaped = {}, {}, {}, {}
current = None
last = None
for line in open(mapping, encoding="utf-8"):
    if not line.startswith(" "):
        last = None
        if " -> " in line:
            a, b = line.rstrip(":\n").split(" -> ")
            classes[a], current = b, a
        continue
    if current is None:
        continue
    text = line.strip()
    m = re.match(r"(?:\d+:\d+:)?\S+ (\S+?)\(.*\)(?::\d+(?::\d+)?)? -> (\S+)$", text)
    if m:
        name, target = m.group(1), m.group(2)
        last = None
        if "." in name:
            continue  # a frame inlined from another class
        seen.setdefault(current, set()).add(name)
        if name == target:
            same.setdefault(current, set()).add(name)
            last = name
    elif "residualsignature" in text and last:
        reshaped.setdefault(current, set()).add(last)

problems = []
for cls, method in sorted(wanted):
    if cls not in classes:
        problems.append(f"{cls}: removed from the app")
    elif classes[cls] != cls:
        problems.append(f"{cls}: renamed to {classes[cls]}")
    elif method in reshaped.get(cls, ()):
        problems.append(f"{cls}.{method}: parameters changed")
    elif method in seen.get(cls, ()) and method not in same.get(cls, ()):
        problems.append(f"{cls}.{method}: renamed or removed")

print(f"{len(wanted)} app methods called by the extension, {flavor}Release mapping")
if problems:
    print("BROKEN, add -keep rules in app/proguard-rules.pro:")
    for p in sorted(set(problems)):
        print("  " + p)
    sys.exit(1)
print("OK: the extension will work with this release build")
