"""
Generates the Google Play store assets for QR Scanner into ../ (the "store" folder).

    store/icon/store_icon_512.png            512x512  Play Store hi-res icon (red background)
    store/feature_graphic/feature_graphic_1024x500.png
    store/screenshots/phone/0N_*.png         1080x1920 phone screenshots

Requires: Pillow, qrcode  (pip install pillow qrcode)
Fonts: Segoe UI (Windows). Change FONT_* below for other platforms.
"""
import math
import os
import random

import qrcode
from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont

OUT = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
FONT_REG = "C:/Windows/Fonts/segoeui.ttf"
FONT_SEMI = "C:/Windows/Fonts/seguisb.ttf"
FONT_BOLD = "C:/Windows/Fonts/segoeuib.ttf"

SS = 2  # supersampling factor

# --- brand colours -----------------------------------------------------------
RED_LIGHT = (255, 82, 82)
RED = (229, 57, 53)
RED_DARK = (183, 28, 28)
WHITE = (255, 255, 255)
# app palette (from res/values/colors.xml and drawables)
TEAL = (0x26, 0xA6, 0x9A)
TEAL_DARK = (0x00, 0x69, 0x5C)
TEAL_DEEP = (0x00, 0x4D, 0x40)
TEAL_BOX = (0x00, 0x96, 0x88)
BLUE = (0x21, 0x96, 0xF3)
BTN_RED = (0xF4, 0x43, 0x36)


# --- helpers -------------------------------------------------------------------
def font(size, weight="reg"):
    path = {"reg": FONT_REG, "semi": FONT_SEMI, "bold": FONT_BOLD}[weight]
    return ImageFont.truetype(path, int(round(size)))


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
    """Red brand background with soft decorative circles."""
    w, h = size
    img = gradient(size, RED_LIGHT, RED_DARK)
    deco = layer(size)
    dd = ImageDraw.Draw(deco)
    dd.ellipse([-w * 0.35, -h * 0.12, w * 0.55, h * 0.30], fill=(255, 255, 255, 22))
    dd.ellipse([w * 0.55, h * 0.62, w * 1.45, h * 1.20], fill=(0, 0, 0, 26))
    dd.ellipse([w * 0.72, -h * 0.10, w * 1.20, h * 0.18], fill=(255, 255, 255, 16))
    img.alpha_composite(deco)
    return img


# --- store icon ---------------------------------------------------------------
def finder(d, x, y, s, color, bg):
    """QR finder pattern with rounded modules."""
    d.rounded_rectangle([x, y, x + s, y + s], s * 0.22, fill=color)
    m = s / 7
    d.rounded_rectangle([x + m, y + m, x + s - m, y + s - m], s * 0.12, fill=bg)
    d.rounded_rectangle([x + 2 * m, y + 2 * m, x + s - 2 * m, y + s - 2 * m], s * 0.08, fill=color)


