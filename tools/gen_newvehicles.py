"""
The newest additions to the fleet, kept out of gen_fleet.py so that the two can change side by side:

  bus          Ikarus 260 city/intercity bus
  rally_car    Lancia Delta HF Integrale 16V
  motorbike    Honda CB750 (RC42-era four)

gen_fleet.py calls fleet(namespace) with its own globals; everything it draws with (box, cyl, loft, Panel, ...) is
borrowed from there so that the meshes share the fleet atlas and the exporter.
"""

import contextlib

from PIL import Image


ATLAS2 = "fleet2"
_STATE = {}


def _sync2():
    """The second atlas: its own art below the shelf, the fleet's shelf (materials, glass, lamp glow) copied above it."""
    G = _STATE["G"]
    _STATE["tex2"].paste(G.tex.crop((0, 0, G.ATLAS, G.PACK_Y0)), (0, 0))
    return _STATE["tex2"]


def hp(*a, **k):
    return _STATE["G"].hp(*a, **k)


def on_atlas2(fn):
    """Runs an art function with every high-resolution panel packed into the second atlas, which only these vehicles use."""
    def wrapped(v):
        G = _STATE["G"]
        saved, packed, orig_hp = [list(r) for r in G._FREE], G._PACKED[0], G.hp

        def hp2(*a, **k):
            p = orig_hp(*a, **k)
            commit = p.commit
            p.commit = lambda target=None: commit(_STATE["tex2"] if target is None else target)
            return p

        G._FREE[:] = _STATE["free"]
        G.hp = hp2
        try:
            fn(v)
        finally:
            _STATE["free"] = [list(r) for r in G._FREE]
            G._FREE[:] = saved
            G.hp, G._PACKED[0] = orig_hp, packed
    return wrapped


def _borrow(G):
    _STATE.update(G=G, tex2=Image.new("RGBA", (G.ATLAS, G.ATLAS_H), (0, 0, 0, 0)), free=[[2, G.PACK_Y0, G.ATLAS - 4, G.ATLAS_H - 2 - G.PACK_Y0]])
    G.ATLASES[ATLAS2] = _sync2
    globals().update({k: v for k, v in vars(G).items() if not k.startswith("__") and k not in globals()})


# ------------------------------------------------------------------- bus ----
BA = {}                   # the bus's art
VIEWS_BUS = {
    "nose": ((3.2, 1.3, 9.0), (0.2, 1.1, 6.6), 32, 0.0),
    "nose_low": ((1.4, 0.7, 8.4), (0.0, 0.8, 6.6), 32, 0.0),
    "screen": ((0.5, 2.1, 4.0), (0.0, 1.5, 6.7), 62, 0.0),
    "rear34": ((-4.5, 2.2, -10.0), (0, 1.3, -6.0), 32, 0.0),
    "tail": ((-1.4, 1.4, -9.0), (0, 1.1, -6.6), 32, 0.0),
    "top": ((0.01, 14.0, 0.0), (0, 1.0, 0.0), 34, 0.0),
    "door": ((5.0, 1.5, 5.2), (1.5, 1.3, 4.1), 40, 0.0),
    "door_r": ((-5.0, 1.5, 5.6), (-1.5, 1.4, 4.1), 40, 0.0),
    "mid_r": ((-5.5, 1.6, 1.8), (-1.3, 1.4, 0.5), 40, 0.0),
    "side_r": ((-9.0, 1.5, 0.0), (0.0, 1.4, 0.0), 40, 0.0),
    "wheel_f": ((4.4, 0.5, 3.3), (1.45, 0.5, 3.3), 26, 0.0),
    "wheel_r": ((4.4, 0.5, -3.3), (1.45, 0.5, -3.3), 26, 0.0),
    "side_mid": ((6.0, 1.6, 0.5), (1.3, 1.4, 0.5), 40, 0.0),
    "cab": ((0.9, 1.9, 3.0), (0.0, 1.35, 5.2), 70, 0.0),
    "cab_l": ((-0.3, 1.9, 3.6), (1.0, 1.3, 5.0), 70, 0.0),
    "saloon": ((0.0, 2.0, 3.4), (0.0, 1.3, -3.0), 62, 0.0),
    "saloon_r": ((0.0, 1.9, -1.5), (0.0, 1.2, 2.8), 62, 0.0),
    "saloon_seats": ((-0.2, 2.2, 0.5), (0.9, 1.0, -1.5), 62, 0.0),
    "rear_deck": ((0.0, 1.4, -2.4), (0.0, 1.0, -5.3), 70, 0.0),
}


def bus_seats():
    """The driver, then 39 passengers: ten rows of two-plus-two, all facing forward."""
    seats = [(0.60, 1.20, 4.10)]
    for row in range(10):
        z = 2.95 - 0.84 * row
        for x in (1.00, 0.60, -0.60, -1.00):
            seats.append((x, 1.20, z))
    return seats[:40]


def bus_hp(w, h, base, k=3, seed=0, noise=5):
    p = hp(w, h, base + (255,), k)
    _noise(p, base, noise, seed)
    return p


@on_atlas2
def art_bus(v):
    A = BA
    for name, col in (("bus_seat", (178, 84, 34, 255)), ("bus_seat_dark", (120, 54, 24, 255)), ("bus_floor", (58, 54, 48, 255)),
                      ("bus_pole", (230, 190, 38, 255)), ("bus_ceiling", (214, 214, 206, 255)), ("bus_stripe", (240, 240, 236, 255)),
                      ("bus_wall", (188, 182, 164, 255)), ("bus_rail", (196, 198, 202, 255)), ("bus_grey", (74, 76, 80, 255))):
        swatch(name, col)
    tyre = "IKARUS 260 · MICHELIN XZA · 295/80 R 22.5"
    A["wheel"] = v["wheel"] = wheel_art_fleet("heavy", tyre, (204, 206, 208), 10, brand="IKARUS", rim=0.66, k=3)
    A["wheel_rear"] = v["wheel_rear"] = wheel_art_fleet("heavy", tyre, (190, 192, 194), 10, brand="IKARUS", rim=0.66, k=3)
    v["tread"], v["brake_tex"] = tread_art(), well_art()
    # Front intake, 100 x 34 cm: slatted, with the badge on a red field
    g = hp(100, 34, (18, 18, 20, 255), 4)
    for y in np.arange(3.0, 32, 3.2):
        g.d.rectangle([3, y, 96, y + 1.5], fill=(50, 52, 56, 255))
        g.d.line([3, y, 96, y], fill=(86, 88, 92, 255), width=0.4)
    g.d.rectangle([0, 0, 99, 33], outline=(176, 180, 186, 255), width=1.2)
    g.d.rectangle([40, 11, 59, 22], fill=(190, 26, 30, 255), outline=CHR, width=0.6)
    ptext(g, 49.5, 16.5, "IKARUS", 3.4, (240, 240, 236, 255))
    g.post = ca.relief
    A["grille"] = g.commit()
    A["head"] = lamp_front_art(32, 15, "head")
    A["ind_f"] = lens_art(14, 15, (236, 148, 34, 255), "facet")
    A["park"] = lens_art(32, 6, (232, 232, 226, 255), "facet")
    A["ind_s"] = lens_art(14, 7, (236, 148, 34, 255), "facet")
    A["marker"] = lens_art(8, 4, (236, 148, 34, 255), "rib")
    A["tail_red"] = lens_art(16, 30, (192, 28, 26, 255), "rib")
    A["tail_amber"] = lens_art(16, 14, (236, 148, 34, 255), "rib")
    A["tail_rev"] = lens_art(14, 14, (232, 232, 226, 255), "rib")
    A["plate"] = plate_art("BC 26-04", w=52, h=11, band=(24, 58, 150, 255))
    A["name"] = txt_panel("IKARUS", 66, 12, 9.0, (236, 236, 232, 255), 6)
    A["model"] = txt_panel("260", 30, 12, 9.0, (236, 236, 232, 255), 6)
    # The route sign: an amber dot-matrix board, 124 x 22 cm, with the number and the destination
    d = hp(124, 22, (12, 12, 10, 255), 4)
    d.d.rectangle([0, 0, 123, 21], outline=(60, 62, 66, 255), width=1.0)
    ptext(d, 14, 11, "260", 15.0, (255, 176, 28, 255))
    ptext(d, 74, 11, "CENTRUM", 13.0, (255, 176, 28, 255))
    for x in np.arange(2, 122, 1.2):
        for y in np.arange(2, 20, 1.2):
            d.d.line([x, y, x + 0.05, y], fill=(10, 10, 8, 255), width=0.35)
    A["dest"] = d.commit()
    s = hp(60, 14, (12, 12, 10, 255), 4)
    ptext(s, 8, 7, "260", 10.0, (255, 176, 28, 255))
    ptext(s, 36, 7, "CENTRUM", 7.0, (255, 176, 28, 255))
    A["dest_side"] = s.commit()
    r = hp(30, 14, (12, 12, 10, 255), 4)
    ptext(r, 15, 7, "260", 11.0, (255, 176, 28, 255))
    A["dest_rear"] = r.commit()
    # Louvres for the engine lid and the side flaps
    A["louvre"] = strip_art(90, 40, (16, 16, 18, 255), (70, 72, 76, 255), 3.0, (44, 46, 50, 255), k=3, across=True)
    A["louvre_side"] = strip_art(60, 30, (16, 16, 18, 255), (70, 72, 76, 255), 2.4, (44, 46, 50, 255), k=3, across=True)
    A["rub"] = strip_art(120, 6, (22, 22, 24, 255), (10, 10, 11, 255), 1.6, (70, 72, 76, 255))
    A["apron"] = strip_art(120, 14, (14, 14, 16, 255), (50, 52, 56, 255), 2.4, (34, 34, 38, 255), across=True)
    # Passenger saloon: ribbed rubber floor, panelled ceiling with its light strips, vinyl and moquette for the seats
    f = bus_hp(64, 60, (58, 54, 48), 3, 91)
    for x in np.arange(1.5, 64, 2.4):
        f.d.line([x, 0, x, 59], fill=(36, 33, 30, 255), width=0.7)
    A["floor"] = f.commit()
    c = bus_hp(60, 40, (214, 214, 206), 3, 92, 3)
    c.d.rectangle([0, 0, 59, 39], outline=(176, 176, 168, 255), width=0.6)
    c.d.rectangle([6, 17, 54, 22], fill=(250, 250, 244, 255), outline=(150, 150, 144, 255), width=0.4)
    for x in (2.5, 57.5):
        c.d.line([x, 0, x, 39], fill=(160, 160, 154, 255), width=0.5)
    A["ceiling"] = c.commit()
    sp = bus_hp(48, 48, (178, 84, 34), 4, 93, 7)
    for x in np.arange(2.0, 48, 3.0):
        sp.d.line([x, 1, x, 47], fill=(150, 66, 24, 255), width=0.5)
    A["seat_top"] = sp.commit()
    sb = bus_hp(48, 64, (178, 84, 34), 4, 94, 7)
    for y in np.arange(4.0, 64, 5.0):
        sb.d.line([2, y, 46, y], fill=(146, 64, 22, 255), width=0.5)
    sb.d.rectangle([0, 0, 47, 63], outline=(110, 48, 18, 255), width=1.2)
    A["seat_back"] = sb.commit()
    w = bus_hp(60, 40, (188, 182, 164), 3, 95, 4)
    w.d.line([0, 20, 59, 20], fill=(150, 144, 128, 255), width=0.6)
    A["wall"] = w.commit()
    # The cab
    cabin_art(A, dict(brand="IKARUS", dash=(66, 66, 62), card=(170, 162, 142), cloth=(178, 84, 34), cloth2=(140, 64, 26), carpet=(44, 42, 38),
                      head=(214, 214, 206), kmh=["0", "", "40", "", "80", "", "120"], rpm=["0", "5", "10", "15", "20", "25", "30"], red=5,
                      rpm_unit="x100 r/min", vents="round", radio="", heater="sliders", seat="vinyl", doors=(90, 90), switches=("LIGHTS", "DOORS", "FLASH"), seed=96))
    v["_A"] = A


def seat_bus(i, x, c, z, floor):
    """A passenger seat: a moulded cushion and back in orange vinyl, the grab handle on the back, a pedestal on the window side and a leg on the aisle side."""
    A = BA
    hw = 0.205
    window = abs(x) > 0.8
    box("body", (x - hw, c - 0.075, z - 0.21), (x + hw, c, z + 0.21), "bus_seat", mats={"y+": A["seat_top"]}, skip=("y-",))
    box("body", (x - hw, c - 0.075, z + 0.21), (x + hw, c - 0.005, z + 0.235), "bus_seat_dark")
    slab("body", (x, c, z - 0.19), (x, c + 0.60, z - 0.30), hw, 0.07, "bus_seat", front=A["seat_back"])
    box("body", (x - hw + 0.01, c + 0.58, z - 0.33), (x + hw - 0.01, c + 0.68, z - 0.27), "bus_seat_dark")
    aisle = -1 if x > 0 else 1
    xa = x + aisle * (hw - 0.03)
    rod("body", (xa, c + 0.58, z - 0.30), (xa, c + 0.76, z - 0.33), 0.012, "bus_rail", 6)
    rod("body", (xa, c + 0.76, z - 0.33), (xa, c + 0.76, z - 0.42), 0.012, "bus_rail", 6)
    if window:
        box("body", (x - hw, floor, z - 0.19), (x + hw, c - 0.075, z + 0.17), "dark_steel", skip=("y-",))
    else:
        rod("body", (xa, floor, z), (xa, c - 0.075, z), 0.018, "bus_rail", 6)
        box("body", (x - hw, c - 0.16, z - 0.19), (x + hw, c - 0.075, z + 0.17), "black", skip=("y+",))


