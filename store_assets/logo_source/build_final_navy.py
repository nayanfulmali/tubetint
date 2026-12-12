import math
exec(open('logos2_navy.py').read().split("def squircle")[0])   # helpers: tube_layer, shadowed, drop, linear_bg, add_glow ...
from PIL import Image, ImageDraw, ImageFont

def lip_point(x, y, w, h, ang):
    cx, cy = x + w / 2, y + h / 2
    t = math.radians(ang)
    dx, dy = (x + w - 8 * k - cx), (y - cy)
    return cx + dx * math.cos(t) - dy * math.sin(t), cy + dx * math.sin(t) + dy * math.cos(t)

def background():
    img = linear_bg("#2E1C82", "#1A0E4A", 140)
    add_glow(img, 0.45, 0.35, 0.8, 55)
    return img

def foreground():
    """Tubes + stream on a transparent canvas (no background, no sparkle)."""
    img = Image.new("RGBA", (n, n), (0, 0, 0, 0))
    rx, ry, rw, rh = 314 * k, 226 * k, 140 * k, 260 * k
    ang = 38
    x, y, w, h = 70 * k, 70 * k, 138 * k, 290 * k
    shadowed(img, tube_layer(rx, ry, rw, rh, ["#E6437C", "#80B043", "#FF8805"], ow=17 * k), dy=12, blur=14)
    lay = tube_layer(x, y, w, h, ["#44A7EA", "#21C8AC", "#FFB207", "#FF8805"], ow=16 * k)
    cx, cy = x + w / 2, y + h / 2
    lx, ly = lip_point(x, y, w, h, ang)
    ex, ey = rx + rw / 2, ry + 60 * k
    d = ImageDraw.Draw(img)
    col = (255, 136, 5, 255)
    for i in range(0, 61):
        u = i / 60
        bx = lx + (ex - lx) * u
        by = ly + (ey - ly) * (u ** 1.7) + 30 * k * math.sin(math.pi * u) * (1 - u)
        r = (15 - 3 * u) * k
        d.ellipse([bx - r, by - r, bx + r, by + r], fill=col)
    shadowed(img, lay.rotate(-ang, resample=Image.BICUBIC, center=(cx, cy)), dy=12, blur=14)
    return img

bg, fg = background(), foreground()

# 1) Play Store icon 512 (full-bleed square, no sparkle)
# 2) cropped hero (content only), re-centred with breathing room
bbox = fg.getchannel("A").point(lambda v: 255 if v > 40 else 0).getbbox()
hero = fg.crop(bbox)

def placed(size, content_px, center):
    """Place the full transparent foreground so that the tubes' bounding box is content_px tall/wide at `center`."""
    scale = content_px / max(hero.size)
    side = int(fg.size[0] * scale)
    big = fg.resize((side, side), Image.LANCZOS)
    bx = (bbox[0] + bbox[2]) / 2 * scale
    by = (bbox[1] + bbox[3]) / 2 * scale
    canvas = Image.new("RGBA", (size[0], size[1]), (0, 0, 0, 0))
    canvas.alpha_composite(big, (int(center[0] - bx), int(center[1] - by))) if (int(center[0] - bx) >= 0 and int(center[1] - by) >= 0) else canvas.paste(big, (int(center[0] - bx), int(center[1] - by)), big)
    return canvas

def centred(size, fill):
    return placed((size, size), fill * size, (size / 2, size / 2))

full = bg.resize((512, 512), Image.LANCZOS).copy()
full.alpha_composite(centred(512, 0.80))
full.convert("RGB").save("navy_icon_512.png")

def adaptive_foreground(size=432, radius_px=136):
    """Fit the artwork inside the circular safe zone (66dp of 108dp) so no launcher mask can clip it."""
    import numpy as np
    a = np.array(fg.getchannel("A"))[::4, ::4]
    ys, xs = np.nonzero(a > 40)
    pts = np.stack([xs * 4.0, ys * 4.0], 1)
    c = pts.mean(0)
    for i in range(400):                      # minimum enclosing circle (Badoiu-Clarkson)
        far = pts[np.argmax(((pts - c) ** 2).sum(1))]
        c = c + (far - c) / (i + 2)
    R = np.sqrt(((pts - c) ** 2).sum(1).max())
    sc = radius_px / R
    big = fg.resize((int(fg.size[0] * sc), int(fg.size[1] * sc)), Image.LANCZOS)
    canvas = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    ox, oy = int(size / 2 - c[0] * sc), int(size / 2 - c[1] * sc)
    # paste handles negative offsets by cropping implicitly
    canvas.paste(big, (ox, oy), big)
    print("enclosing radius px (3x canvas):", round(R), "scale:", round(sc, 3))
    return canvas

adaptive_foreground().save("navy_ic_foreground.png")
bg.resize((432, 432), Image.LANCZOS).convert("RGB").save("navy_ic_background.png")

# 3) legacy launcher icon (Android 7.x): rounded square of the full art
leg = full.resize((192, 192), Image.LANCZOS).convert("RGBA")
m = Image.new("L", (192 * 4, 192 * 4), 0)
ImageDraw.Draw(m).rounded_rectangle([0, 0, 192 * 4 - 1, 192 * 4 - 1], radius=40 * 4, fill=255)
leg.putalpha(m.resize((192, 192), Image.LANCZOS))
leg.save("navy_ic_legacy.png")

# 4) feature graphic 1024x500 in the same style
W, H = 1024, 500
fgraphic = linear_bg("#651FFF", "#F50057", 140).resize((W * 2, H * 2), Image.LANCZOS)  # reuse gradient colours
# build a proper wide gradient
import numpy as np
a, b = np.array(hexc("#2E1C82"), float), np.array(hexc("#160B42"), float)
yy, xx = np.mgrid[0:H, 0:W].astype(float)
t = (xx / W) * 0.75 + (yy / H) * 0.25
arr = a[None, None, :] + (b - a)[None, None, :] * t[:, :, None]
wide = Image.fromarray(arr.astype(np.uint8), "RGB").convert("RGBA")
# soft glow behind the hero
gl = np.zeros((H, W, 4), np.uint8); gl[:, :, :3] = 255
dd = np.sqrt((xx - 760) ** 2 + (yy - 250) ** 2) / 420.0
gl[:, :, 3] = (np.clip(1 - dd, 0, 1) ** 1.6 * 55).astype(np.uint8)
wide.alpha_composite(Image.fromarray(gl, "RGBA"))
wide.alpha_composite(placed((W, H), 400, (770, 262)))
dr = ImageDraw.Draw(wide)
bold = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 104)
reg = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 40)
dr.text((56, 120), "TUBE", font=bold, fill="white")
dr.text((56, 226), "TINT", font=bold, fill="#FFB207")
dr.text((60, 362), "Pour. Sort. Relax.", font=reg, fill="#FFF3E0")
wide.convert("RGB").save("navy_feature_1024x500.png")
print("done", bbox)