def make_icon(size=512):
    S = size * SS
    u = S / 512
    img = gradient((S, S), (244, 67, 54), RED_DARK)
    # soft light bloom top-left, depth bottom-right
    bloom = layer((S, S))
    bd = ImageDraw.Draw(bloom)
    bd.ellipse([-S * 0.3, -S * 0.3, S * 0.75, S * 0.75], fill=(255, 255, 255, 34))
    img.alpha_composite(bloom.filter(ImageFilter.GaussianBlur(40 * u)))

    # viewfinder brackets
    box = (92 * u, 92 * u, 420 * u, 420 * u)
    arm, th = 92 * u, 30 * u
    bl = layer((S, S))
    d = ImageDraw.Draw(bl)
    x0, y0, x1, y1 = box
    for (cx, cy, sx, sy) in [(x0, y0, 1, 1), (x1, y0, -1, 1), (x0, y1, 1, -1), (x1, y1, -1, -1)]:
        # horizontal and vertical arm with rounded ends
        d.rounded_rectangle(sorted_box(cx, cy, cx + sx * arm, cy + sy * th), th / 2, fill=WHITE)
        d.rounded_rectangle(sorted_box(cx, cy, cx + sx * th, cy + sy * arm), th / 2, fill=WHITE)
    # drop shadow for the brackets
    sh = layer((S, S))
    sh.paste((120, 0, 0, 90), mask=bl.split()[3])
    img.alpha_composite(sh.filter(ImageFilter.GaussianBlur(10 * u)), (0, int(6 * u)))
    img.alpha_composite(bl)

    # QR glyph: 3 finders + data modules
    g = layer((S, S))
    gd = ImageDraw.Draw(g)
    gx, gy, gs = 158 * u, 158 * u, 196 * u
    f = 78 * u
    bgc = (0, 0, 0, 0)
    for (fx, fy) in [(gx, gy), (gx + gs - f, gy), (gx, gy + gs - f)]:
        # draw finder with transparent hole by compositing manually
        gd.rounded_rectangle([fx, fy, fx + f, fy + f], f * 0.22, fill=WHITE)
        m = f / 7
        gd.rounded_rectangle([fx + m, fy + m, fx + f - m, fy + f - m], f * 0.12, fill=(0, 0, 0, 0))
        gd.rounded_rectangle([fx + 2 * m, fy + 2 * m, fx + f - 2 * m, fy + f - 2 * m], f * 0.08, fill=WHITE)
    # clear the holes properly (rounded_rectangle fill alpha 0 doesn't erase on RGBA draw): rebuild
    g = layer((S, S))
    gd = ImageDraw.Draw(g)
    for (fx, fy) in [(gx, gy), (gx + gs - f, gy), (gx, gy + gs - f)]:
        outer = Image.new("L", (S, S), 0)
        od = ImageDraw.Draw(outer)
        od.rounded_rectangle([fx, fy, fx + f, fy + f], f * 0.22, fill=255)
        m = f / 7
        od.rounded_rectangle([fx + m, fy + m, fx + f - m, fy + f - m], f * 0.12, fill=0)
        od.rounded_rectangle([fx + 2 * m, fy + 2 * m, fx + f - 2 * m, fy + f - 2 * m], f * 0.08, fill=255)
        g.paste(WHITE + (255,), mask=outer)
    # data modules (bottom-right quadrant)
    mod = 24 * u
    pattern = [(0, 0), (1, 0), (2, 1), (0, 2), (2, 2), (1, 1)]
    ox, oy = gx + gs - 3 * mod - 2 * u, gy + gs - 3 * mod - 2 * u
    for (cx, cy) in pattern:
        gd.rounded_rectangle([ox + cx * mod + 1.5 * u, oy + cy * mod + 1.5 * u,
                              ox + (cx + 1) * mod - 1.5 * u, oy + (cy + 1) * mod - 1.5 * u], 5 * u, fill=WHITE)
    sh2 = layer((S, S))
    sh2.paste((110, 0, 0, 80), mask=g.split()[3])
    img.alpha_composite(sh2.filter(ImageFilter.GaussianBlur(8 * u)), (0, int(5 * u)))
    img.alpha_composite(g)

    # scan line with glow
    ly = 256 * u
    glow(img, lambda dr: dr.rounded_rectangle([60 * u, ly - 12 * u, 452 * u, ly + 12 * u], 12 * u,
                                              fill=(255, 235, 59, 255)), 14 * u, passes=2)
    ld = ImageDraw.Draw(img)
    ld.rounded_rectangle([60 * u, ly - 7 * u, 452 * u, ly + 7 * u], 7 * u, fill=(255, 241, 118, 255))
    ld.rounded_rectangle([60 * u, ly - 3 * u, 452 * u, ly + 3 * u], 3 * u, fill=(255, 253, 231, 255))
    return img.resize((size, size), Image.LANCZOS).convert("RGB")


def sorted_box(x0, y0, x1, y1):
    return [min(x0, x1), min(y0, y1), max(x0, x1), max(y0, y1)]


# --- in-app screens (drawn in dp on a 360x756 canvas) --------------------------
SCREEN_DP = (360, 756)


def status_bar(img, k, d):
    d.rectangle([0, 0, 360 * k, 28 * k], fill=TEAL_DEEP)
    d.text((18 * k, 14 * k), "9:41", font=font(12 * k, "semi"), fill=WHITE, anchor="lm")
    # wifi + battery
    bx = 360 * k - 24 * k
    d.rounded_rectangle([bx - 18 * k, 9 * k, bx + 2 * k, 19 * k], 2.5 * k, outline=WHITE, width=max(1, int(1.2 * k)))
    d.rectangle([bx - 16 * k, 11 * k, bx - 5 * k, 17 * k], fill=WHITE)
    d.rectangle([bx + 3 * k, 12 * k, bx + 4.5 * k, 16 * k], fill=WHITE)
    wx = bx - 34 * k
    for i, r in enumerate([9, 6, 3]):
        d.arc([wx - r * k, 18 * k - r * k, wx + r * k, 18 * k + r * k], 225, 315, fill=WHITE, width=max(1, int(1.4 * k)))
    d.ellipse([wx - 1 * k, 17 * k, wx + 1 * k, 19 * k], fill=WHITE)


