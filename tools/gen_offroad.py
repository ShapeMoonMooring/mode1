#!/usr/bin/env python3
"""
The off-roader. gen_fleet.py imports this after its own FLEET, as it does gen_newvehicles.py and gen_emergency.py,
and lends it its helpers (loft, box, cyl, rod, side_strip, cabin_fleet ...).

  g_wagon      Mercedes-Benz G 500 4x4² (W463), 4.0 l V8 biturbo on portal axles

What it has that the rest of the fleet does not is drawn as parts of their own, which the renderer moves:

  axle_0, axle_1     the rigid portal axles with their springs and twin dampers. Each swings about the middle of its
                     own beam as its two wheels ride the ground, and the wheels lean with it.
  lt_lock_1..3       the lamps of the three differential-lock switches on the dashboard, lit one after another
                     (centre, rear, front) as the locks go in.

+x is the car's left.
"""
import math

_G = {}
GW = {}                   # the G's art
PORTAL = 0.11             # how far the axle beam runs above the wheel centres
SPARE_Y = 1.36


def hp(*a, **k):
    return _G["G"].hp(*a, **k)


def _borrow(G):
    _G["G"] = G
    globals().update({k: v for k, v in vars(G).items() if not k.startswith("__") and k not in globals()})


VIEWS_G = {
    "nose": ((1.9, 1.6, 4.9), (0.1, 1.15, 2.2), 32, 0.0),
    "front34": ((3.9, 2.0, 5.0), (0, 1.2, 0.4), 36, 0.0),
    "rear34": ((-3.6, 2.2, -5.4), (0, 1.2, -0.6), 36, 0.0),
    "tail": ((-1.2, 1.5, -5.0), (0, 1.2, -2.2), 32, 0.0),
    "side": ((6.4, 1.2, 0.0), (0, 1.15, 0.0), 30, 0.0),
    "top": ((0.01, 8.5, 0.0), (0, 0.5, 0.0), 32, 0.0),
    "wheel": ((3.2, 0.5, 1.5), (0.8, 0.46, 1.5), 22, 0.0),
    "axle_f": ((0.9, 0.22, 4.2), (0.0, 0.55, 1.5), 40, 0.0),
    "under": ((2.2, 0.10, -3.9), (0, 0.5, -1.0), 55, 0.0),
    "dash": ((0.42, 1.93, 0.02), (0.0, 1.50, 0.8), 62, 0.0),
    "locks": ((0.20, 1.70, 0.25), (0.0, 1.42, 0.76), 40, 0.0),
    "cabin_r": ((0.42, 1.82, 0.0), (-1.0, 1.3, 0.3), 70, 0.0),
    "rearseat": ((0.0, 1.85, 0.25), (0.0, 1.2, -1.0), 70, 0.0),
    "load": ((0.0, 1.95, -0.7), (0.0, 1.1, -2.1), 70, 0.0),
}


def wheel_g(k=3):
    """A 22-inch alloy of five twin spokes, machined on its face, out to the tyre's edge (96 units across)."""
    p = hp(96, 96, (0, 0, 0, 0), k)
    p.post = ca.wheel_post
    d = p.d
    c = 48.0
    rr = 48 * 0.63
    d.ellipse([0, 0, 95, 95], fill=(24, 24, 25, 255))
    ro = (48 + rr) / 2 + 2.0
    arc_text(p, c, c, ro, "PIRELLI SCORPION ATR · 325/55 R 22 · M+S", 3.2, (96, 96, 100, 255), -170, 5.8 * 43.4 / ro)
    circ(d, c, c, rr + 1.6, fill=(36, 36, 38, 255))
    circ(d, c, c, rr, fill=(206, 210, 216, 255))
    circ(d, c, c, rr - 1.2, fill=(52, 54, 58, 255))
    circ(d, c, c, rr - 2.6, fill=(0, 0, 0, 0))
    dark, face_, edge_ = (40, 42, 46, 255), (196, 200, 206, 255), (120, 124, 130, 255)
    for i in range(5):
        a = i * 2 * math.pi / 5
        for da in (-0.20, 0.20):
            # Each spoke of a pair leans towards its twin as it nears the hub
            a0, a1 = a + da * 0.55, a + da
            for half, col in ((2.3, dark), (1.5, face_)):
                poly = []
                for r_, ang, s in ((7.0, a0, -1), (rr - 1.8, a1, -1), (rr - 1.8, a1, 1), (7.0, a0, 1)):
                    px, py = c + r_ * math.sin(ang), c - r_ * math.cos(ang)
                    poly.append((px + s * half * math.cos(ang), py + s * half * math.sin(ang)))
                d.polygon(poly, fill=col)
            d.line([c + 8.0 * math.sin(a0), c - 8.0 * math.cos(a0), c + (rr - 2.4) * math.sin(a1), c - (rr - 2.4) * math.cos(a1)], fill=edge_, width=0.3)
    circ(d, c, c, 10.0, fill=dark)
    circ(d, c, c, 8.6, fill=face_)
    for i in range(5):
        a = i * 2 * math.pi / 5 + math.pi / 5
        circ(d, c + 6.6 * math.sin(a), c - 6.6 * math.cos(a), 0.9, fill=(30, 30, 32, 255))
    circ(d, c, c, 4.2, fill=(20, 20, 22, 255), outline=(226, 230, 234, 255), width=0.4)
    star(d, c, c, 3.4, (226, 230, 234, 255), 1)
    return p.commit()


