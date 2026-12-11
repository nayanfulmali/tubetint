import math
import numpy as np
from PIL import Image, ImageDraw, ImageFont, ImageChops, ImageFilter

SS = 3
S = 512
n = S * SS
k = SS
WHITE = (255, 255, 255, 255)


def hexc(c):
    return tuple(int(c[i:i + 2], 16) for i in (1, 3, 5))


def linear_bg(c1, c2, angle=135):
    a, b = np.array(hexc(c1), float), np.array(hexc(c2), float)
    yy, xx = np.mgrid[0:n, 0:n].astype(float)
    t = math.radians(angle)
    proj = (xx * math.cos(t) + yy * math.sin(t))
    proj = (proj - proj.min()) / (proj.max() - proj.min())
    arr = a[None, None, :] + (b - a)[None, None, :] * proj[:, :, None]
    return Image.fromarray(arr.astype(np.uint8), "RGB").convert("RGBA")


def add_glow(img, cx, cy, radius, alpha=110):
    yy, xx = np.mgrid[0:n, 0:n].astype(float)
    d = np.sqrt((xx - cx * n) ** 2 + (yy - cy * n) ** 2) / (radius * n)
    a = np.clip(1 - d, 0, 1) ** 1.6 * alpha
    glow = np.zeros((n, n, 4), np.uint8)
    glow[:, :, :3] = 255
    glow[:, :, 3] = a.astype(np.uint8)
    img.alpha_composite(Image.fromarray(glow, "RGBA"))


