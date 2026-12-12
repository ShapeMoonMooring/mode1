#!/usr/bin/env python3
"""The car transporter trailer: a braked single-axle flatbed with twin runways, an A-frame drawbar and hinged ramps.

Run from the repository root:  python3 tools/gen_trailer.py   (add --no-preview to skip the renders)
Needs numpy and Pillow. Uses the mesh helpers of gen_fleet (the same quads, materials and atlas panels as the cars)
but keeps its own atlas, so the fleet's files are untouched. Writes models/entity/car_trailer.json, the entity
texture textures/entity/car_trailer.png and the item icon textures/item/car_trailer.png.

The mesh is in metres, +x left, +y up, +z forward, origin on the ground under the axle: the dimensions of
TrailerEntity (deck 0.7 high from z -3.4 to 2.4, 1.2 half width, hitch 3.9 ahead of the axle). Parts:
  chassis deck headboard mudguards axle springs drawbar coupling jockey chain cable winch tiedowns straps
  lamp_housing markers plate        drawn as they stand
  wheel_l wheel_r                   about the origin; the renderer spins them at the anchors of the same name
  ramp_l ramp_r                     about their hinge; the renderer swings them on the anchors of the same name
  lt_park lt_brake lt_left lt_right additive lamp overlays, lit from the towing vehicle
"""
import json, math, os, sys
import numpy as np
from PIL import Image, ImageDraw

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import gen_fleet as gf
from gen_fleet import V, Q, box, rod, cyl, sbox, zquad, lamp, Panel, MAT

ASSETS = gf.ASSETS
OUT = gf.OUT
parts = gf.parts
ANCH = {}

# Measures shared with TrailerEntity
HW, TOP, Z_FRONT, Z_REAR, DRAWBAR = 1.2, 0.70, 2.4, -3.4, 3.9
WHEEL_X, WHEEL_R, WHEEL_W = 1.32, 0.42, 0.28
RAMP_LEN, RAMP_HALF, RAMP_X = 2.0, 0.40, 0.72
RAIL_X = 0.62
PX_M = 128          # texels per metre on the long panels

P = {}


# ---------------------------------------------------------------- atlas ----
def fresh_atlas():
    gf.tex = Image.new("RGBA", (gf.ATLAS, gf.ATLAS_H), (0, 0, 0, 0))
    gf.pnt = Image.new("RGBA", (gf.ATLAS, gf.ATLAS_H), (0, 0, 0, 0))
    gf._shelf[:] = [2, 2, 0]
    gf.MAT.clear()
    parts.clear()
    for name, color in {
        "black": (22, 22, 24, 255), "rubber": (26, 26, 27, 255), "well": (18, 18, 19, 255), "seam": (12, 12, 14, 255),
        "steel": (128, 132, 138, 255), "dark_steel": (66, 69, 74, 255), "chrome": (196, 200, 206, 255),
        "galv": (150, 156, 160, 255), "zinc": (118, 124, 130, 255), "hazard": (224, 178, 28, 255),
        "strap": (232, 188, 24, 255), "red": (170, 22, 20, 255), "amber": (232, 140, 28, 255), "white": (230, 230, 224, 255),
        "glow_white": (255, 248, 225, 255), "glow_amber": (255, 150, 20, 255), "glow_red": (255, 30, 20, 255),
        "glow_dim": (120, 16, 10, 255), "glow_park": (120, 112, 96, 255), "wood": (124, 92, 58, 255),
    }.items():
        gf.swatch(name, color)