def app_bar(img, k, d, title, icon=True):
    d.rectangle([0, 28 * k, 360 * k, 84 * k], fill=TEAL_DARK)
    d.text((180 * k, 56 * k), title, font=font(16 * k, "bold"), fill=WHITE, anchor="mm")
    if icon:  # ic_new: document with plus
        cx, cy, s = 360 * k - 8 * k - 20 * k, 56 * k, k
        x, y = cx - 7 * s, cy - 9 * s
        d.polygon([(x, y), (x + 9 * s, y), (x + 14 * s, y + 5 * s), (x + 14 * s, y + 18 * s), (x, y + 18 * s)], fill=WHITE)
        d.polygon([(x + 9 * s, y), (x + 9 * s, y + 5 * s), (x + 14 * s, y + 5 * s)], fill=(200, 230, 225))
        pc = (x + 7 * s, y + 11.5 * s)
        d.rectangle([pc[0] - 3.5 * s, pc[1] - 0.9 * s, pc[0] + 3.5 * s, pc[1] + 0.9 * s], fill=TEAL_DARK)
        d.rectangle([pc[0] - 0.9 * s, pc[1] - 3.5 * s, pc[0] + 0.9 * s, pc[1] + 3.5 * s], fill=TEAL_DARK)


def nav_bar(img, k, d):
    H = SCREEN_DP[1] * k
    d.rectangle([0, H - 22 * k, 360 * k, H], fill=TEAL_DARK)
    d.rounded_rectangle([130 * k, H - 11 * k, 230 * k, H - 8 * k], 1.5 * k, fill=WHITE)