def interior_bus(v, B):
    """The cab as the cars have it, then the saloon: ribbed floor over the wheel boxes, panelled walls and ceiling, seats, poles and rails, the door wells."""
    A = BA
    W, floor = v["W"], v["floor"]
    C = cabin_fleet(v, B, A, dict(vinyl="vinyl_brown", wall=False, seat_hw=0.25, column="floor", gaiter_ring="black",
                                  spokes=((0, 0.018, 0.034), (180, 0.018, 0.034)), hub=(0.085, 0.07)))
    z_cowl, z_header, z_rh, z_base = [p[0] for p in v["roof"]]
    belt_y = C.belt_y
    iw = lambda z, y: B.skin(z, y) - 0.04
    zf, zb = 3.62, -5.20
    zq = sorted({zf, zb} | {z for z in B.zs if zb < z < zf} | {round(zf - 0.5 * k, 3) for k in range(1, 18)}, reverse=True)
    # Floor in lengths, each with the ribbed rubber stretched over it
    for za, zc in zip(zq, zq[1:]):
        ua, ub = (zf - za) / (zf - zb) * 8 % 1.0, (zf - zc) / (zf - zb) * 8 % 1.0
        if ub < ua:
            ub = 1.0
        Q("body", [V(-iw(za, floor), floor, za), V(iw(za, floor), floor, za), V(iw(zc, floor), floor, zc), V(-iw(zc, floor), floor, zc)],
          [A["floor"].uv(0, 1 - ua), A["floor"].uv(1, 1 - ua), A["floor"].uv(1, 1 - ub), A["floor"].uv(0, 1 - ub)], (0, 1, 0))
    # Walls under the windows and the ceiling, in lengths
    ycl = 2.78
    for za, zc in zip(zq, zq[1:]):
        for sd in (1, -1):
            xa, xc = sd * iw(za, floor + 0.5), sd * iw(zc, floor + 0.5)
            Q("body", [V(xa, floor, za), V(xc, floor, zc), V(xc, 1.04, zc), V(xa, 1.04, za)], MAT["bus_wall"], (-sd, 0, 0))
            Q("body", [V(xa, 1.04, za), V(xc, 1.04, zc), V(xc, 1.07, zc), V(xa, 1.07, za)], MAT["bus_grey"], (0, 1, 0))
        ua = (za - zb) % 1.0
        Q("body", [V(-iw(za, ycl), ycl, za), V(iw(za, ycl), ycl, za), V(iw(zc, ycl), ycl, zc), V(-iw(zc, ycl), ycl, zc)],
          [A["ceiling"].uv(0, 0), A["ceiling"].uv(1, 0), A["ceiling"].uv(1, 1), A["ceiling"].uv(0, 1)], (0, -1, 0))
    for zc in (-5.2, 3.6):
        Q("body", [V(-iw(zc, 1.5), floor, zc), V(iw(zc, 1.5), floor, zc), V(iw(zc, 1.5), ycl, zc), V(-iw(zc, 1.5), ycl, zc)], MAT["bus_grey"], (0, 0, 1 if zc < 0 else -1))
    # Wheel boxes over the rear wheels and step wells at the doors
    zr = v["axles"][1]
    for sd in (1, -1):
        box("body", (min(sd * 0.72, sd * iw(zr, floor + 0.2)), floor, zr - 0.66), (max(sd * 0.72, sd * iw(zr, floor + 0.2)), floor + 0.22, zr + 0.66), "bus_floor", mats={"y+": A["floor"]}, skip=("y-",))
    d0, d1 = v["doors"]
    for k, (za, zc) in enumerate(((d0, d1),)):
        for i, h in enumerate((0.28, 0.58)):
            box("body", (-iw(za, floor), floor - 0.62 + h - 0.08, zc + 0.12 * (1 - i)), (-0.48, floor - 0.62 + h, za - 0.12 * i), "dark_steel", skip=("y-",))
    # Seats, poles, rails, handles
    for i, (x, c, z) in enumerate(v["seats"][1:], 1):
        seat_bus(i, x, c, z, floor)
    for z in (2.5, 0.8, -0.9, -2.6, -4.3):
        for sx in (1, -1):
            rod("body", (sx * 0.34, floor, z), (sx * 0.34, 2.74, z), 0.022, "bus_pole", 8)
    for sx in (1, -1):
        rod("body", (sx * 0.34, 2.60, 3.4), (sx * 0.34, 2.60, -5.0), 0.020, "bus_pole", 8)
        rod("body", (sx * 0.72, 2.50, 3.2), (sx * 0.72, 2.50, -5.0), 0.014, "bus_rail", 6)
        for z in np.arange(2.9, -5.0, -0.84):
            rod("body", (sx * 0.72, 2.50, z), (sx * 0.72, 2.30, z), 0.006, "black", 4)
            box("body", (sx * 0.72 - 0.035, 2.20, z - 0.012), (sx * 0.72 + 0.035, 2.30, z + 0.012), "black")
    # Stop buttons and validators on the poles, the driver's bulkhead with its glass
    for z in (2.5, -0.9, -4.3):
        box("body", (-0.34 - 0.03, 1.55, z - 0.03), (-0.34 + 0.03, 1.65, z + 0.03), "black")
    box("body", (-1.18, floor, 3.55), (-0.82, 2.0, 3.62), "bus_grey")
    return C


def mirrors_bus(v, B):
    """Big rectangular mirrors on twin arms, each with the convex mirror under it."""
    z = v["roof"][0][0] - 0.12
    for sx, name in ((1, "mirror_l"), (-1, "mirror_r")):
        xs = sx * (v["W"] - 0.01)
        xo = sx * (v["W"] + 0.24)
        for y0, y1 in ((1.62, 1.50), (2.00, 1.92)):
            rod(name, (xs, y0, z + 0.10), (xo, y1 + 0.04, z + 0.18), 0.014, "black", 5)
        x0, x1 = sorted((xo - sx * 0.04, xo + sx * 0.12))
        box(name, (x0, 1.36, z + 0.10), (x1, 2.06, z + 0.26), "black", skip=("z-",))
        xa, xb = (x1 - 0.015, x0 + 0.015) if sx > 0 else (x0 + 0.015, x1 - 0.015)
        Q(name + "_glass", [V(xa, 1.78, z + 0.098), V(xb, 1.78, z + 0.098), V(xb, 2.03, z + 0.098), V(xa, 2.03, z + 0.098)],
          [P_MIRROR.uv(0, 0), P_MIRROR.uv(1, 0), P_MIRROR.uv(1, 1), P_MIRROR.uv(0, 1)], (0, 0, -1))
        Q(name + "_glass", [V(xa, 1.40, z + 0.098), V(xb, 1.40, z + 0.098), V(xb, 1.74, z + 0.098), V(xa, 1.74, z + 0.098)],
          [P_MIRROR.uv(0, 0), P_MIRROR.uv(1, 0), P_MIRROR.uv(1, 1), P_MIRROR.uv(0, 1)], (0, 0, -1))


def brake_bus():
    drum_brake(0.50)


def front_bus(v, B):
    A = BA
    W, zn = v["W"], B.z_nose
    f = zn + 0.006
    z_cowl, z_header = v["roof"][0][0], v["roof"][1][0]
    box("body", (-0.55, 0.42, zn - 0.02), (0.55, 0.92, zn + 0.022), "chrome", skip=("z-",), mats={"z+": A["grille"]})
    lamp("head", 0.60, 1.00, 0.62, 0.78, f, A["head"])
    lamp("park", 0.60, 1.00, 0.81, 0.87, f, A["park"])
    lamp("ind", 1.02, 1.18, 0.62, 0.78, f, A["ind_f"])
    for sx in (1, -1):
        xa, xb = sorted((sx * 0.585, sx * 1.02))
        box("body", (xa, 0.78, zn - 0.01), (xb, 0.90, zn + 0.014), "black")
        box("body", (xa, 0.60, zn - 0.01), (xb, 0.62, zn + 0.014), "black")
    side_lamp("ind", lambda z, y: B.skin(z, y) + 0.004, zn - 0.005, zn - 0.18, 0.64, 0.78, A["ind_s"])
    beams(0.80, 0.70, f + 0.05)
    zquad("body", -0.34, 0.34, 0.99, 1.13, f, A["name"], 1)
    zquad("body", -0.62, 0.62, 2.50, 2.76, z_header - 0.03, A["dest"], 1)
    # Bumper with the plate, the tow hooks and the step plate; the black apron under the nose
    w = B.width(zn) + 0.02
    fb = bumper("bumper_front", zn, w, 0.26, 0.46, 1, "plastic", depth=0.12, wrap=0.45)
    zquad("bumper_front", -0.28, 0.28, 0.30, 0.42, fb + 0.004, A["plate"], 1)
    zquad("bumper_front", -w + 0.03, w - 0.03, 0.435, 0.455, fb + 0.002, A["rub"], 1)
    box("bumper_front", (-w + 0.05, 0.14, zn - 0.04), (w - 0.05, 0.26, zn + 0.06), "black", mats={"z+": A["apron"]})
    for sx in (1, -1):
        rod("bumper_front", (sx * 0.55, 0.32, zn + 0.05), (sx * 0.55, 0.32, zn + 0.12), 0.03, "bus_pole", 6)
    # The windscreen's centre pillar, its sun visor, the washer jets under it
    zs = lambda y: z_cowl - (z_cowl - z_header) * (y - v["roof"][0][1]) / (v["roof"][1][1] - v["roof"][0][1]) + 0.004
    for x0, x1 in ((-0.04, 0.04),):
        Q("body", [V(x0, v["roof"][0][1], zs(v["roof"][0][1])), V(x1, v["roof"][0][1], zs(v["roof"][0][1])), V(x1, 2.84, zs(2.84)), V(x0, 2.84, zs(2.84))], MAT["black"], (0, 0, 1))
    box("body", (-W + 0.08, 2.84, z_header - 0.02), (W - 0.08, 2.92, z_header + 0.20), "paint", skip=("y-",))
    for sx in (1, -1):
        box("body", (sx * 0.5 - 0.02, v["roof"][0][1] - 0.02, z_cowl - 0.005), (sx * 0.5 + 0.02, v["roof"][0][1] + 0.01, z_cowl + 0.03), "black")


def folding_door(B, za, zc, part):
    """A two-leaf folding door on the right flank: each leaf is two hinged panels with a glazed top over a painted bottom,
    in rubber edges, a seal down the middle and a tread under it."""
    gp = "glass" if part == "body" else part + "_glass"
    X = lambda z, y, p: -(B.skin(z, y) + p)
    y_sill, y_mid, y_top = 0.47, 1.05, 2.60
    zf, zr = max(za, zc), min(za, zc)

    def face(prt, z0, z1, y0, y1, p, mat, painted=False):
        z0, z1 = max(z0, z1), min(z0, z1)
        pts = [V(X(z0, y0, p), y0, z0), V(X(z1, y0, p), y0, z1), V(X(z1, y1, p), y1, z1), V(X(z0, y1, p), y1, z0)]
        if painted:
            paint(prt, pts, (-1, 0, 0), lining=None)
        else:
            Q(prt, pts, MAT[mat], (-1, 0, 0))

    def slab(z0, z1, y0, y1, p0, p1, mat="black"):
        z0, z1 = max(z0, z1), min(z0, z1)
        face(part, z0, z1, y0, y1, p1, mat)
        for y, n in ((y1, 1), (y0, -1)):
            Q(part, [V(X(z0, y, p0), y, z0), V(X(z1, y, p0), y, z1), V(X(z1, y, p1), y, z1), V(X(z0, y, p1), y, z0)][::n], MAT[mat], (0, n, 0))
        for z, n in ((z0, 1), (z1, -1)):
            Q(part, [V(X(z, y0, p0), y0, z), V(X(z, y1, p0), y1, z), V(X(z, y1, p1), y1, z), V(X(z, y0, p1), y0, z)][::n], MAT[mat], (0, 0, n))

    L = zf - zr
    zm = (zf + zr) / 2
    slab(zf + 0.02, zr - 0.02, y_sill - 0.03, y_sill + 0.02, 0.0, 0.035, "dark_steel")
    slab(zf + 0.02, zr - 0.02, y_top, y_top + 0.06, 0.0, 0.028, "rubber")
    slab(zm + 0.014, zm - 0.014, y_sill + 0.02, y_top, 0.0, 0.040, "rubber")
    for z in (zf + 0.015, zr - 0.015):
        slab(z + 0.025, z - 0.025, y_sill + 0.02, y_top, 0.0, 0.030, "rubber")
    # Four panels across; the hinges between pairs are rubber-edged too
    edges = [zf, zf - L / 4, zm, zm - L / 4, zr]
    for a, b in zip(edges, edges[1:]):
        face(gp, a - 0.030, b + 0.030, y_mid + 0.06, y_top - 0.05, 0.020, "glass")
        face(part, a - 0.018, b + 0.018, y_sill + 0.05, y_mid, 0.016, "", painted=True)
        face(part, a - 0.018, b + 0.018, y_mid - 0.045, y_mid + 0.03, 0.020, "black")
    for a in (zf - L / 4, zr + L / 4):
        slab(a + 0.012, a - 0.012, y_sill + 0.02, y_top, 0.0, 0.034, "rubber")


def flanks_bus(v, B):
    A = BA
    zn, zt = B.z_nose, B.z_tail
    W = v["W"]
    d0, d1 = v["doors"]
    # Window posts and the line of the sliding panes
    posts = [3.55, 2.50, 1.45, -1.00, -2.05, -3.10, -5.00]
    for z in posts:
        glass_strip(B, z + 0.035, z - 0.035, 0.0, 1.0, "black")
    # Passenger doors, right-hand side only: the front one is the car-door part and swings, the middle one is fixed
    folding_door(B, d0 - 0.03, d1 + 0.03, "door_r")
    folding_door(B, 0.95, 0.05, "body")
    glass_strip(B, 3.55, 0.95, 0.60, 0.635, "black")
    glass_strip(B, 0.05, -5.2, 0.60, 0.635, "black")
    glass_strip(B, d0 + 0.0, d1, 0.60, 0.635, "black")
    glass_strip(B, d0 - 0.005, d0 - 0.06, 0.0, 1.0, "black")
    glass_strip(B, d1 + 0.04, d1 - 0.03, 0.0, 1.0, "black")
    # Trim: the white stripe under the windows, the rubbing strip, the black skirt, arch lips, mud flaps
    side_strip(B, 0.80, 0.90, zn - 0.3, zt + 0.3, "bus_stripe", proud=0.008)
    side_strip(B, 0.46, 0.52, zn - 0.2, zt + 0.2, "black", proud=0.010)
    side_strip(B, 0.30, 0.40, zn - 0.2, zt + 0.2, "black", proud=0.006)
    for a in B.arches:
        arch_lip(B, a, "black", 0.05, 0.012)
    for a in v["axles"]:
        mud_flap(B, a, w=0.30, drop=0.14)
    # Names, the engine's louvres, the flaps: fuel on the left, battery on the right
    for sx in (1, -1):
        side_decal(B, "body", 2.05 if sx < 0 else 1.6, 1.05 if sx < 0 else 0.4, 0.60, 0.76, A["name"], sx)
        side_decal(B, "body", -1.25, -1.85, 0.60, 0.76, A["model"], sx)
        side_decal(B, "body", -3.7, -4.9, 0.56, 1.00, A["louvre_side"], sx)
    for sx, z0 in ((1, -1.5), (-1, -0.7)):
        side_decal(B, "body", z0, z0 - 0.45, 0.62, 0.92, A["louvre_side"], sx, proud=0.007)
    side_lamp("ind", lambda z, y: B.skin(z, y) + 0.004, zt + 0.005, zt + 0.18, 0.64, 0.78, A["ind_s"])
    # The route sign beside the front door and the number at the rear
    side_decal(B, "body", 3.45, 2.35, 2.45, 2.65, A["dest_side"], -1, proud=0.006)
    side_decal(B, "body", 3.45, 2.35, 2.45, 2.65, A["dest_side"], 1, proud=0.006)