def tube_layer(x, y, w, h, bands, ow=None):
    """Glossy glass tube. bands = colours bottom->top (each band = 1/4 of tube height)."""
    ow = ow or max(6, w // 8)
    r = w // 2
    size = (n, n)
    mask = Image.new("L", size, 0)
    ImageDraw.Draw(mask).rounded_rectangle([x, y, x + w, y + h], radius=r, fill=255, corners=(False, False, True, True))
    lay = Image.new("RGBA", size, (0, 0, 0, 0))
    lay.paste(Image.new("RGBA", size, (255, 255, 255, 60)), (0, 0), mask)
    inner = Image.new("L", size, 0)
    ImageDraw.Draw(inner).rounded_rectangle([x + ow, y + ow, x + w - ow, y + h - ow], radius=max(1, r - ow), fill=255,
                                            corners=(False, False, True, True))
    band_h = (h - r // 2) // 4
    fill = Image.new("RGBA", size, (0, 0, 0, 0))
    fd = ImageDraw.Draw(fill)
    bottom = y + h
    for i, col in enumerate(bands):
        top = bottom - band_h * (i + 1)
        low = bottom - band_h * i + (r if i == 0 else 0)
        fd.rectangle([x, top, x + w, low], fill=col)
        # bright surface line on top of every band
        fd.rectangle([x, top, x + w, top + max(3, band_h // 14)], fill=(255, 255, 255, 120))
    fill.putalpha(ImageChops.multiply(fill.getchannel("A"), inner))
    # darker toward the bottom for depth
    shade = Image.new("RGBA", size, (0, 0, 0, 0))
    sd = ImageDraw.Draw(shade)
    for j in range(40):
        yy = y + h - (h * 0.45) * (1 - j / 40.0)
        sd.rectangle([x, yy, x + w, yy + h], fill=(0, 0, 0, int(70 * (j / 40.0) ** 2)))
    shade.putalpha(ImageChops.multiply(shade.getchannel("A"), ImageChops.multiply(inner, mask)))
    lay.alpha_composite(fill)
    lay.alpha_composite(shade)
    ring = ImageChops.subtract(mask, inner)
    lay.paste(Image.new("RGBA", size, WHITE), (0, 0), ring)
    d = ImageDraw.Draw(lay)
    hx = x + ow + w // 8
    d.rounded_rectangle([hx, y + h // 9, hx + max(7, w // 9), y + h // 2 + h // 8], radius=max(3, w // 18),
                        fill=(255, 255, 255, 200))
    d.ellipse([hx, y + h // 2 + h // 6, hx + max(7, w // 9), y + h // 2 + h // 6 + max(7, w // 9)],
              fill=(255, 255, 255, 170))
    return lay


def shadowed(base, lay, dx=0, dy=14, blur=16, alpha=100):
    sh = Image.new("RGBA", (n, n), (0, 0, 0, 0))
    a = lay.getchannel("A").point(lambda v: min(255, int(v * alpha / 255)))
    sh.putalpha(a)
    sh = sh.filter(ImageFilter.GaussianBlur(blur * k))
    shifted = Image.new("RGBA", (n, n), (0, 0, 0, 0))
    shifted.paste(sh, (dx * k, dy * k))
    base.alpha_composite(shifted)
    base.alpha_composite(lay)


def sparkle(img, cx, cy, r, color=(255, 255, 255, 255)):
    d = ImageDraw.Draw(img)
    t = r * 0.22
    pts = [(cx, cy - r), (cx + t, cy - t), (cx + r, cy), (cx + t, cy + t), (cx, cy + r), (cx - t, cy + t), (cx - r, cy), (cx - t, cy - t)]
    d.polygon(pts, fill=color)


def drop(img, cx, cy, r, color):
    d = ImageDraw.Draw(img)
    d.polygon([(cx, cy - r * 2.1), (cx - r * 0.85, cy - r * 0.35), (cx + r * 0.85, cy - r * 0.35)], fill=color)
    d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=color)
    d.ellipse([cx - r * 0.45, cy - r * 0.55, cx - r * 0.1, cy - r * 0.2], fill=(255, 255, 255, 190))


YEL, PINK, GRN, ORG, BLUE, RED, VIO, TEAL = "#FFD600", "#FF4081", "#00E676", "#FF9100", "#2979FF", "#FF1744", "#7C4DFF", "#00BFA5"


def option1():  # Glossy trio on bright blue
    img = linear_bg("#2962FF", "#00B0FF", 120)
    add_glow(img, 0.5, 0.3, 0.7, 90)
    xs, ys = [50, 196, 342], [128, 100, 128]
    sets = [[GRN, YEL, PINK], [PINK, YEL, GRN], [YEL, ORG, VIO]]
    for x, y, st in zip(xs, ys, sets):
        shadowed(img, tube_layer(x * k, y * k, 120 * k, 292 * k, st, ow=13 * k), dy=12, blur=14)
    return img.resize((S, S), Image.LANCZOS)


def option2():  # Pour splash on vivid purple
    img = linear_bg("#651FFF", "#F50057", 140)
    add_glow(img, 0.45, 0.4, 0.75, 110)
    ang = 36
    x, y, w, h = 150 * k, 128 * k, 150 * k, 320 * k
    lay = tube_layer(x, y, w, h, [BLUE, GRN, YEL, ORG], ow=17 * k)
    cx, cy = x + w / 2, y + h / 2
    lay = lay.rotate(-ang, resample=Image.BICUBIC, center=(cx, cy))
    shadowed(img, lay, dy=14, blur=16)
    t = math.radians(ang)
    dx, dy = (x + w - cx), (y - cy)
    lipx = cx + dx * math.cos(t) - dy * math.sin(t)
    lipy = cy + dx * math.sin(t) + dy * math.cos(t)
    for (ox, oy, r, col) in [(34, 40, 17, ORG), (70, 108, 14, YEL), (96, 178, 11, GRN)]:
        drop(img, lipx + ox * k, lipy + oy * k, r * k, col)
    return img.resize((S, S), Image.LANCZOS)


def option3():  # Sorted row on fresh green/teal
    img = linear_bg("#00E676", "#00B8D4", 120)
    add_glow(img, 0.5, 0.25, 0.7, 100)
    xs = [34, 146, 258, 370]
    cols = [RED, YEL, VIO, ORG]
    ys = [140, 118, 140, 118]
    for x, y, c in zip(xs, ys, cols):
        shadowed(img, tube_layer(x * k, y * k, 108 * k, 270 * k, [c, c, c, c], ow=12 * k), dy=12, blur=14)
    sparkle(img, 440 * k, 62 * k, 32 * k)
    sparkle(img, 78 * k, 70 * k, 22 * k)
    return img.resize((S, S), Image.LANCZOS)


def squircle(img, size, frac=0.22):
    im = img.resize((size, size), Image.LANCZOS).convert("RGBA")
    m = Image.new("L", (size * 4, size * 4), 0)
    ImageDraw.Draw(m).rounded_rectangle([0, 0, size * 4 - 1, size * 4 - 1], radius=int(size * 4 * frac), fill=255)
    im.putalpha(m.resize((size, size), Image.LANCZOS))
    return im


opts = {"1": option1(), "2": option2(), "3": option3()}
for key, im in opts.items():
    im.convert("RGB").save(f"logo2_{key}_512.png")

fb = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 34)
fs = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 22)
W, H = 1620, 800
sheet = Image.new("RGB", (W, H), (236, 238, 243))
d = ImageDraw.Draw(sheet)
d.rectangle([0, 500, W, 650], fill=(20, 20, 28))  # dark strip to test on a dark home screen
labels = {"1": "1  Glossy Trio", "2": "2  Pour Splash", "3": "3  Sorted Row"}
for i, key in enumerate(["1", "2", "3"]):
    x0 = 40 + i * 520
    big = squircle(opts[key], 440)
    sheet.paste(big, (x0, 40), big)
    for j, sz in enumerate([120, 72, 48]):
        ic = squircle(opts[key], sz)
        sheet.paste(ic, (x0 + 10 + j * 150, 520), ic)
    d.text((x0 + 10, 680), labels[key], font=fb, fill=(30, 30, 40))
    d.text((x0 + 10, 735), "120 / 72 / 48 px, on a dark home screen", font=fs, fill=(90, 90, 100))
sheet.save("logo_options_v2_preview.png")
print("ok")
