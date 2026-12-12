"""The play gear of gen_looks.py, each drawn as the object it is: leather wrist cuffs on a chain, a padded satin blindfold, a ball gag,
a pair of small clamps on a fine chain, a wax candle in a brass holder, a studded collar and a leather leash.
Every function returns (sheet, model, display). Units are model units (16 to the block); the sheet is 128 pixels, 4 to the unit."""
import math

from looks_core import (Model, Sheet, brass, dot, display, flat, iron, leather, line, lerp, noise, polished, put, satin, steel, vnoise, wax, blend, hemp, wood)

BLACK = (34, 28, 30)
OXBLOOD = (96, 24, 32)
BRASS = (198, 156, 66)
STITCH = (206, 176, 110)


def plush(a, base=(150, 36, 44), seed=51):
    """Padding pile: soft tufts, lighter on top."""
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            n = vnoise(x, y, seed, 2) - 0.5
            put(a, x, y, base, n * 44 + (noise(x, y, seed) - 0.5) * 14 + (8 if y < 2 else 0))


def strap_holes(a, base=BLACK, seed=52, holes=True):
    """A buckle strap: stitched along both edges with a row of punched holes, each with a dark ring of shadow."""
    leather(a, base, seed, STITCH)
    h, w = a.shape[:2]
    if holes:
        for hx in range(4, w - 2, 7):
            for r, c, d in ((1.7, (14, 10, 10), 0), (1.1, (4, 4, 6), 0)):
                for y in range(h):
                    for x in range(w):
                        if math.hypot(x + 0.5 - hx, y + 0.5 - h / 2) < r:
                            put(a, x, y, c, d)