def roof_bus(v, B):
    A = BA
    z_cowl, z_header, z_rh, z_base = [p[0] for p in v["roof"]]
    zr_ = sorted({z_header, z_rh} | {z for z in B.zs if z_rh < z < z_header}, reverse=True)
    for za, zb in zip(zr_, zr_[1:]):
        for sx in (1, -1):
            ra_, rb_ = B.ring(za)[3], B.ring(zb)[3]
            Q("body", [V(sx * (ra_[0] + 0.006), ra_[1] - 0.03, za), V(sx * (rb_[0] + 0.006), rb_[1] - 0.03, zb),
                       V(sx * (rb_[0] + 0.006), rb_[1] + 0.002, zb), V(sx * (ra_[0] + 0.006), ra_[1] + 0.002, za)], MAT["black"], (sx, 1, 0))
    # Two sliding roof hatches in their frames, the heater pod over the rear, the aerial
    for z in (3.0, -0.5):
        box("body", (-0.44, 2.86, z - 0.04), (0.44, 2.905, z + 0.78), "black")
        box("body", (-0.38, 2.905, z), (0.38, 2.92, z + 0.70), "bus_ceiling")
    box("body", (-0.55, 2.88, -3.9), (0.55, 2.93, -2.7), "paint")
    for k in range(5):
        box("body", (-0.45, 2.93, -3.8 + 0.2 * k), (0.45, 2.935, -3.7 + 0.2 * k), "black")
    cyl("body", (0.9, 2.905, 1.8), 1, 0.05, 0.03, 8, "black")
    rod("body", (0.9, 2.92, 1.8), (0.9, 3.30, 1.62), 0.006, "steel", 4)


def rear_bus(v, B):
    A = BA
    W, zt = v["W"], B.z_tail
    r = zt - 0.006
    # Engine lid over the lower window, the louvres in it, the lamp columns in the corners, the rear sign in the glass
    box("hatch", (-W + 0.12, 1.05, zt), (W - 0.12, 2.10, zt + 0.21), "paint", skip=("z+",))
    zquad("hatch", -0.80, 0.80, 1.20, 1.90, r, A["louvre"], -1)
    zquad("body", -0.30, 0.30, 2.30, 2.50, r + 0.0, A["dest_rear"], -1)
    for sx in (1, -1):
        xa, xb = sorted((sx * 0.92, sx * 1.20))
        box("body", (xa, 0.56, zt - 0.03), (xb, 1.20, zt + 0.02), "black")
    lamp("ind", 0.96, 1.16, 1.02, 1.16, r - 0.03, A["tail_amber"], -1)
    lamp("brake", 0.96, 1.16, 0.64, 1.00, r - 0.03, A["tail_red"], -1)
    lamp("rev", 0.72, 0.88, 0.62, 0.78, r - 0.01, A["tail_rev"], -1)
    w = B.width(zt) + 0.02
    rb = bumper("bumper_rear", zt, w, 0.26, 0.50, -1, "plastic", depth=0.12, wrap=0.45)
    zquad("bumper_rear", -0.28, 0.28, 0.32, 0.44, rb - 0.004, A["plate"], -1)
    zquad("bumper_rear", -w + 0.03, w - 0.03, 0.46, 0.48, rb - 0.002, A["rub"], -1)
    box("bumper_rear", (-w + 0.05, 0.14, zt - 0.06), (w - 0.05, 0.26, zt + 0.05), "black")
    for sx in (1, -1):
        rod("bumper_rear", (sx * 0.55, 0.34, zt - 0.05), (sx * 0.55, 0.34, zt - 0.12), 0.03, "bus_pole", 6)
    exhaust_pipe(v, zt + 0.05, x=-0.90, y=0.50, r=0.06)


def under_bus(v, B):
    za, zb = v["axles"]
    zt = B.z_tail
    # The chassis rails, the engine and gearbox at the back, the axles with their air bellows and dampers, the tank and the battery box
    for sx in (1, -1):
        box("body", (sx * 0.46 - 0.05, 0.50, -5.2), (sx * 0.46 + 0.05, 0.64, 5.0), "black", skip=("y+",))
        for z in (za, zb):
            cyl("body", (sx * 0.60, 0.56, z - 0.30), 1, 0.12, 0.22, 10, "rubber")
            damper((sx * 0.74, 0.30, z + 0.20), (sx * 0.68, 0.62, z + 0.28))
    box("body", (-0.60, 0.40, zb - 0.45), (0.60, 0.70, zb - 0.05), "dark_steel", skip=("y+",))
    box("body", (-0.50, 0.46, -5.25), (0.50, 0.92, -3.3), "dark_steel", skip=("y+",))
    cyl("body", (0.0, 0.62, -3.0), 2, 0.07, 1.6, 8, "dark_steel", caps=False)
    box("body", (-0.45, 0.30, za - 0.15), (0.45, 0.40, za + 0.15), "dark_steel", skip=("y+",))
    rod("body", (-0.72, 0.36, za + 0.2), (0.72, 0.36, za + 0.2), 0.02, "dark_steel", 5)
    cyl("body", (-0.30, 0.45, 1.2), 2, 0.12, 0.7, 10, "bus_grey")
    box("body", (-0.8, 0.50, zt + 0.9), (0.8, 0.75, zt + 2.3), "dark_steel")
    box("body", (0.5, 0.40, 0.9), (1.0, 0.80, 2.0), "steel")
    silencer((-0.90, 0.40, zt + 0.9), 0.12, 0.8)


def details_bus(v, B):
    """Ikarus 260: the intake and lamps, window posts and door frames, the engine lid, roof hatches, and everything under the floor."""
    front_bus(v, B)
    flanks_bus(v, B)
    roof_bus(v, B)
    rear_bus(v, B)
    under_bus(v, B)


def big_wipers(v):
    """Pantograph wipers of the bus's size in place of the car's."""
    parts["wiper"] = []
    L = 0.95
    box("wiper", (-0.010, 0, 0.004), (0.010, L * 0.55, 0.016), "black")
    box("wiper", (-0.016, L * 0.18, 0.0), (0.016, L, 0.014), "black")
    ANCH["wiper_blade"] = (L * 0.18, L, 0.0)


def build_bus(v):
    B = loft(v)
    v.get("interior_fn", interior)(v, B)
    screen_and_wipers(v, B)
    big_wipers(v)
    mirrors_bus(v, B)
    wheels(v)
    details_bus(v, B)
    return B


def bus_entry():
    return dict(
        id="bus", build=build_bus, art=art_bus, atlas=ATLAS2, interior_fn=interior_bus, brake_fn=brake_bus, views=VIEWS_BUS,
        name="Ikarus 260", name_ru="Ikarus 260",
        tip="10.6 l Rába-MAN diesel · 192 PS · 11 m bus, 40 seats", tip_ru="10,6 л Rába-MAN дизель · 192 л.с. · автобус 11 м, 40 мест",
        W=1.25, sill=0.40, R=0.50, tw=0.28, track=0.93, track_rear=0.93, axles=[2.75, -2.75], twin=True, bonnet=False, crease=0.95,
        belt=[(5.45, 1.28), (5.35, 1.28), (5.05, 1.05), (-5.45, 1.05), (-5.55, 1.05)], nose_lift=0.0, tail_lift=0.0, taper=0.04, taper_len=0.14, arch_gap=0.08, round=0.06, bow=0.04, bow_len=0.5,
        roof=[(5.35, 1.28), (5.30, 2.85), (-5.30, 2.90), (-5.40, 1.20)], tumble=0.02, crown=0.02, hatch_cap=True,
        doors=(4.55, 3.65), seams=(), frame=0.9, tail=-5.55, steer_tilt=18.0, wheel_rim=0.24, wheel_spokes=2, handle_mat="black",
        seats=bus_seats(), floor=0.9, mirror_h=0.32, mirror_w=0.16, mirror_arm=0.14, mirror_up=0.25, lever_len=0.40, tunnel=0.25,
        dish=0.10, polar_wall=True, kmh_max=120, rpm_max=3000,
        spec=dict(mass=10300, idle=600, redline=2300, curve=[[0, 350], [600, 500], [1000, 650], [1400, 706], [1800, 640], [2100, 520], [2300, 150]],
                  ratios=[7.0, 4.05, 2.35, 1.40, 1.0], reverse=6.5, final_drive=4.8, tire=0.50, cd_a=6.5, turn=10.0,
                  drive="rear", share=0.62, tank=250, color=0xC8281E, trunk=6, litres=10.6, diesel=True, tough=3.0, box=(2.9, 3.4),
                  cuts=[5.0, -4.2, 1.9, 3.05], extra=dict(passenger_doors=True)))


RECIPES = {
    "motorbike": ([" I ", "BPB", "RCR"], {"I": "iron_ingot", "B": "iron_block", "P": "piston", "R": "redstone_block", "C": "chain"}),
    "rally_car": (["IGI", "BPB", "DRD"], {"I": "iron_ingot", "G": "glass_pane", "B": "iron_block", "P": "piston", "D": "gold_ingot", "R": "redstone_block"}),
    "bus": (["GGG", "BPB", "BRB"], {"G": "glass", "B": "iron_block", "P": "piston", "R": "redstone_block"}),
}


def fleet(G):
    _borrow(G)
    return [bus_entry(), delta_entry(), bike_entry()]


VIEWS_DELTA = {
    "nose": ((1.9, 0.85, 3.7), (0.15, 0.55, 2.0), 30, 1.0),
    "nose_low": ((0.9, 0.5, 3.4), (0.0, 0.45, 2.1), 30, 0.0),
    "rear34": ((-2.2, 1.2, -4.6), (0, 0.65, -1.9), 30, 0.0),
    "tail": ((-0.7, 0.8, -3.9), (0, 0.6, -2.1), 30, 0.0),
    "top": ((0.01, 5.5, -0.2), (0, 0.5, -0.2), 30, 0.0),
    "wheel": ((3.1, 0.35, 1.24), (0.74, 0.3, 1.24), 18, 0.0),
    "side_door": ((3.2, 1.0, -0.2), (0.7, 0.75, -0.2), 28, 0.0),
    "dash": ((0.37, 1.05, -0.5), (0.0, 0.62, 0.1), 62, 0.0),
    "cabin_r": ((0.37, 1.05, -0.45), (-1.0, 0.55, -0.35), 70, 0.0),
    "cabin_l": ((-0.3, 1.0, -0.45), (1.0, 0.55, -0.25), 70, 0.0),
    "load": ((0.1, 1.0, -0.9), (0.0, 0.5, -2.0), 70, 0.0),
    "seats": ((1.3, 1.1, -1.0), (-0.1, 0.5, -0.4), 60, 0.0),
}


# ------------------------------------------------------------- rally car ----
DA = {}                   # the Delta's art
GOLD, GOLD_HI, GOLD_LO = (214, 176, 84, 255), (246, 216, 130, 255), (140, 106, 42, 255)


def wheel_delta():
    """Five-spoke gold alloy with a slotted spoke face and the shield in its cap; the sidewall lettering runs round the rim."""
    p = hp(96, 96, (0, 0, 0, 0), 3)
    p.post = ca.wheel_post
    d = p.d
    c = 48
    d.ellipse([0, 0, 95, 95], fill=(24, 24, 25, 255))
    arc_text(p, c, c, 43.2, "PIRELLI P700-Z · 205/50 ZR 15 · TUBELESS", 3.5, (96, 96, 100, 255), -170, 6.0)
    arc_text(p, c, c, 37.2, "RADIAL · MADE IN ITALY", 2.6, (70, 70, 74, 255), 205, -7.2)
    circ(d, c, c, 33.4, fill=(36, 36, 38, 255))
    circ(d, c, c, 31.6, fill=GOLD_HI)
    circ(d, c, c, 30.4, fill=GOLD_LO)
    circ(d, c, c, 29.3, fill=(0, 0, 0, 0))
    n = 5
    for i in range(n):
        a0 = i * 2 * math.pi / n
        left, right = [], []
        for t in np.linspace(0, 1, 16):
            r = 11 + 18.6 * t
            ang = a0 + 0.18 * t
            hw = (8.2 - 3.2 * (1 - t) ** 2 - 2.6 * t) / r
            left.append((c + r * math.sin(ang - hw), c - r * math.cos(ang - hw)))
            right.append((c + r * math.sin(ang + hw), c - r * math.cos(ang + hw)))
        d.polygon(left + right[::-1], fill=GOLD)
        d.line(left, fill=GOLD_HI, width=0.7)
        d.line(right, fill=GOLD_LO, width=0.7)
        mid = [((l[0] + r_[0]) / 2, (l[1] + r_[1]) / 2) for l, r_ in zip(left, right)]
        d.line(mid[3:-3], fill=GOLD_LO, width=1.3)
        d.line(mid[3:-3], fill=GOLD_HI, width=0.35)
    circ(d, c, c, 13.6, fill=GOLD_LO)
    circ(d, c, c, 12.6, fill=GOLD)
    for i in range(5):
        a = i * 2 * math.pi / 5 + 0.3
        circ(d, c + 8.8 * math.sin(a), c - 8.8 * math.cos(a), 1.5, fill=(60, 62, 66, 255))
        circ(d, c + 8.8 * math.sin(a), c - 8.8 * math.cos(a), 0.85, fill=(168, 172, 178, 255))
    circ(d, c, c, 5.6, fill=(24, 24, 26, 255), outline=GOLD_HI, width=0.5)
    d.polygon([(c - 2.8, c - 3.4), (c + 2.8, c - 3.4), (c + 2.8, c + 0.8), (c, c + 3.6), (c - 2.8, c + 0.8)], fill=(230, 230, 224, 255))
    d.rectangle([c - 1.4, c - 3.0, c + 1.4, c + 0.4], fill=(24, 52, 118, 255))
    return p.commit()


