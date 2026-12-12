#!/usr/bin/env python3
"""
Vehicles with equipment of their own, drawn on top of a vehicle of the fleet. gen_fleet.py imports this after its own
FLEET, as it does gen_newvehicles.py, and lends it its helpers (box, face, side_strip, swatch ...).

  police_car   Mercedes-Benz 190 E 2.3 as a patrol car: white with a blue band, a light bar on the roof

The light bar is ordinary bodywork (it goes with the roof if that is torn off). What lights up is drawn by the
renderer from parts of their own, as every lamp is: lt_siren_l and lt_siren_r are the two lenses aglow, and
beam_siren_l and beam_siren_r the light they throw on the road round the car. +x is the car's left.
"""
import math

_G = {}
PA = {}                   # the patrol car's art
BAR_Z = -0.30             # the light bar stands over the B-pillars
POL_BLUE = (28, 62, 150, 255)


def _borrow(G):
    _G["G"] = G
    globals().update({k: v for k, v in vars(G).items() if not k.startswith("__") and k not in globals()})


def art_police(v):
    """The 190 E's own art is the saloon's, made when that was built; only the livery and the light bar are new."""
    saloon = next(s for s in FLEET if s["id"] == "saloon")
    for key in ("wheel", "tread", "brake_tex", "fabric"):
        v[key] = saloon[key]
    for name, col in (("pol_blue", POL_BLUE), ("pol_white", (236, 236, 232, 255)), ("lens_red", (150, 24, 26, 255)), ("lens_blue", (26, 52, 150, 255)),
                      ("glow_blue", (50, 110, 255, 255))):
        swatch(name, col)
    PA["door"] = txt_panel("POLICE", 66, 13, 12.5, (244, 244, 240, 255), k=5, bg=POL_BLUE)
    PA["boot"] = txt_panel("POLICE", 26, 5, 4.4, POL_BLUE)
    g = hp(20, 8, (20, 20, 22, 255), 6)
    for y in (1.5, 3.0, 4.5, 6.0):
        g.d.line([1.5, y, 18.5, y], fill=(96, 98, 104, 255), width=0.5)
    PA["speaker"] = g.commit()


def flank_lettering(B, z0, z1, y0, y1, texture, sx, proud=0.008):
    """Lettering along the flank that follows its curve, as a strip does, reading the right way round on either side."""
    zf, zr = max(z0, z1), min(z0, z1)
    cuts = sorted({zf, zr} | {z for z in B.zs if zr < z < zf}, reverse=True)
    X = lambda z, y: sx * (B.skin(z, y) + proud)
    for za, zb in zip(cuts, cuts[1:]):
        ua, ub = [(zf - z) / (zf - zr) if sx > 0 else 1 - (zf - z) / (zf - zr) for z in (za, zb)]
        Q(B.side_part((za + zb) / 2)[0 if sx > 0 else 1], [V(X(za, y0), y0, za), V(X(zb, y0), y0, zb), V(X(zb, y1), y1, zb), V(X(za, y1), y1, za)],
          [texture.uv(ua, 0), texture.uv(ub, 0), texture.uv(ub, 1), texture.uv(ua, 1)], (sx, 0, 0))


def light_bar(v, B):
    top = roof_y(B, BAR_Z, 0.0) + 0.012
    for sx in (1, -1):
        # A foot on each cant rail
        xa, xb = sorted((sx * 0.47, sx * 0.53))
        box("body", (xa, roof_y(B, BAR_Z, 0.5) - 0.02, BAR_Z - 0.05), (xb, top, BAR_Z + 0.05), "black")
    box("body", (-0.57, top, BAR_Z - 0.115), (0.57, top + 0.03, BAR_Z + 0.115), "black")
    y0, y1 = top + 0.03, top + 0.135
    box("body", (-0.11, y0, BAR_Z - 0.10), (0.11, y1, BAR_Z + 0.10), "pol_white", skip=("y-",), mats={"z+": PA["speaker"], "z-": PA["speaker"]})
    for sx, lens, glow, side in ((1, "lens_red", "glow_red", "l"), (-1, "lens_blue", "glow_blue", "r")):
        xa, xb = sorted((sx * 0.11, sx * 0.56))
        box("body", (xa, y0, BAR_Z - 0.10), (xb, y1, BAR_Z + 0.10), lens, skip=("y-",))
        e = 0.004
        box("lt_siren_" + side, (xa - e, y0, BAR_Z - 0.10 - e), (xb + e, y1 + e, BAR_Z + 0.10 + e), glow, skip=("y-",))
        # The light it throws: fans from the lens down to the road, outwards, ahead and behind
        uv = [P_BEAM.uv(0.47, 0), P_BEAM.uv(0.53, 0), P_BEAM.uv(1, 1), P_BEAM.uv(0, 1)]
        src = V(sx * 0.34, (y0 + y1) / 2, BAR_Z)
        for deg, length, spread in ((0, 6.5, 3.0), (50, 7.5, 3.1), (-50, 7.5, 3.1), (90, 8.5, 2.4), (-90, 8.5, 2.4)):
            a = math.radians(deg)
            d = V(sx * math.cos(a), 0, math.sin(a))
            p = V(d[2], 0, -d[0])
            far = V(src[0] + d[0] * length, 0.04, src[2] + d[2] * length)
            pts = [src - p * 0.10, src + p * 0.10, far + p * spread, far - p * spread]
            Q("beam_siren_" + side, pts, uv, (0, 1, 0))
            Q("beam_siren_" + side, pts[::-1], uv[::-1], (0, -1, 0))


def details_police(v, B):
    """The 190 E in patrol trim: a blue band along the flanks with POLICE on the front doors and the boot lid, and the light bar."""
    details_190e(v, B)
    zn, zt = B.z_nose, B.z_tail
    d0, d1 = v["doors"]
    side_strip(B, 0.585, 0.725, zn - 0.2, zt + 0.2, "pol_blue", proud=0.005)
    for sx in (1, -1):
        flank_lettering(B, d0 - 0.16, d1 + 0.16, 0.59, 0.72, PA["door"], sx)
    zquad("hatch", 0.10, 0.36, 0.855, 0.905, zt - 0.006, PA["boot"], -1)
    light_bar(v, B)


RECIPES = {
    "police_car": (["GLG", "BPB", "RNR"], {"G": "glass_pane", "L": "redstone_lamp", "B": "iron_block", "P": "piston", "R": "redstone_block", "N": "note_block"}),
}


def police_entry():
    saloon = next(s for s in FLEET if s["id"] == "saloon")
    v = dict(saloon)
    v.update(id="police_car", details=details_police, art=art_police,
             name="Mercedes-Benz 190 E Police", name_ru="Mercedes-Benz 190 E, полиция",
             tip="2.3 l · 136 PS · light bar and siren", tip_ru="2,3 л · 136 л.с. · проблесковые маячки и сирена")
    v["spec"] = dict(saloon["spec"], mass=1180, litres=2.3, color=0xF2F2EE,
                     curve=[[0, 100], [800, 150], [2000, 190], [3500, 205], [4500, 198], [5100, 187.5], [6000, 155], [6500, 110]],
                     extra=dict(siren=True, kit="saloon"))
    return v


def fleet(G):
    _borrow(G)
    return [police_entry()]
