"""
Generates the Google Play store assets for QR Scanner into ../ (the "store" folder).

    store/icon/store_icon_512.png            512x512  Play Store hi-res icon (drawn by generate_app_icon.py)
    store/feature_graphic/feature_graphic_1024x500.png
    store/screenshots/phone/0N_*.png         1080x1920 phone screenshots

The screenshots are mock screens drawn here, not real captures: keep them in step with the app
(theme colours, layouts, strings) whenever the UI changes. They show no real ads and no real data.

Requires: Pillow, numpy, qrcode  (pip install pillow numpy qrcode)
Fonts: Segoe UI on Windows, Helvetica Neue on macOS (first one found; see FONTS below).
Run from the repository root:  python store/source/generate_store_assets.py
"""
import math
import os
import random

import numpy as np
import qrcode
from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont

import generate_app_icon

OUT = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))

# (regular, semi-bold, bold) as (path, collection index) candidates, tried in order.
FONTS = [
    (("C:/Windows/Fonts/segoeui.ttf", 0), ("C:/Windows/Fonts/seguisb.ttf", 0), ("C:/Windows/Fonts/segoeuib.ttf", 0)),
    (("/System/Library/Fonts/HelveticaNeue.ttc", 0), ("/System/Library/Fonts/HelveticaNeue.ttc", 10), ("/System/Library/Fonts/HelveticaNeue.ttc", 1)),
    (("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 0), ("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 0), ("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 0)),
]
FONT_SET = next(f for f in FONTS if all(os.path.exists(p) for p, _ in f))

SS = 2  # supersampling factor

# --- colours -----------------------------------------------------------------
WHITE = (255, 255, 255)
# app palette (res/values/colors.xml)
PRIMARY = (0x21, 0x96, 0xF3)
PRIMARY_DARK = (0x19, 0x76, 0xD2)
TEXT_BG = (0xF5, 0xF5, 0xF5)
VF_BORDER = (0xAF, 0xED, 0x44)   # viewfinder_border
VF_LASER = (0xCC, 0x00, 0x00)    # viewfinder_laser
BOX_YELLOW = (0xFF, 0xEB, 0x3B)  # detected-code boxes (CodeBoxesOverlayView)


# --- helpers -------------------------------------------------------------------
def font(size, weight="reg"):
    path, index = FONT_SET[{"reg": 0, "semi": 1, "bold": 2}[weight]]
    return ImageFont.truetype(path, int(round(size)), index=index)


def layer(size):
    return Image.new("RGBA", size, (0, 0, 0, 0))


def gradient(size, c1, c2, diagonal=True):
    w, h = size
    v = Image.linear_gradient("L").resize((w, h), Image.BILINEAR)
    if diagonal:
        hz = Image.linear_gradient("L").rotate(90, expand=True).transpose(Image.FLIP_LEFT_RIGHT)
        hz = hz.resize((w, h), Image.BILINEAR)
        v = ImageChops.blend(v, hz, 0.5)
    a = Image.new("RGB", (w, h), c1)
    b = Image.new("RGB", (w, h), c2)
    return Image.composite(b, a, v).convert("RGBA")


def rounded_mask(size, radius):
    m = Image.new("L", size, 0)
    ImageDraw.Draw(m).rounded_rectangle([0, 0, size[0] - 1, size[1] - 1], radius, fill=255)
    return m


def glow(img, draw_fn, radius, passes=1):
    """Draw with draw_fn(ImageDraw) on a blank layer, blur it, composite onto img."""
    g = layer(img.size)
    draw_fn(ImageDraw.Draw(g))
    g = g.filter(ImageFilter.GaussianBlur(radius))
    for _ in range(passes):
        img.alpha_composite(g)


def shadow(img, box, radius, blur, alpha=110, offset=(0, 0)):
    s = layer(img.size)
    x0, y0, x1, y1 = box
    ImageDraw.Draw(s).rounded_rectangle(
        [x0 + offset[0], y0 + offset[1], x1 + offset[0], y1 + offset[1]], radius, fill=(0, 0, 0, alpha))
    img.alpha_composite(s.filter(ImageFilter.GaussianBlur(blur)))


def qr_matrix(text, ec=qrcode.constants.ERROR_CORRECT_M):
    q = qrcode.QRCode(error_correction=ec, border=0)
    q.add_data(text)
    q.make(fit=True)
    return q.get_matrix()


def draw_qr(d, x, y, size, matrix, fill):
    n = len(matrix)
    for r, row in enumerate(matrix):
        for c, v in enumerate(row):
            if v:
                x0 = x + round(c * size / n)
                y0 = y + round(r * size / n)
                x1 = x + round((c + 1) * size / n) - 1
                y1 = y + round((r + 1) * size / n) - 1
                d.rectangle([x0, y0, x1, y1], fill=fill)


def draw_ean13(d, x, y, w, h, digits="9780201633610", fill=(0, 0, 0)):
    """Simple decorative EAN-13 style bars."""
    random.seed(7)
    modules = 95
    mw = w / modules
    bits = [1, 0, 1]
    for i in range(12):
        bits += [random.randint(0, 1) for _ in range(7)]
        if i == 5:
            bits += [0, 1, 0, 1, 0]
    bits += [1, 0, 1]
    for i, b in enumerate(bits[:modules]):
        if b:
            d.rectangle([x + i * mw, y, x + (i + 1) * mw, y + h], fill=fill)


def text_wrap(d, text, fnt, max_w):
    """Word wrap; words wider than max_w (e.g. URLs) break at character level like Android's TextView."""
    lines, cur = [], ""
    for word in text.split(" "):
        t = (cur + " " + word).strip()
        if d.textlength(t, font=fnt) <= max_w:
            cur = t
            continue
        if cur:
            lines.append(cur)
            cur = ""
        for ch in word:
            if d.textlength(cur + ch, font=fnt) <= max_w:
                cur += ch
            else:
                lines.append(cur)
                cur = ch
    lines.append(cur)
    return lines


def bg_brand(size):
    """The app icon's red-pink -> blue gradient with soft decorative circles."""
    w, h = size
    ys, xs = np.mgrid[0:h, 0:w].astype(np.float32)
    t = (xs / max(w - 1, 1) + ys / max(h - 1, 1)) / 2.0
    out = np.zeros((h, w, 3), np.float32)
    for (t0, c0), (t1, c1) in zip(generate_app_icon.BG_STOPS, generate_app_icon.BG_STOPS[1:]):
        m = (t >= t0) & (t <= t1)
        kk = ((t - t0) / (t1 - t0))[m][:, None]
        out[m] = np.array(c0) * (1 - kk) + np.array(c1) * kk
    img = Image.fromarray(out.astype(np.uint8), "RGB").convert("RGBA")
    deco = layer(size)
    dd = ImageDraw.Draw(deco)
    dd.ellipse([-w * 0.35, -h * 0.12, w * 0.55, h * 0.30], fill=(255, 255, 255, 22))
    dd.ellipse([w * 0.55, h * 0.62, w * 1.45, h * 1.20], fill=(0, 0, 0, 26))
    dd.ellipse([w * 0.72, -h * 0.10, w * 1.20, h * 0.18], fill=(255, 255, 255, 16))
    img.alpha_composite(deco)
    return img


# --- store icon ---------------------------------------------------------------
def make_icon(size=512):
    """The app icon (red-pink -> blue gradient); drawn by generate_app_icon.py."""
    return generate_app_icon.full_icon(size, 1.0).convert("RGB")


def sorted_box(x0, y0, x1, y1):
    return [min(x0, x1), min(y0, y1), max(x0, x1), max(y0, y1)]


# --- in-app screens (drawn in dp on a 360x756 canvas) --------------------------
SCREEN_DP = (360, 756)
STATUS_DP = 24   # status bar height
NAV_DP = 24      # gesture bar height
BAR_DP = 56      # app toolbar height (result / generator)


def status_bar(img, k, d, color):
    d.rectangle([0, 0, 360 * k, STATUS_DP * k], fill=color)
    d.text((18 * k, 12 * k), "9:41", font=font(12 * k, "semi"), fill=WHITE, anchor="lm")
    bx = 360 * k - 24 * k
    d.rounded_rectangle([bx - 18 * k, 8 * k, bx + 2 * k, 17 * k], 2.5 * k, outline=WHITE, width=max(1, int(1.2 * k)))
    d.rectangle([bx - 16 * k, 10 * k, bx - 5 * k, 15 * k], fill=WHITE)
    d.rectangle([bx + 3 * k, 11 * k, bx + 4.5 * k, 14 * k], fill=WHITE)
    wx = bx - 34 * k
    for r in [9, 6, 3]:
        d.arc([wx - r * k, 17 * k - r * k, wx + r * k, 17 * k + r * k], 225, 315, fill=WHITE, width=max(1, int(1.4 * k)))
    d.ellipse([wx - 1 * k, 16 * k, wx + 1 * k, 18 * k], fill=WHITE)


def nav_bar(img, k, d, bg, fg):
    H = SCREEN_DP[1] * k
    d.rectangle([0, H - NAV_DP * k, 360 * k, H], fill=bg)
    d.rounded_rectangle([130 * k, H - 11 * k, 230 * k, H - 8 * k], 1.5 * k, fill=fg)


def toolbar(img, k, d, title):
    """Blue MaterialToolbar with a back arrow and a centred title, below the status bar."""
    y0 = STATUS_DP * k
    d.rectangle([0, y0, 360 * k, y0 + BAR_DP * k], fill=PRIMARY)
    cy = y0 + BAR_DP * k / 2
    d.line([(30 * k, cy), (14 * k, cy)], fill=WHITE, width=max(2, int(2 * k)))
    d.line([(21 * k, cy - 7 * k), (14 * k, cy), (21 * k, cy + 7 * k)], fill=WHITE, width=max(2, int(2 * k)))
    d.text((180 * k, cy), title, font=font(20 * k, "semi"), fill=WHITE, anchor="mm")


def pill_button(img, k, cx, y, label, icon=None, w=None, fsize=15):
    """Material3 filled button: primary colour, fully rounded, white label."""
    d = ImageDraw.Draw(img)
    fnt = font(fsize * k, "semi")
    tw = d.textlength(label, font=fnt)
    pad = 24 * k + (28 * k if icon else 0)
    bw = w or (tw + 2 * pad - (24 * k if icon else 0))
    h = 40 * k
    shadow(img, (cx - bw / 2, y + 2 * k, cx + bw / 2, y + h), h / 2, 3 * k, 50, (0, 2 * k))
    d = ImageDraw.Draw(img)
    d.rounded_rectangle([cx - bw / 2, y, cx + bw / 2, y + h], h / 2, fill=PRIMARY)
    tx = cx
    if icon == "wifi":
        tx = cx + 12 * k
        ix, iy = cx - bw / 2 + 20 * k, y + h / 2 + 5 * k
        for r in (10, 6.5, 3.2):
            d.arc([ix - r * k, iy - r * k, ix + r * k, iy + r * k], 225, 315, fill=WHITE, width=max(2, int(1.8 * k)))
        d.ellipse([ix - 1.5 * k, iy - 1.5 * k, ix + 1.5 * k, iy + 1.5 * k], fill=WHITE)
    elif icon == "share":
        tx = cx + 12 * k
        ix, iy = cx - bw / 2 + 21 * k, y + h / 2
        pts = [(ix + 5 * k, iy - 7 * k), (ix - 5 * k, iy), (ix + 5 * k, iy + 7 * k)]
        d.line([pts[0], pts[1], pts[2]], fill=WHITE, width=max(2, int(1.5 * k)))
        for q in pts:
            d.ellipse([q[0] - 3 * k, q[1] - 3 * k, q[0] + 3 * k, q[1] + 3 * k], fill=WHITE)
    d.text((tx, y + h / 2), label, font=fnt, fill=WHITE, anchor="mm")


def page_indicator(img, k, y, index, total):
    """PageIndicatorView: an 'n of total' pill over a segmented bar."""
    d = ImageDraw.Draw(img)
    label = f"{index + 1} of {total}"
    fnt = font(14 * k, "bold")
    tw = d.textlength(label, font=fnt)
    pw, ph = tw + 28 * k, 28 * k
    x0 = 180 * k - pw / 2
    pill = layer(img.size)
    ImageDraw.Draw(pill).rounded_rectangle([x0, y, x0 + pw, y + ph], 16 * k, fill=PRIMARY + (31,))
    img.alpha_composite(pill)
    d = ImageDraw.Draw(img)
    d.text((180 * k, y + ph / 2), label, font=fnt, fill=PRIMARY, anchor="mm")
    # segments: weight 2.5 for the current one, 1 for the others, 2 dp gaps, 24 dp side padding
    by, bh = y + ph + 10 * k, 5 * k
    avail = 312 * k - total * 4 * k
    unit = avail / (total - 1 + 2.5)
    x = 24 * k
    for i in range(total):
        w = unit * (2.5 if i == index else 1) + 0
        x += 2 * k
        col = PRIMARY if i == index else (PRIMARY + (115,) if i < index else (0, 0, 0, 46))
        seg = layer(img.size)
        ImageDraw.Draw(seg).rounded_rectangle([x, by, x + w, by + bh], bh / 2, fill=col)
        img.alpha_composite(seg)
        x += w + 2 * k
    return by + bh


# --- fake camera -----------------------------------------------------------------
def camera_scene(k, w_dp, h_dp, cards):
    """Fake camera feed: dark room, wooden desk, paper cards with QR codes / barcodes.

    Returns the scene and, per card, the code's box (x0, y0, x1, y1) in scene pixels.
    """
    W, H = int(w_dp * k), int(h_dp * k)
    scene = gradient((W, H), (38, 50, 56), (20, 28, 33), diagonal=False)
    desk = gradient((W, int(H * 0.56)), (120, 85, 60), (70, 48, 34), diagonal=False)
    scene.paste(desk, (0, int(H * 0.44)))
    bk = layer((W, H))
    bd = ImageDraw.Draw(bk)
    random.seed(3)
    for _ in range(14):
        r = random.randint(14, 44) * k
        x, y = random.randint(0, int(W)), random.randint(0, int(H * 0.42))
        c = random.choice([(255, 214, 140), (150, 205, 255), (255, 255, 255)])
        bd.ellipse([x - r, y - r, x + r, y + r], fill=c + (random.randint(30, 70),))
    scene.alpha_composite(bk.filter(ImageFilter.GaussianBlur(7 * k)))

    boxes = []
    for c in cards:
        cs = int(c.get("size", 180) * k)
        card = layer((cs, cs))
        cd = ImageDraw.Draw(card)
        cd.rounded_rectangle([0, 0, cs - 1, cs - 1], 10 * k, fill=(250, 250, 248, 255))
        s = cs / 180
        if c["type"] == "qr":
            m = qr_matrix(c["data"], qrcode.constants.ERROR_CORRECT_L)
            pad = 20 * s
            draw_qr(cd, int(pad), int(pad), int(cs - 2 * pad), m, (20, 20, 20))
            inner = 20 * s
        else:
            cd.text((cs / 2, 32 * s), "ISBN 978-0-20-163361-0", font=font(10 * s, "semi"), fill=(40, 40, 40), anchor="mm")
            draw_ean13(cd, 20 * s, 50 * s, cs - 40 * s, 90 * s)
            cd.text((cs / 2, 155 * s), "9 780201 633610", font=font(13 * s, "semi"), fill=(30, 30, 30), anchor="mm")
            inner = 14 * s
        card = card.rotate(c.get("angle", 5), resample=Image.BICUBIC, expand=True)
        cx, cy = int(W * c.get("fx", 0.5)), int(H * c.get("fy", 0.5))
        x0, y0 = cx - card.width // 2, cy - card.height // 2
        sh = layer((W, H))
        sh.paste((0, 0, 0, 120), (x0 + int(5 * k), y0 + int(10 * k)), card.split()[3])
        scene.alpha_composite(sh.filter(ImageFilter.GaussianBlur(9 * k)))
        scene.alpha_composite(card, (x0, y0))
        boxes.append((x0 + inner * 0.9, y0 + inner * 0.9, x0 + card.width - inner * 0.9, y0 + card.height - inner * 0.9))
    return scene, boxes


SCAN_CARD = {"type": "qr", "data": "https://www.example.com/menu", "angle": 5}
MULTI_CARDS = [
    {"type": "qr", "data": "https://www.example.com/menu", "angle": -6, "size": 112, "fx": 0.30, "fy": 0.25},
    {"type": "qr", "data": "WIFI:S:CafeGuest;T:WPA;P:welcome2024;;", "angle": 8, "size": 112, "fx": 0.72, "fy": 0.40},
    {"type": "bar", "angle": -3, "size": 118, "fx": 0.50, "fy": 0.66},
]


def draw_icon_flash(d, cx, cy, k):
    s = k
    d.polygon([(cx + 2 * s, cy - 11 * s), (cx - 6 * s, cy + 1 * s), (cx - 1 * s, cy + 1 * s),
               (cx - 3 * s, cy + 11 * s), (cx + 6 * s, cy - 2 * s), (cx + 1 * s, cy - 2 * s)], fill=WHITE)


def draw_icon_switch(d, cx, cy, k):
    s = k
    for sign in (1, -1):
        d.arc([cx - 8 * s, cy - 8 * s, cx + 8 * s, cy + 8 * s], 200 if sign == 1 else 20, 330 if sign == 1 else 150,
              fill=WHITE, width=max(2, int(2 * s)))
        ex, ey = cx + sign * 7.5 * s, cy - sign * 3 * s
        d.polygon([(ex - 4 * s, ey + sign * 0), (ex + 4 * s, ey), (ex, ey + sign * 5 * s)], fill=WHITE)


def draw_icon_gallery(d, cx, cy, k):
    s = k
    d.rounded_rectangle([cx - 11 * s, cy - 11 * s, cx + 11 * s, cy + 11 * s], 3 * s, outline=WHITE, width=max(2, int(2 * s)))
    d.polygon([(cx - 8 * s, cy + 8 * s), (cx - 2 * s, cy - 1 * s), (cx + 2 * s, cy + 4 * s), (cx + 5 * s, cy + 1 * s), (cx + 9 * s, cy + 8 * s)], fill=WHITE)
    d.ellipse([cx + 2 * s, cy - 8 * s, cx + 6 * s, cy - 4 * s], fill=WHITE)


def draw_icon_create(d, cx, cy, k):
    s = k
    x, y = cx - 9 * s, cy - 12 * s
    d.polygon([(x, y), (x + 12 * s, y), (x + 18 * s, y + 6 * s), (x + 18 * s, y + 24 * s), (x, y + 24 * s)], fill=WHITE)
    pc = (x + 9 * s, y + 15 * s)
    d.rectangle([pc[0] - 5 * s, pc[1] - 1.2 * s, pc[0] + 5 * s, pc[1] + 1.2 * s], fill=(0, 0, 0))
    d.rectangle([pc[0] - 1.2 * s, pc[1] - 5 * s, pc[0] + 1.2 * s, pc[1] + 5 * s], fill=(0, 0, 0))


def screen_scan(W, cards, boxes=False):
    """Scan screen: camera under black bars. boxes=True is the frozen picture with code boxes."""
    k = W / 360
    H = int(SCREEN_DP[1] * k)
    img = Image.new("RGBA", (W, H), (0, 0, 0, 255))
    top = STATUS_DP + 45          # status bar + the flash / switch bar
    foot = 120 + NAV_DP           # footer
    scene, code_boxes = camera_scene(k, 360, SCREEN_DP[1], cards)
    img.alpha_composite(scene, (0, 0))
    d = ImageDraw.Draw(img)
    if boxes:
        for (x0, y0, x1, y1) in code_boxes:
            pad = 6 * k
            d.rounded_rectangle([x0 - pad, y0 - pad, x1 + pad, y1 + pad], 10 * k, outline=BOX_YELLOW, width=max(2, int(2 * k)))
    else:
        # viewfinder over the visible camera area: dark mask, clear square, lime corners, red laser
        vs = 252 * k
        cx, cy = W / 2, (top + (SCREEN_DP[1] - foot)) / 2 * k
        vx0, vy0 = cx - vs / 2, cy - vs / 2
        hole = Image.new("L", (W, H), 255)
        ImageDraw.Draw(hole).rectangle([vx0, vy0, vx0 + vs, vy0 + vs], fill=0)
        m2 = layer((W, H))
        m2.paste((0, 0, 0, 96), mask=hole)
        img.alpha_composite(m2)
        d = ImageDraw.Draw(img)
        arm, th = 26 * k, 4 * k
        for (x, y, sx, sy) in [(vx0, vy0, 1, 1), (vx0 + vs, vy0, -1, 1), (vx0, vy0 + vs, 1, -1), (vx0 + vs, vy0 + vs, -1, -1)]:
            d.rectangle(sorted_box(x - sx * th * 0.5, y - sy * th * 0.5, x + sx * arm, y + sy * (th * 0.5)), fill=VF_BORDER)
            d.rectangle(sorted_box(x - sx * th * 0.5, y - sy * th * 0.5, x + sx * (th * 0.5), y + sy * arm), fill=VF_BORDER)
        ly = vy0 + vs * 0.5
        glow(img, lambda dr: dr.rectangle([vx0 + 8 * k, ly - 2 * k, vx0 + vs - 8 * k, ly + 2 * k], fill=VF_LASER + (255,)), 5 * k, 2)
        d = ImageDraw.Draw(img)
        d.rectangle([vx0 + 8 * k, ly - 1.5 * k, vx0 + vs - 8 * k, ly + 1.5 * k], fill=(230, 40, 40, 255))
    # bars drawn over the camera: black top bar (flash, switch) and footer (gallery, create)
    d.rectangle([0, 0, W, top * k], fill=(0, 0, 0))
    d.rectangle([0, (SCREEN_DP[1] - foot) * k, W, H], fill=(0, 0, 0))
    status_bar(img, k, d, (0, 0, 0))
    draw_icon_flash(d, 90 * k, (STATUS_DP + 22) * k, k)
    draw_icon_switch(d, 270 * k, (STATUS_DP + 22) * k, k)
    fy = (SCREEN_DP[1] - foot + 38) * k
    for cx, draw, label in [(107, draw_icon_gallery, "Gallery"), (253, draw_icon_create, "Create QR")]:
        draw(d, cx * k, fy, k)
        d.text((cx * k, fy + 30 * k), label, font=font(12 * k), fill=WHITE, anchor="mm")
    nav_bar(img, k, d, (0, 0, 0), (255, 255, 255))
    return img


def result_card(img, k, y, preview_scene, preview_box, text, button_label, icon=None):
    """The result fragment: card with preview crop, text box and the main action."""
    cx0, cw = 16 * k, 328 * k
    pv_h = 200 * k
    ch = 200 * k + 16 * k + 5 * 25 * k + 16 * k + 12 * k + 40 * k + 16 * k
    shadow(img, (cx0, y, cx0 + cw, y + ch), 16 * k, 6 * k, 55, (0, 3 * k))
    card = layer(img.size)
    cd = ImageDraw.Draw(card)
    cd.rounded_rectangle([cx0, y, cx0 + cw, y + ch], 16 * k, fill=(255, 255, 255, 255))
    img.alpha_composite(card)
    # preview: centre-crop of the fake camera around the code, like TempPreviewFileUtils crops
    bx0, by0, bx1, by1 = preview_box
    bcx, bcy = (bx0 + bx1) / 2, (by0 + by1) / 2
    crop_w = max(bx1 - bx0, 1) * 1.5
    crop_h = crop_w * pv_h / cw
    crop = preview_scene.crop((int(bcx - crop_w / 2), int(bcy - crop_h / 2), int(bcx + crop_w / 2), int(bcy + crop_h / 2)))
    crop = crop.resize((int(cw), int(pv_h)), Image.LANCZOS)
    pv = Image.new("RGBA", (int(cw), int(ch)), (0, 0, 0, 0))
    pv.paste(crop, (0, 0))
    mask = Image.new("L", pv.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, cw, ch], 16 * k, fill=255)
    top_only = Image.new("L", pv.size, 0)
    ImageDraw.Draw(top_only).rectangle([0, 0, cw, pv_h], fill=255)
    pv.putalpha(ImageChops.multiply(ImageChops.multiply(mask, top_only), pv.split()[3]))
    img.alpha_composite(pv, (int(cx0), int(y)))
    d = ImageDraw.Draw(img)
    # text box
    ty0 = y + pv_h + 16 * k
    th = 5 * 25 * k
    d.rounded_rectangle([cx0 + 16 * k, ty0, cx0 + cw - 16 * k, ty0 + th], 8 * k, fill=TEXT_BG)
    fnt = font(18 * k)
    lines = text_wrap(d, text, fnt, cw - 32 * k - 16 * k)
    for i, ln in enumerate(lines[:5]):
        d.text((cx0 + 24 * k, ty0 + 8 * k + 13 * k + i * 25 * k), ln, font=fnt, fill=(0, 0, 0), anchor="lm")
    pill_button(img, k, 180 * k, ty0 + th + 12 * k, button_label, icon)


def screen_result(W, kind):
    k = W / 360
    H = int(SCREEN_DP[1] * k)
    img = Image.new("RGBA", (W, H), WHITE + (255,))
    d = ImageDraw.Draw(img)
    scene, boxes = camera_scene(k, 360, SCREEN_DP[1], MULTI_CARDS)
    status_bar(img, k, d, PRIMARY_DARK)
    toolbar(img, k, d, "Result")
    by = page_indicator(img, k, (STATUS_DP + BAR_DP + 16 + 12) * k, 0 if kind == "result_link" else 1, 3)
    if kind == "result_link":
        result_card(img, k, by + 12 * k, scene, boxes[0], "https://www.example.com/menu", "Open link")
    else:
        result_card(img, k, by + 12 * k, scene, boxes[1], "WIFI:S:CafeGuest;T:WPA;P:welcome2024;;", "Connect Wi-Fi", icon="wifi")
    d = ImageDraw.Draw(img)
    nav_bar(img, k, d, WHITE, (30, 30, 30))
    return img


def screen_generator(W, text):
    k = W / 360
    H = int(SCREEN_DP[1] * k)
    img = Image.new("RGBA", (W, H), WHITE + (255,))
    d = ImageDraw.Draw(img)
    status_bar(img, k, d, PRIMARY_DARK)
    toolbar(img, k, d, "QR Generator")
    # card: input + generate + code + share
    cx0, cw = 16 * k, 328 * k
    y0 = (STATUS_DP + BAR_DP + 28) * k
    ch = 12 + 104 + 12 + 40 + 8 + 288 + 8 + 40 + 12
    shadow(img, (cx0, y0, cx0 + cw, y0 + ch * k), 16 * k, 6 * k, 55, (0, 3 * k))
    card = layer(img.size)
    ImageDraw.Draw(card).rounded_rectangle([cx0, y0, cx0 + cw, y0 + ch * k], 16 * k, fill=(255, 255, 255, 255))
    img.alpha_composite(card)
    d = ImageDraw.Draw(img)
    ix0, iy0 = cx0 + 12 * k, y0 + 12 * k
    d.rounded_rectangle([ix0, iy0, cx0 + cw - 12 * k, iy0 + 104 * k], 8 * k, fill=TEXT_BG)
    d.text((180 * k, iy0 + 52 * k), text, font=font(17 * k), fill=(0, 0, 0), anchor="mm")
    gy = iy0 + 104 * k + 12 * k
    gw = 112 * k
    gx1 = cx0 + cw - 20 * k
    d.rounded_rectangle([gx1 - gw, gy, gx1, gy + 40 * k], 20 * k, fill=PRIMARY)
    d.text((gx1 - gw / 2, gy + 20 * k), "GENERATE", font=font(14 * k, "semi"), fill=WHITE, anchor="mm")
    qs = 288 * k
    qx, qy = 180 * k - qs / 2, gy + 40 * k + 8 * k
    m = qr_matrix(text.strip(), qrcode.constants.ERROR_CORRECT_M)
    draw_qr(d, int(qx + 14 * k), int(qy + 14 * k), int(qs - 28 * k), m, (0, 0, 0))
    pill_button(img, k, 180 * k, qy + qs + 8 * k, "SHARE", icon="share", w=130 * k)
    d = ImageDraw.Draw(img)
    nav_bar(img, k, d, WHITE, (30, 30, 30))
    return img


def render_screen(kind, W):
    if kind == "scan_qr":
        return screen_scan(W, [SCAN_CARD])
    if kind == "scan_multi":
        return screen_scan(W, MULTI_CARDS, boxes=True)
    if kind in ("result_link", "result_wifi"):
        return screen_result(W, kind)
    if kind == "generator":
        return screen_generator(W, "https://www.example.com/hello")
    raise ValueError(kind)


def make_phone(kind, pw):
    """Phone mockup (RGBA) of total width pw (already supersampled)."""
    bezel = int(pw * 0.034)
    sw = pw - 2 * bezel
    screen = render_screen(kind, sw)
    sh = screen.height
    ph = sh + 2 * bezel
    out = layer((pw, ph))
    d = ImageDraw.Draw(out)
    # side buttons
    d.rounded_rectangle([pw - bezel * 0.35, ph * 0.20, pw, ph * 0.28], bezel * 0.2, fill=(40, 40, 44, 255))
    d.rounded_rectangle([pw - bezel * 0.35, ph * 0.32, pw, ph * 0.38], bezel * 0.2, fill=(40, 40, 44, 255))
    body = [0, 0, pw - bezel * 0.2, ph]
    d.rounded_rectangle(body, pw * 0.125, fill=(24, 24, 28, 255))
    d.rounded_rectangle([3, 3, pw - bezel * 0.2 - 3, ph - 3], pw * 0.122, outline=(70, 70, 78, 255), width=max(2, int(pw * 0.004)))
    r = int(sw * 0.095)
    m = rounded_mask(screen.size, r)
    out.paste(screen, (bezel, bezel), m)
    # punch hole camera
    d = ImageDraw.Draw(out)
    cr = sw * 0.018
    d.ellipse([pw / 2 - cr, bezel + sw * 0.028 - cr + 0, pw / 2 + cr, bezel + sw * 0.028 + cr], fill=(8, 8, 10, 255))
    return out


# --- screenshots -----------------------------------------------------------------
def make_screenshot(headline, sub, kind, w=1080, h=1920, variant=0):
    W, H = w * SS, h * SS
    img = bg_brand((W, H))
    d = ImageDraw.Draw(img)
    fh = font(88 * SS, "bold")
    y = 118 * SS
    for ln in headline:
        d.text((W / 2, y), ln, font=fh, fill=WHITE, anchor="mm")
        y += 104 * SS
    d.text((W / 2, y + 10 * SS), sub, font=font(40 * SS, "reg"), fill=(255, 240, 245), anchor="mm")
    pw = 860 * SS
    phone = make_phone(kind, pw)
    px = (W - pw) // 2
    py = 460 * SS
    shadow(img, (px + 10 * SS, py + 20 * SS, px + pw - 10 * SS, py + phone.height), 100 * SS, 40 * SS, 140, (0, 24 * SS))
    img.alpha_composite(phone, (px, py))
    return img.resize((w, h), Image.LANCZOS).convert("RGB")


# --- feature graphic ---------------------------------------------------------------
def make_feature_graphic(w=1024, h=500):
    W, H = w * SS, h * SS
    u = SS
    img = bg_brand((W, H))
    # faint decorative QR pattern on the right half
    wm = layer((W, H))
    wd = ImageDraw.Draw(wm)
    m = qr_matrix("https://play.google.com/store/apps/details?id=com.vn.qrscanner", qrcode.constants.ERROR_CORRECT_H)
    draw_qr(wd, int(W * 0.50), int(-H * 0.20), int(H * 1.55), m, (255, 255, 255, 20))
    img.alpha_composite(wm)

    d = ImageDraw.Draw(img)
    # small icon tile
    ic = make_icon(512).resize((96 * u, 96 * u), Image.LANCZOS)
    tile = ic.convert("RGBA")
    tile.putalpha(rounded_mask(tile.size, 22 * u))
    shadow(img, (64 * u, 64 * u, 160 * u, 160 * u), 22 * u, 10 * u, 90, (0, 6 * u))
    img.alpha_composite(tile, (64 * u, 64 * u))
    d = ImageDraw.Draw(img)
    d.text((184 * u, 112 * u), "QR Scanner", font=font(70 * u, "bold"), fill=WHITE, anchor="lm")
    d.text((66 * u, 214 * u), "Scan & generate QR codes", font=font(40 * u, "semi"), fill=WHITE, anchor="lm")
    d.text((66 * u, 262 * u), "and barcodes in seconds.", font=font(40 * u, "semi"), fill=WHITE, anchor="lm")
    # feature pills
    px = 66 * u
    fp = font(23 * u, "semi")
    for label in ["Scan", "Multi-scan", "Wi-Fi", "Create"]:
        tw = d.textlength(label, font=fp)
        pw_ = tw + 44 * u
        pl = layer(img.size)
        ImageDraw.Draw(pl).rounded_rectangle([px, 330 * u, px + pw_, 330 * u + 52 * u], 26 * u,
                                             fill=(255, 255, 255, 38), outline=(255, 255, 255, 200), width=2 * u)
        img.alpha_composite(pl)
        d = ImageDraw.Draw(img)
        d.text((px + pw_ / 2, 330 * u + 26 * u - 1 * u), label, font=fp, fill=WHITE, anchor="mm")
        px += pw_ + 14 * u
    d.text((66 * u, 436 * u), "Fast  •  Simple  •  Free", font=font(26 * u, "reg"), fill=(255, 235, 242), anchor="lm")

    # phones
    pw = 270 * u
    back = make_phone("scan_multi", pw)
    back = back.rotate(-9, resample=Image.BICUBIC, expand=True)
    front = make_phone("result_link", pw)
    front = front.rotate(6, resample=Image.BICUBIC, expand=True)
    for ph, x, y in [(back, 810 * u, 52 * u), (front, 604 * u, 56 * u)]:
        s = layer(img.size)
        s.paste((0, 0, 0, 150), (x + 10 * u, y + 18 * u), ph.split()[3])
        img.alpha_composite(s.filter(ImageFilter.GaussianBlur(22 * u)))
        img.alpha_composite(ph, (x, y))
    return img.resize((w, h), Image.LANCZOS).convert("RGB")


def main():
    for sub in ("icon", "feature_graphic", "screenshots/phone"):
        os.makedirs(os.path.join(OUT, sub), exist_ok=True)

    icon = make_icon(512)
    icon.save(os.path.join(OUT, "icon", "store_icon_512.png"), optimize=True)
    print("icon ok")

    make_feature_graphic().save(os.path.join(OUT, "feature_graphic", "feature_graphic_1024x500.png"), optimize=True)
    print("feature graphic ok")

    shots = [
        ("01_scan", ["Scan QR codes &", "barcodes in a flash"], "Just point your camera and go", "scan_qr"),
        ("02_multi_scan", ["Read several codes", "at once"], "Every code in view is found and boxed", "scan_multi"),
        ("03_open_link", ["Open links in", "a single tap"], "One result page for each code", "result_link"),
        ("04_wifi", ["Connect to Wi-Fi", "by scanning"], "Scan the network code and join", "result_wifi"),
        ("05_generate", ["Create your own", "QR codes"], "Type anything, generate and share", "generator"),
    ]
    old = os.path.join(OUT, "screenshots", "phone")
    for f in os.listdir(old):
        if f.endswith(".png"):
            os.remove(os.path.join(old, f))
    for name, head, sub, kind in shots:
        make_screenshot(head, sub, kind).save(os.path.join(OUT, "screenshots", "phone", f"{name}.png"), optimize=True)
        print(name, "ok")


if __name__ == "__main__":
    main()