def art_g(v):
    A = GW
    for name, col in (("g_red", (188, 30, 32, 255)), ("g_carbon", (30, 31, 34, 255)), ("g_led", (236, 240, 246, 255))):
        swatch(name, col)
    A["wheel"] = v["wheel"] = wheel_g()
    v["tread"] = tread_art(mud=True)
    v["brake_tex"] = well_art()
    ART["rotor_g"] = rotor_art(30, 5)
    ART["caliper_g"] = caliper_art("AMG")
    # Grille, 72 x 36 cm: three twin louvres in a bright frame, the star in its ring standing in front
    g = hp(72, 36, (14, 14, 16, 255), 3)
    for x in np.arange(2.0, 71, 2.2):
        g.d.line([x, 2, x, 34], fill=(40, 42, 46, 255), width=0.3)
    for y in (8.0, 18.0, 28.0):
        g.d.rectangle([2.5, y - 1.9, 69.5, y - 0.5], fill=(214, 218, 224, 255))
        g.d.rectangle([2.5, y + 0.5, 69.5, y + 1.9], fill=(170, 174, 180, 255))
    g.d.rectangle([0, 0, 71, 35], outline=(206, 210, 216, 255), width=1.6)
    circ(g.d, 36, 18, 9.2, fill=(14, 14, 16, 255), outline=(222, 226, 232, 255), width=1.1)
    star(g.d, 36, 18, 8.4, (222, 226, 232, 255), 3)
    g.post = ca.relief
    A["grille"] = g.commit()
    # Headlamp, 22 cm: a projector inside a ring of daytime LEDs
    h = hp(22, 22, (0, 0, 0, 0), 6)
    circ(h.d, 11, 11, 10.9, fill=(26, 26, 28, 255))
    circ(h.d, 11, 11, 10.0, fill=(238, 242, 248, 255))
    circ(h.d, 11, 11, 8.6, fill=(40, 42, 46, 255))
    circ(h.d, 11, 11, 7.8, fill=(176, 182, 190, 255))
    circ(h.d, 11, 11, 5.2, fill=(60, 64, 70, 255), outline=(214, 218, 224, 255), width=0.5)
    circ(h.d, 11, 11, 3.8, fill=(232, 238, 246, 255))
    circ(h.d, 9.8, 9.8, 1.2, fill=(255, 255, 255, 255))
    A["head"] = h.commit()
    A["amber"] = lens_art(12, 5, (236, 148, 34, 255), "facet")
    A["drl"] = lens_art(20, 3, (236, 240, 246, 255), "rib")
    A["tail_red"] = lens_art(14, 7, (176, 22, 24, 255), "rib")
    A["tail_amber"] = lens_art(8, 7, (232, 140, 30, 255), "rib")
    A["tail_white"] = lens_art(6, 7, (232, 232, 226, 255), "rib")
    A["stop"] = lens_art(24, 2, (176, 22, 24, 255), "rib")
    A["bar"] = lens_art(96, 4, (236, 240, 246, 255), "facet")
    A["plate_f"] = plate_art("S GW 4242", band=(26, 60, 150, 255))
    A["plate_r"] = plate_art("S GW 4242", band=(26, 60, 150, 255))
    A["g500"] = txt_panel("G 500", 22, 6, 5.0, (222, 226, 232, 255), k=8)
    A["sq"] = txt_panel("4x4²", 20, 7, 6.0, (222, 226, 232, 255), k=8)
    A["v8"] = txt_panel("V8 BITURBO", 26, 4, 3.0, (222, 226, 232, 255), k=8)
    A["vent"] = strip_art(34, 8, (16, 16, 18, 255), (70, 72, 76, 255), 1.6, (150, 154, 160, 255), k=4, across=True)
    A["skid"] = chequer_art(60, 24)
    fl = hp(16, 16, (0, 0, 0, 0), 6)
    fl.d.rectangle([0.4, 0.4, 15.6, 15.6], outline=(20, 20, 22, 255), width=0.5)
    fl.d.rectangle([12.6, 6.0, 13.8, 10.0], fill=(20, 20, 22, 255))
    A["flap"] = fl.commit()
    # Spare-wheel cover, 70 cm: a stainless ring round a black centre with the star
    s = hp(70, 70, (0, 0, 0, 0), 3)
    circ(s.d, 35, 35, 34.8, fill=(196, 200, 206, 255))
    circ(s.d, 35, 35, 33.0, fill=(226, 230, 234, 255))
    circ(s.d, 35, 35, 29.5, fill=(150, 154, 160, 255))
    circ(s.d, 35, 35, 28.6, fill=(20, 20, 22, 255))
    circ(s.d, 35, 35, 9.0, outline=(214, 218, 224, 255), width=0.9)
    star(s.d, 35, 35, 8.4, (214, 218, 224, 255), 2)
    A["cover"] = s.commit()
    # A differential-lock switch: its symbol and number on a black key, 4 x 3 cm
    for n in (1, 2, 3):
        for lit in (False, True):
            b = hp(8, 6, (16, 16, 18, 255), 16)
            col = (255, 196, 40, 255) if lit else (170, 150, 80, 255)
            b.d.rectangle([0, 0, 7, 5], outline=(70, 72, 76, 255), width=0.25)
            b.d.rectangle([0.7, 0.7, 7.3, 1.5], fill=(255, 150, 20, 255) if lit else (70, 44, 14, 255))
            b.d.line([2.0, 3.6, 6.0, 3.6], fill=col, width=0.25)
            for x in (2.0, 6.0):
                b.d.rectangle([x - 0.35, 2.7, x + 0.35, 4.5], fill=col)
            circ(b.d, 4.0, 3.6, 0.75, outline=col, width=0.22)
            ptext(b, 4.0, 3.6, str(n), 1.0, col)
            A["lock%d%s" % (n, "_lit" if lit else "")] = b.commit()
    cabin_art(A, dict(brand="MERCEDES-BENZ", horn_size=1.3, dash=(26, 26, 28), card=(40, 40, 43), cloth=(34, 34, 37), cloth2=(150, 30, 32), carpet=(22, 22, 24),
                      head=(46, 46, 49), kmh=["0", "40", "80", "120", "160", "200", "240", "280"], rpm=["0", "10", "20", "30", "40", "50", "60", "70"], red=6,
                      vents="round", radio="COMAND  NAVI", seat="pleat", doors=(96, 86), switches=("ESP", "PTS", "ECO"),
                      rubber_mat=True, bright_trim=True, k=2, seed=93,
                      gates={"1": (2.7, 1.9), "3": (5.0, 1.9), "5": (7.3, 1.9), "2": (2.7, 8.1), "4": (5.0, 8.1), "R": (1.2, 5.0)}))


