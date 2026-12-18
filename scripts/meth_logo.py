"""Turns the METH skull SVG into Android vector drawables (colour + one-colour)."""
import math, re, sys, io, os
import xml.etree.ElementTree as ET

src, root = sys.argv[1], sys.argv[2]
ns = "{http://www.w3.org/2000/svg}"
svg = ET.parse(src).getroot()
VX, VY, VW, VH = [float(v) for v in svg.get("viewBox").split()]

def ellipse_path(cx, cy, rx, ry, rot=0.0, n=48):
    """An ellipse as a closed polygon, rotated by rot degrees about its centre."""
    a = math.radians(rot)
    pts = []
    for i in range(n):
        t = 2 * math.pi * i / n
        x, y = rx * math.cos(t), ry * math.sin(t)
        pts.append((cx + x * math.cos(a) - y * math.sin(a), cy + x * math.sin(a) + y * math.cos(a)))
    return "M" + " L".join(f"{x:.1f},{y:.1f}" for x, y in pts) + "Z"

def rotation(el):
    m = re.search(r"rotate\(([-\d.]+)", el.get("transform", ""))
    return float(m.group(1)) if m else 0.0

# (fill, d, stroked)
shapes = []
def walk(node, stroked):
    for el in node:
        tag = el.tag.replace(ns, "")
        s = stroked if el.get("stroke") is None else el.get("stroke") != "none"
        if tag == "g":
            walk(el, s)
        elif tag == "path":
            shapes.append((el.get("fill"), el.get("d"), s))
        elif tag == "ellipse":
            d = ellipse_path(float(el.get("cx")), float(el.get("cy")), float(el.get("rx")), float(el.get("ry")), rotation(el))
            shapes.append((el.get("fill"), d, s))
walk(svg, False)
outer = svg.find(ns + "g")
STROKE, STROKE_W = outer.get("stroke"), outer.get("stroke-width")

def color_paths(indent):
    out = []
    for fill, d, stroked in shapes:
        attrs = [f'android:fillColor="{fill.upper()}"', f'android:pathData="{d}"']
        if stroked:
            attrs += [f'android:strokeColor="{STROKE.upper()}"', f'android:strokeWidth="{STROKE_W}"',
                      'android:strokeLineJoin="round"', 'android:strokeLineCap="round"']
        out.append(indent + "<path " + (" ".join(attrs)) + " />")
    return "\n".join(out)

DARK = "#080709"
def mono_paths(indent, color="#FFFFFFFF"):
    """Silhouette: every shape but the eye/nose holes in one colour; holes cut by even-odd."""
    body_d = [d for f, d, s in shapes if f.lower() == "#fff8e5"][0]
    holes = [d for f, d, s in shapes if f.lower() == DARK and "Z" in d.upper() and d is not shapes[0][1]]
    rest = [d for f, d, s in shapes if f.lower() not in ("#fff8e5", "#d5cdbb") and f.lower() != DARK]
    band = shapes[0][1]
    out = [f'{indent}<path android:fillColor="{color}" android:pathData="{band}" />']
    out += [f'{indent}<path android:fillColor="{color}" android:pathData="{d}" />' for d in rest]
    out.append(f'{indent}<path android:fillColor="{color}" android:fillType="evenOdd" android:pathData="{body_d} {" ".join(holes)}" />')
    return "\n".join(out)

HEAD = '<?xml version="1.0" encoding="utf-8"?>\n<!-- METH logo (skull with headphones), from the owner\'s skull-studio-head.svg. Made by a script; edit the SVG, not this. -->\n'

def vector(w, h, vw, vh, body):
    return (HEAD + f'<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
            f'    android:width="{w}dp" android:height="{h}dp"\n'
            f'    android:viewportWidth="{vw}" android:viewportHeight="{vh}">\n{body}\n</vector>\n')

def placed(scale, inner, vw=VW, vh=VH):
    """The art (in SVG coordinates) scaled about the middle of a vw x vh viewport."""
    dx = (vw - VW) / 2 - VX
    dy = (vh - VH) / 2 - VY
    return (f'    <group android:pivotX="{vw/2}" android:pivotY="{vh/2}" android:scaleX="{scale}" android:scaleY="{scale}">\n'
            f'        <group android:translateX="{dx}" android:translateY="{dy}">\n{inner}\n        </group>\n    </group>')

def write(path, text):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    io.open(path, "w", encoding="utf-8", newline="\n").write(text)
    print("wrote", path)

R = root + "/app/src/main/res/drawable/"
# Launcher: art inside the 66dp safe circle of a 108dp icon.
write(R + "ic_launcher_foreground.xml", vector(108, 108, VW, VH, placed(0.64, color_paths("            "))))
write(R + "ic_launcher_monochrome.xml", vector(108, 108, VW, VH, placed(0.64, mono_paths("            "))))
write(R + "ic_launcher_background.xml", HEAD + '''<vector xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:aapt="http://schemas.android.com/aapt"
    android:width="108dp" android:height="108dp"
    android:viewportWidth="108" android:viewportHeight="108">
    <path android:pathData="M0,0h108v108h-108z">
        <aapt:attr name="android:fillColor">
            <gradient android:type="linear" android:startX="0" android:startY="0" android:endX="108" android:endY="108">
                <item android:color="#FF8B5CD6" android:offset="0.0" />
                <item android:color="#FF3F1F73" android:offset="1.0" />
            </gradient>
        </aapt:attr>
    </path>
</vector>
''')
# Notification: white silhouette filling the 24dp canvas.
write(R + "ic_notification_logo.xml", vector(24, 24, VW, VH, placed(1.0, mono_paths("            "))))
# In-app mark: same 730 x 484 box the old wordmark had, so every caller keeps its size.
mark = vector(28, 18, 730, 484, placed(484 / VH, mono_paths("            "), 730, 484))
write(R + "ic_logo.xml", mark)
write(root + "/sharedUi/src/commonMain/composeResources/drawable/ic_logo.xml", mark)
