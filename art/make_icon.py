"""Writes the Sound sun as Android vector drawables plus PNG exports.

Usage (needs cairosvg and pillow):
    python art/make_icon.py app/src/main/res art art
"""
import math, sys
sys.path.insert(0, sys.argv[3])
from sound_sun import geometry, icon_svg, mark_svg, render, masked, DEFS, C

res = sys.argv[1]
art = sys.argv[2]

G = geometry("smooth", 24, r0=150, lmin=78, lmax=205, width=36, core=104)
SCALE = 0.8
K = SCALE * 108 / 1024          # mark space -> 108dp viewport
KG = 108 / 1024                 # unscaled (glow, background)

def m(v):
    return 54 + (v - 512) * K

def g(v):
    return 54 + (v - 512) * KG

def f(v):
    return f"{v:.2f}".rstrip("0").rstrip(".")

def circle(cx, cy, r):
    return f"M{f(cx - r)},{f(cy)} a{f(r)},{f(r)} 0 1,0 {f(2 * r)},0 a{f(r)},{f(r)} 0 1,0 {f(-2 * r)},0 Z"

def ellipse(cx, cy, rx, ry):
    return f"M{f(cx - rx)},{f(cy)} a{f(rx)},{f(ry)} 0 1,0 {f(2 * rx)},0 a{f(rx)},{f(ry)} 0 1,0 {f(-2 * rx)},0 Z"

HEAD = '''<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:aapt="http://schemas.android.com/aapt"
    android:width="{w}dp"
    android:height="{w}dp"
    android:viewportWidth="{w}"
    android:viewportHeight="{w}">
'''

def bars_path(mapf):
    return " ".join(f"M{f(mapf(x0))},{f(mapf(y0))} L{f(mapf(x1))},{f(mapf(y1))}" for x0, y0, x1, y1 in G["bars"])

background = HEAD.format(w=108) + f'''    <!-- Sound sun backdrop: deep violet to plum, with a magenta glow behind the sun. -->
    <path android:pathData="M0,0 H108 V108 H0 Z">
        <aapt:attr name="android:fillColor">
            <gradient android:type="linear"
                android:startX="{f(205 * KG)}" android:startY="0"
                android:endX="{f(819 * KG)}" android:endY="108">
                <item android:offset="0" android:color="#FF1E1745" />
                <item android:offset="1" android:color="#FF3D1744" />
            </gradient>
        </aapt:attr>
    </path>
    <path android:pathData="{circle(54, 54, 360 * KG)}">
        <aapt:attr name="android:fillColor">
            <gradient android:type="radial"
                android:centerX="54" android:centerY="54"
                android:gradientRadius="{f(360 * KG)}">
                <item android:offset="0" android:color="#73E2489C" />
                <item android:offset="1" android:color="#00E2489C" />
            </gradient>
        </aapt:attr>
    </path>
</vector>
'''

foreground = HEAD.format(w=108) + f'''    <!-- Sound sun: a ring of waveform bars around a glass core.
         Generated from the same geometry as the approved preview. -->
    <path
        android:strokeWidth="{f(G["width"] * K)}"
        android:strokeLineCap="round"
        android:pathData="{bars_path(m)}">
        <aapt:attr name="android:strokeColor">
            <gradient android:type="linear"
                android:startX="{f(m(260))}" android:startY="{f(m(260))}"
                android:endX="{f(m(764))}" android:endY="{f(m(764))}">
                <item android:offset="0" android:color="#FF9A8CFF" />
                <item android:offset="0.55" android:color="#FFE2489C" />
                <item android:offset="1" android:color="#FFFF6A3D" />
            </gradient>
        </aapt:attr>
    </path>
    <path android:pathData="{circle(54, 54, G["core"] * K)}">
        <aapt:attr name="android:fillColor">
            <gradient android:type="radial"
                android:centerX="{f(m(480))}" android:centerY="{f(m(470))}"
                android:gradientRadius="{f(130 * K)}">
                <item android:offset="0" android:color="#FFFFFFFF" />
                <item android:offset="0.7" android:color="#FFF3EEFF" />
                <item android:offset="1" android:color="#FFD9CCFF" />
            </gradient>
        </aapt:attr>
    </path>
    <path
        android:fillColor="#B3FFFFFF"
        android:pathData="{ellipse(m(482), m(470), 46 * K, 26 * K)}" />
</vector>
'''

monochrome = HEAD.format(w=108) + f'''    <!-- Themed-icon layer: the same sun in one colour (the system tints it). -->
    <path
        android:strokeColor="#FFFFFFFF"
        android:strokeWidth="{f(G["width"] * K)}"
        android:strokeLineCap="round"
        android:pathData="{bars_path(m)}" />
    <path android:fillColor="#FFFFFFFF" android:pathData="{circle(54, 54, G["core"] * K)}" />
</vector>
'''

# Notification glyph: 24dp, fewer and bolder bars so it reads at status-bar size.
NB = 12
nbars = []
for i in range(NB):
    a = 2 * math.pi * i / NB - math.pi / 2
    t = 2 * math.pi * i / NB
    v = 0.55 + 0.25 * math.sin(3 * t + 0.6) + 0.2 * math.sin(5 * t + 1.9)
    L = 3.2 + 3.6 * min(1, max(0.2, v))
    r0 = 5.6
    nbars.append(f"M{f(12 + r0 * math.cos(a))},{f(12 + r0 * math.sin(a))} L{f(12 + (r0 + L) * math.cos(a))},{f(12 + (r0 + L) * math.sin(a))}")
notification = '''<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp"
    android:height="24dp"
    android:viewportWidth="24"
    android:viewportHeight="24"
    android:tint="#FFFFFF">
    <!-- SONORA sound sun, single colour for the status bar. -->
    <path
        android:strokeColor="#FFFFFFFF"
        android:strokeWidth="1.7"
        android:strokeLineCap="round"
        android:pathData="''' + " ".join(nbars) + f'''" />
    <path android:fillColor="#FFFFFFFF" android:pathData="{circle(12, 12, 3.6)}" />
</vector>
'''

for name, text in [("ic_launcher_background", background), ("ic_launcher_foreground", foreground),
                   ("ic_launcher_monochrome", monochrome), ("ic_notification", notification)]:
    open(f"{res}/drawable/{name}.xml", "w").write(text)

# PNG exports: store icon (full square, 512) and a round preview.
full = render(icon_svg(G), 1536)
inset = int(1536 * 18 / 108)
store = full.crop((inset, inset, 1536 - inset, 1536 - inset)).resize((512, 512))
store.save(f"{art}/sonora-icon-512.png")
masked(full).resize((256, 256)).save(f"{art}/sonora-icon-round.png")
print("written")