def camera_scene(k, w_dp, h_dp, content):
    """Fake camera feed: dark room, wooden desk, paper card with a QR code / barcode."""
    W, H = int(w_dp * k), int(h_dp * k)
    scene = gradient((W, H), (38, 50, 56), (20, 28, 33), diagonal=False)
    # desk (lower 55%)
    desk = gradient((W, int(H * 0.56)), (120, 85, 60), (70, 48, 34), diagonal=False)
    scene.paste(desk, (0, int(H * 0.44)))
    # bokeh blobs
    bk = layer((W, H))
    bd = ImageDraw.Draw(bk)
    random.seed(3)
    for _ in range(14):
        r = random.randint(14, 44) * k
        x, y = random.randint(0, int(W)), random.randint(0, int(H * 0.42))
        c = random.choice([(255, 214, 140), (150, 205, 255), (255, 255, 255)])
        bd.ellipse([x - r, y - r, x + r, y + r], fill=c + (random.randint(30, 70),))
    scene.alpha_composite(bk.filter(ImageFilter.GaussianBlur(7 * k)))
    # card
    cs = 180 * k
    card = layer((int(cs), int(cs)))
    cd = ImageDraw.Draw(card)
    cd.rounded_rectangle([0, 0, cs - 1, cs - 1], 10 * k, fill=(250, 250, 248, 255))
    if content["type"] == "qr":
        m = qr_matrix(content["data"], qrcode.constants.ERROR_CORRECT_L)
        pad = 20 * k
        draw_qr(cd, int(pad), int(pad), int(cs - 2 * pad), m, (20, 20, 20))
    else:
        cd.text((cs / 2, 32 * k), "ISBN 978-0-20-163361-0", font=font(10 * k, "semi"), fill=(40, 40, 40), anchor="mm")
        draw_ean13(cd, 20 * k, 50 * k, cs - 40 * k, 90 * k)
        cd.text((cs / 2, 155 * k), "9 780201 633610", font=font(13 * k, "semi"), fill=(30, 30, 30), anchor="mm")
    card = card.rotate(content.get("angle", 5), resample=Image.BICUBIC, expand=True)
    cx, cy = W // 2 - card.width // 2, int(H * 0.50) - card.height // 2
    sh = layer((W, H))
    sh.paste((0, 0, 0, 120), (cx + int(5 * k), cy + int(10 * k)), card.split()[3])
    scene.alpha_composite(sh.filter(ImageFilter.GaussianBlur(9 * k)))
    scene.alpha_composite(card, (cx, cy))
    return scene, (W // 2, int(H * 0.50))


def screen_scan(W, content):
    k = W / 360
    H = int(SCREEN_DP[1] * k)
    img = Image.new("RGBA", (W, H), TEAL)
    d = ImageDraw.Draw(img)
    cam_top = int(84 * k)
    scene, (ccx, ccy) = camera_scene(k, 360, 756 - 84 - 22, content)
    img.alpha_composite(scene, (0, cam_top))
    # viewfinder: dark mask with a clear square, white corners, red laser (ZXing look)
    vs = 252 * k
    vx0, vy0 = ccx - vs / 2, cam_top + ccy - vs / 2
    mask = layer((W, H))
    md = ImageDraw.Draw(mask)
    md.rectangle([0, cam_top, W, H - 22 * k], fill=(0, 0, 0, 120))
    md.rectangle([vx0, vy0, vx0 + vs, vy0 + vs], fill=(0, 0, 0, 0))
    hole = Image.new("L", (W, H), 255)
    ImageDraw.Draw(hole).rectangle([vx0, vy0, vx0 + vs, vy0 + vs], fill=0)
    m2 = layer((W, H))
    m2.paste((0, 0, 0, 120), mask=ImageChops.multiply(hole, Image.new("L", (W, H), 255)))
    # restrict to camera area
    clip = Image.new("L", (W, H), 0)
    ImageDraw.Draw(clip).rectangle([0, cam_top, W, H - 22 * k], fill=255)
    a = ImageChops.multiply(m2.split()[3], clip)
    m2.putalpha(a)
    img.alpha_composite(m2)
    d = ImageDraw.Draw(img)
    arm, th = 26 * k, 4 * k
    for (cx, cy, sx, sy) in [(vx0, vy0, 1, 1), (vx0 + vs, vy0, -1, 1), (vx0, vy0 + vs, 1, -1), (vx0 + vs, vy0 + vs, -1, -1)]:
        d.rectangle(sorted_box(cx - sx * th * 0.5, cy - sy * th * 0.5, cx + sx * arm, cy + sy * (th * 0.5)), fill=WHITE)
        d.rectangle(sorted_box(cx - sx * th * 0.5, cy - sy * th * 0.5, cx + sx * (th * 0.5), cy + sy * arm), fill=WHITE)
    ly = vy0 + vs * 0.5
    glow(img, lambda dr: dr.rectangle([vx0 + 8 * k, ly - 2 * k, vx0 + vs - 8 * k, ly + 2 * k], fill=(255, 40, 40, 255)), 5 * k, 2)
    d = ImageDraw.Draw(img)
    d.rectangle([vx0 + 8 * k, ly - 1.5 * k, vx0 + vs - 8 * k, ly + 1.5 * k], fill=(255, 70, 70, 255))
    # chrome
    d = ImageDraw.Draw(img)
    status_bar(img, k, d)
    app_bar(img, k, d, "SCANNING…")
    nav_bar(img, k, d)
    return img


def button(d, k, cx, y, w, h, color, label, fsize=16):
    d.rounded_rectangle([cx - w / 2, y, cx + w / 2, y + h], 8 * k, fill=color)
    d.text((cx, y + h / 2), label, font=font(fsize * k, "reg"), fill=WHITE, anchor="mm")


def screen_result(W, text, action):
    k = W / 360
    H = int(SCREEN_DP[1] * k)
    img = Image.new("RGBA", (W, H), TEAL)
    d = ImageDraw.Draw(img)
    # result card
    cx0, cy0, cw = 8 * k, 92 * k, 344 * k
    fnt = font(18 * k, "reg")
    lines = text_wrap(d, text, fnt, cw - 24 * k)
    lh = 25 * k
    ch = max(5 * lh + 16 * k, len(lines) * lh + 28 * k)
    shadow(img, (cx0, cy0, cx0 + cw, cy0 + ch), 4 * k, 3 * k, 40, (0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rounded_rectangle([cx0, cy0, cx0 + cw, cy0 + ch], 4 * k, fill=TEAL_BOX)
    ty = cy0 + ch / 2 - (len(lines) - 1) * lh / 2
    for i, ln in enumerate(lines):
        d.text((180 * k, ty + i * lh), ln, font=fnt, fill=WHITE, anchor="mm")
    by = cy0 + ch + 16 * k
    button(d, k, 180 * k, by, 226 * k, 52 * k, BLUE, action)
    button(d, k, 180 * k, by + 52 * k + 16 * k, 226 * k, 52 * k, BTN_RED, "BACK")
    status_bar(img, k, d)
    app_bar(img, k, d, "RESULT")
    nav_bar(img, k, d)
    return img


def screen_generator(W, text):
    k = W / 360
    H = int(SCREEN_DP[1] * k)
    img = Image.new("RGBA", (W, H), TEAL)
    d = ImageDraw.Draw(img)
    # input box
    x0, y0, bw, bh = 8 * k, 92 * k, 344 * k, 104 * k
    d.rectangle([x0, y0, x0 + bw, y0 + bh], fill=TEAL_BOX)
    d.text((180 * k, y0 + bh / 2 - 4 * k), text, font=font(17 * k), fill=WHITE, anchor="mm")
    # cursor
    tw = d.textlength(text, font=font(17 * k))
    d.rectangle([180 * k + tw / 2 + 2 * k, y0 + bh / 2 - 14 * k, 180 * k + tw / 2 + 3.5 * k, y0 + bh / 2 + 6 * k], fill=WHITE)
    # clear icon
    ix, iy = x0 + bw - 26 * k, y0 + bh - 22 * k
    for s in (1, -1):
        d.line([ix - 6 * k, iy - 6 * k * s, ix + 6 * k, iy + 6 * k * s], fill=WHITE, width=max(2, int(2 * k)))
    # generate button (right aligned)
    gw, gh = 142 * k, 48 * k
    gx = 352 * k - gw
    gy = y0 + bh + 8 * k
    d.rounded_rectangle([gx, gy, gx + gw, gy + gh], 8 * k, fill=BLUE)
    d.text((gx + gw / 2, gy + gh / 2), "GENERATE", font=font(14 * k, "semi"), fill=WHITE, anchor="mm")
    # QR code
    qs = 252 * k
    qx, qy = 180 * k - qs / 2, gy + gh + 24 * k
    d.rectangle([qx, qy, qx + qs, qy + qs], fill=WHITE)
    m = qr_matrix(text.strip(), qrcode.constants.ERROR_CORRECT_M)
    pad = 12 * k
    draw_qr(d, int(qx + pad), int(qy + pad), int(qs - 2 * pad), m, (0, 0, 0))
    # share icon
    sx, sy = 352 * k - 18 * k, qy + qs / 2
    pts = [(sx + 6 * k, sy - 8 * k), (sx - 6 * k, sy), (sx + 6 * k, sy + 8 * k)]
    d.line([pts[0], pts[1], pts[2]], fill=WHITE, width=max(2, int(1.8 * k)))
    for p in pts:
        d.ellipse([p[0] - 3.6 * k, p[1] - 3.6 * k, p[0] + 3.6 * k, p[1] + 3.6 * k], fill=WHITE)
    status_bar(img, k, d)
    app_bar(img, k, d, "QR GENERATOR", icon=True)
    nav_bar(img, k, d)
    return img


def render_screen(kind, W):
    if kind == "scan_qr":
        return screen_scan(W, {"type": "qr", "data": "https://www.example.com/menu", "angle": 5})
    if kind == "scan_barcode":
        return screen_scan(W, {"type": "bar", "angle": -4})
    if kind == "result_link":
        return screen_result(W, "https://www.example.com/summer-menu?table=12", "OPEN LINK")
    if kind == "result_text":
        return screen_result(W, "9780201633610", "SEARCH")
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
    d.text((W / 2, y + 10 * SS), sub, font=font(40 * SS, "reg"), fill=(255, 235, 232), anchor="mm")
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
    for label in ["Scan", "Open links", "Generate", "Share"]:
        tw = d.textlength(label, font=fp)
        pw_ = tw + 44 * u
        pl = layer(img.size)
        ImageDraw.Draw(pl).rounded_rectangle([px, 330 * u, px + pw_, 330 * u + 52 * u], 26 * u,
                                             fill=(255, 255, 255, 38), outline=(255, 255, 255, 200), width=2 * u)
        img.alpha_composite(pl)
        d = ImageDraw.Draw(img)
        d.text((px + pw_ / 2, 330 * u + 26 * u - 1 * u), label, font=fp, fill=WHITE, anchor="mm")
        px += pw_ + 14 * u
    d.text((66 * u, 436 * u), "Fast  •  Simple  •  Free", font=font(26 * u, "reg"), fill=(255, 225, 220), anchor="lm")

    # phones
    pw = 270 * u
    back = make_phone("generator", pw)
    back = back.rotate(-9, resample=Image.BICUBIC, expand=True)
    front = make_phone("scan_qr", pw)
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
        ("02_open_link", ["Open links in", "a single tap"], "Jump straight to any scanned website", "result_link"),
        ("03_search", ["Search any code", "instantly"], "Look up barcodes and text in seconds", "result_text"),
        ("04_generate", ["Create your own", "QR codes"], "Type anything, generate and share", "generator"),
    ]
    for name, head, sub, kind in shots:
        make_screenshot(head, sub, kind).save(os.path.join(OUT, "screenshots", "phone", f"{name}.png"), optimize=True)
        print(name, "ok")


if __name__ == "__main__":
    main()