def caliper_red(text):
    c = hp(20, 9, (192, 30, 36, 255), 8)
    c.d.rectangle([0, 0, 19, 8], outline=(112, 14, 18, 255), width=0.35)
    c.d.line([1, 6.8, 18, 6.8], fill=(130, 18, 22, 255), width=0.4)
    for x in (3.0, 17.0):
        circ(c.d, x, 2.6, 1.2, fill=(112, 14, 18, 255), outline=(220, 140, 140, 255), width=0.2)
    ptext(c, 10, 3.4, text, 2.6, (240, 236, 232, 255))
    return c.commit()


def brake_delta():
    brake_944(0.31, "rotor_d", "caliper_d", "rally_red")


@on_atlas2
def art_delta(v):
    A = DA
    for name, col in (("rally_blue", (24, 52, 118, 255)), ("rally_sky", (74, 140, 206, 255)), ("rally_red", (206, 34, 44, 255))):
        swatch(name, col)
    A["wheel"] = v["wheel"] = wheel_delta()
    v["tread"], v["brake_tex"] = tread_art(), well_art()
    ART["rotor_d"] = rotor_art(20, 5)
    ART["caliper_d"] = caliper_red("brembo")
    # Shield grille, 60 x 14 cm: black mesh in a thin bright frame with the shield at the top
    g = hp(60, 14, (14, 14, 16, 255), 4)
    for x in np.arange(2.0, 59, 1.8):
        g.d.line([x, 1.2, x, 12.8], fill=(54, 56, 60, 255), width=0.4)
    for y in np.arange(2.0, 13, 1.8):
        g.d.line([1.2, y, 58.8, y], fill=(40, 42, 46, 255), width=0.3)
    g.d.rectangle([0, 0, 59, 13], outline=CHR, width=1.0)
    g.d.polygon([(26, 0.6), (34, 0.6), (34, 5.2), (30, 8.2), (26, 5.2)], fill=(232, 232, 226, 255))
    g.d.rectangle([27.6, 1.6, 32.4, 4.6], fill=(24, 52, 118, 255))
    g.d.line([27.6, 3.1, 32.4, 3.1], fill=(206, 34, 44, 255), width=0.6)
    g.post = ca.relief
    A["grille"] = g.commit()
    A["head"] = lamp_front_art(36, 15, "head")
    A["ind_f"] = lens_art(12, 7, (236, 148, 34, 255), "facet")
    A["ind_s"] = lens_art(14, 7, (236, 148, 34, 255), "facet")
    A["rep"] = lens_art(6, 3, (236, 148, 34, 255), "facet")
    A["fog"] = round_lens((244, 244, 236, 255), 12, 8)
    A["spot"] = head_round_art(17, 6)
    A["tail_amber"] = lens_art(10, 8, (236, 148, 34, 255), "rib")
    A["tail_red"] = lens_art(10, 16, (192, 28, 26, 255), "rib")
    A["tail_rev"] = lens_art(10, 8, (232, 232, 226, 255), "rib")
    A["plate_f"] = plate_art("TO 8V 2391", band=(24, 58, 150, 255))
    A["plate_r"] = plate_art("TO 8V 2391", band=(24, 58, 150, 255))
    A["rub"] = strip_art(120, 5, (22, 22, 24, 255), (10, 10, 11, 255), 1.6, (70, 72, 76, 255))
    A["apron"] = strip_art(100, 9, (12, 12, 14, 255), (58, 60, 64, 255), 2.0, (36, 36, 40, 255), across=True)
    A["scuttle"] = strip_art(124, 8, (20, 20, 22, 255), (6, 6, 7, 255), 1.4, (54, 54, 58, 255))
    h = hp(24, 8, (0, 0, 0, 0), 8)
    h.d.rectangle([0, 0, 23, 7], fill=(16, 16, 18, 255), outline=(60, 62, 66, 255), width=0.3)
    h.d.rectangle([2.0, 2.0, 21.0, 5.0], fill=(34, 34, 37, 255), outline=(8, 8, 9, 255), width=0.3)
    circ(h.d, 20.0, 6.0, 0.9, fill=(190, 194, 200, 255))
    A["handle"] = h.commit()
    fl = hp(16, 16, (0, 0, 0, 0), 5)
    fl.d.rectangle([0, 0, 15, 15], outline=(12, 12, 14, 255), width=0.4)
    fl.d.rectangle([12.4, 6.0, 13.6, 10.0], fill=(12, 12, 14, 255))
    A["flap"] = fl.commit()
    A["roundel"] = hp(18, 18, (0, 0, 0, 0), 5)
    A["roundel"].d.ellipse([0, 0, 17, 17], fill=(240, 240, 236, 255))
    ptext(A["roundel"], 9, 9.4, "1", 14, (20, 20, 22, 255))
    A["roundel"].commit()
    A["name"] = txt_panel("HF INTEGRALE", 60, 7, 5.0, (236, 236, 232, 255), 6)
    A["team"] = txt_panel("SAN REMO", 40, 8, 5.2, (240, 240, 236, 255), 6)
    cabin_art(A, dict(brand="LANCIA", dash=(24, 24, 28), card=(36, 36, 42), cloth=(52, 52, 62), cloth2=(34, 34, 42), carpet=(30, 30, 34),
                      head=(176, 176, 172), kmh=["0", "", "40", "", "80", "", "120", "", "160", "", "200", "", "240", ""],
                      rpm=["0", "1", "2", "3", "4", "5", "6", "7"], red=6, vents="square", radio="LANCIA  RADIO", heater="sliders", seat="pleat",
                      doors=(77, 70), switches=("LIGHTS", "FOG", "REAR"), seed=84, k=3))
    t = hp(110, 36, (30, 30, 34, 255), 2)
    _noise(t, (30, 30, 34), 6, 85)
    A["load"] = t.commit()
    t = hp(110, 40, (36, 36, 42, 255), 2)
    _noise(t, (36, 36, 42), 5, 86)
    t.d.rectangle([0, 0, 109, 4], fill=(22, 22, 26, 255))
    t.d.rectangle([34, 14, 76, 34], fill=(32, 32, 38, 255), outline=(22, 22, 26, 255), width=0.6)
    A["load_side"] = t.commit()
    t = hp(120, 40, (36, 36, 42, 255), 2)
    _noise(t, (36, 36, 42), 5, 87)
    t.d.rectangle([4, 4, 115, 35], outline=(22, 22, 26, 255), width=0.6)
    t.d.rectangle([50, 6, 70, 10], fill=(18, 18, 20, 255), outline=(90, 92, 96, 255), width=0.4)
    A["gate_in"] = t.commit()
    v["_A"] = A


def interior_delta(v, B):
    """Recaro buckets in an anthracite cabin; behind them the load space with its floor, trims and the tailgate's card."""
    A = DA
    z_cowl, z_header, z_rh, z_base = [p[0] for p in v["roof"]]
    C = cabin_fleet(v, B, A, dict(vinyl="vinyl_black", wall=False, load=True, seat_hw=0.225, gaiter_ring="black"))
    yl = C.floor + 0.04
    back, gate = C.back, B.z_tail + 0.05
    xw = lambda z, y: B.skin(z, y) - 0.04
    zq = sorted({back, gate} | {z for z in B.zs if gate < z < back}, reverse=True)
    for za, zb in zip(zq, zq[1:]):
        ua, ub = (back - za) / (back - gate), (back - zb) / (back - gate)
        Q("body", [V(-xw(za, yl), yl, za), V(xw(za, yl), yl, za), V(xw(zb, yl), yl, zb), V(-xw(zb, yl), yl, zb)],
          [A["load"].uv(0, 1 - ua), A["load"].uv(1, 1 - ua), A["load"].uv(1, 1 - ub), A["load"].uv(0, 1 - ub)], (0, 1, 0))
        for sd in (1, -1):
            yt = lambda z: B.ring(z)[2][1] - 0.02
            fa_, fb_ = (ua, ub) if sd < 0 else (1 - ua, 1 - ub)
            Q("body", [V(sd * xw(za, yl), yl, za), V(sd * xw(zb, yl), yl, zb), V(sd * xw(zb, yt(zb)), yt(zb), zb), V(sd * xw(za, yt(za)), yt(za), za)],
              [A["load_side"].uv(fa_, 0), A["load_side"].uv(fb_, 0), A["load_side"].uv(fb_, 1), A["load_side"].uv(fa_, 1)], (-sd, 0, 0))
    ra = v["axles"][1]
    for sd in (1, -1):
        xa, xb = sorted((sd * (xw(ra, yl) + 0.01), sd * (xw(ra, yl) - 0.15)))
        box("body", (xa, yl, ra - 0.34), (xb, yl + 0.15, ra + 0.34), "black", skip=("y-",))
    xg = xw(gate, 0.7) - 0.02
    Q("hatch", [V(-xg, yl, gate), V(xg, yl, gate), V(xg, 0.92, gate), V(-xg, 0.92, gate)], A["gate_in"].corners(), (0, 0, 1))
    Q("body", [V(-xg, C.floor, gate - 0.005), V(xg, C.floor, gate - 0.005), V(xg, yl, gate - 0.005), V(-xg, yl, gate - 0.005)], MAT["black"], (0, 0, 1))
    # The parcel shelf's cover on its cassette, the full-size spare under the floor
    xc, cc, zc = v["seats"][4]
    belt_worn(4, xc, cc, zc, 0.17)
    ysh = 0.92
    Q("body", [V(-xw(back, ysh), ysh, back), V(xw(back, ysh), ysh, back), V(xw(gate, ysh), ysh, gate), V(-xw(gate, ysh), ysh, gate)], A["load"].corners(), (0, 1, 0))
    cyl("body", (0.0, ysh + 0.02, back - 0.04), 0, 0.03, 2 * xw(back, ysh) - 0.06, 8, "black")
    cyl("body", (0.0, yl - 0.06, ra), 2, 0.26, 0.10, 16, "rubber")
    return C


def nose_delta(v, B):
    A = DA
    zn = B.z_nose
    f = zn + 0.006
    w = B.width(zn) + 0.03
    skin = lambda z, y: B.skin(z, y) + 0.004
    # Shield grille in its frame; either side a flat black housing with two round lamps, wrapped indicators
    box("body", (-0.30, 0.49, zn - 0.02), (0.30, 0.66, zn + 0.022), "chrome", skip=("z-",), mats={"z+": A["grille"]})
    for sx in (1, -1):
        xa, xb = sorted((sx * 0.33, sx * 0.79))
        box("body", (xa, 0.475, zn - 0.02), (xb, 0.685, zn + 0.016), "black")
    round_lamp("head", 0.44, 0.58, zn + 0.017, 0.085, A["spot"], 1, part="body", depth=0.03)
    round_lamp("head", 0.67, 0.58, zn + 0.017, 0.085, A["spot"], 1, part="body", depth=0.03)
    side_lamp("ind", skin, zn - 0.005, zn - 0.14, 0.57, 0.67, A["ind_s"])
    side_lamp("ind", skin, 1.62, 1.55, 0.67, 0.70, A["rep"])
    beams(0.55, 0.58, f + 0.05)
    # Bumper cover in the body colour over a black valance with its intake, the plate, fogs and the amber lens
    fb = bumper("bumper_front", zn, w, 0.27, 0.46, 1, "paint", depth=0.12, wrap=0.28)
    zquad("bumper_front", -0.26, 0.26, 0.31, 0.42, fb + 0.004, A["plate_f"], 1)
    lamp("ind", 0.62, 0.80, 0.34, 0.41, fb + 0.002, A["ind_f"], part="bumper_front")
    zquad("bumper_front", -w + 0.03, w - 0.03, 0.435, 0.455, fb + 0.002, A["rub"], 1)
    box("bumper_front", (-w + 0.03, 0.16, zn - 0.05), (w - 0.03, 0.27, zn + 0.06), "black", mats={"z+": A["apron"]})
    round_lamp("none", 0.50, 0.335, fb + 0.012, 0.050, A["fog"], 1, part="bumper_front", depth=0.02)
    rod("bumper_front", (-0.42, 0.22, zn + 0.05), (-0.42, 0.22, zn + 0.20), 0.025, "rally_red", 6)


def bonnet_delta(v, B):
    A = DA
    zn = B.z_nose
    z_cowl = v["roof"][0][0]
    # The power bulge: a raised centre panel with its sides, and the slatted vents let into it
    z0, z1 = zn - 0.45, z_cowl + 0.10
    zs = [z0 + (z1 - z0) * i / 6 for i in range(7)]
    for sx in (1, -1):
        for (xa, ha), (xb, hb) in (((0.0, 0.034), (0.25, 0.034)), ((0.25, 0.034), (0.33, 0.0))):
            for za, zb in zip(zs, zs[1:]):
                pts = [V(sx * xa, deck_y(B, za, xa) + ha, za), V(sx * xa, deck_y(B, zb, xa) + ha, zb), V(sx * xb, deck_y(B, zb, xb) + hb, zb), V(sx * xb, deck_y(B, za, xb) + hb, za)]
                paint("bonnet", pts, (0, 1, 0), lining=None)
        zq0, zq1 = z_cowl + 0.18, z_cowl + 0.62
        for k in range(5):
            za, zb = zq0 + (zq1 - zq0) * k / 5, zq0 + (zq1 - zq0) * (k + 0.55) / 5
            xa, xb = 0.07, 0.24
            Q("bonnet", [V(sx * xa, deck_y(B, za, xa) + 0.036, za), V(sx * xa, deck_y(B, zb, xa) + 0.036, zb), V(sx * xb, deck_y(B, zb, xb) + 0.036, zb), V(sx * xb, deck_y(B, za, xb) + 0.036, za)],
              MAT["black"], (0, 1, 0))
        # Washer jets, wiper spindles
        x, z = sx * 0.40, z_cowl + 0.22
        y = deck_y(B, z, x)
        box("bonnet", (x - 0.012, y, z - 0.008), (x + 0.012, y + 0.012, z + 0.008), "black")
    zc0, zc1 = z_cowl + 0.075, z_cowl + 0.012
    patch("body", lambda u, w_: V((u - 0.5) * 1.20, deck_y(B, zc0 + (zc1 - zc0) * w_, (u - 0.5) * 1.20) + 0.007, zc0 + (zc1 - zc0) * w_), 8, 1, A["scuttle"], (0, 1, 0))
    for x, y, z in ANCH["wipers"]:
        cyl("body", (x, y - 0.012, z), 1, 0.017, 0.03, 8, "black")


