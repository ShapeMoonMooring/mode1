#!/usr/bin/env python3
"""GUI art: the instrument cluster sheet and the shared widget sheet.

Writes (all under src/main/resources/assets/golfgti/textures/gui/):
    cluster.png (+ .mcmeta)  512x512, 2 texels per HUD unit; layout constants are mirrored in client/DashHud.java
    widgets.png              256x256, 1 texel per pixel; layout constants are mirrored in client/GuiKit.java

Run from the repository root with the pinned interpreter:  python tools/gen_gui.py
"""
import json
import math
import os

import numpy as np
from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
GUI = os.path.join(ROOT, "src", "main", "resources", "assets", "golfgti", "textures", "gui")
FONT_BOLD = "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"
FONT_REG = "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"
LANCZOS = Image.LANCZOS
SS = 4  # supersampling for everything drawn with ImageDraw


def save(img, name):
    os.makedirs(GUI, exist_ok=True)
    img.save(os.path.join(GUI, name))


def font(size, bold=True):
    return ImageFont.truetype(FONT_BOLD if bold else FONT_REG, max(1, int(round(size))))


def blank(w, h):
    return Image.new("RGBA", (w, h), (0, 0, 0, 0))


def lerpc(a, b, t):
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(len(a)))


def over(base, layer):
    base.alpha_composite(layer)


def mask_layer(size, drawfn):
    m = Image.new("L", size, 0)
    drawfn(ImageDraw.Draw(m))
    return m


def solid(size, rgb, mask, alpha=1.0):
    img = Image.new("RGBA", size, tuple(rgb[:3]) + (0,))
    a = mask if alpha >= 1.0 else mask.point(lambda v: int(v * alpha))
    img.putalpha(a)
    return img


def vgrad(size, top, bottom):
    w, h = size
    t = np.linspace(0.0, 1.0, h)[:, None, None]
    a = np.array(top, float)[None, None, :] * (1 - t) + np.array(bottom, float)[None, None, :] * t
    a = np.repeat(a, w, axis=1)
    return Image.fromarray(np.clip(a + 0.5, 0, 255).astype(np.uint8), "RGB").convert("RGBA")


def radial(size, center, r_in, r_out, c_in, c_out):
    w, h = size
    yy, xx = np.mgrid[0:h, 0:w]
    d = np.hypot(xx - center[0], yy - center[1])
    t = np.clip((d - r_in) / max(1e-6, r_out - r_in), 0, 1)[..., None]
    a = np.array(c_in, float) * (1 - t) + np.array(c_out, float) * t
    return Image.fromarray(np.clip(a + 0.5, 0, 255).astype(np.uint8), "RGB").convert("RGBA")


def bevel(mask, d, hi, lo, hi_a=0.5, lo_a=0.5):
    """Top-left rim highlight and bottom-right rim shadow of a mask, d pixels wide."""
    size = mask.size
    down = ImageChops.offset(mask, d, d)
    up = ImageChops.offset(mask, -d, -d)
    out = solid(size, hi, ImageChops.subtract(mask, down), hi_a)
    over(out, solid(size, lo, ImageChops.subtract(mask, up), lo_a))
    return out


# ------------------------------------------------------------------ cluster
FACE_W, FACE_H = 256, 112
TPU = 2  # face texels per HUD unit
RED = (240, 58, 38)
CREAM = (240, 236, 222)
GREEN = (66, 224, 96)
BLUE = (84, 150, 255)
AMBER = (255, 178, 34)
LAMP_RED = (255, 62, 48)

# lamp cells: 3 texels per unit, 16x16 units (the 12 unit symbol plus a glow margin)
LAMP_CELL = 48
LAMP_Y = (336, 384)
GLARE_XY = (0, 224)
NEEDLES = {
    # name: (length, tail, width in units, sheet x, sheet y); the shadow sprite sits right of each needle
    "big": (40, 9, 12, 256, 224),
    "fuel": (17, 5, 8, 312, 224),
    "temp": (12, 5, 8, 352, 224),
}
GHOSTS = {0: (109, 5), 1: (135, 5), 3: (122, 5), 4: (109, 19), 5: (135, 19), 6: (122, 19), 7: (109, 34), 8: (135, 34)}
LAMPS = [
    (0, 0, GREEN), (0, 1, GREEN), (0, 2, BLUE), (0, 3, GREEN), (0, 4, LAMP_RED), (0, 5, AMBER), (0, 6, LAMP_RED), (0, 7, LAMP_RED), (0, 8, GREEN),
    (1, 0, LAMP_RED), (1, 1, LAMP_RED), (1, 2, LAMP_RED), (1, 3, LAMP_RED), (1, 4, AMBER),
]


def polar(cx, cy, r, deg):
    a = math.radians(deg)
    return cx + r * math.sin(a), cy - r * math.cos(a)


