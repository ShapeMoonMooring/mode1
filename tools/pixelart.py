"""Small pixel-art toolkit shared by the item and block texture generators: hue-shifted ramps, masks,
shaded fills, selective outlines and tileable noise. Needs numpy and Pillow; everything is deterministic."""
import colorsys

import numpy as np
from PIL import Image, ImageDraw

BAYER = np.array([[0, 8, 2, 10], [12, 4, 14, 6], [3, 11, 1, 9], [15, 7, 13, 5]], dtype=float) / 16.0 - 0.5


def hexc(s):
    s = s.lstrip("#")
    return tuple(int(s[i:i + 2], 16) for i in (0, 2, 4))


def _hue_toward(h, target, amt):
    d = ((target - h + 0.5) % 1.0) - 0.5
    return (h + d * amt) % 1.0


def tone(base, f):
    """Shifts a colour along the ramp axis: f in -1 (deep shadow) .. +1 (highlight), hue-shifting both ways."""
    r, g, b = [c / 255.0 for c in base[:3]]
    h, s, v = colorsys.rgb_to_hsv(r, g, b)
    if f < 0:
        a = -f
        h = _hue_toward(h, 0.68, 0.16 * a)
        s = min(1.0, s * (1 + 0.22 * a) + 0.03 * a)
        v = v * (1 - 0.52 * a)
    else:
        h = _hue_toward(h, 0.12, 0.10 * f)
        s = s * (1 - 0.34 * f)
        v = v + (0.97 - v) * 0.62 * f
    r, g, b = colorsys.hsv_to_rgb(h, max(0, min(1, s)), max(0, min(1, v)))
    return (int(round(r * 255)), int(round(g * 255)), int(round(b * 255)))


def ramp(base, n=5):
    """n tones from deep shadow to highlight; the base colour sits in the middle-low part."""
    if isinstance(base, str):
        base = hexc(base)
    out = []
    for i in range(n):
        f = (i / (n - 1)) * 2 - 1
        out.append(tone(base, f * 0.95 if f < 0 else f * 0.85))
    return out


def mix(a, b, t):
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3))


INK = (20, 22, 28)
WHITE = (246, 244, 238)


# ------------------------------------------------------------------ masks

def mask(w, h, fn):
    im = Image.new("L", (w, h), 0)
    fn(ImageDraw.Draw(im))
    return np.array(im) > 0


def ellipse_mask(w, h, box):
    box = tuple(int(round(v)) for v in box)
    return mask(w, h, lambda d: d.ellipse(box, fill=255))


def poly_mask(w, h, pts):
    return mask(w, h, lambda d: d.polygon(pts, fill=255))


def rect_mask(w, h, box, r=0):
    if r:
        return mask(w, h, lambda d: d.rounded_rectangle(box, r, fill=255))
    return mask(w, h, lambda d: d.rectangle(box, fill=255))


def line_mask(w, h, pts, width=1):
    return mask(w, h, lambda d: d.line(pts, fill=255, width=width, joint="curve"))


def grid(w, h):
    ys, xs = np.mgrid[0:h, 0:w]
    return xs.astype(float), ys.astype(float)


# ------------------------------------------------------------------ sprite