def flanks_delta(v, B):
    A = DA
    zn, zt = B.z_nose, B.z_tail
    d0, d1 = v["doors"]
    z_cowl, z_header, z_rh, z_base = [p[0] for p in v["roof"]]
    # Blistered arches: a wide painted flare round every wheel with the black lip inside it
    for a in B.arches:
        arch_lip(B, a, "paint", 0.085, 0.016)
        arch_lip(B, a, "black", 0.02, 0.019)
    side_strip(B, 0.585, 0.635, zn - 0.2, zt + 0.2, "black", proud=0.012, part="body")
    side_strip(B, 0.205, 0.30, B.arches[0] - B.Ra, B.arches[1] + B.Ra, "black", proud=0.018, part="body")
    # Livery: a blue, sky and red stripe along the sill, door roundels, the names
    for y0, y1, mat in ((0.30, 0.37, "rally_blue"), (0.37, 0.44, "rally_sky"), (0.44, 0.51, "rally_red")):
        side_strip(B, y0, y1, zn - 0.2, zt + 0.2, mat, proud=0.006)
    for sx in (1, -1):
        side_decal(B, "body", 0.30, -0.10, 0.70, 0.90, A["roundel"], sx)
        side_decal(B, "body", 0.62, -0.40, 0.535, 0.575, A["name"], sx)
        side_decal(B, "body", -1.0, -1.6, 0.86, 0.94, A["team"], sx)
    # Door handles, the black frames of the pillars, the A-pillar corners
    zh = d1 + 0.16
    yh = B.ring(zh)[2][1] - 0.15
    zr_h = v["seams"][0] + 0.16
    for i, sx in enumerate((1, -1)):
        side_decal(B, B.side_part(zh)[i], zh + 0.14, zh - 0.10, yh - 0.04, yh + 0.04, A["handle"], sx, proud=0.0035)
        side_decal(B, "body", zr_h + 0.14, zr_h - 0.10, yh - 0.04, yh + 0.04, A["handle"], sx, proud=0.0035)
    zs_ = v["seams"][0]
    glass_strip(B, d1 + 0.02, d1 - 0.03, 0.0, 1.0, "black")
    glass_strip(B, d0 - 0.005, d0 - 0.055, 0.0, 1.0, "black")
    glass_strip(B, zs_ + 0.02, zs_ - 0.03, 0.0, 1.0, "black")
    glass_strip(B, z_rh + 0.02, z_rh - 0.05, 0.0, 1.0, "black", part=("body", "body"))
    cuts = sorted({z_cowl, z_header} | {z for z in B.zs if z_header < z < z_cowl}, reverse=True)
    for za, zb in zip(cuts, cuts[1:]):
        for sx in (1, -1):
            pts = []
            for z in (za, zb):
                r = B.ring(z)
                a2, a3 = V(sx * r[2][0], r[2][1], z), V(sx * r[3][0], r[3][1], z)
                g = v.get("glass_top", 0.88) - 0.14 * (z - z_header) / (z_cowl - z_header)
                ga = a2 + (a3 - a2) * g
                ta = V(a3[0] * 0.9, a3[1] + B.crown(z) * 0.19, z)
                pts.append([bez(ga, a3, ta, k) + V(0, 0.004, 0) for k in (0.0, 0.45)])
            Q("body", [pts[0][0], pts[1][0], pts[1][1], pts[0][1]], MAT["black"], (sx, 1, 0))
    side_decal(B, "body", -1.50, -1.70, 0.70, 0.84, A["flap"], -1, proud=0.0062)
    # Aerial on the right rear wing
    ax, az = -0.66, -1.56
    ay = float(np.interp(az, [p[0] for p in v["belt"]][::-1], [p[1] for p in v["belt"]][::-1])) + 0.02
    cyl("body", (ax, ay + 0.01, az), 1, 0.012, 0.02, 8, "black")
    rod("body", (ax, ay + 0.02, az), (ax - 0.02, ay + 0.34, az - 0.10), 0.003, "steel", 4)
    for a in v["axles"]:
        mud_flap(B, a, w=0.20, drop=0.12)


def roof_delta(v, B):
    z_cowl, z_header, z_rh, z_base = [p[0] for p in v["roof"]]
    W = v["W"]
    # Drip rails along the roof, the two-tier spoiler on the tailgate's edge with its end plates, the stop lamp
    zr_ = sorted({z_header, z_rh} | {z for z in B.zs if z_rh < z < z_header}, reverse=True)
    for za, zb in zip(zr_, zr_[1:]):
        for sx in (1, -1):
            ra_, rb_ = B.ring(za)[3], B.ring(zb)[3]
            Q("body", [V(sx * (ra_[0] + 0.006), ra_[1] - 0.02, za), V(sx * (rb_[0] + 0.006), rb_[1] - 0.02, zb),
                       V(sx * (rb_[0] + 0.006), rb_[1] + 0.002, zb), V(sx * (ra_[0] + 0.006), ra_[1] + 0.002, za)], MAT["black"], (sx, 1, 0))
    # The spoiler sits on the trailing edge of the roof, over the top of the tailgate, with end plates
    top = roof_y(B, z_rh, 0.0)
    hw = B.ring(z_rh)[3][0] * 0.96
    z0, z1 = z_rh + 0.05, z_rh - 0.22
    sbox("hatch", (0.0, top + 0.030, z0), (0.0, top + 0.010, z1), hw, 0.016, "paint")
    sbox("hatch", (0.0, top + 0.004, z0 - 0.02), (0.0, top - 0.004, z1 + 0.02), hw, 0.012, "paint")
    box("hatch", (-hw, top + 0.006, z1 - 0.014), (hw, top + 0.058, z1 + 0.004), "paint")
    for sx in (1, -1):
        x = sx * (hw + 0.004)
        pts = [V(x, top - 0.004, z0), V(x, top - 0.004, z1 - 0.014), V(x, top + 0.074, z1 - 0.014), V(x, top + 0.040, z0)]
        paint("hatch", pts, (sx, 0, 0), lining=None)
        paint("hatch", pts[::-1], (-sx, 0, 0), lining=None)
    # The seam between roof and tailgate
    Q("body", [V(-hw - 0.02, top + 0.002, z_rh + 0.004), V(hw + 0.02, top + 0.002, z_rh + 0.004), V(hw + 0.02, top + 0.002, z_rh - 0.012), V(-hw - 0.02, top + 0.002, z_rh - 0.012)], MAT["seam"], (0, 1, 0))


def tail_delta(v, B):
    A = DA
    zt = B.z_tail
    r = zt - 0.006
    w = B.width(zt) + 0.03
    # Tall lamp clusters up the corners: indicator, stop, reverse; the plate in the bumper, a fog lamp, the tow eye
    lamp("ind", 0.60, 0.80, 0.80, 0.93, r, A["tail_amber"], -1)
    lamp("brake", 0.60, 0.80, 0.64, 0.80, r, A["tail_red"], -1)
    lamp("rev", 0.46, 0.60, 0.64, 0.74, r, A["tail_rev"], -1)
    rb = bumper("bumper_rear", zt, w, 0.27, 0.47, -1, "paint", depth=0.12, wrap=0.28)
    zquad("bumper_rear", -0.26, 0.26, 0.31, 0.42, rb - 0.004, A["plate_r"], -1)
    zquad("bumper_rear", -w + 0.03, w - 0.03, 0.435, 0.455, rb - 0.002, A["rub"], -1)
    box("bumper_rear", (-w + 0.03, 0.17, zt - 0.06), (w - 0.03, 0.27, zt + 0.05), "black")
    rod("bumper_rear", (0.42, 0.24, zt - 0.08), (0.42, 0.24, zt - 0.20), 0.025, "rally_red", 6)
    badge("hatch", -0.26, -0.04, 0.80, 0.86, r - 0.002, "LANCIA", -1, 4.4)
    badge("hatch", 0.20, 0.48, 0.82, 0.88, r - 0.002, "integrale", -1, 3.6)
    zquad("hatch", -0.045, 0.045, 0.86, 0.90, r, "black", -1)
    # Rear wiper on the screen, its arm and blade
    zg = v["roof"][3][0]
    cyl("hatch", (0.0, 1.0, zg - 0.01), 2, 0.012, 0.03, 8, "black")
    rod("hatch", (0.0, 1.0, zg - 0.03), (0.36, 1.12, zg + 0.07), 0.006, "black", 4)


def under_delta(v, B):
    zn, zt = B.z_nose, B.z_tail
    za, zb = v["axles"]
    exhaust_pipe(v, zt + 0.03, x=-0.40, y=0.20, r=0.04)
    box("body", (-0.50, 0.12, zn - 0.5), (0.50, 0.15, zn - 0.05), "dark_steel")
    # Front subframe with its wishbones and the engine's sump, the gearbox and the propshaft, the rear axle's beam and the tank
    box("body", (-0.44, 0.13, za - 0.3), (0.44, 0.19, za + 0.2), "dark_steel", skip=("y+",))
    box("body", (-0.20, 0.14, za - 0.65), (0.20, 0.30, za - 0.05), "steel", skip=("y+",))
    cyl("body", (0, 0.20, za - 0.85), 2, 0.05, 1.5, 8, "dark_steel", caps=False)
    for sx in (1, -1):
        rod("body", (sx * 0.28, 0.18, za + 0.2), (sx * 0.68, 0.20, za), 0.016, "dark_steel", 5)
        rod("body", (sx * 0.28, 0.18, za - 0.25), (sx * 0.68, 0.20, za), 0.016, "dark_steel", 5)
        rod("body", (sx * 0.62, 0.30, zb), (sx * 0.62, 0.52, zb), 0.02, "steel", 5)
        damper((sx * 0.60, 0.22, zb + 0.04), (sx * 0.58, 0.52, zb + 0.02))
        coil_spring(sx * 0.52, 0.22, 0.46, zb - 0.08, 0.07)
    box("body", (-0.42, 0.20, zb - 0.30), (0.42, 0.26, zb + 0.30), "dark_steel", skip=("y+",))
    box("body", (-0.32, 0.19, zt + 0.35), (0.32, 0.27, zt + 1.00), "black", skip=("y+",))
    silencer((-0.40, 0.18, zt + 0.55), 0.075, 0.5)


def details_delta(v, B):
    """Lancia Delta HF Integrale 16V in rally trim: shield grille, round lamps, the power-bulge bonnet, flared arches, roof spoiler."""
    nose_delta(v, B)
    bonnet_delta(v, B)
    flanks_delta(v, B)
    roof_delta(v, B)
    tail_delta(v, B)
    under_delta(v, B)


def delta_entry():
    return dict(
        id="rally_car", build=car, details=details_delta, art=art_delta, interior_fn=interior_delta, mirrors_fn=mirrors_190e, brake_fn=brake_delta,
        polar_wall=True, atlas=ATLAS2,
        name="Lancia Delta HF Integrale", name_ru="Lancia Delta HF Integrale",
        tip="2.0 l 16V turbo · 210 PS · permanent 4WD, gravel specialist", tip_ru="2,0 л 16V турбо · 210 л.с. · постоянный полный привод, король гравия",
        W=0.885, sill=0.15, R=0.31, tw=0.205, track=0.745, track_rear=0.735, axles=[1.24, -1.24], taper=0.06, taper_len=0.30, crease=0.50, arch_gap=0.09,
        round=0.05, bow=0.06, bow_rear=0.05, rake_rear=0.02, crown=0.04, deck_crown=0.03, dish=0.12,
        belt=[(1.97, 0.70), (1.30, 0.78), (0.80, 0.90), (-0.90, 0.97), (-1.92, 0.97), (-1.98, 0.95)],
        roof=[(0.80, 0.90), (0.44, 1.34), (-1.64, 1.30), (-1.92, 0.97)], tumble=0.15, rear_doors=True,
        pillars=[(-0.22, -0.38), (-0.92, -1.14)], pillar_mat="black",
        doors=(0.50, -0.30), seams=(-0.92,), handles=(-0.76,), hatch_z=-1.64, hatch_cap=True, handle_mat="black",
        seats=[(0.38, 0.35, -0.20), (-0.38, 0.35, -0.20), (0.38, 0.38, -0.98), (-0.38, 0.38, -0.98), (0.0, 0.38, -0.98)],
        kmh_max=260, rpm_max=7000, views=VIEWS_DELTA,
        spec=dict(mass=1230, idle=900, redline=6700, curve=[[0, 110], [1000, 150], [2000, 210], [3000, 290], [3500, 298], [4500, 285], [5750, 262], [6700, 215], [7000, 120]],
                  ratios=[3.909, 2.238, 1.520, 1.156, 0.911], reverse=3.55, final_drive=3.5, tire=0.31, cd_a=0.66, turn=5.2,
                  drive="all", share=1.0, tank=55, color=0xF0EFEA, trunk=2, litres=2.0, diesel=False, box=(1.9, 1.45), offroad=0.0,
                  cuts=[0.90, -1.62, 1.08, 1.46],
                  extra=dict(loose_grip=0.8, anti_lag=True)))


# ------------------------------------------------------------ motorbike ----
HEAD = (0.0, 0.98, 0.50)
RAKE = 71.0       # the steering axis, in degrees from the horizontal measured as the renderer tilts it


