"""32x32 block textures and element models for the pump, desk and the village furniture.

Textures are painted where each box stands (faces without a "uv" take the part of the texture they lie over),
so they are opaque everywhere: solid-layer blocks cannot use transparency.
"""
import math

import numpy as np

from pixelart import (INK, Sprite, WHITE, erode, fbm, hexc, mix, ramp, rand01, tone, vnoise)

N = 32


def new(base):
    sp = Sprite(N, N)
    sp.a[:, :, :3] = base[:3]
    sp.a[:, :, 3] = 255
    return sp


def el(box, faces, shade=True, rotation=None):
    """box = (x0,y0,z0,x1,y1,z1); faces = {side: texture | (texture, [u0,v0,u1,v1] in px of a 32 sheet)}."""
    out = {"from": list(box[:3]), "to": list(box[3:]), "faces": {}}
    if not shade:
        out["shade"] = False
    if rotation:
        out["rotation"] = rotation
    for side, t in faces.items():
        if isinstance(t, tuple):
            out["faces"][side] = {"uv": [v / 2.0 for v in t[1]], "texture": "#" + t[0]}
        else:
            out["faces"][side] = {"texture": "#" + t}
    return out


def mean_tone(rmp):
    return rmp[len(rmp) // 2]


def bevel_panel(sp, x0, y0, x1, y1, rmp, base_t=0.5, light=1):
    """A raised rectangular panel: lit top/left edge, shaded bottom/right edge."""
    sp.rect(x0, y0, x1, y1, rmp[int(base_t * (len(rmp) - 1))])
    sp.hline(x0, x1, y0, rmp[-2])
    sp.vline(x0, y0, y1, rmp[-2])
    sp.hline(x0, x1, y1, rmp[0])
    sp.vline(x1, y0, y1, rmp[1])


def inset_panel(sp, x0, y0, x1, y1, rmp, base_t=0.5):
    sp.rect(x0, y0, x1, y1, rmp[int(base_t * (len(rmp) - 1))])
    sp.hline(x0, x1, y0, rmp[0])
    sp.vline(x0, y0, y1, rmp[1])
    sp.hline(x0, x1, y1, rmp[-1])
    sp.vline(x1, y0, y1, rmp[-2])


FONT35 = {
    "0": ("111", "101", "101", "101", "111"), "1": ("010", "110", "010", "010", "111"),
    "2": ("111", "001", "111", "100", "111"), "3": ("111", "001", "111", "001", "111"),
    "4": ("101", "101", "111", "001", "001"), "5": ("111", "100", "111", "001", "111"),
    "6": ("111", "100", "111", "101", "111"), "7": ("111", "001", "010", "010", "010"),
    "8": ("111", "101", "111", "101", "111"), "9": ("111", "101", "111", "001", "111"),
    "A": ("111", "101", "111", "101", "101"), "C": ("111", "100", "100", "100", "111"),
    "E": ("111", "100", "110", "100", "111"), "F": ("111", "100", "110", "100", "100"),
    "L": ("100", "100", "100", "100", "111"), "O": ("111", "101", "101", "101", "111"),
    "P": ("111", "101", "111", "100", "100"), "R": ("110", "101", "110", "101", "101"),
    "S": ("111", "100", "111", "001", "111"), "U": ("101", "101", "101", "101", "111"),
    "T": ("111", "010", "010", "010", "010"), "I": ("111", "010", "010", "010", "111"),
    "K": ("101", "101", "110", "101", "101"), "Y": ("101", "101", "010", "010", "010"),
    "N": ("111", "101", "101", "101", "101"), "D": ("110", "101", "101", "101", "110"),
    "G": ("111", "100", "101", "101", "111"), "B": ("110", "101", "110", "101", "110"),
    "M": ("101", "111", "111", "101", "101"), "H": ("101", "101", "111", "101", "101"),
    "W": ("101", "101", "111", "111", "101"), "V": ("101", "101", "101", "101", "010"),
    ".": ("0", "0", "0", "0", "1"), " ": ("00", "00", "00", "00", "00"), "-": ("000", "000", "111", "000", "000"),
    "/": ("001", "001", "010", "100", "100"), ":": ("0", "1", "0", "1", "0"),
}


def text(sp, x, y, s, colour, spacing=1):
    for ch in s:
        g = FONT35[ch]
        for r, bits in enumerate(g):
            for c, b in enumerate(bits):
                if b == "1":
                    sp.px(x + c, y + r, colour)
        x += len(g[0]) + spacing
    return x


def text_width(s, spacing=1):
    return sum(len(FONT35[c][0]) + spacing for c in s) - spacing


def rivet(sp, x, y, rmp):
    sp.px(x, y, rmp[-2])
    sp.px(x + 1, y + 1, rmp[0])


def scuff(sp, rnd, rmp, n, region, tone_idx=-2):
    """A few deliberate edge chips: short bright flecks on light-facing edges."""
    x0, y0, x1, y1 = region
    for _ in range(n):
        x = rnd.randint(x0, x1)
        y = rnd.randint(y0, y1)
        sp.px(x, y, rmp[tone_idx])
        if rnd.random() < 0.5:
            sp.px(x + 1, y, rmp[tone_idx - 1])


# ------------------------------------------------------------------ fuel pump

PUMP_RED = ramp((200, 36, 32), 7)
CREAM = ramp((236, 228, 204), 5)
STEEL = ramp((150, 156, 168), 6)
CONC = ramp((120, 120, 124), 6)
RUBBER = ramp((54, 58, 70), 5)


def _pump_body_base(sp, x0, x1, y0, y1, lit=True):
    """Painted red sheet metal with a lit left edge and a shaded right edge."""
    h = y1 - y0 + 1
    for x in range(x0, x1 + 1):
        t = (x - x0) / max(1, x1 - x0)
        idx = 4 if t < 0.12 else (3 if t < 0.35 else (2 if t < 0.8 else 1))
        sp.vline(x, y0, y1, PUMP_RED[idx])
    sp.vline(x1, y0, y1, PUMP_RED[0])
    sp.vline(x0, y0, y1, PUMP_RED[5])


def pump_textures():
    rnd = __import__("random").Random(1801)
    # ---- front (north and south faces)
    f = new(PUMP_RED[3])
    f.fill(f.opaque(), PUMP_RED, 0.5)
    _pump_body_base(f, 4, 27, 0, 27)
    # roof
    f.rect(4, 0, 27, 1, CREAM[3]); f.hline(4, 27, 0, CREAM[4]); f.hline(4, 27, 1, CREAM[1])
    f.vline(27, 0, 1, CREAM[0]); f.px(4, 0, CREAM[4])
    # head with the display window
    f.rect(6, 2, 25, 9, PUMP_RED[3]); f.vline(6, 2, 9, PUMP_RED[5]); f.vline(7, 2, 9, PUMP_RED[4]); f.vline(25, 2, 9, PUMP_RED[0]); f.vline(24, 2, 9, PUMP_RED[1])
    f.hline(6, 25, 2, PUMP_RED[5])
    f.hline(6, 25, 9, PUMP_RED[0])
    f.rect(8, 3, 23, 8, STEEL[1])
    f.rect(9, 4, 22, 8, (16, 26, 24))
    f.hline(9, 22, 4, (10, 16, 16))
    f.hline(8, 23, 3, STEEL[4]); f.vline(8, 3, 8, STEEL[3]); f.hline(8, 23, 8, STEEL[0]) if False else None
    f.hline(9, 22, 8, STEEL[1])
    # LCD readout: litres and price
    text(f, 10, 4, "42.7", (110, 232, 150)) if False else None
    x = text(f, 10, 4, "42", (116, 238, 150)); f.px(x, 8, (116, 238, 150)); x += 2
    text(f, x, 4, "7", (116, 238, 150))
    for yy in (4, 5, 6, 7):
        f.px(22, yy, (60, 110, 80)) if False else None
    # glint across the glass
    f.px(10, 4, (180, 250, 210)); f.px(9, 5, (80, 140, 120))
    # body
    f.hline(6, 25, 10, PUMP_RED[0])
    f.hline(6, 25, 11, PUMP_RED[5])
    # brand plaque
    f.rect(8, 13, 24, 18, CREAM[3]); f.hline(8, 24, 13, CREAM[4]); f.vline(8, 13, 18, CREAM[4]); f.hline(8, 24, 18, CREAM[1]); f.vline(24, 13, 18, CREAM[1])
    f.hline(8, 24, 12, PUMP_RED[0]); f.hline(8, 24, 19, PUMP_RED[0]); f.vline(7, 12, 19, PUMP_RED[0]); f.vline(25, 12, 19, PUMP_RED[0])
    text(f, 9, 14, "FUEL", PUMP_RED[1])
    # grade buttons
    f.rect(9, 21, 22, 24, STEEL[0]); f.hline(9, 22, 21, STEEL[1]); f.hline(9, 22, 24, STEEL[3])
    for i, c in enumerate(((60, 190, 90), (240, 200, 60), (70, 130, 220))):
        bx = 10 + i * 4
        f.rect(bx, 22, bx + 2, 23, c)
        f.hline(bx, bx + 2, 22, tone(c, 0.7)); f.hline(bx, bx + 2, 23, tone(c, -0.5))
    f.px(21, 22, (220, 50, 40)); f.px(21, 23, (130, 24, 24))
    # kick plate
    f.rect(6, 26, 25, 27, PUMP_RED[1]); f.hline(6, 25, 26, PUMP_RED[0]); f.hline(6, 25, 27, PUMP_RED[2])
    # plinth: dark concrete with bolts
    f.rect(4, 28, 27, 31, CONC[2]); f.hline(4, 27, 28, CONC[4]); f.hline(4, 27, 31, CONC[0])
    f.vline(4, 28, 31, CONC[3]); f.vline(27, 28, 31, CONC[1])
    nz = (rand01(N, N, 5) * 0.5)
    for x in range(5, 27):
        for y in range(29, 31):
            if nz[y, x] > 0.36:
                f.px(x, y, CONC[3])
            elif nz[y, x] < 0.05:
                f.px(x, y, CONC[1])
    for bx in (6, 24):
        f.px(bx, 29, STEEL[4]); f.px(bx, 30, STEEL[1])
    # panel seams and scuffs
    f.vline(15, 12, 12, PUMP_RED[1]) if False else None
    scuff(f, rnd, PUMP_RED, 3, (7, 14, 24, 25), -1)
    # nozzle faces on the margins (x 1..3 and 13..15 units are used by the holsters through explicit uv)
    # ---- side (east and west faces)
    s = new(PUMP_RED[3])
    _pump_body_base(s, 4, 27, 0, 27)
    s.rect(4, 0, 27, 1, CREAM[3]); s.hline(4, 27, 0, CREAM[4]); s.hline(4, 27, 1, CREAM[1])
    # head: a cream brand band across a red head
    s.rect(6, 2, 25, 9, PUMP_RED[3]); s.hline(6, 25, 2, PUMP_RED[5]); s.hline(6, 25, 9, PUMP_RED[0])
    s.rect(6, 4, 25, 7, CREAM[3]); s.hline(6, 25, 4, CREAM[4]); s.hline(6, 25, 7, CREAM[1])
    text(s, 8, 5, "GTI", PUMP_RED[1]) if False else None
    # lit globe-like emblem
    for x in range(10, 22):
        s.px(x, 5, PUMP_RED[2]); s.px(x, 6, PUMP_RED[2])
    s.rect(14, 4, 17, 7, PUMP_RED[3]); s.px(14, 4, PUMP_RED[5]); s.px(15, 5, CREAM[4]); s.px(16, 6, PUMP_RED[1])
    s.hline(6, 25, 10, PUMP_RED[0]); s.hline(6, 25, 11, PUMP_RED[5])
    # body: service door with louvres and a latch
    s.rect(8, 12, 23, 25, PUMP_RED[3]); s.hline(8, 23, 12, PUMP_RED[0]); s.vline(8, 12, 25, PUMP_RED[0]); s.hline(8, 23, 25, PUMP_RED[5]); s.vline(23, 12, 25, PUMP_RED[4])
    for y in range(14, 20, 2):
        s.hline(10, 21, y, PUMP_RED[0]); s.hline(10, 21, y + 1, PUMP_RED[4])
    s.rect(20, 21, 21, 23, STEEL[2]); s.px(20, 21, STEEL[5]); s.px(21, 23, STEEL[0])
    s.rect(6, 26, 25, 27, PUMP_RED[1]); s.hline(6, 25, 26, PUMP_RED[0]); s.hline(6, 25, 27, PUMP_RED[2])
    s.rect(4, 28, 27, 31, CONC[2]); s.hline(4, 27, 28, CONC[4]); s.hline(4, 27, 31, CONC[0])
    for bx in (6, 24):
        s.px(bx, 29, STEEL[4]); s.px(bx, 30, STEEL[1])
    # ---- top
    t = new(PUMP_RED[2])
    t.rect(0, 0, 31, 31, CREAM[3])
    t.fill(t.opaque(), CREAM, 0.6 - 0.18 * (t.X + t.Y) / 62.0)
    t.rect(4, 6, 27, 25, CREAM[3])
    t.fill(np.ones((N, N), bool) & (t.X >= 4) & (t.X <= 27) & (t.Y >= 6) & (t.Y <= 25), CREAM, 0.6 - 0.18 * (t.X + t.Y) / 62.0)
    for x0, x1, y0, y1 in ((4, 27, 6, 6), (4, 4, 6, 25)):
        t.rect(x0, y0, x1, y1, CREAM[4])
    t.hline(4, 27, 25, CREAM[1]); t.vline(27, 6, 25, CREAM[1])
    t.rect(11, 12, 20, 19, CREAM[2]); t.hline(11, 20, 12, CREAM[1]); t.vline(11, 12, 19, CREAM[1]); t.hline(11, 20, 19, CREAM[4]); t.vline(20, 12, 19, CREAM[4])
    t.rect(13, 14, 18, 17, PUMP_RED[3]); t.hline(13, 18, 14, PUMP_RED[4]); t.hline(13, 18, 17, PUMP_RED[1])
    for (x, y) in ((6, 8), (25, 8), (6, 23), (25, 23)):
        t.px(x, y, STEEL[3]); t.px(x + 1, y + 1, STEEL[0]) if x < 25 else t.px(x - 1, y + 1, STEEL[0])
    # ---- parts atlas: holster plate, nozzle, hose
    p = new(RUBBER[2])
    # plate (0..7 x 0..7)
    p.rect(0, 0, 7, 7, STEEL[2]); p.hline(0, 7, 0, STEEL[5]); p.vline(0, 0, 7, STEEL[4]); p.hline(0, 7, 7, STEEL[0]); p.vline(7, 0, 7, STEEL[1])
    p.rect(2, 2, 5, 5, RUBBER[0]); p.hline(2, 5, 2, RUBBER[1]) if False else None
    p.px(1, 1, STEEL[0]); p.px(6, 6, STEEL[5])
    # nozzle handle (8..11 x 0..10): black rubber grip with a chrome trigger
    p.rect(8, 0, 11, 10, RUBBER[2]); p.vline(8, 0, 10, RUBBER[4]); p.vline(11, 0, 10, RUBBER[0])
    for y in (2, 4, 6, 8):
        p.hline(9, 10, y, RUBBER[0])
    p.rect(9, 9, 10, 10, STEEL[3]); p.px(9, 9, STEEL[5])
    # spout (12..15 x 0..5)
    p.rect(12, 0, 15, 5, STEEL[3]); p.vline(12, 0, 5, STEEL[5]); p.vline(15, 0, 5, STEEL[0]); p.hline(12, 15, 5, STEEL[1])
    p.rect(13, 0, 14, 0, STEEL[0])
    # hose (16..19 x 0..7) ribbed rubber
    p.rect(16, 0, 19, 7, RUBBER[1])
    for y in range(0, 8, 2):
        p.hline(16, 19, y, RUBBER[3])
    p.vline(16, 0, 7, RUBBER[4]); p.vline(19, 0, 7, RUBBER[0])
    p.rect(20, 0, 23, 3, RUBBER[1])
    p.rect(24, 0, 27, 3, CONC[3])
    for (x, y) in ((24, 1), (26, 2), (25, 3), (27, 0)):
        p.px(x, y, CONC[2])
    p.px(25, 0, CONC[4])
    return {"fuel_pump_front": f, "fuel_pump_side": s, "fuel_pump_top": t, "fuel_pump_parts": p}


def pump_model():
    front = lambda: {"north": "front", "south": "front", "east": "side", "west": "side", "up": "top", "down": "top"}
    conc = ("parts", (24, 0, 28, 4))
    pl = front()
    pl.update({"up": conc, "down": conc})
    els = [
        el((2, 0, 3, 14, 2, 13), pl),
        el((3, 2, 4, 13, 11, 12), front()),
        el((3, 11, 3, 13, 15, 13), front()),
        el((2, 15, 2, 14, 16, 14), front()),
    ]
    plain = ("parts", (20, 0, 24, 4))
    for sgn in (1, -1):
        x0 = 13 if sgn == 1 else 2
        xo = x0 + 1 if sgn == 1 else x0
        face = "east" if sgn == 1 else "west"
        # holster plate with the nozzle hanging on it
        plate_faces = {"north": plain, "south": plain, "up": plain, "down": plain, face: ("parts", (0, 0, 8, 8))}
        els.append(el((x0 if sgn == 1 else 1, 5, 6, 14 if sgn == 1 else 3, 9, 10), plate_faces))
        nx0, nx1 = (14, 15) if sgn == 1 else (1, 2)
        noz = {"north": ("parts", (8, 0, 9, 10)), "south": ("parts", (8, 0, 9, 10)), "up": plain, "down": plain, face: ("parts", (8, 0, 12, 10))}
        els.append(el((nx0, 5.5, 7, nx1, 10.5, 9), noz))
        spout = {"north": ("parts", (12, 0, 13, 4)), "south": ("parts", (12, 0, 13, 4)), "up": ("parts", (12, 0, 13, 1)), "down": plain, face: ("parts", (12, 0, 14, 4))}
        els.append(el((nx0, 10.5, 7.5, nx1, 13, 8.5), spout))
        hose = {"north": plain, "south": plain, "up": plain, "down": plain, face: ("parts", (16, 0, 18, 6))}
        hx0, hx1 = (13, 14.5) if sgn == 1 else (1.5, 3)
        els.append(el((hx0, 11, 7.5, hx1, 13.2, 8.5), hose))
    textures = {k: "block/" + k for k in ("front", "side", "top", "parts")}
    return {"parent": "minecraft:block/block", "textures": {"front": "golfgti:block/fuel_pump_front", "side": "golfgti:block/fuel_pump_side",
                                                        "top": "golfgti:block/fuel_pump_top", "parts": "golfgti:block/fuel_pump_parts",
                                                        "particle": "golfgti:block/fuel_pump_side"}, "elements": els}


# ------------------------------------------------------------------ materials

def wood(sp, x0, y0, x1, y1, rmp, seed, vertical=False, contrast=0.16, plank=None):
    """Grain painted into the rectangle: bands follow Y (or X if vertical), bent by smooth noise."""
    w, h = x1 - x0 + 1, y1 - y0 + 1
    n1 = fbm(N, seed)[y0:y1 + 1, x0:x1 + 1]
    n2 = fbm(N, seed + 7, ((8, 1.0), (16, 0.6)))[y0:y1 + 1, x0:x1 + 1]
    ys, xs = np.mgrid[0:h, 0:w]
    along = xs if vertical else ys
    t = 0.5 + contrast * np.sin(along * 1.25 + 7.0 * n1) + 0.14 * (n2 - 0.5)
    idx = np.clip(np.floor(t * len(rmp)).astype(int), 0, len(rmp) - 1)
    pal = np.array(rmp, dtype=np.uint8)
    sp.a[y0:y1 + 1, x0:x1 + 1, :3] = pal[idx]
    sp.a[y0:y1 + 1, x0:x1 + 1, 3] = 255
    if plank:
        for k in range(plank, (w if vertical else h), plank):
            if vertical:
                sp.vline(x0 + k, y0, y1, rmp[0]); sp.vline(x0 + k + 1, y0, y1, rmp[-2]) if x0 + k + 1 <= x1 else None
            else:
                sp.hline(x0, x1, y0 + k, rmp[0]); sp.hline(x0, x1, y0 + k + 1, rmp[-2]) if y0 + k + 1 <= y1 else None


WALNUT = ramp((124, 82, 50), 6)
LEATHER = ramp((46, 112, 80), 5)
BRASS = ramp((212, 170, 62), 6)


def frame_rect(sp, x0, y0, x1, y1, rmp):
    sp.hline(x0, x1, y0, rmp[-1]); sp.vline(x0, y0, y1, rmp[-2])
    sp.hline(x0, x1, y1, rmp[0]); sp.vline(x1, y0, y1, rmp[1])


def handle(sp, x, y, w=4):
    sp.hline(x, x + w - 1, y, BRASS[4]); sp.hline(x, x + w - 1, y + 1, BRASS[2])
    sp.px(x, y, BRASS[5]); sp.hline(x + 1, x + w, y + 2, BRASS[0]) if False else None


def desk_textures():
    import random
    rnd = random.Random(7)
    # ---- top: walnut with a green leather blotter, brass lamp, pen and papers
    t = new(WALNUT[2])
    wood(t, 0, 0, 31, 31, WALNUT, 11, plank=None)
    t.rect(0, 0, 31, 0, WALNUT[4]); t.rect(0, 31, 31, 31, WALNUT[0]); t.vline(0, 0, 31, WALNUT[4]); t.vline(31, 0, 31, WALNUT[0])
    # blotter
    t.rect(5, 7, 26, 25, LEATHER[2])
    n = fbm(N, 33)
    for y in range(7, 26):
        for x in range(5, 27):
            t.px(x, y, LEATHER[2 if n[y, x] > 0.45 else 1] if n[y, x] > 0.3 else LEATHER[1])
    t.hline(5, 26, 7, LEATHER[4]); t.vline(5, 7, 25, LEATHER[3]); t.hline(5, 26, 25, LEATHER[0]); t.vline(26, 7, 25, LEATHER[0])
    # leather corners and a stitched border
    for (x, y) in ((6, 8), (25, 8), (6, 24), (25, 24)):
        t.px(x, y, BRASS[3])
    # papers and a pen
    t.rect(8, 11, 15, 20, (240, 238, 228)); t.hline(8, 15, 11, WHITE); t.vline(15, 11, 20, (200, 198, 190)); t.hline(8, 15, 20, (190, 188, 180))
    for y in (13, 15, 17):
        t.hline(9, 14, y, (150, 156, 170))
    t.rect(10, 9, 17, 9, (30, 36, 70)); t.px(18, 9, BRASS[4]); t.px(10, 9, (20, 24, 50))
    # brass desk lamp: base and shade seen from above
    t.rect(21, 12, 25, 16, BRASS[3]); t.hline(21, 25, 12, BRASS[5]); t.vline(21, 12, 16, BRASS[4]); t.hline(21, 25, 16, BRASS[1]); t.vline(25, 12, 16, BRASS[1])
    t.rect(22, 13, 24, 15, (250, 232, 170)); t.px(23, 14, WHITE)
    # nameplate on the edge
    # ---- front (north faces): modesty panel with a brass plate and inlay
    f = new(WALNUT[2])
    wood(f, 0, 0, 31, 31, WALNUT, 21)
    # top slab edge, rows 0..5 (y 13..16)
    wood(f, 0, 0, 31, 5, WALNUT, 22, contrast=0.12)
    f.hline(0, 31, 0, WALNUT[5]); f.hline(0, 31, 4, WALNUT[0]); f.hline(0, 31, 5, WALNUT[0])
    f.hline(0, 31, 1, WALNUT[4])
    # panel rows 6..27 (y 2..13), x 2..29
    wood(f, 2, 6, 29, 27, WALNUT, 23, vertical=True, contrast=0.12)
    frame_rect(f, 2, 6, 29, 27, WALNUT)
    f.hline(3, 28, 7, WALNUT[0]); f.vline(3, 7, 26, WALNUT[0]); f.hline(3, 28, 26, WALNUT[5]); f.vline(28, 7, 26, WALNUT[5])
    # raised inner panel
    wood(f, 5, 9, 26, 24, WALNUT, 24, vertical=True, contrast=0.10)
    frame_rect(f, 5, 9, 26, 24, WALNUT)
    # brass plate with a key engraved
    f.rect(10, 13, 21, 19, BRASS[3]); f.hline(10, 21, 13, BRASS[5]); f.vline(10, 13, 19, BRASS[4]); f.hline(10, 21, 19, BRASS[0]); f.vline(21, 13, 19, BRASS[1])
    f.px(10, 13, WHITE)
    for (x, y) in ((11, 14), (20, 14), (11, 18), (20, 18)):
        f.px(x, y, BRASS[1])
    # key glyph
    for (x, y) in ((13, 15), (14, 15), (13, 16), (14, 16), (15, 16), (16, 16), (17, 16), (18, 16), (17, 17), (18, 17), (15, 17)):
        f.px(x, y, BRASS[0])
    f.px(13, 15, BRASS[1]); f.px(14, 15, BRASS[1]) if False else None
    # feet / toe kick
    f.rect(2, 28, 29, 31, WALNUT[0]); f.hline(2, 29, 28, WALNUT[2])
    # ---- back (south faces): open knee side with a drawer pedestal on the right
    b = new(WALNUT[1])
    wood(b, 0, 0, 31, 31, WALNUT, 31)
    wood(b, 0, 0, 31, 5, WALNUT, 32, contrast=0.12)
    b.hline(0, 31, 0, WALNUT[5]); b.hline(0, 31, 4, WALNUT[0]); b.hline(0, 31, 5, WALNUT[0]); b.hline(0, 31, 1, WALNUT[4])
    # kneehole back panel (x 1..10 -> px 2..20), darker
    for yy in range(6, 28):
        for xx in range(2, 21):
            c = WALNUT[1]
            b.px(xx, yy, c)
    wood(b, 2, 6, 20, 27, ramp((86, 56, 36), 6), 33, vertical=True, contrast=0.1)
    b.vline(2, 6, 27, WALNUT[0]); b.hline(2, 20, 6, WALNUT[0]); b.vline(20, 6, 27, WALNUT[4])
    # pedestal drawers x 10..15 -> px 20..31 (viewed from the back its front is the south face)
    wood(b, 20, 6, 30, 27, WALNUT, 34, vertical=True, contrast=0.12)
    for (y0, y1) in ((7, 12), (13, 18), (19, 24)):
        frame_rect(b, 21, y0, 30, y1, WALNUT)
        handle(b, 24, (y0 + y1) // 2 - 1, 4)
    b.rect(20, 25, 31, 27, WALNUT[0])
    # ---- side (east/west faces): panelled flank
    s = new(WALNUT[2])
    wood(s, 0, 0, 31, 31, WALNUT, 41)
    wood(s, 0, 0, 31, 5, WALNUT, 42, contrast=0.12)
    s.hline(0, 31, 0, WALNUT[5]); s.hline(0, 31, 4, WALNUT[0]); s.hline(0, 31, 5, WALNUT[0]); s.hline(0, 31, 1, WALNUT[4])
    wood(s, 2, 6, 29, 27, WALNUT, 43, vertical=True, contrast=0.12)
    frame_rect(s, 2, 6, 29, 27, WALNUT)
    wood(s, 5, 9, 26, 24, WALNUT, 44, vertical=True, contrast=0.1)
    frame_rect(s, 5, 9, 26, 24, WALNUT)
    s.rect(2, 28, 29, 31, WALNUT[0]); s.hline(2, 29, 28, WALNUT[2])
    return {"dealer_desk_top": t, "dealer_desk_front": f, "dealer_desk_back": b, "dealer_desk_side": s}


def desk_model():
    top = {"north": "front", "south": "back", "east": "side", "west": "side", "up": "top", "down": "side"}
    pan = {"north": "front", "south": "back", "east": "side", "west": "side", "up": "side", "down": "side"}
    els = [
        el((0, 13, 0, 16, 16, 16), top),                    # the top
        el((1, 1.5, 1, 15, 13, 3), pan),                    # modesty panel
        el((10, 0, 3, 15, 13, 15), pan),                    # drawer pedestal
        el((1, 0, 3, 3, 13, 6), pan),                       # leg
        el((1, 0, 12, 3, 13, 15), pan),                     # back leg
        el((3, 5, 13, 10, 13, 15), pan),                    # back panel of the knee hole
    ]
    return {"parent": "minecraft:block/block", "textures": {
        "top": "golfgti:block/dealer_desk_top", "front": "golfgti:block/dealer_desk_front",
        "back": "golfgti:block/dealer_desk_back", "side": "golfgti:block/dealer_desk_side",
        "particle": "golfgti:block/dealer_desk_side"}, "elements": els}


# ------------------------------------------------------------------ village furniture

def brushed(sp, x0, y0, x1, y1, rmp, seed, horizontal=True, level=0.55, spread=0.14):
    rnd = np.random.RandomState(seed)
    w, h = x1 - x0 + 1, y1 - y0 + 1
    lines = rnd.rand(h if horizontal else w)
    for i in range(1, len(lines)):
        lines[i] = lines[i] * 0.6 + lines[i - 1] * 0.4
    ys, xs = np.mgrid[0:h, 0:w]
    t = level + (lines[ys] if horizontal else lines[xs]) * spread - spread / 2
    t += (rnd.rand(h, w) - 0.5) * 0.04
    idx = np.clip(np.floor(t * len(rmp)).astype(int), 0, len(rmp) - 1)
    pal = np.array(rmp, dtype=np.uint8)
    sp.a[y0:y1 + 1, x0:x1 + 1, :3] = pal[idx]
    sp.a[y0:y1 + 1, x0:x1 + 1, 3] = 255


def painted(sp, x0, y0, x1, y1, rmp, base=0.55):
    """Enamel: lit on the left, a soft falloff to the right."""
    w = x1 - x0 + 1
    for x in range(x0, x1 + 1):
        t = (x - x0) / max(1, w - 1)
        idx = int(np.clip((base + 0.32 * (1 - t) - 0.4 * t * t) * len(rmp), 0, len(rmp) - 1))
        sp.vline(x, y0, y1, rmp[idx])


def concrete(sp, x0, y0, x1, y1, rmp, seed, level=0.5):
    n = fbm(N, seed, ((4, 1.0), (8, 0.7), (16, 0.5)))[y0:y1 + 1, x0:x1 + 1]
    g = rand01(N, N, seed + 3)[y0:y1 + 1, x0:x1 + 1]
    t = level + (n - 0.5) * 0.55 + (g - 0.5) * 0.12
    idx = np.clip(np.floor(t * len(rmp)).astype(int), 0, len(rmp) - 1)
    pal = np.array(rmp, dtype=np.uint8)
    sp.a[y0:y1 + 1, x0:x1 + 1, :3] = pal[idx]
    sp.a[y0:y1 + 1, x0:x1 + 1, 3] = 255


# ---- showroom tile

def showroom_tile():
    sp = new((200, 200, 200))
    white = ramp((222, 224, 226), 6)
    black = ramp((40, 44, 56), 6)
    for ty in range(2):
        for tx in range(2):
            light = (tx + ty) % 2 == 0
            rmp = white if light else black
            x0, y0 = tx * 16, ty * 16
            seed = 100 + tx * 3 + ty * 7
            n = fbm(N, seed, ((3, 1.0), (6, 0.6)))[0:16, 0:16] if False else None
            nn = vnoise(16, 3, seed)
            vein = np.abs(vnoise(16, 2, seed + 40) - 0.5) < (0.03 if light else 0.012)
            for y in range(16):
                for x in range(16):
                    t = (0.72 if light else 0.4) + (nn[y, x] - 0.5) * (0.18 if light else 0.2) - (x + y) / 30.0 * 0.1
                    c = rmp[int(np.clip(t * 6, 0, 5))]
                    if vein[y, x]:
                        c = rmp[1 if light else 3]
                    sp.px(x0 + x, y0 + y, c)
            # polished bevel: bright top-left, soft bottom-right, grout on the right/bottom edge
            sp.hline(x0, x0 + 14, y0, rmp[-1]); sp.vline(x0, y0, y0 + 14, rmp[-1])
            sp.hline(x0 + 1, x0 + 14, y0 + 1, rmp[-2]) if light else sp.hline(x0 + 1, x0 + 14, y0 + 1, rmp[-2])
            sp.hline(x0, x0 + 15, y0 + 15, (92, 96, 106)); sp.vline(x0 + 15, y0, y0 + 15, (92, 96, 106))
            # reflection glint
            for k in range(4):
                c = rmp[-1] if light else black[4]
                sp.px(x0 + 3 + k, y0 + 8 - k, c)
            sp.px(x0 + 9, y0 + 5, rmp[-2] if light else black[3])
    return sp


# ---- stage / timing blocks

ASPHALT = ramp((78, 82, 92), 6)


def asphalt(sp, seed):
    n = fbm(N, seed, ((4, 1.0), (8, 0.7), (16, 0.45)))
    g = rand01(N, N, seed + 1)
    t = 0.42 + (n - 0.5) * 0.5 + (g - 0.5) * 0.22
    sp.a[:, :, :3] = np.array(ASPHALT, dtype=np.uint8)[np.clip(np.floor(t * 6).astype(int), 0, 5)]
    sp.a[:, :, 3] = 255
    # aggregate: a few light stones
    pts = np.argwhere(g > 0.965)
    for (y, x) in pts:
        sp.px(x, y, ASPHALT[4])


def paint_mark(sp, mask, colour, seed, wear=0.18):
    """Road paint on top of asphalt: lit upper-left edge, darker lower-right edge, chipped by wear."""
    base = ramp(colour, 5)
    g = fbm(N, seed, ((6, 1.0), (12, 0.6)))
    rnd = rand01(N, N, seed + 9)
    worn = (g > 0.72) & (rnd > 0.45)
    paintm = mask & ~worn
    edge_hi = paintm & ~np.roll(paintm, 1, axis=0) | paintm & ~np.roll(paintm, 1, axis=1)
    edge_lo = paintm & ~np.roll(paintm, -1, axis=0) | paintm & ~np.roll(paintm, -1, axis=1)
    sp.a[paintm, :3] = np.array(base[3], dtype=np.uint8)
    spot = paintm & (rnd > 0.9)
    sp.a[spot, :3] = np.array(base[2], dtype=np.uint8)
    sp.a[edge_lo & paintm, :3] = np.array(base[1], dtype=np.uint8)
    sp.a[edge_hi & paintm, :3] = np.array(base[4], dtype=np.uint8)
    # worn patches show the paint's ghost
    ghost = mask & worn & (rnd > 0.55)
    sp.a[ghost, :3] = np.array(mix(ASPHALT[2], base[1], 0.35), dtype=np.uint8)


def stage_start():
    sp = new(ASPHALT[2])
    asphalt(sp, 51)
    X, Y = sp.X, sp.Y
    border = (X < 2) | (X > 29) | (Y < 2) | (Y > 29)
    paint_mark(sp, border, (236, 238, 232), 52)
    chev = np.zeros((N, N), bool)
    for k in range(3):
        top = 4 + k * 8
        d = np.abs(X - 15.5)
        line = top + 1.0 + d * 0.62
        chev |= (np.abs(Y - line) < 1.9) & (X >= 4) & (X <= 27) & (Y >= top) & (Y < top + 12)
    paint_mark(sp, chev, (46, 196, 84), 53)
    return sp


def stage_finish():
    sp = new(ASPHALT[2])
    X, Y = sp.X, sp.Y
    cells = (((X // 4).astype(int) + (Y // 4).astype(int)) % 2 == 0)
    white = ramp((240, 240, 236), 5)
    black = ramp((26, 28, 36), 5)
    n = rand01(N, N, 62)
    for y in range(N):
        for x in range(N):
            cx, cy = x % 4, y % 4
            if cells[y, x]:
                c = white[3]
                if cy == 0 or cx == 0:
                    c = white[4]
                if cy == 3 or cx == 3:
                    c = white[2]
            else:
                c = black[2]
                if cy == 0 or cx == 0:
                    c = black[3]
                if cy == 3 or cx == 3:
                    c = black[1]
            sp.px(x, y, c)
    for (x, y) in np.argwhere(n > 0.97)[:, ::-1]:
        if cells[y, x]:
            sp.px(x, y, white[1])
    sp.a[(X < 1) | (X > 30) | (Y < 1) | (Y > 30), :3] = np.array((232, 188, 36), dtype=np.uint8)
    sp.a[(X == 1) | (Y == 1), :3] = np.array((250, 222, 90), dtype=np.uint8)
    sp.a[(X == 30) | (Y == 30), :3] = np.array((188, 140, 24), dtype=np.uint8)
    return sp


def timing_line():
    sp = new(ASPHALT[2])
    asphalt(sp, 71)
    X, Y = sp.X, sp.Y
    band = (Y >= 12) & (Y < 20)
    cells = ((X // 4).astype(int) + (Y // 4).astype(int)) % 2 == 0
    paint_mark(sp, band & cells, (240, 240, 236), 72)
    dark = band & ~cells
    base = ramp((22, 24, 30), 5)
    sp.a[dark, :3] = np.array(base[2], dtype=np.uint8)
    # sensor studs along both edges
    for x in (2, 29):
        for y in (4, 27):
            sp.px(x, y, (210, 50, 44)); sp.px(x - 1 if x > 15 else x + 1, y, (120, 22, 24))
    # a thin steel sensor strip
    sp.hline(0, 31, 11, ASPHALT[0]); sp.hline(0, 31, 20, ASPHALT[0])
    return sp


def timing_sector():
    sp = new(ASPHALT[2])
    asphalt(sp, 81)
    X, Y = sp.X, sp.Y
    band = (Y >= 11) & (Y < 21)
    paint_mark(sp, band, (244, 156, 36), 82)
    # black chevrons across the orange band
    d = np.abs(Y - 15.5)
    chev = np.zeros((N, N), bool)
    for x0 in range(0, 32, 8):
        chev |= (np.abs(X - (x0 + 2 + d * 0.9)) < 1.2) & band & (d < 4.6)
    sp.a[chev, :3] = np.array(ramp((46, 34, 26), 5)[2], dtype=np.uint8)
    for x in (4, 16, 28):
        sp.px(x, 5, (244, 244, 240)); sp.px(x, 26, (244, 244, 240))
    return sp

# ---- tyre stack

TYRE = ramp((62, 68, 82), 6)


def tyre_stack_textures():
    # top: a tyre seen from above, painted as a disc; the corners the model leaves empty stay dark rubber
    t = new(TYRE[0])
    X, Y = t.X, t.Y
    d = np.hypot(X - 15.5, Y - 15.5)
    ang = np.arctan2(Y - 15.5, X - 15.5)
    light = np.clip(-np.cos(ang + 2.3), 0, 1)
    t.fill(d <= 16.0, TYRE, 0.22 + 0.0 * d)
    # tread shoulder with blocks
    seg = np.floor((ang + np.pi) / (2 * np.pi) * 40) % 2 == 0
    t.fill((d > 13.4) & (d <= 16.0), TYRE, np.where(seg, 0.1, 0.3) + 0.08 * light)
    # sidewall: rounded, lit on the upper left
    t.fill((d > 8.6) & (d <= 13.4), TYRE, 0.36 + 0.3 * (1 - np.abs(d - 11.0) / 2.4) * 0.5 + 0.2 * light)
    # sidewall lettering
    for k in range(18):
        a = math.radians(200 + k * 5.2)
        x = int(round(15.5 + math.cos(a) * 11.0)); y = int(round(15.5 + math.sin(a) * 11.0))
        if k % 3 != 2:
            t.px(x, y, TYRE[4])
    # bead and the hole, with a hint of the next tyre
    t.fill((d > 7.0) & (d <= 8.6), TYRE, 0.55 + 0.25 * light)
    hole = d <= 7.0
    t.fill(hole, ramp((20, 22, 28), 5), 0.1 + 0.15 * (1 - d / 7.0) + 0.0 * X)
    t.fill(hole & (d > 5.2) & (light > 0.3), ramp((40, 44, 54), 5), 0.55)
    # side: bands of 10 px per tyre, bottom up (rows 22..31, 12..21, 2..11); rows 0..1 are the unused top
    s = new(TYRE[1])
    for k in range(3):
        y1 = 31 - 10 * k
        y0 = y1 - 9
        for y in range(y0, y1 + 1):
            r = y - y0
            if r == 0:
                s.hline(0, 31, y, TYRE[4])            # shoulder catching the light
            elif r == 1:
                s.hline(0, 31, y, TYRE[3])
            elif r >= 8:
                s.hline(0, 31, y, TYRE[0] if r == 9 else TYRE[1])
            else:
                s.hline(0, 31, y, TYRE[2])
        # staggered tread blocks between circumferential grooves
        for r, off in ((2, 0), (3, 0), (4, 0), (5, 4), (6, 4), (7, 4)):
            for x in range(32):
                if (x + off) % 8 in (0, 1):
                    s.px(x, y0 + r, TYRE[0])
                elif (x + off) % 8 == 2:
                    s.px(x, y0 + r, TYRE[3])
        s.hline(0, 31, y0 + 4, TYRE[0]) if False else None
    # shade the right-hand wrap
    s2 = s.a.copy()
    return {"tyre_stack_top": t, "tyre_stack_side": s}


def tyre_stack_models():
    side = {"north": "side", "south": "side", "east": "side", "west": "side", "up": "top", "down": "top"}
    outs = {}
    for n in (1, 2, 3):
        h = 5 * n
        els = []
        rows = [(5.5, 10.5, 1, 2), (3.5, 12.5, 2, 3), (2.5, 13.5, 3, 4), (2, 14, 4, 5), (1, 15, 5, 11)]
        for (x0, x1, z0, z1) in rows:
            f = dict(side)
            if z0 < 5:
                els.append(el((x0, 0, z0, x1, h, z1), f))
                els.append(el((x0, 0, 16 - z1, x1, h, 16 - z0), f))
            else:
                els.append(el((x0, 0, z0, x1, h, z1), f))
        outs[n] = {"parent": "minecraft:block/block", "textures": {"side": "golfgti:block/tyre_stack_side", "top": "golfgti:block/tyre_stack_top",
                                                                 "particle": "golfgti:block/tyre_stack_side"}, "elements": els}
    return outs