def symbol(d, row, idx, ox, oy, s, col):
    """One ISO style warning symbol inside a 12x12 unit box at (ox, oy), s pixels per unit."""

    def P(x, y):
        return (ox + x * s, oy + y * s)

    def poly(pts):
        d.polygon([P(*p) for p in pts], fill=col)

    def line(pts, w, joint=None):
        d.line([P(*p) for p in pts], fill=col, width=max(1, int(round(w * s))), joint=joint)

    def box(cx, cy, r):
        return [ox + (cx - r) * s, oy + (cy - r) * s, ox + (cx + r) * s, oy + (cy + r) * s]

    def ring(cx, cy, r, w):
        d.ellipse(box(cx, cy, r), outline=col, width=max(1, int(round(w * s))))

    def disc(cx, cy, r):
        d.ellipse(box(cx, cy, r), fill=col)

    def arc(cx, cy, r, a0, a1, w):
        d.arc(box(cx, cy, r), a0, a1, fill=col, width=max(1, int(round(w * s))))

    def cut(pts):
        d.polygon([P(*p) for p in pts], fill=(0, 0, 0, 0))

    if row == 0:
        if idx in (0, 1):
            pts = [(0.6, 6), (5.4, 1.2), (5.4, 4.2), (11.4, 4.2), (11.4, 7.8), (5.4, 7.8), (5.4, 10.8)]
            if idx == 1:
                pts = [(12 - x, y) for x, y in pts]
            poly(pts)
        elif idx in (2, 3):
            d.pieslice([ox + 0.6 * s, oy + 1.4 * s, ox + 7.6 * s, oy + 10.6 * s], 90, 270, fill=col)
            poly([(4.1, 1.4), (6.4, 1.4), (6.4, 10.6), (4.1, 10.6)])
            slope = 0.0 if idx == 2 else 1.3
            for k in range(4):
                y = 2.3 + k * 2.4
                line([(8.0, y), (11.6, y + slope)], 0.85)
        elif idx == 4:
            ring(6, 6, 3.1, 0.95)
            line([(6, 4.2), (6, 6.4)], 0.95)
            disc(6, 7.7, 0.55)
            arc(6, 6, 5.3, 125, 235, 0.95)
            arc(6, 6, 5.3, -55, 55, 0.95)
        elif idx == 5:
            poly([(1.6, 1.4), (7.0, 1.4), (7.0, 10.6), (1.6, 10.6)])
            poly([(0.8, 10.6), (7.8, 10.6), (7.8, 11.6), (0.8, 11.6)])
            cut([(2.8, 2.6), (5.8, 2.6), (5.8, 5.4), (2.8, 5.4)])
            line([(7.0, 3.6), (8.8, 3.6), (8.8, 8.4), (10.4, 8.4), (10.4, 4.0), (9.6, 2.6)], 0.95, "curve")
        elif idx == 6:
            line([(1.4, 3.6), (10.6, 3.6), (10.6, 10.0), (1.4, 10.0), (1.4, 3.6)], 1.05, "curve")
            poly([(2.6, 2.0), (4.4, 2.0), (4.4, 3.6), (2.6, 3.6)])
            poly([(7.6, 2.0), (9.4, 2.0), (9.4, 3.6), (7.6, 3.6)])
            line([(2.8, 6.8), (5.0, 6.8)], 0.9)
            line([(7.0, 6.8), (9.2, 6.8)], 0.9)
            line([(8.1, 5.7), (8.1, 7.9)], 0.9)
        elif idx == 7:
            line([(6, 0.9), (11.5, 10.8), (0.5, 10.8), (6, 0.9)], 1.15, "curve")
            line([(6, 4.0), (8.8, 9.2), (3.2, 9.2), (6, 4.0)], 0.9, "curve")
        elif idx == 8:
            arc(6, 11.2, 10.2, 213, 327, 0.95)
            line([(6, 10.4), (9.4, 3.2)], 1.0)
            disc(1.6, 8.2, 0.5)
            disc(3.4, 8.8, 0.5)
    else:
        if idx == 0:
            poly([(3.0, 4.6), (8.6, 4.6), (9.6, 3.0), (11.0, 3.0), (11.0, 4.0), (9.8, 5.6), (9.8, 9.6), (3.0, 9.6)])
            line([(3.0, 4.6), (0.8, 3.2)], 1.0)
            line([(4.8, 3.2), (7.4, 3.2)], 0.9)
            poly([(0.8, 6.2), (1.5, 7.4), (1.1, 8.2), (0.5, 8.2), (0.1, 7.4)])
        elif idx == 1:
            line([(3.6, 1.6), (3.6, 7.6)], 1.7)
            disc(3.6, 9.1, 2.0)
            for y in (3.6, 6.4):
                line([(6.0 + t / 16 * 5.0, y + 0.8 * math.sin(t / 16 * 6.28)) for t in range(17)], 0.85, "curve")
            line([(6.0, 9.7), (11.0, 9.7)], 0.85)
        elif idx == 2:
            ring(6, 6, 4.6, 1.3)
            ring(6, 6, 1.5, 1.0)
            for a in (45, 135, 225, 315):
                x, y = polar(6, 6, 2.9, a)
                disc(x, y, 0.55)
            arc(6, 6, 5.9, 305, 55, 0.9)
            arc(6, 6, 5.9, 125, 235, 0.9)
        elif idx == 3:
            disc(4.6, 2.3, 1.45)
            poly([(2.4, 4.4), (6.8, 4.4), (8.2, 7.0), (10.4, 10.9), (3.0, 10.9)])
            cut([(2.2, 4.0), (3.4, 3.6), (10.4, 9.6), (9.4, 10.6)])
            d.line([P(2.8, 4.0), P(9.8, 10.2)], fill=col, width=max(1, int(0.8 * s)))
        elif idx == 4:
            arc(6, 6.4, 4.4, 180, 360, 1.3)
            line([(1.6, 6.4), (1.6, 10.2)], 1.3)
            line([(10.4, 6.4), (10.4, 10.2)], 1.3)
            line([(3.6, 10.5), (8.4, 10.5)], 0.9)
            line([(6, 4.2), (6, 7.2)], 1.0)
            disc(6, 8.8, 0.65)