def tube(part, secs, mat="paint", chamfer=0.4, caps=True):
    """A tapered tube lofted through sections of (z, half width, bottom, top), the corners cut off: tank, seat, tail, mudguards."""
    def ring(z, hw, y0, y1):
        c = chamfer * min(hw, (y1 - y0) / 2)
        return [V(-hw + c, y0, z), V(hw - c, y0, z), V(hw, y0 + c, z), V(hw, y1 - c, z), V(hw - c, y1, z), V(-hw + c, y1, z), V(-hw, y1 - c, z), V(-hw, y0 + c, z)]

    rings = [ring(*s) for s in secs]
    for ra, rb, sa, sb in zip(rings, rings[1:], secs, secs[1:]):
        ym = (sa[2] + sa[3] + sb[2] + sb[3]) / 4
        for i in range(8):
            j = (i + 1) % 8
            face(part, [ra[i], ra[j], rb[j], rb[i]], mat, lambda c, ym=ym: V(c[0], c[1] - ym, 0))
    if caps:
        for p, sgn in ((rings[0], -1), (rings[-1], 1)):
            for quad in ((p[7], p[0], p[1], p[2]), (p[7], p[2], p[3], p[6]), (p[6], p[3], p[4], p[5])):
                face(part, list(quad), mat, (0, 0, sgn))


TANK = [(0.56, 0.07), (0.44, 0.125), (0.22, 0.16), (0.02, 0.15), (-0.10, 0.12)]


def tank_hw(z):
    """Half width of the tank at z, between the sections it was lofted through."""
    for (za, wa), (zb, wb) in zip(TANK, TANK[1:]):
        if zb <= z <= za:
            return wb + (wa - wb) * (z - zb) / (za - zb)
    return TANK[-1][1]


@contextlib.contextmanager
def on_fork():
    """What is built inside goes into parts of its own (fork, lt_low_fork...) which the renderer turns with the bars."""
    before = {n: len(q) for n, q in parts.items()}
    yield
    for n in list(parts):
        new = parts[n][before.get(n, 0):]
        if new and not n.startswith(("mirror_", "needle_")):
            del parts[n][before.get(n, 0):]
            parts["fork" if n == "body" else n + "_fork"] += new


def to_steering(q):
    """The steering head's own frame: the renderer turns the part about the axis along which it is tilted."""
    d = np.array(q, float) - np.array(HEAD)
    t = math.radians(RAKE)
    return V(d[0], d[1] * math.cos(t) + d[2] * math.sin(t), -d[1] * math.sin(t) + d[2] * math.cos(t))


BIKE = {}                 # the bike's art
VIEWS_BIKE = {
    "front34": ((1.7, 1.1, 2.4), (0.0, 0.62, 0.30), 32, 0.0),
    "side_l": ((2.4, 0.65, 0.0), (0.0, 0.58, 0.0), 30, 0.0),
    "side_r": ((-2.4, 0.65, 0.0), (0.0, 0.58, 0.0), 30, 0.0),
    "tank_r": ((-0.9, 1.0, 0.2), (0.0, 0.9, 0.2), 30, 0.0),
    "tank_l": ((0.9, 1.0, 0.2), (0.0, 0.9, 0.2), 30, 0.0),
    "tank_far": ((2.4, 0.9, 0.2), (0.0, 0.9, 0.2), 12, 0.0),
    "tank_far2": ((2.4, 0.65, 0.0), (0.0, 0.58, 0.0), 30, 0.0),
    "engine": ((1.2, 0.55, 0.9), (0.0, 0.45, 0.0), 40, 0.0),
    "engine_r": ((-1.2, 0.55, 0.9), (0.0, 0.45, 0.0), 40, 0.0),
    "cockpit": ((0.0, 1.45, -0.55), (0.0, 0.95, 0.5), 52, 0.0),
    "clocks": ((0.12, 1.22, 0.05), (0.0, 1.05, 0.55), 40, 0.0),
    "front": ((0.5, 0.9, 2.6), (0.0, 0.62, 0.5), 30, 1.0),
    "rear34": ((-1.5, 1.0, -2.4), (0.0, 0.62, -0.5), 32, 0.0),
    "tail": ((-0.3, 0.8, -2.2), (0.0, 0.7, -1.0), 30, 0.0),
    "fork": ((1.0, 0.7, 1.7), (0.0, 0.5, 0.65), 34, 0.0),
    "drive": ((1.0, 0.45, -1.2), (0.0, 0.4, -0.5), 40, 0.0),
    "top": ((0.01, 3.6, 0.0), (0, 0.5, 0.0), 30, 0.0),
}
CLOCKS = {"rpm": (0.27, 0.5), "speed": (0.73, 0.5), "fuel": (0.5, 0.26), "temp": (0.5, 0.76)}


def wheel_bike(rear):
    """Wire-spoked wheel with a polished rim; the sidewall lettering runs round the tyre."""
    p = hp(96, 96, (0, 0, 0, 0), 3)
    p.post = ca.wheel_post
    d = p.d
    c = 48
    d.ellipse([0, 0, 95, 95], fill=(24, 24, 25, 255))
    size = "160/60 ZR 17 · TUBELESS" if rear else "120/70 ZR 17 · TUBELESS"
    arc_text(p, c, c, 43.4, "DUNLOP SPORTMAX D205 · " + size, 3.4, (96, 96, 100, 255), -170, 6.2)
    arc_text(p, c, c, 37.4, "RADIAL · MADE IN JAPAN", 2.6, (70, 70, 74, 255), 205, -7.2)
    circ(d, c, c, 33.4, fill=(36, 36, 38, 255))
    circ(d, c, c, 31.8, fill=SIL)
    circ(d, c, c, 30.4, fill=LO)
    circ(d, c, c, 29.3, fill=(0, 0, 0, 0))
    # Wire spokes, laced tangentially from the hub flanges to the rim: thin, with the sky and the brake disc showing between them
    n = 36
    for i in range(n):
        ar = i * 2 * math.pi / n
        ah = ar + (0.62 if i % 2 else -0.62)
        p0 = (c + 7.2 * math.sin(ah), c - 7.2 * math.cos(ah))
        p1 = (c + 29.6 * math.sin(ar), c - 29.6 * math.cos(ar))
        d.line([p0, p1], fill=shade_c(LO, 0.8), width=1.1)
        d.line([p0, p1], fill=HI if i % 2 else SIL, width=0.55)
    for i in range(n):
        ar = i * 2 * math.pi / n
        circ(d, c + 29.6 * math.sin(ar), c - 29.6 * math.cos(ar), 0.9, fill=SIL)
    circ(d, c, c, 8.4, fill=LO)
    circ(d, c, c, 7.6, fill=SIL)
    circ(d, c, c, 4.4, fill=(40, 42, 46, 255), outline=HI, width=0.4)
    return p.commit()


def disc_art():
    """A drilled, floating brake disc, 48 cm across in the atlas's units."""
    r = hp(48, 48, (0, 0, 0, 0), 3)
    circ(r.d, 24, 24, 24, fill=(122, 124, 128, 255))
    circ(r.d, 24, 24, 22.4, fill=(158, 160, 164, 255))
    for i in range(36):
        a = i * 2 * math.pi / 36
        circ(r.d, 24 + 17.5 * math.cos(a), 24 + 17.5 * math.sin(a), 0.9, fill=(60, 62, 66, 255))
    circ(r.d, 24, 24, 13.5, fill=(64, 66, 70, 255))
    for i in range(6):
        a = i * math.pi / 3
        circ(r.d, 24 + 10.2 * math.cos(a), 24 + 10.2 * math.sin(a), 1.4, fill=(30, 32, 36, 255))
    return r.commit()


def brake_bike():
    """Drilled disc inside the cast wheel's spokes with a two-pot caliper on the fork side of it."""
    R = 0.31
    rd = R * 0.50
    cyl("brake", (0.030, 0, 0), 0, rd, 0.006, 24, "steel")
    disc("brake", (0.0336, 0, 0), 0, rd, ART["rotor_b"], 1, 24)
    cyl("brake", (0.040, 0, 0), 0, R * 0.17, 0.05, 10, "dark_steel")
    box("brake", (0.020, rd * 0.60, -0.085), (0.066, rd * 1.04, -0.020), "dark_steel", mats={"x+": ART["caliper_b"]})
    box("brake", (0.060, rd * 0.55, -0.095), (0.070, rd * 0.75, -0.075), "steel")
    rod("brake", (0.045, rd * 1.0, -0.06), (0.075, rd * 1.55, -0.12), 0.007, "black", 5)


@on_atlas2
def art_bike(v):
    A = BIKE
    A["plate"] = plate_art("MB 750", w=24, h=14, band=(24, 58, 150, 255))
    A["honda"] = txt_panel("HONDA", 40, 8, 7.0, (236, 236, 232, 255), 8)
    A["cb"] = txt_panel("CB750", 26, 7, 6.0, (236, 236, 232, 255), 8)
    A["four"] = txt_panel("FOUR", 20, 5, 4.6, (236, 236, 232, 255), 8)
    A["wing"] = txt_panel("HONDA", 22, 5, 4.4, (214, 176, 56, 255), 8)
    for name, col in (("bike_seat", (30, 30, 33, 255)), ("bike_gold", (196, 152, 52, 255)), ("bike_rubber", (22, 22, 24, 255)), ("bike_chain", (70, 66, 56, 255)), ("bike_red", (190, 26, 22, 255))):
        swatch(name, col)
    A["wheel"] = v["wheel"] = wheel_bike(False)
    A["wheel_rear"] = wheel_bike(True)
    v["tread"], v["brake_tex"] = tread_art(), well_art()
    ART["rotor_b"] = disc_art()
    ART["caliper_b"] = caliper_art("HONDA")
    # Instruments: tachometer and speedometer in black pods, 17 x 8 cm
    for lit, key in ((False, "clocks"), (True, "clocks_lit")):
        p = hp(17, 8, (16, 16, 18, 255) if not lit else (20, 12, 6, 255), 8)
        ink = dial_art(p, lit, 4.6, 4.0, 3.5, (-135, 135), ["0", "1", "2", "3", "4", "5", "6", "7", "8", "9", "10"], minor=1, red=9, size=0.9)
        dial_art(p, lit, 12.4, 4.0, 3.5, (-135, 135), ["0", "", "40", "", "80", "", "120", "", "160", "", "200"], minor=1, size=0.9)
        ptext(p, 4.6, 6.4, "x1000", 0.8, ink)
        ptext(p, 12.4, 6.6, "km/h", 0.8, ink)
        dial_art(p, lit, 8.5, 6.0, 1.5, (-60, 60), ["E", "", "F"], size=0.5)
        dial_art(p, lit, 8.5, 2.0, 1.5, (-60, 60), ["C", "", "H"], red=2, size=0.5)
        A[key] = p.commit()
    A["hub"] = hp(4, 4, (0, 0, 0, 0), 8)
    circ(A["hub"].d, 2, 2, 1.9, fill=(24, 24, 26, 255))
    A["hub"].commit()
    A["lens"] = head_round_art(20, 6)
    A["lens_tail"] = lens_art(14, 6, (192, 28, 26, 255), "rib")
    A["lens_ind"] = round_lens((236, 148, 34, 255), 8, 8)
    A["case"] = hp(20, 20, (150, 152, 156, 255), 6)
    _noise(A["case"], (150, 152, 156), 8, 41)
    for i in range(4):
        for j in range(4):
            circ(A["case"].d, 2.5 + 5 * i, 2.5 + 5 * j, 0.7, fill=(96, 98, 102, 255))
    A["case"].commit()
    s = hp(30, 80, (28, 28, 31, 255), 5)
    _noise(s, (28, 28, 31), 4, 43)
    for k in range(-8, 12):
        s.d.line([k * 4.0, 0, k * 4.0 + 30, 80], fill=(46, 46, 50, 255), width=0.35)
        s.d.line([k * 4.0 + 30, 0, k * 4.0, 80], fill=(46, 46, 50, 255), width=0.35)
    s.d.rectangle([0, 0, 29, 79], outline=(14, 14, 16, 255), width=1.0)
    ptext(s, 15, 70, "HONDA", 4.4, (96, 98, 102, 255))
    A["seat"] = s.commit()
    f = hp(24, 24, (156, 160, 164, 255), 6)
    for y in np.arange(1.0, 24, 1.2):
        f.d.line([0, y, 23, y], fill=(70, 72, 76, 255), width=0.5)
    A["fins"] = f.commit()
    v["_A"] = A


def single_beam(x, yl, z0, low=8.0, high=18.0):
    """One headlamp beam on the centre line, as beams() draws for a pair."""
    uv = [P_BEAM.uv(0.47, 0), P_BEAM.uv(0.53, 0), P_BEAM.uv(1, 1), P_BEAM.uv(0, 1)]
    for part, length, spread, drop in (("beam_low", low, 1.2, yl - 0.09), ("beam_high", high, 2.0, yl - 0.24)):
        Q(part, [V(x - 0.07, yl, z0), V(x + 0.07, yl, z0), V(x + spread, yl - drop, z0 + length), V(x - spread, yl - drop, z0 + length)], uv, (0, 1, 0))
        Q(part, [V(x, yl - 0.05, z0), V(x, yl + 0.05, z0), V(x, yl - drop + 0.9, z0 + length), V(x, yl - drop - 0.2, z0 + length)], uv, (1, 0, 0))


def spring3d(a, b, r, mat_a="dark_steel", mat_b="chrome", rings=9):
    """A coil spring between two points: a core with a ring for every few turns."""
    a, b = V(*a), V(*b)
    rod("body", a, b, r * 0.8, mat_a, 8)
    for k in range(rings):
        p0 = a + (b - a) * (k + 0.25) / rings
        p1 = a + (b - a) * (k + 0.62) / rings
        rod("body", p0, p1, r, mat_b, 8)


def sprocket(x, y, z, r, teeth, mat="dark_steel", w=0.012):
    cyl("body", (x, y, z), 0, r * 0.88, w, teeth, mat)
    for i in range(teeth):
        a = 2 * math.pi * (i + 0.5) / teeth
        cyl("body", (x, y + r * 0.94 * math.cos(a), z + r * 0.94 * math.sin(a)), 0, r * 0.07, w, 4, mat)


def chain_run(x, p0, p1, links):
    """The chain between two sprocket tops (or bottoms): flat plates with a roller at each pin."""
    a, b = V(x, *p0), V(x, *p1)
    for k in range(links):
        s0 = a + (b - a) * k / links
        s1 = a + (b - a) * (k + 0.62) / links
        rod("body", s0, s1, 0.0065, "bike_chain", 4)
        cyl("body", tuple(s0), 0, 0.0085, 0.016, 6, "dark_steel")


