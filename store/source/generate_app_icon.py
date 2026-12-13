"""
Draws the QR Scanner app icon (QR code + barcode under a scan line, inside viewfinder brackets,
on a red-pink -> blue gradient) and writes every size the app and the Play listing need.

    store/icon/store_icon_512.png                          512x512 Play Store hi-res icon (full square)
    app/src/main/res/drawable-nodpi/app_icon_foreground.png  432x432 adaptive foreground (transparent)
    app/src/main/res/mipmap-*/ic_launcher(_round).png        legacy launcher icons

The adaptive background is res/drawable/app_icon_background.xml: keep its colours in sync with
BG_STOPS below.

Requires: Pillow, numpy   (pip install pillow numpy)
Run from the repository root:  python store/source/generate_app_icon.py
"""
import os
import random

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
RES = os.path.join(ROOT, "app", "src", "main", "res")

# Gradient, top-left -> bottom-right. Mirrors drawable/app_icon_background.xml.
BG_STOPS = [(0.0, (255, 77, 109)), (0.5, (196, 40, 130)), (1.0, (46, 60, 200))]
SCAN = (25, 245, 214)  # scan line: mint cyan, reads well on pink and on blue
WHITE = (255, 255, 255)

REF = 1024  # design grid; everything below is in these units
MODULE = 20
SEED = 7
CODE_SCALE = 0.74  # size of the QR/barcode relative to its drawing, about the icon centre; brackets stay put


def background(size):
    """Diagonal 3-stop gradient as an RGBA image."""
    ys, xs = np.mgrid[0:size, 0:size].astype(np.float32)
    t = (xs + ys) / (2.0 * (size - 1))
    out = np.zeros((size, size, 3), np.float32)
    for (t0, c0), (t1, c1) in zip(BG_STOPS, BG_STOPS[1:]):
        m = (t >= t0) & (t <= t1)
        k = ((t - t0) / (t1 - t0))[m][:, None]
        out[m] = np.array(c0) * (1 - k) + np.array(c1) * k
    return Image.fromarray(out.astype(np.uint8), "RGB").convert("RGBA")


def finder(d, x, y):
    s = 7 * MODULE
    d.rounded_rectangle([x, y, x + s, y + s], 10, fill=255)
    d.rectangle([x + MODULE, y + MODULE, x + s - MODULE, y + s - MODULE], fill=0)
    d.rounded_rectangle([x + 2 * MODULE, y + 2 * MODULE, x + s - 2 * MODULE, y + s - 2 * MODULE], 6, fill=255)


def glyph_mask():
    """White shapes of the QR/barcode as an 'L' mask on the REF grid (QR left, barcode right)."""
    m = Image.new("L", (REF, REF), 0)
    d = ImageDraw.Draw(m)
    x0, y0 = 240, 265
    cols, rows = 14, 25
    rnd = random.Random(SEED)
    reserved = set()
    for fx, fy in [(0, 0), (0, rows - 7)]:
        for i in range(-1, 8):
            for j in range(-1, 8):
                reserved.add((fx + i, fy + j))
    for r in range(rows):
        for c in range(cols):
            if (c, r) in reserved:
                continue
            # denser toward the barcode side so the QR dissolves into bars
            if rnd.random() < 0.52:
                x, y = x0 + c * MODULE, y0 + r * MODULE
                d.rounded_rectangle([x + 1, y + 1, x + MODULE - 1, y + MODULE - 1], 3, fill=255)
    # finders are drawn into a scratch mask so the ring hole is really empty
    for fx, fy in [(0, 0), (0, rows - 7)]:
        x, y = x0 + fx * MODULE, y0 + fy * MODULE
        d.rectangle([x - 2, y - 2, x + 7 * MODULE + 2, y + 7 * MODULE + 2], fill=0)
        finder(d, x, y)
    # barcode bars (x ranges in REF units)
    bars = [(540, 556), (568, 576), (590, 612), (628, 636), (650, 686), (700, 708), (722, 746), (760, 768), (778, 788)]
    for i, (a, b) in enumerate(bars):
        top = 265
        bottom = 720 if i % 3 else 760
        d.rectangle([a, top, b, bottom], fill=255)
    return m


def brackets_mask():
    m = Image.new("L", (REF, REF), 0)
    d = ImageDraw.Draw(m)
    x0, y0, x1, y1 = 168, 188, 856, 836
    arm, w, r = 168, 24, 58
    for cx, cy, sx, sy in [(x0, y0, 1, 1), (x1, y0, -1, 1), (x0, y1, 1, -1), (x1, y1, -1, -1)]:
        # corner arc, then the two straight arms
        bx = sorted([cx, cx + sx * 2 * r])
        by = sorted([cy, cy + sy * 2 * r])
        start = {(1, 1): 180, (-1, 1): 270, (-1, -1): 0, (1, -1): 90}[(sx, sy)]
        d.arc([bx[0], by[0], bx[1], by[1]], start, start + 90, fill=255, width=w)
        for (ax, ay, bx2, by2) in [(cx + sx * r, cy, cx + sx * arm, cy), (cx, cy + sy * r, cx, cy + sy * arm)]:
            d.line([ax, ay, bx2, by2], fill=255, width=w)
        for (px, py) in [(cx + sx * arm, cy), (cx, cy + sy * arm)]:
            d.ellipse([px - w / 2, py - w / 2, px + w / 2, py + w / 2], fill=255)
    return m