def glow_cell(row, idx, col):
    """A lit lamp sprite: glow, symbol and a hot core."""
    S = 12  # supersampled px per unit
    size = (LAMP_CELL * SS, LAMP_CELL * SS)
    img = blank(*size)
    pad = 2 * S
    if row == 1:
        plate = mask_layer(size, lambda d: d.rounded_rectangle([pad - 0.2 * S, pad - 0.2 * S, pad + 12.2 * S, pad + 12.2 * S], 2.8 * S, fill=255))
        over(img, solid(size, (16, 17, 22), plate, 0.88))
        over(img, bevel(plate, 5, (92, 96, 108), (4, 4, 8), 0.5, 0.6))
    sym = blank(*size)
    symbol(ImageDraw.Draw(sym), row, idx, pad, pad, S, col + (255,))
    a = sym.getchannel("A")
    halo = a.filter(ImageFilter.GaussianBlur(1.7 * S)).point(lambda v: min(255, int(v * 0.85)))
    halo2 = a.filter(ImageFilter.GaussianBlur(0.55 * S)).point(lambda v: min(255, int(v * 0.8)))
    over(img, solid(size, col, halo, 0.55))
    over(img, solid(size, col, halo2, 0.8))
    core = Image.new("RGBA", size, lerpc(col, (255, 255, 240), 0.35) + (0,))
    core.putalpha(a)
    over(img, core)
    thin = a.filter(ImageFilter.MinFilter(5)).filter(ImageFilter.GaussianBlur(S / 5))
    over(img, solid(size, lerpc(col, (255, 255, 255), 0.7), thin, 0.55))
    return img.resize((LAMP_CELL, LAMP_CELL), LANCZOS)


