#!/usr/bin/env python3
"""Builds the pump-action shotgun: its model, one more for each place the fore-end can be while the slide is worked,
the sheet of blued steel and walnut they are all cut from, and the two shells.

The gun lies along z with the muzzle at the north end, 46 units long for a gun of a little over a metre, so a unit
is about 2.2 cm. The sheet is laid out by where things are on the gun, not face by face: a point on its side is
always the same pixel, so the pins, the wear and the chequering are painted where they belong.

Needs Pillow and numpy; run from the repository root.
"""
import json
import math
import os

import numpy as np
from PIL import Image

import item_icons
import weapon_art

ASSETS = "src/main/resources/assets/golfgti"
SHEET = 128
Z_MIN = -15.0
# How far back the fore-end is in each model, in units; the first is the gun at rest
TRAVEL = (0.0, 0.6, 1.2, 1.8, 2.4, 3.0, 3.5)

# Where each material lies on the sheet (x, y, w, h in pixels), and for the two that are laid out by place, the
# height on the gun of the tile's top row and the pixels to a unit of height
STEEL = ("steel", 0, 0, 96, 24, 11.0, 4.0)
WOOD = ("wood", 0, 24, 96, 40, 10.6, 6.0)
RUBBER = ("rubber", 96, 0, 16, 16)
CHROME = ("chrome", 96, 16, 16, 8)
BRASS = ("brass", 112, 0, 8, 8)
DARK = ("dark", 112, 8, 8, 8)
FLAME = ("flame", 96, 24, 32, 16)
STAR = ("star", 96, 40, 24, 24)
# The gun is built 46 units long and drawn at three quarters of that, about its middle, to leave the flash room
SHRINK = 0.75


