"""Generates the Play Store graphics (icon 512x512, feature graphic 1024x500) and the legacy launcher PNG.
Run:  python3 make_assets.py   (needs Pillow)"""
from PIL import Image, ImageChops, ImageDraw, ImageFont
import os

TEAL, YEL, PINK, ORG, GRN, RED, BLUE = "#26C6A6", "#FFB300", "#EC407A", "#FB8C00", "#7CB342", "#E53935", "#42A5F5"
SS = 3  # supersampling for smooth edges


def gradient(w, h, top, bottom):
    img = Image.new("RGB", (w, h), top)
    px = img.load()
    t = tuple(int(top[i:i + 2], 16) for i in (1, 3, 5))
    b = tuple(int(bottom[i:i + 2], 16) for i in (1, 3, 5))
    for y in range(h):
        k = y / (h - 1)
        c = tuple(int(t[i] + (b[i] - t[i]) * k) for i in range(3))
        for x in range(w):
            px[x, y] = c
    return img


def tube(img, x, y, w, h, layers, lift=0):
    """Draw one glass tube with colour layers (bottom -> top). Coordinates already scaled."""
    y -= lift
    r = w // 2
    size = img.size
    mask = Image.new("L", size, 0)
    ImageDraw.Draw(mask).rounded_rectangle([x, y, x + w, y + h], radius=r, fill=255, corners=(False, False, True, True))
    # faint glass tint
    img.paste((255, 255, 255), (0, 0), mask.point(lambda v: 38 if v else 0))
    # colour layers, clipped to the tube
    fill = Image.new("RGB", size, (0, 0, 0))
    fd = ImageDraw.Draw(fill)
    lm = Image.new("L", size, 0)
    ld = ImageDraw.Draw(lm)
    layer_h = (h - r // 3) // 4
    bottom = y + h
    for i, col in enumerate(layers):
        top = bottom - layer_h * (i + 1)
        low = bottom - layer_h * i + (r if i == 0 else 0)
        fd.rectangle([x, top, x + w, low], fill=col)
        ld.rectangle([x, top, x + w, low], fill=255)
    img.paste(fill, (0, 0), ImageChops.multiply(mask, lm))
    # outline = outer shape minus inner shape
    lw = max(3, w // 14)
    inner = Image.new("L", size, 0)
    ImageDraw.Draw(inner).rounded_rectangle([x + lw, y + lw, x + w - lw, y + h - lw], radius=max(1, r - lw), fill=255,
                                            corners=(False, False, True, True))
    ring = Image.composite(Image.new("L", size, 0), mask, inner)
    img.paste((255, 255, 255), (0, 0), ring)
    # highlight strip
    d = ImageDraw.Draw(img)
    hx = x + w // 5
    d.rounded_rectangle([hx, y + h // 12, hx + max(4, w // 12), y + h * 2 // 3], radius=max(2, w // 24),
                        fill=(255, 255, 255))


def tubes_scene(size, positions, tw, th, sets, lifts, scale_bg=None, bg=("#3A2A82", "#1B1245")):
    s = size[0] * SS, size[1] * SS
    img = gradient(s[0], s[1], *bg)
    for (px, py), layers, lift in zip(positions, sets, lifts):
        tube(img, px * SS, py * SS, tw * SS, th * SS, layers, lift * SS)
    return img.resize(size, Image.LANCZOS)


def icon512():
    pos = [(98, 120), (210, 120), (322, 120)]
    sets = [[TEAL, YEL, PINK], [ORG, GRN, ORG], [BLUE, RED, YEL]]
    return tubes_scene((512, 512), pos, 92, 280, sets, [0, 34, 0])


def feature():
    w, h = 1024, 500
    img = gradient(w * SS, h * SS, "#2A1B5E", "#0E7490")
    pos = [(560, 90), (665, 70), (770, 90), (875, 70)]
    sets = [[TEAL, YEL, PINK, ORG], [GRN, RED, GRN], [BLUE, ORG, YEL, RED], [PINK, TEAL, BLUE]]
    for (px, py), layers in zip(pos, sets):
        tube(img, px * SS, py * SS, 86 * SS, 330 * SS, layers)
    img = img.resize((w, h), Image.LANCZOS)
    d = ImageDraw.Draw(img)
    bold = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 104)
    reg = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 40)
    d.text((56, 130), "TUBE", font=bold, fill="white")
    d.text((56, 236), "TINT", font=bold, fill="#FFD54F")
    d.text((60, 372), "Pour. Sort. Relax.", font=reg, fill="#E0F2F1")
    return img


here = os.path.dirname(os.path.abspath(__file__))
ic = icon512()
ic.save(os.path.join(here, "icon_512.png"))
feature().save(os.path.join(here, "feature_graphic_1024x500.png"))

# legacy launcher icon (Android 7.x), rounded square
leg = ic.resize((192, 192), Image.LANCZOS).convert("RGBA")
m = Image.new("L", (192, 192), 0)
ImageDraw.Draw(m).rounded_rectangle([0, 0, 191, 191], radius=40, fill=255)
leg.putalpha(m)
res = os.path.join(here, "..", "app", "src", "main", "res", "mipmap-xxxhdpi")
os.makedirs(res, exist_ok=True)
leg.save(os.path.join(res, "ic_launcher.png"))
print("done")
