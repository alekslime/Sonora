"""Sound sun: the chosen SONORA mark. One geometry feeds the SVG previews
and the Android vector drawables, so what is approved is what ships."""
import io, math, sys
import cairosvg
from PIL import Image, ImageDraw, ImageFont

S = 1024
C = 512

# Rhythm presets: bar length factor (0..1) per bar index.
def rhythm(kind, n):
    out = []
    for i in range(n):
        t = 2 * math.pi * i / n
        if kind == "uneven":
            out.append([0.55, 0.8, 1.0, 0.7, 0.9, 0.6, 1.0, 0.75][i % 8])
        elif kind == "smooth":
            v = 0.5 + 0.28 * math.sin(3 * t + 0.6) + 0.22 * math.sin(5 * t + 1.9)
            out.append(min(1.0, max(0.25, v)))
        elif kind == "beat":
            v = 0.45 + 0.55 * (0.5 + 0.5 * math.cos(4 * t)) ** 2 + 0.12 * math.sin(9 * t)
            out.append(min(1.0, max(0.3, v)))
    return out

def geometry(kind="smooth", n=24, r0=158, lmin=70, lmax=168, width=32, core=100):
    bars = []
    f = rhythm(kind, n)
    for i in range(n):
        a = 2 * math.pi * i / n - math.pi / 2
        L = lmin + (lmax - lmin) * f[i]
        bars.append((C + r0 * math.cos(a), C + r0 * math.sin(a),
                     C + (r0 + L) * math.cos(a), C + (r0 + L) * math.sin(a)))
    return dict(bars=bars, width=width, core=core)

DEFS = '''
<linearGradient id="bg" gradientUnits="userSpaceOnUse" x1="205" y1="0" x2="819" y2="1024">
  <stop offset="0" stop-color="#1E1745"/><stop offset="1" stop-color="#3D1744"/>
</linearGradient>
<radialGradient id="glow" gradientUnits="userSpaceOnUse" cx="512" cy="512" r="360">
  <stop offset="0" stop-color="#E2489C" stop-opacity="0.45"/><stop offset="1" stop-color="#E2489C" stop-opacity="0"/>
</radialGradient>
<linearGradient id="energy" gradientUnits="userSpaceOnUse" x1="260" y1="260" x2="764" y2="764">
  <stop offset="0" stop-color="#9A8CFF"/><stop offset="0.55" stop-color="#E2489C"/><stop offset="1" stop-color="#FF6A3D"/>
</linearGradient>
<radialGradient id="core" gradientUnits="userSpaceOnUse" cx="480" cy="470" r="130">
  <stop offset="0" stop-color="#FFFFFF"/><stop offset="0.7" stop-color="#F3EEFF"/><stop offset="1" stop-color="#D9CCFF"/>
</radialGradient>
'''

def mark_svg(g, mono=False, scale=0.8):
    stroke = "#FFFFFF" if mono else "url(#energy)"
    lines = "".join(
        f'<line x1="{x0:.1f}" y1="{y0:.1f}" x2="{x1:.1f}" y2="{y1:.1f}" stroke="{stroke}" '
        f'stroke-width="{g["width"]}" stroke-linecap="round"/>' for x0, y0, x1, y1 in g["bars"])
    core = "#FFFFFF" if mono else "url(#core)"
    spec = "" if mono else (f'<ellipse cx="{C - 30}" cy="{C - 42}" rx="46" ry="26" fill="#FFFFFF" fill-opacity="0.7"/>')
    glow = "" if mono else f'<circle cx="{C}" cy="{C}" r="360" fill="url(#glow)"/>'
    return (f'{glow}<g transform="translate({C},{C}) scale({scale}) translate({-C},{-C})">{lines}'
            f'<circle cx="{C}" cy="{C}" r="{g["core"]}" fill="{core}"/>{spec}</g>')

def icon_svg(g, mono=False):
    back = '<rect width="1024" height="1024" fill="#3A3A44"/>' if mono else '<rect width="1024" height="1024" fill="url(#bg)"/>'
    return f'<svg xmlns="http://www.w3.org/2000/svg" width="{S}" height="{S}" viewBox="0 0 {S} {S}"><defs>{DEFS}</defs>{back}{mark_svg(g, mono)}</svg>'

def render(svg_text, size):
    png = cairosvg.svg2png(bytestring=svg_text.encode(), output_width=size, output_height=size)
    return Image.open(io.BytesIO(png)).convert("RGBA")

def masked(img, shape="circle"):
    w = img.size[0]
    inset = int(w * 18 / 108)
    m = Image.new("L", img.size, 0)
    d = ImageDraw.Draw(m)
    if shape == "circle":
        d.ellipse([inset, inset, w - inset, w - inset], fill=255)
    else:
        d.rounded_rectangle([inset, inset, w - inset, w - inset], radius=int(w * 0.16), fill=255)
    out = Image.new("RGBA", img.size, (0, 0, 0, 0))
    out.paste(img, (0, 0), m)
    return out.crop((inset, inset, w - inset, w - inset))

def font(size):
    return ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", size)

if __name__ == "__main__":
    out = sys.argv[1]
    variants = [("uneven", 20), ("smooth", 24), ("beat", 24)]
    sheet = Image.new("RGB", (560 * 3, 470), "#F2F1F7")
    d = ImageDraw.Draw(sheet)
    for i, (kind, n) in enumerate(variants):
        g = geometry(kind, n)
        full = render(icon_svg(g), 1080)
        x0 = i * 560
        big = masked(full).resize((300, 300), Image.LANCZOS)
        sq = masked(full, "squircle").resize((120, 120), Image.LANCZOS)
        mono = masked(render(icon_svg(g, True), 1080)).resize((120, 120), Image.LANCZOS)
        small = masked(full).resize((64, 64), Image.LANCZOS)
        sheet.paste(big, (x0 + 30, 30), big)
        sheet.paste(sq, (x0 + 370, 30), sq)
        sheet.paste(mono, (x0 + 370, 170), mono)
        sheet.paste(small, (x0 + 398, 310), small)
        d.text((x0 + 30, 360), f"{i + 1}  {kind} · {n} bars", fill="#111", font=font(28))
    sheet.save(f"{out}/sun_variants.png")
    print("ok")