def noise(x, y, seed):
    """A number from 0 to 1 for each pixel, the same on every machine."""
    h = (x * 374761393 + y * 668265263 + seed * 2147483647) & 0xFFFFFFFF
    h = ((h ^ (h >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((h ^ (h >> 16)) & 0xFFFF) / 65535.0


def clamp(v):
    return int(max(0, min(255, round(v))))


def sheet():
    img = np.zeros((SHEET, SHEET, 4), dtype=np.uint8)

    def put(x, y, rgb):
        img[y, x] = (clamp(rgb[0]), clamp(rgb[1]), clamp(rgb[2]), 255)

    # Blued steel: nearly black, a little blue, brushed along the gun and lighter where the light lies on top
    _, sx, sy, sw, sh, top, per = STEEL
    for v in range(sh):
        for u in range(sw):
            lit = 1.0 - v / sh
            b = 30 + 24 * lit ** 1.5 + 9 * noise(u // 4, v, 11) + 4 * noise(u, v, 12) - 6
            # Carried about, the blueing goes at the muzzle and along the top edges
            if u < 5 and noise(u, v, 13) > 0.45:
                b += 22
            if v == 2 and noise(u // 2, 0, 14) > 0.35:
                b += 16
            put(sx + u, sy + v, (b * 0.92, b * 0.97, b * 1.13))

    def steel_px(z, y):
        return sx + int((z - Z_MIN) * 2), sy + int((top - y) * per)

    # Trigger-plate pins, and the line where the trigger plate meets the receiver
    for z, y in ((11.6, 8.3), (15.4, 8.55)):
        px, py = steel_px(z, y)
        put(px, py, (96, 102, 116))
        put(px + 1, py, (70, 74, 86))
        put(px, py + 1, (18, 19, 23))
        put(px + 1, py + 1, (18, 19, 23))
    for z2 in range(int((8.7 - Z_MIN) * 2), int((17.8 - Z_MIN) * 2)):
        _, py = steel_px(0, 7.95)
        put(sx + z2, py, (17, 18, 22))
    # The maker's line rolled into the barrel
    for i in range(14):
        if noise(i, 0, 15) > 0.3:
            px, py = steel_px(-2.0 + i * 0.5, 9.9)
            put(px, py, (74, 79, 92))

    # Walnut: the grain runs along the gun and wanders, with the oil finish catching the light on top
    _, wx, wy, ww, wh, wtop, wper = WOOD
    for v in range(wh):
        for u in range(ww):
            wave = v * 1.35 + 2.6 * math.sin(u / 9.0 + v / 17.0) + 1.5 * noise(u // 7, v // 2, 21)
            streak = 0.5 + 0.5 * math.sin(wave)
            fine = noise(u // 3, v, 22)
            t = 0.55 * streak + 0.3 * fine + 0.15 * noise(u, v, 23)
            lit = 1.0 - 0.35 * v / wh
            rgb = [(62 + 62 * t) * lit, (34 + 40 * t) * lit, (17 + 24 * t) * lit]
            if streak < 0.12:
                rgb = [c * 0.72 for c in rgb]
            put(wx + u, wy + v, rgb)

    def wood_px(z, y):
        return wx + int((z - Z_MIN) * 2), wy + int((wtop - y) * wper)

    # Chequering cut into the fore-end and the wrist, where the hands are
    for z0, z1, y0, y1 in ((-5.4, 1.9, 8.05, 9.2), (18.8, 22.6, 7.3, 9.35)):
        ax, ay = wood_px(z0, y1)
        bx, by = wood_px(z1, y0)
        for y in range(ay, by):
            for x in range(ax, bx):
                edge = x in (ax, bx - 1) or y in (ay, by - 1)
                if edge or (x + y) % 3 == 0 or (x - y) % 3 == 0:
                    img[y, x, :3] = (img[y, x, :3] * (0.55 if edge else 0.68)).astype(np.uint8)

    # The recoil pad: black rubber, ribbed
    _, rx, ry, rw, rh = RUBBER
    for v in range(rh):
        for u in range(rw):
            b = 26 + 6 * noise(u, v, 31) + (9 if v % 3 == 0 else 0)
            put(rx + u, ry + v, (b, b, b * 1.04))
    # The bolt: steel left in the white
    _, cx, cy, cw, ch = CHROME
    for v in range(ch):
        for u in range(cw):
            b = 150 + 50 * (1 - v / ch) + 14 * noise(u // 3, v, 41) - (40 if u % 8 == 5 else 0)
            put(cx + u, cy + v, (b * 0.97, b, b * 1.04))
    # The bead
    _, bx0, by0, bw, bh = BRASS
    for v in range(bh):
        for u in range(bw):
            b = 0.75 + 0.3 * (1 - v / bh) + 0.08 * noise(u, v, 51)
            put(bx0 + u, by0 + v, (212 * b, 172 * b, 78 * b))
    # The inside of the ports and of the bore
    _, dx, dy, dw, dh = DARK
    for v in range(dh):
        for u in range(dw):
            b = 9 + 7 * noise(u, v, 61)
            put(dx + u, dy + v, (b, b, b * 1.1))

    def fire(heat, x, y):
        """Powder still burning past the muzzle: white where it is hottest, orange and ragged where it ends."""
        heat += 0.3 * noise(x, y, 71) - 0.15
        if heat <= 0.18:
            return
        t = min(1.0, heat)
        img[y, x] = (255, clamp(64 + 258 * t), clamp(8 + 330 * t * t), clamp(120 + 200 * t))

    # The flash seen from the side: a tongue, widest a third of the way along
    _, fx, fy, fw, fh = FLAME
    for v in range(fh):
        for u in range(fw):
            k = u / (fw - 1)
            half = (fh / 2) * (0.25 + 1.6 * k) * (1 - k) ** 0.6 * 1.9
            off = abs(v + 0.5 - fh / 2)
            if half > 0.3:
                fire((1 - off / half) * (1.25 - 0.8 * k), fx + u, fy + v)
    # And from in front: a ragged star
    _, gx, gy, gw, gh = STAR
    for v in range(gh):
        for u in range(gw):
            ox, oy = u + 0.5 - gw / 2, v + 0.5 - gh / 2
            far = math.hypot(ox, oy) / (gw / 2)
            rays = 0.62 + 0.38 * math.cos(6 * math.atan2(oy, ox) + 0.5)
            fire(1.3 * (1 - far / rays), gx + u, gy + v)
    for name, x, y, w, h, *_ in (STEEL, WOOD, RUBBER, CHROME, BRASS):
        weapon_art.finish(img[y:y + h, x:x + w], name)
    return img


def uv(px0, py0, px1, py1):
    return [round(px0 / 8.0, 4), round(py0 / 8.0, 4), round(px1 / 8.0, 4), round(py1 / 8.0, 4)]


def box(x0, y0, z0, x1, y1, z1, material, slid=0.0, faces="nsewud"):
    """A block of the gun. slid moves it back along the gun without moving what is painted on it."""
    name, tx, ty, tw, th = material[:5]
    placed = len(material) > 5

    def along(z):
        return min(tx + tw, max(tx, tx + (z - Z_MIN) * 2))

    def high(y):
        return min(ty + th, max(ty, ty + (material[5] - y) * material[6]))

    def across(x):
        return ty + min(th, max(0.0, (x - 7.0) * 4))

    out = {}
    for face in faces:
        side = {"n": "north", "s": "south", "e": "east", "w": "west", "u": "up", "d": "down"}[face]
        if not placed:
            out[side] = {"uv": uv(tx, ty, tx + tw, ty + th), "texture": "#0"}
        elif face == "e":
            out[side] = {"uv": uv(along(z1), high(y1), along(z0), high(y0)), "texture": "#0"}
        elif face == "w":
            out[side] = {"uv": uv(along(z0), high(y1), along(z1), high(y0)), "texture": "#0"}
        elif face in "ud":
            out[side] = {"uv": uv(along(z0), across(x0), along(z1), across(x1)), "texture": "#0", "rotation": 90}
        else:
            # The ends: a piece of the sheet from the middle of the gun's length, as wide as the end is
            mid = tx + 40
            out[side] = {"uv": uv(mid + (x0 - 7.0) * 4, high(y1), mid + (x1 - 7.0) * 4, high(y0)), "texture": "#0"}
    r = lambda v: round(8.0 + (v - 8.0) * SHRINK, 4)
    return {"from": [r(x0), r(y0), r(z0 + slid)], "to": [r(x1), r(y1), r(z1 + slid)], "faces": out}


def gun(p):
    """The elements of the gun with the fore-end p units back."""
    e = []
    # Barrel and the tube under it, each two blocks crossed so that they read as round
    e.append(box(7.5, 9.3, -15, 8.5, 10.5, 8.5, STEEL))
    e.append(box(7.38, 9.45, -15, 8.62, 10.35, 8.5, STEEL))
    e.append(box(7.7, 9.6, -15.03, 8.3, 10.2, -15.0, DARK, faces="n"))
    e.append(box(7.85, 10.5, -14.6, 8.15, 10.8, -14.2, BRASS))
    e.append(box(7.5, 8.1, -12, 8.5, 9.2, 8.5, STEEL))
    e.append(box(7.4, 8.22, -12, 8.6, 9.08, 8.5, STEEL))
    e.append(box(7.42, 8.05, -12.7, 8.58, 9.25, -12, STEEL))
    e.append(box(7.85, 8.4, -13.0, 8.15, 8.9, -12.7, STEEL))
    e.append(box(7.3, 8.0, -11.6, 8.7, 10.6, -11.0, STEEL))

    # The fore-end, with its grooves, and the bars that work the bolt
    e.append(box(7.05, 7.75, -6, 8.95, 9.45, 2.5, WOOD, p))
    e.append(box(7.25, 7.55, -6, 8.75, 7.75, 2.5, WOOD, p))
    for i in range(6):
        z = -5.3 + i * 1.3
        e.append(box(6.93, 7.95, z, 9.07, 9.25, z + 0.6, WOOD, p))
    e.append(box(7.25, 8.45, 2.5, 7.4, 8.8, 9.5, STEEL, p, faces="wud"))
    e.append(box(8.6, 8.45, 2.5, 8.75, 8.8, 9.5, STEEL, p, faces="eud"))

    # The receiver, its ports, the bolt in the ejection port and the cross-bolt safety
    e.append(box(7.2, 7.6, 8.5, 8.8, 10.5, 18, STEEL))
    e.append(box(7.4, 10.5, 8.5, 8.6, 10.7, 18, STEEL))
    e.append(box(8.79, 9.25, 10.6, 8.83, 10.3, 14.6, DARK, faces="e"))
    if p < 3.4:
        e.append(box(8.8, 9.35, 10.75 + p, 8.87, 10.2, 14.45, CHROME, faces="ensud"))
    e.append(box(7.5, 7.56, 9.3, 8.5, 7.6, 13.3, DARK, faces="d"))
    e.append(box(7.14, 7.9, 17.0, 8.86, 8.2, 17.3, CHROME, faces="ewnsud"))

    # Trigger guard and trigger
    e.append(box(7.75, 6.3, 14.2, 8.25, 7.6, 14.5, STEEL))
    e.append(box(7.75, 6.3, 14.5, 8.25, 6.5, 17.3, STEEL))
    e.append(box(7.75, 6.3, 17.3, 8.25, 7.6, 17.6, STEEL))
    e.append(box(7.88, 6.75, 15.9, 8.12, 7.6, 16.15, STEEL))

    # The stock, dropping away from the receiver to the butt, with the swell of the grip under the wrist
    e.append(box(7.28, 7.55, 18, 8.72, 10.3, 20.5, WOOD))
    e.append(box(7.3, 7.25, 20.5, 8.7, 10.05, 23, WOOD))
    e.append(box(7.35, 6.5, 20, 8.65, 7.4, 22.6, WOOD))
    e.append(box(7.38, 5.9, 21, 8.62, 6.5, 22.6, WOOD))
    e.append(box(7.3, 6.75, 23, 8.7, 9.95, 25.5, WOOD))
    e.append(box(7.25, 6.15, 25.5, 8.75, 9.85, 28, WOOD))
    e.append(box(7.2, 5.55, 28, 8.8, 9.8, 30.3, WOOD))
    e.append(box(7.2, 5.45, 30.3, 8.8, 9.85, 31, RUBBER))
    e.append(box(7.85, 5.85, 27, 8.15, 6.15, 27.4, STEEL))
    return e


def flash(slid=0.0):
    """What stands at the muzzle for the instant of the shot: two tongues crossed along the bore and a star across it.
    slid is how far back of the shotgun's muzzle the muzzle is."""
    def plane(x0, y0, z0, x1, y1, z1, material, faces, turn=0):
        made = box(x0, y0, z0, x1, y1, z1, material, slid, faces=faces)
        made["shade"] = False
        _, tx, ty, tw, th = material
        for side, face in made["faces"].items():
            # The tongues are painted muzzle end first
            face["uv"] = uv(tx + tw, ty, tx, ty + th) if side in ("west", "down") and turn else uv(tx, ty, tx + tw, ty + th)
            if side in ("up", "down") and turn:
                face["rotation"] = 90 if side == "up" else 270
        return made
    return [plane(8, 6.9, -23.5, 8, 12.9, -15, FLAME, "ew", 1),
            plane(5.0, 9.9, -23.5, 11.0, 9.9, -15, FLAME, "ud", 1),
            plane(3.8, 5.7, -18.5, 12.2, 14.1, -18.5, STAR, "ns")]


DISPLAY = {
    "firstperson_righthand": {"rotation": [0, 0, 0], "translation": [-1.5, 3.4, -2.5], "scale": [0.733, 0.733, 0.733]},
    "firstperson_lefthand": {"rotation": [0, 0, 0], "translation": [-1.5, 3.4, -2.5], "scale": [0.733, 0.733, 0.733]},
    "thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, 1.5, -5], "scale": [0.8, 0.8, 0.8]},
    "thirdperson_lefthand": {"rotation": [0, 0, 0], "translation": [0, 1.5, -5], "scale": [0.8, 0.8, 0.8]},
    "gui": {"rotation": [90, -45, 90], "translation": [0, 0, 0], "scale": [0.613, 0.613, 0.613]},
    "ground": {"rotation": [0, 0, 90], "translation": [0, 1, 0], "scale": [0.6, 0.6, 0.6]},
    "fixed": {"rotation": [0, 90, 0], "translation": [0, 0, 0], "scale": [0.83, 0.83, 0.83]},
    "head": {"rotation": [0, 0, 0], "translation": [0, 6, 0], "scale": [0.8, 0.8, 0.8]},
}


def write_json(path, data):
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(data, f, indent=1)
        f.write("\n")


def shell(hull, hull_dark, tip):
    """A shell standing on its head: the plastic hull, the brass, and what shows at the mouth."""
    img = np.zeros((16, 16, 4), dtype=np.uint8)
    brass = ((230, 196, 104), (201, 162, 71), (150, 114, 42))
    for y in range(2, 14):
        wide = 8 if y == 13 else 6
        x0 = 8 - wide // 2
        for x in range(x0, x0 + wide):
            k = (x - x0) / (wide - 1)
            shade = 0 if k < 0.3 else 1 if k < 0.75 else 2
            if y >= 11:
                rgb = brass[shade]
            elif y == 2:
                rgb = tip[min(shade, len(tip) - 1)]
            else:
                rgb = (hull, hull, hull_dark)[shade] if shade else tuple(min(255, c + 45) for c in hull)
                if y == 10:
                    rgb = tuple(int(c * 0.8) for c in rgb)
            img[y, x] = (*rgb, 255)
    return img


def main():
    os.makedirs(os.path.join(ASSETS, "textures", "item"), exist_ok=True)
    Image.fromarray(sheet(), "RGBA").save(os.path.join(ASSETS, "textures", "item", "shotgun.png"))
    item_icons.buckshot_shell().image().save(os.path.join(ASSETS, "textures", "item", "buckshot_shell.png"))
    item_icons.slug_shell().image().save(os.path.join(ASSETS, "textures", "item", "slug_shell.png"))

    models = os.path.join(ASSETS, "models", "item")
    for i, p in enumerate(TRAVEL):
        model = {"credit": "tools/gen_shotgun.py", "texture_size": [SHEET, SHEET],
                 "textures": {"0": "golfgti:item/shotgun", "particle": "golfgti:item/shotgun"},
                 "elements": gun(p), "display": DISPLAY}
        if i == 0:
            # The fore-end is shown where it is to the nearest of the places it was built at
            model["overrides"] = [{"predicate": {"golfgti:pump": round((k - 0.5) / (len(TRAVEL) - 1), 4)}, "model": "golfgti:item/shotgun_pump%d" % k}
                                  for k in range(1, len(TRAVEL))]
            model["overrides"].append({"predicate": {"golfgti:flash": 1}, "model": "golfgti:item/shotgun_flash"})
            fired = dict(model, elements=gun(p) + flash())
            del fired["overrides"]
            write_json(os.path.join(models, "shotgun_flash.json"), fired)
        write_json(os.path.join(models, "shotgun.json" if i == 0 else "shotgun_pump%d.json" % i), model)
    for name in ("buckshot_shell", "slug_shell"):
        write_json(os.path.join(models, name + ".json"), {"parent": "minecraft:item/generated", "textures": {"layer0": "golfgti:item/" + name}})


if __name__ == "__main__":
    main()