def studs(a, base=BLACK, seed=53, step=6, c=(190, 196, 206)):
    """Leather set with round metal studs along its middle."""
    leather(a, base, seed, STITCH)
    h, w = a.shape[:2]
    for sx in range(step // 2, w, step):
        dot(a, sx, h / 2, 1.9, c)


def spec_ball(a, base=(150, 24, 34), seed=54, holes=False):
    """The front of a rubber ball: a hard highlight at upper left, a soft rim of darker colour, optional ring of breathing holes."""
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            r = math.hypot((x + 0.5) / w - 0.5, (y + 0.5) / h - 0.5) * 2
            d = 22 - 70 * r ** 2 + (noise(x, y, seed) - 0.5) * 4
            put(a, x, y, base, d)
    hx, hy = w * 0.34, h * 0.3
    for y in range(h):
        for x in range(w):
            q = math.hypot(x + 0.5 - hx, y + 0.5 - hy)
            if q < 2.6:
                blend(a, x, y, (255, 235, 235), 0.85 * (1 - q / 2.6))
    if holes:
        for k in range(6):
            t = k * math.pi / 3 + 0.3
            cx, cy = w / 2 + math.cos(t) * w * 0.27, h / 2 + math.sin(t) * h * 0.27
            for y in range(h):
                for x in range(w):
                    if math.hypot(x + 0.5 - cx, y + 0.5 - cy) < 1.5:
                        put(a, x, y, (30, 4, 8))
        for y in range(h):
            for x in range(w):
                if math.hypot(x + 0.5 - w / 2, y + 0.5 - h / 2) < 2.0:
                    put(a, x, y, (24, 4, 8))


def quilt(a, base=(20, 18, 28), seed=55):
    """A padded satin pad: diamonds of stitching, each puffed so its middle is lit and its seams are dark."""
    h, w = a.shape[:2]
    satin(a, base, seed, (92, 86, 120))
    for y in range(h):
        for x in range(w):
            u = (x + y) % 8
            v = (x - y) % 8
            if u == 0 or v == 0:
                put(a, x, y, base, -18)
    for y in range(h):
        for x in range(w):
            r = math.hypot((x + 0.5) / w - 0.5, (y + 0.5) / h - 0.5) * 2
            blend(a, x, y, (170, 164, 200), max(0.0, 0.16 * (1 - r)))


def piping(a, c=(214, 196, 140), seed=56):
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            put(a, x, y, c, (noise(x, y, seed) - 0.5) * 12 + (10 if y == 0 else -10 if y >= h - 1 else 0) + (-8 if x % 3 == 0 else 0))


def flame_patch(a, frame, big=1.0):
    """A flame, pointed at the top and leaning a little one way or the other: orange outside, yellow inside, a blue base."""
    h, w = a.shape[:2]
    for y in range(h):
        t = (y + 0.5) / h
        hw = (w / 2) * (t ** 0.8)
        lean = (-1.4, 0.0, 1.4)[frame % 3] * (1 - t)
        cx = (w - 1) / 2 + lean
        for x in range(w):
            d = abs(x - cx)
            if d <= hw:
                core = d < hw * 0.5 and t > 0.3
                inner = d < hw * 0.75 and t > 0.15
                c = (255, 250, 200) if core and t > 0.55 else (255, 226, 110) if core else (255, 170, 44) if inner else (236, 100, 26)
                put(a, x, y, c, (noise(x, y, 77) - 0.5) * 16)
            if y >= h - 3 and d <= hw * 0.8:
                put(a, x, y, (80, 120, 255), (noise(x, y, 78) - 0.5) * 20)


def tray_dish(a, seed=57):
    brass(a, seed + 1)


# ---------------------------------------------------------------------------------------------------------------- restraints

def cuff(m, cx, cy):
    """One padded leather cuff: an oxblood band edged in black with a plush lining, a stitched strap and steel buckle over its top, a D-ring below."""
    m.loop((cx, cy, 8), 2.9, 0.85, 2.7, "lea_e", "z", inner="plush", outer="band")
    m.loop((cx, cy, 8), 2.25, 0.55, 3.2, "plush", "z", n=8)
    m.loop((cx, cy, 8), 3.55, 0.4, 2.1, "lea_e", "z", arc=(45, 135), outer="strap")
    ox, oy = cx + 3.45 * math.cos(math.radians(157.5)), cy + 3.45 * math.sin(math.radians(157.5))
    for (v0, v1, z0, z1) in ((-1.0, -0.6, 6.8, 9.2), (0.6, 1.0, 6.8, 9.2), (-1.0, 1.0, 6.8, 7.2), (-1.0, 1.0, 8.8, 9.2)):
        m.rbox((ox, oy), -22.5, (0.2, 0.85), (v0, v1), (z0, z1), "steel")
    m.rbox((ox, oy), -22.5, (0.55, 1.0), (-0.13, 0.13), (7.0, 9.0), "steel_d")
    m.box((cx - 0.9, cy - 3.75, 7.0), (cx + 0.9, cy - 3.1, 9.0), "steel_d")
    m.loop((cx, cy - 4.55, 8), 0.85, 0.46, 0.7, "steel", "z", n=8)
    for sx in (-1.7, 1.7):
        m.box((cx + sx - 0.32, cy - 3.2, 6.7), (cx + sx + 0.32, cy - 2.8, 7.2), "steel")
        m.box((cx + sx - 0.32, cy - 3.2, 8.8), (cx + sx + 0.32, cy - 2.8, 9.3), "steel")


def restraints():
    sh = Sheet()
    sh.add("band", 8, 11, leather, (104, 26, 34), 41, STITCH)
    sh.add("lea_e", 24, 24, leather, (60, 16, 22), 42, None, False)
    sh.add("strap", 16, 9, strap_holes, (30, 24, 26), 43)
    sh.add("plush", 16, 16, plush, (214, 200, 184), 44)
    sh.add("steel", 16, 16, steel, (186, 192, 202), 45)
    sh.add("steel_d", 16, 16, steel, (116, 122, 134), 46)
    m = Model(sh)
    for cx in (4.0, 12.0):
        cuff(m, cx, 10.4)
    chain(m, (4.0, 5.2), (12.0, 5.2), 2.2, 9, 2.4, 1.6, 0.55)
    return sh, m, display(gui=(34, -26, 0))


# ---------------------------------------------------------------------------------------------------------------- blindfold

def blindfold():
    sh = Sheet()
    sh.add("sat", 32, 24, satin, (12, 12, 16), 61, (78, 76, 104))
    sh.add("pad", 16, 16, quilt)
    sh.add("pipe", 16, 4, piping)
    sh.add("lining", 32, 24, plush, (214, 198, 180), 62)
    sh.add("edge", 16, 8, satin, (12, 10, 16), 63, (60, 56, 80))
    sh.add("tie", 24, 8, satin, (24, 20, 32), 64, (120, 112, 150))
    sh.add("knot", 8, 8, satin, (20, 18, 28), 65, (100, 94, 130))
    sh.add("steel", 16, 16, steel, (186, 192, 202), 66)
    m = Model(sh)
    face = {"south": "sat", "north": "lining"}
    # the mask: a core with the nose gap cut out of its lower edge, wider wings, quilted eye pads and a gold piping all round
    m.box((3.5, 7.6, 6.9), (6.9, 11.6, 9.0), "edge", face)
    m.box((9.1, 7.6, 6.9), (12.5, 11.6, 9.0), "edge", face)
    m.box((6.7, 8.8, 6.9), (9.3, 11.6, 9.0), "edge", face)
    m.box((2.8, 8.2, 6.9), (3.7, 10.8, 9.0), "edge", face)
    m.box((12.3, 8.2, 6.9), (13.2, 10.8, 9.0), "edge", face)
    m.box((3.0, 7.9, 6.9), (4.2, 8.8, 9.0), "edge", face, rot=("z", 45, (3.6, 8.35, 7.95)))
    m.box((11.8, 7.9, 6.9), (13.0, 8.8, 9.0), "edge", face, rot=("z", -45, (12.4, 8.35, 7.95)))
    m.box((3.0, 10.4, 6.9), (4.2, 11.3, 9.0), "edge", face, rot=("z", -45, (3.6, 10.85, 7.95)))
    m.box((11.8, 10.4, 6.9), (13.0, 11.3, 9.0), "edge", face, rot=("z", 45, (12.4, 10.85, 7.95)))
    m.box((7.15, 7.6, 6.9), (7.45, 8.9, 9.0), "edge", face)
    m.box((8.55, 7.6, 6.9), (8.85, 8.9, 9.0), "edge", face)
    for x0 in (3.9, 8.9):
        m.box((x0, 7.9, 9.0), (x0 + 3.2, 11.2, 9.55), "pad", {"south": "=pad", "up": "sat", "down": "sat", "east": "sat", "west": "sat"})
        m.box((x0 + 0.3, 8.2, 9.55), (x0 + 2.9, 10.9, 9.85), "pad", {"south": "=pad", "up": "sat", "down": "sat", "east": "sat", "west": "sat"})
    # piping
    m.box((4.3, 11.55, 8.6), (11.7, 11.85, 9.35), "pipe")
    m.box((3.6, 7.35, 8.6), (6.9, 7.65, 9.35), "pipe")
    m.box((9.1, 7.35, 8.6), (12.4, 7.65, 9.35), "pipe")
    m.box((2.8, 8.4, 8.6), (3.1, 10.6, 9.35), "pipe")
    m.box((12.9, 8.4, 8.6), (13.2, 10.6, 9.35), "pipe")
    # ties: a satin ribbon off each side, curving down, with a small knot where it leaves the mask
    m.box((2.2, 8.4, 7.4), (3.4, 10.0, 8.6), "knot")
    m.box((12.6, 8.4, 7.4), (13.8, 10.0, 8.6), "knot")
    m.trail((2.4, 9.2), [(1.7, 180), (1.7, 202.5), (1.7, 225), (1.7, 247.5), (1.5, 270)], 1.1, (7.4, 8.6), "tie")
    m.trail((13.6, 9.2), [(1.7, 0), (1.7, -22.5), (1.7, -45), (1.7, -67.5), (1.5, -90)], 1.1, (7.4, 8.6), "tie")
    return sh, m, display(gui=(18, -28, 0))


# ---------------------------------------------------------------------------------------------------------------- gag

def ball_gradient(a):
    """A tall strip, one row of four pixels for each slice of the ball: lit above, dark below, one hard highlight near the top left."""
    h, w = a.shape[:2]
    slices = h // 4
    for y in range(h):
        i = y // 4
        t = (i + 0.5) / slices
        for x in range(w):
            d = 36 - 84 * t ** 1.4 + (noise(x, y, 79) - 0.5) * 5 + (-20 if y % 4 == 3 else 0)
            put(a, x, y, (156, 22, 34), d)
    for i in (1, 2):
        for k in range(2):
            put(a, 4 + k, i * 4 + 1, (255, 232, 232))
            put(a, 5 + k, i * 4 + 2, (255, 214, 214)) if i == 1 else None


def gag():
    sh = Sheet()
    sh.add("strap", 48, 8, strap_holes, BLACK, 71)
    sh.add("lea_e", 24, 24, leather, (24, 20, 22), 72, None, False)
    sh.add("ballcol", 16, 28, ball_gradient)
    for i in range(7):
        sh.alias("b%d" % i, "ballcol", 0, i * 4, 16, 4)
    sh.add("hole", 8, 8, flat, (14, 2, 6), 0, 73)
    sh.add("steel", 16, 16, steel, (186, 192, 202), 76)
    sh.add("steel_d", 16, 16, steel, (116, 122, 134), 77)
    sh.add("keeper", 16, 8, strap_holes, (34, 28, 30), 78, False)
    m = Model(sh)
    F = {"south": "strap", "north": "lea_e"}
    # the strap leaves the ball to both sides and bends back round the head
    m.trail((5.0, 8.0), [(3.6, 180), (2.4, 202.5), (2.2, 225)], 2.0, (7.0, 9.0), "lea_e", F)
    m.trail((11.0, 8.0), [(2.2, 0), (2.4, -22.5), (2.0, -45)], 2.0, (7.0, 9.0), "lea_e", F)
    # buckle on the right wing
    bx, by = 13.7, 5.3
    for (x0, y0, x1, y1, mt) in ((-1.5, -1.3, 1.5, -0.8, "steel"), (-1.5, 0.8, 1.5, 1.3, "steel"), (-1.5, -1.3, -1.0, 1.3, "steel"), (1.0, -1.3, 1.5, 1.3, "steel_d")):
        m.box((bx + x0, by + y0, 6.5), (bx + x1, by + y1, 9.5), mt, rot=("z", -45, (bx, by, 8)))
    m.box((bx - 1.0, by - 0.15, 6.2), (bx + 1.0, by + 0.15, 9.8), "steel_d", rot=("z", -45, (bx, by, 8)))
    m.trail((14.6, 4.6), [(1.7, 292.5), (1.2, 270)], 1.7, (7.2, 8.8), "lea_e", {"south": "keeper", "north": "lea_e"})
    # the ball with its washers
    m.sphere(8, 8, 9.6, 3.0, "b3", 7, rows=["b%d" % i for i in range(7)])
    m.box((4.6, 6.8, 7.2), (5.5, 9.2, 8.8), "steel_d")
    m.box((10.5, 6.8, 7.2), (11.4, 9.2, 8.8), "steel_d")
    m.box((4.9, 7.1, 6.9), (5.4, 8.9, 9.1), "steel")
    m.box((10.6, 7.1, 6.9), (11.1, 8.9, 9.1), "steel")
    # breathing holes in its face
    for k in range(6):
        t = k * math.pi / 3 + 0.5
        hx, hy = 8 + math.cos(t) * 1.45, 8.3 + math.sin(t) * 1.45
        m.box((hx - 0.28, hy - 0.28, 12.35), (hx + 0.28, hy + 0.28, 12.6), "hole")
    m.box((7.7, 8.0, 12.35), (8.3, 8.6, 12.6), "hole")
    return sh, m, display(gui=(20, -30, 0))


# ---------------------------------------------------------------------------------------------------------------- clamps

def clamp(m, ox, oy, mirror, tilt=22.5):
    """One small tweezer clamp: a rear eyelet, two spring arms that close on rubber tips, a brass slider holding them shut."""
    r = lambda u, v, z, mat: m.rbox((ox, oy), tilt, u, v, z, mat, mirror=mirror)
    r((0.4, 3.0), (0.5, 1.45), (7.3, 8.7), "steel")
    r((0.4, 3.0), (-1.45, -0.5), (7.3, 8.7), "steel")
    r((2.8, 5.3), (0.0, 0.95), (7.3, 8.7), "steel_d")
    r((2.8, 5.3), (-0.95, 0.0), (7.3, 8.7), "steel_d")
    r((4.5, 6.2), (0.0, 1.05), (7.1, 8.9), "pad")
    r((4.5, 6.2), (-1.05, 0.0), (7.1, 8.9), "pad")
    r((2.1, 3.6), (-1.75, 1.75), (7.0, 9.0), "brass")
    r((0.4, 1.0), (-1.1, 1.1), (7.0, 9.0), "steel")
    r((-0.1, 0.45), (-0.6, 0.6), (6.9, 9.1), "steel_d")


def chain(m, a, b, sag, n, length=1.9, width=1.2, thick=0.42, z=8):
    """A chain of n links hung from a to b so that it sags by sag in the middle; the links alternate flat and turned."""
    for i in range(n):
        t = i / (n - 1)
        x = a[0] + (b[0] - a[0]) * t
        y = a[1] + (b[1] - a[1]) * t - sag * math.sin(math.pi * t)
        m.link((x, y, z), length, width, thick, "steel" if i % 2 == 0 else "steel_d", "z" if i % 2 == 0 else "x")


def clamps():
    sh = Sheet()
    sh.add("steel", 24, 24, steel, (190, 196, 206), 81)
    sh.add("steel_d", 16, 16, steel, (118, 124, 136), 82)
    sh.add("brass", 16, 16, brass, 83)
    sh.add("pad", 16, 16, lambda a: _tip(a))
    m = Model(sh)
    clamp(m, 5.4, 10.2, -1)
    clamp(m, 10.6, 10.2, 1)
    m.loop((5.4, 10.2, 8), 0.8, 0.4, 0.8, "steel", "z", n=8)
    m.loop((10.6, 10.2, 8), 0.8, 0.4, 0.8, "steel", "z", n=8)
    chain(m, (5.4, 8.9), (10.6, 8.9), 2.4, 9, 1.6, 1.0, 0.4)
    return sh, m, display(gui=(18, -25, 0))


def _tip(a):
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            put(a, x, y, (170, 28, 36), (noise(x, y, 84) - 0.5) * 12 + (12 if y < 2 else 0) + (-18 if x % 3 == 0 else 0))


# ---------------------------------------------------------------------------------------------------------------- candle

def wax_candle(flame=0):
    sh = Sheet()
    sh.add("wax", 16, 32, wax, (176, 24, 46), 91)
    sh.add("waxl", 16, 8, wax, (206, 56, 78), 92)
    sh.add("brass", 32, 16, brass, 93)
    sh.add("brass_d", 16, 16, brass, 94, (150, 112, 44))
    sh.add("wick", 4, 8, flat, (30, 26, 24), 0, 95)
    sh.add("flame", 12, 20, flame_patch, flame)
    sh.add("glow", 12, 20, flame_patch, 1)
    m = Model(sh)
    # the holder: a wide dish with a raised rim, a stem with a knob, a cup for the candle, and a ring to put a finger through
    m.column(8, 8, 5.2, 0.0, 0.7, "brass", side="brass_d")
    m.column(8, 8, 4.5, 0.7, 1.3, "brass_d")
    m.loop((8, 1.3, 8), 4.4, 0.5, 0.9, "brass", "y")
    m.column(8, 8, 1.4, 1.3, 2.2, "brass")
    m.column(8, 8, 2.1, 2.2, 2.8, "brass_d")
    m.column(8, 8, 1.2, 2.8, 3.4, "brass")
    m.loop((8, 3.4, 8), 2.05, 0.5, 1.5, "brass", "y")
    m.loop((13.3, 2.6, 8), 1.9, 0.55, 0.8, "brass", "z")
    m.box((11.4, 2.0, 7.6), (12.6, 3.2, 8.4), "brass_d")
    # the candle: an upright column, a wick, and wax that has run down it in drips
    m.column(8, 8, 1.95, 3.4, 12.2, "wax", side="wax")
    m.box((6.6, 11.9, 6.6), (9.4, 12.4, 9.4), "waxl")
    m.box((7.9, 12.4, 7.9), (8.1, 13.5, 8.1), "wick")
    for dx, dz, ln in ((1.55, 0.3, 3.4), (-1.45, 0.9, 2.2), (0.3, -1.6, 4.4), (-0.6, 1.55, 1.5), (1.2, -1.0, 2.6)):
        m.box((8 + dx - 0.35, 12.0 - ln, 8 + dz - 0.35), (8 + dx + 0.35, 12.2, 8 + dz + 0.35), "waxl")
    m.box((6.3, 3.4, 6.3), (9.7, 3.9, 9.7), "waxl")
    lean = (-0.5, 0.0, 0.5)[flame]
    m.box((7.0 + lean, 13.2, 7.94), (9.0 + lean, 16.2, 8.06), "flame", {"north": "=flame", "south": "=flame"})
    m.box((7.94 + lean, 13.2, 7.0), (8.06 + lean, 16.2, 9.0), "flame", {"east": "=flame", "west": "=flame"})
    return sh, m, display(gui=(14, -28, 0))


# ---------------------------------------------------------------------------------------------------------------- collar

def collar():
    sh = Sheet()
    sh.add("band", 8, 12, studs, BLACK, 101)
    sh.add("lea_e", 24, 24, leather, (24, 20, 22), 102, None, False)
    sh.add("inner", 16, 16, leather, (96, 60, 44), 103, None, False)
    sh.add("strap", 16, 11, strap_holes, (46, 34, 34), 104)
    sh.add("steel", 16, 16, steel, (190, 196, 206), 105)
    sh.add("steel_d", 16, 16, steel, (116, 122, 134), 106)
    sh.add("stud", 8, 8, steel, (200, 206, 216), 107)
    m = Model(sh)
    # the band lies on its edge round an invisible neck: leather outside, tan inside, studs set along it
    m.loop((8, 5.0, 8), 5.2, 0.9, 3.0, "lea_e", "y", inner="inner", outer="band")
    # the strap that overlaps, with its holes, over the front left
    m.loop((8, 5.0, 8), 5.55, 0.4, 2.3, "lea_e", "y", arc=(90, 180), outer="strap")
    # studs standing off the band
    for k in range(16):
        a = math.radians(k * 22.5 + 11.25)
        if 100 < k * 22.5 + 11.25 < 190:
            continue
        x, z = 8 + 5.7 * math.cos(a), 8 + 5.7 * math.sin(a)
        m.box((x - 0.35, 4.6, z - 0.35), (x + 0.35, 5.4, z + 0.35), "stud")
    # buckle at the front left: a steel frame standing on the band, a prong across it
    a = math.radians(135)
    bx, bz = 8 + 5.95 * math.cos(a), 8 + 5.95 * math.sin(a)
    o = (bx, 5.0, bz)
    for (x0, y0, z0, x1, y1, z1, mt) in ((-1.15, 3.55, -0.3, 1.15, 3.95, 0.3, "steel"), (-1.15, 6.05, -0.3, 1.15, 6.45, 0.3, "steel"),
                                         (-1.15, 3.55, -0.3, -0.75, 6.45, 0.3, "steel"), (0.75, 3.55, -0.3, 1.15, 6.45, 0.3, "steel_d"),
                                         (-0.1, 3.7, -0.15, 0.1, 6.3, 0.5, "steel_d")):
        m.box((bx + x0, y0, bz + z0), (bx + x1, y1, bz + z1), mt, rot=("y", -45, o))
    # the O-ring at the front: a plate, then a ring hanging from it
    m.box((7.2, 3.8, 13.3), (8.8, 6.2, 14.3), "steel_d")
    m.box((7.5, 3.0, 13.6), (8.5, 3.9, 14.1), "steel")
    m.loop((8, 1.6, 14.0), 1.5, 0.7, 0.8, "steel", "z")
    return sh, m, display(gui=(32, -28, 0))


# ---------------------------------------------------------------------------------------------------------------- leash

def leash():
    sh = Sheet()
    sh.add("lea", 32, 24, leather, (42, 28, 24), 111, STITCH)
    sh.add("lea_e", 24, 24, leather, (24, 18, 18), 112, None, False)
    sh.add("band", 8, 10, leather, (42, 28, 24), 113, STITCH)
    sh.add("brass", 24, 16, brass, 114)
    sh.add("steel", 16, 16, steel, (190, 196, 206), 115)
    sh.add("steel_d", 16, 16, steel, (116, 122, 134), 116)
    m = Model(sh)
    # the hand loop at the upper right: a stitched band closed by a brass sleeve
    m.loop((11.3, 11.3, 8), 3.1, 0.95, 1.7, "lea_e", "z", inner="lea_e", outer="band")
    m.bar((9.0, 9.0, 7.15), (5.4, 5.4, 7.15), 1.7, "lea", faces={"south": "lea", "north": "lea_e"}, depth=1.7)
    m.box((8.5, 8.2, 7.0), (10.5, 9.8, 9.0), "brass", rot=("z", 45, (9.5, 9.0, 8)))
    m.box((6.3, 5.9, 7.0), (7.9, 7.3, 9.0), "brass", rot=("z", 45, (7.1, 6.6, 8)))
    # ring and swivel snap hook at the foot
    m.loop((4.6, 4.6, 8), 1.0, 0.5, 0.9, "steel", "z", n=8)
    r = lambda u, v, z, mat: m.rbox((3.6, 3.6), -45, u, v, z, mat, mirror=-1)
    r((0.0, 3.4), (-0.35, 0.55), (7.4, 8.6), "steel")
    r((2.8, 3.5), (0.55, 1.45), (7.4, 8.6), "steel_d")
    r((0.4, 3.0), (1.0, 1.45), (7.5, 8.5), "steel")
    r((0.0, 0.7), (0.55, 1.45), (7.3, 8.7), "steel_d")
    r((2.6, 3.3), (-0.5, 0.2), (7.2, 8.8), "steel_d")
    return sh, m, display(gui=(16, -28, 0))