class Sprite:
    def __init__(self, w=32, h=32):
        self.w, self.h = w, h
        self.a = np.zeros((h, w, 4), dtype=np.uint8)
        self.X, self.Y = grid(w, h)

    def paint(self, m, colour):
        self.a[m] = tuple(colour[:3]) + (255,)

    def fill(self, m, rmp, t, dither=0.0):
        """Shades mask m with ramp rmp; t is a 0..1 field (array or scalar), dither adds ordered dither strength."""
        n = len(rmp)
        t = np.broadcast_to(np.asarray(t, dtype=float), (self.h, self.w))
        bay = np.tile(BAYER, (self.h // 4 + 1, self.w // 4 + 1))[:self.h, :self.w]
        idx = np.clip(np.floor(t * n + bay * dither * n * 0.5).astype(int), 0, n - 1)
        pal = np.array(rmp, dtype=np.uint8)
        self.a[m, :3] = pal[idx][m]
        self.a[m, 3] = 255

    def px(self, x, y, colour):
        x, y = int(round(x)), int(round(y))
        if 0 <= x < self.w and 0 <= y < self.h:
            self.a[y, x] = tuple(colour[:3]) + (255,)

    def rect(self, x0, y0, x1, y1, colour):
        self.a[y0:y1 + 1, x0:x1 + 1] = tuple(colour[:3]) + (255,)

    def hline(self, x0, x1, y, colour):
        self.rect(x0, y, x1, y, colour)

    def vline(self, x, y0, y1, colour):
        self.rect(x, y0, x, y1, colour)

    def opaque(self):
        return self.a[:, :, 3] > 0

    def outline(self, darken=0.55, diagonal=False):
        """Adds a 1px selective outline around the silhouette in a darkened version of the touching colour."""
        op = self.opaque()
        out = self.a.copy()
        h, w = op.shape
        nbrs = [(-1, 0), (1, 0), (0, -1), (0, 1)]
        if diagonal:
            nbrs += [(-1, -1), (1, -1), (-1, 1), (1, 1)]
        for y in range(h):
            for x in range(w):
                if op[y, x]:
                    continue
                cols = []
                for dx, dy in nbrs:
                    xx, yy = x + dx, y + dy
                    if 0 <= xx < w and 0 <= yy < h and op[yy, xx]:
                        cols.append(self.a[yy, xx, :3].astype(float))
                if cols:
                    c = tuple(int(v) for v in np.mean(cols, axis=0))
                    c = tone(c, -darken)
                    c = tuple(max(a, b) for a, b in zip(c, (14, 15, 20)))
                    out[y, x] = c + (255,)
        self.a = out

    def inner_outline(self, m, colour_fn=None, darken=0.5):
        """Darkens the edge pixels of mask m (inside it) for a crisp contour."""
        edge = m & ~erode(m)
        for y, x in zip(*np.nonzero(edge)):
            c = tuple(self.a[y, x, :3])
            self.a[y, x, :3] = colour_fn(c) if colour_fn else tone(c, -darken)

    def image(self):
        return Image.fromarray(self.a, "RGBA")

    def save(self, path):
        self.image().save(path)


def erode(m):
    o = m.copy()
    o[1:, :] &= m[:-1, :]
    o[:-1, :] &= m[1:, :]
    o[:, 1:] &= m[:, :-1]
    o[:, :-1] &= m[:, 1:]
    o[0, :] = False
    o[-1, :] = False
    o[:, 0] = False
    o[:, -1] = False
    return o


def shift(m, dx, dy):
    o = np.zeros_like(m)
    h, w = m.shape
    ys = slice(max(0, dy), min(h, h + dy))
    yd = slice(max(0, -dy), min(h, h - dy))
    xs = slice(max(0, dx), min(w, w + dx))
    xd = slice(max(0, -dx), min(w, w - dx))
    o[ys, xs] = m[yd, xd]
    return o


# ------------------------------------------------------------------ lighting fields

def lin(sp, x0, y0, x1, y1):
    """0..1 field running from (x0,y0) to (x1,y1)."""
    dx, dy = x1 - x0, y1 - y0
    L = dx * dx + dy * dy
    return np.clip(((sp.X - x0) * dx + (sp.Y - y0) * dy) / L, 0, 1)


def cyl(sp, p0, p1, width, light=(-0.6, -0.8), bias=0.5):
    """Cylinder shading field for a bar from p0 to p1: lit on the upper-left side."""
    p0, p1 = np.array(p0, float), np.array(p1, float)
    ax = p1 - p0
    ax /= np.hypot(*ax)
    nrm = np.array([-ax[1], ax[0]])
    s = ((sp.X - (p0[0])) * nrm[0] + (sp.Y - p0[1]) * nrm[1]) / (width / 2.0)
    s = np.clip(s, -1, 1)
    facing = nrm @ np.array(light)
    if facing < 0:
        s = -s
    # s=-1 faces the light
    bulge = np.sqrt(np.clip(1 - s * s, 0, 1))
    lam = (-s) * 0.55 + bulge * 0.45
    return np.clip(bias + lam * 0.55, 0, 1)


def sphere(sp, cx, cy, r, light=(-0.45, -0.6)):
    dx = (sp.X - cx) / r
    dy = (sp.Y - cy) / r
    z = np.sqrt(np.clip(1 - dx * dx - dy * dy, 0, 1))
    lx, ly = light
    lz = np.sqrt(max(0.0, 1 - lx * lx - ly * ly))
    d = dx * lx + dy * ly + z * lz
    return np.clip(0.18 + d * 0.8, 0, 1)


# ------------------------------------------------------------------ textures

def vnoise(size, cells, seed, wrap=True):
    """Tileable smooth value noise in 0..1 sampled on a size x size (or (w,h)) grid."""
    w, h = (size, size) if isinstance(size, int) else size
    rnd = np.random.RandomState(seed)
    g = rnd.rand(cells, cells)
    ys, xs = np.mgrid[0:h, 0:w]
    fx = xs / w * cells
    fy = ys / h * cells
    x0 = np.floor(fx).astype(int)
    y0 = np.floor(fy).astype(int)
    tx = fx - x0
    ty = fy - y0
    tx = tx * tx * (3 - 2 * tx)
    ty = ty * ty * (3 - 2 * ty)
    x1 = (x0 + 1) % cells
    y1 = (y0 + 1) % cells
    x0 %= cells
    y0 %= cells
    a = g[y0, x0] * (1 - tx) + g[y0, x1] * tx
    b = g[y1, x0] * (1 - tx) + g[y1, x1] * tx
    return a * (1 - ty) + b * ty


def fbm(size, seed, octaves=((4, 1.0), (8, 0.5), (16, 0.25))):
    tot = 0
    acc = 0
    for i, (cells, amp) in enumerate(octaves):
        acc = acc + vnoise(size, cells, seed + i * 101) * amp
        tot += amp
    return acc / tot


def rand01(h, w, seed):
    return np.random.RandomState(seed).rand(h, w)


def to_image(a):
    return Image.fromarray(a, "RGBA")


def tex_from_ramp(t, rmp, alpha=255):
    pal = np.array(rmp, dtype=np.uint8)
    idx = np.clip(np.floor(t * len(rmp)).astype(int), 0, len(rmp) - 1)
    out = np.zeros(t.shape + (4,), dtype=np.uint8)
    out[..., :3] = pal[idx]
    out[..., 3] = alpha
    return out
