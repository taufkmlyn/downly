#!/usr/bin/env python3
"""Generate Downly launcher/adaptive/splash/header icons from reference art.
Source: docs/reference/downly-icon.png (1254x1254, rounded square on black)."""
from PIL import Image, ImageFilter, ImageDraw
import os

ROOT = os.path.join(os.path.dirname(__file__), "..")
SRC = os.path.join(ROOT, "docs/reference/downly-icon.png")
RES = os.path.join(ROOT, "app/src/main/res")
BBOX = (131, 125, 1123, 1123)  # detected non-black rounded square

src = Image.open(SRC).convert("RGB")
art = src.crop(BBOX)  # 992x998 rounded-square art, black corners
# square it
side = max(art.size)
sq = Image.new("RGB", (side, side), (10, 4, 24))
sq.paste(art, ((side - art.width) // 2, (side - art.height) // 2))
art = sq

def rounded_alpha(img, radius_frac=0.225):
    """RGBA with transparent corners matching the art's rounded square."""
    img = img.convert("RGBA")
    m = Image.new("L", img.size, 0)
    ImageDraw.Draw(m).rounded_rectangle(
        [0, 0, img.width - 1, img.height - 1],
        radius=int(img.width * radius_frac), fill=255)
    img.putalpha(m)
    return img

def fill_corners(img):
    """Full-bleed: fill only pixels OUTSIDE the rounded-square mask with a
    blurred copy, so black corners become purple ambience, art untouched."""
    mask = Image.new("L", img.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle(
        [0, 0, img.width - 1, img.height - 1],
        radius=int(img.width * 0.225), fill=255)
    blurred = img.filter(ImageFilter.GaussianBlur(60))
    return Image.composite(img, blurred, mask)

full = fill_corners(art)              # full-bleed square
rounded = rounded_alpha(art)          # transparent corners

# --- legacy mipmaps (48dp base) ---
for name, px in [("mdpi", 48), ("hdpi", 72), ("xhdpi", 96),
                 ("xxhdpi", 144), ("xxxhdpi", 192)]:
    d = os.path.join(RES, f"mipmap-{name}")
    os.makedirs(d, exist_ok=True)
    full.resize((px, px), Image.LANCZOS).save(os.path.join(d, "ic_launcher.png"))
    # round: circle mask of rounded art
    r = rounded.resize((px, px), Image.LANCZOS)
    m = Image.new("L", (px, px), 0)
    ImageDraw.Draw(m).ellipse([0, 0, px - 1, px - 1], fill=255)
    r.putalpha(m)
    r.save(os.path.join(d, "ic_launcher_round.png"))

# --- adaptive layers (432px = 108dp @4x) ---
# background: blurred/darkened full art (purple waves, no readable logo)
bg = full.resize((432, 432), Image.LANCZOS).filter(ImageFilter.GaussianBlur(28))
bg = Image.blend(bg, Image.new("RGB", bg.size, (24, 8, 48)), 0.35)
bg.save(os.path.join(RES, "drawable/ic_launcher_background.png"))
# foreground: whole rounded art inside 66% safe zone -> D+text never clipped
fg = Image.new("RGBA", (432, 432), (0, 0, 0, 0))
inner = rounded.resize((300, 300), Image.LANCZOS)
fg.paste(inner, (66, 66), inner)
fg.save(os.path.join(RES, "drawable/ic_launcher_foreground.png"))
# monochrome: white silhouette of D mark (bright pixels of D region)
dmark = art.crop((int(side*0.24), int(side*0.13), int(side*0.88), int(side*0.58)))
gray = dmark.convert("L").point(lambda v: 255 if v > 110 else 0)
gray = gray.filter(ImageFilter.MaxFilter(5))
mono = Image.new("RGBA", (432, 432), (0, 0, 0, 0))
sil = Image.new("RGBA", gray.size, (255, 255, 255, 255))
sil.putalpha(gray)
sil = sil.resize((280, int(280 * sil.height / sil.width)), Image.LANCZOS)
mono.paste(sil, ((432 - sil.width)//2, (432 - sil.height)//2), sil)
mono.save(os.path.join(RES, "drawable/ic_launcher_monochrome.png"))

# --- splash + in-app header ---
d = os.path.join(RES, "drawable-nodpi")
os.makedirs(d, exist_ok=True)
rounded.resize((512, 512), Image.LANCZOS).save(os.path.join(d, "downly_splash_icon.png"))
rounded.resize((384, 384), Image.LANCZOS).save(os.path.join(d, "downly_logo.png"))
print("icons generated")