def brake_g():
    brake_944(0.50, "rotor_g", "caliper_g", "g_red")


def portal_axle(k, z, track, R, front, top):
    """
    A rigid portal axle in the car's own coordinates: the beam above the wheel centres, a gear case at each end
    stepping down to the hub, the differential, a coil spring and two dampers a side, the arms that locate it.
    """
    part = "axle_%d" % k
    y = R + PORTAL
    sg = 1 if front else -1
    cyl(part, (0, y, z), 0, 0.058, 2 * track - 0.46, 10, "dark_steel", caps=False)
    # The differential sits to the left of centre, its cover facing away from the propshaft
    cyl(part, (0.14, y, z), 2, 0.165, 0.26, 12, "dark_steel")
    cyl(part, (0.14, y, z + sg * 0.14), 2, 0.12, 0.03, 12, "steel")
    cyl(part, (0.14, y, z - sg * 0.19), 2, 0.07, 0.12, 8, "dark_steel")
    # Stone guard under the differential
    Q(part, [V(-0.06, y - 0.185, z + 0.20), V(0.34, y - 0.185, z + 0.20), V(0.34, y - 0.185, z - 0.20), V(-0.06, y - 0.185, z - 0.20)], GW["skid"].corners(), (0, -1, 0))
    for sx in (1, -1):
        x_in, x_out = sx * (track - 0.30), sx * (track - 0.19)
        xa, xb = sorted((x_in, x_out))
        # Portal gear case: the drive comes in at the top and goes out to the wheel at the bottom
        box(part, (xa, R - 0.105, z - 0.10), (xb, y + 0.095, z + 0.10), "steel")
        cyl(part, (sx * (track - 0.245), y, z), 0, 0.105, 0.13, 10, "steel")
        cyl(part, (sx * (track - 0.245), R, z), 0, 0.105, 0.13, 10, "steel")
        cyl(part, (sx * (track - 0.15), R, z), 0, 0.06, 0.10, 8, "dark_steel", caps=False)
        # Coil spring inboard of the case, a damper before and behind it
        coil_spring(sx * 0.50, y + 0.05, top + 0.36, z, r=0.072, part=part)
        box(part, (sx * 0.50 - 0.09, y + 0.03, z - 0.09), (sx * 0.50 + 0.09, y + 0.06, z + 0.09), "dark_steel")
        for dz in (-0.15, 0.15):
            a, b = (sx * 0.60, y - 0.02, z + dz), (sx * 0.55, top + 0.34, z + dz * 1.15)
            rod(part, a, b, 0.016, "chrome", 6)
            m = V(*a) + (V(*b) - V(*a)) * 0.42
            rod(part, a, tuple(m), 0.034, "g_red", 8)
            # The remote reservoir strapped to the damper body
            rod(part, (a[0] + sx * 0.05, a[1] + 0.05, a[2]), (m[0] + sx * 0.05, m[1], m[2]), 0.02, "steel", 6)
        # Trailing arm back (or forward) to the frame
        rod(part, (sx * 0.44, y - 0.04, z), (sx * 0.38, top - 0.10, z - sg * 0.86), 0.03, "dark_steel", 6)
    # Panhard rod across the car; the front axle has its track rod and steering damper too
    rod(part, (0.62, y + 0.02, z - sg * 0.13), (-0.40, top - 0.06, z - sg * 0.13), 0.02, "dark_steel", 6)
    if front:
        rod(part, (track - 0.26, R - 0.02, z - 0.17), (-(track - 0.26), R - 0.02, z - 0.17), 0.016, "steel", 6)
        rod(part, (0.30, R - 0.02, z - 0.19), (-0.22, R - 0.02, z - 0.19), 0.028, "g_red", 8)
    ANCH["axle_%d" % k] = (0.0, y, z)


