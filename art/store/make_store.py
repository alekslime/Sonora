"""Play Store graphics for Spindle.

    python -I art/store/make_store.py <banner-frame.png> <screenshot-dir>

Writes into art/store/:
  icon-512.png          hi-res icon (copied from art/sonora-icon-512.png)
  feature-1024x500.png  feature graphic: the banner on the brand background
  phone-N.png           1080x1920 screenshots with a caption above each,
                        inside Play's 2:1 limit (raw 1080x2340 is not)
"""
import shutil
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "art" / "store"
FONTS = ROOT / "app" / "src" / "main" / "res" / "font"
NIGHT = (18, 17, 16)
INK = (242, 236, 226)
DIM = (173, 165, 152)
ORANGE = (228, 87, 46)

SHOTS = [
    ("home", "Your music, offline", "Everything on your phone. No account, no internet."),
    ("player", "Built around the record", "Big covers, crossfade, gapless and ReplayGain."),
    ("album", "Albums like vinyl", "Side A, side B and the record sliding out."),
    ("toolartists", "Find it in a second", "Songs, albums, artists, folders and playlists."),
    ("studio", "Tune it for your car", "10-band EQ and a boost up to +30 dB."),
    ("sleep", "Fall asleep to it", "A timer that fades out at a time, a song or an album."),
]


def font(name, size):
    return ImageFont.truetype(str(FONTS / name), size)


def feature(banner_path):
    banner = Image.open(banner_path).convert("RGB")
    bg = banner.getpixel((4, 4))
    canvas = Image.new("RGB", (1024, 500), bg)
    scale = 1024 / banner.width
    fitted = banner.resize((1024, round(banner.height * scale)), Image.LANCZOS)
    canvas.paste(fitted, (0, (500 - fitted.height) // 2))
    canvas.save(OUT / "feature-1024x500.png")


def rounded(im, radius):
    mask = Image.new("L", im.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, im.width - 1, im.height - 1), radius, fill=255)
    out = Image.new("RGBA", im.size)
    out.paste(im, (0, 0), mask)
    return out


def phone(src, title, sub, index):
    W, H = 1080, 1920
    canvas = Image.new("RGB", (W, H), NIGHT)
    d = ImageDraw.Draw(canvas)
    d.text((W / 2, 120), title, font=font("barlow_bold.ttf", 76), fill=INK, anchor="mm")
    d.text((W / 2, 196), sub, font=font("barlow_medium.ttf", 36), fill=DIM, anchor="mm")
    d.rounded_rectangle((W / 2 - 40, 240, W / 2 + 40, 246), 3, fill=ORANGE)
    shot = Image.open(src).convert("RGB")
    top = 290
    h = H - top - 40
    w = round(shot.width * h / shot.height)
    shot = rounded(shot.resize((w, h), Image.LANCZOS), 44)
    canvas.paste(shot, ((W - w) // 2, top), shot)
    canvas.save(OUT / f"phone-{index}.png")


def main():
    banner, shots = Path(sys.argv[1]), Path(sys.argv[2])
    OUT.mkdir(parents=True, exist_ok=True)
    shutil.copy(ROOT / "art" / "sonora-icon-512.png", OUT / "icon-512.png")
    feature(banner)
    for i, (name, title, sub) in enumerate(SHOTS, start=1):
        phone(shots / f"{name}.png", title, sub, i)


if __name__ == "__main__":
    main()
