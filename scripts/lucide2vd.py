"""Convert Lucide SVG icons (ISC) to Android vector drawables with a lighter stroke."""
import re, sys, xml.etree.ElementTree as ET
from pathlib import Path

STROKE = "1.6"
NS = "{http://www.w3.org/2000/svg}"

def f(v): return float(v)
def circle(cx, cy, r): return f"M{cx-r},{cy}a{r},{r} 0 1,0 {2*r},0a{r},{r} 0 1,0 {-2*r},0"
def ellipse(cx, cy, rx, ry): return f"M{cx-rx},{cy}a{rx},{ry} 0 1,0 {2*rx},0a{rx},{ry} 0 1,0 {-2*rx},0"
def rect(x, y, w, h, rx, ry):
    if rx == 0 and ry == 0: return f"M{x},{y}h{w}v{h}h{-w}z"
    rx = rx or ry; ry = ry or rx
    return (f"M{x+rx},{y}h{w-2*rx}a{rx},{ry} 0 0 1 {rx},{ry}v{h-2*ry}a{rx},{ry} 0 0 1 {-rx},{ry}"
            f"h{-(w-2*rx)}a{rx},{ry} 0 0 1 {-rx},{-ry}v{-(h-2*ry)}a{rx},{ry} 0 0 1 {rx},{-ry}z")
def pts(s): 
    n = [float(x) for x in re.split(r"[ ,]+", s.strip())]
    return list(zip(n[0::2], n[1::2]))

def convert(svg: Path) -> str:
    root = ET.parse(svg).getroot()
    paths = []
    for el in root.iter():
        tag = el.tag.replace(NS, ""); a = el.attrib
        if tag == "path": d = a["d"]
        elif tag == "circle": d = circle(f(a["cx"]), f(a["cy"]), f(a["r"]))
        elif tag == "ellipse": d = ellipse(f(a["cx"]), f(a["cy"]), f(a["rx"]), f(a["ry"]))
        elif tag == "rect": d = rect(f(a.get("x", 0)), f(a.get("y", 0)), f(a["width"]), f(a["height"]), f(a.get("rx", 0)), f(a.get("ry", 0)))
        elif tag == "line": d = f"M{a['x1']},{a['y1']}L{a['x2']},{a['y2']}"
        elif tag in ("polyline", "polygon"):
            p = pts(a["points"]); d = "M" + "L".join(f"{x},{y}" for x, y in p) + ("z" if tag == "polygon" else "")
        else: continue
        paths.append(d)
    body = "\n".join(
        f'    <path android:pathData="{d}" android:strokeColor="#FF000000" android:strokeWidth="{STROKE}" '
        f'android:strokeLineCap="round" android:strokeLineJoin="round" android:fillColor="#00000000"/>' for d in paths)
    return ('<?xml version="1.0" encoding="utf-8"?>\n<!-- Lucide icon (ISC licence), converted for Quire -->\n'
            '<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="24dp" android:height="24dp" '
            'android:viewportWidth="24" android:viewportHeight="24" android:autoMirrored="false">\n' + body + "\n</vector>\n")

if __name__ == "__main__":
    src, dst = Path(sys.argv[1]), Path(sys.argv[2]); dst.mkdir(parents=True, exist_ok=True)
    for spec in sys.argv[3:]:
        lucide, name = (spec.split(":") + [spec])[:2]
        (dst / f"quire_ic_{name.replace('-', '_')}.xml").write_text(convert(src / f"{lucide}.svg"))
        print("ok", name)