def needle_sprite(length, tail, width, shadow=False):
    S = 8
    w, h = width * S, (2 + length + tail + 2) * S
    size = (w, h)
    px = width / 2
    py = 2 + length
    hubr = 3.6 if width > 9 else 2.6
    half = 1.35 if width > 9 else 0.95
    blade = [(px - half, py), (px - 0.38, 2.0), (px + 0.38, 2.0), (px + half, py), (px + half * 1.15, py + tail), (px - half * 1.15, py + tail)]
    m = mask_layer(size, lambda d: d.polygon([(x * S, y * S) for x, y in blade], fill=255))
    hub = mask_layer(size, lambda d: d.ellipse([(px - hubr) * S, (py - hubr) * S, (px + hubr) * S, (py + hubr) * S], fill=255))
    out_size = (w * TPU // S, h * TPU // S)
    if shadow:
        both = ImageChops.lighter(m, hub).filter(ImageFilter.GaussianBlur(0.45 * S))
        return solid(size, (0, 0, 0), both, 0.5).resize(out_size, LANCZOS)
    body = blank(*size)
    left = mask_layer(size, lambda d: d.rectangle([0, 0, px * S, h], fill=255))
    over(body, solid(size, (255, 112, 62), ImageChops.multiply(m, left)))
    over(body, solid(size, (214, 40, 18), ImageChops.subtract(m, left)))
    ridge = mask_layer(size, lambda d: d.polygon([(px * S - 0.35 * S, (py - 1) * S), (px * S, 2.4 * S), (px * S + 0.1 * S, (py - 1) * S)], fill=255))
    over(body, solid(size, (255, 190, 130), ridge, 0.7))
    band = mask_layer(size, lambda d: d.rectangle([0, (py + hubr + 1.2) * S, w, (py + tail) * S], fill=255))
    over(body, solid(size, (60, 20, 14), ImageChops.multiply(m, band), 0.55))
    over(body, bevel(m, 3, (255, 214, 170), (110, 14, 6), 0.35, 0.4))
    hubimg = radial(size, ((px - 0.9) * S, (py - 1.0) * S), 0, hubr * S * 1.1, (84, 88, 100), (14, 15, 19))
    hubimg.putalpha(hub)
    over(body, hubimg)
    over(body, bevel(hub, 3, (140, 146, 160), (0, 0, 0), 0.5, 0.6))
    spec = mask_layer(size, lambda d: d.ellipse([(px - 1.9) * S, (py - 2.2) * S, (px - 0.6) * S, (py - 1.2) * S], fill=255)).filter(ImageFilter.GaussianBlur(0.25 * S))
    over(body, solid(size, (255, 255, 255), spec, 0.5))
    return body.resize(out_size, LANCZOS)


def dial_face(img, cx, cy, kind):
    """One main dial centred at (cx, cy) HUD units, drawn onto the supersampled face."""
    S = TPU * SS
    size = img.size
    R = 49.0
    cxp, cyp = cx * S, cy * S

    def circ(r):
        return mask_layer(size, lambda d: d.ellipse([cxp - r * S, cyp - r * S, cxp + r * S, cyp + r * S], fill=255))

    over(img, solid(size, (6, 7, 10), circ(R).filter(ImageFilter.GaussianBlur(S * 0.9)), 0.85))
    ringimg = vgrad(size, (92, 96, 108), (24, 26, 32))
    ringimg.putalpha(ImageChops.subtract(circ(R), circ(R - 2.6)))
    over(img, ringimg)
    over(img, bevel(circ(R), int(S * 0.45), (170, 176, 190), (4, 4, 8), 0.45, 0.6))
    inner = circ(R - 2.6)
    disc = radial(size, (cxp - 8 * S, cyp - 10 * S), 0, 62 * S, (34, 37, 44), (13, 14, 18))
    disc.putalpha(inner)
    over(img, disc)
    over(img, bevel(inner, int(S * 0.5), (2, 2, 4), (58, 62, 74), 0.7, 0.35))
    d = ImageDraw.Draw(img)
    dim = (168, 172, 184, 255)

    def tick(v, ang, major, col, r0=R - 4.0):
        r1 = R - (11.0 if major else 8.2)
        d.line([polar(cxp, cyp, r0 * S, ang(v)), polar(cxp, cyp, r1 * S, ang(v))], fill=col + (255,), width=int((1.5 if major else 0.8) * S))

    if kind == "tach":
        def ang(v):
            return -135 + 270 * v / 7.0
        zone = Image.new("L", size, 0)
        zd = ImageDraw.Draw(zone)
        a0, a1 = ang(6.0), ang(7.0)
        for k in range(60):
            t0 = a0 + (a1 - a0) * k / 60
            t1 = a0 + (a1 - a0) * (k + 1) / 60
            zd.polygon([polar(cxp, cyp, (R - 3.6) * S, t0), polar(cxp, cyp, (R - 3.6) * S, t1), polar(cxp, cyp, (R - 7.2) * S, t1), polar(cxp, cyp, (R - 7.2) * S, t0)], fill=255)
        over(img, solid(size, RED, zone))
        for i in range(15):
            v = i * 0.5
            tick(v, ang, i % 2 == 0, CREAM if v < 6.0 else (255, 214, 200))
        for n in range(8):
            lx, ly = polar(cxp, cyp, 29.0 * S, ang(n))
            d.text((lx, ly), str(n), font=font(8.6 * S), fill=(RED if n >= 6 else CREAM) + (255,), anchor="mm")
        d.text((cxp, cyp + 14.0 * S), "x1000", font=font(4.6 * S), fill=dim, anchor="mm")
        d.text((cxp, cyp + 19.2 * S), "r/min", font=font(4.6 * S), fill=dim, anchor="mm")
    else:
        def ang(v):
            return -135 + 270 * v / 220.0
        for i in range(23):
            tick(i * 10.0, ang, i % 2 == 0, CREAM)
        for i in range(12):
            lx, ly = polar(cxp, cyp, 28.6 * S, ang(i * 20))
            squeezed(img, lx, ly, str(i * 20), 6.4 * S, CREAM, 0.74 if i >= 5 else 0.9)
        d.text((cxp, cyp + 15.0 * S), "km/h", font=font(5.0 * S), fill=dim, anchor="mm")


def squeezed(img, x, y, txt, size, col, squeeze):
    """Centred label with its width squeezed, to fit three digits between neighbouring ticks."""
    fnt = font(size)
    box = fnt.getbbox(txt, anchor="mm")
    w, h = box[2] - box[0] + 8, box[3] - box[1] + 8
    tmp = blank(w, h)
    ImageDraw.Draw(tmp).text((w / 2, h / 2), txt, font=fnt, fill=col + (255,), anchor="mm")
    tmp = tmp.resize((max(1, int(w * squeeze)), h), LANCZOS)
    img.alpha_composite(tmp, (int(x - tmp.width / 2), int(y - h / 2)))


def gauge(img, cx, cy, r, a0, a1, ticks, labels, red_from=None, red_to=None):
    S = TPU * SS
    d = ImageDraw.Draw(img)
    size = img.size
    cxp, cyp = cx * S, cy * S
    if red_from is not None:
        zone = Image.new("L", size, 0)
        zd = ImageDraw.Draw(zone)
        n = 30
        for k in range(n):
            t0 = red_from + (red_to - red_from) * k / n
            t1 = red_from + (red_to - red_from) * (k + 1) / n
            zd.polygon([polar(cxp, cyp, (r + 0.4) * S, t0), polar(cxp, cyp, (r + 0.4) * S, t1), polar(cxp, cyp, (r - 2.0) * S, t1), polar(cxp, cyp, (r - 2.0) * S, t0)], fill=255)
        over(img, solid(size, RED, zone))
    for i in range(ticks + 1):
        a = a0 + (a1 - a0) * i / ticks
        major = i % 2 == 0
        col = RED if (red_from is not None and a >= red_from - 0.1) else CREAM
        d.line([polar(cxp, cyp, (r - (3.2 if major else 2.2)) * S, a), polar(cxp, cyp, (r + 0.2) * S, a)], fill=col + (255,), width=int((1.1 if major else 0.7) * S))
    for text, x, y, col, sz in labels:
        d.text((x * S, y * S), text, font=font(sz * S), fill=col + (255,), anchor="mm")


def window(img, x0, y0, x1, y1):
    S = TPU * SS
    size = img.size
    m = mask_layer(size, lambda d: d.rounded_rectangle([x0 * S, y0 * S, x1 * S, y1 * S], 1.6 * S, fill=255))
    g = vgrad(size, (4, 5, 7), (16, 18, 22))
    g.putalpha(m)
    over(img, g)
    over(img, bevel(m, int(S * 0.4), (2, 2, 4), (86, 92, 106), 0.8, 0.5))


def cluster_face():
    S = TPU * SS
    size = (FACE_W * S, FACE_H * S)
    img = blank(*size)
    body_m = mask_layer(size, lambda d: d.rounded_rectangle([0, 0, FACE_W * S - 1, FACE_H * S - 1], 9 * S, fill=255))
    base = vgrad(size, (30, 32, 38), (14, 15, 19))
    base.putalpha(body_m)
    over(img, base)
    edge = ImageChops.multiply(ImageChops.invert(body_m.filter(ImageFilter.GaussianBlur(5 * S))), body_m)
    over(img, solid(size, (2, 3, 6), edge, 0.75))
    hood_a = np.clip(1 - np.linspace(0, 1, size[1]) * 5.5, 0, 1)[:, None] * 150
    hood = Image.fromarray(np.repeat(hood_a, size[0], axis=1).astype(np.uint8), "L")
    over(img, solid(size, (0, 0, 0), ImageChops.multiply(hood, body_m)))
    rng = np.random.default_rng(7)
    grain = Image.fromarray((rng.random((size[1] // SS, size[0] // SS)) * 255).astype(np.uint8), "L").resize(size, Image.NEAREST).point(lambda v: int(v * 0.05))
    over(img, solid(size, (150, 156, 170), ImageChops.multiply(grain, body_m)))
    dial_face(img, 58, 56, "tach")
    dial_face(img, 198, 56, "speed")
    pod = mask_layer(size, lambda d: d.rounded_rectangle([107 * S, 58 * S, 149 * S, 110 * S], 7 * S, fill=255))
    over(img, solid(size, (6, 7, 10), pod.filter(ImageFilter.GaussianBlur(S * 0.8)), 0.8))
    pg = radial(size, (128 * S, 80 * S), 0, 40 * S, (28, 31, 37), (13, 14, 18))
    pg.putalpha(pod)
    over(img, pg)
    over(img, bevel(pod, int(S * 0.45), (2, 2, 4), (70, 76, 90), 0.7, 0.4))
    ex, ey = polar(128, 84, 20.5, -62)
    fx, fy = polar(128, 84, 20.5, 62)
    gauge(img, 128, 84, 17.0, -60, 60, 8, [("E", ex, ey, RED, 4.4), ("F", fx, fy, CREAM, 4.4)])
    gauge(img, 128, 105, 12.5, -50, 50, 6, [("C", 113.5, 99.5, (140, 190, 255), 4.2), ("H", 142.5, 99.5, RED, 4.2)], red_from=30, red_to=50)
    window(img, 121.4, 33.2, 134.6, 49.2)
    window(img, 113, 49.8, 143, 59.8)
    window(img, 27, 82.4, 85, 94)
    window(img, 180, 82.4, 216, 94)
    pump = blank(*size)
    symbol(ImageDraw.Draw(pump), 0, 5, 125.8 * S, 88.2 * S, 0.34 * S, (150, 156, 170, 255))
    over(img, pump)
    for idx, (gx, gy) in GHOSTS.items():
        col = [c for r, i, c in LAMPS if r == 0 and i == idx][0]
        g = blank(*size)
        symbol(ImageDraw.Draw(g), 0, idx, gx * S, gy * S, S, lerpc((20, 21, 26), col, 0.17) + (255,))
        over(img, g)
    for sx, sy in ((6, 6), (250, 6), (6, 106), (250, 106)):
        m = mask_layer(size, lambda dd: dd.ellipse([(sx - 1.6) * S, (sy - 1.6) * S, (sx + 1.6) * S, (sy + 1.6) * S], fill=255))
        sg = radial(size, ((sx - 0.5) * S, (sy - 0.5) * S), 0, 2 * S, (110, 114, 126), (26, 28, 34))
        sg.putalpha(m)
        over(img, sg)
        ImageDraw.Draw(img).line([((sx - 1.1) * S, (sy + 0.2) * S), ((sx + 0.8) * S, (sy - 0.6) * S)], fill=(10, 10, 14, 255), width=int(0.45 * S))
    over(img, bevel(body_m, int(S * 0.9), (120, 126, 142), (0, 0, 0), 0.5, 0.7))
    return img.resize((FACE_W * TPU, FACE_H * TPU), LANCZOS)


def cluster_glare():
    S = 4
    size = (FACE_W * S, FACE_H * S)
    out = blank(*size)
    yy, xx = np.mgrid[0:size[1], 0:size[0]]
    for cx in (58, 198):
        disc = mask_layer(size, lambda d: d.ellipse([(cx - 47) * S, (56 - 47) * S, (cx + 47) * S, (56 + 47) * S], fill=255))
        u = ((xx - cx * S) * 0.62 + (yy - 56 * S)) / S
        band = np.clip((-u - 10.0) / 16.0, 0, 1) * 0.16 + np.clip((-u - 28.0) / 8.0, 0, 1) * 0.04
        a = ImageChops.multiply(Image.fromarray((band * 255).astype(np.uint8), "L"), disc)
        over(out, solid(size, (226, 236, 255), a))
    body_m = mask_layer(size, lambda d: d.rounded_rectangle([0, 0, FACE_W * S - 1, FACE_H * S - 1], 9 * S, fill=255))
    top = Image.fromarray((np.repeat(np.clip(1 - np.linspace(0, 1, size[1]) * 14, 0, 1)[:, None], size[0], axis=1) * 60).astype(np.uint8), "L")
    over(out, solid(size, (220, 232, 255), ImageChops.multiply(top, body_m)))
    return out.resize((FACE_W, FACE_H), LANCZOS)


# ------------------------------------------------------------------ widgets
# Sheet layout (u, v, w, h), mirrored in client/GuiKit.java
ORANGE = (255, 138, 30)


def hexc(h):
    return tuple(int(h[i:i + 2], 16) for i in (1, 3, 5))


def sprite(w, h, fn):
    img = blank(w * SS, h * SS)
    fn(img)
    return img.resize((w, h), LANCZOS)


def body(img, w, h, r, outline, top, bottom, hi, lo, hi_a=0.55, lo_a=0.55, inset=1):
    """A bevelled rounded body: dark outline, vertical fill gradient, light top-left rim, dark bottom-right rim."""
    size = img.size
    outer = mask_layer(size, lambda d: d.rounded_rectangle([0, 0, w * SS - 1, h * SS - 1], r * SS, fill=255))
    inner = mask_layer(size, lambda d: d.rounded_rectangle([inset * SS, inset * SS, (w - inset) * SS - 1, (h - inset) * SS - 1], max(0, r - inset) * SS, fill=255))
    over(img, solid(size, outline, outer))
    g = vgrad(size, top, bottom)
    g.putalpha(inner)
    over(img, g)
    if hi is not None:
        over(img, bevel(inner, SS, hi, lo, hi_a, lo_a))
    return outer, inner


def inset_ring(img, inner, x0, y0, x1, y1, r, colour, alpha):
    ring = ImageChops.subtract(inner, mask_layer(img.size, lambda d: d.rounded_rectangle([x0 * SS, y0 * SS, x1 * SS - 1, y1 * SS - 1], r * SS, fill=255)))
    over(img, solid(img.size, colour, ImageChops.multiply(ring, inner), alpha))


def grain_rows(img, origin, period, amp, seed, mask, columns=0.0):
    """Periodic brushed streaks so the centre cell of a nine-slice tiles with no seam."""
    rng = np.random.default_rng(seed)
    rows = rng.normal(0, 1, period)
    cols = rng.normal(0, 1, period)
    size = img.size
    yy = (np.arange(size[1]) // SS - origin) % period
    xx = (np.arange(size[0]) // SS - origin) % period
    f = rows[yy][:, None] + columns * cols[xx][None, :]
    light = Image.fromarray(np.clip(f * amp, 0, 255).astype(np.uint8), "L")
    dark = Image.fromarray(np.clip(-f * amp, 0, 255).astype(np.uint8), "L")
    over(img, solid(size, (255, 255, 255), ImageChops.multiply(light, mask), 0.5))
    over(img, solid(size, (0, 0, 0), ImageChops.multiply(dark, mask), 0.5))


def panel_dark():
    def f(img):
        outer, inner = body(img, 28, 28, 3, hexc("#08090c"), hexc("#20232a"), hexc("#1a1c22"), hexc("#454a58"), hexc("#0e0f13"), 0.7, 0.6)
        inset_ring(img, inner, 3, 3, 25, 25, 2, hexc("#2c303a"), 0.5)
        grain_rows(img, 6, 16, 5, 11, inner, 0.7)
    return sprite(28, 28, f)


def panel_paper():
    def f(img):
        outer, inner = body(img, 28, 28, 3, hexc("#3a2610"), hexc("#efe3c4"), hexc("#e6d8b4"), hexc("#fbf3da"), hexc("#b79e6a"), 0.8, 0.7)
        inset_ring(img, inner, 2, 2, 26, 26, 2, hexc("#8a6a3a"), 0.55)
        grain_rows(img, 6, 16, 2, 12, inner, 1.8)
    return sprite(28, 28, f)


def panel_face():
    def f(img):
        outer, inner = body(img, 28, 28, 3, hexc("#07080a"), hexc("#34373f"), hexc("#25282e"), hexc("#7a808e"), hexc("#0c0d10"), 0.7, 0.7)
        grain_rows(img, 6, 16, 9, 13, inner, 0.15)
        inset_ring(img, inner, 2, 2, 26, 26, 2, hexc("#14161a"), 0.55)
    return sprite(28, 28, f)


def panel_lcd():
    def f(img):
        outer, inner = body(img, 28, 28, 3, hexc("#030303"), hexc("#1d1307"), hexc("#150d05"), hexc("#000000"), hexc("#5b5b66"), 0.6, 0.6)
        yy = (np.arange(img.size[1]) // SS - 6) % 2
        scan = np.where(yy == 1, 70, 0).astype(np.uint8)
        a = Image.fromarray(np.repeat(scan[:, None], img.size[0], axis=1), "L")
        over(img, solid(img.size, (0, 0, 0), ImageChops.multiply(a, inner), 0.5))
        shine = np.clip(1 - np.linspace(0, 1, img.size[1]) * 3.0, 0, 1)[:, None] * 26
        sh = Image.fromarray(np.repeat(shine, img.size[0], axis=1).astype(np.uint8), "L")
        over(img, solid(img.size, (255, 200, 120), ImageChops.multiply(sh, inner)))
    return sprite(28, 28, f)


def band():
    def f(img):
        outer, inner = body(img, 24, 20, 3, hexc("#08090c"), hexc("#363a45"), hexc("#1d1f25"), hexc("#6b7282"), hexc("#0c0d10"), 0.6, 0.6)
        grain_rows(img, 4, 16, 7, 14, inner, 0.0)
        line = mask_layer(img.size, lambda d: d.rectangle([SS, 16 * SS, 23 * SS, 18 * SS - 1], fill=255))
        over(img, solid(img.size, ORANGE, ImageChops.multiply(line, inner)))
        hl = mask_layer(img.size, lambda d: d.rectangle([SS, 16 * SS, 23 * SS, 17 * SS - 1], fill=255))
        over(img, solid(img.size, (255, 196, 120), ImageChops.multiply(hl, inner), 0.7))
    return sprite(24, 20, f)


BUTTON_PALETTE = {
    "dark": [("#3d424e", "#262930", "#6a7182", "#0a0b0e"), ("#4b515f", "#2e323b", "#808899", "#0a0b0e"),
             ("#1b1d22", "#23262c", "#0a0b0e", "#3a3f4b"), ("#1f2126", "#1b1d21", "#2c2f37", "#0c0d10")],
    "key": [("#33363e", "#1e2025", "#5a606e", "#08090b"), ("#3d414b", "#24262c", "#707888", "#08090b"),
            ("#141519", "#1c1e23", "#08090b", "#343842"), ("#1c1d21", "#17181b", "#26282e", "#0a0b0d")],
    "leather": [("#7a5530", "#5a3d21", "#a07a4a", "#2c1a09"), ("#8d6338", "#694829", "#b88d58", "#2c1a09"),
                ("#4a3119", "#573a1e", "#2c1a09", "#8a6538"), ("#54402a", "#4a3823", "#6a553a", "#30220f")],
}


def button(kind, state):
    top, bot, hi, lo = (hexc(c) for c in BUTTON_PALETTE[kind][state])

    def f(img):
        outline = hexc("#241507") if kind == "leather" else hexc("#07080a")
        outer, inner = body(img, 24, 20, 3, outline, top, bot, hi, lo, 0.8, 0.8)
        if state == 1:
            inset_ring(img, inner, 2, 2, 22, 18, 2, ORANGE, 0.85)
        if state == 2:
            band_m = mask_layer(img.size, lambda d: d.rectangle([SS, SS, 23 * SS, 3 * SS], fill=255))
            over(img, solid(img.size, (0, 0, 0), ImageChops.multiply(band_m, inner), 0.25))
        if kind == "key" and state != 2:
            lip = mask_layer(img.size, lambda d: d.rectangle([SS, 16 * SS, 23 * SS, 19 * SS], fill=255))
            over(img, solid(img.size, (0, 0, 0), ImageChops.multiply(lip, inner), 0.28))
    return sprite(24, 20, f)


ROW_COLOURS = {
    "dark_hover": ("#2b2f38", "#262a32", "#3a3f4b", "#171a20", None),
    "dark_sel": ("#ff9a2e", "#f07c10", "#ffc474", "#a8520a", "#5a2c00"),
    "paper_hover": ("#e0cf9f", "#d8c58f", "#f2e6c2", "#b79e6a", None),
    "paper_sel": ("#c9a060", "#b98b48", "#ddb878", "#7a5524", "#4a300e"),
    "card": ("#f4eedc", "#e8e0c8", "#fffaf0", "#b8ad8a", "#3a3326"),
    "card_hover": ("#fff6e2", "#f4e8cc", "#ffffff", "#c9a86a", "#ff8a1e"),
    "lcd_sel": ("#3a2208", "#2e1a06", "#5a3a12", "#1c1004", None),
}


def row_sprite(kind):
    cols = ROW_COLOURS[kind]
    top, bot, hi, lo = (hexc(c) for c in cols[:4])

    def f(img):
        if cols[4]:
            body(img, 24, 16, 3, hexc(cols[4]), top, bot, hi, lo, 0.8, 0.7)
        else:
            m = mask_layer(img.size, lambda d: d.rounded_rectangle([0, 0, 24 * SS - 1, 16 * SS - 1], 2 * SS, fill=255))
            g = vgrad(img.size, top, bot)
            g.putalpha(m)
            over(img, g)
            over(img, bevel(m, SS, hi, lo, 0.5, 0.5))
        if kind in ("card", "card_hover"):
            spine = mask_layer(img.size, lambda d: d.rectangle([SS, 2 * SS, 3 * SS - 1, 14 * SS], fill=255))
            over(img, solid(img.size, ORANGE, spine))
    return sprite(24, 16, f)


def scroll_sprite(thumb, paper):
    if not thumb:
        cols = ("#4a3414", "#cdb98b", "#d8c79c", "#a28c5c", "#f2e8c8") if paper else ("#060708", "#0d0e11", "#121317", "#05050a", "#2a2d35")
    else:
        cols = ("#4a2c08", "#8a6a3a", "#6e5128", "#bd9a62", "#3d2a0f") if paper else ("#5a2c00", "#ffa447", "#e8760d", "#ffd49a", "#a84e00")
    o, t, b, h, l = (hexc(c) for c in cols)

    def f(img):
        body(img, 6, 16, 2, o, t, b, h, l, 0.7, 0.7)
    return sprite(6, 16, f)


def knob():
    S = SS
    size = (32 * S, 32 * S)
    img = blank(*size)
    c = 16 * S

    def circ(r):
        return mask_layer(size, lambda d: d.ellipse([c - r * S, c - r * S, c + r * S, c + r * S], fill=255))

    over(img, solid(size, (0, 0, 0), circ(15.2).filter(ImageFilter.GaussianBlur(S * 0.7)), 0.5))
    over(img, solid(size, hexc("#07080a"), circ(14.5)))
    knurl = Image.new("L", size, 0)
    kd = ImageDraw.Draw(knurl)
    for k in range(28):
        a = k * 360 / 28
        kd.line([polar(c, c, 11.8 * S, a), polar(c, c, 14.2 * S, a)], fill=255, width=S)
    ring = radial(size, (c - 5 * S, c - 6 * S), 0, 22 * S, hexc("#555a66"), hexc("#1b1d22"))
    ring.putalpha(circ(14.0))
    over(img, ring)
    over(img, solid(size, hexc("#0a0b0e"), ImageChops.multiply(knurl, circ(14.0)), 0.8))
    cap = radial(size, (c - 4 * S, c - 5 * S), 0, 15 * S, hexc("#9aa0ae"), hexc("#3a3e48"))
    cap.putalpha(circ(10.5))
    over(img, cap)
    over(img, bevel(circ(10.5), S, hexc("#e8ecf6"), hexc("#14161b"), 0.7, 0.7))
    ImageDraw.Draw(img).line([(c, c - 3 * S), (c, c - 9.6 * S)], fill=ORANGE + (255,), width=int(1.7 * S))
    return img.resize((32, 32), LANCZOS)


def dog_ear():
    S = SS
    size = (24 * S, 24 * S)
    img = blank(*size)
    flap = mask_layer(size, lambda d: d.polygon([(24 * S, 0), (0, 24 * S), (24 * S, 24 * S)], fill=255))
    shadow = ImageChops.offset(flap.filter(ImageFilter.GaussianBlur(1.6 * S)), -S, -S)
    over(img, solid(size, (60, 36, 10), ImageChops.subtract(shadow, flap), 0.55))
    g = vgrad(size, hexc("#f7edcf"), hexc("#d8c58f"))
    g.putalpha(flap)
    over(img, g)
    over(img, bevel(flap, S, hexc("#fffaf0"), hexc("#8a6a3a"), 0.8, 0.5))
    ImageDraw.Draw(img).line([(24 * S - 1, 0), (0, 24 * S - 1)], fill=hexc("#6a4a22") + (255,), width=S)
    return img.resize((24, 24), LANCZOS)


def separators():
    out = blank(48, 2)
    for x0, a, b in ((0, "#0b0c0f", "#2e323b"), (16, "#a5895a", "#f7edd0"), (32, "#ff8a1e", "#8a4300")):
        for x in range(16):
            out.putpixel((x0 + x, 0), hexc(a) + (255,))
            out.putpixel((x0 + x, 1), hexc(b) + (255,))
    return out


def build_widgets():
    sheet = blank(256, 256)
    for (u, v), fn in (((0, 0), panel_dark), ((32, 0), panel_paper), ((64, 0), panel_face), ((96, 0), panel_lcd), ((128, 0), band)):
        sheet.paste(fn(), (u, v))
    for kind, x0, y in (("dark", 0, 32), ("key", 96, 32), ("leather", 0, 56)):
        for state in range(4):
            sheet.paste(button(kind, state), (x0 + 24 * state, y))
    for n, kind in enumerate(ROW_COLOURS):
        sheet.paste(row_sprite(kind), (24 * n, 80))
    for n, (thumb, paper) in enumerate(((False, False), (False, True), (True, False), (True, True))):
        sheet.paste(scroll_sprite(thumb, paper), (8 * n, 100))
    sheet.paste(separators(), (0, 120))
    sheet.paste(knob(), (0, 128))
    sheet.paste(dog_ear(), (40, 128))
    save(sheet, "widgets.png")


def build_cluster():
    sheet = blank(512, 512)
    sheet.paste(cluster_face(), (0, 0))
    sheet.paste(cluster_glare(), GLARE_XY)
    for length, tail, width, x, y in NEEDLES.values():
        sheet.paste(needle_sprite(length, tail, width), (x, y))
        sheet.paste(needle_sprite(length, tail, width, True), (x + width * TPU + 4, y))
    for row, idx, col in LAMPS:
        sheet.paste(glow_cell(row, idx, col), (idx * LAMP_CELL, LAMP_Y[row]))
    save(sheet, "cluster.png")
    with open(os.path.join(GUI, "cluster.png.mcmeta"), "w") as f:
        json.dump({"texture": {"blur": True}}, f, indent=2)
        f.write("\n")


if __name__ == "__main__":
    build_cluster()
    build_widgets()
    print("done gui")