def wheels_portal(v):
    """The fleet's wheels, without the plain axle tubes drawn under every other vehicle."""
    n = len(parts["body"])
    wheels(v)
    del parts["body"][n:]


def car_g(v):
    B = loft(v)
    v["interior_fn"](v, B)
    screen_and_wipers(v, B)
    mirrors(v, B)
    wheels_portal(v)
    z_cowl = v["roof"][0][0]
    engine_bay(z_cowl + 0.12, B.z_nose - 0.35, v["sill"] + 0.05, ip(B.z_nose - 0.3, v["belt"]) - 0.12)
    details_g(v, B)
    return B


def details_g(v, B):
    """G 500 4x4²: the upright box of 1979 on portal axles, with carbon arch flares, side pipes and the spare on the back door."""
    A = GW
    zn, zt = B.z_nose, B.z_tail
    z_cowl, z_header, z_rh, z_base = [p[0] for p in v["roof"]]
    d0, d1 = v["doors"]
    f = zn + 0.006
    R, track = v["R"], v["track"]
    fa, ra = v["axles"][0], v["axles"][1]
    hood = lambda z, x=0.0: deck_y(B, z, x)

    # Bonnet: the raised centre, washer jets, the vents by the scuttle
    y_b = hood(zn - 0.5)
    box("bonnet", (-0.40, y_b - 0.01, z_cowl + 0.10), (0.40, y_b + 0.035, zn - 0.10), "paint", skip=("y-",))
    for sx in (1, -1):
        cyl("bonnet", (sx * 0.22, hood(z_cowl + 0.2) + 0.04, z_cowl + 0.20), 1, 0.014, 0.012, 6, "black")
        xa, xb = sorted((sx * 0.46, sx * 0.80))
        flat("body", xa, xb, z_cowl + 0.10, z_cowl + 0.18, hood(z_cowl + 0.14, 0.63) + 0.005, A["vent"])
        # Indicators stand on the wing tops, as they have since 1979
        zi0, zi1 = zn - 0.46, zn - 0.24
        yi = hood(zn - 0.35, 0.74) + 0.002
        xa, xb = sorted((sx * 0.69, sx * 0.79))
        box("body", (xa, yi, zi0), (xb, yi + 0.022, zi1), "black")
        box("body", (xa + 0.008, yi + 0.022, zi0 + 0.01), (xb - 0.008, yi + 0.062, zi1 - 0.01), "amber", skip=("y-",), mats={"z+": A["amber"], "z-": A["amber"]})
        box("lt_left" if sx > 0 else "lt_right", (xa + 0.004, yi + 0.022, zi0 + 0.006), (xb - 0.004, yi + 0.066, zi1 - 0.006), "glow_amber", skip=("y-",))

    # Nose: the grille between round lamps, daytime strips under them, the star standing proud
    box("body", (-0.36, 1.00, zn - 0.03), (0.36, 1.34, zn + 0.018), "black", skip=("z-",), mats={"z+": A["grille"]})
    for sx in (1, -1):
        xa, xb = sorted((sx * 0.42, sx * 0.84))
        box("body", (xa, 1.00, zn - 0.01), (xb, 1.34, zn + 0.012), "black", skip=("z-",))
    round_lamp("head", 0.63, 1.20, f + 0.016, 0.11, A["head"], depth=0.05)
    lamp("park", 0.50, 0.78, 1.025, 1.055, f + 0.012, A["drl"])
    beams(0.63, 1.20, f + 0.05, low=10.0, high=24.0)
    side_lamp("ind", lambda z, y: B.skin(z, y) + 0.004, zn - 0.30, zn - 0.38, 1.20, 1.235, A["amber"])
    w = B.width(zn) + 0.01
    fb = bumper("bumper_front", zn, w, 0.74, 0.96, 1, "paint", depth=0.13, wrap=0.22, plate_tex=A["plate_f"])
    # Three intakes in the bumper, the steel guard under it turned back towards the axle
    for x0, x1 in ((-0.26, 0.26), (0.40, 0.76), (-0.76, -0.40)):
        zquad("bumper_front", x0, x1, 0.77, 0.83, fb + 0.004, "black", 1)
    Q("bumper_front", [V(-0.52, 0.745, zn + 0.12), V(0.52, 0.745, zn + 0.12), V(0.46, 0.50, zn - 0.36), V(-0.46, 0.50, zn - 0.36)],
      A["skid"].corners(), (0, -1, 0.5))
    Q("bumper_front", [V(-0.46, 0.50, zn - 0.36), V(0.46, 0.50, zn - 0.36), V(0.52, 0.745, zn + 0.12), V(-0.52, 0.745, zn + 0.12)], MAT["steel"], (0, 1, -0.5))
    for sx in (1, -1):
        cyl("bumper_front", (sx * 0.60, 0.70, zn + 0.10), 2, 0.035, 0.05, 8, "g_red", caps=True)
    # The winch: its fairlead in the middle of the bumper, the hook hanging from it
    box("bumper_front", (-0.13, 0.845, fb - 0.004), (0.13, 0.925, fb + 0.022), "steel")
    box("bumper_front", (-0.10, 0.862, fb + 0.02), (0.10, 0.908, fb + 0.026), "black")
    for x in (-0.115, 0.115):
        cyl("bumper_front", (x, 0.885, fb + 0.024), 1, 0.012, 0.07, 6, "chrome")
    rod("bumper_front", (0.0, 0.885, fb + 0.02), (0.0, 0.83, fb + 0.05), 0.012, "g_red", 6)

    # Flanks: wide carbon flares over the tyres, the rubbing strip at the waist of the doors, the sill, the badges
    for a in B.arches:
        arch_lip(B, a, "g_carbon", 0.085, 0.105)
    side_strip(B, 1.10, 1.17, zn - 0.10, zt + 0.06, "plastic", proud=0.014)
    side_strip(B, 1.125, 1.145, zn - 0.10, zt + 0.06, "chrome", proud=0.017)
    side_strip(B, v["sill"] + 0.005, v["sill"] + 0.09, fa - B.Ra + 0.02, ra + B.Ra - 0.02, "black", proud=0.008)
    side_strip(B, 2.105, 2.135, z_header + 0.02, z_rh - 0.02, "black", proud=0.014)
    for sx in (1, -1):
        side_decal(B, "body", zn - 0.52, zn - 0.86, 1.22, 1.30, A["sq"], sx, proud=0.006)
        side_decal(B, "body", zn - 0.50, zn - 0.88, 1.305, 1.35, A["v8"], sx, proud=0.006)
        # Exposed hinges on the front doors
        for y in (1.20, 1.38):
            x = B.skin(d0, y)
            xa, xb = sorted((sx * x, sx * (x + 0.022)))
            box("body", (xa, y - 0.035, d0 - 0.035), (xb, y + 0.035, d0 + 0.05), "paint")
    side_decal(B, "body", -1.62, -1.78, 1.19, 1.35, A["flap"], -1, proud=0.0062)

    # Roof: the lamp bar over the screen, two load rails
    y_r = roof_y(B, z_header - 0.10, 0.0)
    zb0, zb1 = z_header - 0.16, z_header - 0.04
    box("body", (-0.56, y_r - 0.01, zb0), (0.56, y_r + 0.055, zb1), "g_carbon", skip=("y-",))
    zquad("body", -0.50, 0.50, y_r + 0.006, y_r + 0.046, zb1 + 0.002, A["bar"], 1)
    zquad("lt_high", -0.50, 0.50, y_r + 0.006, y_r + 0.046, zb1 + 0.006, "glow_white", 1)
    uv = [P_BEAM.uv(0.47, 0), P_BEAM.uv(0.53, 0), P_BEAM.uv(1, 1), P_BEAM.uv(0, 1)]
    Q("beam_high", [V(-0.45, y_r, zb1), V(0.45, y_r, zb1), V(4.2, 0.2, zb1 + 26.0), V(-4.2, 0.2, zb1 + 26.0)], uv, (0, 1, 0))
    for sx in (1, -1):
        for zf_ in (z_header - 0.45, z_rh + 0.25):
            box("body", (sx * 0.66 - 0.02, roof_y(B, zf_, 0.66) - 0.01, zf_ - 0.04), (sx * 0.66 + 0.02, roof_y(B, zf_, 0.66) + 0.05, zf_ + 0.04), "black")
        rod("body", (sx * 0.66, roof_y(B, z_header - 0.45, 0.66) + 0.055, z_header - 0.38), (sx * 0.66, roof_y(B, z_rh + 0.25, 0.66) + 0.055, z_rh + 0.18), 0.016, "alu", 6)

    # Tail: lamps low on the corners, the spare in its stainless cover on the door, the third brake lamp over the glass
    r = zt - 0.006
    lamp("brake", 0.58, 0.72, 1.00, 1.07, r, A["tail_red"], -1)
    lamp("ind", 0.72, 0.80, 1.00, 1.07, r, A["tail_amber"], -1)
    lamp("rev", 0.52, 0.58, 1.00, 1.07, r, A["tail_white"], -1)
    yb = roof_y(B, z_rh, 0.0)
    box("hatch", (-0.13, yb - 0.075, zt - 0.02), (0.13, yb - 0.05, zt + 0.004), "black")
    zquad("hatch", -0.12, 0.12, yb - 0.07, yb - 0.055, zt - 0.022, A["stop"], -1)
    zquad("lt_brake", -0.12, 0.12, yb - 0.07, yb - 0.055, zt - 0.026, "glow_red", -1)
    tw = v["tw"]
    sc = (-0.05, SPARE_Y, zt - 0.05 - tw / 2)
    box("hatch", (sc[0] - 0.10, SPARE_Y - 0.10, zt - 0.06), (sc[0] + 0.10, SPARE_Y + 0.10, zt), "dark_steel")
    spare_wheel(v, sc, (0, 0, -1), part="hatch")
    cyl("hatch", (sc[0], sc[1], sc[2] - 0.02), 2, R + 0.014, tw + 0.05, 20, "steel", caps=False)
    disc("hatch", (sc[0], sc[1], sc[2] - tw / 2 - 0.047), 2, R + 0.014, A["cover"], -1, 20)
    zquad("hatch", 0.54, 0.80, 1.20, 1.26, r, A["g500"], -1)
    zquad("hatch", 0.50, 0.84, 1.10, 1.175, r, A["plate_r"], -1)
    box("hatch", (0.80, 1.32, zt - 0.03), (0.86, 1.44, zt + 0.004), "black")
    rb = bumper("bumper_rear", zt, B.width(zt) + 0.01, 0.76, 0.93, -1, "plastic", depth=0.10, wrap=0.2)
    box("bumper_rear", (-0.46, 0.93, zt - 0.10), (0.46, 0.945, zt + 0.02), "black", mats={"y+": A["skid"]})
    box("bumper_rear", (-0.05, 0.60, zt - 0.08), (0.05, 0.76, zt + 0.04), "dark_steel")
    cyl("bumper_rear", (0.0, 0.66, zt - 0.06), 1, 0.028, 0.05, 8, "chrome")
    for a in (fa, ra):
        mud_flap(B, a, 0.30, 0.34)

    # Underneath: the ladder frame, transfer case and both propshafts, the tank, a guard under the engine
    top = v["sill"] + 0.05
    ladder_frame(v, zn - 0.05, zt + 0.10, top, half=0.40, depth=0.16, rungs=6)
    box("body", (-0.16, top - 0.30, 0.00), (0.20, top - 0.02, 0.46), "steel")
    y_ax = R + PORTAL
    rod("body", (0.12, top - 0.18, 0.46), (0.14, y_ax, fa - 0.24), 0.03, "dark_steel", 6)
    rod("body", (0.06, top - 0.18, 0.00), (0.14, y_ax, ra + 0.24), 0.034, "dark_steel", 6)
    box("body", (-0.36, top - 0.26, ra - 0.72), (0.36, top - 0.12, ra - 0.34), "dark_steel")
    Q("body", [V(-0.40, top - 0.20, fa + 0.60), V(0.40, top - 0.20, fa + 0.60), V(0.40, top - 0.22, fa - 0.45), V(-0.40, top - 0.22, fa - 0.45)], A["skid"].corners(), (0, -1, 0))
    for k, (z, front) in enumerate(((fa, True), (ra, False))):
        portal_axle(k, z, track, R, front, top)

    # Side pipes: a silencer under each sill, two tips turned out ahead of the rear wheel
    ze = ra + B.Ra + 0.10
    for sx in (1, -1):
        cyl("exhaust", (sx * 0.62, top - 0.10, ze + 0.75), 2, 0.085, 0.85, 10, "steel")
        rod("exhaust", (sx * 0.50, top - 0.10, fa - 0.55), (sx * 0.62, top - 0.10, ze + 1.18), 0.034, "dark_steel", 6)
        for dz in (0.0, 0.11):
            rod("exhaust", (sx * 0.62, top - 0.10, ze + 0.30 + dz), (sx * (B.width(ze) + 0.03), top - 0.05, ze + 0.08 + dz), 0.042, "chrome", 8)
    ANCH["exhaust"] = (B.width(ze) + 0.04, top - 0.05, ze + 0.08)
    ANCH["exhaust_mount"] = (0.62, top - 0.04, ze + 0.75)
    # How far the suspension lets a wheel move, for the renderer (the entity has its own figure in fleet.json)
    ANCH["rigid_axles"] = 1.0


