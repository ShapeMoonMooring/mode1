"""Shared raster helpers for the vehicle generators: wheel depth, tyre tread, brake discs, lamps, grilles and plates.

Everything works on PIL RGBA images or numpy arrays and is deterministic. Light falls from the upper left.
"""
import math

import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont


def _arr(img):
    return np.asarray(img.convert("RGBA")).astype(float)


def _img(a):
    return Image.fromarray(np.clip(a, 0, 255).astype(np.uint8), "RGBA")


def _shift(m, dy, dx, fill=0):
    """m moved by (dy, dx): out[y, x] = m[y - dy, x - dx]."""
    out = np.full_like(m, fill)
    h, w = m.shape[:2]
    ys, yd = (slice(0, h - dy), slice(dy, h)) if dy >= 0 else (slice(-dy, h), slice(0, h + dy))
    xs, xd = (slice(0, w - dx), slice(dx, w)) if dx >= 0 else (slice(-dx, w), slice(0, w + dx))
    out[yd, xd] = m[ys, xs]
    return out


def lum(a):
    return a[..., 0] * 0.30 + a[..., 1] * 0.59 + a[..., 2] * 0.11


def wheel_post(img, rr=None):
    """Gives a flat wheel face depth: lit bevels on spokes and rings, dark recess edges round the openings,
    a rim protector line and a shoulder highlight on the tyre wall. rr is the rim radius as a fraction of the face."""
    a = _arr(img)
    h, w = a.shape[:2]
    d = max(1, int(round(w / 96.0)))
    yy, xx = np.mgrid[0:h, 0:w].astype(float)
    c = (w - 1) / 2.0
    r = np.hypot(xx - c, yy - c) / (w / 2.0)
    op = a[..., 3] > 127
    L = lum(a)
    disc = r < 0.97
    hole = disc & ~op
    if rr is None:
        rr = 0.68
        prof = []
        for i in range(30, 97):
            m = op & (np.abs(r - i / 100.0) < 0.005)
            prof.append(L[m].mean() if m.any() else 0)
        for i in range(len(prof) - 1, 6, -1):
            if prof[i] > 62 and (i + 30) / 100.0 < 0.92:
                rr = (i + 31) / 100.0
                break
    inner = op & (r < rr + 0.015)
    rgb = a[..., :3].copy()
    # Bevels: a surface edge with an opening up-left of it is lit, with one down-right of it is in shade
    hole_ul = _shift(hole.astype(float), d, d) > 0.5
    hole_lr = _shift(hole.astype(float), -d, -d) > 0.5
    hole_ul2 = _shift(hole.astype(float), 2 * d, 2 * d) > 0.5
    hole_lr2 = _shift(hole.astype(float), -2 * d, -2 * d) > 0.5
    lit = op & hole_ul
    shade = op & hole_lr
    rgb[lit] = rgb[lit] * 1.28 + np.array([10, 8, 2])
    rgb[shade] = rgb[shade] * 0.58 * np.array([0.96, 0.98, 1.06])
    rgb[op & ~lit & hole_lr2 & ~shade & inner] *= 0.84
    # Lum emboss inside the rim: ring and spoke steps get a lit and a shaded edge
    ok = op & _shift(op.astype(float), d, d).astype(bool) & _shift(op.astype(float), -d, -d).astype(bool)
    dl = _shift(L, d, d) - _shift(L, -d, -d)
    emb = np.clip(dl * 0.45, -38, 38) * (ok & inner & ~lit & ~shade)
    rgb += emb[..., None] * np.array([1.0, 1.0, 1.04])
    # Tyre wall: a rim protector ridge, a calm wall, a lighter shoulder and a dark edge
    wall = op & ~inner & disc
    t = (r - rr) / max(0.02, 0.97 - rr)
    prof = np.interp(t, [0, 0.10, 0.22, 0.5, 0.78, 0.9, 1.0], [0.62, 1.30, 0.86, 0.96, 1.22, 0.95, 0.60])
    rgb[wall] = rgb[wall] * prof[wall][..., None] + np.array([1.5, 2.0, 4.0]) * (prof[wall][..., None] - 0.8) * 4
    # A fine bright lip where the rim meets the tyre
    lip = op & (np.abs(r - rr) < 1.2 * d / (w / 2.0))
    rgb[lip & (xx + yy < 2 * c)] = rgb[lip & (xx + yy < 2 * c)] * 1.18 + 8
    rgb[lip & (xx + yy >= 2 * c)] *= 0.75
    a[..., :3] = rgb
    return _img(a)


def _lerp(t, xs, ys):
    return np.interp(t, xs, ys)