def noise_panel(w, h, base, amount, seed, streak=0):
    """Galvanised steel: fine grain with spangle cells and, if wanted, streaks along u."""
    rng = np.random.default_rng(seed)
    p = Panel(w, h, k=1)
    cell = rng.integers(-amount, amount + 1, (h // 6 + 1, w // 6 + 1))
    cells = np.kron(cell, np.ones((6, 6), int))[:h, :w]
    grain = rng.integers(-amount // 2, amount // 2 + 1, (h, w))
    v = base + cells * 0.7 + grain
    if streak:
        v = v + np.kron(rng.integers(-streak, streak + 1, (h, 1)), np.ones((1, w), int))
    v = np.clip(v, 0, 255).astype(np.uint8)
    rgb = np.dstack([v, np.clip(v.astype(int) + 4, 0, 255).astype(np.uint8), np.clip(v.astype(int) + 9, 0, 255).astype(np.uint8), np.full((h, w), 255, np.uint8)])
    p.img = Image.fromarray(rgb, "RGBA")
    return p.commit()


def checker_panel(w, h, base=(150, 154, 160), seed=5, pitch=15, rungs=None):
    """Chequer plate: raised lugs in alternating directions, each with a shadow side. u runs along the length."""
    p = noise_panel(w, h, base[0], 8, seed)
    d = ImageDraw.Draw(p.img)
    lo, hi = tuple(int(c * 0.55) for c in base) + (255,), tuple(min(255, int(c * 1.22)) for c in base) + (255,)
    mid = tuple(int(c * 1.0) for c in base) + (255,)
    row = 0
    y = pitch / 2
    while y < h:
        x = pitch / 2 + (pitch / 2 if row % 2 else 0)
        col = 0
        while x < w:
            horizontal = (row + col) % 2 == 0
            dx, dy = (4.5, 0) if horizontal else (0, 4.5)
            d.line([x - dx + 1, y - dy + 1.4, x + dx + 1, y + dy + 1.4], fill=lo, width=3)
            d.line([x - dx, y - dy, x + dx, y + dy], fill=mid, width=3)
            d.line([x - dx, y - dy - (0.8 if horizontal else 0), x + dx - (0 if horizontal else 0.8), y + dy - (0 if horizontal else 0)], fill=hi, width=1)
            x += pitch
            col += 1
        y += pitch * 0.5
        row += 1
    if rungs:
        for r0 in range(rungs, w - rungs, rungs):
            d.rectangle([r0, 0, r0 + 3, h - 1], fill=(86, 90, 96, 255))
            d.line([r0 + 4, 0, r0 + 4, h - 1], fill=lo, width=1)
            d.line([r0, 0, r0, h - 1], fill=hi, width=1)
    return p.commit()


def lens_panel(color, kind="lens"):
    w, h = 24, 12
    p = Panel(w, h, (54, 55, 58, 255))
    d = p.d
    dark = tuple(int(c * 0.62) for c in color) + (255,)
    light = tuple(min(255, int(c * 1.25)) for c in color) + (255,)
    d.rectangle([1, 1, w - 2, h - 2], fill=tuple(color) + (255,))
    if kind == "lens":
        for x in range(3, w - 2, 3):
            d.line([x, 2, x, h - 3], fill=dark, width=1)
        d.ellipse([w / 2 - 4, h / 2 - 3, w / 2 + 3, h / 2 + 2], fill=light)
    else:
        # Reflector: a field of small prisms
        for yy in range(2, h - 2, 3):
            for xx in range(2 + (yy // 3 % 2) * 2, w - 2, 4):
                d.rectangle([xx, yy, xx + 1, yy + 1], fill=light)
                d.rectangle([xx + 2, yy + 1, xx + 2, yy + 2], fill=dark)
    return p.commit()


def build_panels():
    P["galv"] = noise_panel(96, 96, 146, 14, 3, streak=5)
    P["ramp_under"] = noise_panel(96, 240, 140, 14, 6, streak=4)
    P["galv_dark"] = noise_panel(32, 32, 88, 10, 4, streak=3)
    P["deck"] = checker_panel(int(5.8 * PX_M), int(0.98 * PX_M), seed=5)
    P["ramp"] = checker_panel(int(RAMP_LEN * PX_M), int(2 * RAMP_HALF * PX_M), seed=9, rungs=34)
    P["plate_pad"] = checker_panel(96, 128, seed=11)
    tread = Panel(32, 16, (30, 30, 31, 255))
    for u in (8, 16, 24):
        tread.d.line([u, 0, u, 15], fill=(12, 12, 13, 255), width=2)
    for x in range(0, 32, 8):
        tread.d.line([x, 3, x + 4, 3], fill=(14, 14, 15, 255), width=1)
        tread.d.line([x + 4, 11, x + 8, 11], fill=(14, 14, 15, 255), width=1)
    P["tread"] = tread.commit()
    brake = Panel(48, 48, (18, 18, 20, 255))
    brake.d.ellipse([9, 9, 38, 38], fill=(104, 100, 94, 255))
    brake.d.ellipse([12, 12, 35, 35], fill=(84, 80, 76, 255))
    brake.d.ellipse([19, 19, 28, 28], fill=(52, 54, 58, 255))
    P["brake"] = brake.commit()
    P["wheel"] = gf.wheel_face("steel", (176, 178, 182), 5)
    P["amber"] = lens_panel((236, 150, 36))
    P["red"] = lens_panel((190, 26, 22))
    P["refl"] = lens_panel((200, 30, 26), "refl")
    P["refl_white"] = lens_panel((220, 220, 214), "refl")
    P["refl_amber"] = lens_panel((236, 150, 36), "refl")
    P["plate"] = gf.plate("GT 944 T", bg=(240, 196, 40, 255), band=None)
    P["gtw"] = gf.plate("GTW 3500 KG", fg=(20, 20, 22, 255), bg=(206, 208, 206, 255), w=40, h=9)
    P["strap"] = strap_panel()


def strap_panel():
    p = Panel(16, 16, (232, 188, 24, 255), k=2)
    for y in range(0, 16, 4):
        p.d.line([0, y, 15, y], fill=(206, 164, 18, 255), width=1)
    p.d.line([0, 1, 15, 1], fill=(40, 40, 42, 255))
    p.d.line([0, 14, 15, 14], fill=(40, 40, 42, 255))
    return p.commit()


# ---------------------------------------------------------------- shapes ----
def beam(part, a, b, w, h, mat, caps=True):
    """A rectangular bar from a to b, w wide and h deep (h measured towards up, w across it)."""
    a, b = V(*a), V(*b)
    d = (b - a) / np.linalg.norm(b - a)
    s = np.cross(d, V(0, 1, 0))
    if np.linalg.norm(s) < 1e-6:
        s = V(1, 0, 0)
    s /= np.linalg.norm(s)
    u = np.cross(s, d)
    cs = [s * w / 2 + u * h / 2, -s * w / 2 + u * h / 2, -s * w / 2 - u * h / 2, s * w / 2 - u * h / 2]
    for i in range(4):
        c0, c1 = cs[i], cs[(i + 1) % 4]
        gf.face(part, [a + c0, a + c1, b + c1, b + c0], mat, c0 + c1)
    if caps:
        gf.face(part, [a + c for c in cs], mat, -d)
        gf.face(part, [b + c for c in cs], mat, d)


def mirrored(fn, *args, **kw):
    """Run a builder for both sides of the trailer: sx = +1 (left) then -1."""
    for sx in (1, -1):
        fn(sx, *args, **kw)


def xmirror_xf(sx):
    """A transform that turns a left-hand part into its right-hand twin (half a turn about the vertical)."""
    return None if sx > 0 else (lambda p: np.array([-p[0], p[1], -p[2]]))


def tex_top(part, x0, x1, y, z0, z1, panel):
    """A horizontal quad whose texture runs its u along z, so long plates need no stretching."""
    Q(part, [(x0, y, z0), (x1, y, z0), (x1, y, z1), (x0, y, z1)],
      [panel.uv(0, 0), panel.uv(0, 1), panel.uv(1, 1), panel.uv(1, 0)], (0, 1, 0))


def arc_strip(part, c, ra, th, x0, x1, a0, a1, n, mat, flange=0.0, flange_x=None):
    """A mudguard: a band of width x0..x1 round an axle at c, from angle a0 to a1 (0 straight up, towards +z positive)."""
    for i in range(n):
        t0 = a0 + (a1 - a0) * i / n
        t1 = a0 + (a1 - a0) * (i + 1) / n
        p0 = (c[1] + ra * math.cos(t0), c[2] + ra * math.sin(t0))
        p1 = (c[1] + ra * math.cos(t1), c[2] + ra * math.sin(t1))
        q0 = (c[1] + (ra - th) * math.cos(t0), c[2] + (ra - th) * math.sin(t0))
        q1 = (c[1] + (ra - th) * math.cos(t1), c[2] + (ra - th) * math.sin(t1))
        mid = ((t0 + t1) / 2)
        out = V(0, math.cos(mid), math.sin(mid))
        gf.face(part, [(x0, p0[0], p0[1]), (x1, p0[0], p0[1]), (x1, p1[0], p1[1]), (x0, p1[0], p1[1])], mat, out)
        Q(part, [(x0, q0[0], q0[1]), (x1, q0[0], q0[1]), (x1, q1[0], q1[1]), (x0, q1[0], q1[1])], MAT["dark_steel"], -out)
        if flange:
            xo = flange_x if flange_x is not None else x1
            fl0 = (c[1] + (ra - flange) * math.cos(t0), c[2] + (ra - flange) * math.sin(t0))
            fl1 = (c[1] + (ra - flange) * math.cos(t1), c[2] + (ra - flange) * math.sin(t1))
            gf.face(part, [(xo, p0[0], p0[1]), (xo, p1[0], p1[1]), (xo, fl1[0], fl1[1]), (xo, fl0[0], fl0[1])], mat, (1 if xo > c[0] else -1, 0, 0))


def link_chain(part, p0, p1, sag, n, flat=0.030, thin=0.011):
    """A chain of alternating links hanging between two points."""
    p0, p1 = V(*p0), V(*p1)

    def at(t):
        return p0 + (p1 - p0) * t - V(0, sag * 4 * t * (1 - t), 0)

    for i in range(n):
        a, b = at(i / n), at((i + 1) / n)
        cen = (a + b) / 2
        d = (b - a) / np.linalg.norm(b - a)
        a2, b2 = cen - d * 0.026, cen + d * 0.026
        if i % 2:
            beam(part, a2, b2, flat, thin, "zinc")
        else:
            beam(part, a2, b2, thin, flat, "zinc")


def helix(part, a, b, r, turns, rr, mat, seg=7):
    a, b = V(*a), V(*b)
    n = int(turns * seg)
    pts = []
    for i in range(n + 1):
        t = i / n
        ph = 2 * math.pi * turns * t
        pts.append(a + (b - a) * t + V(r * math.cos(ph), r * math.sin(ph), 0))
    for p, q in zip(pts, pts[1:]):
        rod(part, p, q, rr, mat, n=4)


# ---------------------------------------------------------------- parts ----
def build_chassis():
    g = P["galv"]
    z0, z1 = Z_REAR + 0.04, Z_FRONT - 0.1
    for sx in (1, -1):
        x = sx * RAIL_X
        # Main rails: channel sections, the web on the outside
        box("chassis", (x - 0.05, 0.52, z0), (x + 0.05, 0.535, z1), g)
        box("chassis", (x - 0.05, 0.645, z0), (x + 0.05, 0.66, z1), g)
        box("chassis", (x + sx * 0.04, 0.535, z0), (x + sx * 0.05, 0.645, z1), g)
        # Outer edge angle carrying the runway
        xo = sx * (HW - 0.05)
        box("chassis", (xo - 0.05, 0.585, Z_REAR), (xo + 0.05, 0.66, Z_FRONT), g, skip=("y+",))
        box("chassis", (xo - 0.05, 0.585, Z_REAR), (xo - 0.04, 0.66, Z_FRONT), g)
        # Diagonal braces from the main rail out to the edge
        for za, zb in ((-3.3, -2.6), (-1.3, -0.65), (0.7, 1.4), (1.6, 2.3)):
            beam("chassis", (x + sx * 0.05, 0.60, za), (xo - sx * 0.05, 0.60, zb), 0.035, 0.05, g)
    # Cross-members, each a rectangular tube between the main rails and on out to the edge angles
    for z in (-3.34, -2.75, -2.15, -1.55, -0.95, 0.95, 1.55, 2.15, 2.3):
        box("chassis", (-HW + 0.05, 0.555, z - 0.035), (HW - 0.05, 0.655, z + 0.035), g)
    # Spine beam the drawbar continues from
    box("chassis", (-0.05, 0.54, Z_REAR + 0.1), (0.05, 0.655, Z_FRONT), P["galv_dark"])
    # Gusset plates at the rail joints
    for sx in (1, -1):
        for z in (-2.75, -1.55, 1.55, 2.15):
            box("chassis", (sx * RAIL_X - 0.06, 0.64, z - 0.06), (sx * RAIL_X + 0.06, 0.655, z + 0.06), "dark_steel")


def build_deck():
    for sx in (1, -1):
        x0, x1 = (0.22, HW) if sx > 0 else (-HW, -0.22)
        # Runway: chequer plate with an upturned outer lip and a low inner kerb
        Q("deck", [(x0, TOP, Z_REAR), (x1, TOP, Z_REAR), (x1, TOP, Z_FRONT), (x0, TOP, Z_FRONT)],
          [P["deck"].uv(0, 0), P["deck"].uv(0, 1), P["deck"].uv(1, 1), P["deck"].uv(1, 0)], (0, 1, 0))
        box("deck", (x0, TOP - 0.04, Z_REAR), (x1, TOP, Z_FRONT), P["galv"], skip=("y+",))
        xo = sx * (HW - 0.015)
        box("deck", (xo - 0.015, TOP, Z_REAR), (xo + 0.015, TOP + 0.07, Z_FRONT), P["galv"])
        xi = sx * 0.235
        box("deck", (xi - 0.015, TOP, Z_REAR), (xi + 0.015, TOP + 0.04, Z_FRONT), P["galv"])
        # Slots in the plate, to drain and to grip
        for z in np.arange(-3.0, 2.1, 0.45):
            xs = sx * 0.72
            Q("deck", [(xs - 0.16, TOP + 0.002, z), (xs + 0.16, TOP + 0.002, z), (xs + 0.16, TOP + 0.002, z + 0.035), (xs - 0.16, TOP + 0.002, z + 0.035)], MAT["well"], (0, 1, 0))
        # Hinge brackets where the ramps are pinned on
        for dx in (-0.36, 0.36):
            box("deck", (sx * RAMP_X + dx - 0.025, TOP - 0.06, Z_REAR - 0.045), (sx * RAMP_X + dx + 0.025, TOP + 0.005, Z_REAR + 0.02), "dark_steel")
    # Front platform for the winch
    tex_top("deck", -0.30, 0.30, TOP, Z_FRONT, 2.95, P["plate_pad"])
    box("deck", (-0.30, TOP - 0.04, Z_FRONT), (0.30, TOP, 2.95), P["galv"], skip=("y+",))
    # Short plate across the centre at the tail, for the lamp board
    box("deck", (-0.22, TOP - 0.04, Z_REAR), (0.22, TOP, Z_REAR + 0.22), P["galv"])


def build_headboard():
    g = P["galv"]
    z0, z1 = 2.30, 2.40
    top = 1.18
    for sx in (1, -1):
        x = sx * (HW - 0.06)
        box("headboard", (x - 0.03, TOP, z0), (x + 0.03, top, z1), g)
        # Corner gusset to the deck
        beam("headboard", (x - sx * 0.02, TOP + 0.02, z0 - 0.04), (x - sx * 0.02, TOP + 0.26, z0 - 0.04), 0.03, 0.03, g)
    box("headboard", (-HW + 0.03, top - 0.06, z0), (HW - 0.03, top, z1), g)
    box("headboard", (-HW + 0.06, 0.93, z0 + 0.02), (HW - 0.06, 0.97, z1 - 0.02), g)
    for x in np.arange(-1.0, 1.01, 0.2):
        box("headboard", (x - 0.012, TOP, z0 + 0.03), (x + 0.012, top - 0.06, z1 - 0.03), "zinc")
    # Fairlead the winch cable passes through
    cyl("headboard", (0, 0.80, 2.36), 0, 0.035, 0.26, 10, "steel")
    box("headboard", (-0.14, 0.76, z0), (-0.12, 0.85, z1 + 0.04), "dark_steel")
    box("headboard", (0.12, 0.76, z0), (0.14, 0.85, z1 + 0.04), "dark_steel")
    # Data plate on the headboard's front face
    zquad("headboard", -0.18, 0.18, 1.00, 1.08, z1 + 0.003, P["gtw"], 1)


def build_wheels():
    for sx, name in ((1, "wheel_l"), (-1, "wheel_r")):
        gf.XF[0] = xmirror_xf(sx)
        gf.build_wheel(name, WHEEL_R, WHEEL_W, P["wheel"], tread=P["tread"], dish=0.22, brake_tex=P["brake"])
        xf = WHEEL_W / 2 - WHEEL_W * 0.22
        for i in range(5):
            a = i * 2 * math.pi / 5 + math.pi / 2
            c = (xf + 0.012, 0.068 * math.cos(a) + 0.0, 0.068 * math.sin(a))
            cyl(name, c, 0, 0.0165, 0.032, 6, "chrome")
        cyl(name, (xf + 0.015, 0, 0), 0, 0.035, 0.03, 12, "steel")
        gf.XF[0] = None


def build_axle_and_springs():
    y = WHEEL_R
    cyl("axle", (0, y, 0), 0, 0.045, 2 * (WHEEL_X - 0.14), 8, "dark_steel", caps=False)
    for sx in (1, -1):
        x = sx * WHEEL_X
        # Stub axle, hub and the drum brake behind the wheel
        cyl("axle", (sx * (WHEEL_X - 0.09), y, 0), 0, 0.07, 0.12, 10, "steel")
        cyl("axle", (sx * (WHEEL_X - 0.12), y, 0), 0, 0.235, 0.075, 16, P["galv_dark"])
        cyl("axle", (sx * (WHEEL_X - 0.165), y, 0), 0, 0.26, 0.012, 16, "dark_steel")
        for dz in (-1, 1):
            cyl("axle", (sx * (WHEEL_X - 0.12), y + 0.20, dz * 0.08), 0, 0.02, 0.05, 6, "black")
        # Spring seat: the axle is clamped beneath the leaf pack
        xs = sx * RAIL_X
        box("springs", (xs - 0.055, 0.352, -0.13), (xs + 0.055, 0.372, 0.13), "dark_steel")
        for dz in (-1, 1):
            for dx in (-1, 1):
                rod("springs", (xs + dx * 0.04, 0.37, dz * 0.075), (xs + dx * 0.04, 0.515, dz * 0.075), 0.009, "chrome", n=5)
        box("springs", (xs - 0.055, 0.508, -0.11), (xs + 0.055, 0.52, 0.11), "dark_steel")
        # Leaf pack: four leaves, the master on top reaching the hangers
        for k, half in enumerate((0.58, 0.46, 0.34, 0.22)):
            yc = 0.471 + 0.012 * (3 - k) + 0.006
            zs = np.linspace(-half, half, 7)
            for za, zb in zip(zs, zs[1:]):
                ya = yc - 0.03 * (za / 0.58) ** 2
                yb = yc - 0.03 * (zb / 0.58) ** 2
                sbox("springs", (xs, ya, za), (xs, yb, zb), 0.045, 0.012, "dark_steel")
        # Front hanger and rear shackle
        for z in (-0.6, 0.6):
            box("springs", (xs - 0.05, 0.47, z - 0.03), (xs + 0.05, 0.52, z + 0.03), "dark_steel")
            cyl("springs", (xs, 0.472, z), 0, 0.016, 0.12, 8, "chrome", caps=True)


def build_mudguards():
    for sx in (1, -1):
        c = (sx * WHEEL_X, WHEEL_R, 0)
        x0, x1 = sorted((sx * (WHEEL_X - 0.2), sx * (WHEEL_X + 0.2)))
        arc_strip("mudguards", c, 0.51, 0.012, x0, x1, -math.radians(66), math.radians(66), 14, P["galv"], flange=0.07, flange_x=sx * (WHEEL_X + 0.2))
        # Rolled edges and the rubber flap behind the wheel
        zr = -0.51 * math.sin(math.radians(66)) - 0.01
        yr = WHEEL_R + 0.51 * math.cos(math.radians(66))
        box("mudguards", (x0, 0.26, zr - 0.012), (x1, yr, zr), "rubber")
        box("mudguards", (x0 + 0.02, 0.24, zr - 0.012), (x1 - 0.02, 0.27, zr), "rubber")
        # Brackets stay the mudguard to the edge angle
        for z in (-0.28, 0.28):
            beam("mudguards", (sx * (HW - 0.01), 0.60, z), (sx * (WHEEL_X - 0.12), WHEEL_R + 0.50 * math.cos(math.asin(z / 0.5)) - 0.01, z), 0.025, 0.02, "dark_steel")
        # Side reflector
        box("mudguards", (sx * (WHEEL_X + 0.2) - 0.004, 0.84, -0.04), (sx * (WHEEL_X + 0.2) + 0.012, 0.88, 0.04), P["refl_amber"])


def build_drawbar():
    g, dk = P["galv"], P["galv_dark"]
    zs, zj = 1.4, 3.2
    for sx in (1, -1):
        beam("drawbar", (sx * RAIL_X, 0.565, zs), (sx * 0.065, 0.565, zj), 0.075, 0.11, g)
        # Bolted plates where the arm joins the chassis
        box("drawbar", (sx * RAIL_X - 0.05, 0.50, zs - 0.12), (sx * RAIL_X + 0.05, 0.515, zs + 0.2), "dark_steel")
    box("drawbar", (-0.34, 0.51, 2.40 - 0.03), (0.34, 0.62, 2.40 + 0.03), g)
    # Single tube to the coupling head, with an overrun housing where the arms meet
    box("drawbar", (-0.07, 0.51, zj - 0.05), (0.07, 0.62, 3.56), dk)
    box("drawbar", (-0.13, 0.49, 3.05), (0.13, 0.64, 3.2), "dark_steel")
    for dx in (-0.09, 0.09):
        cyl("drawbar", (dx, 0.645, 3.125), 1, 0.018, 0.02, 6, "chrome")
    # Rubber bellows of the damper
    cyl("drawbar", (0, 0.565, 3.35), 2, 0.085, 0.3, 10, "rubber", caps=False)
    for z in (3.2, 3.5):
        cyl("drawbar", (0, 0.565, z), 2, 0.09, 0.02, 10, "dark_steel")
    zquad("drawbar", -0.05, 0.05, 0.66, 0.69, 3.06, P["gtw"], 1)
    # Coupling head: a cast housing over a socket, with the handbrake lever
    box("coupling", (-0.115, 0.44, 3.56), (0.115, 0.60, DRAWBAR), "steel")
    box("coupling", (-0.12, 0.60, 3.58), (0.12, 0.625, DRAWBAR - 0.02), "dark_steel")
    cyl("coupling", (0, 0.626, 3.73), 1, 0.07, 0.01, 14, "well")
    box("coupling", (-0.13, 0.46, 3.78), (-0.115, 0.58, 3.88), "dark_steel")
    box("coupling", (0.115, 0.46, 3.78), (0.13, 0.58, 3.88), "dark_steel")
    # Handbrake lever and the coupling's safety catch
    rod("coupling", (0.0, 0.625, 3.62), (0.0, 0.76, 3.52), 0.014, "dark_steel", n=6)
    rod("coupling", (-0.05, 0.76, 3.52), (0.05, 0.76, 3.52), 0.022, "black", n=6)
    box("coupling", (-0.03, 0.625, 3.80), (0.03, 0.665, 3.87), "red")
    # Eyes for the chains
    for sx in (1, -1):
        box("drawbar", (sx * 0.10 - 0.02, 0.50, 3.22), (sx * 0.10 + 0.02, 0.53, 3.34), "dark_steel")


def build_jockey():
    # Hinged on the drawbar at the anchor, hanging down; the renderer folds it back when hitched
    box("jockey", (-0.085, -0.075, -0.06), (0.085, 0.075, 0.06), "dark_steel")
    box("jockey", (0.085, -0.04, -0.045), (0.2, 0.04, 0.045), "dark_steel")
    for dz in (-0.065, 0.065):
        cyl("jockey", (0.0, 0.0, dz), 0, 0.012, 0.19, 6, "chrome")
    cyl("jockey", (0.2, -0.22, 0), 1, 0.032, 0.36, 8, P["galv"])
    cyl("jockey", (0.2, -0.43, 0), 1, 0.022, 0.12, 8, "steel")
    box("jockey", (0.15, -0.485, -0.06), (0.25, -0.455, 0.06), "dark_steel")
    for dz in (-0.055, 0.055):
        box("jockey", (0.16, -0.50, dz - 0.008), (0.24, -0.455, dz + 0.008), "dark_steel")
    cyl("jockey", (0.2, -0.5, 0), 0, 0.10, 0.07, 14, "rubber")
    cyl("jockey", (0.2, -0.5, 0), 0, 0.055, 0.075, 10, "steel")
    # Winding handle
    rod("jockey", (0.2, -0.04, 0), (0.2, 0.05, 0), 0.01, "steel", n=5)
    rod("jockey", (0.2, 0.05, 0), (0.33, 0.05, 0), 0.01, "steel", n=5)
    rod("jockey", (0.33, 0.05, 0), (0.33, 0.05, 0.1), 0.014, "black", n=6)
    # Clamp bolts
    for dz in (-0.04, 0.04):
        cyl("jockey", (0.15, 0.045, dz), 1, 0.012, 0.03, 6, "chrome")


def build_chain_and_cable():
    for sx in (1, -1):
        link_chain("chain", (sx * 0.10, 0.52, 3.28), (-sx * 0.04, 0.50, 3.72), 0.16, 12)
    # A shackle through each eye and an S-hook at the free end
    for sx in (1, -1):
        cyl("chain", (sx * 0.10, 0.515, 3.28), 1, 0.022, 0.022, 8, "chrome")
        rod("chain", (-sx * 0.04, 0.50, 3.72), (-sx * 0.04, 0.45, 3.76), 0.008, "chrome", n=5)
        rod("chain", (-sx * 0.04, 0.45, 3.76), (-sx * 0.04, 0.50, 3.80), 0.008, "chrome", n=5)
    # Breakaway cable: housing, a curly lead to the towing vehicle and a snap hook
    box("cable", (-0.13, 0.50, 3.40), (-0.075, 0.60, 3.52), "black")
    box("cable", (-0.135, 0.52, 3.44), (-0.125, 0.58, 3.48), "red")
    helix("cable", (-0.12, 0.40, 3.52), (-0.12, 0.40, 3.86), 0.03, 6, 0.0065, "black")
    rod("cable", (-0.12, 0.43, 3.52), (-0.10, 0.52, 3.50), 0.006, "black", n=4)
    box("cable", (-0.14, 0.33, 3.855), (-0.10, 0.37, 3.895), "dark_steel")
    rod("cable", (-0.12, 0.33, 3.88), (-0.12, 0.29, 3.88), 0.007, "chrome", n=5)
    # Seven-pin plug, hanging on its own lead
    helix("cable", (0.12, 0.40, 3.52), (0.12, 0.36, 3.84), 0.026, 5, 0.0055, "black")
    box("cable", (0.095, 0.29, 3.835), (0.145, 0.355, 3.9), "black")
    box("cable", (0.095, 0.28, 3.835), (0.145, 0.30, 3.9), "red")
    box("cable", (0.115, 0.45, 3.5), (0.17, 0.52, 3.57), "black")


def build_winch():
    z = 2.68
    box("winch", (-0.22, TOP, 2.5), (0.22, TOP + 0.02, 2.88), "dark_steel")
    for sx in (1, -1):
        box("winch", (sx * 0.16 - 0.015, TOP + 0.02, z - 0.1), (sx * 0.16 + 0.015, 0.98, z + 0.1), "dark_steel")
    cyl("winch", (0, 0.84, z), 0, 0.055, 0.32, 12, "steel")
    cyl("winch", (0, 0.84, z), 0, 0.07, 0.19, 12, "black", caps=False)
    for dx in (-0.095, 0.095):
        cyl("winch", (dx, 0.84, z), 0, 0.10, 0.012, 14, "dark_steel")
    # Ratchet wheel, pawl and the folding crank
    cyl("winch", (0.19, 0.84, z), 0, 0.09, 0.016, 14, "dark_steel")
    box("winch", (0.17, 0.915, z - 0.03), (0.21, 0.95, z + 0.01), "steel")
    rod("winch", (0.225, 0.84, z), (0.225, 0.84, z - 0.2), 0.012, "steel", n=6)
    rod("winch", (0.225, 0.84, z - 0.2), (0.34, 0.84, z - 0.2), 0.016, "black", n=6)
    # Cable out of the drum, through the fairlead and down the centre of the deck to a hook
    rod("winch", (0, 0.775, z - 0.07), (0, 0.80, 2.4), 0.009, "steel", n=5)
    rod("winch", (0, 0.80, 2.4), (0, 0.70, 2.0), 0.009, "steel", n=5)
    rod("winch", (0, 0.70, 2.0), (0, 0.69, -0.9), 0.009, "steel", n=5)
    box("winch", (-0.05, 0.66, -1.03), (0.05, 0.71, -0.9), "dark_steel")
    rod("winch", (0, 0.66, -1.03), (0, 0.63, -1.09), 0.012, "chrome", n=6)
    rod("winch", (0, 0.63, -1.09), (0, 0.66, -1.14), 0.012, "chrome", n=6)


def d_ring(part, sx, z):
    xo = sx * HW
    box(part, (min(xo, xo + sx * 0.012), 0.555, z - 0.035), (max(xo, xo + sx * 0.012), 0.655, z + 0.035), "dark_steel")
    ring = [V(xo + sx * (0.012 + 0.06 * (1 + math.cos(a))), 0.61 + 0.045 * math.sin(a), z) for a in np.linspace(-math.pi / 2, math.pi / 2, 9)]
    for p, q in zip(ring, ring[1:]):
        rod(part, p, q, 0.008, "zinc", n=5)
    rod(part, ring[0], ring[-1], 0.008, "zinc", n=5)


def build_tiedowns():
    for sx in (1, -1):
        for z in (-2.95, -1.95, -1.1, 1.1, 1.95):
            d_ring("tiedowns", sx, z)
    # Lashing eyes on the runway's lip
    for sx in (1, -1):
        for z in (-2.5, 1.5):
            box("tiedowns", (sx * (HW - 0.07) - 0.025, TOP + 0.085, z - 0.03), (sx * (HW - 0.07) + 0.025, TOP + 0.1, z + 0.03), "dark_steel")


def build_straps():
    # A ratchet strap rolled up and hung on each end of the headboard's top rail, and a loose end with its hook
    for sx in (1, -1):
        x = sx * 0.62
        cyl("straps", (x, 1.12, 2.49), 2, 0.075, 0.095, 12, P["strap"])
        cyl("straps", (x, 1.12, 2.49), 2, 0.025, 0.1, 8, "black")
        box("straps", (x - 0.03, 1.0, 2.445), (x + 0.03, 1.07, 2.475), "chrome")
        box("straps", (x - 0.03, 0.988, 2.437), (x + 0.03, 1.0, 2.485), "dark_steel")
        rod("straps", (x - 0.03, 1.0, 2.46), (x - 0.03, 0.92, 2.46), 0.007, "black", n=4)
        rod("straps", (x + 0.03, 1.0, 2.46), (x + 0.03, 0.9, 2.46), 0.007, "black", n=4)
        # The loose strap with its hook
        Q("straps", [(x + sx * 0.12, 1.14, 2.445), (x + sx * 0.12 + sx * 0.04, 1.14, 2.445), (x + sx * 0.12 + sx * 0.04, 0.78, 2.445), (x + sx * 0.12, 0.78, 2.445)], P["strap"].corners(), (0, 0, 1))
        rod("straps", (x + sx * 0.14, 0.78, 2.445), (x + sx * 0.14, 0.72, 2.445), 0.007, "chrome", n=4)
        rod("straps", (x + sx * 0.14, 0.72, 2.445), (x + sx * 0.18, 0.7, 2.445), 0.007, "chrome", n=4)
        rod("straps", (x + sx * 0.18, 0.7, 2.445), (x + sx * 0.18, 0.74, 2.445), 0.007, "chrome", n=4)


def marker(part, x, y, z, facing, texture, glow, size=(0.14, 0.045)):
    """A marker lamp or reflector on a flank (facing = +1/-1 along x) or an end (facing = (0, +/-1) along z), with its glow."""
    w, h = size
    if isinstance(facing, tuple):
        sz = facing[1]
        pts = [V(x - w / 2, y - h / 2, z), V(x + w / 2, y - h / 2, z), V(x + w / 2, y + h / 2, z), V(x - w / 2, y + h / 2, z)]
        out = V(0, 0, sz)
        off = V(0, 0, 0.004 * sz)
    else:
        pts = [V(x, y - h / 2, z - w / 2), V(x, y - h / 2, z + w / 2), V(x, y + h / 2, z + w / 2), V(x, y + h / 2, z - w / 2)]
        out = V(facing, 0, 0)
        off = V(0.004 * facing, 0, 0)
    Q(part, pts, texture.corners() if isinstance(texture, Panel) else MAT[texture], out)
    if glow:
        Q("lt_park", [p + off for p in pts], MAT[glow], out)


def build_lamps():
    z = Z_REAR - 0.045
    # Lamp board: a beam across the tail carrying a cluster at each corner
    box("lamp_housing", (-HW + 0.02, 0.50, Z_REAR - 0.04), (HW - 0.02, 0.64, Z_REAR), "dark_steel")
    for sx in (1, -1):
        x0, x1 = sorted((sx * 0.98, sx * 1.24))
        box("lamp_housing", (x0, 0.46, Z_REAR - 0.045), (x1, 0.645, Z_REAR - 0.005), "black", skip=("z-",))
    lamp("ind", 0.99, 1.075, 0.49, 0.625, z - 0.001, P["amber"], sgn=-1, part="lamp_housing")
    lamp("brake", 1.08, 1.165, 0.49, 0.625, z - 0.001, P["red"], sgn=-1, part="lamp_housing")
    lamp("none", 1.17, 1.235, 0.49, 0.625, z - 0.001, P["refl"], sgn=-1, part="lamp_housing")
    # Plate on a bracket, with its lamp
    box("plate", (-0.25, 0.47, Z_REAR - 0.006), (0.25, 0.61, Z_REAR - 0.03), "dark_steel", skip=("z-",))
    zquad("plate", -0.23, 0.23, 0.485, 0.595, Z_REAR - 0.0305, P["plate"], -1)
    box("plate", (-0.05, 0.62, Z_REAR - 0.07), (0.05, 0.655, Z_REAR - 0.02), "black")
    Q("plate", [(-0.04, 0.6205, Z_REAR - 0.0705), (0.04, 0.6205, Z_REAR - 0.0705), (0.04, 0.6205, Z_REAR - 0.025), (-0.04, 0.6205, Z_REAR - 0.025)], MAT["white"], (0, -1, 0))
    for sx in (1, -1):
        # Side markers along the lip, red at the tail and white at the nose; reflectors below
        for zz in (-3.0, -1.2, 1.5):
            marker("markers", sx * (HW + 0.001 - 0.0), TOP + 0.043, zz, sx, "amber", "glow_amber")
        for zz in (-2.2, 0.8):
            marker("markers", sx * (HW + 0.001), 0.60, zz, sx, P["refl_amber"], None, (0.1, 0.045))
        marker("markers", sx * (HW - 0.07), 0.66 + 0.1, Z_REAR - 0.001, (0, -1), "red", "glow_red", (0.11, 0.04))
        marker("markers", sx * (HW - 0.07), 1.07, 2.401, (0, 1), "white", "glow_white", (0.11, 0.05))
        marker("markers", sx * 0.62, 0.60, 2.39, (0, 1), P["refl_white"], None, (0.16, 0.05))
        marker("markers", sx * 1.14, 0.60, Z_REAR - 0.001, (0, -1), P["refl"], None, (0.07, 0.045))


def build_ramps():
    g, rp = P["galv"], P["ramp"]
    L, hw = RAMP_LEN, RAMP_HALF
    for sx in (1, -1):
        name = "ramp_l" if sx > 0 else "ramp_r"
        Q(name, [(-hw, 0, -L), (hw, 0, -L), (hw, 0, 0), (-hw, 0, 0)],
          [rp.uv(0, 0), rp.uv(0, 1), rp.uv(1, 1), rp.uv(1, 0)], (0, 1, 0))
        box(name, (-hw, -0.045, -L), (hw, -0.003, 0), g, skip=("y+",), mats={"y-": P["ramp_under"]})
        # Side channels with an inturned lip, and a turned-up toe at the foot
        box(name, (hw - 0.02, -0.06, -L), (hw, 0.03, 0), g)
        box(name, (-hw, -0.06, -L), (-hw + 0.02, 0.03, 0), g)
        box(name, (-hw, -0.06, -L), (hw, -0.003, -L + 0.06), g)
        # Underside bracing: cross bars and two tubes
        for z in np.arange(-0.4, -L + 0.2, -0.4):
            box(name, (-hw, -0.085, z - 0.025), (hw, -0.045, z + 0.025), "dark_steel")
        for dx in (-0.12, 0.12):
            box(name, (dx - 0.02, -0.085, -L + 0.05), (dx + 0.02, -0.045, -0.05), "dark_steel")
        # Hinge knuckles on the ramp side of the pin, and a lifting handle at the toe
        for dx in (-0.36, 0.0, 0.36):
            cyl(name, (dx * 0.9 if dx else 0.0, -0.01, -0.01), 0, 0.028, 0.14, 8, "chrome")
        rod(name, (-0.12, 0.02, -L + 0.02), (-0.12, 0.09, -L + 0.02), 0.01, "steel", n=5)
        rod(name, (-0.12, 0.09, -L + 0.02), (0.12, 0.09, -L + 0.02), 0.01, "steel", n=5)
        rod(name, (0.12, 0.09, -L + 0.02), (0.12, 0.02, -L + 0.02), 0.01, "steel", n=5)
        # A strap hook left on the ramp's rail
        box(name, (-hw + 0.02, 0.0, -0.9), (-hw + 0.05, 0.02, -0.8), "dark_steel")


def build():
    fresh_atlas()
    build_panels()
    build_chassis()
    build_deck()
    build_headboard()
    build_wheels()
    build_axle_and_springs()
    build_mudguards()
    build_drawbar()
    build_jockey()
    build_chain_and_cable()
    build_winch()
    build_tiedowns()
    build_straps()
    build_lamps()
    build_ramps()
    ANCH["wheel_l"] = [WHEEL_X, WHEEL_R, 0]
    ANCH["wheel_r"] = [-WHEEL_X, WHEEL_R, 0]
    ANCH["ramp_l"] = [RAMP_X, TOP, Z_REAR]
    ANCH["ramp_r"] = [-RAMP_X, TOP, Z_REAR]
    ANCH["jockey"] = [0.0, 0.575, 3.5]
    ANCH["ramp_down_deg"] = -20.0
    ANCH["ramp_up_deg"] = 90.0


# ---------------------------------------------------------------- output ----
def used_height():
    a = np.asarray(gf.tex)[..., 3]
    ys = np.nonzero(a.max(axis=1))[0]
    return int(ys.max()) + 2


def export():
    height = used_height()
    img = gf.tex.crop((0, 0, gf.ATLAS, height))
    out = {"scale": 1.0, "texture": "car_trailer", "parts": {}, "anchors": {}}
    kv = gf.ATLAS_H / height
    quads = 0
    for name, qs in parts.items():
        flat = []
        for p, uv, n in qs:
            for vert, t in zip(p, uv):
                flat += [round(float(c), 4) for c in vert] + [round(float(t[0]), 5), round(float(t[1]) * kv, 5)]
            flat += [round(float(c), 3) for c in n]
            quads += 1
        if flat:
            out["parts"][name] = flat
    out["anchors"] = {k: ([round(float(c), 4) for c in v] if isinstance(v, list) else v) for k, v in ANCH.items()}
    os.makedirs(os.path.join(ASSETS, "models/entity"), exist_ok=True)
    with open(os.path.join(ASSETS, "models/entity/car_trailer.json"), "w") as f:
        json.dump(out, f, separators=(",", ":"))
    img.save(os.path.join(ASSETS, "textures/entity/car_trailer.png"), optimize=True)
    return out, img, quads


# ---------------------------------------------------------------- preview ----
def rot_x(deg):
    a = math.radians(deg)
    c, s = math.cos(a), math.sin(a)
    return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])


def instances(mesh, ramp=0.0, hitched=False, spin=0.0, lamps=()):
    a = mesh["anchors"]
    angle = a["ramp_down_deg"] + (a["ramp_up_deg"] - a["ramp_down_deg"]) * ramp
    for name in mesh["parts"]:
        m = np.eye(4)
        if name.startswith("lt_"):
            if name not in lamps:
                continue
        elif name in ("wheel_l", "wheel_r"):
            m[:3, :3] = rot_x(math.degrees(spin))
            m[:3, 3] = a[name]
        elif name in ("ramp_l", "ramp_r"):
            m[:3, :3] = rot_x(angle)
            m[:3, 3] = a[name]
        elif name == "jockey":
            m[:3, :3] = rot_x(90.0 if hitched else 0.0)
            m[:3, 3] = a["jockey"]
        yield name, m


def render(mesh, img, eye, target, ramp=0.0, hitched=False, lamps=(), W=900, H=560, fov=34, bg=(150, 176, 204), alpha_bg=False, extra=None):
    T = np.asarray(img, float) / 255.0
    TH, TW = T.shape[:2]
    r, u, f = gf._look(eye, target)
    color = np.zeros((H, W, 4))
    color[..., :3] = np.array(bg) / 255.0
    color[..., 3] = 0.0 if alpha_bg else 1.0
    depth = np.full((H, W), np.inf)
    scale = (H / 2) / math.tan(math.radians(fov) / 2)
    sun = np.array((0.35, 0.8, 0.45))
    sun /= np.linalg.norm(sun)
    items = list(instances(mesh, ramp, hitched, lamps=lamps))
    for name, m in items:
        data = np.array(mesh["parts"][name]).reshape(-1, 23)
        add = name.startswith("lt_")
        for q in data:
            vs = q[:20].reshape(4, 5)
            pos = (m[:3, :3] @ vs[:, :3].T).T + m[:3, 3]
            nrm = m[:3, :3] @ q[20:23]
            rel = pos - np.array(eye)
            cam = np.stack([rel @ r, rel @ u, rel @ f], 1)
            if (cam[:, 2] < 0.1).any():
                continue
            sx = W / 2 + cam[:, 0] / cam[:, 2] * scale
            sy = H / 2 - cam[:, 1] / cam[:, 2] * scale
            shade = 0.5 + 0.5 * abs(float(nrm @ sun))
            for tri in ((0, 1, 2), (0, 2, 3)):
                x0, x1 = int(max(0, math.floor(sx[list(tri)].min()))), int(min(W - 1, math.ceil(sx[list(tri)].max())))
                y0, y1 = int(max(0, math.floor(sy[list(tri)].min()))), int(min(H - 1, math.ceil(sy[list(tri)].max())))
                if x1 < x0 or y1 < y0:
                    continue
                a, b, c = tri
                den = (sy[b] - sy[c]) * (sx[a] - sx[c]) + (sx[c] - sx[b]) * (sy[a] - sy[c])
                if abs(den) < 1e-9:
                    continue
                gx, gy = np.meshgrid(np.arange(x0, x1 + 1) + 0.5, np.arange(y0, y1 + 1) + 0.5)
                wa = ((sy[b] - sy[c]) * (gx - sx[c]) + (sx[c] - sx[b]) * (gy - sy[c])) / den
                wb = ((sy[c] - sy[a]) * (gx - sx[c]) + (sx[a] - sx[c]) * (gy - sy[c])) / den
                wc = 1 - wa - wb
                inside = (wa >= 0) & (wb >= 0) & (wc >= 0)
                z = wa * cam[a, 2] + wb * cam[b, 2] + wc * cam[c, 2]
                sub_d = depth[y0:y1 + 1, x0:x1 + 1]
                ok = inside & (z < sub_d * (1.002 if add else 1.0))
                if not ok.any():
                    continue
                uu = np.clip(((wa * vs[a, 3] + wb * vs[b, 3] + wc * vs[c, 3]) * TW).astype(int), 0, TW - 1)
                vv = np.clip(((wa * vs[a, 4] + wb * vs[b, 4] + wc * vs[c, 4]) * TH).astype(int), 0, TH - 1)
                texel = T[vv, uu]
                ok &= texel[..., 3] > 0.1
                sub_c = color[y0:y1 + 1, x0:x1 + 1]
                if add:
                    sub_c[ok, :3] = np.minimum(1, sub_c[ok, :3] + texel[ok, :3] * 0.8)
                else:
                    sub_c[ok, :3] = texel[ok, :3] * shade
                    sub_c[ok, 3] = 1.0
                    sub_d[ok] = z[ok]
    return Image.fromarray((np.clip(color, 0, 1) * 255).astype(np.uint8), "RGBA")


def previews(mesh, img):
    os.makedirs(OUT, exist_ok=True)
    mid = (Z_FRONT + Z_REAR) / 2
    views = {
        "rear": ((-5.2, 2.6, -10.5), (0, 0.5, -1.2), dict(ramp=0.0)),
        "front": ((4.3, 2.3, 8.2), (0, 0.55, 0.9), dict(ramp=1.0, hitched=False)),
        "side": ((9.5, 1.3, mid), (0, 0.6, mid + 0.2), dict(ramp=1.0, hitched=True)),
        "top": ((0.01, 11.5, 0.0), (0, 0.6, 0.1), dict(ramp=0.0)),
        "wheel": ((3.3, 1.2, 1.6), (1.3, 0.5, 0.0), dict(ramp=1.0), 28),
        "drawbar": ((1.5, 1.6, 5.4), (0, 0.5, 3.3), dict(ramp=1.0), 26),
        "tail": ((-1.6, 1.0, -4.6), (0.4, 0.65, -3.2), dict(ramp=1.0, lamps=("lt_park", "lt_brake", "lt_left", "lt_right")), 40),
    }
    for name, spec in views.items():
        eye, target, kw = spec[0], spec[1], spec[2]
        fov = spec[3] if len(spec) > 3 else 34
        render(mesh, img, eye, target, fov=fov, **kw).convert("RGB").save(os.path.join(OUT, "trailer_%s.png" % name))


def icon(mesh, img):
    import icon_common
    im = render(mesh, img, (-7.0, 5.0, -10.0), (0, 0.4, -0.6), ramp=0.0, W=800, H=800, fov=34, alpha_bg=True)
    icon_common.finish(im).save(os.path.join(ASSETS, "textures/item/car_trailer.png"))


if __name__ == "__main__":
    build()
    mesh, img, quads = export()
    if "--no-preview" not in sys.argv:
        previews(mesh, img)
    icon(mesh, img)
    print("trailer: %d quads, %d parts, atlas %dx%d" % (quads, len(mesh["parts"]), img.size[0], img.size[1]))