def interior_g(v, B):
    """Black leather with red stitching, the grab handle before the passenger, the three lock switches, a load bay behind the bench."""
    A = GW
    z_cowl, z_header, z_rh, z_base = [p[0] for p in v["roof"]]
    C = cabin_fleet(v, B, A, dict(vinyl="vinyl_black", rear_doors=(v["doors"][1] - 0.06, v["seams"][0] + 0.03), wall=False, load=True, gaiter_ring="chrome"))
    sx, scush, sz = v["seats"][0]
    # Grab handle in front of the passenger
    y = C.belt_y - 0.07
    rod("body", (-sx - 0.14, y, C.dash_z - 0.04), (-sx + 0.14, y, C.dash_z - 0.04), 0.012, "chrome", 6)
    for dx in (-0.14, 0.14):
        rod("body", (-sx + dx, y, C.dash_z - 0.04), (-sx + dx, y, C.dash_z), 0.012, "black", 5)
    # The three differential locks, in the middle of the dashboard where the hand finds them without looking
    yk = C.belt_y - 0.045
    box("body", (-0.085, yk - 0.022, C.dash_z - 0.012), (0.085, yk + 0.022, C.dash_z + 0.002), "black", skip=("z+",))
    for n, x in ((1, 0.052), (2, 0.0), (3, -0.052)):
        zquad("body", x + 0.022, x - 0.022, yk - 0.017, yk + 0.017, C.dash_z - 0.0125, A["lock%d" % n], -1)
        zquad("lt_lock_%d" % n, x + 0.022, x - 0.022, yk - 0.017, yk + 0.017, C.dash_z - 0.0135, A["lock%d_lit" % n], -1)
    # Load bay: carpet over the tank and the wheel boxes, trimmed sides, the back door's card
    yl = C.floor + 0.10
    back, gate = C.back, z_base + 0.04
    xw = lambda z, y_: B.skin(z, y_) - 0.045
    zq = sorted({back, gate} | {z for z in B.zs if gate < z < back}, reverse=True)
    for za, zb in zip(zq, zq[1:]):
        Q("body", [V(-xw(za, yl), yl, za), V(xw(za, yl), yl, za), V(xw(zb, yl), yl, zb), V(-xw(zb, yl), yl, zb)], A["carpet"].corners(), (0, 1, 0))
        for sd in (1, -1):
            yt = lambda z: B.ring(z)[2][1] - 0.025
            Q("body", [V(sd * xw(za, yl), yl, za), V(sd * xw(zb, yl), yl, zb), V(sd * xw(zb, yt(zb)), yt(zb), zb), V(sd * xw(za, yt(za)), yt(za), za)], MAT["trim"], (-sd, 0, 0))
    ra = v["axles"][1]
    for sd in (1, -1):
        xa, xb = sorted((sd * (xw(ra, yl) + 0.01), sd * (xw(ra, yl) - 0.20)))
        box("body", (xa, yl, max(gate + 0.02, ra - 0.50)), (xb, yl + 0.30, min(back - 0.02, ra + 0.50)), "trim", skip=("y-",))
    xg = xw(gate, 1.2) - 0.02
    Q("hatch", [V(-xg, yl, gate), V(xg, yl, gate), V(xg, C.belt_y - 0.02, gate), V(-xg, C.belt_y - 0.02, gate)], MAT["trim"], (0, 0, 1))
    Q("body", [V(-xw(back, yl), C.floor, back - 0.005), V(xw(back, yl), C.floor, back - 0.005), V(xw(back, yl), yl, back - 0.005), V(-xw(back, yl), yl, back - 0.005)],
      MAT["black"], (0, 0, 1))