def tread_tile(kind="road", u=128, v=64):
    """A tyre tread tile, u across the tread and v round the wheel; it repeats along v without a seam."""
    yy, xx = np.mgrid[0:v, 0:u].astype(float)
    U = (xx + 0.5) / u
    V = (yy + 0.5) / v
    rub = np.zeros((v, u))
    gap = np.zeros((v, u), bool)
    if kind == "mud":
        # Staggered lugs across the tread, a shallow centre, bridged shoulders
        col = np.floor(U * 4).astype(int)
        lu = (U * 4) % 1.0
        stag = (col % 2) * 0.5
        lv = (V * 2 + stag) % 1.0
        # a lug is an inclined block: a slanted leading edge
        sl = (lv + (lu - 0.5) * 0.30) % 1.0
        inl = (lu > 0.10) & (lu < 0.90) & (sl > 0.12) & (sl < 0.86)
        gap = ~inl
        # surface height: raised top, lit on its upper edge
        top = np.minimum(np.minimum(lu - 0.10, 0.90 - lu) * 40, np.minimum(sl - 0.12, 0.86 - sl) * 24)
        top = np.clip(top, 0, 1)
        shade = 0.74 + 0.22 * top
        hi = ((sl - 0.12) * 24 < 1.0) & inl
        lo = ((0.86 - sl) * 24 < 1.0) & inl
        lft = ((lu - 0.10) * 40 < 1.0) & inl
        px = np.where(inl, 44.0 * shade, 11.0)
        px = px + hi * 13 + lft * 8 - lo * 9
        rub = px
    else:
        # Four ribs with a lateral groove pattern: circumferential grooves, zig-zag sipes across the blocks
        g1 = np.abs(U - 0.23) < 0.035
        g2 = np.abs(U - 0.77) < 0.035
        g3 = np.abs(U - 0.5) < 0.012
        zig = np.abs(((V * 4 + 0.35 * np.sin(U * 25.0)) % 1.0) - 0.5) < 0.07
        sh_sipe = (U < 0.16) | (U > 0.84)
        notch = zig & ((U < 0.2) | (U > 0.8) | ((U > 0.3) & (U < 0.7)))
        gap = g1 | g2
        px = np.full((v, u), 40.0)
        px = px + _lerp(np.abs(U - 0.5), [0, 0.2, 0.4, 0.5], [3, 1, -5, -12])
        px = np.where(notch, 21.0, px)
        px = np.where(g3, 28.0, px)
        px = np.where(gap, 10.0, px)
        # lit left edge of each rib, shaded right edge
        e = _shift(gap.astype(float), 0, 1) > 0.5
        e2 = _shift(gap.astype(float), 0, -1) > 0.5
        px = px + (e & ~gap) * -6 + (e2 & ~gap) * 9
        rub = px
    # the tyre is blue-black: a cool tint, never pure black
    out = np.stack([rub * 0.97, rub * 0.99, rub * 1.08 + 1.0, np.full_like(rub, 255)], -1)
    return _img(out)


def brake_disc(size=96, vented=True, caliper=(176, 42, 36), fit=1.0):
    """What is seen through a wheel's openings: a drilled brake disc, its hat, the lug bolts and a caliper."""
    s = size
    img = Image.new("RGBA", (s, s), (10, 10, 12, 255))
    a = _arr(img)
    yy, xx = np.mgrid[0:s, 0:s].astype(float)
    c = (s - 1) / 2.0
    r = np.hypot(xx - c, yy - c) / (s / 2.0) / fit
    ang = np.arctan2(yy - c, xx - c)
    base = np.full((s, s), 16.0)
    # the shadowed back plate and the disc's friction ring with turned grooves
    ring = (r > 0.34) & (r < 0.80)
    f = 122 + 14 * np.sin(r * 120) + 6 * np.cos(ang * 2.0 - 0.8)
    f = f * (1.0 - 0.28 * np.clip((r - 0.7) / 0.1, 0, 1))
    base = np.where(ring, f, base)
    base = np.where((r > 0.78) & (r < 0.82), 60, base)
    # radial vent slots, cross-drilled holes
    if vented:
        for i in range(24):
            a0 = i * 2 * math.pi / 24
            dd = np.abs(((ang - a0 + math.pi) % (2 * math.pi)) - math.pi) * r * s / 2
            base = np.where(ring & (dd < 0.9) & (r > 0.46) & (r < 0.70), 58, base)
    # hat and hub with lug bolt holes
    base = np.where(r < 0.34, 48 + 22 * np.clip(1 - np.hypot(xx - c + 8, yy - c + 8) / (0.34 * s / 2 * 1.6), 0, 1), base)
    base = np.where((r > 0.30) & (r < 0.34), 24, base)
    rgb = np.stack([base, base * 1.01, base * 1.05], -1)
    for i in range(5):
        a0 = i * 2 * math.pi / 5 - math.pi / 2
        bx, by = c + 0.20 * fit * (s / 2) * math.cos(a0), c + 0.20 * fit * (s / 2) * math.sin(a0)
        m = np.hypot(xx - bx, yy - by) < 0.045 * s
        rgb[m] = (150, 154, 160)
        m2 = np.hypot(xx - bx, yy - by) < 0.022 * s
        rgb[m2] = (36, 38, 42)
    # the caliper on the upper right, in its own colour
    cal = (np.abs(ang + 0.9) < 0.46) & (r > 0.50) & (r < 0.92)
    cs = np.array(caliper, float)
    rgb[cal] = cs[None] * (0.55 + 0.45 * (1 - (r[cal] - 0.5) / 0.42))[..., None]
    edge = cal & ((np.abs(ang + 0.9) > 0.42) | (r > 0.88) | (r < 0.54))
    rgb[edge] *= 0.55
    a[..., :3] = rgb
    return _img(a)