def frame_bike(v):
    R, zf, zr = v["R"], v["axles"][0], v["axles"][1]
    for sx in (1, -1):
        # Double cradle: two down tubes under the engine, the backbone, seat rails and the rear loop
        rod("body", (sx * 0.095, 0.93, 0.455), (sx * 0.115, 0.76, 0.33), 0.016, "black", 8)
        rod("body", (sx * 0.115, 0.76, 0.33), (sx * 0.125, 0.30, 0.26), 0.016, "black", 8)
        rod("body", (sx * 0.125, 0.30, 0.26), (sx * 0.125, 0.22, 0.02), 0.016, "black", 8)
        rod("body", (sx * 0.125, 0.22, 0.02), (sx * 0.125, 0.22, -0.34), 0.016, "black", 8)
        rod("body", (sx * 0.125, 0.22, -0.34), (sx * 0.115, 0.50, -0.40), 0.016, "black", 8)
        rod("body", (sx * 0.095, 0.95, 0.44), (sx * 0.125, 0.86, -0.06), 0.014, "black", 8)
        rod("body", (sx * 0.125, 0.86, -0.06), (sx * 0.125, 0.80, -0.40), 0.014, "black", 8)
        rod("body", (sx * 0.115, 0.50, -0.40), (sx * 0.115, 0.80, -0.40), 0.015, "black", 8)
        rod("body", (sx * 0.125, 0.80, -0.40), (sx * 0.11, 0.80, -0.92), 0.012, "black", 6)
        rod("body", (sx * 0.115, 0.50, -0.42), (sx * 0.11, 0.76, -0.92), 0.012, "black", 6)
        # Engine hangers, peg hangers
        box("body", (min(sx * 0.115, sx * 0.135), 0.30, 0.10), (max(sx * 0.115, sx * 0.135), 0.46, 0.20), "alu")
        box("body", (min(sx * 0.12, sx * 0.14), 0.34, -0.20), (max(sx * 0.12, sx * 0.14), 0.42, -0.06), "alu")
        box("body", (min(sx * 0.12, sx * 0.145), 0.30, -0.36), (max(sx * 0.12, sx * 0.145), 0.46, -0.20), "alu")
        # Swing arm: two box-section arms, the cross member, the chain adjusters
        box("body", (min(sx * 0.105, sx * 0.135), 0.37, zr), (max(sx * 0.105, sx * 0.135), 0.41, -0.40), "alu")
        rod("body", (sx * 0.12, 0.395, -0.40), (sx * 0.12, R + 0.02, zr), 0.022, "alu", 8)
        rod("body", (sx * 0.12, R + 0.02, zr), (sx * 0.12, R + 0.02, zr - 0.03), 0.015, "alu", 6)
        box("body", (min(sx * 0.115, sx * 0.145), R - 0.025, zr - 0.04), (max(sx * 0.115, sx * 0.145), R + 0.025, zr + 0.04), "alu")
        cyl("body", (sx * 0.15, R, zr), 0, 0.022, 0.012, 8, "dark_steel")
        # Twin shocks: springs over dampers with their reservoirs, a mount on the loop and one on the arm
        top, bot = (sx * 0.165, 0.76, -0.47), (sx * 0.155, 0.37, -0.68)
        rod("body", top, bot, 0.012, "chrome", 6)
        spring3d((sx * 0.162, 0.70, -0.49), (sx * 0.157, 0.46, -0.64), 0.022)
        rod("body", (sx * 0.16, 0.46, -0.64), (sx * 0.156, 0.38, -0.675), 0.028, "black", 8)
        rod("body", (sx * 0.165, 0.76, -0.47), (sx * 0.165, 0.78, -0.45), 0.02, "black", 6)
        cyl("body", (sx * 0.178, 0.60, -0.55), 1, 0.014, 0.12, 8, "black")
        # Foot rests and their hangers, the pillion's rests, the lever's linkage
        box("body", (min(sx * 0.12, sx * 0.15), 0.31, -0.18), (max(sx * 0.12, sx * 0.15), 0.40, -0.06), "alu")
        rod("body", (sx * 0.15, 0.36, -0.12), (sx * 0.27, 0.36, -0.12), 0.012, "steel", 6)
        box("body", (min(sx * 0.27, sx * 0.33), 0.345, -0.15), (max(sx * 0.27, sx * 0.33), 0.378, -0.08), "rubber")
        rod("body", (sx * 0.14, 0.44, -0.58), (sx * 0.26, 0.44, -0.60), 0.010, "steel", 6)
        box("body", (min(sx * 0.26, sx * 0.30), 0.43, -0.64), (max(sx * 0.26, sx * 0.30), 0.455, -0.57), "rubber")
    # The steering head, a cross tube behind the engine, a stay under the tank
    cyl("body", (0.0, 0.93, 0.47), 1, 0.034, 0.12, 12, "black")
    rod("body", (-0.11, 0.78, -0.42), (0.11, 0.78, -0.42), 0.012, "black", 6)
    rod("body", (-0.10, 0.84, 0.30), (0.10, 0.84, 0.30), 0.012, "black", 6)
    # Rear mudguard, number plate on its bracket, grab rail, the side stand
    tube("body", [(-0.58, 0.075, 0.655, 0.67), (-0.78, 0.075, 0.665, 0.68), (-0.92, 0.075, 0.60, 0.615), (-1.00, 0.07, 0.52, 0.535)], "black", 0.2, False)
    rod("body", (0.0, 0.62, -0.84), (0.0, 0.56, -1.00), 0.012, "black", 6)
    box("body", (-0.075, 0.46, -1.004), (0.075, 0.60, -0.994), "black")
    zquad("body", -0.065, 0.065, 0.465, 0.595, -1.0065, BIKE["plate"], -1)
    for sx in (1, -1):
        rod("body", (sx * 0.14, 0.835, -0.30), (sx * 0.14, 0.86, -0.80), 0.010, "chrome", 6)
    rod("body", (0.14, 0.86, -0.80), (-0.14, 0.86, -0.80), 0.010, "chrome", 6)
    rod("body", (0.10, 0.36, -0.10), (0.30, 0.06, -0.14), 0.010, "steel", 6)
    cyl("body", (0.30, 0.055, -0.14), 1, 0.026, 0.012, 8, "rubber")
    # The final drive: sprockets, the chain's runs and its guard, the sprocket cover
    sprocket(0.135, R, zr, 0.088, 36)
    sprocket(0.135, 0.34, -0.26, 0.036, 15)
    chain_run(0.135, (R + 0.088, zr), (0.34 + 0.036, -0.26), 20)
    chain_run(0.135, (R - 0.088, zr), (0.34 - 0.036, -0.26), 20)
    box("body", (0.126, R + 0.098, zr + 0.02), (0.146, R + 0.112, -0.24), "black")
    cyl("body", (0.17, 0.34, -0.26), 0, 0.058, 0.03, 14, "dark_steel")
    cyl("body", (0.17, 0.34, -0.26), 0, 0.044, 0.034, 12, "alu")


def engine_bike(v):
    A = BIKE
    # Crankcase halves with their covers: the alternator behind the sprocket on the left, the clutch on the right
    box("body", (-0.19, 0.22, -0.25), (0.19, 0.42, 0.23), "alu", mats={"x+": A["case"], "x-": A["case"]})
    box("body", (-0.15, 0.17, -0.12), (0.15, 0.22, 0.20), "dark_steel")
    cyl("body", (-0.205, 0.31, -0.13), 0, 0.105, 0.04, 20, "alu")
    cyl("body", (-0.215, 0.31, -0.13), 0, 0.075, 0.02, 16, "dark_steel")
    cyl("body", (-0.225, 0.31, -0.13), 0, 0.02, 0.012, 8, "chrome")
    for i in range(8):
        a = i * math.pi / 4
        cyl("body", (-0.212, 0.31 + 0.092 * math.sin(a), -0.13 + 0.092 * math.cos(a)), 0, 0.007, 0.014, 6, "steel")
    cyl("body", (0.205, 0.31, 0.04), 0, 0.075, 0.04, 18, "alu")
    cyl("body", (0.215, 0.31, 0.04), 0, 0.04, 0.02, 12, "dark_steel")
    cyl("body", (0.0, 0.265, 0.27), 2, 0.042, 0.10, 12, "black")
    cyl("body", (0.0, 0.265, 0.325), 2, 0.047, 0.012, 12, "steel")
    # Four finned barrels and the finned head on them, the cam cover, the spark plug caps and leads
    for k, x in enumerate((-0.135, -0.045, 0.045, 0.135)):
        box("body", (x - 0.043, 0.42, 0.00), (x + 0.043, 0.60, 0.20), "dark_steel")
        for j in range(8):
            y = 0.425 + j * 0.022
            box("body", (x - 0.046, y, -0.008), (x + 0.046, y + 0.010, 0.208), "alu" if j % 2 else "black")
        box("body", (x - 0.044, 0.60, 0.00), (x + 0.044, 0.72, 0.20), "dark_steel")
        for j in range(5):
            y = 0.605 + j * 0.022
            box("body", (x - 0.047, y, -0.008), (x + 0.047, y + 0.009, 0.208), "black")
        cyl("body", (x, 0.755, 0.02 + 0.0), 1, 0.012, 0.04, 8, "black")
        rod("body", (x, 0.775, 0.02), (x * 1.15, 0.84, -0.04), 0.004, "black", 4)
        box("body", (x - 0.014, 0.52, 0.205), (x + 0.014, 0.60, 0.225), "steel")
    box("body", (-0.19, 0.72, 0.03), (0.19, 0.762, 0.18), "alu", mats={"y+": A["fins"]})
    for k in range(6):
        cyl("body", (-0.17 + 0.068 * k, 0.766, 0.04), 1, 0.008, 0.008, 6, "steel")
        cyl("body", (-0.17 + 0.068 * k, 0.766, 0.17), 1, 0.008, 0.008, 6, "steel")
    # Carburettors behind the barrels with the rubber manifolds, throttle linkage, cables
    for x in (-0.135, -0.045, 0.045, 0.135):
        cyl("body", (x, 0.60, -0.06), 2, 0.032, 0.10, 10, "alu")
        cyl("body", (x, 0.60, -0.015), 2, 0.026, 0.05, 8, "rubber")
        cyl("body", (x, 0.58, -0.13), 2, 0.034, 0.05, 10, "black")
        cyl("body", (x, 0.52, -0.06), 1, 0.014, 0.05, 6, "dark_steel")
    rod("body", (-0.17, 0.66, -0.06), (0.17, 0.66, -0.06), 0.006, "steel", 5)
    box("body", (-0.17, 0.52, -0.24), (0.17, 0.74, -0.14), "black")
    box("body", (-0.15, 0.74, -0.22), (0.15, 0.76, -0.06), "black")
    rod("body", (0.17, 0.66, -0.06), (0.10, 0.90, 0.40), 0.004, "black", 4)
    # Oil pan, gearbox shaft and the shift lever on the left, the brake pedal on the right
    box("body", (-0.12, 0.185, -0.20), (0.12, 0.22, 0.12), "dark_steel")
    rod("body", (0.19, 0.30, -0.08), (0.29, 0.32, -0.14), 0.010, "steel", 5)
    box("body", (0.27, 0.31, -0.17), (0.32, 0.335, -0.12), "rubber")
    rod("body", (-0.19, 0.31, -0.10), (-0.29, 0.30, -0.18), 0.010, "steel", 5)
    box("body", (-0.34, 0.29, -0.22), (-0.28, 0.315, -0.15), "rubber")


def exhaust_bike(v):
    # Four headers from the head's flanges, joined at a collector, one long silencer on the right with its heat shield
    for i, x in enumerate((-0.135, -0.045, 0.045, 0.135)):
        cyl("body", (x, 0.575, 0.222), 2, 0.026, 0.014, 10, "steel")
        rod("body", (x, 0.575, 0.225), (x, 0.50, 0.29), 0.0175, "chrome", 8)
        rod("body", (x, 0.50, 0.29), (x * 0.5 - 0.09, 0.30, 0.26), 0.0175, "chrome", 8)
        rod("body", (x * 0.5 - 0.09, 0.30, 0.26), (-0.17 + i * 0.012, 0.26, 0.19), 0.0175, "chrome", 8)
    cyl("body", (-0.19, 0.26, 0.12), 2, 0.042, 0.14, 12, "chrome")
    rod("body", (-0.19, 0.26, 0.05), (-0.20, 0.265, 0.0), 0.034, "chrome", 8)
    exhaust_pipe(v, -0.98, x=-0.20, y=0.265, r=0.045)
    box("exhaust", (-0.275, 0.30, -0.80), (-0.245, 0.33, -0.40), "black")
    rod("body", (-0.20, 0.33, -0.50), (-0.20, 0.44, -0.42), 0.008, "steel", 5)
    rod("body", (-0.20, 0.33, -0.80), (-0.18, 0.44, -0.58), 0.008, "steel", 5)
    cyl("body", (-0.20, 0.265, -0.98), 2, 0.056, 0.02, 12, "black")
    cyl("body", (-0.20, 0.265, -0.992), 2, 0.034, 0.008, 10, "dark_steel")