RECIPES = {
    "g_wagon": (["IGI", "BPB", "DRD"], {"I": "iron_ingot", "G": "glass", "B": "iron_block", "P": "piston", "D": "diamond", "R": "redstone_block"}),
}


def g_entry():
    return dict(
        id="g_wagon", build=car_g, rear_doors=True, details=details_g, art=_G["G"].gen_newvehicles.on_atlas2(art_g), atlas=_G["G"].gen_newvehicles.ATLAS2,
        interior_fn=interior_g, brake_fn=brake_g, polar_wall=True, views=VIEWS_G,
        name="Mercedes-Benz G 500 4x4²", name_ru="Mercedes-Benz G 500 4x4²",
        tip="4.0 l V8 biturbo · 422 PS · portal axles, three locking differentials", tip_ru="4,0 л V8 битурбо · 422 л.с. · портальные мосты, три блокировки дифференциалов",
        W=0.93, sill=0.70, R=0.458, tw=0.325, track=0.872, axles=[1.50, -1.35], taper=0.012, taper_len=0.10, crease=1.06, tuck=0.012, shoulder=0.018,
        nose_lift=0.0, tail_lift=0.0, crown=0.018, deck_crown=0.012, arch_gap=0.17, round=0.022, rim_r=0.458 * 0.63, dish=0.30,
        belt=[(2.24, 1.40), (0.98, 1.47), (-2.25, 1.47)],
        roof=[(0.98, 1.47), (0.72, 2.20), (-2.11, 2.22), (-2.21, 1.47)], tumble=0.075, glass_top=0.86, quarter_glass=True,
        pillars=[(-0.04, -0.15), (-1.03, -1.15)], doors=(0.88, -0.10), seams=(-1.03,), handles=(-0.89,), handle_mat="black",
        hatch_cap=True, floor=1.02, floor_mat="rubber", tread=None,
        seats=[(0.42, 1.21, 0.05), (-0.42, 1.21, 0.05), (0.42, 1.23, -0.85), (-0.42, 1.23, -0.85), (0.0, 1.23, -0.85)], bench=True, lever_len=0.30, steer_tilt=26.0,
        kmh_max=280, rpm_max=7000, mirror_arm=0.05, mirror_mat="black", mirror_h=0.17, mirror_w=0.12, mirror_up=0.08,
        spec=dict(mass=2996, idle=650, redline=6300, curve=[[0, 300], [650, 400], [1500, 560], [2250, 610], [4750, 610], [5500, 560], [6300, 450], [6600, 150]],
                  # Five of the seven ratios of the 7G-Tronic; the final drive counts the portal reduction in (estimated)
                  ratios=[4.38, 2.86, 1.92, 1.37, 1.00], reverse=3.42, final_drive=4.9, tire=0.458, cd_a=1.75, turn=6.8,
                  drive="all", share=1.0, tank=96, color=0xD9D420, trunk=4, litres=4.0, diesel=False, tough=1.5, offroad=0.85, box=(2.3, 2.6),
                  # Where the shell parts: ahead of the doors, behind the rear doors, the waist, the lining
                  cuts=[1.22, -1.40, 1.80, 2.50],
                  # What the portal axles and long springs are for: see VehicleSpec (step, vault_speed, travel, ford, approach, locks)
                  extra=dict(step=1.5, vault_speed=30.0, travel=0.30, ford=1.25, approach=1.3, locks=True, winch=True, low_range=2.93, airdown=True)))


def fleet(G):
    _borrow(G)
    return [g_entry()]