def drum_face(size=96):
    """A finned brake drum seen end on, for lorries and the wells of steel wheels."""
    s = size
    yy, xx = np.mgrid[0:s, 0:s].astype(float)
    c = (s - 1) / 2.0
    r = np.hypot(xx - c, yy - c) / (s / 2.0)
    ang = np.arctan2(yy - c, xx - c)
    base = np.full((s, s), 13.0)
    base = np.where(r < 0.86, 30 + 8 * np.cos(ang * 1.0 - 0.8), base)
    fins = np.abs(np.sin(ang * 18)) > 0.82
    base = np.where((r > 0.5) & (r < 0.84) & fins, 46, base)
    base = np.where((r > 0.84) & (r < 0.87), 58, base)
    base = np.where(r < 0.28, 42, base)
    base = np.where((r > 0.26) & (r < 0.30), 20, base)
    rgb = np.stack([base, base * 1.01, base * 1.06], -1)
    for i in range(8):
        a0 = i * 2 * math.pi / 8
        bx, by = c + 0.40 * (s / 2) * math.cos(a0), c + 0.40 * (s / 2) * math.sin(a0)
        rgb[np.hypot(xx - bx, yy - by) < 0.05 * s] = (96, 100, 106)
    out = np.dstack([rgb, np.full((s, s, 1), 255.0)])
    return _img(out)


def lamp_post(img, gloss=1.0):
    """Moulded depth for a lamp lens or reflector: lit and shaded rib edges, a recessed rim under the gasket and a soft sheen."""
    a = _arr(img)
    h, w = a.shape[:2]
    d = max(1, int(round(min(w, h) / 40.0)))
    L = lum(a)
    ok = (_shift(np.ones((h, w)), d, d) > 0.5) & (_shift(np.ones((h, w)), -d, -d) > 0.5)
    dl = _shift(L, d, d) - _shift(L, -d, -d)
    emb = np.clip(dl * 0.5, -30, 30) * ok
    yy, xx = np.mgrid[0:h, 0:w].astype(float)
    edge = np.minimum(np.minimum(xx, w - 1 - xx), np.minimum(yy, h - 1 - yy)) / float(min(w, h))
    rim = 1.0 - 0.14 * np.clip(1.0 - np.abs(edge - 0.09) / 0.05, 0, 1)
    sheen = np.clip(1.0 - np.hypot((xx / w - 0.28) * 1.2, (yy / h - 0.22)) / 0.42, 0, 1) ** 2
    rgb = a[..., :3] * rim[..., None] + emb[..., None] * np.array([1.0, 1.0, 1.05])
    rgb = rgb + (sheen * 16 * gloss)[..., None] * np.array([1.0, 1.0, 1.05])
    a[..., :3] = rgb
    return _img(a)


def relief(img, strength=0.5, clip=34, d=None, alpha_only=False):
    """Lit upper-left and shaded lower-right edges wherever tone steps: slats, characters, borders, moulded ribs."""
    a = _arr(img)
    h, w = a.shape[:2]
    d = d or max(1, int(round(min(w, h) / 60.0)))
    L = lum(a)
    ok = (_shift(np.ones((h, w)), d, d) > 0.5) & (_shift(np.ones((h, w)), -d, -d) > 0.5) & (a[..., 3] > 127)
    dl = _shift(L, d, d) - _shift(L, -d, -d)
    emb = np.clip(dl * strength, -clip, clip) * ok
    a[..., :3] += emb[..., None] * np.array([1.0, 1.0, 1.04])
    return _img(a)


def paint_lines(sh, paint_mask):
    """Shut-line crispness for a greyscale shade map: thin dark seams get a faint light edge below and right of them
    and a little more depth, and the panel's own edges fall off slightly (ambient occlusion in the creases)."""
    s = sh.astype(float)
    h, w = s.shape
    k = 7
    pad = np.pad(s, k // 2, mode="edge")
    mean = sum(pad[i:i + h, j:j + w] for i in range(k) for j in range(k)) / (k * k)
    dark = np.clip(mean - s - 14, 0, 60) * paint_mask
    dark = np.where(dark > 0, np.minimum(dark, 40), 0)
    out = s - dark * 0.35
    out += (_shift(dark, 1, 0) + _shift(dark, 0, 1)) * 0.42
    yy, xx = np.mgrid[0:h, 0:w].astype(float)
    e = np.minimum(np.minimum(xx, w - 1 - xx), np.minimum(yy, h - 1 - yy))
    out *= (1.0 - 0.06 * np.clip(1.0 - e / 5.0, 0, 1) * paint_mask)
    return np.clip(out, 0, 255)