def tank_bike(v):
    A = BIKE
    tube("body", [(0.56, 0.07, 0.86, 0.945), (0.44, 0.125, 0.80, 0.985), (0.22, 0.16, 0.775, 1.00), (0.02, 0.15, 0.775, 0.975), (-0.10, 0.12, 0.78, 0.94)])
    tube("body", [(-0.06, 0.125, 0.775, 0.835), (-0.30, 0.165, 0.755, 0.84), (-0.62, 0.155, 0.775, 0.855), (-0.80, 0.105, 0.80, 0.86)], "bike_seat", 0.3)
    tube("body", [(-0.60, 0.115, 0.72, 0.80), (-0.82, 0.095, 0.72, 0.83), (-1.00, 0.070, 0.70, 0.80)], "paint")
    # Seat stitching down the top of the rider's seat and the pillion's
    top = [(-0.06, 0.835), (-0.30, 0.84), (-0.62, 0.855), (-0.80, 0.86)]
    for (za, ya), (zb, yb) in zip(top, top[1:]):
        ua, ub = (-0.06 - za) / 0.74, (-0.06 - zb) / 0.74
        hwa, hwb = 0.10 + 0.02 * (-za) / 0.7, 0.10 + 0.02 * (-zb) / 0.7
        Q("body", [V(-hwa, ya + 0.003, za), V(hwa, ya + 0.003, za), V(hwb, yb + 0.003, zb), V(-hwb, yb + 0.003, zb)],
          [A["seat"].uv(0, 1 - ua), A["seat"].uv(1, 1 - ua), A["seat"].uv(1, 1 - ub), A["seat"].uv(0, 1 - ub)], (0, 1, 0))
    # Filler cap and its lock, knee pads, the petcock and its lever, the tank's seam
    cyl("body", (0.0, 1.003, 0.20), 1, 0.045, 0.010, 14, "chrome")
    cyl("body", (0.0, 1.010, 0.20), 1, 0.012, 0.006, 8, "black")
    for sx in (1, -1):
        hw = tank_hw(0.12) + 0.004
        box("body", (min(sx * hw, sx * (hw + 0.012)), 0.81, -0.08), (max(sx * hw, sx * (hw + 0.012)), 0.86, 0.02), "bike_rubber")
        rod("body", (sx * 0.14, 0.80, 0.07), (sx * 0.19, 0.80, 0.07), 0.009, "chrome", 6)
        rod("body", (sx * 0.19, 0.80, 0.07), (sx * 0.20, 0.76, 0.02), 0.005, "black", 4)
        # Side covers with the badge, the battery and tool boxes behind them
        box("body", (min(sx * 0.115, sx * 0.17), 0.52, -0.52), (max(sx * 0.115, sx * 0.17), 0.76, -0.10), "paint")
        for k in range(4):
            box("body", (min(sx * 0.17, sx * 0.176), 0.56 + 0.04 * k, -0.48), (max(sx * 0.17, sx * 0.176), 0.58 + 0.04 * k, -0.20), "black")
        z0, z1, y0, y1 = 0.40, 0.06, 0.870, 0.930
        n = 10
        for i in range(n):
            za, zb = z0 + (z1 - z0) * i / n, z0 + (z1 - z0) * (i + 1) / n
            ua, ub = (i / n, (i + 1) / n) if sx > 0 else (1 - i / n, 1 - (i + 1) / n)
            xa, xb = sx * (tank_hw(za) + 0.004), sx * (tank_hw(zb) + 0.004)
            Q("body", [V(xa, y0, za), V(xb, y0, zb), V(xb, y1, zb), V(xa, y1, za)],
              [A["honda"].uv(ua, 0), A["honda"].uv(ub, 0), A["honda"].uv(ub, 1), A["honda"].uv(ua, 1)], (sx, 0, 0))
        for name, (za, zb, ya, yb) in (("cb", (-0.14, -0.40, 0.60, 0.68)), ("four", (-0.14, -0.40, 0.55, 0.585))):
            c = A[name].corners()
            Q("body", [V(sx * 0.178, ya, za), V(sx * 0.178, ya, zb), V(sx * 0.178, yb, zb), V(sx * 0.178, yb, za)], c if sx > 0 else [c[1], c[0], c[3], c[2]], (sx, 0, 0))
    # Tail unit: a lamp lens in its housing and the reflector
    box("body", (-0.075, 0.69, -1.0), (0.075, 0.775, -0.93), "black")
    lamp("brake", 0.0, 0.065, 0.70, 0.765, -1.003, A["lens_tail"], -1)
    zquad("body", -0.03, 0.03, 0.665, 0.69, -1.004, "bike_red", -1)


def lights_bike(v):
    A = BIKE
    # Headlamp, front indicators and clocks hang on the fork and turn with it
    with on_fork():
        cyl("body", (0.0, 0.93, 0.635), 2, 0.100, 0.14, 16, "black", caps=False)
        cyl("body", (0.0, 0.93, 0.708), 2, 0.108, 0.026, 18, "chrome", caps=False)
        zquad("body", -0.092, 0.092, 0.838, 1.022, 0.7015, A["lens"], 1)
        for name, col in OVERLAYS["head"]:
            zquad(name, -0.092, 0.092, 0.838, 1.022, 0.7065, RGLOW[col], 1)
        single_beam(0.0, 0.93, 0.72)
        for sx in (1, -1):
            rod("body", (sx * 0.095, 0.93, 0.62), (sx * 0.125, 0.93, 0.54), 0.012, "black", 6)
            rod("body", (sx * 0.19, 1.04, 0.45), (sx * 0.23, 0.92, 0.60), 0.007, "black", 5)
            cyl("body", (sx * 0.23, 0.915, 0.603), 2, 0.034, 0.05, 10, "black")
            lamp("ind", 0.20, 0.26, 0.885, 0.945, 0.628, A["lens_ind"], 1, round_=True, sides=(sx,))
        # The clocks in their pods, on the fork bridge in front of the bars
        cluster_944(V(0.0, 1.03, 0.545), 26.0, (A["clocks"], A["clocks_lit"]), CLOCKS, 0.085, 0.04, A["hub"], needle={"speed": (0.034, 0.0028), "rpm": (0.034, 0.0028), "fuel": (0.012, 0.002), "temp": (0.012, 0.002)})
        box("body", (-0.09, 0.97, 0.51), (0.09, 1.01, 0.58), "black", skip=("z-",))
        box("body", (-0.09, 1.068, 0.525), (0.09, 1.082, 0.595), "black")
    for sx in (1, -1):
        rod("body", (sx * 0.08, 0.76, -0.98), (sx * 0.14, 0.74, -1.00), 0.007, "black", 5)
        cyl("body", (sx * 0.14, 0.74, -1.0), 2, 0.026, 0.04, 10, "black")
        lamp("ind", 0.13, 0.18, 0.715, 0.765, -1.021, A["lens_ind"], -1, round_=True, sides=(sx,))
    # Mirrors on stalks above the bars: oval housings
    for sx, name in ((1, "mirror_l"), (-1, "mirror_r")):
        rod(name, (sx * 0.30, 1.06, 0.44), (sx * 0.37, 1.14, 0.40), 0.007, "black", 5)
        box(name, (min(sx * 0.33, sx * 0.41), 1.13, 0.36), (max(sx * 0.33, sx * 0.41), 1.19, 0.41), "black", skip=("z-",))
        cyl(name, (sx * 0.37, 1.16, 0.385), 2, 0.046, 0.028, 12, "black")
        xa, xb = sx * 0.405, sx * 0.335
        Q(name + "_glass", [V(xa, 1.137, 0.357), V(xb, 1.137, 0.357), V(xb, 1.183, 0.357), V(xa, 1.183, 0.357)],
          [P_MIRROR.uv(0, 0), P_MIRROR.uv(1, 0), P_MIRROR.uv(1, 1), P_MIRROR.uv(0, 1)], (0, 0, -1))
    ANCH["kmh_max"] = 200.0
    ANCH["rpm_max"] = 10000.0
    # The rear brake pedal on the right, hinged where it leaves the frame; the car's other controls have nothing to move here
    ANCH["pedal_brake_pivot"] = (-0.14, 0.355, -0.30)
    box("pedal_brake", (-0.007, -0.007, 0.0), (0.007, 0.007, 0.22), "steel")
    box("pedal_brake", (-0.04, -0.012, 0.19), (0.008, 0.012, 0.24), "rubber")
    for key in ("gear_pivot", "handbrake_pivot", "pedal_clutch_pivot", "pedal_throttle_pivot"):
        ANCH[key] = (0.0, 0.0, 0.0)
    ANCH["gear_len"] = 0.0
    ANCH["gear_pattern"] = (0.0, 0.0, 0.0)


def steering_bike(v):
    R, zf = v["R"], v["axles"][0]
    XF[0] = to_steering
    try:
        for sx in (1, -1):
            x = sx * 0.10
            # Fork: chrome stanchions under gaiters into the cast sliders, the axle clamp, a caliper's mount
            rod("steering", (x, 0.99, 0.495), (x, 0.60, 0.625), 0.020, "chrome", 10)
            for k in range(5):
                t = 0.18 + 0.12 * k
                cyl("steering", (x, 0.99 - 0.39 * t, 0.495 + 0.13 * t), 1, 0.027, 0.012, 10, "black")
            rod("steering", (x, 0.64, 0.62), (x, R, zf), 0.030, "alu", 10)
            rod("steering", (x, R + 0.06, zf - 0.02), (x, R - 0.03, zf), 0.034, "dark_steel", 8)
            cyl("steering", (sx * 0.115, R, zf), 0, 0.032, 0.014, 10, "alu")
            box("steering", (min(sx * 0.078, sx * 0.115), R + 0.10, zf - 0.07), (max(sx * 0.078, sx * 0.115), R + 0.24, zf - 0.03), "alu")
            # Handlebar, grips, levers, master cylinders, switch blocks, the bar-end weights
            rod("steering", (sx * 0.02, 1.00, 0.48), (sx * 0.15, 1.06, 0.47), 0.011, "black", 6)
            rod("steering", (sx * 0.15, 1.06, 0.47), (sx * 0.34, 1.05, 0.40), 0.011, "black", 6)
            cyl("steering", (sx * 0.31, 1.052, 0.415), 0, 0.019, 0.13, 10, "rubber")
            cyl("steering", (sx * 0.375, 1.047, 0.390), 0, 0.012, 0.012, 8, "steel")
            rod("steering", (sx * 0.24, 1.05, 0.44), (sx * 0.36, 1.045, 0.54), 0.006, "black", 5)
            cyl("steering", (sx * 0.36, 1.045, 0.545), 1, 0.012, 0.014, 8, "steel")
            box("steering", (min(sx * 0.16, sx * 0.22), 1.045, 0.43), (max(sx * 0.16, sx * 0.22), 1.085, 0.49), "black")
            box("steering", (min(sx * 0.16, sx * 0.22), 1.0, 0.43), (max(sx * 0.16, sx * 0.22), 1.045, 0.46), "black")
            for dx in (0.0, 0.025):
                cyl("steering", (sx * (0.18 + dx), 1.087, 0.46), 1, 0.008, 0.006, 6, "bike_red")
            rod("steering", (sx * 0.14, 1.07, 0.47), (sx * 0.07, 1.08, 0.60), 0.003, "black", 4)
            cyl("steering", (sx * 0.07, 1.03, 0.58), 1, 0.048, 0.06, 12, "black", cap_mat="white")
            # Brake hose from the right-hand master cylinder to the caliper
        rod("steering", (-0.20, 1.04, 0.45), (-0.16, 0.80, 0.58), 0.006, "black", 5)
        rod("steering", (-0.16, 0.80, 0.58), (-0.10, 0.40, zf - 0.02), 0.006, "black", 5)
        box("steering", (-0.115, 0.955, 0.455), (0.115, 0.995, 0.545), "alu")
        box("steering", (-0.115, 0.645, 0.60), (0.115, 0.67, 0.645), "alu")
        cyl("steering", (0.0, 0.975, 0.50), 1, 0.012, 0.07, 8, "steel")
        sections = []
        for t in (165, 140, 115, 90, 65, 40, 22):
            sections.append((zf + 0.345 * math.cos(math.radians(t)), 0.07, R + 0.345 * math.sin(math.radians(t)) - 0.006, R + 0.345 * math.sin(math.radians(t)) + 0.006))
        tube("steering", sections, "chrome", 0.2, False)
        for sx in (1, -1):
            rod("steering", (sx * 0.095, R + 0.30, zf + 0.04), (sx * 0.095, R + 0.30, zf - 0.07), 0.009, "steel", 5)
        rod("steering", (-0.095, 0.62, zf - 0.07), (0.095, 0.62, zf - 0.07), 0.008, "steel", 5)
    finally:
        XF[0] = None
    ANCH["steering"] = HEAD
    ANCH["steering_tilt"] = RAKE


def build_bike(v):
    R, zf, zr = v["R"], v["axles"][0], v["axles"][1]
    A = v["_A"]
    kw = dict(tread=v["tread"], dish=0.10, rr=R * 0.62, polar_wall=True, brake_tex=v["brake_tex"])
    build_wheel("wheel", R, 0.11, v["wheel"], **kw)
    build_wheel("wheel_bare", R, 0.11, v["wheel"], tyre=False, **kw)
    build_wheel("tyre", R, 0.11, v["wheel"], rim=False, **kw)
    build_wheel("wheel_rear", R, 0.145, A["wheel_rear"], **kw)
    brake_bike()
    ANCH["wheels"] = [(0.001, R, zf), (-0.001, R, zf), (0.001, R, zr), (-0.001, R, zr)]
    ANCH["wheel_radius"] = R
    frame_bike(v)
    engine_bike(v)
    exhaust_bike(v)
    tank_bike(v)
    lights_bike(v)
    steering_bike(v)
    return None


def bike_entry():
    return dict(
        id="motorbike", build=build_bike, art=art_bike, atlas=ATLAS2, views=VIEWS_BIKE,
        name="Honda CB750", name_ru="Honda CB750",
        tip="0.75 l inline four · 73 PS · 5-speed, leans into corners; rider and pillion", tip_ru="0,75 л рядная «четвёрка» · 73 л.с. · 5 передач, наклоняется в поворотах; водитель и пассажир",
        W=0.2, sill=0.2, R=0.31, tw=0.12, track=0.04, axles=[0.73, -0.73], roof=[(0.6, 1.0), (0.5, 1.2), (-0.5, 1.2), (-0.6, 1.0)],
        seats=[(0.0, 0.84, -0.10), (0.0, 0.855, -0.66)],
        kmh_max=200, rpm_max=10000,
        spec=dict(mass=250, idle=1100, redline=9000, curve=[[0, 35], [1200, 48], [3000, 58], [5000, 63], [7000, 64], [8500, 58], [9000, 50], [9800, 25]],
                  ratios=[2.55, 1.82, 1.42, 1.15, 0.95], reverse=2.6, final_drive=5.7, tire=0.31, cd_a=0.42, turn=2.8,
                  drive="rear", share=0.65, tank=18, color=0xB81C20, trunk=1, litres=0.75, diesel=False, tough=0.6, box=(0.8, 1.25),
                  nose=1.10, half_width=0.42,
                  extra=dict(bike=True, roll_pivot=0.5, headroom=2.4)))