def glyph_layer():
    """The whole foreground (brackets, code, glowing scan line) on transparent, REF x REF."""
    out = Image.new("RGBA", (REF, REF), (0, 0, 0, 0))
    # soft shadow under the code for depth on the gradient
    code = glyph_mask()
    small = int(REF * CODE_SCALE)
    shrunk = Image.new("L", (REF, REF), 0)
    shrunk.paste(code.resize((small, small), Image.LANCZOS), ((REF - small) // 2, (REF - small) // 2))
    code = shrunk
    shadow = Image.new("RGBA", (REF, REF), (20, 10, 60, 0))
    shadow.putalpha(code.point(lambda v: int(v * 0.35)))
    out.alpha_composite(shadow.filter(ImageFilter.GaussianBlur(10)), (0, 8))
    out.alpha_composite(Image.merge("RGBA", (*Image.new("RGB", (REF, REF), WHITE).split(), code)))
    br = Image.merge("RGBA", (*Image.new("RGB", (REF, REF), WHITE).split(),
                              brackets_mask().point(lambda v: int(v * 0.62))))
    out.alpha_composite(br)
    # scan line with glow
    glow = Image.new("RGBA", (REF, REF), (0, 0, 0, 0))
    ld = ImageDraw.Draw(glow)
    y = 512
    ld.rounded_rectangle([160, y - 14, 864, y + 14], 14, fill=SCAN + (255,))
    out.alpha_composite(glow.filter(ImageFilter.GaussianBlur(26)))
    out.alpha_composite(glow.filter(ImageFilter.GaussianBlur(9)))
    core = Image.new("RGBA", (REF, REF), (0, 0, 0, 0))
    cd = ImageDraw.Draw(core)
    cd.rounded_rectangle([164, y - 10, 860, y + 10], 10, fill=SCAN + (255,))
    cd.rounded_rectangle([170, y - 4, 854, y + 4], 4, fill=(220, 255, 250, 255))
    out.alpha_composite(core)
    return out


def scaled(img, size):
    return img.resize((size, size), Image.LANCZOS)


def foreground(size, content):
    """Adaptive foreground: glyph scaled to `content` (fraction of the canvas) and centred."""
    g = scaled(glyph_layer(), int(size * content))
    out = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    o = (size - g.width) // 2
    out.alpha_composite(g, (o, o))
    return out


def full_icon(size, content=0.94):
    bg = background(size)
    bg.alpha_composite(foreground(size, content))
    return bg


def main():

    store = full_icon(512, 1.0).convert("RGB")
    os.makedirs(os.path.join(ROOT, "store", "icon"), exist_ok=True)
    store.save(os.path.join(ROOT, "store", "icon", "store_icon_512.png"), optimize=True)

    nodpi = os.path.join(RES, "drawable-nodpi")
    os.makedirs(nodpi, exist_ok=True)
    # 108dp canvas, 66dp safe circle: the glyph (68% of REF) is scaled so the brackets sit inside it
    foreground(432, 0.9).save(os.path.join(nodpi, "app_icon_foreground.png"), optimize=True)

    for folder, px in [("mdpi", 48), ("hdpi", 72), ("xhdpi", 96), ("xxhdpi", 144), ("xxxhdpi", 192)]:
        d = os.path.join(RES, f"mipmap-{folder}")
        sq = full_icon(px * 4, 1.0)
        # legacy square icon with the launcher-style rounded corners; round variant is a circle
        mask = Image.new("L", sq.size, 0)
        ImageDraw.Draw(mask).rounded_rectangle([0, 0, sq.width - 1, sq.height - 1], sq.width * 0.22, fill=255)
        rounded = Image.new("RGBA", sq.size, (0, 0, 0, 0))
        rounded.paste(sq, mask=mask)
        scaled(rounded, px).save(os.path.join(d, "ic_launcher.png"), optimize=True)
        cm = Image.new("L", sq.size, 0)
        ImageDraw.Draw(cm).ellipse([0, 0, sq.width - 1, sq.height - 1], fill=255)
        circ = Image.new("RGBA", sq.size, (0, 0, 0, 0))
        circ.paste(sq, mask=cm)
        scaled(circ, px).save(os.path.join(d, "ic_launcher_round.png"), optimize=True)
    print("icons written")


if __name__ == "__main__":
    main()
